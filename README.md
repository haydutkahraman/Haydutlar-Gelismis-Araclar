# Haydutlar Sohbet – Gelişmiş Araçlar AIX

> **Paket kapsamı uyarısı (28 Aralık 2026):** Güncel AIX v7 paketi 123 fonksiyon ve 20 olay dışa aktarır. Bu README'nin aşağıdaki tarihsel/geliştirme notlarında geçen bazı eski veya planlanmış adlar (ör. NFC eşleştirme, RSA cihazlar arası aktarım, bazı eski ağ sayaç blokları ve Firebase veritabanına geri yükleme) güncel AIX'in blok kataloğunda bulunmayabilir. Kullanılabilir blokların kesin listesi, Kodular'a yüklenen AIX içindeki blok paletidir; yalnızca bu belgede geçen bir isim mevcut blok olarak kabul edilmemelidir. CI derlemesi paketlemeyi doğrular, gerçek cihaz davranışını doğrulamaz.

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

Bunlar cihazda yerel bildirim üretir. Her blok çağrısı ayrı bir Android bildirimi oluşturur. Blok arayüzünde kararlı mesaj kimliği bulunmadığından aynı içerik üzerinden 5 saniyelik dedupe uygulanmaz; aksi hâlde aynı metne sahip iki gerçek mesajdan biri kaybolabilirdi. Uygulama aynı mesaj için yeniden deneme yaparsa ikinci bildirim oluşabilir. Uzak sunucudan push bildirimi almak için FCM alıcı/mesajlaşma sistemi bu AIX'in kapsamında değildir. Android 13+ cihazlarda bildirim göstermek için kullanıcı izni gerekir. İzin verilmeden gösterme blokları sessizce işlem yapmaz.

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

Tek `.hcb` dosyası içinde `Haydutlar Chat.txt` ve `Haydutlar Chat.json` içerikleri ZIP olarak saklanır ve AES/GCM ile şifrelenir. TXT ve JSON içeriklerinin her biri için 64 MB, açılmış toplam arşiv için 128 MB sınırı uygulanır. Geri yüklemede arşiv girdileri önce geçici alana alınır; mevcut hedef dosyaların geri alma kopyaları hazırlandıktan sonra yazım başlar. Herhangi bir dosya yazılamazsa önceki dosyalar ters sırada geri yüklenir, yeni oluşturulan dosyalar silinir. Geri alma kopyalarının toplamı 128 MB ile sınırlıdır. SAF sağlayıcısı geri yükleme sırasında erişilemez hâle gelirse geri alma da başarısız olabilir; bu durumda hata günlüklenir. Yanlış parola ile bozuk dosya için ayrı açıklama döndürülür. Geri yükleme açılan mesaj metnini olaya verir; uygulamanın kendi mesaj deposuna otomatik yazmaz. Uygulama, gelen veriyi kendi JSON şemasına göre doğrulayıp kontrollü biçimde kaydetmelidir. Bu özellik Signal Protocol tabanlı uçtan uca sohbet şifrelemesi değildir.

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


## Yeni moduller (AIX v3 gelistirme paketi)

### Android Keystore ve cihazlar arasi sifreleme
- `KeystoreAESAnahtariOlustur`, `KeystoreIleSifrele`, `KeystoreIleSifreCoz`
- `KeystoreAnahtariVarMi`, `KeystoreAnahtariniSil`
- `CihazRSAKimligiOlustur`, `CihazAcikAnahtariniGetir`, `CihazKimlikParmakIziniGetir`
- `VeriyiCihazAnahtariylaSifrele`, `CihazAnahtariylaVeriyiCoz`

AES anahtarlari ve RSA ozel anahtarlari Android Keystore icinde tutulur. Cihazlar arasi aktarimda gonderen, alicinin acik anahtariyla AES-GCM veri anahtarini RSA-OAEP ile sarar; alici kendi Keystore ozel anahtariyla acar. Ozel anahtar disari aktarilmaz. Ayni cihazdaki Keystore anahtari baska telefona kopyalanamaz.

### NFC cihaz eslestirme
- `NFCDestegiVarMi`, `NFCHCEDestegiVarMi`, `NFCEtkinMi`, `NFCEslesmeHazirla`
- `NFCOkuyucuModunuBaslat`, `NFCOkuyucuModunuDurdur`
- `NFCGuvenlikOnayla`, `NFCEslesmeParmakIziniGetir`
- `NFCGuvenliVeriyiSifrele`, `NFCGuvenliVeriyiCoz`
- Olaylar: `NFCEslesmeSonucu`, `NFCGuvenlikOnaySonucu`

