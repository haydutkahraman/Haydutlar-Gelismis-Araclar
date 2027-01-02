# Geçici Depolama İzleme — 2 Ocak 2027

## İzolasyon garantisi

Bu modül yalnızca `HaydutlarChat/GeciciMedya/` yolunu okur. `GeciciMedyaDeposu` kayıt kataloğunu çağırmaz; `BildirimMotoru` ile veri, kanal, kimlik veya olay paylaşmaz. Kendi `SharedPreferences` alanı (`haydutlar_gecici_depolama_izleme_v1`), bildirim kanalları, bildirim kimlikleri, receiver ve JobScheduler işi vardır.

Mevcut 175 metot ve 49 olayın kaynak satırları değiştirilmemiştir. Yeni API yalnızca 3 metot ve 8 olay ekler. CI, 1a4afaf828a8a2906d088d0fd210638849f433d7 kaynak tabanına göre ana extension Java dosyasında silme/değiştirme yapılmasını reddeder. Beklenen toplam API: 178 metot ve 57 olay.

## İzlenen klasörler ve eşikler

| Klasör | Eşik |
|---|---:|
| Dosya | 400 MB |
| Ses | 500 MB |
| Muzik | 5 GB |
| Video | 10 GB |

Eşikler yalnızca uyarı seviyesidir. Kopyalama işlemini engellemez. Eksik alt klasör boş kabul edilir. Okunamayan klasör/dosya hata üretir. Tarama klasör oluşturmaz, dosya yazmaz, taşımaz veya silmez.

## Blok API

- `GeciciDepolamaAlaniniKontrolEt`: Dört klasörü arka planda tarar.
- `GeciciDepolamaBildirimleriniYapilandir`: JSON ayarlarını kaydeder.
- `GeciciDepolamaBildirimDurumunuGetir`: Alarm ve son kontrol durumunu JSON verir.

Olaylar: `DepolamaKontroluTamamlandi`, `DepolamaEsigiAsildi`, `DepolamaEsigiAltinaInildi`, `DepolamaKontrolHatasi`, `DepolamaBildirimiOlusturuldu`, `DepolamaBildirimiTiklandi`, `DepolamaBildirimiEylemiTiklandi`, `DepolamaBildirimIzniGerekli`.

## Otomatik kontrol ve bildirim davranışı

- OS yönetimli JobScheduler, varsayılan olarak en erken 15 dakikalık periyodik aralıkla tarama yapar. Kalıcı iş yeniden başlatma sonrasında da sistem tarafından sürdürülebilir.
- `otomatikKontrolEtkin:false` otomatik işi iptal eder; elle kontrol bloğu çalışmaya devam eder.
- `bildirimEtkin:false` bildirimleri iptal eder; alarm durumu ve tarama devam eder.
- Aynı alarm sürerken aynı klasör bildirim kimliği güncellenir; panelden kapatılan alarm tekrar gönderilmez.
- Eşik altına inince alarm ve kapatılma durumu sessizce sıfırlanır.
- Bildirim kanalları genel özet + klasör başınadır; önem yüksek, ses/titreşim sistem varsayılanıdır. Heads-up Android ve kullanıcı kanal ayarlarına bağlıdır.
- Bildirim tıklaması uygulamayı açar ve olay üretir. Kodular ekran yönlendirmesi olay bloklarında yapılır.
- Android 13+ bildirim izni verilmemişse modül izin istemez; `DepolamaBildirimIzniGerekli` olayını üretir.
- Big Picture, Messaging ve Custom Layout için içerik/RemoteViews sağlanmadığından güvenli Big Text görünümüne geri dönüş yapılır. Basic, Big Text ve Inbox doğrudan desteklenir.

## Örnek yapılandırma

```json
{
  "bildirimEtkin": true,
  "otomatikKontrolEtkin": true,
  "gorunum": "Big Text",
  "kilitEkraniGizliligi": 0,
  "baslikSablonu": "Depolama eşiği: {klasor}",
  "metinSablonu": "{kullanilan} / {esik}",
  "genisletilmisSablon": "{dosya_sayisi} dosya, aşım {asim}",
  "butonMetinleri": {
    "Dosya": "Dosyaları yönet",
    "Ses": "Sesleri yönet",
    "Muzik": "Müziği yönet",
    "Video": "Videoları yönet"
  },
  "eylemKodlari": {
    "Dosya": "dosya_yonet",
    "Ses": "ses_yonet",
    "Muzik": "muzik_yonet",
    "Video": "video_yonet"
  }
}
```

Şablon değişkenleri: `{uygulama}`, `{klasor}`, `{dosya_sayisi}`, `{kullanilan}`, `{esik}`, `{asim}`, `{tarih}`, `{saat}`, `{durum}`.

## Test kapsamı

Android uyumluluk projesine helper, receiver ve JobService dahil edildi. En azından yapılandırmanın ayrı depoda tutulması, otomatik işin kapatılması, geçersiz görünümün reddedilmesi ve alarm durumunun ayrı namespace'te kalması için enstrümantasyon testleri eklendi. CI ve gerçek cihaz sonuçları ayrıca doğrulanmalıdır.
