# Haydutlar Sohbet – Gelişmiş Araçlar AIX

Bu depo, Kodular / MIT App Inventor için Haydutlar Sohbet yardımcı uzantısının kaynak kodunu ve AIX derleme iş akışını içerir.

## Güncel paket kapsamı

- Güncel AIX sürümü: v8.1.0
- Blok sayısı: 141 fonksiyon ve 41 olay (toplam 182 blok)
- Android minimum sürümü: 5.0 (API 21)
- Hava efektleri: yerel Android Canvas çizimi; HTML/WebView yolu yok
- Bileşen: `com.haydutlar.chat.HaydutlarChat`
- Derleme kaynağı: `src/com/haydutlar/chat/HaydutlarChat.java`
- Kök `HaydutlarChat.java`: derleme kaynağının eşlenmiş kopyası
- Derleme: `.github/workflows/aix.yml`

**Önemli:** Kodular'a yüklenen AIX'in blok paleti, kullanılabilir blokların kesin kaynağıdır. Bu README eski geliştirme notlarını ve artık pakette bulunmayan NFC/RSA/başka aktarım bloklarını güncel özellik olarak listelemez. Geçmiş sürüm notları güncel blok varlığı veya davranışı için kanıt değildir.

## Resim seçici

`ResimSec` tekli ve çoklu seçim desteğini korur; sonuç her başarılı seçim paketi için yalnızca bir kez `ResimSecildi` olayında verilir. Olayın mevcut sekiz parametresi değişmedi: yollar, kaynak URI'ler, dosya adları, bayt boyutları, biçimlendirilmiş boyutlar, tarih/saatler, tarih kaynakları ve adet.

Resim doğrulaması artık yalnızca belge sağlayıcısının MIME cevabına bağlı değildir. Sağlayıcı MIME bilgisini boş veya genel döndürürse dosya imzası ve bilinen resim uzantıları da kontrol edilir. Kaynak adı yoksa uzantı MIME türüne göre üretilir. Android 10 ve üzerindeki kopyalar `MediaStore.Images` koleksiyonuna `IS_PENDING` akışıyla yazılıp tamamlandığında yayımlanır; Android 9 ve altı için mevcut ortak klasör davranışı korunur.

Bir seçimde en fazla 20 resim alınır ve tüm kopyaların toplam boyutu 100 MB ile sınırlıdır. Seçim kopyalanırken işlem kilidi açık kalır. Çoklu seçimde tek bir resim bile kopyalanamaz veya metadata hazırlanamazsa o işlemde oluşturulmuş bütün kopyalar temizlenir; yarım sonuç olayı gönderilmez.

## Bağımsız dosya ve medya seçicileri

Dört seçici ayrı Android istek kodu, ayrı bekleyen-seçim durumu, ayrı sonuç işleyicisi ve ayrı olay kullanır. Bir seçicinin seçimi, iptali veya hatası başka bir seçicinin olayını tetiklemez.

| Başlatma bloğu | Sonuç olayı | Seçim filtresi | Kayıt klasörü |
|---|---|---|---|
| `DosyaSec` | `DosyaSecildi` | Her tür dosya (`*/*`) | `Gönderilen/Dosyalar` |
| `SesSec` | `SesSecildi` | Tüm ses türleri (`audio/*`) | `Gönderilen/Sesler` |
| `MuzikSec` | `MuzikSecildi` | Yaygın müzik biçimleri için MIME/uzantı beyaz listesi | `Gönderilen/Müzikler` |
| `VideoSec` | `VideoSecildi` | Video (`video/*`) | `Gönderilen/Videolar` |

Her yeni sonuç olayı dört metin parametresi döndürür: `dosyaAdi`, `kayitKonumu`, `kaynakUri`, `mimeTuru`. Dosya seçici filtresizdir; ses seçici konuşma kayıtları dâhil tüm ses türlerini kabul eder. Müzik seçici ise MP3, M4A, AAC, FLAC, OGG, OPUS, WAV, WMA, AIFF, ALAC ve MIDI gibi yaygın biçimlerle sınırlandırılır; sistem belge sağlayıcısının MIME bilgisini eksik vermesi durumunda dosya uzantısı da doğrulanır.

Eski ortak `MedyaSecildi` olayı kaldırılmıştır. Bu olayı kullanan eski Kodular projelerinde ilgili akış, kullandığı seçiciye karşılık gelen yeni olaya taşınmalıdır. Mevcut `ResimSec` / `ResimSecildi` akışı ve resim metadata parametreleri bu düzenlemenin kapsamı dışındadır ve aynen korunur.

## Güvenlik ve veri işleme

### HCB parola korumalı yedek

