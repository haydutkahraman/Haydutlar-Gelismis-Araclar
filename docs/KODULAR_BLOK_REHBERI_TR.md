# Haydutlar Gelişmiş Araçlar — Kodular blok rehberi

Bu rehber, AIX kaynak kodundaki mevcut blok isimlerinden otomatik çıkarılmıştır.
**AIX'in çalışma koduna, blok isimlerine, parametrelerine veya olaylarına müdahale etmez.**
Kodular tek bir AIX bileşeninin içindeki blokları özel alt klasörlere ayırmadığı için bu belge, blokları işlevlerine göre bulmak için hazırlanmıştır.

- Fonksiyon: **172**
- Olay: **19**
- Toplam: **191**
- Kaynak dal: `feature/offline-weather-effects-notifications`

## Sadeleştirme işaretleri

- **Çekirdek:** Özelliğin ana işlemi veya tamamlayıcı güvenlik/sonuç bloğu; rastgele kaldırma.
- **Koşullu:** Yalnızca ilgili özelliği kullanıyorsan gerekir.
- **Alternatif:** Aynı ihtiyacı karşılayan başka bir yöntem varsa ikisini birden kullanman şart değil.
- **Eski/uyumsuz yöntem:** Yeni sistemde kullanılması gerekmeyen, uyumluluk için tutulmuş blok.

> Bu işaretler AIA içindeki gerçek kullanım tespiti değildir. AIA ekran/blok bağlantıları incelenmeden “hiç kullanılmıyor” kararı verilemez.

## Hızlı bulma dizini

- Ağ kullanımı ve veri sayaçları: 24 fonksiyon
- Zaman, süre ve zaman damgası: 14 fonksiyon
- Bildirimler: 14 fonksiyon
- Resim seçme ve dosya indirme: 3 fonksiyon
- Mesaj yedeği (.hcb): 2 fonksiyon
- Rehber: 2 fonksiyon
- Profil ve avatar: 8 fonksiyon
- Konum ve IP sorgulama: 3 fonksiyon
- Dosya ve yerel depolama: 9 fonksiyon
- Android tema ve sistem bilgileri: 5 fonksiyon
- NFC eşleştirme: 10 fonksiyon
- Keystore, şifreleme ve güvenli oturum: 23 fonksiyon
- Otomatik yedekleme (.hca): 28 fonksiyon
- Cihazlar arası aktarım: 10 fonksiyon
- Yerel hava efektleri: 15 fonksiyon
- Genel yardımcılar: 1 fonksiyon
- Sınıflandırma kontrolü: 1 fonksiyon
- Olaylar: 19

---
## Ağ kullanımı ve veri sayaçları (24)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `GonderilenVeri` | Parametre yok | Uygulamanin bu kurulumdan beri gonderdigi toplam bayt **[Koşullu]** |
| `AlinanVeri` | Parametre yok | Uygulamanin bu kurulumdan beri aldigi toplam bayt **[Koşullu]** |
| `ToplamVeri` | Parametre yok | Uygulamanin bu kurulumdan beri toplam ag trafigi bayt **[Koşullu]** |
| `BaglantiTuruGetir` | Parametre yok | Aktif baglanti turunu Wi-Fi, Mobil, Diger veya Bilinmiyor olarak verir **[Koşullu]** |
| `WifiGonderilenVeri` | Parametre yok | Bu kurulumdan beri Wi-Fi uzerinden gonderilen bayt; baglanti turu bazli tahmini sayac **[Koşullu]** |
| `WifiAlinanVeri` | Parametre yok | Bu kurulumdan beri Wi-Fi uzerinden alinan bayt; baglanti turu bazli tahmini sayac **[Koşullu]** |
| `MobilGonderilenVeri` | Parametre yok | Bu kurulumdan beri mobil veri uzerinden gonderilen bayt; baglanti turu bazli tahmini sayac **[Koşullu]** |
| `MobilAlinanVeri` | Parametre yok | Bu kurulumdan beri mobil veri uzerinden alinan bayt; baglanti turu bazli tahmini sayac **[Koşullu]** |
| `GunlukGonderilenVeri` | Parametre yok | Bugun gonderilen veri bayt **[Koşullu]** |
| `GunlukAlinanVeri` | Parametre yok | Bugun alinan veri bayt **[Koşullu]** |
| `GunlukWifiGonderilenVeri` | Parametre yok | Bugun Wi-Fi gonderilen veri bayt **[Koşullu]** |
| `GunlukWifiAlinanVeri` | Parametre yok | Bugun Wi-Fi alinan veri bayt **[Koşullu]** |
| `GunlukMobilGonderilenVeri` | Parametre yok | Bugun mobil veri gonderilen bayt **[Koşullu]** |
| `GunlukMobilAlinanVeri` | Parametre yok | Bugun mobil veri alinan bayt **[Koşullu]** |
| `AylikGonderilenVeri` | Parametre yok | Bu ay gonderilen toplam bayt **[Koşullu]** |
| `AylikAlinanVeri` | Parametre yok | Bu ay alinan toplam bayt **[Koşullu]** |
| `AylikWifiGonderilenVeri` | Parametre yok | Bu ay Wi-Fi gonderilen bayt **[Koşullu]** |
| `AylikWifiAlinanVeri` | Parametre yok | Bu ay Wi-Fi alinan bayt **[Koşullu]** |
| `AylikMobilGonderilenVeri` | Parametre yok | Bu ay mobil veri gonderilen bayt **[Koşullu]** |
| `AylikMobilAlinanVeri` | Parametre yok | Bu ay mobil veri alinan bayt **[Koşullu]** |
| `SonAgOlcumZamani` | Parametre yok | Son ag sayaci olcum zamanini Unix milisaniye olarak verir **[Koşullu]** |
| `AgIstatistikleriniJSON` | Parametre yok | Ag istatistiklerini Firebase veya baska veri tabanina kaydetmek icin JSON metni verir **[Koşullu]** |
| `ArkaPlanAgTakibiniBaslat` | int aralikSaniye | Ag trafigini Android on plan hizmetiyle uygulama ekrani kapaliyken takip etmeye baslar. Aralik saniyedir. **[Koşullu]** |
| `ArkaPlanAgTakibiniDurdur` | Parametre yok | Arka plan ag trafigi hizmetini durdurur ve otomatik yeniden baslamayi kapatir. **[Koşullu]** |

