# HaydutlarChat güvenlik denetimi — 28 Aralık 2026

## Kapsam ve sınırlar

Bu denetim mevcut AIX kaynak kodunu, Android servis/izin tanımlarını, ağ uçlarını, yedekleme-kurtarma akışlarını, parola türetimini, bildirimleri, yardımcı Java kaynağını ve GitHub Actions derleme zincirini kapsar.

- Çalışma dalı: `feature/final-storage-hca-notification-fixes-2026-12-28`
- Korunması istenen dal: `feature/a-z-final-audit-fixes-2026-12-28` — bu denetimde değiştirilmedi.
- Derlenen AIX kaynağı: `src/com/haydutlar/chat/HaydutlarChat.java`
- Kök dizindeki `HaydutlarChat.java` derleme kaynağının eşlenmiş kopyasıdır.
- `HaydutlarGelismisAraclar.java` mevcut AIX paketine dahil değildir. Güvenli olmayan yardımcı kodun ileride yanlışlıkla kullanılmaması için ayrıca sertleştirildi ve statik denetime eklendi.

Bu belge bir kaynak kodu güvenlik incelemesidir. Android cihazda çalışma zamanı testi, gerçek saldırı simülasyonu veya bağımsız penetrasyon testi yerine geçmez.

## Uygulanan düzeltmeler\n\n11. **Hava efektleri ve XSS yüzeyi:** HTML döndüren `HavaEfektiHTMLGetir` bloğu kaldırıldı. Hava efektleri yerel `View`/`Canvas.onDraw` çiziminde kalır; WebView/HTML/JavaScript köprüsü eklenmez.\n12. **Bildirim kimliği:** Mesaj bildirimleri tek SHA-256 etiket/numara yoluna yönlendirildi; SHA-1 tabanlı bildirim fallback'i kaldırıldı.\n13. **HCA yarım kalmış içe aktarma:** `hca2_import_*.hca` ve `haydutlar_portable_*.hca` geçici manifestleri kalıcı yedek olarak sayılmaz; 24 saatten eski olanlar temizlenir.\n14. **Manifest ve izinler:** `WRITE_EXTERNAL_STORAGE` API 28 ile sınırlandırıldı; Android 13 bildirim, Android 14 `specialUse` servis ve JobService/boot receiver kayıtları manifestte tutulur. Uygulama yedeklemesi kapatılır ve cleartext trafiği reddedilir.

