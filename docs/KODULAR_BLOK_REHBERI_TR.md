# Haydutlar Gelişmiş Araçlar — Güncel Kodular blok rehberi

Bu rehber, **30 Aralık 2026 tarihli güncel AIX kaynak hattından** oluşturulmuştur. Eski AIA veya başka geliştirme dallarından alınmış blok adlarını içermez.

- Designer sürümü: **8**
- Fonksiyon: **116**
- Olay: **27**
- Toplam blok: **143**
- Derleme kaynağı: `src/com/haydutlar/chat/HaydutlarChat.java`
- Yerel yedekleme: Firebase/bulut yedekleme API'si yoktur.
- Hava efektleri: yalnızca Android `View`/`Canvas`; HTML/WebViewer hava bloğu yoktur.
- NFC ve cihazlar arası aktarım blokları bu AIX sürümünde bulunmaz.

## Kullanım ve güvenlik notları

- `...Iste` izin bloklarını ilgili özelliği kullanmadan önce çağır; sonuç olayını bekle.
- Asenkron işlemlerin sonucunu ilgili `...Hazir`, `...Sonucu` veya `...Durumu` olayından al.
- `KonumuGetir` tek blokla hem cihazın son bilinen konumunu hem IP konumunu sorgular. İki sonucun başarı ve hata alanları `KonumVeIPKonumSonucu` olayında birbirinden bağımsızdır.
- Yedekleme parolalarını en az 12 karakter kullan. Yeni yedek biçimleri AES-GCM ve SHA-256 tabanlı KDF kullanır; eski biçimler yalnızca geriye dönük okuma içindir.
- Dosya işlemlerinde uygulamaya özel dosya alanı ile kullanıcı tarafından seçilen ortak depolama klasörünü birbirinden ayır.
- Bazı büyük yedekleme, hash ve şifreleme fonksiyonları senkrondur; büyük girdilerde arayüzü meşgul edebilir. Bu rehber bunları test ederken küçük veri kullan.

## Otomatik yedekleme saatini ve takvimini ayarlama

Normal kullanımda kullanıcı saat ve takvim değerlerini kendisi yazmaz. İki ayrı blok ilgili Android seçicilerini otomatik açar:

1. `OtomatikYedeklemeZamanla` bloğunu çağır. Android'in 24 saatli saat seçicisi açılır. Kullanıcı saat ve dakikayı seçip onaylar; sonuç `OtomatikYedeklemeZamanlandi` olayından alınır.
2. `OtomatikYedeklemeTakvimiAyarla` bloğunu çağır. Önce Günlük/Haftalık/Aylık tekrarı seçtirir; başlangıç tarihi için tarih seçiciyi açar. Ardından bitiş tarihi veya süresiz devam seçeneği gelir. Haftalıkta gün listesi, aylıkta 1-31 gün seçicisi açılır. Seçim özeti onaylanınca sonuç `OtomatikYedeklemeTakvimiHazirlandi` olayından alınır.
3. Parola henüz hazırlanmamışsa `OtomatikYedeklemeParolasiniAyarla` bloğunu çağır; oluşturulan parola yalnızca `OtomatikYedeklemeParolasiHazirlandi` olayında verilir. Bu bloğun parametresi yoktur.
4. Güncel uygulama verisini `OtomatikYedeklemeVerisiniGuncelle` bloğuna JSON metni olarak ver ve `OtomatikYedeklemeVeriGuncellemeSonucu` olayından başarılı güncelleme sonucunu bekle.
5. `OtomatikYedeklemeSisteminiBaslat` bloğunu parametresiz çağır. Daha önce kaydedilmiş parola, veri, saat ve takvimi kullanır; kullanıcıdan saat/tarih metni istemez. Gerekli Android özel izinleri eksikse uygun sistem ayar ekranı açılır. İzin verilmeden otomatik yedekleme etkinleştirilmiş sayılmaz.

Saat seçimi ile tarih/tekrar takvimi bilerek ayrı tutulur: 04 numaralı blok yalnızca günlük çalışma saatini, 06 numaralı blok tekrar türünü ve tarih aralığını ayarlar.

## Fonksiyonlar

### Ağ istatistikleri (3)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `AgIstatistikleriniOku` | Yok | Olay/sonuç üzerinden | Ağ istatistiklerini tek seferde okur. AgIstatistikleriHazir olayındaki tüm trafik değerleri otomatik olarak B/KB/MB/GB/TB/PB/EB birimli metin olarak verilir; ayrıca biçimlendirme bloğu gerekmez. Arka plan takibi açıksa son zamanlanmış ölçümün tam tarih-saatini ve üzerinden geçen saniye/dakika/saat/gün süresini gösterir; okuma bloğu bu yaşı sıfırlamaz. Takip kapalıysa blok sayaçları anlık ölçer. |
| `ArkaPlanAgTakibiniBaslat` | int aralikSaniye | Olay/sonuç üzerinden | Uygulama ekranı kapalıyken ağ trafiği sayacını ön plan hizmeti ve periyodik sistem işiyle izlemeye çalışır. Android pil ve arka plan kuralları ölçümleri erteleyebilir; kesin zaman garantisi yoktur. Ölçüm aralığı saniye cinsindendir. |
| `ArkaPlanAgTakibiniDurdur` | Yok | Olay/sonuç üzerinden | Arka plan ağ trafiği hizmetini durdurur ve otomatik yeniden başlamayı kapatır. |

