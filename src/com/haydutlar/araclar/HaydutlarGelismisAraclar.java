package com.haydutlar.araclar;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.util.Log;

import com.google.appinventor.components.annotations.DesignerComponent;
import com.google.appinventor.components.annotations.SimpleObject;
import com.google.appinventor.components.annotations.SimpleFunction;
import com.google.appinventor.components.annotations.SimpleEvent;
import com.google.appinventor.components.annotations.SimpleProperty;
import com.google.appinventor.components.annotations.UsesPermissions;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.ActivityResultListener;
import com.google.appinventor.components.runtime.AndroidNonvisibleComponent;
import com.google.appinventor.components.runtime.ComponentContainer;
import com.google.appinventor.components.runtime.EventDispatcher;
import com.google.appinventor.components.runtime.Form;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.Enumeration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@DesignerComponent(
    version = 1,
    description = "Ağ sayaçları, bildirim, resim seçici, rastgele sayı, JSON yedekleme ve IP araçları.",
    category = ComponentCategory.EXTENSION,
    nonVisible = true,
    iconName = "images/extension.png"
)
@SimpleObject(external = true)
@UsesPermissions(permissionNames =
    "android.permission.INTERNET,android.permission.ACCESS_NETWORK_STATE,android.permission.POST_NOTIFICATIONS")
public class HaydutlarGelismisAraclar extends AndroidNonvisibleComponent implements ActivityResultListener {
  // Tek bileşen: tüm bloklar bu sınıfta Türkçe adlarla sunulur.\n  private static final String TAG = "HaydutlarAraclar";
  private static final String CHANNEL_ID = "haydutlar_araclar";
  private final Context context;
  private final Form form;
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private final SecureRandom secureRandom = new SecureRandom();
  private final int imageRequestCode;
  private final int backupExportRequestCode;
  private final int backupImportRequestCode;
  private String pendingBackupJson;
  private Uri selectedImageUri;

  public HaydutlarGelismisAraclar(ComponentContainer container) {
    super(container.$form());
    form = container.$form();
    context = container.$context();
    imageRequestCode = form.registerForActivityResult(this);
    backupExportRequestCode = form.registerForActivityResult(this);
    backupImportRequestCode = form.registerForActivityResult(this);
  }

  @SimpleFunction(description = "Bu uygulamanın gönderdiği toplam ağ verisini bayt cinsinden verir.")
  public long GonderilenVeriBayt() {
    long value = TrafficStats.getUidTxBytes(Process.myUid());
    return value == TrafficStats.UNSUPPORTED ? 0L : value;
  }

  @SimpleFunction(description = "Bu uygulamanın aldığı toplam ağ verisini bayt cinsinden verir.")
  public long AlinanVeriBayt() {
    long value = TrafficStats.getUidRxBytes(Process.myUid());
    return value == TrafficStats.UNSUPPORTED ? 0L : value;
  }