NFC HCE hizmeti bir cihazda kart emulasyonu, digerinde okuyucu modu kullanir. Iki cihaz da once `NFCEslesmeHazirla` cagrisi yapmalidir; okuyucu cihaz daha sonra `NFCOkuyucuModunuBaslat` cagirir. ECDH P-256 anahtar anlasmasindan sonra iki cihazda gorunen 6 haneli kod karsilastirilip `NFCGuvenlikOnayla` ile onaylanmalidir. Kod eslesmeden NFC tabanli veri sifreleme bloklari veri vermez. NFC yakinlik tek basina kimlik dogrulamasi degildir; guvenlik kodunun iki ekranda karsilastirilmasi relay/MITM riskini azaltan ek kontroldur. NFC yalnizca eslesme anahtarini tasir; buyuk mesaj veya dosya aktarimi icin ayrica internet/Wi-Fi/Bluetooth tasima katmani gerekir. HCE destegi olmayan cihazlarda bu akis kullanilamaz.

### Bagimsiz otomatik yedekleme
- `OtomatikYedeklemeZamanla`, `OtomatikYedeklemeyiDurdur`, `OtomatikYedeklemeyeDevamEt`
- `OtomatikYedeklemeDurumunuGetir`, `OtomatikYedeklemeGecmisiGetir`
- `OtomatikYedeklemeSurumunuGetir`, `OtomatikYedeklemeDogrula`
- `OtomatikYedeklemeVerisiniGuncelle`, `OtomatikYedeklemeIceriginiGetir`
- `OtomatikYedeklemeSonDosyaYolunuGetir`, `OtomatikYedeklemeSonZamaniniGetir`
- Olay: `OtomatikYedeklemeSonucu`

Bu sistem eski `.hcb` yedeklerinden bagimsizdir. Ayrı `haydutlar_auto_backup` ayarlari, Keystore anahtari ve `.hca` dosyalari kullanir. Android JobScheduler periyodik gorevleri en az 15 dakikalik aralikla ve sistemin uygun gordugu zamanda calistirir; kesin dakika garantisi vermez. Zamanlama sirasinda verilen veri anlik goruntudur; yeni mesajlar geldikce uygulama `OtomatikYedeklemeZamanla` metodunu guncel veriyle yeniden cagirmalidir. Yedekler uygulamanin ozel dosya alaninda saklanir; uygulama kaldirilirsa bu alan da silinir.

### Uygulamaya ozel dosya yonetimi
- `DosyaKlasoruOlustur`, `DosyaYaz`, `DosyaOku`, `DosyaVarMi`
- `DosyaBoyutunuGetir`, `DosyaSil`, `DosyaYenidenAdlandir`
- `DosyaListesiGetir`, `DosyaSHA256Getir`

Dosya islemleri guvenlik nedeniyle yalnizca uygulamanin kendi `filesDir/haydutlar_dosyalar` alaninda yapilir; genel depolamanin tamamini taramaz.

### Sistem ve profil araclari
- `SistemKoyuTemaMi`, `SistemAnimasyonlariEtkinMi`, `SistemDiliniGetir`
- `TemaTercihiniAyarla`, `TemaTercihiniGetir` → `TemaTercihiDegisti`
- `ProfilRenkPaletiGetir`, `ProfilRenkPaletiUygula`

Tema ve animasyon bloklari sistem ayarlarini okur. `TemaTercihiniAyarla`, Android 12+ cihazlarda uygulama gece modunu ayarlamayi dener; daha eski surumlerde tercihi kaydeder ve Kodular arayuzunun bu tercihe gore renklerini degistirmesi gerekir.

## Yeni paket icin test gereksinimleri
- Android Keystore AES-GCM sifrele/coz, anahtar silme ve uygulama yeniden baslatma.
- RSA acik anahtarini A cihazindan B'ye tasima; yanlis alici anahtari ve bozuk paket.
- NFC HCE + okuyucu eslesmesi, guvenlik kodu eslesmesi/eslesmemesi, NFC kapali ve HCE destegi olmayan cihaz.
- Otomatik yedek gorevinin bekleme araligi, yeniden baslatma sonrasi devam, duraklatma ve gecmis.
- .hca dosyasinda surum, bozuk JSON ve yanlis/eksik Keystore anahtari.
- Dosya yoneticisinde `..` yol gecis denemeleri, buyuk dosya ve uygulama klasoru sinirlari.
- Sistem dili, koyu tema, animasyon olcegi ve profil renk paleti.