1. **HCB kurtarma dosyaları:** Yeni geri alma snapshot'ları ve yan kayıtlar `getNoBackupFilesDir()` altında tutulur. Eski `filesDir/hcb_recovery` kayıtları okunmaya devam eder. Snapshot yolu, dosya varlığına bakılmaksızın izin verilen iki kurtarma köküne göre kanonik olarak doğrulanır. Böylece hatalı/kötü niyetli kurtarma kaydının uygulama dışındaki bir dosyayı silmesine izin verilmez.
2. **HCA içe aktarma:** Taşınabilir JSON ve HCA2/HCA3 ikili içe aktarmasında yeni oluşturulan parçalar takip edilir. Manifest/parça doğrulaması başarısız olursa bu işlem sırasında oluşturulan yeni parçalar temizlenir. Önceden var olan aynı hash'li parçalar silinmez.
3. **Eşzamanlılık:** HCB yedekleme/geri yükleme kilidi `AtomicInteger`, dosya indirme kilidi `AtomicBoolean` ile yönetilir. HCB işlemi dosya seçimi sonrası arka plan işi tamamlanana kadar meşgul kalır; manuel işlemde bekleyen parola/metin alanları temizlenir.
4. **Parola belleği:** PBKDF2-HMAC-SHA256 eski Android sağlayıcısı geri dönüşünde parola artık geçici bir immutable `String` nesnesine dönüştürülmez; UTF-8 bayt tamponu temizlenir.
5. **HCA parola biçimleri:** Yeni taşınabilir ikili biçim HCA3, yeni JSON kilit biçimi HCA-LOCK-2 kullanır; ikisi de PBKDF2-HMAC-SHA256 600.000 iterasyon ve AES-256-GCM kullanır. Eski HCA2/LOCK-1 dosyaları geriye dönük okunur.
6. **Bildirim gizliliği:** Mesaj ve genel bildirimler açıkça `VISIBILITY_PRIVATE` olarak ayarlanır; kilit ekranı için genel bir bildirim metni sağlanır.
7. **Ağ ve indirme:** İndirme işlemi atomik kilitlenir, indirme görevi başlatılamazsa kilit serbest bırakılır, uzak dosya adı sınırlandırılır ve URL kullanıcı bilgisi reddedilir. Mevcut HTTPS, DNS/IP doğrulama, DNS sabitleme, yönlendirme denetimi ve aktarım boyut sınırları korunur.
8. **IP sorgusu:** IP sağlayıcı hatalarının kullanıcıya taşınan metni 512 karakterle sınırlandırılır. IP sorgusu mevcut açık izin bayrağı olmadan başlatılmaz.
9. **Yardımcı kaynak:** Firebase REST isteğinde yalnızca Firebase RTDB alan adları kabul edilir; token JWT'sinin proje kimliği veritabanı adıyla eşleştirilir, token URL sorgusuna konmaz, `Authorization: Bearer` başlığında gönderilir, otomatik yönlendirme kapatılır ve istek/yanıt boyutu 64 MB ile sınırlandırılır. JSON dosya işlemleri de sınırlandırılır ve arka plan iş parçacığına alınır. Genel IP yanıtı doğrulanır; rastgele sayı üretimi `SecureRandom` kullanır.
10. **CI tedarik zinciri:** Checkout, Rush CLI ve artifact action tam commit SHA ile sabitlendi. Checkout kimlik bilgileri kalıcı bırakılmaz. Kaynak güvenlik kontrolü her derlemeden önce çalışır; kök kaynak eşitliği ve yardımcı kaynak kontrolleri de CI kapsamına alındı.

## Geriye dönük uyumluluk nedeniyle korunan eski biçimler

- HCHAT01 / PBKDF2-HMAC-SHA1 / 150.000 iterasyon: yalnızca eski yedekleri açabilmek için korunur.
- HCHAT02 / PBKDF2-HMAC-SHA256 / 310.000 iterasyon: mevcut HCB biçimidir.
- HCA2 ve HCA-LOCK-1 / PBKDF2-HMAC-SHA256 / 210.000 iterasyon: eski taşınabilir paketleri açabilmek için korunur.
- Yeni HCA3 ve HCA-LOCK-2 biçimleri 600.000 iterasyon kullanır.
- TXT yedek biçimi mevcut 600.000 iterasyon ayarını korur.

Eski biçimler yeni yedek oluşturmak için kullanılmaz; yalnızca eski dosyaları okuyabilmek için desteklenir.

## AIX'in tek başına uygulayamayacağı ana uygulama manifesti ayarları

Uzantı deposundaki `src/AndroidManifest.xml`, uygulama manifestine güvenli varsayılanları katkı olarak sunar. Kodular'ın son birleştirilmiş APK manifesti burada bulunmadığından ana uygulamanın bu değerleri geçersiz kılmadığı henüz kanıtlanamaz; son APK manifesti ayrıca incelenmelidir:

- `android:allowBackup="false"`
- `android:fullBackupContent="false"`
- Android 12+ için `android:dataExtractionRules` ile bulut yedeği ve cihazdan cihaza aktarım kapsamını açıkça dışlama
- `android:usesCleartextTraffic="false"`

Örnek uygulama etiketi:

```xml
<application
    android:allowBackup="false"
    android:fullBackupContent="false"
    android:usesCleartextTraffic="false"
    android:dataExtractionRules="@xml/data_extraction_rules">
```

