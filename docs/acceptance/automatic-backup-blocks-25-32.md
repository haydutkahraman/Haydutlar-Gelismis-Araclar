# Haydutlar Chat — Otomatik Yedekleme Blokları 25–32 Kabul Testleri

Sürüm hedefi: AIX 8.0.6 adayı  
Kaynak dalı: `feature/automatic-backup-25-32-audit-fixes-2026-12-30`

Bu doküman, `Yapıştırılan metin.txt` içindeki 25–32. blok satırlarını davranışsal kabul testlerine dönüştürür. Kaynak notta bu sekiz blok için 20–24. bloklardaki ayrıntı düzeyinde kabul senaryoları yoktur. Aşağıdaki testler mevcut arayüzler, veri modeli, şifreleme biçimleri ve geri yükleme güvenliği esas alınarak tamamlayıcı şartname olarak oluşturulmuştur.

## TXT parola doğrulaması — v2 davranışı

Yeni oluşturulan otomatik TXT yedekleri `HAYDUTLAR-TXT-BACKUP-2` biçimini kullanır. PBKDF2-HMAC-SHA256 çıktısı iki ayrı anahtara bölünür: AES-256-GCM şifreleme anahtarı ve HMAC-SHA256 parola doğrulama anahtarı. Doğrulama etiketi sabit zamanda karşılaştırılır ve AES-GCM AAD alanına da bağlanır.

| Test | Beklenen sonuç |
|---|---|
| V2 dosyasında yanlış parola | `PAROLA_DOGRULANAMADI`; GCM açma aşamasına geçilmez. |
| V2 dosyasında doğru parola, DATA/ciphertext değiştirilmiş | Parola doğrulayıcısı geçer; AES-GCM etiketi başarısız olur ve `DOSYA_BUTUNLUK_HATASI` verilir. |
| V2 dosyasında doğru parola, GZIP içeriği bozuk ama GCM etiketi geçerli | `SIKISTIRILMIS_VERI_BOZUK`. |
| V1 eski dosyada yanlış parola veya ciphertext değiştirilmiş | Eski biçimde parola doğrulayıcı alanı yoktur; geriye dönük uyumluluk için `PAROLA_VEYA_BUTUNLUK_HATASI` korunur. |
| V2 VERIFY alanı veya parola metaverisi değiştirilmiş | `PAROLA_DOGRULANAMADI`; mesaj, parola yanlışlığı ile VERIFY/üstbilgi bozulmasının bu durumda kesin ayrıştırılamadığını açıklar. |

Bu ayrım yeni TXT v2 dosyalarında yanlış parola ile şifreli DATA gövdesinin bozulmasını ayırır. V1 dosyalarına geriye dönük format dönüşümü yapılmaz ve eski yedeklerin baytları değiştirilmez. AES-GCM etiketi yine nihai şifreli veri bütünlüğü kontrolüdür.

## Ortak kurallar

- Altı kategori: `sohbetler`, `kisiler`, `profiller`, `kullaniciBilgileri`, `medyaKayitlari`, `uygulamaAyarlari`. Türkçe ve desteklenen İngilizce takma adları kabul edilir.
- Mevcut ve boş `[]`/`{}` kategori geçerlidir. Eksik kategori boş kabul edilmez.
- Parola, anahtar ve yedek içeriği olay parametrelerine veya loglara yazılmaz.
- Ön izleme/okuma blokları uygulama verisini kendiliğinden değiştirmez.
- TXT doğrulaması dosya yoluna, dosya parmak izine ve 15 dakikalık süreye bağlıdır. Ayrı TXT dosyaları için ayrı bağlamlar tutulur (en fazla 20).
- AES-GCM etiket hatası yanlış parola ile değiştirilmiş şifreli veriyi birbirinden ayıramaz. İkisi ortak `PAROLA_VEYA_BUTUNLUK_HATASI` sınıfında raporlanır.

## 25 — `OtomatikYedekleriKarsilastir`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 25-01 | Aynı iki tam yedek karşılaştırılır. | Altı kategori karşılaştırılabilir; eklenen/değişen/silinen 0, değişmeyen gerçek kayıt sayısıdır. |
| 25-02 | Her kategoride kayıt ekleme, değiştirme ve silme vardır. | Kategori bazlı ve toplam farklar doğru kayıt kimlikleriyle eşleşir. |
| 25-03 | JSON nesnesinin alan sırası değiştirilir; değerler aynıdır. | Sahte değişiklik sayılmaz. |
| 25-04 | Bir kategori yedeklerden birinde yoktur. | Eksik kategori boş küme kabul edilir. Önceki yedekteki bütün kayıtlar silinmiş, günceldeki bütün kayıtlar eklenmiş sayılır; kategori düzeyinde `KategoriSilindi`/`KategoriEklendi` durumu görünür ve kayıt farkları gizlenmez. |
| 25-05 | Kategori mevcut ama boştur (`[]`/`{}`). | Eksik sayılmaz; 0 kayıtla karşılaştırılır. |
| 25-06 | İki TXT yedeği farklı parolalarla şifrelenmiştir. | İkisi de önce 20. blokla ayrı ayrı doğrulanır; her dosyanın kendi bağlamı kullanılır. |
| 25-07 | Dosya doğrulamadan sonra değiştirilir veya bağlam süresi dolar. | İçerik okunmaz, hata sonucu döner. |
| 25-08 | Aynı kategori bir yedekte nesne, diğerinde dizi/scalar türündedir. | `TurUyusmazligi`; sayılar -1; tür uyuşmazlığı kayıt farkı gibi raporlanmaz. |

