# Haydutlar Gelişmiş Araçlar

Tek bir Kodular/App Inventor AIX uzantısında Türkçe bloklarla sunulması hedeflenen araçlar.

## Kaynak
- `src/com/haydutlar/araclar/HaydutlarGelismisAraclar.java`: birleşik uzantı sınıfı.

## Planlanan bloklar

### Ağ kullanımı
- `GonderilenVeriBayt()`: uygulama UID'sinin gönderdiği toplam bayt.
- `AlinanVeriBayt()`: uygulama UID'sinin aldığı toplam bayt.
- `VeriBoyutunuYaz(bayt)`: B/KB/MB/GB biçimlendirme.

Sayaçlar WhatsApp'ın ağ kullanımı ekranındaki gibi uygulamanın UID toplamlarıdır; Android sayaçları sıfırlanırsa veya cihaz desteklemiyorsa değerler sıfır dönebilir. Bunlar yalnızca bu eklenti çağrılarının değil, uygulamanın toplam trafiğidir.

### Bildirim
- `BildirimGoster(baslik, icerik)`
- `BildirimSonucu(basarili, mesaj)`

Android 13 ve sonrasında uygulamanın POST_NOTIFICATIONS çalışma zamanı iznini ayrıca istemesi gerekir. Eklenti izni kendiliğinden veremez.

### Resim seçici
- `ResimSec()`
- `SecilenResimUri()`
- `ResimSecildi(uri)`
- `ResimSecimiIptal()`

Android sistem dosya seçicisini kullanır; seçilen görsel URI'si döndürülür.

### Rastgele sayı
- `RastgeleSayiUret(minimum, maksimum)`
- Sınırlar dahildir; güvenli rastgele sayı üreteci kullanılır.

### JSON mesaj yedeği
- `JSONYedegiKaydet(jsonMetni, dosyaAdi)`
- `JSONYedegiOku(dosyaAdi)`
- `JSONYedegiKaydedildi(dosyaYolu)`
- `JSONYedegiOkundu(json)`

Bu ilk sürüm JSON'u uygulamanın özel dosya alanına yazar. Bu, Android uygulaması kaldırılırsa veya uygulama verileri temizlenirse silinebilir. Kullanıcının seçtiği harici konuma dışa aktarma/geri yükleme, sonraki aşamada Storage Access Framework ile eklenmelidir. JSON'u geri yüklemeden önce uygulamanın kendi mesaj şemasıyla doğrulayın.

### IP ve bağlantı
- `YerelIPAdresi()`
- `GenelIPAl()`
- `InternetBaglantisiVarMi()`
- `GenelIPAlindi(ip)`

Genel IP sorgusu HTTPS ile api.ipify.org servisine gider. Yerel IP adresleri cihazın ağ arayüzlerinden okunur. IP sorgusu üçüncü taraf servise ağ isteği yapar.

### Firebase JSON REST
- `FirebaseJSONYedekle(jsonAdres, jsonMetni, token)`
- `FirebaseJSONYukle(jsonAdres, token)`
- `FirebaseIslemSonucu(basarili, httpKodu, cevap)`

Firebase Realtime Database REST uç noktası HTTPS ve `.json` biçiminde olmalıdır. Token'ı uygulama içine sabit gömmeyin. Veritabanı kuralları kullanıcı kimliğine göre en az ayrıcalıkla yapılandırılmalıdır. Mesajları anonim, herkese açık bir veritabanı yoluna yedeklemeyin.

## Derleme ve doğrulama durumu

**Bu depo henüz doğrulanmış bir AIX içermez.** Java kaynak dosyasının GitHub'a eklenmiş olması, derlendiği veya Android cihazlarda çalıştığı anlamına gelmez.

AIX üretmek için Kodular/App Inventor uzantı derleme zinciri, uyumlu Android SDK ve App Inventor bileşen API bağımlılıkları gerekir. Bu depoya derleme betiği/CI eklenmeden ve çıktı gerçek Kodular projesine yüklenip test edilmeden AIX hazır olarak ilan edilmeyecektir.

## Test matrisi
- Android 8 / 10 / 13 / 15 / 16
- Ağ sayaçları: Wi-Fi ve mobil veri, sayaçların desteklenmediği durum
- Bildirim: izin verilmiş / reddedilmiş / Android 13+
- Resim seçici: iptal, seçme, URI erişim sürekliliği
- JSON: Türkçe karakter, büyük dosya, bozuk JSON, uygulama verisi temizleme
- Rastgele sayı: min=max, negatif aralık, tam sayı sınırları
- IP: çevrimdışı, VPN, IPv4/IPv6
- Firebase: geçerli/geçersiz token, yetkisiz yol, ağ kesintisi

## Bilinen sonraki işler
1. Kodular uzantı derleyicisiyle derleme betiği ve CI oluşturmak.
2. Android 13+ bildirim izni isteme akışını ana uygulama tarafında örneklemek.
3. JSON yedeğini kullanıcı seçtiği dosyaya dışa aktarma/geri yükleme eklemek.
4. Firebase yanıt/HTTP hata olaylarını ve veri boyutu sınırlarını test etmek.
5. AIX dosyasını gerçek cihazlarda test edip sürümlemek.
