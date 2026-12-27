# Haydutlar Chat Sohbet – Asıl Sürüm

Kodular için ayrı geliştirilen, Android 5.0 (API 21) ve üzerini hedefleyen AIX uzantısı.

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

- Galeriden seçilen resimler özgün içerik URI'siyle döndürülür; bu ilk sürümde seçilen resim ayrıca Haydutlar klasörüne kopyalanmaz.
- Android 10+ cihazlarda gerçek fiziksel dosya yolu yerine URI sunulabilir. `dosyaYolu` bu nedenle boş olabilir; URI esas alınmalıdır.
- Bu ilk derlemede GPS/EXIF konumu okunmuyor; konum alanları boş döner. GPS bilgisi varmış gibi uydurulmaz.
- Kamera çekimi ortak medya klasörüne doğrudan kaydedilir. Onay/iptal akışı olay ve silme yönetimi sağlar; Android 10+ pending medya kaydı ile gerçek gizli geçici depolama ayrıca geliştirilmelidir.
- Kodular AIX derlemesinin başarılı olması gerçek cihaz davranışını kanıtlamaz. Android 5, 6–9, 10–13, 14–17 ve Android 18 beta üzerinde ayrı cihaz/emülatör testleri gerekir.

## Derleme

GitHub Actions: `.github/workflows/aix.yml`

Derleme çıktısı: `Haydutlar-Chat-Sohbet-Asil-Surum-AIX` artifact'i. `main` dalına birleştirme yapılmaz; bu çalışma dalı bağımsız kalır.