Ağ istatistikleri olayındaki 21 trafik değeri artık ham sayı değil, birimi eklenmiş metindir (ör. `75.15 MB`, `446 B`). Bu nedenle eski sayısal işlemler yerine metin bileşenlerine bağlanmalıdır. `VeriBicimlendir` adlı ayrı bir blok artık yok.

### Zaman ve biçimlendirme (4)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `GecenSureyiHesapla` | String sonSaat | Metin | Verilen saatten şu ana kadar geçen süreyi normal metin olarak verir. Saat HH:mm veya HH:mm:ss biçiminde girilir. Gece yarısı geçişini otomatik hesaplar. |
| `KalanSureyiHesapla` | String hedefSaat | Metin | Verilen saate kalan süreyi normal metin olarak verir. Saat HH:mm veya HH:mm:ss biçiminde girilir. Saat geçmişse sonraki günü hesaplar. |
| `IkiMesajArasiSureyiHesapla` | String ilkSaat, String ikinciSaat | Metin | İki mesajın HH:mm veya HH:mm:ss saatleri arasındaki süreyi normal metin olarak verir. İkinci saat ilk saatten küçükse gece yarısı sonrası kabul edilir. |
| `SaatBilgisiniGetir` | Yok | Metin | Cihazdaki güncel yerel saati HH:mm biçiminde normal metin olarak verir. |


### Diğer (7)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `MesajBildiriminiKimlikleGoster` | boolean giden, String mesajKimligi, String mesajTuru, String kisi, String mesajMetni, String medyaAdresi, String dosyaAdi, String bildirimAciklamasi | synchronized void | Sunucunun sabit ve benzersiz mesaj kimliğiyle en fazla bir bildirim gösterir. Sabit Android bildirim kimliği kullanılır; kayıt öncesi çökmede aynı bildirim güncellenir ve setOnlyAlertOnce yeniden uyarıyı önler. Bildirimden sonra kalıcı kayıt yapılır; süreç çökmesi tekrar çağrıda yeni bildirim yığını oluşturmaz. Aynı metinli farklı kimlikler engellenmez. |
| `GelenBildirimIzniIste` | Yok | Olay/sonuç üzerinden | Android 13 ve üzeri cihazlarda bildirim izni ister. Bu bloğu uygulama açılışında bir kez çağır. |
| `GuncelAnahtarSurumunuGetir` | String anahtarKokAdi | Metin | Anahtar kök adına ait mevcut sürümlü cihaz AES anahtar takma adını verir; Android 5.0-5.1'de uygulama özel alanındaki yazılım anahtarı da desteklenir. |
| `TumGuvenliOturumlariSonlandir` | Yok | Sayı | Bu cihazda saklanan tüm yerel oturum kayıtlarını sonlandırır; sunucu oturumlarını etkilemez. |
| `OtomatikYedegiDisariAktar` | String kaynakYolu, String hedefYol | Olay/sonuç üzerinden | Uygulamaya özel şifreli TXT yedeğini dosya yoluna veya önceden seçilmiş içerik URI hedefine aktarır. İçerik URI için okuma/yazma izni gerekir. |
| `TumHavaEfektleriniKapat` | Yok | Olay/sonuç üzerinden | Tüm yerel hava efektlerini kapatır. |

### Dosya ve medya (18)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `ResimSec` | Yok | Olay/sonuç üzerinden | Sistem resim seçicisini açar; seçilen resimleri ortak depolamada Haydutlar Chat/Resimler altına kaydeder. |
| `OrtakDepolamaIzniIste` | Yok | Olay/sonuç üzerinden | Android 5-9 için ortak depolama izni ister; izin verildiğinde klasörleri otomatik oluşturur. |
| `GelenMedyayiKaydet` | final String kaynakUriVeyaUrl, final String dosyaAdi, final String medyaTuru | Olay/sonuç üzerinden | Gelen medya URI veya HTTPS adresini alınan altındaki belirtilen medya klasörüne kaydeder. Mesaj alma akışı bu bloğu çağırmalıdır. |
| `DosyaSec` | Yok | Olay/sonuç üzerinden | Sistem dosya seçicisini açar ve seçilen dosyayı gönderilen/dosyalar klasörüne kaydeder. |
| `SesSec` | Yok | Olay/sonuç üzerinden | Sistem ses seçicisini açar ve seçilen dosyayı gönderilen/Sesler klasörüne kaydeder. |
| `MuzikSec` | Yok | Olay/sonuç üzerinden | Sistem müzik seçicisini açar ve seçilen dosyayı gönderilen/Müzikler klasörüne kaydeder. |
| `VideoSec` | Yok | Olay/sonuç üzerinden | Sistem video seçicisini açar ve seçilen dosyayı gönderilen/Videolar klasörüne kaydeder. |
| `HaydutlarKlasorKonumunuGetir` | Yok | Metin | Haydutlar Chat ortak klasörünün görünen kök yolunu verir. Android 10+ cihazlarda bu metin doğrudan dosya erişim izni değildir; içerik URI kullanın. |
| `DosyaIndir` | final String adres | Olay/sonuç üzerinden | HTTPS üzerinden dosya indirir ve uzantısını koruyarak ortak depolamadaki Haydutlar Chat/İndirilen Dosyalar klasörüne kaydeder. Güvenli olmayan HTTP yönlendirmelerini reddeder. |
| `DosyaKlasoruOlustur` | String goreliKlasor | Olay/sonuç üzerinden | Uygulamaya özel dosya alanında klasör oluşturur. |
| `DosyaYaz` | String goreliYol, String icerik | Olay/sonuç üzerinden | Uygulamaya özel dosya alanına UTF-8 metin yazar. |
| `DosyaOku` | String goreliYol | Metin | Uygulamaya özel dosya alanındaki UTF-8 metin dosyasını okur; en fazla 16 MB. |
| `DosyaVarMi` | String goreliYol | Mantıksal | Uygulamaya özel dosyanın varlığını kontrol eder. |
| `DosyaBoyutunuGetir` | String goreliYol | Sayı | Uygulamaya özel dosyanın bayt cinsinden boyutunu verir. |
| `DosyaSil` | String goreliYol | Olay/sonuç üzerinden | Uygulamaya özel dosyayı siler. |
| `DosyaYenidenAdlandir` | String eskiYol, String yeniYol | Olay/sonuç üzerinden | Uygulamaya özel dosyayı yeni göreli yola taşır veya yeniden adlandırır. |
| `DosyaListesiGetir` | String goreliKlasor | Metin | Uygulamaya özel klasör içeriğini ad, tür ve boyut bilgileriyle okunabilir metin olarak verir. |
| `DosyaSHA256Getir` | String goreliYol | Metin | Uygulamaya özel dosyanın SHA-256 özetini hesaplar; en fazla 128 MB. |

