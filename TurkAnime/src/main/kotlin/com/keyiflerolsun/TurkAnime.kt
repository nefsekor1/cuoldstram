// ! Bu araç @keyiflerolsun tarafından | @KekikAkademi için yazılmıştır.
// ! 2026-12: Yeni turkanime.live (Tailwind + streamcorecdn.com) temasi icin guncellendi.

package com.keyiflerolsun

import android.util.Base64
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element
import java.net.URLEncoder

class TurkAnime : MainAPI() {
    override var mainUrl              = "https://turkanime.live"
    override var name                 = "TurkAnime"
    override val hasMainPage          = true
    override var lang                 = "tr"
    override val hasQuickSearch       = true
    override val supportedTypes       = setOf(TvType.Anime)

    override val mainPage = mainPageOf(
        "${mainUrl}/animeler"  to "Animeler",
        "${mainUrl}/diziler"   to "Diziler",
        "${mainUrl}/filmler"   to "Filmler",
        "${mainUrl}/bolumler"  to "Son Bölümler",
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val url = if (page <= 1) request.data else "${request.data}?page=$page"
        val document = app.get(url).document

        val isEpisodes = request.data.endsWith("/bolumler")
        val home = if (isEpisodes) {
            document.select("a[href*='/bolum/']").mapNotNull { it.toEpisodeCardResult() }.distinctBy { it.url }
        } else {
            document.select("div#anime-grid-container a[href], a.group[href*='/dizi/'], a.group[href*='/film/']")
                .mapNotNull { it.toGridResult() }
                .distinctBy { it.url }
        }

        val hasNext = document.selectFirst("a[href*='page=${page + 1}']") != null
        return newHomePageResponse(request.name, home, hasNext = hasNext)
    }

    private fun Element.toGridResult(): SearchResponse? {
        val href = fixUrlNull(attr("href")) ?: return null
        if (!href.contains("/dizi/") && !href.contains("/film/")) return null

        val img = selectFirst("img")
        val title = selectFirst("h3, h2, div.font-semibold, p.font-medium")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: img?.attr("alt")?.trim()?.takeIf { it.isNotBlank() }
            ?: href.substringAfterLast("/").replace("-", " ")
        val posterUrl = fixUrlNull(img?.attr("src")?.takeIf { it.isNotBlank() } ?: img?.attr("data-src"))

        return newAnimeSearchResponse(title, href, TvType.Anime) {
            this.posterUrl = posterUrl
        }
    }