  @SimpleFunction(description = "Bayt değerini okunabilir KB, MB veya GB metnine dönüştürür.")
  public String VeriBoyutunuYaz(long bayt) {
    if (bayt < 0) bayt = 0;
    if (bayt < 1024) return bayt + " B";
    double kb = bayt / 1024.0;
    if (kb < 1024) return String.format(java.util.Locale.US, "%.2f KB", kb);
    double mb = kb / 1024.0;
    if (mb < 1024) return String.format(java.util.Locale.US, "%.2f MB", mb);
    return String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0);
  }

  @SimpleFunction(description = "Minimum ve maksimum dahil aralıkta güvenli rastgele tam sayı üretir.")
  public int RastgeleSayiUret(int minimum, int maksimum) {
    if (minimum > maksimum) {
      Hata("Minimum değer maksimum değerden büyük olamaz.");
      return minimum;
    }
    long range = (long) maksimum - (long) minimum + 1L;
    long candidate;
    long limit = Long.MAX_VALUE - (Long.MAX_VALUE % range);
    do { candidate = secureRandom.nextLong() & Long.MAX_VALUE; } while (candidate >= limit);
    return (int) (minimum + (candidate % range));
  }

  @SimpleFunction(description = "Android sistem resim seçicisini açar.")
  public void ResimSec() {
    try {
      Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      intent.addCategory(Intent.CATEGORY_OPENABLE);
      intent.setType("image/*");
      form.startActivityForResult(intent, imageRequestCode);
    } catch (Exception e) {
      Hata("Resim seçici açılamadı: " + e.getMessage());
    }
  }

  @Override
  public void resultReturned(int requestCode, int resultCode, Intent data) {
    if (requestCode == imageRequestCode) {
      if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
        selectedImageUri = data.getData();
        try { context.getContentResolver().takePersistableUriPermission(selectedImageUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        ResimSecildi(selectedImageUri.toString());
      } else ResimSecimiIptal();
      return;
    }
    if (requestCode == backupExportRequestCode) {
      if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
        JSONIslemiIptal(); return;
      }
      Uri uri = data.getData();
      try {
        OutputStream stream = context.getContentResolver().openOutputStream(uri, "w");
        if (stream == null) throw new IllegalStateException("Dosya açılamadı.");
        stream.write((pendingBackupJson == null ? "" : pendingBackupJson).getBytes(StandardCharsets.UTF_8));
        stream.close();
        pendingBackupJson = null;
        JSONYedegiDisariAktarildi(uri.toString());
      } catch (Exception e) { Hata("Yedek dışa aktarılamadı: " + e.getMessage()); }
      return;
    }
    if (requestCode == backupImportRequestCode) {
      if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
        JSONIslemiIptal(); return;
      }
      try {
        InputStream stream = context.getContentResolver().openInputStream(data.getData());
        if (stream == null) throw new IllegalStateException("Dosya okunamadı.");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192]; int count;
        while ((count = stream.read(buffer)) != -1) out.write(buffer, 0, count);
        stream.close();
        JSONYedegiIceriAktarildi(new String(out.toByteArray(), StandardCharsets.UTF_8), data.getData().toString());
      } catch (Exception e) { Hata("Yedek içe aktarılamadı: " + e.getMessage()); }
    }
  }

  @SimpleProperty(description = "Son seçilen resmin içerik URI adresi.")
  public String SecilenResimUri() {
    return selectedImageUri == null ? "" : selectedImageUri.toString();
  }

  @SimpleFunction(description = "Başlık ve metin ile Android bildirimi gösterir. Android 13 ve üzerinde bildirim izni gerekir.")
  public void BildirimGoster(String baslik, String icerik) {
    try {
      NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
      if (manager == null) { BildirimSonucu(false, "Bildirim servisi bulunamadı."); return; }
      if (Build.VERSION.SDK_INT >= 26) {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Haydutlar bildirimleri",
            NotificationManager.IMPORTANCE_DEFAULT);
        manager.createNotificationChannel(channel);
      }
      if (Build.VERSION.SDK_INT >= 33 &&
          context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
        BildirimSonucu(false, "Bildirim izni verilmemiş. Android ayarlarından uygulama bildirim iznini açın.");
        return;
      }
      Notification.Builder builder = Build.VERSION.SDK_INT >= 26
          ? new Notification.Builder(context, CHANNEL_ID) : new Notification.Builder(context);
      builder.setContentTitle(baslik == null ? "" : baslik)
          .setContentText(icerik == null ? "" : icerik)
          .setSmallIcon(context.getApplicationInfo().icon)
          .setAutoCancel(true);
      manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), builder.build());
      BildirimSonucu(true, "Bildirim gösterildi.");
    } catch (Exception e) {
      BildirimSonucu(false, e.getMessage() == null ? "Bildirim gösterilemedi." : e.getMessage());
    }
  }

  @SimpleFunction(description = "Cihazın yerel IP adreslerini metin olarak verir.")
  public String YerelIPAdresi() {
    StringBuilder out = new StringBuilder();
    try {
      Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
      while (interfaces != null && interfaces.hasMoreElements()) {
        NetworkInterface ni = interfaces.nextElement();
        Enumeration<InetAddress> addresses = ni.getInetAddresses();
        while (addresses.hasMoreElements()) {
          InetAddress address = addresses.nextElement();
          if (!address.isLoopbackAddress() && (address instanceof Inet4Address || address instanceof Inet6Address)) {
            if (out.length() > 0) out.append("\n");
            out.append(address.getHostAddress());
          }
        }
      }
    } catch (Exception e) { Hata("Yerel IP alınamadı: " + e.getMessage()); }
    return out.toString();
  }

  @SimpleFunction(description = "İnternet bağlantısı olup olmadığını kontrol eder.")
  public boolean InternetBaglantisiVarMi() {
    try {
      ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
      if (cm == null) return false;
      if (Build.VERSION.SDK_INT >= 23) {
        android.net.Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
      }
      NetworkInfo info = cm.getActiveNetworkInfo();
      return info != null && info.isConnected();
    } catch (Exception e) { return false; }
  }

  @SimpleFunction(description = "Genel IPv4 adresini HTTPS üzerinden sorgular.")
  public void GenelIPAl() {
    executor.execute(() -> {
      HttpURLConnection connection = null;
      try {
        connection = (HttpURLConnection) new URL("https://api.ipify.org").openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        connection.setRequestMethod("GET");
        BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        String ip = reader.readLine();
        reader.close();
        form.runOnUiThread(() -> GenelIPAlindi(ip == null ? "" : ip.trim()));
      } catch (Exception e) {
        String message = e.getMessage() == null ? "Genel IP sorgulanamadı." : e.getMessage();
        form.runOnUiThread(() -> Hata(message));
      } finally { if (connection != null) connection.disconnect(); }
    });
  }

  @SimpleFunction(description = "JSON metnini uygulamanın özel dosya alanına yedekler.")
  public void JSONYedegiKaydet(String jsonMetni, String dosyaAdi) {
    try {
      String safeName = dosyaAdi == null ? "mesaj_yedegi.json" : dosyaAdi.replaceAll("[^a-zA-Z0-9._-]", "_");
      if (!safeName.toLowerCase(java.util.Locale.US).endsWith(".json")) safeName += ".json";
      File file = new File(context.getFilesDir(), safeName);
      FileOutputStream stream = new FileOutputStream(file);
      stream.write((jsonMetni == null ? "" : jsonMetni).getBytes(StandardCharsets.UTF_8));
      stream.close();
      JSONYedegiKaydedildi(file.getAbsolutePath());
    } catch (Exception e) { Hata("JSON yedeği kaydedilemedi: " + e.getMessage()); }
  }

  @SimpleFunction(description = "Uygulama alanındaki JSON yedeğini dosya adına göre okur.")
  public void JSONYedegiOku(String dosyaAdi) {
    try {
      String safeName = dosyaAdi == null ? "mesaj_yedegi.json" : dosyaAdi.replaceAll("[^a-zA-Z0-9._-]", "_");
      if (!safeName.toLowerCase(java.util.Locale.US).endsWith(".json")) safeName += ".json";
      File file = new File(context.getFilesDir(), safeName);
      FileInputStream stream = new FileInputStream(file);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192]; int count;
      while ((count = stream.read(buffer)) != -1) out.write(buffer, 0, count);
      stream.close();
      JSONYedegiOkundu(new String(out.toByteArray(), StandardCharsets.UTF_8));
    } catch (Exception e) { Hata("JSON yedeği okunamadı: " + e.getMessage()); }
  }

  @SimpleFunction(description = "JSON yedeğini Android dosya kaydetme penceresiyle kullanıcı tarafından seçilen konuma aktarır.")
  public void JSONYedeginiDisariAktar(String jsonMetni) {
    try {
      pendingBackupJson = jsonMetni == null ? "" : jsonMetni;
      Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
      intent.addCategory(Intent.CATEGORY_OPENABLE);
      intent.setType("application/json");
      intent.putExtra(Intent.EXTRA_TITLE, "haydutlar_mesaj_yedegi.json");
      form.startActivityForResult(intent, backupExportRequestCode);
    } catch (Exception e) { pendingBackupJson = null; Hata("Dosya kaydetme penceresi açılamadı: " + e.getMessage()); }
  }

  @SimpleFunction(description = "Android dosya seçicisini açarak JSON mesaj yedeği seçtirir.")
  public void JSONYedeginiIceriAktar() {
    try {
      Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      intent.addCategory(Intent.CATEGORY_OPENABLE);
      intent.setType("application/json");
      form.startActivityForResult(intent, backupImportRequestCode);
    } catch (Exception e) { Hata("Dosya seçme penceresi açılamadı: " + e.getMessage()); }
  }

  @SimpleFunction(description = "Firebase Realtime Database JSON adresine yedek gönderir. Adres .json ile bitmelidir; erişim kuralları ayrıca güvenli yapılandırılmalıdır.")
  public void FirebaseJSONYedekle(String jsonAdres, String jsonMetni, String token) {
    firebaseIstek("PUT", jsonAdres, jsonMetni, token);
  }

  @SimpleFunction(description = "Firebase Realtime Database JSON adresinden yedek alır.")
  public void FirebaseJSONYukle(String jsonAdres, String token) {
    firebaseIstek("GET", jsonAdres, null, token);
  }

  private void firebaseIstek(String method, String address, String body, String token) {
    executor.execute(() -> {
      HttpURLConnection connection = null;
      try {
        if (address == null || !address.startsWith("https://") || !address.endsWith(".json"))
          throw new IllegalArgumentException("HTTPS Firebase .json adresi gerekli.");
        String finalAddress = address;
        if (token != null && !token.trim().isEmpty()) {
          finalAddress += (address.contains("?") ? "&" : "?") + "auth=" + java.net.URLEncoder.encode(token, "UTF-8");
        }
        connection = (HttpURLConnection) new URL(finalAddress).openConnection();
        connection.setConnectTimeout(15000); connection.setReadTimeout(15000);
        connection.setRequestMethod(method);
        if ("PUT".equals(method)) {
          connection.setDoOutput(true);
          connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
          OutputStream stream = connection.getOutputStream();
          stream.write((body == null ? "null" : body).getBytes(StandardCharsets.UTF_8));
          stream.close();
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 400 ? connection.getInputStream() : connection.getErrorStream();
        String response = "";
        if (stream != null) {
          ByteArrayOutputStream out = new ByteArrayOutputStream();
          byte[] buffer = new byte[8192]; int n;
          while ((n = stream.read(buffer)) != -1) out.write(buffer, 0, n);
          stream.close(); response = new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
        final int status = code; final String result = response;
        form.runOnUiThread(() -> FirebaseIslemSonucu(status >= 200 && status < 300, status, result));
      } catch (Exception e) {
        String message = e.getMessage() == null ? "Firebase isteği başarısız." : e.getMessage();
        form.runOnUiThread(() -> Hata(message));
      } finally { if (connection != null) connection.disconnect(); }
    });
  }

  @SimpleEvent public void ResimSecildi(String uri) { EventDispatcher.dispatchEvent(this, "ResimSecildi", uri); }
  @SimpleEvent public void ResimSecimiIptal() { EventDispatcher.dispatchEvent(this, "ResimSecimiIptal"); }
  @SimpleEvent public void BildirimSonucu(boolean basarili, String mesaj) { EventDispatcher.dispatchEvent(this, "BildirimSonucu", basarili, mesaj); }
  @SimpleEvent public void GenelIPAlindi(String ip) { EventDispatcher.dispatchEvent(this, "GenelIPAlindi", ip); }
  @SimpleEvent public void JSONYedegiKaydedildi(String dosyaYolu) { EventDispatcher.dispatchEvent(this, "JSONYedegiKaydedildi", dosyaYolu); }
  @SimpleEvent public void JSONYedegiOkundu(String json) { EventDispatcher.dispatchEvent(this, "JSONYedegiOkundu", json); }
  @SimpleEvent public void JSONYedegiDisariAktarildi(String uri) { EventDispatcher.dispatchEvent(this, "JSONYedegiDisariAktarildi", uri); }
  @SimpleEvent public void JSONYedegiIceriAktarildi(String json, String uri) { EventDispatcher.dispatchEvent(this, "JSONYedegiIceriAktarildi", json, uri); }
  @SimpleEvent public void JSONIslemiIptal() { EventDispatcher.dispatchEvent(this, "JSONIslemiIptal"); }
  @SimpleEvent public void FirebaseIslemSonucu(boolean basarili, int httpKodu, String cevap) { EventDispatcher.dispatchEvent(this, "FirebaseIslemSonucu", basarili, httpKodu, cevap); }
  @SimpleEvent public void Hata(String aciklama) { EventDispatcher.dispatchEvent(this, "Hata", aciklama); }
}