## Zaman, süre ve zaman damgası (14)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `SureBitisZamaniHesapla` | long baslangicUnixMs, long sureMilisaniye | Baslangic zamanina sure ekleyerek bitis zamanini Unix milisaniye olarak hesaplar. Uygulama kapali olsa da sonuc degismez. **[Koşullu]** |
| `SureDolduMu` | long bitisUnixMs | Kaydedilmis bitis zamanina gore sure doldu mu kontrol eder. Uygulama tekrar acildiginda da dogru sonucu verir. **[Koşullu]** |
| `KalanSureMilisaniye` | long bitisUnixMs | Kaydedilmis bitis zamanina gore kalan sureyi milisaniye olarak verir. Sure dolduysa sifir verir. **[Koşullu]** |
| `KalanSureyiYaz` | long bitisUnixMs | Kaydedilmis bitis zamanina gore kalan sureyi gun saat dakika saniye olarak yazar. **[Koşullu]** |
| `DurumdanGecenSure` | long paylasimZamaniUnixMs | Durumun paylasildigi andan simdiye kadar gecen sureyi milisaniye olarak verir **[Koşullu]** |
| `DurumSuresiniYaz` | long paylasimZamaniUnixMs | Durumun paylasildigi zamandan beri gecen sureyi gun saat dakika saniye olarak verir **[Koşullu]** |
| `IkiMesajArasiSure` | long oncekiMesajZamaniUnixMs, long sonrakiMesajZamaniUnixMs | Iki mesajin Unix milisaniye zaman damgasi arasindaki farki milisaniye olarak verir **[Koşullu]** |
| `IkiMesajArasiSureyiYaz` | long oncekiMesajZamaniUnixMs, long sonrakiMesajZamaniUnixMs | Iki mesaj arasindaki sureyi gun saat dakika saniye olarak verir **[Koşullu]** |
| `VeriBicimlendir` | long bayt | Bayti uygun B, KB, MB, GB, TB, PB veya EB biriminde yazar; negatif degerde Bilinmiyor doner **[Koşullu]** |
| `UnixZamanDamgasiniMilisaniyeYap` | String zamanDamgasi, boolean saniyeMi | Unix zaman damgasini milisaniye cinsinden verir; negatif veya gecersiz degerde -1 **[Koşullu]** |
| `UnixZamanDamgasiniTarihSaatYap` | String zamanDamgasi, boolean saniyeMi, String saatDilimi, String desen | Unix zaman damgasini belirtilen saat diliminde tarih-saat metnine cevirir. Birim saniye veya milisaniye **[Koşullu]** |
| `TarihSaattenUnixZamanDamgasiYap` | String tarihSaat, String desen, String saatDilimi, boolean saniyeMi | Tarih-saat metnini Unix zaman damgasina cevirir. SaniyeMi true ise saniye, false ise milisaniye dondurur **[Koşullu]** |
| `VarsayilanSaatDiliminiGetir` | Parametre yok | Cihazda tanimli saat dilimi kimligini verir; ornek Europe/Istanbul **[Koşullu]** |
| `SaatDilimiGecerliMi` | String saatDilimi | Verilen saat dilimi kimliginin desteklenip desteklenmedigini kontrol eder **[Koşullu]** |