### Yerel yedekleme (30)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `HcbKurtarmaKayitlariniGetir` | Yok | Metin | Başarısız HCB geri alma işlemlerinden kalan kurtarma kayıtlarını listeler. Yeni snapshot ve yan kayıtlar Android bulut yedeğine alınmayan uygulama özel alanında tutulur; eski kayıtlar da okunur. |
| `HcbKurtarmaKopyalariniYenidenUygula` | Yok | Sayı | Daha önce SAF sağlayıcısı erişilemediği için tamamlanamayan HCB geri alma işlemlerini yeniden dener. Sağlayıcı ve klasör izni erişilebilir olmalıdır; başarılı kayıtlar temizlenir. |
| `MesajlariYedekle` | final String mesajlar, final String parola | Olay/sonuç üzerinden | Mesajları ve Haydutlar Chat klasöründeki dosyaları tek bir şifreli HCB arşivinde yedekler. Yeni HCHAT02 biçimi PBKDF2-HMAC-SHA256 (310.000 iterasyon) ve AES-256-GCM kullanır. Yeni parola 12-48 karakter uzunluğunda olmalıdır. |
| `YedegiGeriYukle` | final String parola | Olay/sonuç üzerinden | HCHAT02 (PBKDF2-HMAC-SHA256) yedeklerini ve geriye dönük uyumluluk için eski HCHAT01 (PBKDF2-HMAC-SHA1) yedeklerini parola ile geri yükler. |
| `OtomatikYedeklemeParolasiniAyarla` | Yok | Olay/sonuç üzerinden | Güçlü rastgele parola üretir ve korumalı yerel kasaya kaydeder. Parola yalnızca başarılı işlemde `OtomatikYedeklemeParolasiHazirlandi` olayından alınır. Android 6+ cihazlarda parola Android Keystore AES anahtarıyla korunur; Android 5.0-5.1 cihazlarda AES anahtarı Android Keystore RSA-2048 özel anahtarıyla sarılır. RSA anahtarının donanım destekli olması cihaz tarafından garanti edilmez. Oluşturulan TXT dosyaları aynı parola ile başka cihazda da açılabilir. |
| `OtomatikYedeklemeZamanla` | Yok | Olay/sonuç üzerinden | Android'in 24 saatli saat seçicisini otomatik açar. Seçilen saat kalıcı saklanır ve 06 numaralı takvimle birlikte kullanılır. Sonuç `OtomatikYedeklemeZamanlandi` olayıyla bildirilir. Sayısal dakika ayarı `OtomatikYedeklemeDakikasiniAyarla` bloğundadır. |
| `OtomatikYedeklemeSisteminiBaslat` | Yok | Olay/sonuç üzerinden | Daha önce belirlenmiş parola, veri, saat ve takvimi kullanarak otomatik yedeklemeyi başlatır. Ayarları değiştirmez. Eksik Android özel izinleri için sistem ayar ekranları açılır. |
| `OtomatikYedeklemeyiDurdur` | Yok | Olay/sonuç üzerinden | TXT otomatik yedekleme görevini duraklatır; oluşturulmuş dosyalar ve geçmiş korunur. |
| `OtomatikYedeklemeyeDevamEt` | Yok | Olay/sonuç üzerinden | Kaydedilmiş TXT otomatik yedekleme görevini devam ettirir. |
| `OtomatikYedeklemeDurumunuGetir` | Yok | Olay/sonuç üzerinden | Tutarlı durum anlık görüntüsünü `OtomatikYedeklemeDurumuHazir` olayında verir; kuyruk, depolama, anahtar, izin, gecikme, bütünlük ve geri yükleme alanlarını içerir. |
| `OtomatikYedeklemeGecmisiGetir` | int sayfa, int sayfaBoyutu | Metin | Otomatik yedekleme geçmişinin istenen sayfasını ve sayfa boyutunu döndürür. |
| `OtomatikYedeklemeTXTiceriginiGetir` | String dosyaYolu, String parola | Metin | Parola kullanarak taşınabilir TXT yedeğini açar ve özgün veri metnini verir. Dosya başka cihazda da aynı parola ile açılabilir. |
| `OtomatikYedeklemeTXTParolaylaDogrula` | String dosyaYolu, String parola | Mantıksal | Verilen parola ile TXT yedeğini doğrular; yanlış parola, bozuk veri veya desteklenmeyen biçimde false döndürür. |
| `OtomatikYedeklemeVerisiniGuncelle` | String veri | Olay/sonuç üzerinden | Otomatik TXT yedek görevinde saklanacak son veri görüntüsünü şifreli yerel önbellekte günceller. |
| `OtomatikYedeklemeIceriginiGetir` | String dosyaYolu | Metin | Eski HCA yedek içeriğini açmak için geriye dönük uyumluluk bloğu. |
| `OtomatikYedeklemeSonDosyaYolunuGetir` | Yok | Metin | Tamamlanmış otomatik yedek kataloğundaki en son erişilebilir dosyanın gerçek dosya yolunu verir; geçersiz veya artık bulunmayan dosya yolunu döndürmez. |
| `OtomatikYedeklemeTakvimiAyarla` | Yok | Olay/sonuç üzerinden | Takvim sihirbazını açar. Günlük/haftalık/aylık tekrar, başlangıç ve isteğe bağlı bitiş tarihi; haftalık ISO günleri; aylık 1-31 gün seçilir. Android tarih seçicileri ve seçim pencereleri otomatik açılır. Olmayan aylık gün o ayın son gününe çekilir. Gelişmiş JSON ayarı `OtomatikYedeklemeTakvimMetniniAyarla` ile yapılır. Sonuç `OtomatikYedeklemeTakvimiHazirlandi` olayıyla bildirilir. |
| `OtomatikYedeklemeTakvimMetniniAyarla` | String takvim | Olay/sonuç üzerinden | Gelişmiş kullanım için günlük/haftalık/aylık takvim tanımını JSON metni olarak kaydeder. Normal kullanıcı akışında bunun yerine seçicileri açan `OtomatikYedeklemeTakvimiAyarla` bloğunu kullanın. |
| `OtomatikYedeklemeDegisiklikVarsaGuncelle` | String veri | Olay/sonuç üzerinden | Yeni otomatik yedekleme sistemine veriyi yalnızca SHA-256 özeti değiştiyse kaydeder. |
| `OtomatikYedekVerisiniSikistir` | String veri | Metin | Yeni .HCA yedek verisini GZIP ile sıkıştırır ve Base64 olarak verir; .HCB biçimini değiştirmez. |
| `OtomatikYedekVerisiniAc` | String base64 | Metin | GZIP sıkıştırmalı yedek verisini Base64 girdisinden açar; açılan veri en fazla 64 MB. |
| `OtomatikYedekleriKarsilastir` | String ilkDosya, String ikinciDosya | Metin | İki şifreli TXT yedeğini yerel yedekleme parolasıyla açar ve içeriklerinin SHA-256 özetlerini karşılaştırır; yalnızca metin sonucu verir. |
| `OtomatikYedeklemeGeriYuklemeOnizle` | String dosyaYolu | Metin | Şifreli TXT yedeğinin sürüm, oluşturulma zamanı ve boyut bilgilerini düz metin olarak verir; içeriği geri yüklemez. |
| `OtomatikYedeklemeGeriYuklemeIceriginiGetir` | String dosyaYolu | Metin | Yerel parola ile doğrulanmış TXT yedeğinin açılmış veri metnini verir; veriyi otomatik olarak başka bir yere yazmaz. |
| `OtomatikYedeklemeVeriOzetiniGetir` | Yok | Metin | Yeni otomatik yedekleme sisteminin son veri SHA-256 özetini verir. |
| `OtomatikYedeklemeArtimliYedekOlustur` | String veri, int parcaBoyutu | Metin | Veriyi SHA-256 parçalarına ayirip yalnızca yeni parçaları şifreli saklar; manifest yolu döndürür. |
| `OtomatikYedeklemeArtimliYedegiGeriKur` | String manifestYolu | Metin | Artımlı yedeği doğrulayarak özgün veriyi tür-korumalı metin belgesi olarak verir. |
| `OtomatikYedeklemeTasinabilirArtimliPaketiOlustur` | String manifestYolu, String hedefYolu, String parola | Olay/sonuç üzerinden | Artımlı HCA manifestini HCA3 biçiminde PBKDF2-HMAC-SHA256 600.000 iterasyon ve AES-256-GCM ile parola korumalı tek dosyaya paketler. Eski HCA2 paketleri açılmaya devam eder. |
| `OtomatikYedeklemeParolaylaKilitle` | String kaynakYolu, String hedefYolu, String parola | Olay/sonuç üzerinden | HCA yedeğini HAYDUTLAR-HCA-LOCK-2 biçiminde PBKDF2-HMAC-SHA256 600.000 iterasyon ve AES-256-GCM ile kilitler. Eski LOCK-1 yedekleri de açılabilir; parola en az 12 karakter olmalıdır. |
| `OtomatikYedeklemeKilidiniAc` | String kilitliYol, String parola, String hedefYol | Olay/sonuç üzerinden | HCA3/LOCK-2 ve geriye dönük HCA2/LOCK-1 parola korumalı paketlerini doğrulayarak açar. |

