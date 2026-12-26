# Captur Derin Teşhis Ajanı 1.1.0

Dosya kaydetme gerektirmeyen, tam raporu teybin ekranında sayfalara bölerek gösteren sürüm. Android dosya seçicisi veya USB yazma izni kullanmaz. Android uygulama kimliği: `com.korhanegeli.capturdiagnostic.screenreport`.

Bu araç yalnız MOLA veya Tarmac için değildir. Araç multimedya ünitesinin Android tarafından görünür kıldığı kaynakları proje adı ayırt etmeden toplar. Ayrıca uyumlu bir ELM327 Bluetooth Classic OBD-II adaptörü eşleştirildiğinde standart EOBD/OBD-II üzerinden erişilebilen araç verilerini salt-okunur olarak alır.

## Multimedya / Android raporu
- Android sürümü/API, üretici/model/board/hardware/build fingerprint ve güvenlik yaması
- ABI/mimari, CPU çekirdek sayısı, erişilebilen CPU/proc/sysfs verileri, RAM ve depolama
- Ekran çözünürlüğü, yoğunluğu, yönü ve yenileme hızı
- Görünür sensörler, giriş aygıtları ve ses aygıtları
- Aktif ağ taşıyıcıları ve bant genişliği; kişisel ağ kimlikleri rapora yazılmaz
- Bluetooth adaptör durumu ve izin verilirse eşleştirilmiş cihaz adları
- USB cihaz envanteri, VID/PID ve sınıf bilgileri
- Android sistem özellikleri ve paylaşılan kütüphaneler
- Görünür tüm kurulu uygulamalar: paket adı, sürüm, target SDK, kurulum/güncelleme zamanı, istenen izinler, servisler, receiver'lar ve provider'lar
- Android'in listelemeye izin verdiği tüm sistem servisleri
- SELinux modu, ekran yöneticisi ölçüleri ve varsayılan HOME/launcher çözümlemesi
- Window/display, çalışan servis, ses yönlendirme ve Bluetooth profil dökümlerinden yalnızca ilgili satırlar
- Son sınırlı logcat kaydından yalnızca araçla ilişkili eşleşmeler; ham log kaydedilmez
- /dev altındaki TTY/CAN/MCU benzeri düğümlerin yalnızca varlık, okunabilirlik ve yazılabilirlik durumu
- getprop, /dev, /sys, /proc, TTY, USB, I2C, SPI, platform bus ve kernel modül izlerinden erişilebilir donanım ipuçları
- Bilinen Captur donanım referanslarıyla karşılaştırma. Önceden kullanıcı tarafından verilen değerler canlı keşiften ayrı gösterilir.

## Araç / OBD raporu
- ELM327 uyumlu Bluetooth Classic SPP adaptörüne bağlantı (önceden Android Bluetooth ayarlarında eşleştirilmiş olmalı)
- Desteklenen OBD PID haritalarının sorgulanması
- Mevcut güç aktarma verileri: ECU destekliyorsa motor devri, hız, soğutma suyu sıcaklığı, yük, gaz kelebeği, hava sıcaklığı/akışı, yakıt seviyesi, voltaj ve ilgili standart PID'ler
- Freeze-frame (arıza anı) kayıtlarından standart PID'ler
- Kayıtlı, bekleyen ve kalıcı emisyon arıza kodları
- On-board monitor test sonuçları
- VIN ve ECU kalibrasyon kimlikleri (araç/ECU destekliyorsa)
- Adaptörün bildirdiği OBD protokolü ve desteklenmeyen sorgular

## Kesin güvenlik sınırı
OBD ekranındaki araç isteği listesi sabit bir salt-okunur beyaz listedir. İlk sürümde yalnızca standart bilgi okuma servisleri kullanılır: Mode 01/02/03/06/07/09/0A. Mode 04 (arıza/öğrenilmiş değer silme), Mode 08 (bileşen kontrolü), ECU yazma/kodlama, adaptasyon, güvenlik erişimi, rutin/aktüatör testi ve sıfırlama istekleri bulunmaz. Bilinmeyen istekler engellenir.

Bu tarama diagnostic soket üzerinden ECU'ya bilgi talebi gönderir; fakat herhangi bir ayarı değiştirmez veya arıza kodunu silmez. Arıza kodları raporda aynen korunur. ECU'dan desteklenmeyen PID yanıtı almak tek başına arıza demek değildir.

