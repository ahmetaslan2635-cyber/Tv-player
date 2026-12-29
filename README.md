# Canlı TV – Resmî Yayınlar

Android TV için, yalnız izni doğrulanmış yasal yayınları oynatan uygulama. Kişisel kullanım içindir.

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

## Aşama 2: Axen TV test listesi

Deneme kartları gerçek kanal değildir.

- [ ] Ana ekranda büyük kartlar görünüyor; seçili kart koltuktan kolayca seçiliyor
- [ ] HLS denemesi: yükleniyor göstergesi, ardından görüntü ve ses
- [ ] DASH denemesi: görüntü ve ses
- [ ] Kontroller 5 saniyede gizleniyor; OK veya yön tuşuyla geri geliyor
- [ ] Duraklat / Oynat çalışıyor
- [ ] Geri: önce kontroller gizleniyor, ikinci basışta ana ekran; odak aynı kartta
- [ ] Oynarken interneti kesin: hata mesajı ve "Yeniden dene" çıkıyor; internet gelince çalışıyor
- [ ] Hata denemesi: yaklaşık yarım dakika içinde hata mesajı (kilitlenme yok)
- [ ] İzinsiz kaynak: oynatılmıyor, nedeni yazıyor
- [ ] Uygulama içi sayfa: açılıyor (example.com), Geri ile dönülüyor
- [ ] Tarayıcıda sayfa: tarayıcı açılıyor veya "tarayıcı bulunamadı" uyarısı çıkıyor
- [ ] Oynarken Ana Ekran tuşuna basın: ses kesiliyor; uygulamaya dönünce yayın yeniden açılıyor
