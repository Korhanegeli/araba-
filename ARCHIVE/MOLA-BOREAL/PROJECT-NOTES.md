# MOLA / Boreal Teknik Devir Notları

Tarih: 28 Aralık 2026

## Amaç
Bu notlar, bu sohbet silinse bile MOLA/Captur çalışmasına daha sonra devam edebilmek için hazırlandı. Tam sohbet metni değil; teknik kararların, referansların ve mevcut durumun özetidir.

## Kullanıcının kendi projesi
- GitHub: https://github.com/Korhanegeli/araba-
- Korhanegeli/araba- public fork; bu yedek için yeni dal: `backup/mola-boreal-2026-12-28`.
- Ana geliştirme dalları arasında `feature/mola-mobile-arm32`, `fix/mola-signing-and-emulator-verification`, `feature/tv-user-playlists`, `feature/captur-mola-launcher` bulunur.
- Ana çalışma dalı ve MOLA'nın mevcut geliştirme dalları bu yedekleme sırasında değiştirilmemelidir.

## Daha önce doğrulanan MOLA referansı
- Android 13 ARM32 Mobile APK, versionName 2.2.2, versionCode 323.
- Package: `me.app.fermataX.debug`.
- Android 13 emülatöründe açılış testi geçmiş referans run: `51131612327`.
- Referans artifact: `17577318700`; bu yedek çalışmasında indirildi.
- İlgili test/log artifact: `17580890234`; bu yedek çalışmasında indirildi.
- Bu Mobile referansı, sonraki denemelerle karıştırılmamalı; yeni APK'lar bunun üstüne kurulum için otomatik olarak uygun kabul edilmemelidir.

## Ek MOLA artifact referansları
- Run `51358796176`, commit `33fa1f0237c2375896982eabb127d76380329a86`.
- Mobile ARM32 artifact `17673696905`.
- Android 29 uyumluluk tanı artifact'i `17674262119`.
- Android 33 uyumluluk tanı artifact'i `17674402467`.
- Bunlar da bu yedekleme sırasında indirildi; workflow Release'e eklenmek üzere yapılandırıldı.

## Araç multimedya bağlamı
- Araç: Renault Captur.
- Multimedya: Android 13; UIS8141E dört çekirdek 1.3 GHz; 4 GB RAM; 64 GB depolama; 1280x720 yatay ekran.
- Kullanıcı hedefi, MOLA/Mobile arayüzünü Android Auto'ya bağımlı olmadan araç ekranında kullanabilmek ve gerçek cihazda güvenli, kararlı çalışan sürüme ulaşmak.
- Fiziksel araçta doğrulanmamış APK'lar test/aday olarak kalmalı; emülatör testi gerçek araç uyumluluğu anlamına gelmez.

## Yayıncı / upstream
Ana kaynak: https://github.com/yazilimvar-design/araba-
Lisans metadata'sında GPL-3.0 görünür.
İlgili depolar:
- https://github.com/yazilimvar-design/mola
- https://github.com/yazilimvar-design/mola-apk
- https://github.com/yazilimvar-design/mola-apk-releases
- https://github.com/yazilimvar-design/mola-plus

## 28 Aralık 2026 tarihinde görülen en yeni yayın
- Tag: `boreal-3.0-build138`
- Yayın zamanı: 2026-12-28 19:11:46 UTC
- Durum: prerelease / ön sürüm.
- Commit: `e9c45050096328547ca94393fd390bf8b7ef4768`
- APK: `Boreal-universal.apk`, 208,261,480 bayt.
- GitHub tarafından bildirilen SHA-256: `e2f3ca1786a76ee062e3160f467f4ee8caf364ab2c6edb7c8a71ef544f937a5c`.
- Aynı sürümün Actions APK artifact'i: `18077332693`.
- İlgili smoke/test artifact'i: `18077429786`.
- Bu ön sürüm arşivlenecek; araçta kurulmuş ve test edilmiş sayılmayacak.

## Son bilinen kararlı yayın
- Tag: `v2.2.3`
- Yayın: 2026-12-14.
- APK: `Boreal.apk`, 159,752,312 bayt.
- SHA-256: `c4a767a6e35600e39d77463e90a3768665093878f6169b420d43abbdb48b54c7`.

## Güvenli çalışma kuralı
1. Android 13'te doğrulanmış MOLA 2.2.2 paketini referans kabul et.
2. Yeni build'leri ayrı isim ve klasörde tut.
3. Her APK için package/version/SDK/ABI/imza/SHA-256 kontrolü yap.
4. Önce emülatörde; sonra kullanıcı onayıyla fiziksel cihazda test et.
5. Yedek branch ve release dosyalarını geliştirme dallarıyla karıştırma.
