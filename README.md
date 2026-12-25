# Haydutlar Gelişmiş Araçlar — kaynak başlangıç paketi

Bu paket, tek bir Kodular/App Inventor uzantısına dönüştürülmek üzere hazırlanmış Java kaynak taslağıdır. **Henüz derlenmiş `.aix` değildir.**

## İçerik
- Uygulama UID'si için gönderilen/alınan bayt sayaçları
- Bildirim gösterme (Android 13+ için kullanıcı izni gerekir)
- Sistem dosya seçicisiyle resim seçme
- Rastgele tam sayı üretme
- Yerel IPv4, yerel IPv4/IPv6 adres listesi, genel IPv4 ve internet bağlantısı kontrolü
- JSON dosyasına yedekleme ve JSON dosyasından okuma
- Firebase Realtime Database REST `.json` uç noktasına JSON PUT/GET

## Önemli teknik sınırlar
1. Ağ sayaçları Android'in `TrafficStats` sayaçlarıdır; uygulamanın UID'sine ait toplamları verir. Bazı cihazlarda sayaç `0` dönebilir.
2. Genel IP için `https://api.ipify.org` servisine HTTPS isteği yapılır; bu nedenle internet bağlantısı gerekir.
3. Firebase işlemleri REST üzerinden yapılır. Veritabanı kuralları ve kimlik doğrulama doğru yapılandırılmalıdır. Token'ı uygulama içine sabit gömmeyin.
4. JSON geri yükleme işlemi Firebase'e otomatik yazmaz. Önce JSON içeriği `JSONYedegiOkundu` olayında alınır; ardından uygulama kendi veri şemasına göre kontrol ederek `FirebaseJSONYedekle` çağırmalıdır.
5. Android 13+ bildirim izni uygulama tarafından ayrıca istenmeli/verilmelidir. Bu taslak izinsiz bildirimi sessizce zorlamaz.
6. Android 8–16 ve sonrası hedeflenmiştir; gerçek uyumluluk Kodular'ın kullandığı AndroidX/SDK ve derleme zincirinde test edilmelidir.
7. Kodular AIX derlemesi için App Inventor/Kodular uzantı derleyicisi ve uyumlu Android SDK gereklidir. Bu kaynak tek başına AIX değildir.

## Blok listesi (Türkçe)
### Fonksiyonlar
- GonderilenVeriBayt
- AlinanVeriBayt
- VeriBoyutunuYaz(bayt)
- BildirimGoster(baslik, icerik)
- ResimSec
- RastgeleSayiUret(minimum, maksimum)
- YerelIPAdresi
- GenelIPAl
- InternetBaglantisiVarMi
- JSONYedegiKaydet(jsonMetni, dosyaAdi)
- JSONYedegiSec
- FirebaseJSONYedekle(jsonAdres, jsonMetni, token)
- FirebaseJSONYukle(jsonAdres, token)

### Olaylar
- ResimSecildi(uri)
- ResimSecimiIptal
- BildirimSonucu(basarili, mesaj)
- GenelIPAlindi(ip)
- JSONYedegiKaydedildi(uri)
- JSONYedegiOkundu(json)
- JSONIslemiIptal
- FirebaseYedeklemeSonucu(basarili, httpKodu, cevap)
- Hata(aciklama)

## Derleme öncesi yapılacaklar
- Kodular uzantı derleyicisinin desteklediği Java/Android API seviyesine göre derlemek.
- `android.permission.INTERNET` ve ağ durumu izinlerini uzantı manifestine eklemek.
- `android.permission.POST_NOTIFICATIONS` iznini Android 13+ için manifestte tanımlamak ve uygulamada çalışma zamanı izni istemek.
- Rastgele sayı üretimindeki `Random.nextLong(bound)` API uyumluluğunu derleyici/minSdk seviyesine göre doğrulamak.
- Gerçek cihazlarda Android 8, 10, 13, 15 ve 16 üzerinde test etmek.
- Firebase REST kuralları, token ve veri şemasıyla entegrasyon testi yapmak.

## İkinci kaynak revizyonu
- Rastgele sayı üretimi, eski Android çalışma ortamlarında bulunmayabilecek `Random.nextLong(bound)` çağrısı yerine uyumlu bir yönteme geçirildi.
- Yerel IP adresleri için IPv4/IPv6 liste fonksiyonu eklendi.

## Derleme durumu
Bu ortamda Kodular AIX uzantı derleyicisi ve App Inventor uzantı derleme bağımlılıkları kurulu değil. Bu nedenle kaynak paketi doğrulanmış bir `.aix` olarak sunulmuyor. AIX üretimi için Kodular/App Inventor uzantı derleyicisi gerekir.