### Bildirimler (8)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `MetinMesajiBildir` | String gonderen, String mesajMetni | Olay/sonuç üzerinden | Gelen metin mesajı için göndereni ve mesajın tam metnini bildirimde gösterir. |
| `ResimMesajiBildir` | String gonderen, String dosyaAdi, String medyaAdresi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gelen resim mesajı için isteğe bağlı dosya adı, medya adresi ve bildirim açıklaması alır. URL zorunlu değildir. |
| `DosyaMesajiBildir` | String gonderen, String dosyaAdi, String medyaAdresi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gelen dosya mesajı için isteğe bağlı dosya adı, medya adresi ve bildirim açıklaması alır. URL zorunlu değildir. |
| `SesMesajiBildir` | String gonderen, String sesIcerigi, String medyaAdresi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gelen ses mesajı için sesin metin içeriğini/açıklamasını ve isteğe bağlı medya adresini alır. URL zorunlu değildir. |
| `MuzikMesajiBildir` | String gonderen, String parcaAdi, String medyaAdresi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gelen müzik mesajı için parça adı, isteğe bağlı medya adresi ve bildirim açıklaması alır. |
| `VideoMesajiBildir` | String gonderen, String dosyaAdi, String medyaAdresi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gelen video mesajı için dosya adı, isteğe bağlı medya adresi ve bildirim açıklaması alır. |
| `GelenMesajBildiriminiOtomatikGoster` | String mesajTuru, String gonderen, String mesajMetni, String medyaAdresi, String dosyaAdi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gelen mesajı türüne göre alıcı cihazda otomatik bildirir. Parametreler: tür, gönderen, mesaj metni, medya adresi, dosya adı ve bildirim açıklaması. URL ve diğer medya alanları zorunlu değildir. |
| `GonderilenMesajDurumBildiriminiGoster` | String mesajTuru, String alici, String mesajMetni, String medyaAdresi, String dosyaAdi, String bildirimAciklamasi | Olay/sonuç üzerinden | Gönderen cihazda gönderim durumunu ayrı bir yerel bildirim olarak gösterir. Mesaj gönderimi başarılı olduktan sonra çağır; otomatik gönderim yapmaz. |