## 26 — `OtomatikYedeklemeGeriYuklemeOnizle`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 26-01 | TXT eski parolayla 20. blokta doğrulanır ve ön izlenir. | Doğrulanmış eski parola korunur; güncel parola ile üzerine yazılmaz. |
| 26-02 | Dosya tamamlanan yedek kataloğundadır. | Gerçek `yedeklemeID` katalogdan gelir; `onizlemeID` ayrı kalır. |
| 26-03 | HCA2-PLAIN taşınabilir paket ön izlenir. | Manifest kimliği, zamanı ve format sürümü okunur. |
| 26-04 | Altı kategoriden biri eksiktir. | Dosya bütünlüğü ayrı bildirilir; `kategoriSemasiTam=false`, `CATEGORY_SCHEMA_INCOMPLETE`; eksik sayısı -1. |
| 26-05 | HCA3/HCA4 kilitli paket doğrudan ön izlenir. | `PASSWORD_UNLOCK_REQUIRED`; önce 32. blok istenir. |
| 26-06 | Ön izleme tamamlanır. | Host verisi değişmez; otomatik geri yükleme veya geri dönüş yedeği oluşturulmaz. |
| 26-07 | Geri dönüş dosyası silinmiş/katalogdan çıkmıştır. | `geriDonusNoktasiHazir=false`; yalnızca tarih alanı yeterli sayılmaz. |

## 27 — `OtomatikYedeklemeGeriYuklemeIceriginiGetir`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 27-01 | TXT, 20. blokta doğrulanmıştır. | Aynı dosya yolu/parmak izi ve süresi geçerli bağlam içeriği açar. |
| 27-02 | İki TXT dosyası ayrı parolalarla doğrulanır. | Dosya başına bağlam korunur; ikinci doğrulama ilkini bozmaz. |
| 27-03 | Doğrulanan dosya baytları değiştirilir. | Parmak izi uyuşmazlığı nedeniyle içerik verilmez. |
| 27-04 | Genel yedek ön izlemesi yapılmıştır. | Yalnızca aynı dosyanın genel doğrulama bağlamı ile okunur. |
| 27-05 | Okuma biter. | Yalnızca içerik döndürülür; Firebase/host veritabanına yazılmaz, kaynak dosyanın üzerine yazılmaz. |

## 28 — `OtomatikYedeklemeArtimliYedekOlustur`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 28-01 | Başarılı tam temel yedek yoktur. | Artımlı yedek ve tamamlanan katalog kaydı oluşmaz. |
| 28-02 | Altı kategoride ekleme/değiştirme/silme vardır. | Kayıt düzeyindeki farklar doğru kategori ve kimliklere yazılır. |
| 28-03 | Nesne alan sırası değişmiştir, değerler aynıdır. | Sahte delta oluşturulmaz. |
| 28-04 | Kaynak veya temel snapshot'ta kategori eksiktir. | `kategorilerTam=false`; eksik kategori boş kabul edilmez, zincir kurulmaz. |
| 28-05 | Hiç değişiklik yoktur. | Yeni delta/başarılı katalog kaydı üretilmez. |
| 28-06 | Önceki zincir geçerlidir. | Tam temel ID, önceki artımlı ID ve artan zincir indeksi tutarlı olur. |
| 28-07 | Temel tam TXT yedeği eski parolalıdır. | 20. blokla o temel dosya doğrulanmışsa dosyaya bağlı eski parola kullanılır; yoksa kayıtlı güncel parola denenir. |
| 28-08 | Parça bozuk veya yanlış anahtarlıdır. | Yeniden yazılır, tekrar okunup doğrulanır; doğrulanamayan parça manifestte yer almaz. |
| 28-09 | İşlem hata verir. | O2 bir kez başarısız sonuç verir; yarım çıktı tamamlanan katalogda görünmez. |
| 28-10 | Bir kategorinin kök veri tipi temel yedekten farklıdır. | Delta üretilmez; kategori şema tipi değişimi açık hata olarak ele alınır. |