Android 12+ `data_extraction_rules.xml` dosyasında `cloud-backup` ve `device-transfer` bölümlerinin uygulamanın hassas `root`, `file`, `database` ve `sharedpref` alanlarını dışladığı doğrulanmalıdır. Ana uygulama manifesti bu ayarları yapmadıkça uzantı tek başına bulut yedeğini kapatamaz veya tüm uygulama trafiğine cleartext yasağı koyamaz.

Manifestte `WRITE_EXTERNAL_STORAGE` `maxSdkVersion=28` ile sınırlandırılmıştır. Kod bu izni yalnızca API 23–28 aralığında çalışma zamanında ister; Android 10+ akışında MediaStore kullanır. Son birleştirilmiş APK manifestinde bu sınır ayrıca doğrulanmalıdır.

## Derleme iş akışı ve paket metadata'sı\n\nAIX üretiminden sonra `component_build_infos.json` üzerinde servis/izin silen mutasyon adımı kaldırıldı. Derleme artık paketi değiştirmeden bütünlük kontrolünden geçirir; servis/izin metadata'sı build sonrası sessizce filtrelenmez.\n\n## Depo güvenliği

GitHub API'si denetim sırasında hem çalışma dalı hem de korunması istenen denetim dalı için `protected: false` döndürdü. Bu nedenle dal koruması depo ayarlarında gerçekten etkin değildir. Bu dalı korumak için GitHub Rulesets/Branch protection üzerinden:

- doğrudan push ve force-push engellenmeli,
- dal silme engellenmeli,
- pull request zorunlu tutulmalı,
- gerekli CI durum kontrolleri zorunlu kılınmalı,
- mümkünse imzalı commit şartı eklenmelidir.

Kod değişikliği bu depo ayarını etkinleştiremez; bu işlem depo yöneticisi tarafından yapılmalıdır.

## Gerçek cihazda tamamlanması gereken testler

Aşağıdakiler kaynak koddan kesin olarak doğrulanamaz; fiziksel/emülatör cihazlarda test edilmelidir:

1. Android 5–9 depolama izni, ortak klasör yazma/okuma ve iptal senaryoları.
2. Android 10+ MediaStore klasör oluşturma, yinelenen dosya adı ve başarısız yazma geri alma.
3. Android 13+ bildirim izni, kanal ve kilit ekranı gizlilik davranışı.
4. Android 14–16 `specialUse` foreground service başlatma, durdurma, bildirim ve üretici pil kısıtlamaları.
5. SAF için DocumentsUI, Google Files ve OEM dosya sağlayıcılarında URI kalıcılığı, silme, rollback ve sağlayıcı erişim kaybı.
6. HCA2/3 ve HCA LOCK-1/2 için doğru/yanlış parola, bozuk tag, bozuk manifest, eksik/tekrarlı parça ve kesilen dosya senaryoları.
7. HCB için HCHAT01/HCHAT02, yarıda kesilen yazma, geri alma ve uygulama yeniden başlatma senaryoları.
8. ipapi.co hata/eksik alan, ipwho.is yedek sağlayıcı hatası, DNS hatası ve çevrimdışı senaryoları.
9. Uygulama arka plandayken, süreç öldürüldüğünde ve cihaz yeniden başladığında JobScheduler/foreground service davranışı.

Android işletim sistemi ve üretici pil politikaları arka plan işlerini erteleyebilir veya durdurabilir; hiçbir AIX kodu tüm cihazlarda kesintisiz arka plan çalışmasını garanti edemez.

## Sonuç ölçütü

CI'daki statik güvenlik denetiminin geçmesi kaynak kod korumalarının yerinde olduğunu gösterir. Derleme başarısı da yalnızca AIX paketinin üretildiğini doğrular. Bunların hiçbiri tek başına sıfır açık, sıfır hata veya cihaz testlerinin tamamlandığı anlamına gelmez.
