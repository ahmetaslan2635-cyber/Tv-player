# Aşama 2 – Değişiklik ve test raporu (29.12.2026)

**Durum: Aşama 2 tamamlanmadı.** Kod yazıldı; Android derlemesi, lint, APK ve TV denemesi yapılmadı.

## Değişen dosyalar
| Dosya | Değişiklik |
|---|---|
| core-player/.../LivePlayer.kt (yeni) | Media3 1.11.2 HLS/DASH; 15 sn zaman aşımı, 2 yeniden deneme, yedek kaynak, serbest bırakma |
| core-player/.../PlaybackEngine.kt | Denetim arayüzü ve oynatıcı durumları |
| core-player/build.gradle.kts | Media3 bağımlılıkları |
| core-model/.../PlaybackPolicy.kt | Kanıt adresi (HTTPS) ve tarih doğrulaması; oynatıcı/sayfa/tarayıcı kararı |
| core-model/.../Channel.kt | livePageUrl |
| core-model/.../PlaybackPolicyTest.kt | 7 yeni test |
| app/.../ui/PlayerScreen.kt (yeni) | Tam ekran oynatıcı ve kumanda kontrolleri |
| app/.../ui/PageScreens.kt (yeni) | Uygulama içi sayfa, tarayıcıya geçiş, hata ekranları |
| app/.../ui/CanliTvApp.kt | Büyük kartlar, yer tutucular, boş liste açıklaması, odak dönüşü |
| app/.../TestSamples.kt (yeni) | Açıkça etiketli deneme kaynakları |
| app/.../MainActivity.kt, AndroidManifest.xml, build.gradle.kts | İnternet izni, sürüm 0.2.0 |
| gradle/libs.versions.toml, README.md | Sürümler, TV test listesi |

## Test sonuçları
| Kontrol | Sonuç |
|---|---|
| core-model birim testleri (14) | Geçti (yerel Kotlin 2.0.21 derleyicisiyle) |
| Kotlin sözdizimi taraması | Sözdizimi hatası görülmedi (tür denetimi değil) |
| Android derlemesi, lint, APK | Çalıştırılmadı |
| GitHub Actions | Çalıştırılmadı (depoya erişim yok) |
| Deneme yayın adreslerinin açılması | Denenmedi |
| TV denemesi | Yapılmadı |

## Bilinen sınırlar
- Gerçek kanal yok. JSON listesi ve eşitleme sonraki aşamada.
- Uzak logo yükleme yok; her kartta baş harfli yer tutucu var.
- Boş Son izlenenler, Favoriler ve Popüler satırları gizlendi; özellikleri gelince dönecek.
- Deneme kaynakları yayıncıların geliştirici testi için yayımladığı örnekler; Apple sayfasında açık bir lisans metni yok.

## İmza
TV'deki APK yerel anahtarla imzalandı. Aynı anahtar GitHub sırlarına eklenmezse yeni APK'yı kurmadan önce eskisini kaldırın.
