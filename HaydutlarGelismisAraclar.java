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

import java.io.ByteArrayOutputStream;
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
import java.util.Arrays;
import java.util.Locale;
import java.security.SecureRandom;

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
    private static final int MAX_JSON_BYTES = 64 * 1024 * 1024;
    private final SecureRandom secureRandom = new SecureRandom();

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
                   .setAutoCancel(true)
                   .setVisibility(Notification.VISIBILITY_PRIVATE);
            Notification.Builder publicBuilder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID) : new Notification.Builder(context);
            Notification publicVersion = publicBuilder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Haydutlar Sohbet").setContentText("Yeni bildirim").build();
            builder.setPublicVersion(publicVersion);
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
        SecureRandom random = secureRandom;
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
                connection.setInstanceFollowRedirects(false);
                connection.setUseCaches(false);
                connection.setRequestMethod("GET");
                int code = connection.getResponseCode();
                if (code != 200) throw new java.io.IOException("IP servisi HTTP " + code);
                InputStream input = connection.getInputStream();
                String result;
                try { result = readAll(input, 128).trim(); } finally { input.close(); }
                if (!isIpAddress(result)) throw new java.io.IOException("IP servisi geçerli IPv4/IPv6 adresi döndürmedi");
                final String finalResult = result;
                form.runOnUiThread(() -> GenelIPAlindi(finalResult));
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
                return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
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
            if (jsonSaveRequestCode != 0 || jsonOpenRequestCode != 0)
                throw new IllegalStateException("Önceki JSON dosya işlemi tamamlanmalı");
            if (jsonMetni == null || jsonMetni.getBytes(StandardCharsets.UTF_8).length > MAX_JSON_BYTES)
                throw new IllegalArgumentException("JSON yedeği 64 MB sınırını aşıyor veya boş");
            new JSONObject(jsonMetni);
            pendingJson = jsonMetni;
            jsonSaveRequestCode = form.registerForActivityResult(this);
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            String title = (dosyaAdi == null || dosyaAdi.trim().isEmpty()) ? "haydutlar_yedek.json" : dosyaAdi.trim();
            StringBuilder safeTitle = new StringBuilder(title.length());
            for (int i = 0; i < title.length(); i++) {
                char ch = title.charAt(i);
                safeTitle.append(ch == '/' || ch == '\\\\' || Character.isISOControl(ch) ? '_' : ch);
            }
            title = safeTitle.toString();
            if (title.length() > 120) title = title.substring(0, 120);
            intent.putExtra(Intent.EXTRA_TITLE, title);
            form.startActivityForResult(intent, jsonSaveRequestCode);
        } catch (Exception e) {
            pendingJson = "";
            jsonSaveRequestCode = 0;
            Hata("JSON yedeği hazırlanamadı: " + e.getMessage());
        }
    }

    @SimpleFunction(description = "JSON yedek dosyası seçme ekranını açar. İçerik JSONYedegiOkundu olayıyla döner.")
    public void JSONYedegiSec() {
        try {
            if (jsonSaveRequestCode != 0 || jsonOpenRequestCode != 0)
                throw new IllegalStateException("Önceki JSON dosya işlemi tamamlanmalı");
            jsonOpenRequestCode = form.registerForActivityResult(this);
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            form.startActivityForResult(intent, jsonOpenRequestCode);
        } catch (Exception e) {
            jsonOpenRequestCode = 0;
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

    private boolean isFirebaseRealtimeDatabaseHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        return (h.endsWith(".firebaseio.com") && h.length() > ".firebaseio.com".length())
            || (h.endsWith(".firebasedatabase.app") && h.length() > ".firebasedatabase.app".length());
    }

    private String firebaseProjectIdFromToken(String token) throws Exception {
        if (!token.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))
            throw new SecurityException("Firebase ID token biçimi geçersiz");
        String[] parts = token.split("\\.");
        if (parts.length != 3) throw new SecurityException("Firebase ID token biçimi geçersiz");
        byte[] payload = android.util.Base64.decode(parts[1],
            android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
        try {
            JSONObject claims = new JSONObject(new String(payload, StandardCharsets.UTF_8));
            String projectId = claims.optString("aud", "");
            String issuer = claims.optString("iss", "");
            if (!projectId.matches("[a-z0-9][a-z0-9-]{4,28}[a-z0-9]")
                || !issuer.equals("https://securetoken.google.com/" + projectId))
                throw new SecurityException("Token Firebase projesi doğrulanamadı");
            return projectId;
        } finally { Arrays.fill(payload, (byte) 0); }
    }

    private boolean firebaseHostBelongsToProject(String host, String projectId) {
        String h = host.toLowerCase(Locale.ROOT);
        String databaseName;
        if (h.endsWith(".firebaseio.com")) {
            databaseName = h.substring(0, h.length() - ".firebaseio.com".length());
        } else if (h.endsWith(".firebasedatabase.app")) {
            String prefix = h.substring(0, h.length() - ".firebasedatabase.app".length());
            int regionSeparator = prefix.indexOf('.');
            databaseName = regionSeparator < 0 ? prefix : prefix.substring(0, regionSeparator);
        } else return false;
        return databaseName.equals(projectId) || databaseName.equals(projectId + "-default-rtdb");
    }

    private void firebaseIstek(String method, String address, String body, String token) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            byte[] requestBytes = null;
            try {
                if (!"GET".equals(method) && !"PUT".equals(method))
                    throw new IllegalArgumentException("Desteklenmeyen Firebase REST yöntemi");
                if (address == null || address.length() > 2048)
                    throw new IllegalArgumentException("Firebase REST adresi eksik veya çok uzun");
                URL endpoint = new URL(address);
                String query = endpoint.getQuery();
                if (!"https".equalsIgnoreCase(endpoint.getProtocol()) || !isFirebaseRealtimeDatabaseHost(endpoint.getHost())
                    || (endpoint.getPort() != -1 && endpoint.getPort() != 443)
                    || endpoint.getUserInfo() != null || endpoint.getRef() != null
                    || endpoint.getPath() == null || !endpoint.getPath().endsWith(".json")
                    || (query != null && query.toLowerCase(Locale.ROOT).contains("auth=")))
                    throw new SecurityException("Yalnızca doğrulanmış Firebase Realtime Database HTTPS .json adresleri kullanılabilir");
                if (token != null && token.length() > 8192)
                    throw new IllegalArgumentException("Firebase kimlik belirteci uzunluk sınırını aşıyor");
                String bearer = token == null ? "" : token.trim();
                if (Uri.parse(address).getQueryParameter("auth") != null)
                    throw new SecurityException("Kimlik belirteci URL sorgusuna yazılamaz; token parametresini kullan");
                if (bearer.length() > 0 && !firebaseHostBelongsToProject(endpoint.getHost(), firebaseProjectIdFromToken(bearer)))
                    throw new SecurityException("Firebase tokenı ile veritabanı projesi eşleşmiyor");
                connection = (HttpURLConnection) endpoint.openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setInstanceFollowRedirects(false);
                connection.setUseCaches(false);
                connection.setRequestMethod(method);
                connection.setRequestProperty("Accept", "application/json");
                if (bearer.length() > 0)
                    connection.setRequestProperty("Authorization", "Bearer " + bearer);
                if ("PUT".equals(method)) {
                    if (body == null) throw new IllegalArgumentException("Firebase JSON gövdesi boş");
                    requestBytes = body.getBytes(StandardCharsets.UTF_8);
                    if (requestBytes.length > MAX_JSON_BYTES)
                        throw new IllegalArgumentException("Firebase JSON gövdesi 64 MB sınırını aşıyor");
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    connection.setFixedLengthStreamingMode(requestBytes.length);
                    OutputStream out = connection.getOutputStream();
                    try { out.write(requestBytes); out.flush(); } finally { out.close(); }
                }
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                String response;
                try { response = readAll(stream, MAX_JSON_BYTES); }
                finally { if (stream != null) stream.close(); }
                final boolean ok = code >= 200 && code < 300;
                final String result = response;
                form.runOnUiThread(() -> FirebaseYedeklemeSonucu(ok, code, result));
            } catch (Exception e) {
                final String message = e.getMessage() == null ? "Bilinmeyen hata" : e.getMessage();
                form.runOnUiThread(() -> Hata("Firebase yedekleme hatası: " + message));
            } finally {
                if (requestBytes != null) Arrays.fill(requestBytes, (byte) 0);
                if (connection != null) connection.disconnect();
            }
        }, "Haydutlar-Firebase-REST").start();
    }

    private String readAll(InputStream stream, long maxBytes) throws Exception {
        if (stream == null) return "";
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0L;
        try {
            int count;
            while ((count = stream.read(buffer)) != -1) {
                total += count;
                if (total > maxBytes) throw new java.io.IOException("Yanıt boyut sınırını aşıyor");
                output.write(buffer, 0, count);
            }
            byte[] bytes = output.toByteArray();
            try { return new String(bytes, StandardCharsets.UTF_8); }
            finally { Arrays.fill(bytes, (byte) 0); }
        } finally {
            Arrays.fill(buffer, (byte) 0);
            output.reset();
        }
    }

    private boolean isIpAddress(String value) {
        if (value == null || value.length() == 0 || value.length() > 45) return false;
        if (value.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) {
            String[] parts = value.split("\\.");
            for (String part : parts) {
                int n = Integer.parseInt(part);
                if (n < 0 || n > 255) return false;
            }
            return true;
        }
        if (!value.contains(":") || !value.matches("[0-9A-Fa-f:.]+")) return false;
        try { return InetAddress.getByName(value) instanceof Inet6Address; }
        catch (Exception e) { return false; }
    }

    // ---------------- ACTIVITY SONUÇLARI ----------------

    @Override
    public void resultReturned(int requestCode, int resultCode, Intent data) {
        if (requestCode == imageRequestCode) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null)
                ResimSecildi(data.getData().toString());
            else ResimSecimiIptal();
            return;
        }
        if (requestCode != jsonOpenRequestCode && requestCode != jsonSaveRequestCode) return;
        boolean save = requestCode == jsonSaveRequestCode;
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            if (save) { pendingJson = ""; jsonSaveRequestCode = 0; }
            else jsonOpenRequestCode = 0;
            JSONIslemiIptal();
            return;
        }
        Uri uri = data.getData();
        if (save) {
            final String payload = pendingJson;
            pendingJson = "";
            jsonSaveRequestCode = 0;
            try {
                new Thread(() -> {
                    try {
                        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                        try {
                            OutputStream out = context.getContentResolver().openOutputStream(uri, "wt");
                            if (out == null) throw new java.io.IOException("JSON hedef dosyası açılamadı");
                            try { out.write(bytes); out.flush(); } finally { out.close(); }
                        } finally { Arrays.fill(bytes, (byte) 0); }
                        form.runOnUiThread(() -> JSONYedegiKaydedildi(uri.toString()));
                    } catch (Exception e) {
                        final String message = e.getMessage() == null ? "Bilinmeyen hata" : e.getMessage();
                        form.runOnUiThread(() -> Hata("JSON dosyası kaydedilemedi: " + message));
                    }
                }, "Haydutlar-JSON-Kaydet").start();
            } catch (Exception e) { Hata("JSON kaydetme görevi başlatılamadı: " + e.getMessage()); }
        } else {
            jsonOpenRequestCode = 0;
            try {
                new Thread(() -> {
                    InputStream in = null;
                    try {
                        in = context.getContentResolver().openInputStream(uri);
                        String json = readAll(in, MAX_JSON_BYTES);
                        new JSONObject(json);
                        form.runOnUiThread(() -> JSONYedegiOkundu(json));
                    } catch (Exception e) {
                        final String message = e.getMessage() == null ? "Bilinmeyen hata" : e.getMessage();
                        form.runOnUiThread(() -> Hata("JSON dosyası okunamadı veya geçersiz: " + message));
                    } finally { if (in != null) try { in.close(); } catch (Exception ignored) {} }
                }, "Haydutlar-JSON-Oku").start();
            } catch (Exception e) { Hata("JSON okuma görevi başlatılamadı: " + e.getMessage()); }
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