## Bildirimler (14)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `BildirimIzniIste` | Parametre yok | Android 13+ icin bildirim izni ister **[Koşullu]** |
| `BildirimGoster` | int numara, String baslik, String icerik | Bildirim gosterir; ayni numara eskisini gunceller. Android 13+ icin once bildirim izni verilmelidir. **[Alternatif/koşullu]** |
| `BildirimSil` | int numara | Belirtilen bildirim numarasini siler **[Koşullu]** |
| `BildirimKanaliOlustur` | String kanalId, String kanalAdi, String aciklama, int onem | Bildirim kanali olusturur: dusuk, varsayilan, yuksek **[Koşullu]** |
| `GelismisBildirimGoster` | int numara, String kanalId, String baslik, String icerik, boolean otomatikKapat | Sesli ve titreşimli gelismis bildirim gosterir **[Alternatif/koşullu]** |
| `SesliMesajBildirimiGoster` | int id,String baslik,String icerik | Sesli mesaj turune ozel bildirim **[Koşullu]** |
| `ResimBildirimiGoster` | int id,String baslik,String icerik | Resim mesaji turune ozel bildirim **[Koşullu]** |
| `NormalMesajBildirimiGoster` | int id,String baslik,String icerik | Normal metin mesaji bildirimi **[Koşullu]** |
| `SistemMesajiBildirimiGoster` | int id,String baslik,String icerik | Bu cihazda sistem duyurusu turunde yerel bildirim gosterir **[Koşullu]** |
| `TumBildirimleriSil` | Parametre yok | Tum uygulama bildirimlerini temizler **[Koşullu]** |
| `AkilliBildirimAyarlariniKaydet` | boolean dosya,boolean yedek,boolean hava | Akilli yerel bildirimleri ayarlar: dosya aktarimi, yedekleme ve kullanicinin sectigi hava efekti. **[Koşullu]** |
| `DosyaAktarimiTamamlandiBildirimiGoster` | String ad | Dosya aktarimi tamamlandi bildirimi gosterir. **[Koşullu]** |
| `YedeklemeTamamlandiBildirimiGoster` | String ad | Yedekleme tamamlandi bildirimi gosterir. **[Koşullu]** |
| `YerelHavaEfektiBildirimiGoster` | String ad | Kullanicinin elle sectigi gorunum efekti icin yerel bildirim gosterir; meteorolojik uyari veya veri alimi yapmaz. **[Koşullu]** |

## Resim seçme ve dosya indirme (3)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `ResimSec` | Parametre yok | Android sistem resim secicisini acarak tek resim secer **[Koşullu]** |
| `CokluResimSec` | Parametre yok | Android sistem resim secicisinden birden fazla resim secer **[Koşullu]** |
| `DosyaIndir` | final String adres | URL adresindeki resmi, videoyu veya dosyayi orijinal uzantisiyla cihaza kaydetmek icin indirir **[Koşullu]** |

## Mesaj yedeği (.hcb) (2)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `MesajlariYedekle` | final String mesajlar, final String parola | Mesajlari tek Haydutlar Chat.hcb dosyasinda sifreli ZIP olarak yedekler; icinde TXT ve JSON bulunur **[Çekirdek veya özelliğe bağlı]** |
| `YedegiGeriYukle` | final String parola | Secilen Haydutlar Chat yedegini parola ile geri yukler **[Çekirdek veya özelliğe bağlı]** |

## Rehber (2)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `RehberIzniIste` | Parametre yok | Rehber okuma izni ister **[Koşullu]** |
| `RehberiOku` | Parametre yok | Rehberdeki kisileri ad ve telefon numarasi eslesik alt listeler halinde A-Z okur **[Koşullu]** |

## Profil ve avatar (8)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `ProfilBasHarfiGetir` | String isim | Ismin profil avatarinda gosterilecek bas harflerini verir **[Koşullu]** |
| `ProfilRenginiGetir` | String isim | Ismin ilk harfine ait sabit profil rengini verir **[Koşullu]** |
| `HarfRenginiAyarla` | String harf, int renk | Bir harfin profil rengini ARGB renk degeriyle belirler **[Alternatif/koşullu]** |
| `HarfRenginiHexAyarla` | String harf, String renkHex | Bir harfin profil rengini #RRGGBB veya #AARRGGBB HEX koduyla belirler **[Alternatif/koşullu]** |
| `HarfRenginiSifirla` | String harf | Bir harfin ozel profil rengini siler ve varsayilan renge doner **[Koşullu]** |
| `ProfilAvatarDosyasiOlustur` | String isim, int boyut | WhatsApp ve Telegram tarzi dairesel profil resmi dosyasi olusturur. Resim yoksa bu dosyayi Image.Picture ozelligine verin **[Koşullu]** |
| `ProfilRenkPaletiGetir` | Parametre yok | Profil renk paletini HEX renk dizisi olarak JSON verir **[Koşullu]** |
| `ProfilRenkPaletiUygula` | String harf,int indeks | Profil harfine varsayilan paletten 0 tabanli renk atar **[Koşullu]** |

## Konum ve IP sorgulama (3)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `KonumIzniIste` | Parametre yok | Konum izni ister **[Koşullu]** |
| `KonumuGetir` | Parametre yok | Son bilinen cihaz konumunu adres bilgileriyle getirir **[Koşullu]** |
| `IPKonumunuSorgula` | Parametre yok | Genel IP icin ulke, sehir, bolge, posta, servis saglayici ve saat dilimini sorgular **[Koşullu]** |

## Dosya ve yerel depolama (9)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `DosyaKlasoruOlustur` | String goreliKlasor | Uygulamaya ozel dosya alaninda klasor olusturur **[Koşullu]** |
| `DosyaYaz` | String goreliYol,String icerik | Uygulamaya ozel dosya alanina UTF-8 metin yazar **[Koşullu]** |
| `DosyaOku` | String goreliYol | Uygulamaya ozel dosya alanindaki UTF-8 metin dosyasini okur; en fazla 16 MB **[Koşullu]** |
| `DosyaVarMi` | String goreliYol | Uygulamaya ozel dosyanin varligini kontrol eder **[Koşullu]** |
| `DosyaBoyutunuGetir` | String goreliYol | Uygulamaya ozel dosyanin bayt cinsinden boyutunu verir **[Koşullu]** |
| `DosyaSil` | String goreliYol | Uygulamaya ozel dosyayi siler **[Koşullu]** |
| `DosyaYenidenAdlandir` | String eskiYol,String yeniYol | Uygulamaya ozel dosyayi yeni goreli yola tasir veya yeniden adlandirir **[Koşullu]** |
| `DosyaListesiGetir` | String goreliKlasor | Uygulamaya ozel klasor icerigini ad, tur ve boyut alanlariyla JSON olarak verir **[Koşullu]** |
| `DosyaSHA256Getir` | String goreliYol | Uygulamaya ozel dosyanin SHA-256 ozetini hesaplar; en fazla 128 MB **[Koşullu]** |

