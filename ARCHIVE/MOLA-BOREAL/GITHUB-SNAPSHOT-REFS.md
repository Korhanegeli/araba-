# GitHub yedek referansları

Oluşturulma: 28 Aralık 2026

Bu dosya, aynı repository içinde kaynak sürümleri için oluşturulan koruma dallarını listeler. Kaynak kodun içeriği, her dalın commit SHA'sına bağlıdır; bunlar yalnızca metin bağlantısı değil, GitHub'daki gerçek branch referanslarıdır.

## Yayıncıdaki 26 upstream dalının koruma kopyaları

Her kaynak dal için `archive/upstream/<dal-adı>` adında bir branch açıldı ve yayıncıdaki aynı head commit SHA'ya bağlandı:

- boreal
- boreal-akici
- boreal-akici2-a
- boreal-akici2-b
- boreal-akici2-c
- boreal-akici2
- boreal-ana2
- boreal-asistan
- boreal-bolme
- boreal-deney
- boreal-ekran
- boreal-hata
- boreal-kaldir
- boreal-kurulum
- boreal-mediatile
- boreal-muzik
- boreal-oyun
- boreal-sade
- boreal-sinema
- boreal-tasarim
- boreal-test-akici
- boreal-test-yt
- boreal-youtube
- boreal-yt2
- deneme-tani
- main

## Yayıncı tag/etiket commit korumaları

- `archive/upstream-tags/boreal-3.0-build100`
- `archive/upstream-tags/boreal-3.0-build114`
- `archive/upstream-tags/boreal-3.0-build116`
- `archive/upstream-tags/boreal-3.0-build124`

## Korhanegeli'nin mevcut 9 dalının koruma kopyaları

- `archive/korhan/captur-full-diagnostic-agent`
- `archive/korhan/captur-mola-launcher`
- `archive/korhan/captur-usb-saf-folder-picker`
- `archive/korhan/mola-mobile-arm32-current`
- `archive/korhan/tv-user-playlists`
- `archive/korhan/captur-usb-report-export`
- `archive/korhan/mola-signing-emulator-verification`
- `archive/korhan/main-snapshot`
- `archive/korhan/iphone-carplay-research`

## İki özel MOLA commit koruması

- `archive/mola/validated-2.2.2-android13-emulator` — Android 13 emülatöründe açılışı doğrulanan 2.2.2 commit'i.
- `archive/mola/compatibility-candidate-2026-12-23` — uyumluluk denemeleri commit'i.

## En yeni sürüm indirme adresleri

- Build 138 (ön sürüm): https://github.com/yazilimvar-design/araba-/releases/tag/boreal-3.0-build138
- Son kararlı etiket v2.2.3: https://github.com/yazilimvar-design/araba-/releases/tag/v2.2.3

## Bilinen sınırlama

Bu branch referansları kaynak kodun farklı dallarını ve commit geçmişini korur. Büyük APK dosyaları normal Git dosyası olarak bu repoya yüklenmedi; bunlar kaynak GitHub Releases/Actions varlıklarıdır. Arşiv workflow dosyası, bu APK ve test ZIP'lerini bu hesabın Release bölümüne kopyalamak üzere eklenmiştir. Workflow'un çalıştığı henüz doğrulanmadı; Release varlıklarının tamamlandığı iddia edilmemektedir.
