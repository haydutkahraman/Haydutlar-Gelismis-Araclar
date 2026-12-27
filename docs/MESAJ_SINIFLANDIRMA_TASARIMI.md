# WhatsApp Benzeri Mesaj Siniflandirma Tasarimi

Durum: Ilk uygulama eklendi. AIX icinde URL/dosya adi uzantisina dayali siniflandirma blogu bulunur; bildirim gosterimi ve Firebase dinleyicisi henuz baglanmamistir.

## 1. Hedef

Kodular tarafindan verilen metin, dosya URL'si ve dosya adini kullanarak mesaji uzanti tabanli tek bir ana sinifa ayirmak:

- `text`: yalnizca metin
- `image`: resim eki (altyazi/caption olsa da resim)
- `audio`: ses veya sesli mesaj
- `file`: diger dosya ekleri
- `unknown`: yetersiz, celiskili veya desteklenmeyen veri

`unknown`, besinci bir bildirim turu degildir. Yanlis bildirim gostermemek icin guvenli geri donus durumudur.

## 2. Mimari ayrim

Akis dort bagimsiz asamadan olusur:

1. **Girdi adaptoru:** Kodular/Firebase mesaj kaydini alir; bilinen alan adlarini ortak modele cevirir.
2. **Siniflandirici:** Mesajin turunu belirler. Ag istegi, Firebase erisimi, bildirim gosterimi veya dosya indirme yapmaz.
3. **Bildirim metni olusturucu:** Sinif + gonderen + guvenli onizleme/ek bilgisi ile baslik ve icerigi hazirlar.
4. **Bildirim dagiticisi:** Izin, kanal, uygulama durumu, sohbet sessize alma, kullanici tercihi ve yinelenen mesaj kontrolunden sonra Android bildirimi gosterir.

Bu katmanlar birbirine karistirilmayacak. Siniflandirici tek basina bildirim gostermez.

## 3. Mevcut AIX blogu\n\n`MesajTurunuDosyaUzantisindanBelirle(mesajMetni, dosyaURL, dosyaAdi)` blogu eklendi. Cikti degerleri: `Resim`, `Ses`, `Video`, `Belge`, `Arsiv`, `Uygulama Dosyasi`, `Diger Dosya`, `Metin`, `Bilinmiyor`. Once URL yolundaki uzanti kontrol edilir; bu uzanti taninmiyorsa dosya adi uzantisi denenir. Boylece imzasiz/uzantisiz indirme URL'si veya genel `.bin` URL'si, bilinen `photo.png` dosya adinin siniflandirilmasini engellemez. URL sorgu parametreleri ve fragment kisimlari uzanti hesabina katilmaz; buyuk/kucuk harf farki yok sayilir. Bu blog ag istegi yapmaz, dosyayi indirmez ve bildirim gostermez.\n\n## 4. Ortak girdi sozlesmesi

Tercih edilen kanonik JSON alanlari:

| Alan | Tur | Aciklama |
|---|---|---|
| `messageId` | string | Mesajin benzersiz kimligi; yinelenen bildirim kontrolunde kullanilir |
| `senderName` | string | Gonderen gorunen adi |
| `type` | string | text, image, audio, file gibi acik tur |
| `text` | string | Metin govdesi veya altyazi |
| `mimeType` | string | Ek MIME turu |
| `fileName` | string | Ek dosya adi |
| `fileUrl` | string | Ek adresi; siniflandirma icin tek basina yeterli degil |
| `sizeBytes` | number | Ek boyutu |
| `durationMs` | number | Ses suresi |
| `isVoiceMessage` | boolean | Sesli mesaj isareti |
| `attachments` | array | Bir veya daha fazla ek; ilk surumde tek ana ek desteklenir |
| `timestamp` | number/string | Mesaj zamani |

Girdi adaptoru, mevcut Firebase alanlarini bu kanonik alanlara esler. Mevcut veritabani alan adlari henuz dogrulanmadigi icin uygulama kodunda varsayilan Firebase yolu veya alan adi kabul edilmeyecek.

## 5. Siniflandirma onceligi

Karar sirasi onemlidir; daha guclu kanit daha zayif kanitin onune gecer:

1. **Acik ve taninan `type` alani:** text/image/audio/file degerleri.
2. **Ek nesnesi ve MIME:** `image/*` -> image; `audio/*` -> audio; diger MIME degerleri -> file.
3. **Sesli mesaj bayragi:** `isVoiceMessage=true` veya kanonik voice flag -> audio.
4. **Dosya uzantisi:** yalnizca MIME ve acik tur yoksa, guvenilir dosya adi uzantisindan sinif cikar.
5. **Metin govdesi:** ek bulunmuyorsa ve metin bos degilse -> text.
6. **Bunlarin hicbiri yoksa:** unknown.

Notlar:
- `image/jpeg`, `image/png`, `image/webp`, `image/gif` resim kabul edilir.
- `audio/mpeg`, `audio/mp4`, `audio/aac`, `audio/ogg`, `audio/opus`, `audio/wav`, `audio/webm` ses kabul edilir.
- MIME `application/*`, video, arsiv, belge ve diger ekler file sinifina girer.
- `type=text` ile birlikte ek varsa kayit bozuk/celiskili sayilir; ekin MIME bilgisi varsa ek sinifi onceliklidir. Acik tur ve MIME birbiriyle celisiyorsa sonuc unknown olarak isaretlenir; sessizce yanlis tur secilmez.
- Sadece URL uzantisina bakarak siniflandirma yapilmaz. URL imzali veya uzantisiz olabilir.
- Metin + resim gibi karma mesajlarda ana sinif ek turudur; metin yalnizca altyazi/onizleme olur.
- Birden fazla farkli ek varsa ilk surumde ana sinif: audio > image > file onceligiyle secilir ve `attachmentCount` korunur. Ileride eklerin her biri icin ayri bildirim destegi eklenebilir.

