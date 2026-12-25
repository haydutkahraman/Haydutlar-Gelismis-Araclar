# Haydutlar Gelişmiş Araçlar — Kodular resmî derleme hazırlık paketi

Bu paket, önceki Java kaynak taslağını Kodular/App Inventor uzantı kaynak ağacına yerleştirmek ve `ant extensions` komutunu çalıştırmak için hazırlanmıştır.

## Paket içeriği
- `src/com/haydutlar/gelismisaraclar/HaydutlarGelismisAraclar.java` — tek uzantı sınıfı, Türkçe blok adları.
- `src/com/haydutlar/gelismisaraclar/aiwebres/icon.png` — uzantı paleti ikonu (16×16).
- `AndroidManifest-permissions.xml` — izinlerin okunabilir listesi. Java sınıfında ayrıca `@UsesPermissions` anotasyonu vardır.
- `DERLE.bat` — Windows'ta kaynak dosyasını App Inventor kaynak ağacına kopyalar ve `ant extensions` komutunu çalıştırır.

## Gerekenler
1. JDK (Kodular kılavuzunda belirtilen uyumlu Java sürümü).
2. Apache Ant.
3. App Inventor Sources kaynak ağacı.
4. Kaynak ağacının ilk kurulum/derleme işlemlerinin tamamlanmış olması.

Resmî kılavuz: https://docs.kodular.io/guides/extensions/create-extensions/

## Windows'ta derleme
1. App Inventor Sources arşivini çıkarın.
2. `appinventor-sources\appinventor` klasörünün ilk derlemesini kılavuza göre tamamlayın.
3. Bu paketi bir klasöre çıkarın.
4. `DERLE.bat` dosyasını çalıştırın.
5. Sorulduğunda `appinventor-sources\appinventor` klasörünün tam yolunu girin. Örnek: `C:\AI2\appinventor-sources\appinventor`
6. İşlem sonunda `BUILD SUCCESSFUL` görünürse AIX dosyasını `components\build\extensions` klasöründe arayın.

Alternatif olarak `appinventor` klasöründe terminal açıp `ant extensions` komutunu kendiniz çalıştırabilirsiniz.

## Önemli doğrulama notu
Bu hazırlık paketi bu ortamda Kodular/App Inventor kaynak ağacıyla derlenmedi. Dolayısıyla henüz doğrulanmış bir `.aix` değildir. `BUILD SUCCESSFUL` sonucu alınmadan AIX üretildiği veya Android 8–16 cihazlarda test edildiği söylenemez. İlk derlemenin hata çıktısı alınırsa gerçek derleyici hatalarına göre kaynak düzeltilebilir.

## Özellikler
- Uygulama UID'sine ait gönderilen/alınan veri sayaçları.
- Android bildirimi (Android 13+ çalışma zamanı bildirim izni gerekir).
- Sistem dosya seçicisiyle resim seçme.
- Minimum ve maksimum dahil rastgele tam sayı.
- Yerel IPv4/IPv6, genel IPv4 ve bağlantı kontrolü.
- JSON dosyası kaydetme/okuma.
- Firebase Realtime Database REST `.json` adresine JSON PUT/GET.

## Güvenlik ve sınırlar
- Trafik sayaçları yalnızca bu uygulama UID'sinin sayaçlarıdır; tüm cihaz trafiği değildir. Bazı cihazlarda Android `TrafficStats` sıfır döndürebilir.
- Genel IP sorgusu `https://api.ipify.org` servisini kullanır.
- Firebase token'ını uygulama içine sabit gömmeyin. Kurallar ve kimlik doğrulama doğru yapılandırılmalıdır.
- JSON dosyasından okunan veri, uygulamanın veri şemasına göre doğrulanmadan doğrudan sohbet veritabanına yazılmamalıdır.
- Android 8–16 hedefi için gerçek cihaz testleri gereklidir. Özellikle Android 13+ bildirim izni, dosya seçici dönüşleri ve Firebase kimlik doğrulaması test edilmelidir.
