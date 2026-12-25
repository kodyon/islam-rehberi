# İslam Rehberi — Kotlin Android başlangıç projesi

- Android Studio / GitHub Actions ile APK üretmek için hazırlanmıştır.
- Minimum Android: 9 (API 28), hedef API 35.
- Paket: `com.impera.islamrehberi`
- Namaz vakitleri AlAdhan API üzerinden, cihazın son bilinen konumuna göre çekilir.
- Konum, bildirim ve kesin alarm izinleri çalışma sırasında istenir.
- Bildirimler kilit ekranında görünecek şekilde ayarlanır.
- Kıble yönü hesaplaması ve cihaz yön sensörü, abdest, tesbihat ve dua sayfaları vardır.

## Önemli doğruluk ve Android kısıtları
1. Android, uygulama zorla durdurulduğunda veya üretici pil tasarrufu uyguladığında alarmları kısıtlayabilir. Kullanıcı uygulamayı Ayarlar > Pil bölümünde kısıtlamasız yapmalıdır. Uygulamayı son uygulamalardan kaydırarak kapatmak ile Ayarlar'dan zorla durdurmak aynı şey değildir.
2. Android 12+ kesin alarm izni ve Android 13+ bildirim izni kullanıcı onayına bağlıdır. İzin reddedilirse dakikası dakikasına bildirim garantisi verilemez.
3. Bu ilk sürüm arka planda sürekli çalışan servis yerine AlarmManager kullanır; pil tüketimini azaltır. Yeniden başlatma sonrası otomatik tekrar planlama için uygulama açılışında vakitlerin yenilenmesi gerekir; BootReceiver sonraki geliştirme adımında kalıcı konum/vakit kaydından planlama yapacak şekilde tamamlanmalıdır.
4. Ezan ses kaydı telif/lisans açısından uygun olmalıdır. Bu projede telifli bir kayıt gömülü değildir; `app/src/main/res/raw/adhan.mp3` içine kullanım hakkına sahip olduğunuz yaklaşık 10 saniyelik ses dosyasını ekleyip `AdhanSoundReceiver` içindeki sistem sesi yerine MediaPlayer ile oynatabilirsiniz.
5. Namaz rekâtları ve dini metinler bilgilendirme amaçlıdır; mezhep ve yerel dinî otoriteye göre farklılık olabilir. Yayına almadan önce yetkin bir din görevlisine kontrol ettirin.
6. Hava durumu, resmî kandil/bayram geri sayımı ve tam günlük dua kütüphanesi bu başlangıç sürümünde örnek/yer tutucu içeriktir; canlı servis ve doğrulanmış içerik entegrasyonu gerekir.

## GitHub Actions
`.github/workflows/android.yml` dosyası push sonrası debug APK üretir. GitHub > Actions sekmesinden artefaktı indirebilirsiniz.