Yeni HCB dosyaları `HCHAT02` biçiminde oluşturulur:
- PBKDF2-HMAC-SHA256, 310.000 iterasyon ve 256-bit türetilmiş anahtar.
- AES-256-GCM, 12 bayt nonce ve 128-bit doğrulama etiketi.
- Parola türetme, eski Android sağlayıcılarında SHA-256 PBKDF2 desteği yoksa Mac tabanlı uyumlu uygulamaya düşer.

Eski `HCHAT01` dosyaları geriye dönük uyumluluk için açılmaya devam eder; bu eski biçimin PBKDF2-HMAC-SHA1 türetmesi yalnızca eski yedekleri çözmek için tutulur. Yeni dosyalar eski SHA-1 biçiminde üretilmez. Eski HCB dosyasını yeni biçime geçirmek için uygulamada eski dosyayı açıp yeniden yedeklemek gerekir.

HCB geri yükleme, dosyaları hedefe yazmadan önce geçici alana çıkarır ve mevcut hedeflerin geri alma kopyalarını hazırlar. Geri alma başarısız olursa kurtarma kayıtları ve kopyaları yeni sürümde Android Auto Backup kapsamı dışında kalan `getNoBackupFilesDir()` alanında korunur; eski `filesDir/hcb_recovery` kayıtları da geriye dönük okunur. SAF sağlayıcısı erişilemez durumdaysa uzantı sağlayıcı yerine yazamaz; sağlayıcı tekrar erişilebilir olduğunda kurtarma yeniden denenmelidir. Kurtarma hedefi, seçilmiş SAF ağacının belge kimliğiyle yol öneki üzerinden doğrulanır; hedef URI yanlışlıkla ağaç URI sanılarak reddedilmez. Geri alma sırasında silme yanıtı belirsizse hedefin gerçekten kaybolduğu sorgulanarak doğrulanır.

### Android 5.0–5.1 anahtar saklama

Android 5.0–5.1 (API 21–22) üzerinde AES anahtarı artık düz metin olarak uygulama dosyasında tutulmaz. AES anahtarı, AndroidKeyStore içinde saklanan RSA-2048 özel anahtarıyla sarılır; uygulama dosyasında yalnızca RSA ile şifrelenmiş anahtar zarfı bulunur. Zarf mevcutken RSA özel anahtarı kayıpsa yeni anahtar üretip eski zarfı yanlış anahtarla açmayı denemez; açık kurtarma hatası verir. Önceki sürümden kalan düz AES anahtarı varsa, ilk erişimde RSA ile sarılmış biçime taşınır ve yeni zarf güvenli biçimde yazıldıktan sonra eski dosya silinir. AndroidKeyStore özel anahtarının donanım destekli olması cihazın donanımına/uygulamasına bağlıdır; donanım destekli olduğu varsayılmaz. Bu yaklaşım önceki düz dosya anahtarına göre korumayı artırır ancak Android 6+ AES Keystore ile aynı güvenceyi her cihazda garanti etmez.

### Yeni yerel bildirim motoru (v2.0)

Eski mesaj bildirim altyapısına ait dokuz giriş bloğu kaldırıldı ve yerine yerel AIX tabanlı bildirim motoru eklendi. Bildirim motoru FCM veya harici push servisi kullanmaz.

- Bildirim kimlikleri `HCN-` önekli UUID v4 biçimindedir ve uygulama-özel SQLite veritabanında saklanır.
- Öncelik 1–9 arasındadır: 1 en düşük, 9 kritik. Android kanalları bu dokuz değeri sistemin desteklediği önem seviyelerine eşler.
- `BildirimGoster` tarih ve saat için iki ayrı Text parametresi alır. Tarih `yyyy-MM-dd`, saat `HH:mm` veya `HH:mm:ss` biçimindedir. Boş/geçersiz alan cihazın mevcut tarih veya saat değeriyle tamamlanır; iki alan da geçersizse cihazın mevcut tarih ve saati kullanılır.
- VeriPaketi Kodular Dictionary olarak alınır. Sohbet bildirimi yönlendirmesi için mevcut hesabın `HesapID` ve sohbetin `SohbetID` alanları pakette bulunmalıdır. `SusturmaDakikasi` alanı eklenirse bildirimden susturma eylemi de gösterilir; 0 kalıcı, pozitif değer dakika cinsinden süreli susturmadır. Uzantı yeni hesap yöneticisi oluşturmaz ve başka hesaba otomatik geçiş yapmaz.
- Aynı sohbetin okunmamış bildirimleri tek Android bildirimi altında birleştirilir; farklı sohbetler ayrı kalır. Okunmamış mesaj sayısı Android aktif bildirim sayısından ayrı tutulur.
- Hızlı yanıt Android RemoteInput ile alınır. Eylem bilgisi `BildirimTiklandi` olayının VeriPaketi alanında `EylemAdi` ve `HizliYanitMetni` anahtarlarıyla uygulamaya aktarılır. Uygulama, mevcut hesap/oturum ve sohbet doğrulamasını yaptıktan sonra işlemi yürütür ve `BildirimIslemSonucunuBildir` metoduyla sonucu döndürür.
- Bildirim geçmişi yerel olarak saklanır ve kullanıcı temizleyene kadar otomatik silinmez. Geçmiş temizleme aktif Android bildirimlerini kaldırmaz.
- Şablonlar, sessiz saatler, kişi/grup/sohbet susturma, ses/titreşim tercihleri, kategori filtreleri ve öncelikli sohbetler yerel olarak saklanır.
- Otomatik yedekleme başlangıç/tamamlanma/başarısızlık bildirimleri aynı yerel motor üzerinden güncellenir. Ağ takibi foreground-service bildirimi, Android'in sürekli hizmet şartı nedeniyle kendi hizmet bildirimini korur.
- Android 5–16 API uyumluluğu hedeflenir. Android'in zorla durdurma ve arka plan çalıştırma kısıtlamaları nedeniyle yerel motor, uygulama zorla durdurulduğunda her koşulda bildirim teslimini garanti etmez.

