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

## Kanal listesi

Bu depo özel kalır. Uygulama listeyi ayrı ve **herkese açık** `tv-player-kanallar` deposundaki `channels/channels.json` dosyasından okur.

1. GitHub'da **New repository**: ad `tv-player-kanallar`, görünürlük **Public**, "Add a README" işaretli.
2. **Add file → Create new file**: ad `channels/channels.json`, içine bu depodaki aynı dosyanın içeriği. **Commit** (`main` dalı).
3. Adresi gizli pencerede açın; JSON görünmeli.

Adres tek yerde tutulur: `gradle.properties` içindeki `channelListUrl`. Uygulamaya anahtar veya parola konmaz.

Liste değiştirmek için **açık depodaki** dosyayı düzenleyin. Bu depodaki kopya yalnız APK'ya giren yedektir: hiç liste indirilememişse gösterilir.

**Liste erişimi** adlı Actions işi adresi kimliksiz indirip doğrular; açık depo oluşturulana kadar başarısız görünür.