## 6. Kanonik siniflandirma cikisi

Siniflandirici tek bir JSON metni dondurur:

```json
{
  "version": 1,
  "messageId": "msg-123",
  "classification": "image",
  "confidence": "explicit",
  "senderName": "Kullanici",
  "preview": "Fotografa ait altyazi",
  "fileName": "",
  "mimeType": "image/jpeg",
  "sizeBytes": 245000,
  "durationMs": 0,
  "attachmentCount": 1,
  "valid": true,
  "reason": "type=image"
}
```

`confidence` degerleri: `explicit`, `mime`, `extension`, `content`, `none`.
`valid=false` veya `classification=unknown` ise normal mesaj bildirimi uretilmez; hata/telemetri kaydi opsiyonel tutulur.

## 7. Bildirim metni kurallari

- text: baslik `Gonderen`; icerik metnin kirpilmis onizlemesi.
- image: `Gonderen - Fotoğraf`; icerik altyazi varsa altyazi, yoksa `Bir fotoğraf gönderdi`.
- audio: `Gonderen - Sesli mesaj`; icerik sure biliniyorsa sure, degilse `Bir sesli mesaj gönderdi`.
- file: `Gonderen - Dosya`; icerik dosya adi ve biliniyorsa boyut.
- unknown: bildirim yok.
- Bos gonderen adi, bos metin, kontrol karakterleri ve asiri uzun alanlar normalize edilir. Onizleme uzunlugu sabit sinirla kirpilir.
- Hassas icerik kilit ekraninda gosterilmemeli tercihi varsa onizleme yerine genel metin kullanilir.

## 8. Guvenlik ve dogruluk

- E2E sifreleme kullaniliyorsa siniflandirma, yalnizca alici cihazda mesaj basariyla cozuldukten sonra yapilir. Sifreli metin veya rastgele ciphertext, metin mesaji sayilmaz.
- URL indirilmez, acilmaz ve MIME dogrulamak icin ag istegi yapilmaz. Siniflandirma yalnizca mesaj kaydindaki guvenilir metadata uzerinden yapilir.
- Dosya adi ve gonderen metni HTML/Markdown gibi yorumlanmaz; bildirim metnine duz metin olarak aktarilir.
- Bildirim oncesi `messageId` ve kullanici/sohbet kapsaminda tekrar kontrolu yapilir. Ayni mesaj yeniden dinleyiciye dusse bile ikinci bildirim olusmaz.
- Mesaj gonderim zamani ile cihazin bildirim alma zamani ayri alanlardir.
- Android 13+ bildirim izni yoksa siniflandirma yine yapilabilir; sadece bildirim gosterimi atlanir.

## 9. Test matrisi

| Girdi | Beklenen |
|---|---|
| type=text, text dolu | text |
| type=image, caption dolu | image |
| type=audio, durationMs dolu | audio |
| type=file, fileName dolu | file |
| type yok, mimeType=image/jpeg | image |
| type yok, mimeType=audio/ogg | audio |
| type yok, mimeType=application/pdf | file |
| type yok, fileName=rapor.pdf | file (uzanti geri donusu) |
| type yok, yalnizca text dolu | text |
| bos JSON | unknown |
| image type + audio MIME | unknown / celiski |
| sifreli payload, cozulmemis | unknown |
| image + caption | image; caption onizleme |
| ayni messageId ikinci kez | sinif ayni, bildirim tekrar edilmez |

## 10. Uygulama plani

1. Mevcut Firebase mesaj kayitlarinin gercek alan adlarini ve orneklerini belirle.
2. Alan esleme adaptoru yaz; eski mesaj kayitlari icin geriye uyumlu alias listesi ekle.
3. Saf siniflandirma blogunu URL/dosya adi uzantisiyla ekle (ilk surumde tamamlandi).
4. Test matrisini otomatik dogrulayan testleri ekle.
5. Bildirim metni olusturucuyu ekle.
6. Android bildirim dagiticisini; izin, sessize alma, uygulama on plani ve tekrar kontroluyle bagla.
7. AIX derlemesi + metadata kontrolu yap; sonrasinda Kodular import ve gercek cihaz testi.

## 11. Bilincli olarak simdilik yapilmayanlar

- Firebase veritabani yolu veya alan adi uydurulmadi.
- Firebase dinleyicisi AIX icine tasinmadi; baglanti ve kimlik dogrulama uygulama tarafinda kalmali.
- Eski bildirim bloklari geri eklenmedi.
- Bildirim izin isteme blogu eklenmedi.
- Mesaj gonderme, dosya yukleme/indirme ve E2E sifreleme akisi degistirilmedi.

Firebase mesaj JSON ornegi olmadan bile Kodular bloguna uc deger dogrudan verilebilir: mesaj metni, dosya URL'si, dosya adi. Mevcut mesaj kaydindaki alanlari bu uc girdiye baglamak icin gercek alan adlari yine gereklidir.
