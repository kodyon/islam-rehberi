# İslam Rehberi — Android Kotlin

Sürüm 1.1.0 · versionCode 2 · minSdk 28 (Android 9+), targetSdk 35.

## Bu sürümde
- Android 15 edge-to-edge/system bar boşlukları için üst sistem çubuğu boşluğu.
- Daha büyük, ikonlu alt gezinme menüsü; yuvarlatılmış yeşil/altın İslami kartlar ve düğmeler.
- Sensör verisiyle canlı kıble pusulası (rotation vector; cihazda destek yoksa orientation fallback).
- Kalıcı dijital tesbihat sayacı (33+33+33; uygulama kapanıp açılsa da sayı saklanır).
- Aynı applicationId korunmuştur: com.impera.islamrehberi.

## APK güvenliği ve güncelleme
Android'in "bilinmeyen uygulama / tehlikeli olabilir" uyarısını uygulama koduyla kaldırmak doğru veya mümkün değildir. Google Play Protect, dışarıdan yüklenen APK'ları kontrol edebilir. Uyarıyı atlatmaya yönelik değişiklik yapılmamıştır.

Android uygulama güncellemesi için applicationId ve imza sertifikası aynı kalmalıdır. GitHub Actions debug APK'ları runner başına farklı debug anahtarıyla imzalanabilir; bu nedenle eski debug APK üzerine güncelleme kurulumu garanti edilmez. Kalıcı güncelleme için kendi release keystore'unuzu oluşturup GitHub Actions Secrets ile saklayın; keystore'u repoya veya ZIP'e koymayın. Her sürümde versionCode artırılmalıdır. Bu projede versionCode 2 yapılmıştır.
