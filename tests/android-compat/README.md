# Android uyumluluk testi

Bu test uygulaması AIX kaynak hattındaki üretim sınıflarını doğrudan derler: kullanıcı etkileşim takipçisi, takvim motoru ve Android zaman/tarih seçicileri.

## Otomatik emülatör matrisi

GitHub Actions instrumented testleri API 21, 23, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35 ve 36 üzerinde çalıştırır.

Takvim testleri ISO haftanın günlerini (Pazartesi=1…Pazar=7), günlük/haftalık/aylık hesaplamayı, başlangıç-bitiş sınırlarını, 31. günün ay sonuna taşınmasını (artık yılda 29 Şubat), tarih ayrıştırma hatalarını, tarihsel görev hesabını, aynı açılışta Android kaynaklı gecikmeyi ve 02:03 -> 03:00 aktiflik kuralını sınar.

Arayüz testleri, 04 bloğunun 24 saatli TimePickerDialog açmasını; 06 bloğunun tekrar türü seçimi, DatePickerDialog başlangıç/bitiş seçimi, haftalık gün seçimi, aylık 1-31 seçimi ve son onay akışını çalıştırmasını kontrol eder.

## Fiziksel cihaz sınırı

Emülatör testi fiziksel telefon testi değildir. Üreticiye özel pil yönetimi, ekran kilidi, Doze, gerçek yeniden başlatma, Scoped Storage dosya sağlayıcıları ve Kodular ana APK manifest birleştirmesi gerçek cihazlarda ayrıca doğrulanmalıdır.