### Rehber (2)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `RehberIzniIste` | Yok | Olay/sonuç üzerinden | Kişi listesini okuyabilmek için rehber izni ister. |
| `RehberiOku` | Yok | Olay/sonuç üzerinden | Rehberdeki kişileri ad ve telefon numarası eşleşmiş alt listeler hâlinde A-Z sırasıyla okur. |

### Profil ve avatar (8)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `ProfilBasHarfiGetir` | String isim | Metin | İsmin profil avatarında gösterilecek baş harflerini verir. |
| `ProfilRenginiGetir` | String isim | Sayı | İsmin ilk harfine ait sabit profil rengini verir. |
| `HarfRenginiAyarla` | String harf, int renk | Olay/sonuç üzerinden | Bir harfin profil rengini ARGB renk değeriyle belirler. |
| `HarfRenginiHexAyarla` | String harf, String renkHex | Olay/sonuç üzerinden | Bir harfin profil rengini #RRGGBB veya #AARRGGBB onaltılık renk koduyla belirler. |
| `HarfRenginiSifirla` | String harf | Olay/sonuç üzerinden | Bir harfin özel profil rengini siler ve varsayılan renge döner. |
| `ProfilAvatarDosyasiOlustur` | String isim, int boyut | Metin | WhatsApp ve Telegram tarzı dairesel profil resmi dosyası oluşturur. Profil resmi seçilmemişse bu dosyayı Image.Picture özelliğine verin. |
| `ProfilRenkPaletiGetir` | Yok | Metin | Profil renk paletini satır satır HEX renk kodları olarak verir. |
| `ProfilRenkPaletiUygula` | String harf, int indeks | Olay/sonuç üzerinden | Profil harfine varsayılan paletten 0 tabanlı renk atar. |

### Konum ve IP (2)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `KonumIzniIste` | Yok | Olay/sonuç üzerinden | Cihazın yaklaşık veya hassas konumunu okuyabilmek için konum izni ister. Android 12 ve üzerindeki sürümlerde yaklaşık konum izni de kabul edilir. |
| `KonumuGetir` | Yok | Olay/sonuç üzerinden | Cihazın son bilinen konumunu ve genel IP adresine göre yaklaşık konumu birlikte sorgular. Sonuç ve hata alanları aynı olayda ayrı ayrı verilir. |

