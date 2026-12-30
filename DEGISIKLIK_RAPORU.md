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
