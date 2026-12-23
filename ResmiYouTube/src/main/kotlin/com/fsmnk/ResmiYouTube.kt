package com.fsmnk

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.ConcurrentHashMap

/**
 * Türk TV kanallarının yalnızca RESMİ YouTube hesaplarındaki oynatma listelerini dizi olarak gösterir.
 * Kanal adresleri, her kanalın kendi web sitesindeki YouTube bağlantısından alınmıştır (Aralık 2026).
 * Oynatma, uygulamanın kendi YouTube çıkarıcısıyla (NewPipe) YouTube'un normal akışından yapılır.
 */
class ResmiYouTube : MainAPI() {
    override var mainUrl              = "https://www.youtube.com"
    override var name                 = "Resmi YouTube Dizileri"
    override val hasMainPage          = true
    override var lang                 = "tr"
    override val hasQuickSearch       = false
    override val hasChromecastSupport = true
    override val hasDownloadSupport   = false
    override val supportedTypes       = setOf(TvType.TvSeries)

    private data class Kanal(val ad: String, val url: String)

    // Kaynak: trt1.com.tr, showtv.com.tr, startv.com.tr, atv.com.tr, kanald.com.tr, nowtv.com.tr, tv8.com.tr
    private val kanallar = listOf(
        Kanal("TRT 1",   "https://www.youtube.com/trttv1"),
        Kanal("Show TV", "https://www.youtube.com/showtv"),
        Kanal("Star TV", "https://www.youtube.com/user/STARTVSTAR"),
        Kanal("ATV",     "https://www.youtube.com/channel/UCUVZ7T_kwkxDOGFcDlFI-hg"),
        Kanal("Kanal D", "https://www.youtube.com/@kanald"),
        Kanal("NOW",     "https://www.youtube.com/@nowtvturkiye"),
        Kanal("TV8",     "https://www.youtube.com/@tv8"),
    )

    override val mainPage = mainPageOf(
        *kanallar.map { it.url to "${it.ad} - Oynatma Listeleri" }.toTypedArray()
    )

    private val yt get() = ServiceList.YouTube

    // Kanal URL'si -> kanal bilgisi (ID, ad, oynatma listesi sekmesi)
    private data class KanalBilgi(val id: String, val ad: String, val listeSekmesi: ListLinkHandler?)
    private val kanalOnbellek = ConcurrentHashMap<String, KanalBilgi>()
    // "kanalUrl|sayfa" -> o sayfadan sonraki sayfa
    private val sonrakiSayfa = ConcurrentHashMap<String, Page>()

    private fun newPipeHazirMi() {
        if (NewPipe.getDownloader() == null) {
            throw ErrorLoadingException("YouTube bileşeni hazır değil, uygulamayı yeniden başlatın")
        }
    }