### Şifreleme ve güvenli oturum (17)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `CihazSifrelemeAnahtariOlustur` | Yok | Olay/sonuç üzerinden | Android 5.0+ cihazlarda yerel AES-256-GCM anahtarını hazırlar. Android 6+ Keystore kullanır; Android 5.0-5.1 uygulama özel alanında yazılım anahtarı kullanır ve donanım koruması sağlamaz. |
| `CihazAnahtariylaSifrele` | String metin | Metin | Android 5.0+ cihazlarda metni cihaz AES-GCM anahtarıyla sürümlü TXT paketine dönüştürür; Android 5.0-5.1 anahtarları uygulama özel alanında saklanır. |
| `CihazAnahtariylaSifreCoz` | String sifreliMetin | Metin | TXT şifre paketini yalnızca aynı cihazdaki AES anahtarıyla açar; Android 5.0-5.1 anahtarı uygulama özel alanından okunur. |
| `CihazAnahtariVarMi` | Yok | Mantıksal | Bu cihazda yerel şifreleme anahtarı bulunup bulunmadığını bildirir. |
| `CihazAnahtariniSil` | Yok | Olay/sonuç üzerinden | Bu cihazın yerel şifreleme anahtarını siler; bu anahtarla şifrelenmiş eski veriler artık açılamaz. |
| `CihazKimlikParmakIziniGetir` | String anahtarAdi | Metin | Yerel anahtar veya Android ID tabanlı sabit bir kimlik özeti verir. Donanım bütünlüğünü, cihaz sahipliğini veya donanım doğrulamasını (attestation) kanıtlamaz. |
| `AnahtariRoteEt` | String anahtarKokAdi | Metin | Belirtilen kök ad için yeni bir cihaz AES anahtarı sürümü oluşturur. Android 6+ Keystore, Android 5.0-5.1 uygulama özel alanı kullanır. Eski anahtarı silmez ve mevcut şifreli verileri yeniden şifrelemez. |
| `AnahtarYedeklemePaketiOlustur` | String anahtarAdi, String kurtarmaParolasi | Metin | Parola korumalı taşınabilir AES-256 anahtarı oluşturur, Android Keystore'a yükler ve aynı anahtarın metin tabanlı şifreli yedek paketini verir. Android 6+ gerekir. |
| `AnahtarYedegindenGeriYukle` | String paket, String kurtarmaParolasi | Metin | Parola korumalı taşınabilir AES anahtarını açar, Android Keystore'a aynı takma adla yükler ve anahtar malzemesini değil takma adını verir. Android 6+ gerekir. |
| `CihazGuvenlikPuaniniGetir` | Yok | Metin | Ekran kilidi, hata ayıklama ve güvenlik yamasının tarihsel güncelliği gibi yerel göstergeleri puanlar; donanım veya sistem bütünlüğü sertifikası değildir. |
| `GuvenliOturumBaslat` | String kullaniciKimligi, String cihazEtiketi | synchronized String | Bu cihazda yerel oturum kaydı açar; sunucu kimlik doğrulaması veya başka cihazdan oturum kapatma yapmaz. En fazla 50 kayıt ve 30 günlük geçmiş tutulur. |
| `GuvenliOturumlariGetir` | Yok | synchronized String | Bu cihazda saklanan yerel oturum kayıtlarını listeler; sunucu oturumlarını göstermez. 30 günden eski kayıtları listeden çıkarır. |
| `GuvenliOturumuSonlandir` | String oturumKimligi | Olay/sonuç üzerinden | Yalnızca bu cihazdaki belirtilen yerel oturum kaydını sonlandırır; sunucu oturumlarını etkilemez. |
| `VeriSHA256Dogrula` | String veri, String beklenenSHA256 | Mantıksal | Verinin SHA-256 özetini hesaplar ve beklenen özetle karşılaştırır. |
| `TekKullanimlikAnahtarOlustur` | Yok | Metin | Tek kullanımlık Keystore AES anahtarı oluşturur ve takma adını verir. |
| `TekKullanimlikSifreleVeSil` | String anahtarAdi, String veri | Metin | Tek kullanımlık anahtarla şifreler ve işlem sonunda anahtarı siler. Bu işlemden sonra şifreli veri çözülemez; geri alma bloğu bulunmaz. |
| `GuvenliDosyaVeAnahtarSil` | String goreliYol, String anahtarAdi | Olay/sonuç üzerinden | Uygulamaya özel dosyayı ve yalnızca bu uzantının tek kullanımlık haydut_one_ anahtarını siler. Diğer Keystore anahtarları korunur; fiziksel flash bellek hücrelerinin silinmesi garanti edilmez. |

### Sistem ve tema (5)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `SistemKoyuTemaMi` | Yok | Mantıksal | Android sistem koyu tema kullanıyorsa true döndürür. |
| `SistemAnimasyonlariEtkinMi` | Yok | Mantıksal | Android sistem ayarlarından pencere ve geçiş animasyonlarının etkin olup olmadığını bildirir. |
| `SistemDiliniGetir` | Yok | Metin | Android sistem dilini BCP-47 etiketinde verir; örnek tr-TR. |
| `TemaTercihiniAyarla` | String tema | Olay/sonuç üzerinden | Uygulama tema tercihini sistem, açık veya koyu olarak kaydeder; Android 12+ cihazlarda uygulama gece modunu da ayarlar. |
| `TemaTercihiniGetir` | Yok | Metin | Uygulamanın kaydedilmiş tema tercihini sistem, açık veya koyu olarak verir. |

### Yerel hava efektleri (12)

| Blok | Parametreler | Çıkış | Açıklama |
|---|---|---|---|
| `HavaEfektleriniEkranaUygula` | Yok | Olay/sonuç üzerinden | Yerel hava efektlerini Android ekranında mevcut Canvas çizimiyle gösterir. |
| `HavaEfektleriniEkrandanKaldir` | Yok | Olay/sonuç üzerinden | Ekrandaki yerel hava animasyon katmanını kaldırır; diğer AIX özelliklerini etkilemez. |
| `HavaKosulunuSec` | String kosul | Olay/sonuç üzerinden | Yerel hava görünümünü seç: kar, yağmur, sis, bulut, güneş, fırtına veya temiz. Gerçek hava verisi almaz. Geçersiz değer verilirse mevcut efektler korunur. |
| `KarEfektiniEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Kar animasyonunu bağımsız açar veya kapatır. |
| `YagmurEfektiniEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Yağmur animasyonunu bağımsız açar veya kapatır. |
| `SisEfektiniEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Sis efektini bağımsız açar veya kapatır. |
| `BulutEfektiniEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Bulut efektini bağımsız açar veya kapatır. |
| `GunesEfektiniEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Güneş efektini bağımsız açar veya kapatır. |
| `FirtinaEfektiniEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Fırtına ve şimşek efektini bağımsız açar veya kapatır. |
| `EfektYogunluguAyarla` | int yogunluk | Olay/sonuç üzerinden | Animasyon yoğunluğunu 1-100 aralığında ayarlar. |
| `DinamikTemayiEtkinlestir` | boolean etkin | Olay/sonuç üzerinden | Otomatik yerel gündüz/gece temasını açar veya kapatır. |
| `GunduzGeceModuAyarla` | String mod | Olay/sonuç üzerinden | Tema modunu otomatik, gündüz veya gece olarak ayarlar. |

