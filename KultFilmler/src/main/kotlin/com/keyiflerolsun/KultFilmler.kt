package com.keyiflerolsun

import android.util.Base64
import org.jsoup.nodes.Element
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

import com.lagradost.cloudstream3.network.CloudflareKiller
import okhttp3.Interceptor
import okhttp3.Response
import org.jsoup.Jsoup

class KultFilmler : MainAPI() {
    override var mainUrl              = "https://kultfilmler.net"
    override var name                 = "KultFilmler"
    override val hasMainPage          = true
    override var lang                 = "tr"
    override val hasQuickSearch       = false
    override var supportedTypes       = setOf(TvType.Movie, TvType.TvSeries)

    override var sequentialMainPage            = true
    override var sequentialMainPageDelay       = 150L
    override var sequentialMainPageScrollDelay = 150L

    private val cloudflareKiller by lazy { CloudflareKiller() }
    private val interceptor      by lazy { CloudflareInterceptor(cloudflareKiller) }

    class CloudflareInterceptor(private val cloudflareKiller: CloudflareKiller) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request  = chain.request()
            val response = try {
                chain.proceed(request)
            } catch (_: Throwable) {
                return chain.proceed(request)
            }
            val isCf = try {
                response.code in listOf(403, 503) ||
                    response.peekBody(4096).string().contains("Just a moment")
            } catch (_: Throwable) {
                false
            }
            if (isCf) {
                response.close()
                return try {
                    cloudflareKiller.intercept(chain)
                } catch (_: Throwable) {
                    chain.proceed(request)
                }
            }
            return response
        }
    }

    override val mainPage = mainPageOf(
        "${mainUrl}/"                                          to "Ana Sayfa",
        "${mainUrl}/film-arsivi/"                              to "Film Arsivi",
        "${mainUrl}/category/aile-filmleri-izle"               to "Aile",
        "${mainUrl}/category/aksiyon-filmleri-izle"            to "Aksiyon",
        "${mainUrl}/category/animasyon-filmleri-izle"          to "Animasyon",
        "${mainUrl}/category/belgesel-izle"                    to "Belgesel",
        "${mainUrl}/category/bilim-kurgu-filmleri-izle"        to "Bilim Kurgu",
        "${mainUrl}/category/biyografi-filmleri-izle"          to "Biyografi",
        "${mainUrl}/category/dram-filmleri-izle"               to "Dram",
        "${mainUrl}/category/fantastik-filmleri-izle"          to "Fantastik",
        "${mainUrl}/category/gerilim-filmleri-izle"            to "Gerilim",
        "${mainUrl}/category/gizem-filmleri-izle"              to "Gizem",
        "${mainUrl}/category/komedi-filmleri-izle"             to "Komedi",
        "${mainUrl}/category/korku-filmleri-izle"              to "Korku",
        "${mainUrl}/category/macera-filmleri-izle"             to "Macera",
        "${mainUrl}/category/polisiye-filmleri-izle"           to "Polisiye",
        "${mainUrl}/category/romantik-filmleri-izle"           to "Romantik",
        "${mainUrl}/category/suc-filmleri-izle"                to "Suc",
        "${mainUrl}/category/tarih-filmleri-izle"              to "Tarih",
        "${mainUrl}/category/yerli-filmleri-izle"              to "Yerli",
        "${mainUrl}/dizi-kategori/mini-dizi-izle"              to "Mini Diziler",
        "${mainUrl}/dizi-kategori/dizi-izle"                   to "Diziler"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val url = if (page <= 1) request.data else "${request.data.trimEnd('/')}/page/$page/"
        val document = app.get(url, interceptor = interceptor).document
        val home     = document.select("a.mcard").mapNotNull { it.toSearchResult() }
        return newHomePageResponse(request.name, home)
    }

    private fun Element.toSearchResult(): SearchResponse? {
        val img      = this.selectFirst("img.pimg") ?: this.selectFirst("img")
        val title    = img?.attr("alt")?.takeIf { it.isNotBlank() }
            ?: this.selectFirst("h3")?.text()?.trim()
            ?: return null
        val href     = fixUrlNull(this.attr("href")) ?: return null
        val posterUrl = fixUrlNull(img?.attr("src") ?: img?.attr("data-src"))

        return if (href.contains("/dizi/") || href.contains("/bolum/")) {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) { this.posterUrl = posterUrl }
        } else {
            newMovieSearchResponse(title, href, TvType.Movie) { this.posterUrl = posterUrl }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded  = java.net.URLEncoder.encode(query, "UTF-8")
        val document = app.get("${mainUrl}/?s=${encoded}", interceptor = interceptor).document
        return document.select("a.mcard").mapNotNull { it.toSearchResult() }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url, interceptor = interceptor).document
        val isSeries = url.contains("/dizi/")

        val title = document.selectFirst("h1.vtitle")?.text()?.trim()
            ?: document.selectFirst("h1")?.text()?.trim()
            ?: document.selectFirst("[property='og:title']")?.attr("content")?.trim()
            ?: return null
        val poster      = fixUrlNull(document.selectFirst("[property='og:image']")?.attr("content"))
        val description = document.selectFirst("p.desc")?.text()?.trim()
            ?: document.selectFirst("div.dsyn p")?.text()?.trim()
            ?: document.selectFirst("[property='og:description']")?.attr("content")?.trim()
        val tags = (document.select("div.genres a") + document.select("div.gn a"))
            .map { it.text().trim() }.filter { it.isNotEmpty() }.distinct()

        val year = document.selectFirst("a[href*='/yapim/']")?.text()?.trim()?.toIntOrNull()

        val durationText = (document.select("div.irow").firstOrNull {
            it.selectFirst(".ilabel, .il")?.text()?.contains("Süre", true) == true
        }?.text()) ?: ""
        val duration = Regex("""(\d+)""").find(durationText)?.groupValues?.get(1)?.toIntOrNull()

        val actors = (document.select("div.cast a.cmember h5") + document.select("div.ccast a.cm h5"))
            .map { Actor(it.text().trim()) }.filter { it.name.isNotEmpty() }

        if (isSeries) {
            val episodes = document.select("section.epsection a.ep").mapNotNull {
                val epHref = fixUrlNull(it.attr("href")) ?: return@mapNotNull null
                val epText = it.selectFirst("h4")?.text()?.trim() ?: return@mapNotNull null
                val season  = Regex("""(\d+)\.\s*Sezon""", RegexOption.IGNORE_CASE).find(epText)?.groupValues?.get(1)?.toIntOrNull()
                val episode = Regex("""(\d+)\.\s*Bölüm""", RegexOption.IGNORE_CASE).find(epText)?.groupValues?.get(1)?.toIntOrNull()
                newEpisode(epHref) { this.name = epText; this.season = season; this.episode = episode }
            }
            return newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
                this.posterUrl = poster; this.year = year; this.plot = description
                this.tags = tags; this.duration = duration; this.actors = actors.map { ActorData(it) }
            }
        }

        return newMovieLoadResponse(title, url, TvType.Movie, url) {
            this.posterUrl = poster; this.year = year; this.plot = description
            this.tags = tags; this.duration = duration; this.actors = actors.map { ActorData(it) }
        }
    }

    private fun getIframe(sourceCode: String): String {
        val atob = Regex("""PHA\+[0-9a-zA-Z+/=]*""").find(sourceCode)?.value ?: return ""
        val padding    = 4 - atob.length % 4
        val atobPadded = if (padding < 4) atob.padEnd(atob.length + padding, '=') else atob
        val iframe = Jsoup.parse(String(Base64.decode(atobPadded, Base64.DEFAULT), Charsets.UTF_8))
        return fixUrlNull(iframe.selectFirst("iframe")?.attr("src")) ?: ""
    }

    private fun normalizeUrl(url: String): String = when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("/")  -> "$mainUrl$url"
        else                 -> url
    }

    override suspend fun loadLinks(data: String, isCasting: Boolean, subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit): Boolean {
        val document = app.get(data, interceptor = interceptor).document
        val iframes  = mutableSetOf<String>()

        // current theme: player box holds the default frame...
        document.select("div#player iframe[src]").forEach {
            normalizeUrl(it.attr("src")).let { src -> if (src.isNotBlank()) iframes.add(src) }
        }

        // ...and every alternative lives in the JSON blob next to it
        val srcData = document.selectFirst("script#kf-srcdata")?.data()
            ?: document.selectFirst("script#kf-srcdata")?.html() ?: ""
        if (srcData.isNotBlank()) {
            val unescaped = srcData
                .replace("\\u003C", "<").replace("\\u003E", ">")
                .replace("\\/", "/").replace("\\\"", "\"")
                .replace("\\n", "\n").replace("&amp;", "&")
            Regex("""<iframe[^>]*?\ssrc\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE).findAll(unescaped)
                .forEach { normalizeUrl(it.groupValues[1]).let { src -> if (src.isNotBlank()) iframes.add(src) } }
            Regex("""<iframe[^>]*?\ssrc\s*=\s*'([^']+)'""", RegexOption.IGNORE_CASE).findAll(unescaped)
                .forEach { normalizeUrl(it.groupValues[1]).let { src -> if (src.isNotBlank()) iframes.add(src) } }
        }

        // legacy fallback (old theme embedded the frame as base64)
        if (iframes.isEmpty()) {
            val legacy = getIframe(document.html())
            if (legacy.isNotBlank()) iframes.add(legacy)
            document.select("div.container#player").forEach {
                val alt = it.selectFirst("iframe")?.attr("src")
                if (!alt.isNullOrBlank()) {
                    val altDoc = app.get(alt, interceptor = interceptor).document
                    val altFrame = getIframe(altDoc.html())
                    if (altFrame.isNotBlank()) iframes.add(altFrame)
                }
            }
        }

        var found = false
        val playerUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        iframes.forEach { iframe ->
            runCatching {
                when {
                    // KULT varsayilan oynatici: sonfilmizle.com/player/player.php?v=...
                    iframe.contains("sonfilmizle.com/player/", ignoreCase = true) -> {
                        val resp = app.get(
                            iframe,
                            headers = mapOf("User-Agent" to playerUa),
                            referer = "${mainUrl}/"
                        )
                        val body = resp.text
                        val base = iframe.substringBeforeLast("/") + "/"
                        val cookieHeader = resp.cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

                        val streamHeaders = buildMap {
                            put("User-Agent", playerUa)
                            put("Referer", iframe)
                            put("Sec-Fetch-Dest", "video")
                            put("Sec-Fetch-Mode", "no-cors")
                            put("Sec-Fetch-Site", "same-origin")
                            if (cookieHeader.isNotBlank()) put("Cookie", cookieHeader)
                        }

                        // var Q = [{"label":"1080p","type":"video\/mp4","src":"stream.php?t=..."}, ...]
                        val qBlock = Regex("""var\s+Q\s*=\s*\[(.*?)\];""", RegexOption.DOT_MATCHES_ALL)
                            .find(body)?.groupValues?.get(1).orEmpty()
                        Regex("""\{[^}]*"label"\s*:\s*"([^"]+)"[^}]*"src"\s*:\s*"([^"]+)"[^}]*\}|\{[^}]*"src"\s*:\s*"([^"]+)"[^}]*"label"\s*:\s*"([^"]+)"[^}]*\}""")
                            .findAll(qBlock).forEach { m ->
                                val label = (m.groupValues[1].ifBlank { m.groupValues[4] }).trim()
                                val rawSrc = (m.groupValues[2].ifBlank { m.groupValues[3] }).replace("\\/", "/").trim()
                                if (rawSrc.isBlank()) return@forEach
                                val streamUrl = if (rawSrc.startsWith("http")) rawSrc else base + rawSrc.trimStart('/')
                                val type = if (streamUrl.contains(".m3u8", true)) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                                callback.invoke(
                                    newExtractorLink(
                                        source = "KultFilmler",
                                        name   = "KULT $label".trim(),
                                        url    = streamUrl,
                                        type   = type
                                    ) {
                                        this.referer = iframe
                                        this.headers = streamHeaders
                                        this.quality = getQualityFromName(label)
                                    }
                                )
                                found = true
                            }

                        // var SUBS = [{"label":"...","src":"..."}]
                        val subsBlock = Regex("""var\s+SUBS\s*=\s*\[(.*?)\];""", RegexOption.DOT_MATCHES_ALL)
                            .find(body)?.groupValues?.get(1).orEmpty()
                        Regex(""""(?:file|src)"\s*:\s*"([^"]+)"[^}]*"label"\s*:\s*"([^"]+)"""").findAll(subsBlock).forEach { sm ->
                            val subRaw = sm.groupValues[1].replace("\\/", "/")
                            val subUrl = if (subRaw.startsWith("http")) subRaw else base + subRaw.trimStart('/')
                            subtitleCallback.invoke(SubtitleFile(sm.groupValues[2], subUrl))
                        }
                    }

                    iframe.contains("vidmoly", ignoreCase = true) -> {
                        val headers = mapOf(
                            "User-Agent" to "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Mobile Safari/537.36",
                            "Sec-Fetch-Dest" to "iframe"
                        )
                        val iSource = app.get(iframe, headers = headers, referer = "${mainUrl}/").text
                        val m3uLink = Regex("""file:"([^"]+)""").find(iSource)?.groupValues?.get(1)
                        if (!m3uLink.isNullOrBlank()) {
                            callback.invoke(
                                newExtractorLink(source = "VidMoly", name = "VidMoly", url = m3uLink, type = INFER_TYPE) {
                                    quality = Qualities.Unknown.value
                                }
                            )
                            found = true
                        }
                    }

                    else -> {
                        if (loadExtractor(iframe, "${mainUrl}/", subtitleCallback) { link ->
                                found = true
                                callback(link)
                            }) {
                            found = true
                        }
                    }
                }
            }
        }
        return found
    }
}
