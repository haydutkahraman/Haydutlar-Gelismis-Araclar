# Haydutlar Gelişmiş Araçlar

Tek bir Kodular/App Inventor AIX uzantısında Türkçe bloklarla sunulması hedeflenen araçlar.

## Kaynak
- `src/com/haydutlar/araclar/HaydutlarGelismisAraclar.java`: birleşik uzantı sınıfı.

## Türkçe bloklar

### Ağ kullanımı
- `GonderilenVeriBayt()`: uygulama UID'sinin gönderdiği toplam bayt.
- `AlinanVeriBayt()`: uygulama UID'sinin aldığı toplam bayt.
- `VeriBoyutunuYaz(bayt)`: B/KB/MB/GB biçimlendirme.

Sayaçlar uygulamanın UID toplamlarıdır; yalnızca eklentinin yaptığı istekleri değil, uygulamanın toplam ağ trafiğini ölçer. Android bazı durumlarda sayaç için 0 döndürebilir.

### Bildirim
- `BildirimGoster(baslik, icerik)`
- `BildirimSonucu(basarili, mesaj)`

Android 13+ üzerinde uygulama ayrıca POST_NOTIFICATIONS çalışma zamanı iznini istemelidir. Eklenti izin veremez; izin reddedilmişse başarısızlık olayı döndürür.

### Resim seçici
- `ResimSec()`
- `SecilenResimUri()`
- `ResimSecildi(uri)`
- `ResimSecimiIptal()`

Android sistem dosya seçicisini açar ve URI döndürür.

### Rastgele sayı
- `RastgeleSayiUret(minimum, maksimum)`: iki sınır da dahil, SecureRandom ile.

### JSON mesaj yedekleme
- `JSONYedegiKaydet(jsonMetni, dosyaAdi)` ve `JSONYedegiOku(dosyaAdi)`: uygulamanın özel dosya alanına kaydetme/okuma.
- `JSONYedeginiDisariAktar(jsonMetni)`: Android sistem dosya kaydetme penceresiyle JSON'u kullanıcı seçtiği konuma aktarır.
- `JSONYedeginiIceriAktar()`: sistem dosya seçicisinden JSON yedeği seçer.
- `JSONYedegiDisariAktarildi(uri)`
- `JSONYedegiIceriAktarildi(json, uri)`
- `JSONIslemiIptal()`

İçe aktarılan JSON, `JSONYedegiIceriAktarildi` olayında uygulamaya verilir. Eklenti mesajları kendiliğinden uygulamanın veri modeline yazmaz; uygulama JSON şemasını doğrulayıp kendi mesaj deposuna kontrollü şekilde işlemelidir. Yedek dosyaları hassas mesaj içerebilir; dışa aktarılan dosyayı koruyun. Bu özellik uçtan uca şifreleme sağlamaz.

### IP ve bağlantı
- `YerelIPAdresi()`
- `GenelIPAl()`
- `InternetBaglantisiVarMi()`
- `GenelIPAlindi(ip)`

Genel IP HTTPS üzerinden api.ipify.org servisine sorulur. Yerel adresler ağ arayüzlerinden alınır.

### Firebase JSON REST
- `FirebaseJSONYedekle(jsonAdres, jsonMetni, token)`
- `FirebaseJSONYukle(jsonAdres, token)`
- `FirebaseIslemSonucu(basarili, httpKodu, cevap)`

Firebase Realtime Database REST uç noktası HTTPS ve `.json` biçiminde olmalıdır. Token'ı uygulamaya sabit gömmeyin; veritabanı kurallarını kullanıcı kimliğine göre en az ayrıcalıkla yapılandırın.

## Derleme durumu

**Bu depo henüz doğrulanmış bir AIX içermez.** Java kaynağının GitHub'da olması derlendiği veya Kodular'da çalıştığı anlamına gelmez. AIX üretmek için Kodular/App Inventor uzantı derleyicisi ve uyumlu SDK/API bağımlılıkları gerekir. Derleme zinciri doğrulanıp gerçek cihazlarda test edilmeden AIX hazır olarak ilan edilmeyecektir.

## Test matrisi
- Android 8 / 10 / 13 / 15 / 16
- Ağ sayaçları: Wi-Fi/mobil veri ve desteklenmeyen sayaç
- Bildirim: izin var/yok, Android 13+
- Resim seçici: iptal/seçme/URI erişimi
- JSON: Türkçe karakter, büyük dosya, bozuk JSON, dışa/içe aktarma
- Rastgele sayı: min=max, negatif aralık, int sınırları
- IP: çevrimdışı, VPN, IPv4/IPv6
- Firebase: geçerli/geçersiz token, yetkisiz yol, ağ kesintisi

## Bilinen sonraki işler
1. Uzantı derleme zincirini doğrulayıp tekrarlanabilir CI oluşturmak.
2. Android 13+ bildirim izni isteme akışını ana uygulama tarafında örneklemek.
3. Firebase token yenileme ve büyük yedek dosyaları için güvenli akış testi.
4. Android cihazlarda gerçek test yapıp AIX dosyasını sürümlemek.

## GitHub Actions ile AIX derleme

Depoda `.github/workflows/build-aix.yml` iş akışı bulunur. Kaynak değiştiğinde otomatik çalışır. Ayrıca GitHub deposunda **Actions → AIX derleme → Run workflow** yoluyla elle başlatılabilir. Başarılı derlemede `HaydutlarGelismisAraclar-AIX` adlı 30 gün saklanan artifact oluşur. Artifact, GitHub Actions çalıştırmasının sayfasından indirilebilir.

İş akışı MIT App Inventor kaynaklarını indirir ve `ant extensions` komutunu çalıştırır. Kodular'ın kendi derleyici/SDK farklılıkları ayrıca doğrulanmalıdır; MIT derlemesinin başarılı olması Kodular'da bütün blokların ve Android API davranışlarının test edildiği anlamına gelmez.