## Olaylar (27)

| Olay | Parametreler | Açıklama |
|---|---|---|
| `AgIstatistikleriHazir` | String baglantiTuru, String toplamDonemGonderilenBayt, String toplamDonemAlinanBayt, String toplamDonemTrafikBayt, String wifiGonderilenBayt, String wifiAlinanBayt, String mobilGonderilenBayt, String mobilAlinanBayt, String gunlukGonderilenBayt, String gunlukAlinanBayt, String gunlukToplamTrafikBayt, String gunlukWifiGonderilenBayt, String gunlukWifiAlinanBayt, String gunlukMobilGonderilenBayt, String gunlukMobilAlinanBayt, String aylikGonderilenBayt, String aylikAlinanBayt, String aylikToplamTrafikBayt, String aylikWifiGonderilenBayt, String aylikWifiAlinanBayt, String aylikMobilGonderilenBayt, String aylikMobilAlinanBayt, String sonOlcumBilgisi | Bu uygulamanın UID ağ trafiğini birimiyle birlikte okunabilir metin olarak verir. Tüm toplam, Wi-Fi, mobil, günlük ve aylık trafik alanları otomatik olarak B, KB, MB, GB, TB, PB veya EB biçiminde sunulur. Cihazdaki diğer uygulamalar dahil değildir; Wi-Fi/mobil alt toplamlar yalnızca art arda iki ölçümde bağlantı türü aynıysa sınıflandırılır. Android ölçüm aralıkları nedeniyle değerler yaklaşıktır. |
| `IslemSonucu` | String islem, boolean basarili, String mesaj | Komut bloğu olarak çalıştırılan işlemin adını, başarısını ve sonuç mesajını bildirir. |
| `OrtakDepolamaSonucu` | boolean basarili, String mesaj | Ortak depolama izni ve klasör hazırlık sonucunu bildirir. |
| `GelenMedyaKaydedildi` | boolean basarili, String mesaj, String kayitKonumu | Gelen medya kaydetme işleminin sonucunu ve kayıt konumunu bildirir. |
| `MedyaSecildi` | String medyaTuru, String dosyaAdi, String kayitKonumu, String kaynakUri | Seçilen medyanın türünü, adını, kayıt konumunu ve kaynak URI bilgisini bildirir. |
| `ResimlerSecildi` | String dosyaYollari, String uriListesi, int adet | Ortak depolamaya kaydedilen resim konumlarını (dosya yolu veya content URI) ve kaynak URI değerlerini satır satır verir. |
| `ResimSecildi` | String dosyaYolu, String uri | Tek bir seçilen resmin ortak depolama konumunu (dosya yolu veya content URI) ve kaynak URI değerini verir. |
| `ResimBilgisi` | String dosyaYolu, long boyutBayt, String boyutMetni, String tarihSaat, String tarihKaynagi | Seçilen resmin dosya boyutunu ve belge/kopyalama tarihinden elde edilen yerel saat bilgisini HH:mm metniyle verir; çekim saati garanti edilmez. |
| `IndirmeDurumu` | boolean basarili, String mesaj, String dosyaAdi | Dosya indirme ve otomatik klasöre kaydetme sonucunu bildirir. |
| `YedekDurumu` | boolean basarili, String mesaj | Yedekleme veya geri yükleme işleminin sonucunu bildirir. |
| `YedekGeriYuklendi` | String mesajlar | Şifre açıldıktan sonra yedek içindeki mesaj verisini verir. |
| `GelenBildirimIzniSonucu` | boolean verildi | Bildirim izni isteğinin sonucunu bildirir. |
| `RehberIzniSonucu` | boolean verildi | Rehber okuma izni isteğinin sonucunu bildirir. |
| `RehberListesiHazir` | com.google.appinventor.components.runtime.util.YailList kisiler, int kisiSayisi | Rehber kayıtlarını [isim, telefon] alt listeleri halinde verir; her telefon numarası ayrı satırdır ve kişiSayısı satır sayısıdır. |
| `KonumIzniSonucu` | boolean verildi | Konum izni isteğinin sonucunu bildirir. |
| `KonumVeIPKonumSonucu` | boolean cihazKonumuBasarili, double enlem, double boylam, String adres, String cihazSehri, String cihazUlkesi, String cihazPostaKodu, boolean ipKonumuBasarili, String ip, String ipUlkesi, String ipUlkeKodu, String ipSehri, String ipBolgesi, String ipPostaKodu, String ipServisSaglayici, String ipSaatDilimi, String cihazKonumHatasi, String ipKonumHatasi | KonumuGetir işleminin cihaz ve IP konumu sonuçlarını birlikte bildirir. IP konumu genel ağ çıkışına göre tahminidir. |
| `OtomatikYedeklemeParolasiHazirlandi` | boolean basarili, String parola, String mesaj | Otomatik yedekleme parolasının hazırlanma sonucunu bildirir. Parola yalnızca başarılı işlemde verilir. |
| `OtomatikYedeklemeDurumuHazir` | String sorguID, boolean basarili, String genelDurum, boolean etkin, boolean yedeklemeDevamEdiyor, String sonIslemDurumu, String sonIslemID, int bekleyenGorevSayisi, int calisanGorevSayisi, int tamamlananGorevSayisi, int basarisizGorevSayisi, int ilerlemeYuzdesi, String islenenDosya, String sonHataKodu, String sonHataAciklamasi, long bosDepolamaBayt, long gerekliDepolamaBayt, String parolaDurumu, String anahtarDurumu, boolean anahtarErisilebilir, boolean anahtarDogrulanabilir, boolean anahtarKurtarilabilir, String anahtarKimligi, int anahtarSurumu, String kurtarmaPaketiDurumu, String kurtarmaPaketiYolu, long sonrakiYedeklemeZamani, long sonBasariliYedeklemeZamani, long sonDegisiklikZamani, long sonGuncellemeZamani, long durumSorgulamaZamani, String veriGuncelligi, long planlananYedeklemeZamani, long gercekBaslamaZamani, long zamanlamaSapmasiMs, String zamanlamaGecikmeNedeni, String androidArkaPlanZamanlamaDurumu, int kacirilanYedekSayisi, long sonDogrulamaZamani, String sonDogrulamaSonucu, String dogrulananYedekID, String dogrulamaHataKodu, int yenidenDenemeBekleyenGorevSayisi, String geriYuklemeDurumu, String sonKayitliDurum, String canliDurum, long sonCanliKontrolZamani, String sonrakiIslem, boolean takiliGorevVar, String takiliGorevID, long beklemeSuresiMs, String beklemeNedeni, long sonIlerlemeZamani, String izinDurumu, String snapshotID, String hataKodu, String mesaj | OtomatikYedeklemeDurumunuGetir çağrısının tek ve tutarlı durum snapshot'ını döndürür. Alanlar sırasıyla sorgu/sonuç, sistem ve kuyruk, depolama, parola-anahtar-kurtarma, zamanlama, bütünlük, geri yükleme, canlı durum, takılı görev ve izin bilgileridir. Gizli parola veya anahtar malzemesi içermez. |
| `OtomatikYedeklemeZamanlandi` | boolean basarili, String saat, String mesaj | 04 numaralı saat seçicisinin sonucunu bildirir; saat 24 saat biçimindedir. |
| `OtomatikYedeklemeTakvimiHazirlandi` | boolean basarili, String tekrarTuru, String baslangicTarihi, String bitisTarihi, String mesaj | 06 numaralı takvim sihirbazının ve gelişmiş JSON ayarının sonucunu bildirir. |\n| `OtomatikYedeklemeSonucu` | boolean basarili, String islemID, String yedeklemeID, String durum, String yedeklemeTuru, String dosyaAdi, String dosyaYolu, String dosyaURI, long dosyaBoyutu, int islenenKayitSayisi, int ilerlemeYuzdesi, long baslamaZamani, long bitisZamani, long sureMs, String butunlukDurumu, String anahtarKimligi, String hataKodu, String mesaj | Otomatik yedekleme sonucunu 18 alanla bildirir. Parola veya anahtar malzemesi içermez; anahtarın yalnızca kimliğini verir. |
| `OtomatikYedeklemeyeDevamEdildi` | boolean basarili, String durum, int kuyrukSayisi, int tamamlananSayisi, int basarisizSayisi, String mesaj | Durdurulmuş otomatik yedekleme sisteminin güvenli biçimde devam ettirilmesini ve kaçırılmış görev kuyruğunun özetini bildirir. |
| `OtomatikYedeklemeVeriGuncellemeSonucu` | boolean basarili, String islemID, String durum, int islenenKayitSayisi, int bekleyenKayitSayisi, int basarisizKayitSayisi, int ilerlemeYuzdesi, String hataKodu, String mesaj | Arka plandaki otomatik veri güncellemesinin ilerleme ve sonuç bilgisini bildirir. |
| `TemaTercihiDegisti` | String tema, boolean basarili, String mesaj | Uygulama tema tercihi değiştirildiğinde sonucunu bildirir. |
| `OtomatikYedeklemeDegisiklikKontrolSonucu` | boolean basarili, boolean degisiklikVar, String islemID, int yeniKayitSayisi, int degisenKayitSayisi, int silinenKayitSayisi, int kuyrugaEklenenSayisi, int bekleyenKayitSayisi, int basarisizKayitSayisi, String durum, String hataKodu, String mesaj | Altı veri kategorisindeki değişiklik kontrolünün sonucunu ve 10. bloğa aktarılan kayıt sayılarını bildirir. |
| `OtomatikYedeklemeVeriOzetiHazir` | boolean basarili, String ozetID, String veriSurumu, long toplamKayitSayisi, long toplamVeriBoyutu, int bekleyenKayitSayisi, int basarisizKayitSayisi, String kategoriOzeti, long olusturulmaZamani, String hataKodu, String mesaj | Otomatik yedekleme deposundaki altı veri kategorisinin salt okunur özetini bildirir. |
| `HavaEfektiDegisti` | String kosul | Yerel hava efekti seçimi değiştiğinde tetiklenir. |

## Test kapsamı ve sınırlar

AIX derleme denetimi, kaynak açıklamalarını Designer metaverisiyle ve paketlenmiş Java sınıf imzalarıyla karşılaştırır. Bu kontrol blok adlarının, parametre sayılarının/türlerinin ve dönüş türlerinin tutarlı olduğunu doğrular. Android cihazdaki izin pencereleri, dosya sağlayıcıları, bildirimler, pil politikaları ve gerçek ağ koşulları ayrıca cihazda denenmelidir.