## Android tema ve sistem bilgileri (5)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `SistemKoyuTemaMi` | Parametre yok | Android sistem koyu tema kullaniyorsa true dondurur **[Koşullu]** |
| `SistemAnimasyonlariEtkinMi` | Parametre yok | Android sistem animasyon ayarlarindan pencere ve gecis animasyonlarinin acikligini bildirir **[Koşullu]** |
| `SistemDiliniGetir` | Parametre yok | Android sistem dilini BCP-47 etiketinde verir; ornek tr-TR **[Koşullu]** |
| `TemaTercihiniAyarla` | String tema | Uygulama tema tercihini sistem, acik veya koyu olarak kaydeder; Android 12+ cihazlarda uygulama gece modunu da ayarlar **[Koşullu]** |
| `TemaTercihiniGetir` | Parametre yok | Uygulamanin kaydedilmis tema tercihini sistem, acik veya koyu olarak verir **[Koşullu]** |

## NFC eşleştirme (10)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `NFCDestegiVarMi` | Parametre yok | Cihazda NFC donanimi bulunup bulunmadigini bildirir **[Çekirdek veya özelliğe bağlı]** |
| `NFCHCEDestegiVarMi` | Parametre yok | Cihazin NFC Host Card Emulation yani telefon-kart emulasyonu destegini bildirir **[Çekirdek veya özelliğe bağlı]** |
| `NFCEtkinMi` | Parametre yok | NFC donanim ve ayar durumunun acik olup olmadigini bildirir **[Çekirdek veya özelliğe bağlı]** |
| `NFCEslesmeHazirla` | Parametre yok | NFC eslesmesi icin gecici ECDH P-256 anahtar ciftini hazirlar; iki cihazda da dokunmadan once cagrilmalidir **[Çekirdek veya özelliğe bağlı]** |
| `NFCOkuyucuModunuBaslat` | Parametre yok | Bu cihazi NFC okuyucu yapar; karsi cihazda NFC acik ve NFCEslesmeHazirla cagrilmis olmalidir **[Çekirdek veya özelliğe bağlı]** |
| `NFCOkuyucuModunuDurdur` | Parametre yok | NFC okuyucu modunu kapatir **[Çekirdek veya özelliğe bağlı]** |
| `NFCGuvenlikOnayla` | String gorulenKod | Iki cihazda gorunen 6 haneli guvenlik kodunu karsilastirir; yalnizca ayni kod gorunuyorsa onaylayin **[Çekirdek veya özelliğe bağlı]** |
| `NFCEslesmeParmakIziniGetir` | Parametre yok | Onaylanmis NFC eslesmesinin SHA-256 parmak izini verir **[Çekirdek veya özelliğe bağlı]** |
| `NFCGuvenliVeriyiSifrele` | String veri | Onaylanmis NFC ECDH ortak anahtariyla AES-256-GCM sifreli paket olusturur **[Çekirdek veya özelliğe bağlı]** |
| `NFCGuvenliVeriyiCoz` | String paketJSON | Onaylanmis NFC ECDH ortak anahtariyla gelen AES-256-GCM paketi acar **[Çekirdek veya özelliğe bağlı]** |

