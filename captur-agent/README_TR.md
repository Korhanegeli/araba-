# Captur Derin Teşhis Ajanı

Bu uygulama Renault Captur multimedya ünitesinde Android'in normal uygulamalara açtığı arayüzlerle salt-okunur envanter ve teşhis raporu üretir.

## Neleri toplar?
- Android sürümü/API seviyesi, üretici/model/cihaz/ürün, build fingerprint ve güvenlik yaması
- ABI/mimari, CPU çekirdekleri ve erişilebilen CPU bilgileri, RAM ve depolama
- Ekran çözünürlüğü, yoğunluk, yenileme hızı ve yön
- Sensör envanteri
- Bluetooth durumu ve izin verilirse eşleşmiş cihaz adları
- Aktif ağ türü; özel ağ kimlikleri rapora yazılmaz
- USB cihazlarının VID/PID ve sınıf bilgileri
- Kurulu paketler, sürümler ve özellikle araç/CAN/MCU/OBD/Tarmac/MOLA ile ilişkili uygulamalar
- Erişime açık sistem servisleri, seçilmiş sistem özellikleri, seri/TTY/USB/CAN aygıt düğümlerinin adları
- Bilinen Captur referanslarıyla karşılaştırma (önceden paylaşılan değerler ayrı olarak etiketlenir)

## Önemli sınırlar
- Standart Android uygulaması, üreticiye özel CANBUS kutusunun iç protokolünü otomatik olarak bilemez. CAN hattını dinlemek için multimedyanın CAN servisinin belgelenmiş API'si veya uyumlu bir CAN/OBD arayüzü ve protokol gerekir.
- Uygulama CAN hattına veri göndermez, ECU'ları sorgulamaz, ayar değiştirmez, dosya silmez, root istemez ve mevcut MOLA/Tarmac uygulamalarına dokunmaz.
- Android'in koruduğu loglar, root/izin isteyen servisler ve üreticiye özel MCU alanları raporda "erişim yok / doğrulanamadı" olarak görünür.
- Bluetooth eşleştirme adları için Android 12+ cihazlarda Bluetooth izni istenir. İzin verilmezse bu bölüm atlanır.
- USB'ye kendiliğinden çalışan bir autorun dosyası koyulamaz. APK, multimedya ekranından kullanıcı tarafından başlatılır.

## Rapor alma
Uygulamada **TAM TARAMA** başlatılır. Tarama bitince **RAPORU DIŞA AKTAR** düğmesiyle metin raporu kaydedilir. Raporu bu sohbetten paylaşarak sistem/uyumluluk incelemesi yapılabilir.

Bu ilk sürüm teşhis/keşif sürümüdür; araca uygunluk veya gerçek CAN haberleşmesi garanti iddiası taşımaz.
