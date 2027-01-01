// ! Bu araç @keyiflerolsun tarafından | @KekikAkademi için yazılmıştır.
// ! 2026-12: filmmodu.cc yeni tema (/filmizle/, /arama/, /cihaz + /px + bePlayer) icin guncellendi.

package com.keyiflerolsun

import android.util.Log
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.extractors.helper.AesHelper
import com.lagradost.cloudstream3.utils.*
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import org.jsoup.nodes.Element
import java.net.URLEncoder

class FilmModu : MainAPI() {
    override var mainUrl              = "https://filmmodu.cc"
    override var name                 = "FilmModu"
    override val hasMainPage          = true
    override var lang                 = "tr"
    override val hasQuickSearch       = true
    override val supportedTypes       = setOf(TvType.Movie)

    private val mobileUa = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    override val mainPage = mainPageOf(
        "${mainUrl}/filmizle/turkce-dublaj-filmler-izle"   to "Türkçe Dublaj",
        "${mainUrl}/filmizle/turkce-altyazili-filmler-izle" to "Türkçe Altyazılı",
        "${mainUrl}/filmizle/aile-filmleri-izle"           to "Aile",
        "${mainUrl}/filmizle/aksiyon-filmleri-izle"        to "Aksiyon",
        "${mainUrl}/filmizle/animasyon-filmleri-izle"      to "Animasyon",
        "${mainUrl}/filmizle/belgesel-filmleri-izle"       to "Belgesel",
        "${mainUrl}/filmizle/bilim-kurgu-filmleri-izle"    to "Bilim Kurgu",
        "${mainUrl}/filmizle/bluray-filmler-izle"          to "Blu-Ray",
        "${mainUrl}/filmizle/cizgi-filmler-izle"           to "Çizgi Film",
        "${mainUrl}/filmizle/dram-filmleri-izle"           to "Dram",
        "${mainUrl}/filmizle/fantastik-filmler-izle"       to "Fantastik",
        "${mainUrl}/filmizle/gerilim-filmleri-hd-izle"     to "Gerilim",
        "${mainUrl}/filmizle/gizem-filmleri-izle"          to "Gizem",
        "${mainUrl}/filmizle/hint-filmleri-izle"           to "Hint Filmleri",
        "${mainUrl}/filmizle/komedi-filmleri-hd-izle"      to "Komedi",
        "${mainUrl}/filmizle/korku-filmleri-izle"          to "Korku",
        "${mainUrl}/filmizle/macera-filmleri-izle"         to "Macera",
        "${mainUrl}/filmizle/muzikal-filmler-izle"         to "Müzikal",
        "${mainUrl}/filmizle/polisiye-filmleri-izle"       to "Polisiye",
        "${mainUrl}/filmizle/psikolojik-filmler-izle"      to "Psikolojik",
        "${mainUrl}/filmizle/romantik-filmler-hd-izle"     to "Romantik",
        "${mainUrl}/filmizle/savas-filmleri-izle"          to "Savaş",
        "${mainUrl}/filmizle/suc-filmleri-izle"            to "Suç",
        "${mainUrl}/filmizle/tarih-filmleri-izle"          to "Tarih",
        "${mainUrl}/filmizle/western-filmler-hd-izle-2"    to "Western",
        "${mainUrl}/filmizle/yerli-filmler-izle"           to "Yerli Filmler",
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val url      = if (page <= 1) request.data else "${request.data.trimEnd('/')}/$page"
        val document = app.get(url).document
        val home     = (document.select("article.movie_box").ifEmpty { document.select("div.movie") })
            .mapNotNull { it.toMainPageResult() }
            .distinctBy { it.url }

        return newHomePageResponse(request.name, home, hasNext = home.isNotEmpty())
    }

