# Otomatik yedekleme ortak klasör erişimi

Otomatik yedek dosyalarının sabit hedefi:

`/storage/emulated/0/Haydutlar Chat/Haydutlar Yedekleme/Otomatik Yedekler/`

Uygulama klasör seçme penceresi açmaz ve Download klasörünü kullanmaz.

## Android sürümüne göre erişim

- Android 5.0–9: `WRITE_EXTERNAL_STORAGE` izni istenir; ortak klasör oluşturulur ve gerçek yazma/okuma/silme testi yapılır.
- Android 10 (API 29): Kodular uygulamasının Target SDK değeri 29 veya daha düşük olmalı ve birleştirilmiş uygulama manifestinde `android:requestLegacyExternalStorage="true"` etkin olmalıdır. `WRITE_EXTERNAL_STORAGE` runtime izni de istenir. Target SDK 30+ ise Android 10 bu eski depolama bayrağını yok sayar; sabit kök klasöre klasör seçmeden erişim Android platformu tarafından engellenir. Uzantı bu durumda başarısızlığı açıkça bildirir.
- Android 11 ve sonrası: Target SDK 30+ uygulamalar `MANAGE_EXTERNAL_STORAGE` özel erişimini ister. Target SDK 29 veya altı olup `Environment.isExternalStorageLegacy()` etkin kalan uygulamalar ise `WRITE_EXTERNAL_STORAGE` izniyle aynı sabit yolu kullanır; bu durumda gereksiz All Files Access ekranı açılmaz.

Bu nedenle Kodular projesinin Target SDK değerini düşürmek istemeyen ve Android 10 desteğini korumak isteyen dağıtımlar, Android 10 için ayrı bir SAF klasör seçimi ya da farklı bir ortak klasör tasarımı gerektirir. Bu proje, kullanıcının klasör seçmemesi şartını koruduğundan SAF klasör seçimine geri dönmez.

Her kurulumda otomatik yedekleme klasörüne test dosyası yazılır, geri okunur ve silinir. Bu test başarısızsa sistem yedeklemeyi etkinleştirmez.
