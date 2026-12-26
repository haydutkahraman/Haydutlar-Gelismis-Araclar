# Haydutlar Sohbet – Gelişmiş Araçlar AIX

Kodular / MIT App Inventor için Türkçe bloklar içeren tek AIX uzantısı. Blok adları değiştirilmeden, AIX paketleme aşamasında özellik gruplarına göre özel sıraya konur.

## Kaynak ve derleme

- Ana kaynak: `HaydutlarChat.java`
- Otomatik derleme: `.github/workflows/aix.yml`
- Uzantı bileşeni: `com.haydutlar.chat.HaydutlarChat`
- Derleme çıktısı: GitHub Actions içindeki `HaydutlarChat-aix` artifact'i.

GitHub Actions derlemesinin başarılı olması Java/AIX paketlemesinin tamamlandığını gösterir. Kodular'ın tüm sürümlerinde ve gerçek Android cihazlarda her özelliğin çalıştığını tek başına kanıtlamaz.

## Blok kataloğu

### 1. Ağ kullanımı
- `GonderilenVeri`, `AlinanVeri`, `ToplamVeri`
- `BaglantiTuruGetir`
- `WifiGonderilenVeri`, `WifiAlinanVeri`
- `MobilGonderilenVeri`, `MobilAlinanVeri`
- `GunlukGonderilenVeri`, `GunlukAlinanVeri`
- `GunlukWifiGonderilenVeri`, `GunlukWifiAlinanVeri`
- `GunlukMobilGonderilenVeri`, `GunlukMobilAlinanVeri`
- `AylikGonderilenVeri`, `AylikAlinanVeri`
- `AylikWifiGonderilenVeri`, `AylikWifiAlinanVeri`
- `AylikMobilGonderilenVeri`, `AylikMobilAlinanVeri`
- `SonAgOlcumZamani`, `AgIstatistikleriniJSON`
- `ArkaPlanAgTakibiniBaslat`, `ArkaPlanAgTakibiniDurdur`

Sayaçlar Android UID seviyesinde uygulamanın toplam ağ trafiğini ölçer; tek tek mesajların veya yalnızca eklentinin oluşturduğu isteklerin trafiği değildir. Wi-Fi/mobil ayrımı örnekleme anındaki bağlantıya göre tahminidir. Ağ geçişleri iki ölçüm arasında gerçekleşirse kesin ayrım yapılamaz. Günlük/aylık sayımlar da ölçüm aralığı gün/ay sınırını aşarsa ara trafiği yeni döneme yazmaz. Android zamanlanmış işleri geciktirebilir; Android 15+ `dataSync` ön plan hizmetlerine süre kısıtlaması uygular.

`AgIstatistikleriniJSON` JSON metni üretir; kendiliğinden Firebase'e yükleme yapmaz. Uygulama bu metni kendi veri tabanına kaydetmelidir. Sayaçlar uygulama verileri temizlenince veya uygulama kaldırılınca silinebilir.

### 2. Bildirimler
- `BildirimIzniIste` → `BildirimIzniSonucu`
- `BildirimGoster`, `BildirimSil`, `TumBildirimleriSil`
- `BildirimKanaliOlustur`, `GelismisBildirimGoster`
- `SesliMesajBildirimiGoster`, `ResimBildirimiGoster`
- `NormalMesajBildirimiGoster`, `SistemMesajiBildirimiGoster`

Bunlar cihazda yerel bildirim üretir. Uzak sunucudan push bildirimi almak için FCM alıcı/mesajlaşma sistemi bu AIX'in kapsamında değildir. Android 13+ cihazlarda bildirim göstermek için kullanıcı izni gerekir. İzin verilmeden gösterme blokları sessizce işlem yapmaz.

### 3. Rehber
- `RehberIzniIste` → `RehberIzniSonucu`
- `RehberiOku` → `RehberListesiHazir`

Liste, her telefon numarası için `[isim, telefon]` alt listesi üretir ve Türkçe alfabetik sıralar. Aynı kişinin birden fazla telefon numarası varsa ayrı satırlar oluşur. Rehber hata olayı ve detay listesi bloğu özellikle bulunmaz.

### 4. Resim seçici ve bilgileri
- `ResimSec` → `ResimSecildi`
- `CokluResimSec` → `ResimSecildi` ve `ResimlerSecildi`
- `ResimBilgisi`

Seçilen görseller uygulamanın dosya alanına kopyalanır. Çoklu seçim olayındaki dosya yolları ve URI listeleri JSON dizisi metni olarak verilir. Boyut bilgisi içerik sağlayıcıdan alınamazsa kopyalanan yerel dosyanın boyutundan hesaplanır. Tarih alanı sağlayıcının belge son değiştirilme tarihidir; bu yoksa kopyalama zamanı kullanılır. EXIF çekim tarihi olduğu garanti edilmez.