## Keystore, şifreleme ve güvenli oturum (23)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `KeystoreAESAnahtariOlustur` | String anahtarAdi | Android Keystore icinde cihaza ozel AES-256-GCM anahtari olusturur veya mevcut anahtari korur **[Çekirdek veya özelliğe bağlı]** |
| `KeystoreIleSifrele` | String anahtarAdi,String metin | Metni Android Keystore AES-GCM anahtariyla sifreleyip IV ve veri alanli JSON verir **[Çekirdek veya özelliğe bağlı]** |
| `KeystoreIleSifreCoz` | String anahtarAdi,String sifreliJSON | Keystore ile sifrelenmis JSON verisini yalnizca ayni cihazdaki anahtarla acar **[Çekirdek veya özelliğe bağlı]** |
| `KeystoreAnahtariVarMi` | String anahtarAdi | Belirtilen Keystore anahtarinin mevcut olup olmadigini kontrol eder **[Çekirdek veya özelliğe bağlı]** |
| `KeystoreAnahtariniSil` | String anahtarAdi | Belirtilen Keystore anahtarini siler; bu anahtarla sifrelenen eski veriler artik acilamaz **[Çekirdek veya özelliğe bağlı]** |
| `CihazRSAKimligiOlustur` | String anahtarAdi | Bu cihaz icin Android Keystore icinde RSA-2048 alici kimligi olusturur **[Koşullu]** |
| `CihazAcikAnahtariniGetir` | String anahtarAdi | Cihaz RSA acik anahtarini Base64 olarak verir; ozel anahtar Keystore disina cikmaz **[Koşullu]** |
| `CihazKimlikParmakIziniGetir` | String anahtarAdi | Cihaz RSA acik anahtarinin SHA-256 parmak izini verir **[Koşullu]** |
| `VeriyiCihazAnahtariylaSifrele` | String aliciAcikAnahtarBase64,String veri | Veriyi alici cihazin RSA acik anahtariyla AES-GCM ve RSA-OAEP hibrit sifreleme kullanarak paketler **[Koşullu]** |
| `CihazAnahtariylaVeriyiCoz` | String anahtarAdi,String paketJSON | Alici cihaza hazirlanan HCHAT-PEER-1 paketini bu cihazdaki RSA ozel anahtariyla acar **[Koşullu]** |
| `AnahtariRoteEt` | String anahtarKokAdi | Belirtilen Keystore AES anahtarini rotasyonla yeni surume tasir; eski anahtari otomatik silmez **[Koşullu]** |
| `GuncelAnahtarSurumunuGetir` | String anahtarKokAdi | Anahtar kok adinin su anki surumlu Keystore alias adini verir **[Koşullu]** |
| `AnahtarYedeklemePaketiOlustur` | String anahtarAdi,String kurtarmaParolasi | Uygulama verileri icin parola korumali tasinabilir AES anahtari paketi olusturur; Android Keystore cihaz anahtarini disa aktarmaz **[Koşullu]** |
| `AnahtarYedegindenGeriYukle` | String paket,String kurtarmaParolasi | Parola korumali tasinabilir AES anahtar paketini acar ve Base64 anahtar malzemesini verir; parola en az 12 karakter **[Koşullu]** |
| `CihazGuvenlikPuaniniGetir` | Parametre yok | Cihazin guvenlik durumunu 0-100 arasi puan ve gerekcelerle JSON verir; kesin guvenlik sertifikasi degildir **[Koşullu]** |
| `GuvenliOturumBaslat` | String kullaniciKimligi,String cihazEtiketi | Yeni bir uygulama oturumu kaydi acar ve oturum kimligini verir **[Koşullu]** |
| `GuvenliOturumlariGetir` | Parametre yok | Kayitli guvenli oturumlari JSON olarak listeler **[Koşullu]** |
| `GuvenliOturumuSonlandir` | String oturumKimligi | Verilen oturumu sonlandirir **[Koşullu]** |
| `TumGuvenliOturumlariSonlandir` | Parametre yok | Tum guvenli oturumlari sonlandirir **[Koşullu]** |
| `VeriSHA256Dogrula` | String veri,String beklenenSHA256 | Bir verinin SHA-256 ozetini hesaplar **[Koşullu]** |
| `TekKullanimlikAnahtarOlustur` | Parametre yok | Tek kullanimlik Keystore AES anahtari olusturur ve alias adini verir **[Koşullu]** |
| `TekKullanimlikSifreleVeSil` | String anahtarAdi,String veri | Tek kullanimlik anahtarla sifreler ve islem sonunda anahtari siler **[Koşullu]** |
| `GuvenliDosyaVeAnahtarSil` | String goreliYol,String anahtarAdi | Uygulama ozel dosyasini ve belirtilen Keystore anahtarini siler; fiziksel flash hucre silinmesini garanti etmez **[Koşullu]** |

