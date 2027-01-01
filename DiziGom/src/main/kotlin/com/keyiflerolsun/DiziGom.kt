// ! 2026-12: dizigom2.biz yeni Tailwind + Pilavyer (data-pv -> s.php -> window.__PLAYER__) temasi icin guncellendi.

package com.keyiflerolsun

import android.util.Log
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element
import java.net.URLEncoder

class DiziGom : MainAPI() {
    override var mainUrl              = "https://dizigom2.biz"
    override var name                 = "DiziGom"
    override val hasMainPage          = true
    override var lang                 = "tr"
    override val hasQuickSearch       = true
    override val hasChromecastSupport = true
    override val hasDownloadSupport   = true
    override val supportedTypes       = setOf(TvType.TvSeries, TvType.Movie)

    override val mainPage = mainPageOf(
        "${mainUrl}/dizi-izle/"       to "Diziler",
        "${mainUrl}/filmler"          to "Filmler",
        "${mainUrl}/tur/aksiyon"      to "Aksiyon",
        "${mainUrl}/tur/aile"         to "Aile",
        "${mainUrl}/tur/animasyon"    to "Animasyon",
        "${mainUrl}/tur/belgesel"     to "Belgesel",
        "${mainUrl}/tur/bilim-kurgu"  to "Bilim Kurgu",
        "${mainUrl}/tur/dram"         to "Dram",
        "${mainUrl}/tur/fantastik"    to "Fantastik",
        "${mainUrl}/tur/gerilim"      to "Gerilim",
        "${mainUrl}/tur/komedi"       to "Komedi",
        "${mainUrl}/tur/korku"        to "Korku",
        "${mainUrl}/tur/macera"       to "Macera",
        "${mainUrl}/tur/romantik"     to "Romantik",
        "${mainUrl}/tur/suc"          to "Suç",
        "${mainUrl}/tur/tarih"        to "Tarih",
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val url = if (page <= 1) {
            request.data
        } else if (request.data.contains("/dizi-izle")) {
            "${request.data.trimEnd('/')}/page/$page/"
        } else {
            val sep = if (request.data.contains("?")) "&" else "?"
            "${request.data}${sep}page=$page"
        }

        val document = app.get(url).document
        val home = document.select("a[href*='/diziler/'], a[href*='/film/']")
            .mapNotNull { it.toCardResult() }
            .distinctBy { it.url }

        return newHomePageResponse(request.name, home, hasNext = home.isNotEmpty())
    }