    private fun Element.toMainPageResult(): SearchResponse? {
        val anchor    = this.selectFirst("a.image") ?: this.selectFirst("a[href*='/film/']") ?: this.selectFirst("a") ?: return null
        val href      = fixUrlNull(anchor.attr("href")) ?: return null
        val rawTitle  = this.selectFirst("section.info h2, h2")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: anchor.attr("title").trim().takeIf { it.isNotBlank() }
            ?: anchor.text().trim()
        val title     = rawTitle.removeSuffix(" izle").trim().ifBlank { return null }
        val img       = this.selectFirst("img")
        val posterUrl = fixUrlNull(img?.attr("data-src")?.takeIf { it.isNotBlank() } ?: img?.attr("src"))
        val score     = this.selectFirst("span.box.imdb")?.text()?.trim()

        return newMovieSearchResponse(title, href, TvType.Movie) {
            this.posterUrl = posterUrl
            this.score     = Score.from10(score)
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded  = URLEncoder.encode(query.trim(), "UTF-8")
        val document = app.get("${mainUrl}/arama/${encoded}").document

        return (document.select("article.movie_box").ifEmpty { document.select("div.movie") })
            .mapNotNull { it.toMainPageResult() }
            .distinctBy { it.url }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document

        val orgTitle = document.selectFirst("h1")?.text()?.trim()?.removeSuffix(" izle")?.trim()
            ?: document.selectFirst("div.titles h1")?.text()?.trim()
            ?: return null
        val altTitle = document.selectFirst("div.titles h2")?.text()?.trim().orEmpty()
        val title    = if (altTitle.isNotEmpty() && !orgTitle.equals(altTitle, true)) "$orgTitle - $altTitle" else orgTitle
        val poster   = fixUrlNull(document.selectFirst("meta[property='og:image']")?.attr("content"))
            ?: fixUrlNull(document.selectFirst("img.img-responsive, img.afis")?.attr("src"))
        val description = document.selectFirst("p[itemprop='description']")?.text()?.trim()
            ?: document.selectFirst("meta[property='og:description']")?.attr("content")?.trim()
            ?: document.selectFirst("meta[name='description']")?.attr("content")?.trim()
        val year     = document.selectFirst("span[itemprop='dateCreated']")?.text()?.trim()?.toIntOrNull()
            ?: Regex("""\b(19|20)\d{2}\b""").find(document.select("dl, div.meta").text())?.value?.toIntOrNull()
        val tags     = document.select("a[href*='/filmizle/']").map { it.text().trim() }.filter { it.isNotBlank() }.distinct()
        val actors   = document.select("a[href*='-oyuncu-'], a[href*='/oyuncu/']").mapNotNull {
            val n = it.selectFirst("span")?.text()?.trim() ?: it.text().trim()
            if (n.isNotBlank()) Actor(n) else null
        }.distinctBy { it.name }
        val trailer  = document.selectFirst("div.container iframe")?.attr("src")

        return newMovieLoadResponse(title, url, TvType.Movie, url) {
            this.posterUrl = poster
            this.plot      = description
            this.year      = year
            this.tags      = tags
            addActors(actors)
            addTrailer(trailer)
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        Log.d("FLMMD", "data » $data")
        val pageResp = app.get(data, headers = mapOf("User-Agent" to mobileUa))
        val document = pageResp.document
        val cookies  = pageResp.cookies.toMutableMap()
        val csrf     = document.selectFirst("meta[name='csrf-token']")?.attr("content").orEmpty()

        // Yeni tema: #f_player[data-k] JSON listesi [{i, s}] -> POST /cihaz + POST /px -> {u: embedUrl}
        val dataK = document.selectFirst("#f_player")?.attr("data-k")?.trim().orEmpty()
        val keys  = tryParseJson<List<PlayerKey>>(dataK).orEmpty()
        var found = false

        if (keys.isNotEmpty()) {
            // Sunucuya mobil cihaz sinifini bildir (cz cerezini alir)
            runCatching {
                val cihazHeaders = buildMap {
                    put("User-Agent", mobileUa)
                    put("Accept", "application/json")
                    put("Content-Type", "application/json")
                    put("Referer", data)
                    if (csrf.isNotBlank()) put("X-CSRF-TOKEN", csrf)
                }
                val cihazResp = app.post(
                    "${mainUrl}/cihaz",
                    headers = cihazHeaders,
                    cookies = cookies,
                    json    = mapOf("gpu" to "Adreno (TM) 650", "dokunma" to 5)
                )
                cookies.putAll(cihazResp.cookies)
            }

            val pxHeaders = buildMap {
                put("User-Agent", mobileUa)
                put("Accept", "application/json")
                put("X-Requested-With", "XMLHttpRequest")
                put("Referer", data)
                if (csrf.isNotBlank()) put("X-CSRF-TOKEN", csrf)
            }

            for (entry in keys) {
                val pxResp = runCatching {
                    app.post(
                        "${mainUrl}/px",
                        headers = pxHeaders,
                        cookies = cookies,
                        data    = mapOf("i" to entry.i.toString(), "s" to entry.s)
                    ).parsedSafe<PxResponse>()
                }.getOrNull()

                val embedUrl = pxResp?.u?.replace("\\/", "/")?.takeIf { it.startsWith("http") } ?: continue
                if (resolveEmbed(embedUrl, subtitleCallback, callback)) found = true
            }
        }

        // Eski tema fallback (div.alternates -> /get-source)
        if (!found) {
            document.select("div.alternates a").forEach {
                val altLink = fixUrlNull(it.attr("href")) ?: return@forEach
                val altName = it.text()
                if (altName == "Fragman") return@forEach

                val altReq  = app.get(altLink)
                val vidId   = Regex("""var videoId = '(.*)'""").find(altReq.text)?.groupValues?.get(1) ?: return@forEach
                val vidType = Regex("""var videoType = '(.*)'""").find(altReq.text)?.groupValues?.get(1) ?: return@forEach

                val vidReq = app.get("${mainUrl}/get-source?movie_id=${vidId}&type=${vidType}").parsedSafe<GetSource>() ?: return@forEach

                if (vidReq.subtitle != null) {
                    subtitleCallback.invoke(SubtitleFile(lang = "Türkçe", url = fixUrl(vidReq.subtitle)))
                }

                vidReq.sources?.forEach { source ->
                    callback.invoke(
                        newExtractorLink(
                            source = "${this.name} - $altName",
                            name   = "${this.name} - $altName",
                            url    = fixUrl(source.src),
                            type   = ExtractorLinkType.M3U8
                        ) {
                            headers = mapOf("Referer" to "${mainUrl}/")
                            quality = getQualityFromName(source.label)
                        }
                    )
                    found = true
                }
            }
        }

        return found
    }

    private suspend fun resolveEmbed(
        embedUrl: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val embedHtml = runCatching {
            app.get(embedUrl, referer = "${mainUrl}/", headers = mapOf("User-Agent" to mobileUa)).text
        }.getOrNull() ?: return false

        // bePlayer('key', '{"ct":"...","iv":"...","s":"..."}') (vidmixi.com / bepeak)
        val beMatch = Regex("""bePlayer\(\s*'([^']+)'\s*,\s*'(\{[^}]+\})'\s*\)""").find(embedHtml)
        if (beMatch != null) {
            val pass = beMatch.groupValues[1]
            val cipherJson = beMatch.groupValues[2].replace("\\/", "/")
            val decrypted = runCatching {
                AesHelper.cryptoAESHandler(cipherJson, pass.toByteArray(), false)?.replace("\\/", "/")
            }.getOrNull().orEmpty()

            val videoLoc = Regex(""""video_location"\s*:\s*"([^"]+)"""").find(decrypted)?.groupValues?.get(1)
            val embedOrigin = Regex("""^(https?://[^/]+)""").find(embedUrl)?.groupValues?.get(1) ?: mainUrl

            // Altyazilar varsa ekle
            Regex(""""file"\s*:\s*"([^"]+\.vtt[^"]*)"[^}]*"label"\s*:\s*"([^"]+)"""").findAll(decrypted).forEach { sm ->
                val raw = sm.groupValues[1].replace("\\/", "/")
                val subUrl = if (raw.startsWith("http")) raw else "$embedOrigin/${raw.trimStart('/')}"
                subtitleCallback.invoke(SubtitleFile(sm.groupValues[2], subUrl))
            }

            if (!videoLoc.isNullOrBlank() && videoLoc.startsWith("http")) {
                callback.invoke(
                    newExtractorLink(
                        source = this.name,
                        name   = this.name,
                        url    = videoLoc,
                        type   = if (videoLoc.contains(".m3u8", true)) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                    ) {
                        this.referer = embedUrl
                        this.headers = mapOf("Referer" to embedUrl, "User-Agent" to mobileUa)
                        this.quality = Qualities.Unknown.value
                    }
                )
                return true
            }
        }

        // Diger embed saglayicilari icin hazir extractor zinciri
        return loadExtractor(embedUrl, "${mainUrl}/", subtitleCallback, callback)
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class PlayerKey(
        @JsonProperty("i") val i: Long = 0,
        @JsonProperty("s") val s: String = ""
    )

    @JsonIgnoreProperties(ignoreUnknown = true)
    data class PxResponse(
        @JsonProperty("u") val u: String? = null,
        @JsonProperty("e") val e: String? = null
    )
}
