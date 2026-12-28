# MOLA / BOREAL — Kalıcı Yedekleme

Bu dal, yayıncıdaki MOLA/Boreal kaynak deposunu, sürüm APK'larını, test çıktılarını ve proje devretme notlarını korumak için ayrılmıştır. Mevcut `main`, `feature/mola-mobile-arm32` ve diğer geliştirme dallarına dokunulmamıştır.

## Yedekleme yöntemi
- Tam upstream Git referansları ve commit geçmişi Git bundle olarak GitHub Release varlığına yedeklenir.
- Bu hesabın kendi araba- deposu da ayrı Git bundle olarak saklanır.
- En yeni Boreal prerelease APK, en son kararlı APK, APK güvenlik/sha/imza metadata'sı, ilgili Actions APK/test arşivleri ve MOLA'nın Android 13 referans paketleri Release varlıklarına eklenir.
- Manifest ve teknik proje notları bu dalda normal Git dosyaları olarak kalır.

## Önemli
- Bu dal `backup/mola-boreal-2026-12-28` adında ayrı bir yedek dalıdır; uygulama kaynak kodunun mevcut dallarını değiştirmez.
- Yayıncıdaki en yeni build 138 (28 Aralık 2026) bir **ön sürümdür**. Arşivlemek, araca kurulmasını tavsiye ettiğimiz anlamına gelmez.
- Önceden Android 13 emülatöründe açılışı doğrulanmış MOLA 2.2.2 Mobile ARM32 referansı ayrı korunur; yeni Boreal APK'ları onun yerine geçmez.
- Bu GitHub deposu herkese açıktır (public). Bu dala ve Release'e eklenenler de herkese açık olacaktır.
- Sohbetin birebir tam dökümü dışa aktarılmamıştır; bunun yerine MOLA projesinin teknik devir notları ve ilgili GitHub kimlikleri kaydedilmiştir.

## Release
Workflow başarılı olursa `backup-mola-boreal-2026-12-28` isimli GitHub Release içinde bundle ve APK/test dosyaları bulunur.
