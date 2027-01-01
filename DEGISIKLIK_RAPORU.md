# Aşama 5 – Uygulama içi oynatıcı: değişiklik ve test raporu (01.01.2027, sürüm 0.5.0)

## Önemli sınır
Listedeki 55 gerçek kanalın **hiçbirinde izinli doğrudan yayın adresi yok**. Gerçek kanallar uygulama içinde şöyle açılır: 21 kanal önce YouTube'un resmî gömülü oynatıcısı, 34 kanal önce yayıncının resmî sayfası. 33 kanalda YouTube seçeneği var. ExoPlayer bugün yalnız deneme yayınlarını oynatır.

## Yenilikler
- Kanala basınca her zaman uygulama içi tam ekran oynatıcı açılır. "YouTube'da aç" ve "tarayıcıda aç" ekranları kaldırıldı.
- HLS, DASH, MP4 (Media3 ExoPlayer); YouTube resmî IFrame oynatıcısı; resmî web sayfası.
- Duraklat, ses, canlıya dön, önceki/sonraki kanal, yeniden bağlan, kalite (Otomatik ve çözünürlükler), tam ekran, kaynak değiştirme, çıkış, logo, yükleniyor göstergesi.
- Kumanda: CH+/CH- ve medya ileri/geri tuşları kanal değiştirir. Geri: kontroller açıksa ve yayın oynuyorsa önce kontrolleri gizler, sonra listeye döner.
- Türkçe hata mesajları (403, 404, 5xx, internet yok, zaman aşımı, biçim, çevrimdışı, SSL, geçersiz adres, gömmeye izin yok). Geçici hatalarda en fazla 2 otomatik deneme.
- Kanal türleri: `hls`, `dash`, `mp4`, `youtube`, `web`, `unavailable`.
- Sürüm 0.5.0. `versionCode` derleme numarasından gelir (5'ten büyük; geri düşürülmedi).

## Türe göre eksikler
| | Doğrudan | YouTube | Resmî sayfa |
|---|---|---|---|
| Duraklat, ses | var | var | yok (sayfanın kendi düğmeleri) |
| Kalite seçimi | uygun yayında | yok (YouTube yönetir) | yok |
| Canlıya dön | var | var | yok ("Yeniden bağlan") |

- YouTube oynatıcısının üstüne bir şey bindirmek yasak olduğu için kontroller açıkken görüntü küçülür.
- O an canlı yayını olmayan bir YouTube kanalında oynatıcı kendi "kullanılamıyor" yazısını gösterebilir; uygulama bunu her zaman algılayamaz. Kaynak değiştirme düğmesini kullanın.
- Birden çok canlı yayını olan kanallarda hangisinin açılacağına YouTube karar verir.
- Kullanım koşulları başka mecrayı yasaklayan 17 kanalın resmî sayfası ve YouTube yayını artık uygulama içinde gösteriliyor (önceden tarayıcıya gönderiliyordu). İstemezseniz kaynakları `unavailable` yapılabilir.

## Dosyalar
| Dosya | Değişiklik |
|---|---|
| core-model: `YouTubeRef`, `PlayError`, `Qualities` (yeni); `PlaybackPolicy`, `Channel`, `Channels`, `ChannelListParser` | Türler, açılma sırası, hata metinleri, kanal geçişi |
| core-player: `WebViewEngine`, `YouTubePlayer`, `WebPagePlayer`, `PlaybackErrors`, `AndroidManifest.xml` (yeni); `LivePlayer`, `PlaybackEngine` | Oynatıcı motorları |
| app: `PlayerScreen`, `CanliTvApp`, `Controls`, `Screens`, `TestSamples`; `PageScreens` silindi; manifest (`ACCESS_NETWORK_STATE`), `build.gradle.kts` (0.5.0, test için media3) | Arayüz |
| `channels/channels.json` | 33 kanala `youtube` kaynağı |
| Testler | `PlayerLogicTest`, `PlaybackErrorTest` yeni; diğerleri yeni davranışa göre güncellendi |

Yeni çalışma zamanı kütüphanesi yok.

## Test sonuçları (GitHub Actions)
**Başarılı:** birim ve arayüz testleri (Robolectric, benzetim), `lintDebug`, `assembleDebug`.

**Geliştirme sırasında başarısız olanlar:** test kodunda yanlış yöntem adı; ağ denetimi test ortamında "çevrimdışı" diyordu; bir testte yanlış ekran varsayımı; lint eksik izin buldu; yeni testler sınırsız yeniden bağlanma hatasını yakaladı. Hepsi düzeltildi.

**Yapılmayan testler (başarılı sayılmamalı):**
- Hiçbir video gerçekten oynatılmadı: HLS, DASH, MP4, YouTube ve resmî sayfalar.
- Gerçek TV, telefon, tablet veya emülatör denemesi yok; ekran görüntüsü alınmadı, yerleşim gözle görülmedi.
- Kalite seçimi, tam ekran ve ekran döndürme, "Sayfada gezin", zaman aşımı otomatik denenmedi.
- Bellek sızıntısı ölçülmedi (yalnız eski oynatıcının yok edildiği denendi).

## Telefonda ve Axen TV'de denenecekler
- [ ] HLS, DASH, MP4 deneme kartları (MP4 kısa kliptir, bitince "sona erdi" der)
- [ ] YouTube'lu bir kanal (ör. NTV, Kanal D): görüntü ve ses
- [ ] Yalnız sayfalı bir kanal (ör. Beyaz TV): sayfadaki video oynuyor mu, "Sayfada gezin" kumandayla kullanılabiliyor mu
- [ ] Sonraki/önceki kanal: eski ses kesiliyor mu
- [ ] Ana ekrana çıkınca ses kesiliyor mu
- [ ] Telefonda dikey/yatay ve "Tam ekran"
- [ ] İnterneti kapatıp mesajı görme

---

# Aşama 4 – Değişiklik ve test raporu (31.12.2026, sürüm 0.4.0)

## Yenilikler
- **Favoriler:** kumandada OK'u basılı tutun; dokunmatikte yıldıza dokunun veya karta basılı tutun. Kanal kimliğiyle saklanır.
- **Kanal arama:** ada göre, Türkçe harf ve büyük/küçük harf duyarsız, kategori filtreli.
- **Son izlenenler:** en fazla 20; yalnız yayın oynamaya başladığında, sayfa yüklendiğinde veya YouTube/tarayıcı gerçekten açıldığında yazılır. Ana sayfadan veya Ayarlar'dan silinir.
- **Dokunmatik:** TV kütüphanesinin Card ve Button bileşenleri dokunmayı işlemiyordu; kendi bileşenlerimizle değiştirildi.
- **Telefon düzeni:** dar ekranda menü üstte, ızgara sütun sayısı genişliğe göre.
- **Liste adresi:** çalışan `tv-player/main/channels/channels.json` (gradle.properties).

## Dosyalar
| Dosya | Değişiklik |
|---|---|
| app/…/ui/Controls.kt, Screens.kt, SearchScreen.kt (yeni) | Dokunma+kumanda bileşenleri, ekranlar, arama |
| app/…/ui/CanliTvApp.kt, PageScreens.kt, PlayerScreen.kt, MainActivity.kt | Gezinme, telefon düzeni, geçmiş kaydı |
| core-model/…/Library.kt, Channels.kt (yeni) | Favori/geçmiş kuralları, Türkçe arama |
| core-data/…/LibraryStore.kt (yeni) | Kalıcı kayıt |
| .github/workflows/build.yml | Test dosyası indirmesi yeniden denemeli |

`core-player` (Media3 oynatıcı) değişmedi.

## Test sonuçları (GitHub Actions)
**Başarılı:** birim ve arayüz testleri, lintDebug, assembleDebug, liste adresinin kimliksiz indirilip doğrulanması.

**Geliştirme sırasında başarısız olan çalışmalar:** dokunma testi eski kartlarla (beklenen; hatayı kanıtladı); bir derleme hatası; arama testinde iki yanlış varsayım ve bir gerçek odak kusuru (kutudan aşağı inince seçili filtreye gitmiyordu, düzeltildi); bir kez test dosyası indirilemedi.

**Yapılmayan testler:** gerçek TV veya telefonda deneme, emülatörde gözle kontrol, video oynatma, ekran klavyesinin açılması, Android geri hareketi (yalnız geri olayı denendi).

## Axen TV'de denenecekler
- [ ] Kartlarda gezinme ve vurgu; OK ile açma, Geri ile aynı karta dönüş
- [ ] OK basılı: favori eklenip çıkıyor, kanal açılmıyor
- [ ] Favorileri ekleyip uygulamayı kapatıp açın
- [ ] Kanal Ara: ekran klavyesi açılıyor, Türkçe harf yazılıyor, Geri ile klavye kapanıyor, odak takılmıyor
- [ ] Kategori filtresi; sonuç yok mesajı
- [ ] YouTube'da aç sonrası kanal Son izlenenlerde; Geçmişi temizle
- [ ] HLS ve DASH denemeleri oynuyor; uygulama içi sayfa açılıyor

## Telefonda denenecekler
- [ ] Kategori, menü ve kanal kartlarına dokunma; kaydırma
- [ ] Yıldız ve basılı tutma ile favori
- [ ] Geri düğmesi ve geri hareketi; ana sayfada Geri uygulamadan çıkıyor
- [ ] Dik ve yatay ekran; klavyeyle arama
- [ ] Oynatıcıda görüntüye dokununca kontroller açılıp kapanıyor

---

# 404 düzeltmesi (30.12.2026, sürüm 0.3.1)

**Neden:** depo özel olduğu için `raw.githubusercontent.com` kimliksiz isteğe 404 veriyordu. Dosya yolu ve dal doğruydu, dosya depoda vardı ve geçerliydi.

| Değişiklik | Dosya |
|---|---|
| Liste adresi açık depoya alındı, tek yerden yönetiliyor | gradle.properties, app/build.gradle.kts |
| 404, sunucu, internet ve biçim hataları ayrı mesaj | ChannelRepository.kt, ListNotice.kt |
| İlk açılışta indirilemezse APK içindeki yedek liste | MainActivity.kt, app/build.gradle.kts |
| Boş liste, kayıtlı listenin yerini alamaz | ChannelRepository.kt |
| Adresin kimliksiz erişim denetimi | .github/workflows/liste.yml |

Yedek liste, "liste APK'ya gömülmez" kuralına bilinçli bir istisnadır. Oynatıcı ve kumanda kodu değişmedi.

# Aşama 3 – Değişiklik ve test raporu (30.12.2026)

## Değişen dosyalar
| Dosya | Değişiklik |
|---|---|
| channels/channels.json (yeni) | 55 kanal, 8 kategori |
| KANAL_LISTESI.md (yeni) | Kanal, yayın türü, izin ve bağlantı durumu |
| core-model/…/ChannelListParser.kt (yeni) | JSON okuma ve doğrulama |
| core-model/…/Categories.kt (yeni) | Kategoriler ve süzme |
| core-model/…/Channel.kt, PlaybackPolicy.kt | Yeni alanlar; resmî sayfa ve YouTube seçeneği |
| core-data/…/ChannelRepository.kt, HttpsDownloader.kt | HTTPS indirme, son başarılı liste önbelleği |
| app/…/MainActivity.kt, ui/CanliTvApp.kt | Açılışta güncelleme, kategori satırları ve ekranı, uyarılar |
| app/…/ui/ChannelLogo.kt (yeni) | Logo veya baş harf |
| app/…/ui/PageScreens.kt | "YouTube'da aç" ve "Resmî sayfayı tarayıcıda aç" |
| testler, build.gradle.kts, libs.versions.toml, build.yml, tools/check_links.py | Testler, APK artifact, bağlantı denetimi, sürüm 0.3.0 |

Oynatıcı kodu (core-player, PlayerScreen.kt) değişmedi.

## Testler
GitHub Actions: core-model, core-data ve app birim testleri, lintDebug, assembleDebug başarılı.

| İstenen | Nasıl denendi |
|---|---|
| JSON ayrıştırma, eksik/hatalı alan, yinelenen kimlik | ChannelListParserTest |
| Geçersiz URL, HTTPS, izin süzgeci | ChannelListParserTest, PlaybackPolicyTest |
| Cache, internetsiz açılış | CachedChannelRepositoryTest (ağ hatası taklit edilerek) |
| Kategori süzme | ChannelListParserTest, PublishedChannelListTest |
| Kumandayla seçim, Geri ile dönüş | RemoteControlTest (Robolectric; gerçek TV değil) |
| HLS/DASH | Deneme kaynaklarının oynatıcıya yönlendirildiği denendi; oynatma TV'de yeniden denenmeli |

**Denenmeyenler:** hiçbir kanalın yayını oynatılmadı; arayüz TV'de veya emülatörde gözle görülmedi.

## TV'de denenecekler
- [ ] Liste ilk açılışta geliyor (depo herkese açık olmalı)
- [ ] Kategori ve kanal kartları kumandayla geziliyor, logolar görünüyor
- [ ] Bir kanalda "YouTube'da aç" YouTube uygulamasını açıyor
- [ ] "Resmî sayfayı tarayıcıda aç" (TV'de tarayıcı varsa)
- [ ] İnternet kapalıyken açılışta kayıtlı liste geliyor
- [ ] HLS ve DASH denemeleri hâlâ oynuyor

## Liste nasıl güncellenir
`channels/channels.json` dosyasını `main` dalında düzenleyin; APK gerekmez. GitHub'ın önbelleği nedeniyle birkaç dakika gecikebilir.
Bir kanala `hls`/`dash` kaynağı ancak yazılı izin varsa `allowed`, izin kanıtı adresi ve tarihle eklenir. `PublishedChannelListTest.nothingIsMarkedAllowed` testi o zaman bilerek güncellenmelidir.
