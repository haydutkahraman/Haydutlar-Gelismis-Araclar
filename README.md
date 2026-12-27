# Haydutlar Chat Sohbet – Asıl Sürüm

Kodular için ayrı geliştirilen, `com.haydutlar.chat.asilsurum.HaydutlarChatAsilSurum` benzersiz bileşen kimliğine sahip, Android 5.0 (API 21) ve üzerini hedefleyen AIX uzantısı.

## İlk özellik: Resim seçme ve kamera

### Fonksiyon blokları
- `ResimSec()`: Android sistem resim/dosya seçicisini açar. Çoklu seçime izin verir; sonuç tek resimse tekli, birden fazlaysa çoklu olarak bildirilir.
- `KamerayiBaslat()`: Harici kamera uygulamasını açar. Her çekimden sonra aynı blok yeniden çağrılarak yeni fotoğraf eklenebilir.
- `KameraCekimleriniOnayla()`: Bekleyen çekimlerin listesini tek olayda verir.
- `KameraCekimleriniIptalEt()`: Bekleyen çekimleri ve oluşturulmuş medya kayıtlarını siler.

### Olay blokları
- `ResimSecimiTamamlandi(secimTuru, resimSayisi, resimListesiJSON)`
- `KameraOnizlemeHazir(onizlemeURI, dosyaAdi, toplamCekim, fotografBilgisiJSON)`
- `KameraIslemiTamamlandi(fotografSayisi, fotografListesiJSON)`
- `ResimIslemHatasi(hataAciklamasi)`

JSON içindeki her resim nesnesi şu alanları taşır: `uri`, `dosyaYolu`, `dosyaAdi`, `mimeTuru`, `boyutBayt`, `boyutKB`, `boyutMB`, `tarihSaat`, `tarihKaynak`, `gpsEnlem`, `gpsBoylam`, `konumHaritaURL`, `konumKaynak`.

## Depolama ve Android sürümleri

- Minimum Android sürümü: Android 5.0 / API 21.
- Android 5.0–9: ortak depolamada `Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar` dizini kullanılır; Android 6–9'da yazma izni çalışma anında istenir.
- Android 10 ve sonrası: kapsamlı depolama kuralları nedeniyle ortak `Pictures/Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar` dizini kullanılır. Android 10+ sürümlerde uygulamaların ortak depolama köküne serbestçe klasör açmasına izin verilmediğinden aynı klasör kökünü zorlamak güvenilir değildir.
- Galeri/dosya seçimi ACTION_OPEN_DOCUMENT kullanır ve tekli/çoklu seçimi öğe sayısından belirler.
- Kamera, ACTION_IMAGE_CAPTURE ile cihazın kamera uygulamasını açar.

## Bilinen kapsam sınırları (ilk sürüm)

- Galeriden seçilen resimler Haydutlar fotoğraf klasörüne kopyalanır; olayda kopyalanan dosyanın URI'si ve erişilebilen dosya bilgileri döndürülür.
- Android 10+ cihazlarda gerçek fiziksel dosya yolu yerine URI sunulabilir. `dosyaYolu` bu nedenle boş olabilir; URI esas alınmalıdır.
- Android 7.0/API 24 ve sonrasında EXIF çekim tarihi ve EXIF GPS koordinatları okunur. Android 5.0–6.x üzerinde platformun yerleşik EXIF akış okuyucusu bulunmadığından bu metadata alanları boş kalabilir. Fotoğrafta GPS etiketi yoksa koordinat üretilmez.
- Android 10+ kamera çekimleri onaylanana kadar MediaStore `IS_PENDING` durumunda tutulur; onayda görünür yapılır, iptalde silinir. Android 5.0–9 sürümlerinde kamera uygulamasına verilen ortak depolama URI'si nedeniyle dosya onay öncesinde de medya sağlayıcısında görünebilir; bu eski sürümlerde tam gizli geçici dosya akışı henüz sağlanmıyor.
- Kodular AIX derlemesinin başarılı olması gerçek cihaz davranışını kanıtlamaz. Android 5, 6–9, 10–13, 14–17 ve Android 18 beta üzerinde ayrı cihaz/emülatör testleri gerekir.

## Derleme

GitHub Actions: `.github/workflows/aix.yml`

Derleme çıktısı: `Haydutlar-Chat-Sohbet-Asil-Surum-AIX` artifact'i. `main` dalına birleştirme yapılmaz; bu çalışma dalı bağımsız kalır.
