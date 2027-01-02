# Canlı TV – Resmî Yayınlar

Android TV, telefon ve tablet için canlı TV uygulaması. Yalnız izinli doğrudan yayınlar, resmî YouTube oynatıcısı ve yayıncıların resmî sayfaları kullanılır. Kişisel kullanım içindir.

## APK nasıl üretilir

1. Bu dosyaları GitHub deposunun `main` dalına gönderin (gizli `.github` klasörü dahil).
2. **Actions** sekmesinde "APK" işinin bitmesini bekleyin.
3. **Releases** bölümünden `canli-tv-N.apk` dosyasını indirin.

## TV'ye kurulum

APK'yı USB bellekle TV'ye taşıyıp bir dosya yöneticisiyle açın ve "bilinmeyen kaynaklar" iznini verin.

## Sabit imza (önerilir)

Sabit anahtar olmadan her derleme farklı imzalanır; yeni sürümü kurmadan önce eskisini kaldırmanız gerekir.

```
keytool -genkeypair -keystore canlitv.jks -alias canlitv -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 canlitv.jks
```

Windows PowerShell'de: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("canlitv.jks"))`

Depoda **Settings → Secrets and variables → Actions** altında `SIGNING_KEYSTORE_B64` ve `SIGNING_PASSWORD` sırlarını ekleyin. Anahtar dosyasını depoya koymayın.

## Kanal listesi

Uygulama listeyi bu (herkese açık) deponun `main` dalındaki `channels/channels.json` dosyasından okur. Adres tek yerde tutulur: `gradle.properties` içindeki `channelListUrl`. Uygulamaya anahtar veya parola konmaz. Aynı dosya APK'ya yedek olarak da girer.

Kaynak türleri (`sources[].type`):

| Tür | Nasıl açılır |
|---|---|
| `hls`, `dash`, `mp4` | ExoPlayer. Yalnız `permission.status = allowed`, kanıt adresi ve tarih varsa |
| `youtube` | YouTube'un resmî gömülü oynatıcısı (`/channel/UC…` veya video adresi) |
| `web` (eski adı `web_page`) | Yayıncının resmî sayfası, uygulama içinde, değiştirilmeden. Yalnız kullanıcı seçince açılır; `"openInApp": true` ise kanala basınca açılır |
| `unavailable` | Açılmaz; kullanıcıya bildirilir |

## Oynatıcı mimarisi

- `core-model`: `PlaybackPolicy.options()` bir kanalın açılma yollarını sırayla verir; `PlayError`, `YouTubeRef`, `Qualities` saf Kotlin'dir.
- `core-player`: `PlaybackEngine` arayüzü; `LivePlayer` (Media3), `YouTubePlayer` ve `WebPagePlayer` (ikisi `WebViewEngine` üzerinde).
- Bir uygulama içi kaynak açılmazsa sıradaki (`priority`) kendiliğinden denenir; yayıncı sayfasına kendiliğinden geçilmez.
- Kanal durumu (`ChannelStatus`) cihazda `durum.txt` içinde tutulur. `StreamCheck` oynatmadan denetler; Ayarlar → Yayın Tanılama bunu aynı anda en çok 4 kanal için çalıştırır.
- `app`: tek oynatıcı ekranı, `PlayerScreen`. Kanal veya kaynak değişince eski motor kapatılır (ses dahil), sonra yenisi kurulur.
