package com.haydutlar.gelismisaraclar;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.provider.OpenableColumns;
import android.provider.Settings;

import com.google.appinventor.components.annotations.DesignerComponent;
import com.google.appinventor.components.annotations.SimpleEvent;
import com.google.appinventor.components.annotations.SimpleFunction;
import com.google.appinventor.components.annotations.SimpleObject;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.AndroidNonvisibleComponent;
import com.google.appinventor.components.runtime.ActivityResultListener;
import com.google.appinventor.components.runtime.ComponentContainer;
import com.google.appinventor.components.runtime.EventDispatcher;
import com.google.appinventor.components.runtime.Form;

import org.json.JSONObject;

import java.io.BufferedReader;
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
import java.util.Enumeration;
import java.util.Random;

@DesignerComponent(
    version = 1,
    description = "Haydutlar Sohbet için ağ, bildirim, resim seçme, rastgele sayı, yedekleme ve IP araçları.",
    category = ComponentCategory.EXTENSION,
    nonVisible = true,
    iconName = "aiwebres/icon.png"
)
@SimpleObject(external = true)
public class HaydutlarGelismisAraclar extends AndroidNonvisibleComponent
        implements ActivityResultListener {

    private final Form form;
    private final Context context;
    private int imageRequestCode = 0;
    private int jsonOpenRequestCode = 0;
    private int jsonSaveRequestCode = 0;
    private String pendingJson = "";

    private static final String CHANNEL_ID = "haydutlar_bildirimleri";

    public HaydutlarGelismisAraclar(ComponentContainer container) {
        super(container.$form());
        form = container.$form();
        context = container.$context();
    }

    // ---------------- AĞ KULLANIMI ----------------

    @SimpleFunction(description = "Bu uygulamanın gönderdiği toplam veri miktarını bayt olarak verir.")
    public long GonderilenVeriBayt() {
        long value = TrafficStats.getUidTxBytes(Process.myUid());
        return value < 0 ? 0 : value;
    }

    @SimpleFunction(description = "Bu uygulamanın aldığı toplam veri miktarını bayt olarak verir.")
    public long AlinanVeriBayt() {
        long value = TrafficStats.getUidRxBytes(Process.myUid());
        return value < 0 ? 0 : value;
    }

    @SimpleFunction(description = "Bayt değerini KB, MB veya GB biçiminde okunabilir metne dönüştürür.")
    public String VeriBoyutunuYaz(long bayt) {
        if (bayt < 0) bayt = 0;
        double b = bayt;
        if (b < 1024) return bayt + " B";
        b /= 1024.0;
        if (b < 1024) return String.format(java.util.Locale.US, "%.2f KB", b);
        b /= 1024.0;
        if (b < 1024) return String.format(java.util.Locale.US, "%.2f MB", b);
        b /= 1024.0;
        return String.format(java.util.Locale.US, "%.2f GB", b);
    }

    // ---------------- BİLDİRİM ----------------

    @SimpleFunction(description = "Başlık ve içerikle Android bildirimi gösterir. Android 13 ve üzerinde bildirim izni gerekir.")
    public void BildirimGoster(String baslik, String icerik) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Hata("Bildirim izni verilmemiş. Android ayarlarından uygulama bildirimlerine izin ver.");
                return;
            }
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) {
                Hata("Bildirim servisi bulunamadı.");
                return;
            }
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Haydutlar Bildirimleri", NotificationManager.IMPORTANCE_DEFAULT);
                manager.createNotificationChannel(channel);
            }
            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
            builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                   .setContentTitle(baslik == null ? "" : baslik)
                   .setContentText(icerik == null ? "" : icerik)
                   .setAutoCancel(true);
            manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), builder.build());
            BildirimSonucu(true, "Bildirim gösterildi.");
        } catch (Exception e) {
            Hata("Bildirim hatası: " + e.getMessage());
        }
    }

    // ---------------- RESİM SEÇİCİ ----------------

    @SimpleFunction(description = "Cihazdan resim seçme ekranını açar. Seçilen URI ResimSecildi olayıyla döner.")
    public void ResimSec() {
        try {
            imageRequestCode = form.registerForActivityResult(this);
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            form.startActivityForResult(intent, imageRequestCode);
        } catch (Exception e) {
            Hata("Resim seçici açılamadı: " + e.getMessage());
        }
    }

    // ---------------- RASTGELE SAYI ----------------

    @SimpleFunction(description = "Minimum ve maksimum dahil olacak şekilde rastgele tam sayı üretir.")
    public int RastgeleSayiUret(int minimum, int maksimum) {
        if (maksimum < minimum) {
            Hata("Maksimum değer minimum değerden küçük olamaz.");
            return minimum;
        }
        long range = (long) maksimum - (long) minimum + 1L;
        Random random = new Random();
        // nextLong(bound) bazı eski Android çalışma ortamlarında bulunmayabilir.
        // nextDouble ile 0..range-1 aralığında ofset üretmek eski sürümlerle uyumludur.
        long offset = (long) (random.nextDouble() * range);
        if (offset >= range) offset = range - 1L;
        return (int) ((long) minimum + offset);
    }

    // ---------------- IP VE BAĞLANTI ----------------

    @SimpleFunction(description = "Cihazın yerel IP adresini verir. Wi-Fi veya mobil ağ arayüzünü kullanır.")
    public String YerelIPAdresi() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (!address.isLoopbackAddress() && address instanceof Inet4Address) {
                        return address.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            Hata("Yerel IP okunamadı: " + e.getMessage());
        }
        return "";
    }

    @SimpleFunction(description = "Cihazın etkin ağ arayüzlerindeki yerel IPv4 ve IPv6 adreslerini virgülle ayrılmış metin olarak verir.")
    public String YerelIPAdresleri() {
        StringBuilder result = new StringBuilder();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address.isLoopbackAddress() || address.isLinkLocalAddress()) continue;
                    if (address instanceof Inet4Address || address instanceof Inet6Address) {
                        if (result.length() > 0) result.append(", ");
                        result.append(address.getHostAddress());
                    }
                }
            }
        } catch (Exception e) {
            Hata("Yerel IP adresleri okunamadı: " + e.getMessage());
        }
        return result.toString();
    }

    @SimpleFunction(description = "İnternet üzerinden genel IPv4 adresini sorgular. Sonuç GenelIPAlindi olayıyla döner.")
    public void GenelIPAl() {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL("https://api.ipify.org").openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                connection.setRequestMethod("GET");
                BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
                String ip = reader.readLine();
                reader.close();
                final String result = ip == null ? "" : ip.trim();
                form.runOnUiThread(() -> GenelIPAlindi(result));
            } catch (Exception e) {
                final String message = e.getMessage() == null ? "Bilinmeyen hata" : e.getMessage();
                form.runOnUiThread(() -> Hata("Genel IP alınamadı: " + message));
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    @SimpleFunction(description = "Cihazın internet bağlantısı olup olmadığını kontrol eder.")
    public boolean InternetBaglantisiVarMi() {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            if (Build.VERSION.SDK_INT >= 23) {
                Network network = cm.getActiveNetwork();
                if (network == null) return false;
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            }
            return cm.getActiveNetworkInfo() != null && cm.getActiveNetworkInfo().isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------- JSON YEDEKLEME ----------------

    @SimpleFunction(description = "Verilen JSON metnini cihazda dosya olarak kaydetme ekranını açar.")
    public void JSONYedegiKaydet(String jsonMetni, String dosyaAdi) {
        try {
            new JSONObject(jsonMetni); // JSON geçerlilik kontrolü
            pendingJson = jsonMetni;
            jsonSaveRequestCode = form.registerForActivityResult(this);
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, (dosyaAdi == null || dosyaAdi.trim().isEmpty()) ? "haydutlar_yedek.json" : dosyaAdi);
            form.startActivityForResult(intent, jsonSaveRequestCode);
        } catch (Exception e) {
            Hata("JSON yedeği hazırlanamadı: " + e.getMessage());
        }
    }

    @SimpleFunction(description = "JSON yedek dosyası seçme ekranını açar. İçerik JSONYedegiOkundu olayıyla döner.")
    public void JSONYedegiSec() {
        try {
            jsonOpenRequestCode = form.registerForActivityResult(this);
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            form.startActivityForResult(intent, jsonOpenRequestCode);
        } catch (Exception e) {
            Hata("JSON dosyası seçilemedi: " + e.getMessage());
        }
    }

    // ---------------- FIREBASE REST YEDEKLEME ----------------

    @SimpleFunction(description = "Firebase Realtime Database REST adresine JSON yedeği gönderir. Adres ilgili düğümün .json adresi olmalıdır. Kimlik doğrulama gerekiyorsa token parametresini ver.")
    public void FirebaseJSONYedekle(String jsonAdres, String jsonMetni, String token) {
        firebaseIstek("PUT", jsonAdres, jsonMetni, token);
    }

    @SimpleFunction(description = "Firebase Realtime Database REST adresinden JSON yedeği indirir. Kimlik doğrulama gerekiyorsa token parametresini ver.")
    public void FirebaseJSONYukle(String jsonAdres, String token) {
        firebaseIstek("GET", jsonAdres, null, token);
    }

    private void firebaseIstek(String method, String address, String body, String token) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                if (address == null || !address.startsWith("https://") || !address.endsWith(".json")) {
                    throw new Exception("Geçerli HTTPS Firebase REST .json adresi girilmelidir.");
                }
                String finalAddress = address;
                if (token != null && !token.trim().isEmpty()) {
                    finalAddress += (address.contains("?") ? "&" : "?") + "auth=" + Uri.encode(token);
                }
                connection = (HttpURLConnection) new URL(finalAddress).openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestMethod(method);
                connection.setRequestProperty("Accept", "application/json");
                if ("PUT".equals(method)) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    OutputStream out = connection.getOutputStream();
                    out.write(bytes);
                    out.close();
                }
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                String response = readAll(stream);
                final boolean ok = code >= 200 && code < 300;
                final String result = response;
                form.runOnUiThread(() -> FirebaseYedeklemeSonucu(ok, code, result));
            } catch (Exception e) {
                final String message = e.getMessage() == null ? "Bilinmeyen hata" : e.getMessage();
                form.runOnUiThread(() -> Hata("Firebase yedekleme hatası: " + message));
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private String readAll(InputStream stream) throws Exception {
        if (stream == null) return "";
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder builder = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) builder.append(line);
        reader.close();
        return builder.toString();
    }

    // ---------------- ACTIVITY SONUÇLARI ----------------

    @Override
    public void resultReturned(int requestCode, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            if (requestCode == imageRequestCode) ResimSecimiIptal();
            else if (requestCode == jsonOpenRequestCode || requestCode == jsonSaveRequestCode) JSONIslemiIptal();
            return;
        }
        Uri uri = data.getData();
        if (requestCode == imageRequestCode) {
            ResimSecildi(uri == null ? "" : uri.toString());
        } else if (requestCode == jsonSaveRequestCode && uri != null) {
            try {
                OutputStream out = context.getContentResolver().openOutputStream(uri, "wt");
                out.write(pendingJson.getBytes(StandardCharsets.UTF_8));
                out.close();
                JSONYedegiKaydedildi(uri.toString());
            } catch (Exception e) {
                Hata("JSON dosyası kaydedilemedi: " + e.getMessage());
            }
        } else if (requestCode == jsonOpenRequestCode && uri != null) {
            try {
                InputStream in = context.getContentResolver().openInputStream(uri);
                String json = readAll(in);
                in.close();
                new JSONObject(json);
                JSONYedegiOkundu(json);
            } catch (Exception e) {
                Hata("JSON dosyası okunamadı veya geçersiz: " + e.getMessage());
            }
        }
    }

    // ---------------- OLAYLAR ----------------

    @SimpleEvent(description = "Resim seçildiğinde URI bilgisini verir.")
    public void ResimSecildi(String uri) {
        EventDispatcher.dispatchEvent(this, "ResimSecildi", uri);
    }

    @SimpleEvent(description = "Resim seçme ekranı iptal edildiğinde tetiklenir.")
    public void ResimSecimiIptal() {
        EventDispatcher.dispatchEvent(this, "ResimSecimiIptal");
    }

    @SimpleEvent(description = "Bildirim sonucu.")
    public void BildirimSonucu(boolean basarili, String mesaj) {
        EventDispatcher.dispatchEvent(this, "BildirimSonucu", basarili, mesaj);
    }

    @SimpleEvent(description = "Genel IP adresi alındığında tetiklenir.")
    public void GenelIPAlindi(String ip) {
        EventDispatcher.dispatchEvent(this, "GenelIPAlindi", ip);
    }

    @SimpleEvent(description = "JSON dosyası kaydedildiğinde tetiklenir.")
    public void JSONYedegiKaydedildi(String uri) {
        EventDispatcher.dispatchEvent(this, "JSONYedegiKaydedildi", uri);
    }

    @SimpleEvent(description = "JSON yedeği okunduğunda içeriğini verir.")
    public void JSONYedegiOkundu(String json) {
        EventDispatcher.dispatchEvent(this, "JSONYedegiOkundu", json);
    }

    @SimpleEvent(description = "JSON dosya işlemi iptal edildiğinde tetiklenir.")
    public void JSONIslemiIptal() {
        EventDispatcher.dispatchEvent(this, "JSONIslemiIptal");
    }

    @SimpleEvent(description = "Firebase REST yedekleme veya indirme sonucunu verir.")
    public void FirebaseYedeklemeSonucu(boolean basarili, int httpKodu, String cevap) {
        EventDispatcher.dispatchEvent(this, "FirebaseYedeklemeSonucu", basarili, httpKodu, cevap);
    }

    @SimpleEvent(description = "Bir işlemde hata oluştuğunda hata açıklamasını verir.")
    public void Hata(String aciklama) {
        EventDispatcher.dispatchEvent(this, "Hata", aciklama);
    }
}
