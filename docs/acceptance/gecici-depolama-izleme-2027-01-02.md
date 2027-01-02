# Geçici Depolama İzleme — Sade Blok API

## Kullanıcıya açık bloklar

Yalnızca iki başlatıcı ve bir olay bulunur:

- `GeciciDepolamaIzlemesiniBaslat()`: Varsayılan bildirim ayarlarını uygular, depolama ve bildirim izinlerini kontrol eder, OS yönetimli otomatik taramayı planlar ve ilk taramayı başlatır.
- `GeciciDepolamaAlaniniKontrolEt()`: Kullanıcının istediği anda taramayı yeniden başlatır. Dört klasörü okur, dosya sayısı ve boyutları hesaplar, eşikleri denetler ve gerekli bildirimleri oluşturur/günceller.
- `DepolamaKontroluTamamlandi(sonuc)`: Başarı veya hata durumunu tek JSON/metin yükünde verir. Klasör istatistikleri, eşik durumu ve bildirim izni kullanılabilirliği aynı sonuç içindedir.

Yapılandırma, durum sorgusu, eşik, bildirim oluşturma, bildirim tıklama ve izin olayları için ayrı Kodular blokları yoktur. Bunların tümü AIX içinde yürütülür.

## Arka plan davranışı

- Varsayılanlar: bildirim açık, otomatik kontrol açık, Big Text görünümü, özel kilit ekranı görünürlüğü.
- JobScheduler en erken 15 dakikalık periyodik kontrolü yürütür; uygulama yeniden açıldığında kayıtlı plan yeniden uygulanır.
- Android 13+ bildirim izni ve Android depolama erişimi her taramada kontrol edilir. AIX izin penceresi açmaz; eksik izin/erişim tek sonuç metninde raporlanır. Bildirim izni yoksa tarama sürer, yalnızca bildirim gösterilemez. Ortak depolama/tüm dosyalara erişim izni de ayrıca kontrol edilir; eksikse tarama hata kodu ve tek sonuç metninde `depolamaErisimiVar`, `depolamaIzniGerekli`, `depolamaErisimDurumu` ve açıklama alanlarıyla raporlanır. AIX kendiliğinden izin penceresi açmaz.
- Bildirimler ana bildirim motorundan ve FCM'den bağımsızdır.
- Aynı eşik alarmı sürerken bildirim güncellenir; eşik altına inince ilgili bildirim iptal edilir.
- Bildirim tıklaması uygulamayı açar; kullanıcıya ayrı Kodular tıklama olayı sunulmaz.

## İzolasyon ve veri güvenliği

Yalnızca `HaydutlarChat/GeciciMedya/` altındaki `Dosya/`, `Ses/`, `Muzik/` ve `Video/` klasörleri okunur. Eksik klasör boş kabul edilir. Tarama klasör oluşturmaz, dosya yazmaz, taşımaz veya silmez. Mevcut medya seçme/kopyalama/silme akışları kullanılmaz ve değiştirilmez.

Eşikler: Dosya 400 MB, Ses 500 MB, Muzik 5 GB, Video 10 GB. Bunlar kota veya engel değil, yalnızca uyarı seviyesidir.

## Değişmez API

Mevcut 175 metot ve 49 olayın adları, parametreleri ve davranışları korunur. Yeni sade API toplamda 2 metot ve 1 olay ekler. Beklenen toplam: 177 metot ve 50 olay. Önceki geçici depolama taslağındaki yapılandırma/durum metotları ve yedi ayrı olay artık dış API olarak sunulmaz.