## Otomatik yedekleme (.hca) (28)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `OtomatikYedeklemeZamanla` | String veri,int aralikDakika | Eski .hcb sisteminden bagimsiz otomatik yedek gorevi kurar; veri bu cihazin Keystore anahtariyla sifrelenir. Aralik dakika, en az 15 **[Koşullu]** |
| `OtomatikYedeklemeyiDurdur` | Parametre yok | Bagimsiz otomatik yedek gorevini duraklatir; dosya ve gecmis korunur **[Koşullu]** |
| `OtomatikYedeklemeyeDevamEt` | Parametre yok | Kaydedilmis bagimsiz otomatik yedek gorevini devam ettirir **[Koşullu]** |
| `OtomatikYedeklemeDurumunuGetir` | Parametre yok | Otomatik yedekleme gorev durumunu Etkin, Duraklatildi veya Tanimlanmadi olarak verir **[Koşullu]** |
| `OtomatikYedeklemeGecmisiGetir` | Parametre yok | Otomatik yedekleme gecmisini tarih, saat, dosya, sonuc ve boyut alanlariyla JSON olarak verir **[Koşullu]** |
| `OtomatikYedeklemeSurumunuGetir` | String dosyaYolu | Otomatik .hca dosyasinin surumunu verir; desteklenmeyen veya bozuk dosyada -1 **[Koşullu]** |
| `OtomatikYedeklemeDogrula` | String dosyaYolu | Otomatik .hca yedegini Keystore ile acarak surum ve sifreli icerik dogrulamasi yapar **[Koşullu]** |
| `OtomatikYedeklemeVerisiniGuncelle` | String veri | Otomatik yedek gorevinde saklanacak en son mesaj/veri goruntusunu gunceller; mevcut gorev araligi ve gecmis korunur **[Koşullu]** |
| `OtomatikYedeklemeIceriginiGetir` | String dosyaYolu | Otomatik .hca yedek dosyasindaki sifreli icerigi bu cihazin Keystore anahtariyla acar **[Koşullu]** |
| `OtomatikYedeklemeSonDosyaYolunuGetir` | Parametre yok | Son basarili otomatik yedek dosyasinin uygulama ici tam yolunu verir **[Koşullu]** |
| `OtomatikYedeklemeSonZamaniniGetir` | Parametre yok | Son basarili otomatik yedeklemenin Unix milisaniye zamanini verir **[Koşullu]** |
| `OtomatikYedeklemeTakvimiAyarla` | String veri,String takvim | Yeni .hca otomatik yedekleme sistemini gunluk, haftalik veya aylik takvimle planlar; .hcb sisteminden bagimsizdir **[Koşullu]** |
| `OtomatikYedeklemeDegisiklikVarsaGuncelle` | String veri | Yeni otomatik yedekleme sistemine veri verisini yalnizca SHA-256 ozeti degistiyse kaydeder **[Koşullu]** |
| `OtomatikYedekVerisiniSikistir` | String veri | Yeni .hca yedek verisini GZIP ile sikistirir ve Base64 olarak verir; .hcb formatini degistirmez **[Koşullu]** |
| `OtomatikYedekVerisiniAc` | String base64 | GZIP sikistirmali yedek verisini Base64 girdisinden acar; acilan veri en fazla 64 MB **[Koşullu]** |
| `OtomatikYedekleriKarsilastir` | String ilkDosya,String ikinciDosya | Iki .hca yedegini SHA-256 ve icerik uzunluguna gore karsilastirip JSON sonuc verir **[Koşullu]** |
| `OtomatikYedeklemeGeriYuklemeOnizle` | String dosyaYolu | Geri yukleme onizlemesi icin .hca dosyasinin surum, zaman, boyut ve icerik turu bilgilerini verir; veriyi geri yuklemez **[Koşullu]** |
| `OtomatikYedeklemeGeriYuklemeIceriginiGetir` | String dosyaYolu | Dogrulanmis .hca yedek icerigini geri yukleme onizlemesinden sonra metin olarak verir; uygulama veritabanina otomatik yazmaz **[Koşullu]** |
| `OtomatikYedeklemeSonDegisiklikZamani` | Parametre yok | Yeni otomatik yedekleme sisteminin son degisiklik zamanini Unix milisaniye olarak verir **[Koşullu]** |
| `OtomatikYedeklemeVeriOzetiniGetir` | Parametre yok | Yeni otomatik yedekleme sisteminin son veri SHA-256 ozetini verir **[Koşullu]** |
| `OtomatikYedeklemeArtimliYedekOlustur` | String veri,int parcaBoyutu | Veriyi SHA-256 parcalarina ayirip yalnizca yeni parcalari sifreli saklar; manifest yolu dondurur **[Çekirdek veya özelliğe bağlı]** |
| `OtomatikYedeklemeArtimliYedegiGeriKur` | String manifestYolu | Artimli veya parola ile tasinmis HCA paketini parca hashlerini dogrulayarak UTF-8 veriye geri kurar; tasinabilir paket parcalarini bu cihazin Keystore anahtariyla yeniden korur **[Çekirdek veya özelliğe bağlı]** |
| `OtomatikYedeklemeTasinabilirArtimliPaketiOlustur` | String manifestYolu,String hedefYolu,String parola | Artimli HCA manifestini ve butun parcalarini parola korumali tek tasinabilir dosyaya paketler **[Koşullu]** |
| `OtomatikYedeklemeParolaylaKilitle` | String kaynakYolu,String hedefYolu,String parola | HCA yedegini kullanici parolasi ile AES-GCM ikinci katmanda kilitleyip hedefe yazar; parola en az 12 karakter **[Koşullu]** |
| `OtomatikYedeklemeKilidiniAc` | String kilitliYol,String parola,String hedefYol | Parola kilitli HCA paketini acar, HCA icerik turunu dogrular ve hedef dosyaya yazar **[Koşullu]** |
| `OtomatikYedeklemeSHA256Getir` | String dosyaYolu | HCA dosyasinin SHA-256 ozetini verir **[Koşullu]** |
| `OtomatikYedeklemeVeritabaninaGeriYukle` | String yedekYolu,String veritabaniURL,String dugumYolu,String kimlikTokeni | Dogrulanmis .hca tam veya artimli yedegini Firebase Realtime Database REST adresine JSON PUT ile geri yukler **[Koşullu]** |
| `OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat` | final String yedekYolu,final String veritabaniURL,final String dugumYolu,final String kimlikTokeni | Firebase Realtime Database geri yuklemesini arka planda baslatir; sonuc OtomatikYedeklemeVeritabaniSonucu olayiyla bildirilir **[Koşullu]** |

