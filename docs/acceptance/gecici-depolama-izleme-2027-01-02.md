# Geçici Depolama İzleme ve Uyarı Sistemi v2 — 2 Ocak 2027

## Değişmez sınırlar

- Tek izleme kökü, AIX'in mevcut medya kopyalama kodunun oluşturduğu `HaydutlarChat/GeciciMedya/` dizinidir. Yeni veya paralel bir kök klasör oluşturulmaz; mevcut yol yeniden adlandırılmaz.
- İzlenen alt dizinler yalnızca `Dosya/`, `Ses/`, `Muzik/` ve `Video/` klasörleridir.
- `ResimSec` ve `ResimSecildi` akışları ile diğer 175 mevcut metot ve 49 mevcut olayın kaynak imzaları ve davranışları korunur.
- Eski bağımsız geçici depolama API'si kaldırılır ve yerine 8 metot ile 12 olay eklenir. Beklenen toplam AIX API'si 183 metot ve 61 olaydır.
- Bu modül `BildirimMotoru`, FCM veya `GeciciMedyaDeposu` kayıt kataloğunu kullanmaz. Ayrı SharedPreferences alanı, JobScheduler işi, bildirim kanalları, kimlikler ve receiver kullanır.
- Tarama dosya oluşturmaz, taşımaz, değiştirmez veya silmez. Otomatik temizlik yoktur. Medya kopyalama/gönderme işlemi eşik nedeniyle engellenmez.

## Klasörler ve eşikler

| Klasör | Eşik |
|---|---:|
| Dosya | 400 MB |
| Ses | 500 MB |
| Muzik | 5 GB |
| Video | 10 GB |

Eşik aşımı kesin olarak `kullanılanBayt > esikBayt` koşuludur; tam eşitlik aşım sayılmaz. Bayt toplamları 1024 tabanlı KB/MB/GB gösterimine dönüştürülür. Her klasör ve genel toplam için dosya sayısı ile boyut ayrı hesaplanır. Alt dizinler özyinelemeli taranır. Sembolik bağlantı veya kanonik yol kök dışına çıkarsa tarama güvenlik hatası verir.

Klasör/dosya okunamazsa sonuç başarılı gösterilmez. Erişilemeyen klasör 0 byte varsayılmaz; kısmi tarama, hata listesi ve `tamTarama:false` bilgisi raporlanır. Eksik tarama sonucu üzerinden eşik alarmı üretilmez.

## Sekiz metot

1. `GeciciDepolamaSisteminiBaslat` — mevcut AIX klasörlerini denetler, eksik alt klasörleri aynı kök altında hazırlar, zamanlamayı kurar ve ilk taramayı başlatır.
2. `GeciciDepolamaTaramasiniBaslat` — hemen manuel tarama başlatır; eşzamanlı ikinci taramayı engeller.
3. `GeciciDepolamaBilgileriniGetir` — son taramanın klasör istatistiklerini ve genel toplamını `GeciciDepolamaBilgileriHazir` olayıyla verir.
4. `DepolamaEsikleriniKontrolEt` — son tam tarama sonuçlarında dört eşiği bağımsız kontrol eder.
5. `DepolamaUyarisiOlustur` — yalnızca ilk eşik aşımında Android sistem bildirimi üretir.
6. `BildirimEkraniniBelirle(klasor, ekranAdi)` — her klasörün bildirim işlem düğmesi için ayrı Kodular ekran hedefi kaydeder.
7. `GeciciDepolamaZamanlamasiniAyarla(dakika)` — 15–10080 dakika aralığını kabul eder; varsayılan 15 dakikadır.
8. `GeciciDepolamaSisteminiDurdur` — yeni/planlanmış taramaları durdurur; mevcut bildirimleri ve ekran hedeflerini silmez.

## On iki olay

- `GeciciDepolamaSistemiBaslatildi`
- `GeciciDepolamaTaramasiTamamlandi`
- `GeciciDepolamaBilgileriHazir`
- `DepolamaEsigiKontrolEdildi`
- `DepolamaEsigiAsildi`
- `DepolamaEsigiNormaleDondu`
- `DepolamaUyarisiOlusturuldu`
- `BildirimEkraniBelirlendi`
- `BildirimEkraniAcildi`
- `GeciciDepolamaZamanlamasiAyarlandi`
- `GeciciDepolamaSistemiDurduruldu`
- `GeciciDepolamaHatasi`

Tarama tamamlandığında istatistik JSON'u uygulamaya olay üzerinden aktarılır; bu rapor için Android bildirimi gönderilmez ve uygulama içinde bildirim kartı/liste/panel oluşturulmaz.

## Sistem bildirimi ve yönlendirme

