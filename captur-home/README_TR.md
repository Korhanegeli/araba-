# MOLA • CAPTUR — araç ana ekranı (ilk prototip)

Bu klasör, ana MOLA medya uygulamasından bağımsız bir Android araç ana ekranı uygulamasıdır. Mevcut MOLA kaynak kodu, imzası ve dağıtılan APK'sı değiştirilmez.

## Mimari

- **Tarmac 0.5.0:** iPhone ile CarPlay bağlantısını yöneten resmî alıcı uygulama. Bu prototip Tarmac'ın APK'sını yeniden derlemez ve içindeki kimlik doğrulama varlıklarını kopyalamaz.
- **MOLA • CAPTUR:** Bu depoda derlenen ana ekran/launcher. Tarmac'ın dışa açtığı `com.shihab.diplay.action.EMBED_MAP` servisine bağlanarak canlı gösterge paneli haritasını kendi ekranında gösterebilir. CarPlay düğmesi Tarmac'ın `CarPlayHostActivity` ekranını açar.
- **MOLA medya uygulaması:** Ayrı kalır. Launcher yüklü MOLA/FermataX uygulamasını bulup açar; IPTV, YouTube ve radyo işlevleri mevcut uygulamada kalır.

### Önemli sınır

Tarmac'ın launcher API'si **tam CarPlay ekranını değil, CarPlay'in gösterge paneli/ikinci harita akışını** ana ekran içine yerleştirir. Tam dokunmatik CarPlay oturumu Tarmac'ın kendi ekranında açılır. Bu nedenle ürün iki ayrı uygulamayla çalışır: resmî Tarmac alıcısı + bizim launcher'ımız. Mevcut MOLA medya uygulaması da ayrı kalır.

## Cihaz koşulları

- Canlı harita gömme özelliği Android 11 / API 30 veya üzerini ister.
- Araç multimedya cihazında resmî Tarmac 0.5.0 kurulu olmalıdır. Beklenen yayın paket adı `com.altair571.tarmac`'tır.
- Tarmac ayarlarında **Share the live map with other launchers** açılmalıdır.
- Harita görüntüsü için CarPlay bağlantısı kurulmalı ve **CarPlay map on instrument cluster** açık olmalıdır.
- Kullanıcının multimedya ekranında Android 13 yazdığı bildirilmiştir; gerçek API seviyesi ADB ile doğrulanmadı. Cihaz üzerinde gerçek bağlantı testi yapılmadan uyumluluk garantisi verilmez.

Tarmac 0.5.0 erken test yayınıdır. Tarmac deposu, bu sürümün belirli araç multimedya ailelerinde gerçek araçta doğrulanmadığını belirtiyor. Bu launcher bağlantı arayüzünü sağlar; Tarmac'ın UIS8141E/MCU donanımında CarPlay'i çalıştırdığını kanıtlamaz.

## Derleme

Depo kökünden:

```bash
./gradlew -p captur-home :app:testDebugUnitTest :app:assembleDebug
```

Windows:

```bat
gradlew.bat -p captur-home :app:testDebugUnitTest :app:assembleDebug
```

APK:

```
captur-home/app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions başarılı olursa aynı APK `captur-mola-launcher-debug` artifact'i olarak yüklenir.

## Kurulum

1. Önce resmî Tarmac APK'sını normal Android yükleyicisiyle kurun.
2. Bu projeden üretilen `app-debug.apk` dosyasını kurun.
3. Android'in Ana ekran/Varsayılan başlatıcı seçiminde **MOLA • CAPTUR** uygulamasını seçin.
4. Tarmac ayarlarında launcher harita paylaşımını açın; sonra Tarmac üzerinden iPhone'u eşleştirip CarPlay bağlantısını kurun.
5. Launcher'daki MOLA MEDYA düğmesi mevcut MOLA uygulamasını açar.

Root, MCU/CAN değişikliği, firmware yüklemesi veya MOLA'nın üzerine yazma gerektirmez.

## Kaynak ve lisans

Bu entegrasyon, Tarmac projesinin yayımladığı launcher entegrasyon protokolünü temel alır:
https://github.com/Altair571/tarmac/blob/main/docs/LAUNCHER_INTEGRATION.md

Tarmac GPL-3.0 lisanslıdır. Tarmac'ın kendisi bu depoya kopyalanmamıştır; resmî alıcı APK'sı ayrı kurulur. Bu depodaki MOLA uygulamasının kendi GPL-3.0 lisans ve telif bildirimleri korunur.
