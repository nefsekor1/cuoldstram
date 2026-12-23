# 🇹🇷 FSMNK Özel Cloudstream Türkçe Deposu

Bu depo, **fsmnk** için özel olarak yapılandırılmış Türkçe film, dizi, anime ve canlı televizyon (IPTV) eklenti havuzudur.

---

## 🔑 Kısa Kod: `fsmnk`

Cloudstream uygulamasında uzun URL'ler yazmak yerine **`fsmnk`** kısa kodunu kullanabilirsiniz!

### Cloudstream Kısa Kod Sistemi Nasıl Çalışır?
Cloudstream uygulamasında "Depo Ekle" alanına bir kelime yazdığınızda uygulama bunu otomatik olarak `https://cutt.ly/<KOD>` servisi üzerinden çözümler:
1. Deponuzu GitHub'a yükledikten sonra `repo.json` dosyanızın Raw linkini alın:
   `https://raw.githubusercontent.com/nefsekor1/cuoldstram/master/repo.json`
2. [cutt.ly](https://cutt.ly) sitesinden ücretsiz olarak bu linki kısaltın ve takma ad (custom alias) olarak **`fsmnk`** belirleyin (`cutt.ly/fsmnk`).
3. Artık Cloudstream'e sadece **`fsmnk`** yazarak kendi özel deponuzu anında yükleyebilirsiniz!

| Sağlayıcı | Kategori | Dil | Açıklama |
| :--- | :--- | :--- | :--- |
| **HDFilmCehennemi** | 🎬 Film & Dizi | TR | Türkiye'nin en popüler film ve dizi platformu |
| **FilmModu** | 🎬 Film | TR | HD kalitede güncel yabancı ve yerli filmler |
| **FilmMakinesi** | 🎬 Film | TR | Türkçe dublaj ve altyazılı film arşivi |
| **FullHDFilmizlesene** | 🎬 Film | TR | Türkiye'nin lider film sitesi, en yeni filmler Full HD |
| **JetFilmizle** | 🎬 Film | TR | Binlerce film seçeneğiyle en iyi film izleme sitesi |
| **KultFilmler** | 🎬 Film | TR | Özenle seçilmiş en iyi kült filmler |
| **DiziBox** | 📺 Yabancı Dizi | TR | Zengin yabancı dizi arşivi |
| **DiziMag** | 📺 Yabancı Dizi | TR | Türkçe altyazılı yabancı dizi |
| **DiziYou** | 📺 Yabancı Dizi | TR | Türkçe dublaj ve altyazılı yabancı dizi, 1080p Full HD |
| **DiziGom** | 📺 Yabancı Dizi | TR | Yabancı dizi izle |
| **Dizipod** | 📺 Yabancı Dizi | TR | Yabancı dizi ve film izle (Türkçe altyazılı) |
| **SezonlukDizi** | 📺 Yabancı Dizi | TR | Sezonluk ve güncel dizi arşivi |
| **YabanciDizi** | 📺 Yabancı Dizi | TR | Türkçe altyazılı dizi izle |
| **AsyaWatch** | 🌏 Asya Dizisi | TR | Asya dizileri ve filmleri |
| **DMax** | 📺 Belgesel & Dizi | TR | Belgesel ve macera dizileri |
| **ResmiYouTube** | 📺 Türk Dizisi | TR | TRT 1, Show TV, Star TV, ATV, Kanal D, NOW ve TV8'in resmi YouTube oynatma listeleri |
| **BelgeselX** | 🎞️ Belgesel | TR | 1080p kalitesinde HD belgesel izle |
| **CizgiMax** | 🧸 Çizgi Film | TR | 700'den fazla çizgi film, reklamsız full HD |
| **TurkAnime** | 🍙 Anime | TR | Türkiye'nin lider online anime izleme platformu |
| **AnimeciX** | 🍙 Anime | TR | Geniş arşivli anime ve anime filmleri |
| **CanliTV** | 📡 Canlı TV | TR | Ulusal TV kanalları ve IPTV akışları (M3U) |

---

## 🚀 Cloudstream Uygulamasına Nasıl Eklenir?

### Kendi Deponuzu Eklemek İçin:
1. Bu projeyi kendi GitHub hesabınıza yükleyin.
2. Cloudstream uygulamasını açın.
3. **Ayarlar (Dişli simgesi) ⚙️ > Eklentiler (Extensions)** yolunu izleyin.
4. **Depo Ekle (Add Repository)** butonuna dokunun.
5. Bilgileri girin:
   - **Depo Adı:** `Cloudstream TR`
   - **Depo URL:** `https://raw.githubusercontent.com/<GITHUB_KULLANICI_ADINIZ>/<DEPO_ADINIZ>/master/repo.json`
6. **Ekle / İndir** butonuna basarak onaylayın.
7. Eklentiler listesinden dilediğiniz sağlayıcıyı seçip **Yükle (Install)** butonuna dokunun.

---

## ⚡ Bağımsız Depo Özelliği
Bu depo, harici hiçbir üçüncü taraf depoya (Kraptor, Kekik vb.) bağımlı değildir. Tüm eklenti paketleri (`.cs3`) ve kataloglar doğrudan bu deponun kendi sunucusunda (`nefsekor1/cuoldstram`) barındırılmaktadır.

> **Kaynak atfı:** Yeni eklenen sağlayıcılar, [BTVault](https://github.com/baristomruk-max/BTVault) deposunun 6 Kasım 2026 tarihli sağlık raporuyla doğrulanmış, çalışır modüllerinden uyarlanmıştır (orijinal altyapı: [keyiflerolsun](https://github.com/keyiflerolsun) ve hexated sağlayıcıları).

---

## 🛠️ Depoyu GitHub'da Yayınlama ve Otomatik Derleme

Bu depoyu kendi GitHub hesabınızda barındırıp otomatik `.cs3` eklenti paketleri oluşturmak için:

### 1. GitHub Deposu Oluşturun ve Kodu Gönderin
```bash
git init
git add .
git commit -m "İlk kurulum: Cloudstream TR Deposu"
git branch -M master
git remote add origin https://github.com/KULLANICI_ADINIZ/DEPONUZ.git
git push -u origin master
```

### 2. GitHub Actions İzinlerini Verin (Önemli!)
GitHub Actions'ın eklentileri derleyip `builds` dalına yükleyebilmesi için yazma izni gereklidir:
1. GitHub deponuzda **Settings (Ayarlar)** sekmesine gidin.
2. Sol menüden **Actions > General** seçeneğini açın.
3. **Workflow permissions** bölümünde **"Read and write permissions"** seçeneğini işaretleyip kaydedin.

### 3. Otomatik Derleme Nasıl Çalışır?
- Deponuza her `push` yaptığınızda `.github/workflows/build.yml` dosyası otomatik olarak tetiklenir.
- Ubuntu runner üzerinde JDK 17 ve Android SDK kurulur.
- `./gradlew make makePluginsJson` çalıştırılarak her eklenti `.cs3` formatında derlenir.
- Derlenen tüm `.cs3` dosyaları ve `plugins.json` otomatik olarak **`builds`** dalına (branch) gönderilir.
- `repo.json` dosyası da bu `builds` dalındaki `plugins.json`'ı referans gösterir.

---

## 💻 Geliştiriciler İçin: Yeni Sağlayıcı Ekleme

Yeni bir Türkçe video veya dizi sitesi için sağlayıcı eklemek çok kolaydır:

1. `Temel` klasörünü kopyalayıp yeni sitenin adıyla bir klasör oluşturun (örneğin `DiziPal`).
2. Klasör içindeki `build.gradle.kts` dosyasını açıp bilgileri güncelleyin:
   ```kotlin
   version = 1
   cloudstream {
       authors     = listOf("Adınız")
       language    = "tr"
       description = "DiziPal Dizi ve Film Sağlayıcısı"
       tvTypes     = listOf("TvSeries", "Movie")
       status      = 1
   }
   ```
3. `src/main/kotlin/...` altında `MainAPI` sınıfını doldurun:
   - `search(query: String)`: Arama sonuçlarını çeker.
   - `load(url: String)`: Bölüm, sezon, film detaylarını ve meta verileri çeker.
   - `loadLinks(data: String, ...)`: Video oynatıcı (M3U8 / MP4 / HLS / Extractor) bağlantılarını çözer.
4. Cihazınızda test etmek için ADB komutunu kullanabilirsiniz:
   ```powershell
   .\gradlew.bat DiziPal:deployWithAdb
   ```

---

## 📂 Dizin Yapısı

```
cuoldstram/
├── .github/
│   └── workflows/
│       └── build.yml               # Otomatik GitHub Actions derleyicisi
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar      # Gradle Wrapper binary
│       └── gradle-wrapper.properties
├── HDFilmCehennemi/                # Film & Dizi sağlayıcısı
├── FilmModu/                       # Film sağlayıcısı
├── FilmMakinesi/                   # Film sağlayıcısı
├── FullHDFilmizlesene/             # Film sağlayıcısı
├── JetFilmizle/                    # Film sağlayıcısı
├── KultFilmler/                    # Kült film sağlayıcısı
├── DiziBox/                        # Yabancı dizi sağlayıcısı
├── DiziMag/                        # Yabancı dizi sağlayıcısı
├── DiziYou/                        # Yabancı dizi sağlayıcısı
├── DiziGom/                        # Yabancı dizi sağlayıcısı
├── Dizipod/                        # Yabancı dizi & film sağlayıcısı
├── SezonlukDizi/                   # Sezonluk dizi sağlayıcısı
├── YabanciDizi/                    # Yabancı dizi sağlayıcısı
├── AsyaWatch/                      # Asya dizileri sağlayıcısı
├── DMax/                           # Belgesel & macera dizi sağlayıcısı
├── ResmiYouTube/                   # Kanalların resmi YouTube dizi listeleri
├── BelgeselX/                      # Belgesel sağlayıcısı
├── CizgiMax/                       # Çizgi film sağlayıcısı
├── TurkAnime/                      # Anime sağlayıcısı
├── AnimeciX/                       # Anime sağlayıcısı
├── CanliTV/                        # Canlı IPTV akışları sağlayıcısı
├── build.gradle.kts                # Ana Gradle yapılandırması
├── settings.gradle.kts             # Eklenti alt modül tanımları
├── gradle.properties               # JVM ve AndroidX ayarları
├── repo.json                       # Cloudstream depo manifesti
└── gradlew.bat / gradlew           # Gradle derleme betikleri
```

---

## ⚖️ Yasal Uyarı
Bu proje yalnızca eğitim, araştırma ve geliştirme amaçlıdır. Depo ve eklentiler herhangi bir video, film veya medya içeriğini kendi sunucularında barındırmaz; yalnızca internet üzerinde kamuya açık olarak yayınlanan üçüncü taraf web sitelerinin arayüzlerini ve oynatıcılarını ayrıştırmak için bir aracı olarak çalışır.
