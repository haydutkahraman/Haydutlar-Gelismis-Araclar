# Android uyumluluk testi

Bu proje, AIX kaynak hattındaki üretim `KullaniciEtkilesimTakipcisi.java` dosyasını doğrudan kopyalayıp Android emülatöründe çalıştırır. Test edilen algılayıcı ayrı bir örnek uygulama için yeniden yazılmış bir kopya değildir.

## Otomatik emülatör matrisi

GitHub Actions instrumented testleri API 21, 23, 28, 29, 30, 32, 33 ve 35 üzerinde çalıştırır. Testler gerçek Activity penceresindeki Window.Callback proxy'sini, dokunma/klavye girdisini, iki dakikalık etkinlik penceresini, yalnızca açık kalan ekranın etkin sayılmamasını, AndroidKeyStore RSA ile AES-256 anahtar sarma/açmayı ve sürüme bağlı alarm/depolama/bildirim/pil API'lerini kontrol eder.

## Fiziksel cihaz sınırı

Emülatör testi fiziksel telefon testi değildir. Üreticiye özel pil yönetimi, ekran kilidi, Doze, yeniden başlatma, Scoped Storage dosya sağlayıcıları ve Kodular ana APK manifest birleştirmesi gerçek cihazlarda ayrıca doğrulanmalıdır. Bu dosya o testler yapılmış gibi sonuç yazmaz.