    private fun Element.toCardResult(): SearchResponse? {
        val href = fixUrlNull(attr("href")) ?: return null
        if (!href.contains("/diziler/") && !href.contains("/film/")) return null
        if (href.contains("/izle") && href.endsWith("/izle")) return null
        val title = selectFirst("h3, h2")?.text()?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val img = selectFirst("img")
        val posterUrl = fixUrlNull(img?.attr("data-src")?.takeIf { it.isNotBlank() } ?: img?.attr("src"))
        val score = selectFirst("span.badge-rating")?.text()?.trim()

        return if (href.contains("/film/")) {
            newMovieSearchResponse(title, href, TvType.Movie) {
                this.posterUrl = posterUrl
                this.score = Score.from10(score)
            }
        } else {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                this.posterUrl = posterUrl
                this.score = Score.from10(score)
            }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val resp = runCatching {
            app.get(
                "${mainUrl}/ara/oneri?q=$encoded",
                headers = mapOf("Accept" to "application/json", "X-Requested-With" to "XMLHttpRequest"),
                referer = "${mainUrl}/"
            ).parsedSafe<OneriResponse>()
        }.getOrNull()

        val results = mutableListOf<SearchResponse>()
        resp?.series.orEmpty().forEach { item ->
            val title = item.title?.takeIf { it.isNotBlank() } ?: return@forEach
            val href = fixUrlNull(item.url) ?: return@forEach
            results.add(newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                this.posterUrl = fixUrlNull(item.poster)
                this.year = item.year
            })
        }
        resp?.movies.orEmpty().forEach { item ->
            val title = item.title?.takeIf { it.isNotBlank() } ?: return@forEach
            val href = fixUrlNull(item.url) ?: return@forEach
            results.add(newMovieSearchResponse(title, href, TvType.Movie) {
                this.posterUrl = fixUrlNull(item.poster)
                this.year = item.year
            })
        }
        resp?.anime.orEmpty().forEach { item ->
            val title = item.title?.takeIf { it.isNotBlank() } ?: return@forEach
            val href = fixUrlNull(item.url) ?: return@forEach
            results.add(newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                this.posterUrl = fixUrlNull(item.poster)
                this.year = item.year
            })
        }
        if (results.isNotEmpty()) return results.distinctBy { it.url }

        // HTML yedek arama
        val doc = app.get("${mainUrl}/ara?q=$encoded").document
        return doc.select("a[href*='/diziler/'], a[href*='/film/']")
            .mapNotNull { it.toCardResult() }
            .distinctBy { it.url }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document

        val title = document.selectFirst("h1")?.text()?.trim()
            ?.removeSuffix(" izle")?.trim()?.takeIf { it.isNotBlank() }
            ?: document.selectFirst("meta[property='og:title']")?.attr("content")?.substringBefore(" izle")?.trim()
            ?: return null
        val poster = fixUrlNull(document.selectFirst("meta[property='og:image']")?.attr("content"))
            ?: fixUrlNull(document.selectFirst("img[src*='/storage/']")?.attr("src"))
        val description = document.selectFirst("meta[property='og:description']")?.attr("content")?.trim()
            ?: document.selectFirst("meta[name='description']")?.attr("content")?.trim()
        val year = Regex("""\b(19|20)\d{2}\b""").find(document.select("script[type='application/ld+json']").html())?.value?.toIntOrNull()
        val tags = document.select("a[href*='/tur/']").map { it.text().trim() }.filter { it.isNotBlank() }.distinct()

        if (url.contains("/film/")) {
            return newMovieLoadResponse(title, url, TvType.Movie, url) {
                this.posterUrl = poster
                this.year = year
                this.plot = description
                this.tags = tags
            }
        }

        // Dizi sayfasinda ?sezon=N sekmelerini topla
        val seasonUrls = document.select("a[href*='?sezon=']")
            .mapNotNull { fixUrlNull(it.attr("href"))?.substringBefore("#") }
            .distinct()
            .ifEmpty { listOf(url) }

        val episodes = mutableListOf<Episode>()
        val seen = HashSet<String>()

        for ((idx, seasonUrl) in seasonUrls.withIndex()) {
            val sDoc = if (idx == 0 && (seasonUrl.trimEnd('/') == url.trimEnd('/') || seasonUrl.endsWith("?sezon=1"))) {
                document
            } else {
                runCatching { app.get(seasonUrl).document }.getOrNull() ?: continue
            }

            sDoc.select("a[href*='-sezon-'][href*='-bolum']").forEach { a ->
                val epHref = fixUrlNull(a.attr("href")) ?: return@forEach
                if (!seen.add(epHref)) return@forEach

                val m = Regex("""-(\d+)-sezon-(\d+)-bolum""", RegexOption.IGNORE_CASE).find(epHref)
                val epSeason = m?.groupValues?.get(1)?.toIntOrNull() ?: (idx + 1)
                val epNum = m?.groupValues?.get(2)?.toIntOrNull()
                val epName = a.selectFirst("h3, h4, span.font-medium, p")?.text()?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: if (epNum != null) "$epSeason. Sezon $epNum. Bölüm" else a.text().trim()

                episodes.add(
                    newEpisode(epHref) {
                        this.name = epName
                        this.season = epSeason
                        this.episode = epNum
                    }
                )
            }
        }

        return newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
            this.posterUrl = poster
            this.year = year
            this.plot = description
            this.tags = tags
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        Log.d("DZG", "data » $data")
        val document = app.get(data, referer = "$mainUrl/").document
        val html = document.html()

        // Pilavyer oynatici: <div data-pv="SLUG"> + <script src="https://<host>/assets/js/core.js">
        val pvSlugs = document.select("[data-pv]").map { it.attr("data-pv").trim() }.filter { it.isNotBlank() }.distinct()
        val pvBase = document.select("script[src]")
            .map { it.attr("src").trim() }
            .firstOrNull { it.contains("/assets/js/core.js") || it.contains("/e/c.js") }
            ?.replace(Regex("""/(?:e/c|assets/js/core)\.js.*$"""), "")
            ?.let { if (it.startsWith("//")) "https:$it" else it }
            ?: "https://play2.pilavyerplay.top"

        var found = false
        for (slug in pvSlugs) {
            val playerUrl = "$pvBase/assets/js/s.php?s=${URLEncoder.encode(slug, "UTF-8")}"
            val playerHtml = runCatching {
                app.get(playerUrl, referer = "$mainUrl/").text
            }.getOrNull() ?: continue

            val streamUrl = Regex(""""stream"\s*:\s*"([^"]+)"""").find(playerHtml)
                ?.groupValues?.get(1)
                ?.replace("\\u0026", "&")
                ?.replace("\\/", "/")

            if (!streamUrl.isNullOrBlank() && streamUrl.startsWith("http")) {
                callback.invoke(
                    newExtractorLink(
                        source = this.name,
                        name = this.name,
                        url = streamUrl,
                        type = ExtractorLinkType.M3U8
                    ) {
                        this.referer = "$pvBase/"
                        this.headers = mapOf("Referer" to "$pvBase/")
                        this.quality = Qualities.Unknown.value
                    }
                )
                found = true
            }

            // Altyazilar varsa ekle
            Regex(""""(?:url|file|src)"\s*:\s*"(https?://[^"]+\.vtt[^"]*)"[^}]*"(?:label|name|lang)"\s*:\s*"([^"]+)"""").findAll(playerHtml)
                .forEach { sm ->
                    val subUrl = sm.groupValues[1].replace("\\u0026", "&").replace("\\/", "/")
                    subtitleCallback.invoke(SubtitleFile(sm.groupValues[2], subUrl))
                }
        }

        // Sayfada baska iframe varsa yedek olarak dene
        if (!found) {
            document.select("iframe[src]").forEach { frame ->
                val src = fixUrlNull(frame.attr("src")) ?: return@forEach
                if (loadExtractor(src, "$mainUrl/", subtitleCallback) { link ->
                        found = true
                        callback(link)
                    }) {
                    found = true
                }
            }
        }

        return found
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class OneriResponse(
        @JsonProperty("series") val series: List<OneriItem>? = null,
        @JsonProperty("movies") val movies: List<OneriItem>? = null,
        @JsonProperty("anime")  val anime: List<OneriItem>? = null,
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class OneriItem(
        @JsonProperty("title")  val title: String? = null,
        @JsonProperty("url")    val url: String? = null,
        @JsonProperty("poster") val poster: String? = null,
        @JsonProperty("year")   val year: Int? = null,
    )
}
