# Reels Limit

Instagram **Reels** ve YouTube **Shorts** için günlük süre limiti koyan, sade bir Android uygulaması.
Instagram'ın ve YouTube'un geri kalanı (mesajlar, akış, arama, normal videolar) olduğu gibi çalışmaya devam eder.

## Ne yapar?

- Erişilebilirlik servisi yalnızca `com.instagram.android` ve `com.google.android.youtube` uygulamalarını dinler.
- Reels/Shorts ekranındayken saniye sayar; ekrandan çıkınca, uygulama değişince veya ekran kapanınca sayım durur.
- Instagram ve YouTube **toplam tek limitten** düşer. Sayaç her gece 00:00'da sıfırlanır.
- Limit dolunca otomatik **Geri** (gerekirse 2 kez), olmazsa **Ana ekran** yapar ve "Bugünlük Reels/Shorts limitin doldu" mesajını gösterir. O gün tekrar girersen her seferinde atılırsın.
- Limit seçenekleri: 5, 10, 15, 20, 30, 45, 60 dk. Limit değişikliği hemen geçerli olur; artırırken onay diyaloğu çıkar.
- Veriler yalnızca cihazda (SharedPreferences) tutulur, internet izni yoktur.

Hedef: Samsung Galaxy A72, Android 14 (One UI 6.1) — minSdk 26, targetSdk 34.

## Kurulum

1. **APK'yı indir:** GitHub'da bu reponun **Releases** bölümüne gir (sağ taraf), en son sürümdeki `reels-limit.apk` dosyasını telefona indir.
2. **Bilinmeyen kaynaklardan kurulum izni:** APK'yı açarken çıkan uyarıda "Ayarlar"a dokunup tarayıcın/dosya yöneticin için *Bu kaynaktan izin ver*'i aç, sonra kurulumu tamamla.
3. **Kısıtlı ayarlara izin ver:** Ayarlar > Uygulamalar > Reels Limit > ⋮ (sağ üst) > **"Kısıtlı ayarlara izin ver"**. (Android 13+ yandan yüklenen uygulamalarda erişilebilirlik bu adımdan önce kapalı kalır.)
4. **Erişilebilirliği aç:** Ayarlar > Erişilebilirlik > Yüklü uygulamalar > Reels Limit > aç.
5. **Pili sınırsız yap:** Ayarlar > Uygulamalar > Reels Limit > Pil > **"Sınırsız"**. (One UI servisi arka planda öldürmesin diye.)

Sonra uygulamayı açıp günlük limitini seç.

📹 Kurulum videosu: [docs/kurulum.mp4](docs/kurulum.mp4) <!-- videoyu docs/kurulum.mp4 olarak ekle veya bu linki değiştir -->

## Algılama bozulursa

Instagram/YouTube güncellenince ekran öğelerinin id'leri değişebilir. Böyle olursa:

1. Uygulama ana ekranında **"Reels Limit" başlığına 7 kez dokun** → gizli debug modu açılır.
2. Instagram/YouTube'da Reels/Shorts'a gir, sonra Reels Limit'e dön. Listede servisin gördüğü view-id'ler çıkar (aynı zamanda `adb logcat -s ReelsLimit` ile de görülür).
3. **Paylaş** ile listeyi gönder; ya da kendin bak ve `app/src/main/java/com/reelslimit/app/Detectors.kt` içindeki listeleri güncelle.

## Mesajları değiştirmek

Tüm metinler `app/src/main/java/com/reelslimit/app/Messages.kt` içinde liste olarak durur.

## Derleme

GitHub Actions her push'ta APK derler (`.github/workflows/build.yml`). `main`'e yapılan her push'ta APK, `reels-limit.apk` adıyla `v1.0.<çalıştırma no>` etiketli bir GitHub Release'e yüklenir ve "latest" işaretlenir. Yerelde:

```
./gradlew assembleDebug
```

## Sabit imza anahtarı (silmeden güncelleme için)

Her derlemede AYNI anahtar kullanılmazsa Android, yeni APK'yı eski uygulamanın üstüne kurmaz (önce silmen gerekir ve veriler gider). Bunun için bir kez keystore oluşturup GitHub Secrets'a ekle:

1. Keystore oluştur (bilgisayarında, JDK ile gelen `keytool`):
   ```
   keytool -genkeypair -v -keystore release.keystore -alias reelslimit \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
   Sorulan parolaları not al. **`release.keystore` dosyasını kaybetme ve repoya ekleme.**
2. Base64'e çevir:
   - Linux: `base64 -w 0 release.keystore > keystore.b64`
   - macOS: `base64 -i release.keystore -o keystore.b64`
   - Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.keystore")) | Out-File keystore.b64`
3. GitHub'da repo > **Settings > Secrets and variables > Actions > New repository secret** ile şu 4 secret'ı ekle:
   - `KEYSTORE_BASE64` → `keystore.b64` dosyasının içeriği
   - `KEYSTORE_PASSWORD` → keystore parolası
   - `KEY_ALIAS` → `reelslimit` (yukarıdaki alias)
   - `KEY_PASSWORD` → anahtar parolası
4. Bir sonraki push'tan itibaren APK bu anahtarla imzalanır. Secret'lar yoksa derleme yine çalışır ama debug anahtarıyla imzalar ve Actions'ta uyarı verir.

Not: İmza anahtarını sonradan değiştirirsen mevcut kurulumu bir kez silip yeniden kurman gerekir.