- Bildirim yalnızca Android'in sistem bildirim kanalında görünür; düşük önem/öncelik kullanılır, ses ve titreşim kapatılır, heads-up gösterimi hedeflenmez.
- Her klasör için ayrı bildirim kimliği ve kanal kullanılır. Genel özet bildirimi yoktur.
- İlk aşımda bir bildirim gönderilir. Aşım sürdükçe yeniden gönderilmez; kullanıcı bildirimi çekmeceden silebilir. Kullanım eşik değerine eşit veya altına indiğinde alarm durumu sıfırlanır; sonraki yeni aşım yeni bildirim üretir.
- Bildirim gövdesi ve “Geçici Dosyaları Yönet” işlem düğmesi, bildirim oluşturulduğu anda o klasör için kayıtlı ekran adını kendi PendingIntent verisine alır. Sonradan ekran hedefi değişse bile mevcut bildirim eski hedefini korur.
- Android 13+ bildirim izni ve sistem bildirimlerinin açık olup olmadığı kontrol edilir. İzin yoksa sistem kendiliğinden izin istemez; `GeciciDepolamaHatasi` olayıyla bildirilir.
- Android 5–16 uyumluluğu için JobScheduler kullanılır. Periyodik iş en az 15 dakikadır; Doze, pil tasarrufu ve üretici politikaları nedeniyle kesin çalışma zamanı garanti edilmez. Persisted job yeniden başlatma sonrasında Android tarafından sürdürülebilir.

## Doğrulama

Statik API denetimi 183 benzersiz metot ve 61 benzersiz olay bekler. AIX metadata'sı Java kaynak imzalarıyla birebir karşılaştırılır. Gerçek cihaz doğrulaması; klasör izinleri, alt klasör taraması, kısmi tarama, bildirim izni, eşik sınırları, tekrar engelleme, ekran yönlendirmesi, uygulama kapalıyken receiver ve yeniden başlatma senaryolarını kapsamalıdır.


## Sonuçların ayrıştırılması V2 — onaylı ek şartname (2 Ocak 2027)

Eski 12 olayın ve 8 metodun adları, parametreleri ve davranışları korunur. Eski JSON sonuçları geriye dönük uyumluluk için aynı olaylarda sunulmaya devam eder. Aşağıdaki altı olay bunlara eklenir; mevcut metot sayısı değişmez, olay sayısı 61'den 67'ye çıkar.

- `GeciciDepolamaKlasorTaramasiTamamlandi(klasor, dosyaSayisi, kullanilanBayt, kullanilanBoyut, basarili, tamTarama, kontrolZamani, hata)`: her ana klasör için ayrı tetiklenir.
- `GeciciDepolamaGenelTaramasiTamamlandi(toplamDosyaSayisi, basariliKlasorSayisi, hataliKlasorSayisi, tamTarama, kontrolZamani)`: ana klasör sonuçları tamamlandığında bir kez tetiklenir; klasör detaylarını birleştirmez.
- `GeciciDepolamaAltKlasorTaramasiTamamlandi(anaKlasor, altKlasor, dosyaSayisi, kullanilanBayt, kullanilanBoyut, basarili, tamTarama, kontrolZamani, hata)`: her alt dizin için kendi alt ağacının bağımsız toplamını verir. Alt dizin raporları ana klasör toplamına eklenmez.
- `DepolamaKlasorEsigiKontrolEdildi`: klasör, dosya sayısı, kullanılan byte/metin, eşik byte/metin, eşiğe kalan byte/metin, aşım byte/metin, eşik durumu, başarı, zaman ve hata alanlarını ayrı parametrelerle verir.
- `DepolamaKlasorEsigiAsildi`: yalnızca alarm durumuna ilk geçişte, aşan klasörün ayrı metriklerini verir.
- `DepolamaKlasorEsigiNormaleDondu`: yalnızca önceki alarm durumu normale döndüğünde o klasörün ayrı metriklerini verir.

Kısmi tarama: okunabilen dosyaların sayısı ve byte toplamı korunur; okunamayan öğeler hata metninde belirtilir, `basarili=false` ve `tamTarama=false` olur. Kısmi/başarısız tarama sonuçları eşik alarmı üretmez. Diğer ana klasörlerin taraması devam eder. Genel toplam gözlemlenebilen değerleri içerir; `tamTarama=false` iken kesin toplam olarak yorumlanmamalıdır.

`esigeKalanBayt=max(0, esikBayt-kullanilanBayt)`, `asimBayt=max(0, kullanilanBayt-esikBayt)`. Alt dizin olayları her alt dizinin kendi alt ağacını kapsar; bu nedenle iç içe dizin raporları birbirinin alt kümesi olabilir ve birbirine eklenerek ana toplam oluşturulmamalıdır.