    private fun Element.toEpisodeCardResult(): SearchResponse? {
        val href = fixUrlNull(attr("href")) ?: return null
        val slug = Regex("""/bolum/([a-z0-9-]+)-\d+-sezon-\d+-bolum""", RegexOption.IGNORE_CASE)
            .find(href)?.groupValues?.get(1) ?: return null
        val seriesUrl = "${mainUrl}/dizi/$slug"
        val img = selectFirst("img")
        val title = selectFirst("h3, h2, div.font-semibold")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: img?.attr("alt")?.trim()?.takeIf { it.isNotBlank() }
            ?: slug.replace("-", " ")
        val posterUrl = fixUrlNull(img?.attr("src")?.takeIf { it.isNotBlank() } ?: img?.attr("data-src"))

        return newAnimeSearchResponse(title, seriesUrl, TvType.Anime) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val resp = app.get("${mainUrl}/api/search.php?q=$encoded").parsedSafe<SearchResp>() ?: return emptyList()
        return resp.results.mapNotNull { item ->
            val slug = item.slug?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = item.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val path = if (item.type.equals("movie", true)) "/film/$slug" else "/dizi/$slug"
            newAnimeSearchResponse(title, "${mainUrl}$path", TvType.Anime) {
                this.posterUrl = fixUrlNull(item.poster)
            }
        }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document

        val title = document.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: document.selectFirst("meta[property='og:title']")?.attr("content")?.substringBefore("|")?.trim()
            ?: return null
        val poster = fixUrlNull(document.selectFirst("meta[property='og:image']")?.attr("content"))
            ?: fixUrlNull(document.selectFirst("img[src*='/uploads/content/']")?.attr("src"))
        val description = document.selectFirst("meta[property='og:description']")?.attr("content")?.trim()
            ?: document.selectFirst("meta[name='description']")?.attr("content")?.trim()
        val year = Regex("""\b(19|20)\d{2}\b""").find(document.select("span, div.text-sm").text())?.value?.toIntOrNull()

        val episodes = document.select("a[href*='/bolum/']")
            .mapNotNull { a ->
                val epHref = fixUrlNull(a.attr("href")) ?: return@mapNotNull null
                val m = Regex("""-(\d+)-sezon-(\d+)-bolum""", RegexOption.IGNORE_CASE).find(epHref)
                val season = m?.groupValues?.get(1)?.toIntOrNull() ?: 1
                val epNum = m?.groupValues?.get(2)?.toIntOrNull()
                val epName = a.selectFirst("span.font-medium, h4, h3")?.text()?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: if (epNum != null) "$season. Sezon $epNum. Bölüm" else a.text().trim()
                newEpisode(epHref) {
                    this.name = epName
                    this.season = season
                    this.episode = epNum
                }
            }
            .distinctBy { it.data }

        if (episodes.isEmpty() || url.contains("/film/")) {
            return newMovieLoadResponse(title, url, TvType.Anime, url) {
                this.posterUrl = poster
                this.plot = description
                this.year = year
            }
        }

        return newTvSeriesLoadResponse(title, url, TvType.Anime, episodes) {
            this.posterUrl = poster
            this.plot = description
            this.year = year
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val html = app.get(data).text

        // Yeni tema: const encodedContent = '<base64(<iframe>)>'
        val iframeUrls = linkedSetOf<String>()
        Regex("""encodedContent\s*=\s*['"]([A-Za-z0-9+/=]{20,})['"]""").findAll(html).forEach { m ->
            val decoded = runCatching {
                String(Base64.decode(m.groupValues[1], Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull().orEmpty()
            Regex("""<iframe[^>]*\ssrc=["']([^"']+)["']""", RegexOption.IGNORE_CASE).findAll(decoded).forEach { im ->
                fixUrlNull(im.groupValues[1])?.let { iframeUrls.add(it) }
            }
        }

        // Sayfada dogrudan streamcorecdn veya baska iframe varsa ekle
        Regex("""<iframe[^>]*\ssrc=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE).findAll(html).forEach { im ->
            val u = im.groupValues[1]
            if (!u.contains("a-ads") && !u.contains("googlesyndication")) iframeUrls.add(u)
        }

        var found = false
        for (iframe in iframeUrls) {
            if (iframe.contains("streamcorecdn.com", ignoreCase = true)) {
                val playerHtml = runCatching {
                    app.get(iframe, referer = "${mainUrl}/").text
                }.getOrNull() ?: continue

                val origin = Regex("""^(https?://[^/]+)""").find(iframe)?.groupValues?.get(1) ?: "https://streamcorecdn.com"
                val srcRel = Regex("""\bsrc\s*:\s*"([^"]+\.m3u8[^"]*)"""").find(playerHtml)
                    ?.groupValues?.get(1)?.replace("\\/", "/")
                if (!srcRel.isNullOrBlank()) {
                    val m3uUrl = if (srcRel.startsWith("http")) srcRel else "$origin/${srcRel.trimStart('/')}"
                    callback.invoke(
                        newExtractorLink(
                            source = this.name,
                            name = this.name,
                            url = m3uUrl,
                            type = ExtractorLinkType.M3U8
                        ) {
                            this.referer = "$origin/"
                            this.headers = mapOf("Referer" to "$origin/")
                            this.quality = Qualities.Unknown.value
                        }
                    )
                    found = true
                }

                // Altyazilar: hlsStorageDomain + hlsBasePath + tracksData.subtitles[].url
                val storageDomain = Regex("""hlsStorageDomain\s*:\s*"([^"]+)"""").find(playerHtml)
                    ?.groupValues?.get(1)?.replace("\\/", "/")?.trimEnd('/')
                val basePath = Regex("""hlsBasePath\s*:\s*"([^"]+)"""").find(playerHtml)
                    ?.groupValues?.get(1)?.replace("\\/", "/")?.trim('/')
                val subsBlock = Regex(""""subtitles"\s*:\s*\[(.*?)]""").find(playerHtml)?.groupValues?.get(1).orEmpty()
                if (!storageDomain.isNullOrBlank() && subsBlock.isNotBlank()) {
                    Regex(""""name"\s*:\s*"([^"]+)"[^}]*"url"\s*:\s*"([^"]+)"""").findAll(subsBlock).forEach { sm ->
                        val lang = unescapeUnicode(sm.groupValues[1])
                        val subRel = sm.groupValues[2].replace("\\/", "/").trimStart('/')
                        val subUrl = if (subRel.startsWith("http")) subRel
                        else if (!basePath.isNullOrBlank()) "$storageDomain/$basePath/$subRel"
                        else "$storageDomain/$subRel"
                        subtitleCallback.invoke(SubtitleFile(lang, subUrl))
                    }
                }
            } else {
                if (loadExtractor(iframe, "${mainUrl}/", subtitleCallback) { link ->
                        found = true
                        callback(link)
                    }) {
                    found = true
                }
            }
        }

        return found
    }

    private fun unescapeUnicode(value: String): String =
        Regex("""\\u([0-9a-fA-F]{4})""").replace(value) { m ->
            m.groupValues[1].toInt(16).toChar().toString()
        }

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class SearchResp(@JsonProperty("results") val results: List<SearchEntry> = emptyList())

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class SearchEntry(
        @JsonProperty("id") val id: Int = 0,
        @JsonProperty("title") val title: String? = null,
        @JsonProperty("type") val type: String? = null,
        @JsonProperty("slug") val slug: String? = null,
        @JsonProperty("poster") val poster: String? = null
    )
}