## 29 — `OtomatikYedeklemeArtimliYedegiGeriKur`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 29-01 | Geçerli tam temel ve zincir verilir. | ID/indeks bağlantıları kontrol edilir; doğru snapshot yeniden kurulur. |
| 29-02 | Temel veya ara manifest eksiktir. | İşlem başarısız olur; kısmi veri başarılı dönmez. |
| 29-03 | Manifest/parça/toplam hash değiştirilmiştir. | Hash/GCM kontrolü başarısız olur; veri güvenilir sayılmaz. |
| 29-04 | Temel TXT yedek eski parolalıdır. | 20. blokta temel dosyaya ait bağlam varsa eski parola kullanılır; yoksa güncel parola denenir. |
| 29-05 | Yeniden kurma başarılıdır. | Önce mevcut yerel snapshot için tamamlanan katalogda geri dönüş noktası oluşturulur, ardından yeniden oluşturulan snapshot metni döndürülür. Host veritabanı kendiliğinden değiştirilmez; gerçek uygulama ayrı host yazma işlemidir. |

## 30 — `OtomatikYedeklemeTasinabilirArtimliPaketiOlustur`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 30-01 | Geçerli artımlı zincir paketlenir. | Paket bağımsız tam snapshot taşır; kaynak zincire erişim gerektirmez. |
| 30-02 | Paket manifesti yazılır. | Kaynak yedek ID/zaman, temel ID, önceki artımlı ID, zincir indeksi ve ayrı paket ID korunur. |
| 30-03 | Paket şifrelenir. | HCA3 + GZIP + PBKDF2-HMAC-SHA256 600.000 iterasyon + AES-256-GCM kullanılır. |
| 30-04 | Paket başka cihaza taşınır ve açılır. | İçerik parçaları alıcı cihazın yerel Keystore anahtarıyla yeniden şifrelenir; kaynak cihaz anahtarına bağımlılık kalmaz. |
| 30-05 | Parça veya toplam hash bozuk. | Paketleme başarısız; doğrulanmamış hedef başarılı sayılmaz. |
| 30-06 | Manifest ve hedef aynı dosyadır. | İşlem reddedilir; kaynak korunur. |
| 30-07 | Çıktı yazılır. | Hedef SHA-256, geçici paket dosyasıyla eşleşmeden başarı dönmez. |
| 30-08 | Ham içerik 48 MB sınırını aşar. | İşlem kontrollü reddedilir. |

## 31 — `OtomatikYedeklemeParolaylaKilitle`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 31-01 | Genel yedek kilitlenir. | HCA4; GZIP + PBKDF2-HMAC-SHA256 600.000 iterasyon + AES-256-GCM kullanır. |
| 31-02 | Büyük girdi kilitlenir. | Akış tabanlı okuma/yazma yapılır; açık girdi 70 MB sınırını aşarsa işlem reddedilir. |
| 31-03 | Kaynak ve hedef aynı dosyadır. | İşlem reddedilir; kaynak değiştirilmez. |
| 31-04 | Şifreli hedefe yazılır. | Hedef SHA-256 geçici HCA4 çıktısıyla eşleşmeden başarı dönmez. |
| 31-05 | Parola, kaynak veya depolama hatası oluşur. | Başarısız sonuç; geçici dosyalar temizlenir, yarım paket başarılı sayılmaz. |

## 32 — `OtomatikYedeklemeKilidiniAc`

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| 32-01 | HCA4 açılır. | GCM etiketi doğrulanır; boyut sınırları uygulanır; tam doğrulama bitmeden hedefe düz metin kopyalanmaz. |
| 32-02 | Eski HCA3/LOCK-2 veya HCA2/LOCK-1 açılır. | Eski KDF/AAD/format uyumluluğu korunur. |
| 32-03 | Eski JSON HCA-LOCK-1/2 açılır. | Format tanınır; içerik sınırı ve yazım sonrası hash kontrolü geçer. |
| 32-04 | Yanlış parola veya değiştirilmiş şifreli veri vardır. | GCM doğrulaması başarısız; ortak parola/bütünlük hata sınıfı döner; hedefe kısmi düz metin yazılmaz. |
| 32-05 | Kaynak ve hedef aynı dosyadır. | İşlem başlamadan reddedilir; kilitli kaynak korunur. |
| 32-06 | Hedefe kopyalama tamamlanır. | Hedef SHA-256 açılmış geçici dosyayla eşleşmeden başarı dönmez. |
| 32-07 | İşlem hata/iptal ile biter. | Geçici şifre çözme ve sıkıştırma dosyaları temizlenir. |

## Çalıştırma ve kanıt durumu

- Kaynak statik denetimi ve AIX paket derlemesi CI'da yürütülmelidir.
- Android 10 / API 29 gerçek cihaz veya emülatör testinde SAF kalıcı URI izni, dosya okuma-yazma, geri okuma, yanlış parola, bozuk veri ve işlem kesintisi ayrıca test edilmelidir.
- Bu tablo kabul şartnamesidir; gerçek cihaz testleri yapılmış gibi sunulamaz.
- Başarılı CI derlemesi, Android 10 SAF/GCM cihaz testinin yerine geçmez.
- Eski manuel yedekleme sistemi bu kapsamın dışındadır ve değiştirilmez.