## Cihazlar arası aktarım (10)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `CihazlarArasiBaglantiDurumuGetir` | Parametre yok | Wi-Fi, mobil ag veya Bluetooth baglanti durumunu JSON olarak bildirir; NFC eslesmesini tek basina aktarim kanali saymaz **[Çekirdek veya özelliğe bağlı]** |
| `OrtakSifreliOturumBaslat` | String oturumEtiketi | Onayli NFC eslesmesi ve ag erisimi varsa ortak oturum kaydi acar; veri tasima soketi kurmaz **[Koşullu]** |
| `OrtakSifreliOturumDurumunuGetir` | Parametre yok | Ortak sifreli oturumun aktiflik ve eslesme bilgilerini JSON olarak verir **[Koşullu]** |
| `OrtakSifreliOturumuKapat` | Parametre yok | Ortak sifreli oturumu kapatir ve aktarim durumunu sifirlar **[Koşullu]** |
| `CihazlarArasiAktarimYuzdesiAyarla` | int yuzde | Aktarim yuzdesini 0-100 araliginda kaydeder; aktarimi gerceklestirmez, arayuz ilerleme durumunu tutar **[Çekirdek veya özelliğe bağlı]** |
| `CihazlarArasiAktarimYuzdesiniGetir` | Parametre yok | Ortak oturumun kaydedilmis aktarim yuzdesini verir **[Çekirdek veya özelliğe bağlı]** |
| `CihazlarArasiAktarimTamamlandiDogrula` | String alinanVeri,String beklenenSHA256 | Alinan aktarim verisinin SHA-256 ozetini beklenen ozetle karsilastirir; basariliysa oturum aktarimini tamamlandi isaretler **[Çekirdek veya özelliğe bağlı]** |
| `CihazlarArasiSunucuyuBaslat` | final int port,final String hedefGoreliYol | NFC ile onaylanmis cihazla ayni Wi-Fi/LAN uzerinden guvenli TCP dosya alicisini baslatir. Port 1024-65535; hedef yol uygulama dosya alanina gorelidir **[Çekirdek veya özelliğe bağlı]** |
| `CihazlarArasiDosyaGonder` | final String hedefIP,final int port,final String kaynakGoreliYol | NFC ile onaylanmis diger cihaza ayni Wi-Fi/LAN uzerinden dosyayi AES-256-GCM sifreleyerek gonderir; hedef IP ve port alici cihazdan alinmalidir **[Çekirdek veya özelliğe bağlı]** |
| `CihazlarArasiSunucuyuDurdur` | Parametre yok | Calisan cihazlar arasi TCP aktarim sunucusunu durdurur **[Çekirdek veya özelliğe bağlı]** |

## Yerel hava efektleri (15)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `HavaEfektleriniEkranaUygula` | Parametre yok | Yerel hava animasyonlarini WebViewer kullanmadan Android ekraninin uzerinde gosterir. AIX kendi Canvas cizimini kullanir. **[Koşullu]** |
| `HavaEfektleriniEkrandanKaldir` | Parametre yok | Ekrandaki yerel hava animasyon katmanini kaldirir; diger AIX ozelliklerini etkilemez. **[Koşullu]** |
| `HavaKosulunuSec` | String kosul | Yerel hava gorunumunu sec: kar, yagmur, sis, bulut, gunes, firtina veya temiz. Gercek hava verisi almaz. **[Alternatif/koşullu]** |
| `KarEfektiniEtkinlestir` | boolean b | Kar animasyonunu bagimsiz acar veya kapatir. **[Alternatif/koşullu]** |
| `YagmurEfektiniEtkinlestir` | boolean b | Yagmur animasyonunu bagimsiz acar veya kapatir. **[Alternatif/koşullu]** |
| `SisEfektiniEtkinlestir` | boolean b | Sis efektini bagimsiz acar veya kapatir. **[Alternatif/koşullu]** |
| `BulutEfektiniEtkinlestir` | boolean b | Bulut efektini bagimsiz acar veya kapatir. **[Alternatif/koşullu]** |
| `GunesEfektiniEtkinlestir` | boolean b | Gunes efektini bagimsiz acar veya kapatir. **[Alternatif/koşullu]** |
| `FirtinaEfektiniEtkinlestir` | boolean b | Firtina ve simsek efektini bagimsiz acar veya kapatir. **[Alternatif/koşullu]** |
| `TumHavaEfektleriniKapat` | Parametre yok | Tum yerel hava efektlerini kapatir. **[Koşullu]** |
| `EfektYogunluguAyarla` | int n | Animasyon yogunlugunu 1-100 araliginda ayarlar. **[Koşullu]** |
| `DinamikTemayiEtkinlestir` | boolean b | Otomatik yerel gunduz/gece temasini acar veya kapatir. **[Koşullu]** |
| `GunduzGeceModuAyarla` | String m | Tema modunu otomatik, gunduz veya gece olarak ayarlar. **[Koşullu]** |
| `EtkinEfektleriJSON` | Parametre yok | Etkin yerel efektleri JSON olarak verir; sicaklik veya meteorolojik veri icermez. **[Koşullu]** |
| `HavaEfektiHTMLGetir` | Parametre yok | Cevrimdisi animasyon HTML icerigini verir. Kodular WebViewer bileseninin LoadHtml bloguna aktararak ekranda goster. **[Eski/uyumsuz yöntem]** |

## Genel yardımcılar (1)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `RastgeleSayi` | int enAz, int enCok | En az ve en cok dahil rastgele tam sayi **[Koşullu]** |

## Sınıflandırma kontrolü (1)

| Blok | Parametreler | Açıklama |
|---|---|---|
| `OtomatikYedegiDisariAktar` | String kaynakYolu,String hedefYol | Uygulama ozelindeki .hca yedegini kullanicinin belirttigi hedef dosyaya aktarir; hedefe yazma izni gerekir **[Koşullu]** |

## Olaylar (19)

Olay blokları ayrı bir başlıkta listelenmiştir. Bunlar fonksiyon değildir; ilgili işlem tamamlandığında veya sonuç oluştuğunda tetiklenir.

