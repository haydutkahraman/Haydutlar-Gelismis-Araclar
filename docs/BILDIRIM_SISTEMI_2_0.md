# Haydutlar Chat Bildirim Sistemi 2.0

Bu belge, yerel AIX bildirim motorunun güncel API ve davranış sözleşmesini açıklar.

## Mimari sınırlar

- FCM kullanılmaz. Bildirimler Android yerel bildirim API'si ve AIX içindeki `BildirimMotoru` ile oluşturulur.
- Bildirim motoru Firebase'e veya başka bir mesaj servisine mesaj göndermez. Yanıt metni AIX olayına aktarılır; gerçek gönderim uygulamanın mevcut sohbet gönderim akışında yapılır.
- Çoklu hesap yöneticisi oluşturulmaz. Her bildirimdeki `HesapID` ve `SohbetID` kullanılarak uygulamanın mevcut oturumuna yönlendirme yapılır.
- Bildirim geçmişi uygulamaya özel SQLite veritabanında saklanır. Kullanıcı temizlemediği sürece otomatik silinmez.
- Otomatik yedekleme bildirimleri ve ağ izleme foreground-service bildirimi korunur. Ağ servisi bildirimi HCN mesaj bildirimi geçmişine dahil edilmez.

## Temel blok imzaları

- `BildirimGoster(BildirimKimligi, Baslik, Icerik, Oncelik, Tarih, Saat, SablonAdi, HesapID, SohbetID, KisiAdi)`
- `BildirimGuncelle(BildirimKimligi, Baslik, Icerik, Oncelik)` — VeriPaketi girişi yoktur; kayıtlı hesap, sohbet, kişi ve medya alanlarını korur.
- `BildirimTiklandi(BildirimKimligi)` — yalnızca kimliği verir.
- `BildirimVerisiniMetinOlarakGetir(BildirimKimligi)` — hesap, sohbet, kişi, başlık, mesaj, öncelik, tarih, saat ve şablon adını normal metin satırlarıyla verir.
- `BildirimSohbetTurunuGetir(BildirimKimligi)` ve `BildirimProfilKimliginiGetir(BildirimKimligi)` — özel/grup ayrımını ve profil yönlendirmesini sağlar.

Tarih biçimi `dd-MM-yyyy`, saat biçimi `HH:mm:ss` şeklindedir.

## Kalıcı sohbet kimlikleri

- `OzelSohbetBildirimKimliginiGetir(HesapID, SohbetID)`
- `GrupBildirimKimliginiGetir(HesapID, GrupSohbetID)`

Kimlik anahtarı hesap + sohbet + sohbet türü bileşimidir. Aynı konuşmanın sonraki mesajları aynı bildirim kimliğini günceller. Özel ve grup sohbetleri ayrı kimlik alanları ve ayrı Android bildirim etiketleri kullanır. Genel `BenzersizBildirimKimligiOlustur` tek seferlik/sistem bildirimleri için korunur.

## Öncelik

| Seviye | Görünen etiket |
|---|---|
| 1–2 | Çok düşük |
| 3–4 | Normal |
| 5–6 | Önemli |
| 7–8 | Kritik |
| 9 | Acil |

Android öncelik/kanal eşlemesi korunur: 1–2 MIN, 3–4 LOW, 5 DEFAULT, 6–7 HIGH, 8–9 MAX. Öncelikli sohbet işareti ve manuel önemli işareti sayısal öncelikten ayrı tutulur.

## Sohbet, medya ve sistem bildirimleri

- `BildirimDetayliGoster` özel/grup sohbeti, kişi/grup kimliği, profil URI'si, medya türü ve medya URI'sini tek ayrıntılı bloktan alır. Medya türü boş, `resim`, `video`, `ses`, `muzik` veya `dosya` olabilir.
- Resim URI'si mevcutsa büyük resim görünümü; profil URI'si mevcutsa kişi/grup avatarı kullanılır. Diğer medya türleri kendi simge ve şablonlarını kullanır.
- `BildirimSistemGoster` yedekleme, aktarım, güncelleme, bağlantı, eşitleme ve kritik hata bildirimleri içindir.
- Aynı konuşmadaki son mesajlar tek bildirimde birleştirilir. Genişletilmiş görünüm son beş mesajı gönderen adıyla listeler. Resim önizlemesi varsa BigPicture görünümü önceliklidir.

## Yanıtlar ve bildirim eylemleri

- Genişletilmiş bildirimde ayrı `Cevapla` ve `Hızlı Yanıt` eylemleri bulunur. Hızlı yanıt seçenekleri RemoteInput önerileri olarak gösterilir.
- Android 7.0+ üzerinde satır içi RemoteInput kullanılır. Android 5/6 üzerinde eylem uygulamayı açar ve uygulama mevcut sohbet düzenleyicisini açmalıdır.
- `BildirimHizliYanitEkle`, `BildirimHizliYanitSil`, `BildirimHizliYanitlariGetir`, `BildirimHizliYanitlariTemizle` kişiselleştirilebilir hızlı yanıt listesini yönetir.
- `BildirimCevabiAlindi` ve `HizliYanitSecildi` olayları kimlik ve yanıt metnini verir. Uygulama, kimliğe bağlı hesap/sohbet verisini alıp mesajı kendi gönderim akışından yollar.
- Diğer eylemler: okundu işaretleme, iki saat sessize alma, önemli işaretini değiştirme, sohbeti açma ve profil kimliği varsa kişiyi açma.
- `BildirimEylemiSecildi`, `BildirimOkunduIsaretlendi`, `BildirimSessizeAlindi` ve `BildirimOnemDurumuDegisti` eylem sonuçlarını bildirir.
- Geçici susturma süresi uygulama kapalıyken de zaman aşımına uğrar; susturma durumu hesap + sohbet türü + hedef kimliğiyle tutulur.

## Uyumluluk ve sınırlar

- Hedeflenen Android aralığı API 21–36'dır. API 33+ bildirim izni gerektirir; Android 5–12 için gereksiz bildirim izni istemi gösterilmez.
- Android 8+ kanal ses/titreşim tercihleri Android sistem ayarlarına tabidir.
- Force-stop, üretici arka plan kısıtlamaları ve işletim sistemi tarafından durdurulma hâllerinde arka plan bildirim teslimi garanti edilemez.
- Uygulama, `BildirimTiklandi` veya yanıt olaylarından sonra doğru sohbeti açma ve gerçek mesaj gönderme sorumluluğunu taşır.

## Regresyon korumaları

Bildirim değişiklikleri dışında AIX kapsamı genişletilmez. `ResimSec`, `ResimSecildi` ve `resimSeciciAc` kaynak ve davranışları bu çalışmanın kapsamı dışındadır. FCM, yeni hesap yöneticisi, genel teslim kuyruğu ve yeni zamanlayıcı sistemi eklenmez.
