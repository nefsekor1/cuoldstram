version = 19

cloudstream {
    authors     = listOf("BTcozum", "keyiflerolsun")
    language    = "tr"
    description = "Dizilla - Tüm yabancı dizileri Türkçe Dublaj ve Altyazılı seçenekleriyle 1080p kalitede izleyin."

    /**
     * Status int as the following:
     * 0: Down
     * 1: Ok
     * 2: Slow
     * 3: Beta only
    **/
    status  = 1 // 2026-12: pichive gate formulu duzeltildi (MOT_u8HCc5, word3 & 0xFFF)
    tvTypes = listOf("TvSeries")
    iconUrl = "https://www.google.com/s2/favicons?domain=dizilla.so&sz=%size%"
}