    private suspend fun kanalBilgi(url: String): KanalBilgi {
        kanalOnbellek[url]?.let { return it }
        newPipeHazirMi()
        val info = withContext(Dispatchers.IO) { ChannelInfo.getInfo(yt, url) }
        val sekme = info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.PLAYLISTS) }
        val bilgi = KanalBilgi(info.id, info.name, sekme)
        kanalOnbellek[url] = bilgi
        return bilgi
    }

    private fun List<Image>.enIyi(): String? =
        this.maxByOrNull { if (it.height > 0) it.height else it.width }?.url

    private fun PlaylistInfoItem.toSearch(): SearchResponse =
        newTvSeriesSearchResponse(this.name, this.url, TvType.TvSeries) {
            this.posterUrl = this@toSearch.thumbnails.enIyi()
        }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val kanalUrl = request.data
        val sekme = kanalBilgi(kanalUrl).listeSekmesi
            ?: return newHomePageResponse(request.name, emptyList(), false)

        val sayfa: Pair<List<InfoItem>, Page?> = withContext(Dispatchers.IO) {
            if (page <= 1) {
                val info = ChannelTabInfo.getInfo(yt, sekme)
                info.relatedItems to info.nextPage
            } else {
                val onceki = sonrakiSayfa["$kanalUrl|${page - 1}"]
                    ?: return@withContext Pair(emptyList<InfoItem>(), null)
                val p = ChannelTabInfo.getMoreItems(yt, sekme, onceki)
                p.items to p.nextPage
            }
        }
        val (ogeler, sonraki) = sayfa
        if (sonraki != null) sonrakiSayfa["$kanalUrl|$page"] = sonraki

        val liste = ogeler.filterIsInstance<PlaylistInfoItem>().map { it.toSearch() }
        return newHomePageResponse(request.name, liste, sonraki != null)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        newPipeHazirMi()
        // Resmi kanal kimliklerini hazırla
        val bilgiler = coroutineScope {
            kanallar.map { k -> async { runCatching { kanalBilgi(k.url) }.getOrNull() } }.awaitAll()
        }.filterNotNull()
        val resmiIdler = bilgiler.map { it.id }.toSet()
        val resmiAdlar = bilgiler.map { it.ad.lowercase() }.toSet()

        val sonuc = withContext(Dispatchers.IO) {
            val handler = yt.searchQHFactory.fromQuery(
                query, listOf(YoutubeSearchQueryHandlerFactory.PLAYLISTS), ""
            )
            val info = SearchInfo.getInfo(yt, handler)
            val ogeler = info.relatedItems.toMutableList()
            info.nextPage?.let { np ->
                runCatching { SearchInfo.getMoreItems(yt, handler, np).items }.getOrNull()
                    ?.let { ogeler.addAll(it) }
            }
            ogeler
        }

        // Yalnızca resmi kanalların oynatma listelerini göster
        return sonuc.filterIsInstance<PlaylistInfoItem>().filter { item ->
            resmiMi(item.uploaderUrl, item.uploaderName, resmiIdler, resmiAdlar)
        }.map { it.toSearch() }
    }

    private fun resmiMi(url: String?, ad: String?, idler: Set<String>, adlar: Set<String>): Boolean {
        if (!url.isNullOrBlank() && idler.any { url.contains(it) }) return true
        return ad?.trim()?.lowercase()?.let { it in adlar } == true
    }

    private val bolumRegex = Regex("""(\d{1,4})\s*\.?\s*[Bb][öÖoO]l[üÜuU]m""")
    private val gizliVideolar = setOf("[Private video]", "[Deleted video]", "[Özel video]", "[Silinmiş video]")

    override suspend fun load(url: String): LoadResponse {
        newPipeHazirMi()
        val (info, videolar) = withContext(Dispatchers.IO) {
            val info = PlaylistInfo.getInfo(yt, url)
            val liste = info.relatedItems.toMutableList()
            var np = info.nextPage
            var sayac = 0
            while (np != null && sayac < 40) {
                val p = PlaylistInfo.getMoreItems(yt, url, np)
                liste.addAll(p.items)
                np = p.nextPage
                sayac++
            }
            info to liste
        }

        // Liste resmi kanallardan birine mi ait? Değilse açma.
        val bilgiler = coroutineScope {
            kanallar.map { k -> async { runCatching { kanalBilgi(k.url) }.getOrNull() } }.awaitAll()
        }.filterNotNull()
        val resmi = resmiMi(
            info.uploaderUrl, info.uploaderName,
            bilgiler.map { it.id }.toSet(), bilgiler.map { it.ad.lowercase() }.toSet()
        )
        if (bilgiler.isNotEmpty() && !resmi) {
            throw ErrorLoadingException("Bu oynatma listesi resmi kanallardan birine ait değil")
        }

        val temiz = videolar.filter { it.name !in gizliVideolar }
        val numarali = temiz.map { it to bolumRegex.find(it.name)?.groupValues?.get(1)?.toIntOrNull() }
        val numaraKullan = temiz.isNotEmpty() && numarali.count { it.second != null } * 2 >= temiz.size

        val siralama: List<Pair<StreamInfoItem, Int?>> =
            if (numaraKullan) numarali.sortedBy { it.second ?: Int.MAX_VALUE } else numarali

        val bolumler = siralama.mapIndexed { i, (video, no) ->
            newEpisode(video.url) {
                this.name = video.name
                this.episode = if (numaraKullan) (no ?: (i + 1)) else i + 1
                this.season = 1
                this.posterUrl = video.thumbnails.enIyi()
            }
        }

        return newTvSeriesLoadResponse(info.name, url, TvType.TvSeries, bolumler) {
            this.posterUrl = info.thumbnails.enIyi() ?: temiz.firstOrNull()?.thumbnails?.enIyi()
            this.plot = listOfNotNull(
                info.uploaderName?.let { "Resmi kanal: $it" },
                info.description?.content?.takeIf { it.isNotBlank() }
            ).joinToString("\n\n")
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        // Uygulamanın yerleşik YouTube çıkarıcısı kullanılır
        return loadExtractor(data, subtitleCallback, callback)
    }
}