## OBD'nin sınırları
Standart EOBD/OBD-II ağırlıklı olarak motor ve emisyonla ilgili standart verilere erişir. ABS, airbag, gövde kontrol modülü (BCM), direksiyon, klima, şanzıman ve diğer üreticiye özgü ECU'lar için Renault'ya özgü servis/protokol ve uygun arayüz gerekebilir. Bu birinci sürüm bu ECU'lara rastgele/üreticiye özel komut göndermez. Multimedya raporu üzerinde ilgili servisler ve bağlantı noktaları araştırılır; erişim yolu doğrulanmadan genişletilmiş sorgu başlatılmaz.

## Diğer sınırlar ve gizlilik
- Root, üretici imtiyazı veya gizli sistem izinleri gerektiren bilgiye erişmeye çalışmaz; erişilemeyen alanlar açıkça belirtilir.
- CANBUS adında paket/servis/port veya kernel modülü bulmak, CAN mesajlarının okunabildiği anlamına gelmez. Gerçek CAN sinyalleri için multimedyanın üretici CAN/MCU API'si veya uyumlu CAN arayüzü ve protokol gerekir.
- Bu sürüm CAN hattına doğrudan rastgele veri göndermez; OBD ekranı dışındaki tarama araç sistemine istek göndermez.
- VIN, seri numarası, IMEI, MAC, IP, SSID, BSSID, Bluetooth adresi ve loglarda görülebilen parola/token benzeri alanlar gizlilik için rapordan ayıklanır.
- Logcat yalnızca kısa, son kayıt aralığında okunur; araçla ilişkili eşleşen satırlar seçilir. Ham sistem günlüğü rapora eklenmez. Android izin vermezse bölüm boş/erişilemez olarak raporlanır.
- Bluetooth eşleştirme adlarını ve OBD adaptörünü okuyabilmek için Android 12+ üzerinde Bluetooth bağlantı izni gerekir.
- USB belleğe kendiliğinden çalışan autorun dosyası konulamaz. APK multimedya ekranından kullanıcı tarafından açılır.

## Kullanım
1. Multimedya raporu için TAM TARAMA BAŞLAT düğmesine basılır.
2. Araç verileri için uyumlu OBD adaptörü araçtaki OBD soketine takılır, Bluetooth ayarlarından eşleştirilir.
3. Ajan içinden ARAÇ OBD-II / MOTOR TEŞHİSİ seçilir, eşleştirilmiş adaptör seçilir ve SADECE OKUMA TARAMASINI BAŞLAT düğmesine basılır.
4. TAM TARAMA bittikten sonra `RAPORU EKRANDA İNCELE` düğmesine basılır. Rapor sayfalara bölünür. `ÖNCEKİ` ve `SONRAKİ` düğmeleriyle sayfalar arasında ilerlenir; istenen sayfanın fotoğrafı çekilip sohbete gönderilir. Hiçbir dosya seçici veya USB kayıt işlemi gerekmez.

Bu bir teşhis/keşif aracıdır; henüz aracın tüm ECU'larını veya tüm CAN sinyallerini okuyabildiği iddia edilmez. Daha geniş Renault ECU teşhisi ancak uygun adaptör ve üretici protokolü doğrulandıktan sonra, yalnızca okuma komutlarıyla geliştirilir.

## Ekrandan rapor inceleme (1.1.0)
- Tam tarama bittikten sonra `RAPORU EKRANDA İNCELE` düğmesine basılır.
- Rapor, okunabilir uzunlukta sayfalara bölünür. `ÖNCEKİ` ve `SONRAKİ` düğmeleriyle ilerlenir; her sayfada sayfa numarası gösterilir.
- Fotoğraf çekmek için rapor ekranı açık bırakılır; sayfa sayfa fotoğraflar bu sohbete gönderilebilir.
- Rapor görünümünde diğer düğmeler gizlenerek okuma alanı büyütülür. `ÖZETE DÖN` ile normal ekrana geçilir.

## APK'yı USB belleğe aktarma
1. GitHub Actions'ta `captur-screen-report-1.1.0` adlı başarılı derleme çıktısının (artifact) indirilmesi gerekir.
2. İndirilen ZIP arşivi bilgisayarda açılır; içindeki APK dosyası USB belleğe kopyalanır.
3. USB bellek multimedya ünitesine takılır ve APK dosyası dosya yöneticisinden açılarak kurulur.
4. Android güvenlik uyarısı verirse yalnızca bu dosya yöneticisi için bilinmeyen uygulama yükleme izni açılır; kurulumdan sonra izin kapatılabilir.
5. Uygulama adı `Captur Derin Teşhis 1.1.0`, paket kimliği `com.korhanegeli.capturdiagnostic.screenreport` olmalıdır. Doğrulama yapılmadan farklı sürüm kurulmaz.
