# Captur Derin Teşhis Ajanı

Bu araç yalnız MOLA veya Tarmac için değildir. Araç multimedya ünitesinin Android tarafından görünür kıldığı kaynakları proje adı ayırt etmeden toplar. Aynı rapor MOLA, Tarmac, CarPlay, navigasyon, radyo, kamera, ses, Bluetooth veya daha sonra kurulacak farklı projelerin incelenmesinde kullanılabilir.

## Rapor kapsamı
- Android sürümü/API, üretici/model/board/hardware/build fingerprint ve güvenlik yaması
- ABI/mimari, CPU çekirdek sayısı, erişilebilen CPU/proc/sysfs verileri, RAM ve depolama
- Ekran çözünürlüğü, yoğunluğu, yönü ve yenileme hızı
- Tüm görünür sensörler, giriş aygıtları ve ses aygıtları
- Aktif ağ taşıyıcıları ve bant genişliği; kişisel ağ kimlikleri rapora yazılmaz
- Bluetooth adaptör durumu ve izin verilirse eşleştirilmiş cihaz adları
- USB cihaz envanteri, VID/PID ve sınıf bilgileri
- Android sistem özellikleri ve paylaşılan kütüphaneler
- Görünür tüm kurulu uygulamalar: paket adı, sürüm, target SDK, kurulum/güncelleme zamanı, istenen izinler, servisler, receiver'lar ve provider'lar
- Android'in listelemeye izin verdiği tüm sistem servisleri
- getprop, /dev, /sys, /proc, TTY, USB, I2C, SPI, platform bus ve kernel modül izlerinden erişilebilir donanım ipuçları
- Bilinen Captur donanım referanslarıyla karşılaştırma. Önceden kullanıcı tarafından verilen değerler canlı keşiften ayrı gösterilir.

## Önemli sınırlar
- Android'in normal uygulama arayüzleriyle görünür olan veriler toplanır. Root, üretici imtiyazı veya gizli sistem izinleri gerektiren bilgiye erişmeye çalışmaz; bunu raporda açıkça erişilemedi olarak belirtir.
- CANBUS adında paket/servis/port veya kernel modülü bulmak, CAN mesajlarının okunabildiği anlamına gelmez. Gerçek araç sinyalleri için multimedyanın üretici CAN/MCU API'si, belgelenmiş seri protokolü veya uyumlu harici CAN/OBD adaptörü gerekir.
- Bu sürüm CAN hattına hiçbir veri göndermez, ECU'ları sorgulamaz, kodlama/ayar değiştirmez, root istemez, dosya silmez ve yüklü MOLA/Tarmac/başka uygulamalara dokunmaz.
- VIN, seri numarası, IMEI, MAC, SSID gibi tekilleştirici alanlar gizlilik için rapordan ayıklanır.
- Bluetooth eşleştirme adlarını okuyabilmek için Android 12+ üzerinde izin gerekir. İzin reddedilirse diğer bölümler çalışmaya devam eder.
- USB belleğe kendiliğinden çalışan autorun dosyası konulamaz. APK multimedya ekranından kullanıcı tarafından açılır.

## Kullanım
1. APK multimedya cihazına kurulur ve kullanıcı tarafından açılır.
2. TAM TARAMA BAŞLAT düğmesine basılır.
3. Tarama bitince RAPORU USB / DOSYAYA KAYDET seçilir.
4. Dosya seçim ekranında USB belleğin ana klasörü seçilir.
5. Oluşan TXT raporu bu sohbete yüklenir. Rapor üzerinden uygulama uyumluluğu, servis eşleşmeleri, mimari/API uyuşmazlıkları ve CAN erişim yolu değerlendirilir.

Bu bir teşhis/keşif ajanıdır; henüz araçtaki CANBUS kutusunun her sinyalini okuyabildiği iddia edilmez. Canlı araç verisine geçiş ancak donanım/protokol tespitinden sonra yapılır.