| Olay | Parametreler | Açıklama |
|---|---|---|
| `BildirimIzniSonucu` | boolean verildi | Android bildirim izninin verilip verilmedigini bildirir |
| `ResimlerSecildi` | String dosyaYollari, String uriListesi, int adet | Secilen resim dosya yollarini ve URI degerlerini JSON dizileri olarak verir |
| `ResimSecildi` | String dosyaYolu, String uri | Tek bir secilen resmin kopya dosya yolunu ve kaynak URI degerini verir |
| `ResimBilgisi` | String dosyaYolu, long boyutBayt, String boyutMetni, long tarihUnixMs, String tarihKaynagi | Secilen resmin dosya boyutu ve mevcut belge tarih bilgisini verir; cekim tarihi garanti edilmez |
| `IndirmeDurumu` | boolean basarili,String mesaj,String dosyaAdi | Dosya indirme ve kullanicinin sectigi konuma kaydetme sonucunu bildirir |
| `YedekDurumu` | boolean basarili, String mesaj | Yedekleme veya geri yukleme isleminin sonucunu bildirir |
| `YedekGeriYuklendi` | String mesajlar | Sifre acildiktan sonra yedek icindeki mesaj verisini verir |
| `RehberIzniSonucu` | boolean verildi | Rehber okuma izninin sonucunu bildirir |
| `RehberListesiHazir` | com.google.appinventor.components.runtime.util.YailList kisiler, int kisiSayisi | Rehber kayitlarini [isim, telefon] alt listeleri halinde verir; her telefon numarasi ayri satirdir ve kisiSayisi satir sayisidir |
| `KonumIzniSonucu` | boolean verildi | Konum izninin sonucunu bildirir |
| `KonumSonucu` | double enlem, double boylam, String adres, String sehir, String ulke, String postaKodu | Son bilinen konumun koordinat ve adres bilgilerini verir |
| `IPKonumSonucu` | boolean basarili, String ip, String ulke, String ulkeKodu, String sehir, String bolge, String posta, String servisSaglayici, String saatDilimi, String hata | Genel IP adresi ve IP konum servislerinden gelen alanlari verir; bos alanlar servis tarafinda bulunamamis olabilir |
| `NFCEslesmeSonucu` | boolean basarili,String mesaj,String guvenlikKodu | NFC anahtar anlasmasi sonucunu ve iki cihazda karsilastirilacak guvenlik kodunu verir |
| `NFCGuvenlikOnaySonucu` | boolean basarili,String mesaj | NFC guvenlik kodu kullanici onayinin sonucunu bildirir |
| `OtomatikYedeklemeSonucu` | boolean basarili,String mesaj,String dosyaYolu,long zaman | Bagimsiz otomatik yedek gorevinin sonucunu, dosya yolunu ve zamanini bildirir |
| `TemaTercihiDegisti` | String tema,boolean basarili,String mesaj | Uygulama tema tercihi degistirildiginde sonucunu bildirir |
| `OtomatikYedeklemeVeritabaniSonucu` | boolean basarili,String sonucJSON | Arka planda calisan Firebase Realtime Database geri yuklemesinin JSON sonucunu bildirir |
| `CihazlarArasiAktarimSonucu` | boolean basarili,String mesaj,String yol,long bayt | Gercek cihazlar arasi sifreli dosya aktariminin sonucunu bildirir |
| `HavaEfektiDegisti` | String kosul | Yerel hava efekti secimi degistiginde tetiklenir. |

## Gerçek sadeleştirme için net notlar

1. `HavaEfektiHTMLGetir` WebViewer/HTML yoludur. Canvas tabanlı yerel efektleri kullanırken çağırma; eski proje uyumluluğu için kaynakta tutulmuştur.
2. `HavaEfektleriniEkranaUygula` yeni hava blokları tarafından otomatik çağrılır; normal kullanımda Kodular'dan ayrıca çağrılması gerekmez.
3. Hava koşulunu tek seçimle değiştireceksen `HavaKosulunuSec` kullan. Aynı anda birden fazla efekt kombinasyonu istiyorsan bağımsız efekt açma bloklarını kullan.
4. Profil renginde ARGB ve HEX blokları alternatif giriş yöntemleridir. Birini seçebilirsin; palet blokları yalnızca hazır palet arayüzü istiyorsan gerekir.
5. Basit bildirim ile gelişmiş/mesaj türüne özel bildirimler farklı kullanım seçenekleridir. İhtiyacın olmayan bildirim türlerini Kodular projenin bloklarından çağırma; AIX'ten silmek zorunda değilsin.
6. Ağ sayaçlarının Wi-Fi, mobil, günlük ve aylık sürümleri farklı raporlama kırılımlarıdır. Kullanıcıya hangi raporu sunacaksan o blokları kullan.
7. Yedekleme bloklarını tek tek “fazlalık” diye kaldırma. .hcb, otomatik .hca, artımlı paket, parola koruması ve veritabanına geri yükleme ayrı iş akışlarıdır.
8. AIA dosyası olmadan hangi blokların senin uygulama ekranlarında gerçekten kullanılmadığı belirlenemez. Bu nedenle bu rehberde hiçbir bloğu silinmiş olarak işaretlemedim.

## Koruma kararı

Bu düzenleme yalnızca dokümantasyondur. Mevcut AIX'in 172 fonksiyonunu, 19 olayını, blok isimlerini, parametrelerini ve çalışma davranışını değiştirmez.
