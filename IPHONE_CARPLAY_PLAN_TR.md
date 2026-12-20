# iPhone 13 / CarPlay uyumluluk planı

Durum: Araştırma ve cihaz uyumluluğu doğrulama aşaması. Bu belge, MOLA'nın mevcut davranışını değiştirmez.

## Mevcut MOLA mimarisi

- MOLA'nın Android Auto varyantında Android Auto medya/projection hizmetleri bulunur.
- MOLA'nın ekran yansıtması Android MediaProjection tabanlıdır; iPhone ekranını almaz.
- Bu yansıtma özelliği uzaktan dokunmatik kontrol veya iPhone ses aktarımı sağlamaz.
- Dolayısıyla iPhone 13 ile CarPlay, mevcut MOLA yansıtma koduna küçük bir ayar eklenerek etkinleştirilemez.

## Önerilen mimari

İlk aşamada CarPlay alıcısını MOLA'dan ayrı bir Android uygulaması olarak değerlendirmek gerekir. Böylece:
- MOLA'nın TV/IPTV, YouTube, tarayıcı, radyo, podcast ve mevcut Android Auto işlevleri korunur.
- CarPlay uygulaması iPhone 13'ün görüntü, dokunma, ses ve navigasyon oturumunu ayrı yönetir.
- Gerçek cihaz uyumluluğu kanıtlanmadan MOLA'nın AndroidManifest, paket kimliği, imza, medya servisleri veya dashboard kodu değiştirilmez.

## Araştırılan aday: Tarmac

Resmî proje: https://github.com/Altair571/tarmac
Resmî 0.5.0 yayını: https://github.com/Altair571/tarmac/releases/tag/v0.5.0
Resmî APK: https://github.com/Altair571/tarmac/releases/download/v0.5.0/Tarmac-0.5.0.apk

Araştırma notları:
- Proje, Android araç ekranını iPhone için kablolu/kablosuz CarPlay alıcısı yapmayı hedefliyor; uygulama Android üniteye kurulur, iPhone'a kurulmaz.
- Android 7.0+ gereksinimi belirtiliyor. MOLA'nın min SDK'sı Android 9 (API 28); bu, MOLA'nın çalıştığı Android sürümü için yeterli olabilir ama araç ünitesinin donanım/firmware uyumluluğunu kanıtlamaz.
- 0.5.0 erken test yayınıdır. Proje yazarı, önceki 0.4.0 sürümünü iPhone ile Android telefonda test ettiğini; DUDU/FYT araç ünitelerinde henüz doğrulamadığını, 0.5.0 ekranlarını emülatörde kontrol ettiğini belirtiyor.
- CarPlay sertifikasyonu Apple tarafından verilmiş değildir. Yayın APK'sı deneysel aksesuar kimliği içerir; gelecekte iOS güncellemesi bağlantıyı bozabilir.
- Kaynaktan üretilen sıradan APK, gerekli aksesuar kimliği olmadan tek başına CarPlay kimlik doğrulamasını tamamlayamaz. Kimlik/özel anahtar üretme, kopyalama veya projeye gömme bu çalışmanın kapsamı değildir.
- Aynı anda yalnızca bir telefon projeksiyon uygulaması çalıştırılmalıdır. Ünite üzerinde ZLink/TLink gibi fabrika uygulaması varsa test sırasında çakışma ihtimali vardır; mevcut uygulama kaldırılmamalı, yalnızca güvenli şekilde kapatılarak denenmelidir.

## Araçta doğrulama kapısı

Aşağıdaki bilgiler görülmeden MOLA kaynak koduna CarPlay entegrasyonu yapılmayacak:
1. Android ünite marka/modeli ve MCU/firmware bilgisi.
2. Android sürümü ve derleme numarası.
3. İşlemci/SoC ve RAM bilgisi.
4. Mevcut CarPlay uygulamasının adı (ZLink, TLink, AutoKit veya başka).
5. USB bağlantı noktalarının veri destekleyip desteklemediği ve ünitenin kendi Wi-Fi/hotspot davranışı.

Bu bilgiler araç park halindeyken Android Ayarlar > Cihaz hakkında bölümünden alınmalıdır. Gerekirse ekran fotoğrafı yeterlidir.

## Kontrollü test sırası

1. Mevcut MOLA ve araç uygulamalarının sürümlerini/ayarlarını not et; yedeklenemeyen ayarları silme.
2. Tarmac'ın resmî yayını ve SHA-256 dosyası doğrulanır.
3. Ünite Android sürümü, ABI, Wi-Fi/Bluetooth yonga seti ve üretici firmware uyumu kontrol edilir.
4. Yalnızca park halindeyken, MOLA kaldırılmadan ve sistem uygulamaları devre dışı bırakılmadan ayrı uygulama olarak test edilir.
5. Önce kablolu veri USB bağlantısı veya ünite hotspot'u gibi donanımın gerçekten desteklediği tek bağlantı yöntemi denenir.
6. Bağlantı, dokunmatik, mikrofon/Siri, çağrı sesi, medya sesi, navigasyon sesi, direksiyon tuşları, geri görüş kamerasına geçiş ve uyku/uyanma davranışları ayrı ayrı kaydedilir.
7. Sorun veya uyumsuzluk varsa test durdurulur; MOLA'nın mevcut sürümüne geri dönülür.

## Şu anki karar

Şu aşamada MOLA'nın kaynak koduna CarPlay alıcısı eklenmeyecek. Önce araç ünitesinin gerçek donanım/firmware bilgisi alınacak ve ayrı CarPlay alıcısının uyumluluğu doğrulanacak. Başarılı gerçek araç testi olmadan çalışan APK veya tam entegrasyon iddiası yapılmayacak.

Bu belge yalnızca araştırma planıdır; APK üretildiği veya araçta test edildiği anlamına gelmez.