CI derlemesi ve AIX paketlemesi bu testlerin yerine gecmez. Gercek iki cihazli NFC testi ve cihaz uzerinde Keystore dogrulamasi ayri yapilmalidir.


### Bagimsiz Unix zaman damgasi donusturme
- `UnixZamanDamgasiniMilisaniyeYap`: saniye/milisaniye birimini acik secenekle milisaniyeye cevirir.
- `UnixZamanDamgasiniTarihSaatYap`: Unix zaman damgasini secilen saat dilimi ve tarih deseniyle bicimlendirir.
- `TarihSaattenUnixZamanDamgasiYap`: tarih-saat metnini saniye veya milisaniye Unix zaman damgasina cevirir.
- `VarsayilanSaatDiliminiGetir`, `SaatDilimiGecerliMi`.

Bu bes blok mevcut sure, tarih ve saat bloklarindan bagimsizdir. Eski bloklarin adlari, parametreleri, davranislari ve sirasina dokunulmaz. Varsayilan desen `yyyy-MM-dd HH:mm:ss`; varsayilan saat dilimi cihaz saat dilimidir. Hata durumunda metin fonksiyonlari bos metin, sayisal fonksiyonlar -1 dondurur. Ornek saat dilimi: `Europe/Istanbul`.


## v3.1 guvenlik ve yeni HCA yedekleme genisletmeleri

Bu surumde eski parola korumali `.hcb` yedekleme akisi ve eski tarih/sure bloklari degistirilmeden korunmustur. Yeni Unix zaman damgasi bloklari ayri adlarla sunulur.

### Guvenlik bloklari
- Anahtar rotasyonu, surumlu alias ve parola korumali tasinabilir uygulama-veri anahtari paketi.
- Android Keystore cihaz anahtarlarinin disa aktarilamayacagi ilkesi korunur; kurtarma paketi Keystore ozel anahtarini kopyalamaz.
- Cihaz guvenlik gostergeleri, yerel oturum kaydi/sonlandirma, SHA-256 dogrulama, tek kullanimlik anahtar ve dosya+anahtar silme.
- NFC ECDH ortak anahtari cihazdaki Keystore sarma anahtariyla korunur; iki cihazda guvenlik kodu kullanici tarafindan karsilastirilmalidir.

### Yeni .hca yedekleme bloklari
- Gunluk/haftalik/aylik zamanlama, degisiklik algilama, GZIP araclari, yedek karsilastirma ve SHA-256.
- Artimli yedekleme, SHA-256 parcalariyla ayni parcalari yeniden kullanir; parcalar uygulamanin ozel alaninda ve cihaz Keystore anahtariyla sifreli saklanir.
- Parola kilidi PBKDF2-HMAC-SHA256 ve AES-GCM kullanir.
- Geri yukleme onizlemesi ve icerik cikarma bloklari, uygulamanin Firebase/mesaj veritabanina kendiliginden yazmaz; cagrilan uygulama kodu dogrulanmis icerigi hedef veri kaynagina uygular.
- Artimli manifest ve parcalari cihaz-ozeldir; yalnizca manifest dosyasini disa aktarmak parcalari tasimaz. Tam tasinabilir artimli arsivleme sonraki gelistirme adimidir.
- Mevcut zamanlanmis otomatik gorev tam anlik veri goruntusunu .hca dosyasina kaydeder. Artimli parca motoru ayri blokla cagrilir; zamanlanmis goreve otomatik baglanmasi ayrica yapilmalidir.

### NFC ve cihazlar arasi aktarim siniri
- NFC ile ECDH eslesmesi, parmak izi ve guvenlik onayi bulunur.
- Baglanti durumu, ortak oturum kaydi, yuzde durumu ve SHA-256 tamamlanma dogrulamasi bloklari sunulur.
- Bu bloklar kendi basina Bluetooth/Wi-Fi Direct soketi acip veri gondermez. Gercek cihazlar arasi tasima katmani ve iki fiziksel Android cihazla test gereklidir.
- Derleme ve AIX paketleme basarisi, gercek cihazda NFC/Keystore/aktarim davranisinin test edildigi anlamina gelmez.


