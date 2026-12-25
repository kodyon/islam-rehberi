# İslam Rehberi 1.3.0

- İnternet ve ağ durumu izinleri eklendi; namaz vakitleri Aladhan API üzerinden alınır.
- Alınan vakitler yerel tercihlere kaydedilir.
- Kalıcı foreground bildiriminde sıradaki vakit ve kalan süre gösterilir; servis dakikada bir günceller.
- Ana ekrandaki manuel yenile/izin kontrol butonları kaldırıldı.
- Gradle Kotlin DSL dosyası temiz biçimde yeniden yazıldı.
- applicationId aynı: com.impera.islamrehberi. versionCode 4.

Not: Bildirim servisi, Android'in foreground service ve bildirim izinlerine tabidir. Üretici pil optimizasyonları ve kullanıcı tarafından bildirim kapatma davranışı etkileyebilir. Sessiz mod otomasyonu bu sürüme dahil değildir; Android Rahatsız Etmeyin erişimi ve kullanıcının açık izni gerektirir.