`GonderilenMesajDurumBildiriminiGoster` dahil eski bildirim blokları, eski bildirim yardımcılarına bağlı oldukları için kaldırıldı. Bildirim sistemi dışındaki AIX blokları korunur. Özellikle `ResimSec`, `ResimSecildi` ve `resimSeciciAc` kaynak kodu değişmeden bırakılmıştır.

### IP konumu ve gizlilik

`KonumuGetir` tek çağrıda hem cihazın son bilinen konumunu hem de genel IP adresine göre yaklaşık konumu sorgular. Cihaz konumu ve IP konumu birbirinden bağımsız sonuç/hata alanlarıyla `KonumVeIPKonumSonucu` olayında bildirilir. Genel IP adresi HTTPS üzerinden önce `ipapi.co` servisine gönderilir. İstek hata verirse veya IP, ülke, şehir, bölge, posta kodu, servis sağlayıcı ya da saat dilimi alanlarından biri eksik kalırsa `ipwho.is` yedek sağlayıcı olarak sorgulanır; mevcut alanlar korunur ve yalnızca eksikler tamamlanır. Her iki servis de başarısız olursa hata açıkça sonuç olayında bildirilir. IP sorgusu GPS/cihaz konumu değildir; VPN, proxy, servis politikaları veya eksik coğrafi veri sonucu etkileyebilir.

### Taşınabilir HCA yedekleri

Yeni taşınabilir HCA3 paketi GZIP ve AES-256-GCM akışları kullanır; PBKDF2-HMAC-SHA256 ile 600.000 iterasyonda parola koruması uygular. Yeni JSON kilitli paket biçimi HCA-LOCK-2'dir ve aynı KDF/şifreleme seviyesini kullanır. Eski HCA2 ve HCA-LOCK-1 dosyaları 210.000 iterasyonlu eski KDF ile açılmaya devam eder; eski biçimler yalnızca uyumluluk içindir. Paket içeriği ve parçalar SHA-256 ile doğrulanır. Android Keystore anahtarları cihaz-özeldir ve başka cihaza kopyalanmaz.

## Derleme ve doğrulama

GitHub Actions derlemesi Java kaynaklarının derlenmesini, AIX paketinin üretilmesini ve kaynak düzeyindeki güvenlik regresyon kontrollerini doğrular. Bu, gerçek Android cihaz davranışının doğrulandığı anlamına gelmez.

Güncel 116 fonksiyon ve 27 olay kataloğu: [Kodular blok rehberi](docs/KODULAR_BLOK_REHBERI_TR.md). Ayrıntılı düzeltme listesi, kalan riskler, ana uygulama manifesti gereksinimleri ve cihaz test planı: [Güvenlik denetimi — 28 Aralık 2026](docs/SECURITY_AUDIT_2026-12-28.md).

Gerçek cihazlarda ayrıca test edilmesi gereken başlıca alanlar:
- Android 5, 6, 9, 10, 13, 15 ve 16 izin/depolama/Keystore davranışları.
- HCHAT01 eski HCB dosyası açma ve HCHAT02 yeni dosya oluşturma/açma; yanlış parola ve bozuk dosya testleri.
- HCB geri alma, SAF sağlayıcı kesintisi ve kurtarma tekrar denemesi.
- Bildirim kimliği tekrarları, eşzamanlı çağrılar ve süreç çökmesi senaryoları.
- HCA2 yanlış parola, bozuk paket, bellek/disk sınırları ve cihazlar arası geri yükleme.
- Yeniden başlatma sonrası zamanlanmış işler ve pil optimizasyonu.

CI başarısı veya statik kod kontrolü, bu cihaz testlerinin yerine geçmez. Gerçek cihaz testi yapılmadan tüm Android sürümlerinde hatasız çalışma iddia edilmemelidir.