## v5: gercek aktarim ve tamamlanan HCA akis

### Gercek cihazlar arasi dosya aktarimi
- \`CihazlarArasiSunucuyuBaslat(port, hedefGoreliYol)\`: NFC guvenlik onayi alinmis cihazda TCP alicisini baslatir. Port 1024-65535 araliginda olmalidir.
- \`CihazlarArasiDosyaGonder(hedefIP, port, kaynakGoreliYol)\`: ayni Wi-Fi/LAN uzerindeki es cihaza dosyayi AES-256-GCM ile sifreleyerek gonderir.
- \`CihazlarArasiSunucuyuDurdur()\`: alici sunucusunu kapatir.
- Olay: \`CihazlarArasiAktarimSonucu\`: basari, hata, hedef ve bayt miktarini bildirir.
- \`CihazlarArasiBaglantiDurumuGetir()\` JSON cevabina yerel IPv4 adreslerini de ekler. Alici telefondaki \`yerelIPv4\` listesinden ayni agdaki IP secilir.
- Tasima akisi NFC eslesmesinden turetilen ortak AES anahtarini kullanir; GCM kimlik dogrulamasi ve SHA-256 butunluk kontrolu yapilir. Alici dogrulamayi bitirince gondericiye hash tabanli ACK doner.
- Aktarim ayni yerel Wi-Fi/LAN aginda calisir; internet uzerinden relay, otomatik Bluetooth/Wi-Fi Direct eslestirmesi veya NAT gecisi sunmaz. Her iki cihazda da NFC eslesmesi ve ayni guvenlik kodunun onaylanmasi gerekir. Maksimum dosya boyutu 64 MB'dir.
- Alici once sunucuyu baslatir; gonderici alicinin yerel IP'si ve ayni portla gonderim yapar.

### Zamanlanmis otomatik artimli yedek
- Gunluk/haftalik/aylik zamanlanmis is artik tam snapshot kopyasi olusturmak yerine SHA-256 parcalariyla artimli manifest olusturur.
- Yalnizca yeni parcalar cihaz Keystore AES-GCM anahtariyla sifrelenip saklanir; manifest her yedek surumunun parca siralamasini ve toplam bayt sayisini tutar.
- Veri ozeti onceki zamanlanmis ozete esitse yeni yedek uretilmez; son basarili yedek yolu ve zaman bilgisi korunur.
- Zamanlama Android JobScheduler'a dayanir; araliklar kesin saat garantisi vermez. Sistem isi erteleyebilir.
- Otomatik artimli yedeklerin parcalari uygulamanin ozel alaninda ve cihaza ozel Keystore anahtariyla korunur. Uygulama kaldirilirsa bu yerel parcalar da silinir.

### Tasinabilir artimli yedek
- \`OtomatikYedeklemeTasinabilirArtimliPaketiOlustur(manifestYolu, hedefYolu, parola)\` manifest ve gereken tum veri parcalarini tek pakette birlestirir; en az 12 karakterli parola ile PBKDF2-HMAC-SHA256 + AES-GCM korumasi uygular.
- Tasinabilir paket, baska cihazda \`OtomatikYedeklemeKilidiniAc\` ile acildiktan sonra \`OtomatikYedeklemeArtimliYedegiGeriKur\` tarafindan hedef cihazin Keystore anahtariyla yeniden sifreli parcalara yerlestirilir.
- Yeni taşınabilir paket biçimi `HCA2LOCK` ikili zarfıdır: manifest + SHA-256 doğrulamalı parçalar GZIP ve AES-GCM akışlarıyla yazılır; paketleme sırasında tüm yedek JSON/Base64 olarak belleğe yüklenmez. Ham veri sınırı 48 MB, çıktı dosyası sınırı 64 MB'tır.
- `HCA2LOCK` dosyası `OtomatikYedeklemeKilidiniAc` ile parola doğrulanarak açılır ve `HCAP2RAW` geçici/çıktı dosyası üretilir. Ardından `OtomatikYedeklemeArtimliYedegiGeriKur` yeni biçimi tanır, her parçayı doğrular, cihaz Keystore anahtarıyla yeniden şifreleyerek yerel parça deposuna alır. Eski `HAYDUTLAR-HCA-PORTABLE-1` ve `HAYDUTLAR-HCA-LOCK-1` dosyaları geriye dönük desteklenir.
- Geri yükleme bloğunun uygulama veri kaynağına döndürdüğü nihai metin yine bellekte String olarak oluşur; bu API sözleşmesinden kaynaklanan sınırdır. Yerel artımlı motorun 64 MB sınırı ayrıdır.

### Firebase Realtime Database'e geri yukleme
- \`OtomatikYedeklemeVeritabaninaGeriYukle(yedekYolu, veritabaniURL, dugumYolu, kimlikTokeni)\` dogrulanmis JSON yedegini HTTPS Firebase Realtime Database REST API'sine PUT eder.
- Veritabani URL'si proje RTDB URL'si, dugum yolu hedef alt dugum, token ise kullanici tarafindan saglanan Firebase kimlik dogrulama tokenidir. Bos dugum yolu reddedilir; veritabani kokunun yanlislikla ezilmesi engellenir.
- Tokeni uygulama icinde sabit kodlamayin. Kurallar yazma izni vermiyorsa HTTP hata kodu dondurur.
- Geri yukleme hedef dugumun mevcut icerigini PUT ile degistirir. Bu islem birlestirme (PATCH) degil, hedef dugumun degistirilmesidir.
- Parola kilitli tasinabilir dosya once \`OtomatikYedeklemeKilidiniAc\` ile acilmalidir. Sonra olusan portable \`.hca\` dosyasi veritabanina geri yukleme bloguna verilebilir.

### Bilinen sinirlar
- TCP aktarimi ayni yerel ag gerektirir; internet uzerinden cihaz bulma/relay yoktur.
- NFC HCE/reader destegi donanima ve Android surumune baglidir.
- JobScheduler kesin zamanli calisma garantisi vermez.
- Firebase geri yukleme yalnizca Realtime Database REST JSON semasina uygundur; Firestore veya baska veritabani turlerine yazmaz.
- Derleme basarisi kaynak kodun paketlendigini gosterir; iki fiziksel cihazda calistigi anlamina gelmez.


## Android 5 AES uyumlulugu ve güvenlik sınırı

Android 5.0-5.1 (API 21-22) cihazlarda cihaz-özel AES anahtarları uygulamanın özel dosya alanında oluşturulur ve saklanır. Android 6.0+ cihazlarda Android Keystore kullanılır. API 21-22 yazılım anahtarı yaklaşımı işlevsel uyumluluk sağlar ancak root erişimine, uygulama verilerinin dışarı alınmasına veya cihazın ele geçirilmesine karşı donanım destekli Keystore güvenliği sağlamaz. Bu nedenle yüksek güvence gereken veriler için Android 6.0+ tercih edilmelidir. Tek kullanımlık/taşınabilir Keystore anahtarı yönetimi gibi Keystore'a özgü bloklar Android 6+ gereksinimini korur.

## HCB geri alma kurtarması

HCB geri alma sırasında ortak depolama/SAF sağlayıcısı erişilemezse mevcut hedeflerin snapshot kopyaları uygulamanın kalıcı özel dosya alanındaki `hcb_recovery` klasöründe tutulur. Başarısız geri alma kaydı `HcbKurtarmaKayitlariniGetir` bloğuyla listelenebilir; sağlayıcı ve izin yeniden erişilebilir olduğunda `HcbKurtarmaKopyalariniYenidenUygula` bloğu önceki dosyaları geri yüklemeyi veya işlem sırasında oluşturulmuş yeni hedefleri kaldırmayı yeniden dener. Kurtarma işlemi sağlayıcının erişilebilir olmasına bağlıdır.

## Mesaj bildirimlerinde yinelenen ileti engelleme

Aynı mesajın tekrar teslim edilmesini güvenilir biçimde ayırt etmek için `MesajBildiriminiKimlikleGoster` bloğunu kullanın. `mesajKimligi` alanına sunucu/veri tabanının her mesaj için ürettiği sabit ve benzersiz kimliği verin. Aynı kimlik 24 saat içinde ikinci kez bildirim oluşturmaz; aynı metne sahip farklı kimlikli mesajlar engellenmez. Eski kimliksiz bildirim blokları geriye dönük uyumluluk için korunur ancak kararlı mesaj kimliği almadıklarından tekrar engelleme garantisi vermez.