### 5. Dosya indirme
- `DosyaIndir` → `IndirmeDurumu`

HTTP/HTTPS adresinden dosyayı indirir ve Android'in sistem kaydetme penceresini açar. Kullanıcı kaydetme konumunu seçer. İndirme işlemi arka plan hizmeti olarak garanti edilmez; uygulama süreci kapanırsa işlem kesilebilir.

### 6. Şifreli mesaj yedeği
- `MesajlariYedekle` → `YedekDurumu`
- `YedegiGeriYukle` → `YedekGeriYuklendi` ve `YedekDurumu`

Tek `.hcb` dosyası içinde `Haydutlar Chat.txt` ve `Haydutlar Chat.json` içerikleri ZIP olarak saklanır ve AES/GCM ile şifrelenir. TXT ve JSON içeriklerinin her biri için 64 MB, açılmış toplam arşiv için 128 MB sınırı uygulanır; aşırı büyük veya sıkıştırılmış kötü amaçlı arşivlerin belleği tüketmesi engellenir. Yanlış parola ile bozuk dosya için ayrı açıklama döndürülür. Geri yükleme açılan mesaj metnini olaya verir; uygulamanın kendi mesaj deposuna otomatik yazmaz. Uygulama, gelen veriyi kendi JSON şemasına göre doğrulayıp kontrollü biçimde kaydetmelidir. Bu özellik Signal Protocol tabanlı uçtan uca sohbet şifrelemesi değildir.

### 7. Profil avatarı ve renkleri
- `ProfilBasHarfiGetir`
- `ProfilRenginiGetir`
- `HarfRenginiAyarla`, `HarfRenginiHexAyarla`, `HarfRenginiSifirla`
- `ProfilAvatarDosyasiOlustur`

İsimden baş harf üretir, deterministik varsayılan renk seçer, isteğe bağlı özel renk kaydeder ve dairesel PNG avatar dosyası oluşturur.

### 8. Konum ve IP konumu
- `KonumIzniIste` → `KonumIzniSonucu`
- `KonumuGetir` → `KonumSonucu`
- `IPKonumunuSorgula` → `IPKonumSonucu`

Cihaz konumu bloğu canlı GPS takibi yapmaz; mevcut son bilinen konumu ve cihazın Geocoder sağlayabildiği adres alanlarını döndürür. Genel IP konumu internet servislerinden sorgulanır; VPN/proxy, servis sınırları veya eksik coğrafi veri nedeniyle bazı alanlar boş olabilir. IP konumu GPS konumu değildir.

### 9. Süre ve yardımcı araçlar
- `SureBitisZamaniHesapla`, `SureDolduMu`
- `KalanSureMilisaniye`, `KalanSureyiYaz`
- `DurumdanGecenSure`, `DurumSuresiniYaz`
- `IkiMesajArasiSure`, `IkiMesajArasiSureyiYaz`
- `VeriBicimlendir`
- `RastgeleSayi`

Zaman damgaları Unix milisaniye cinsindendir. Süre hesapları cihazın sistem saatine dayanır; cihaz saati değiştirilirse sonuç etkilenebilir. Sunucu taraflı süre/ban uygulaması yerine geçmez. Rastgele sayı alt ve üst sınır dahil olacak şekilde SecureRandom kullanır.

## Bilinçli olarak bulunmayan bloklar

Aşağıdaki eski/istenmeyen bloklar geri eklenmeyecektir:
- Rehber detay listesi ve rehber okuma hata olayı
- Yerel IP adresi bloğu
- Eski resim/konum hata olayları
- Bildirim ayarları ekranını açma ve ağ sayacını sıfırlama blokları

## Test durumu

CI derlemesi kaynak kodun paketlenebildiğini doğrular. Aşağıdaki cihaz testleri ayrıca yapılmalıdır:
- Android 8–16: izinler, bildirim kanalları ve sistem dosya seçicileri
- Wi-Fi/mobil geçişi, cihaz yeniden başlatma, günlük/aylık sayaç sınırları
- Tekli/çoklu resim seçimi, iptal, URI ve dosya erişimi
- İndirme iptali, HTTP hatası ve büyük dosya davranışı
- Şifreli yedek oluşturma, doğru/yanlış parola ve bozuk arşiv
- Rehber izni reddi ve birden fazla telefon numarası
- Konum izni, yaklaşık konum, son bilinen konum bulunmaması
- IP servisi erişimi, VPN ve servislerin eksik alan döndürmesi

Gerçek cihaz testi yapılmadan bir özelliğin tüm Android sürümlerinde kesin çalıştığı iddia edilmemelidir.
