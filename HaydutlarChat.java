package com.haydutlar.chat;

import android.app.*;
import android.content.*;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Build;

import com.google.appinventor.components.annotations.*;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.ActivityResultListener;
import com.google.appinventor.components.runtime.AndroidNonvisibleComponent;
import com.google.appinventor.components.runtime.ComponentContainer;
import com.google.appinventor.components.runtime.EventDispatcher;
import com.google.appinventor.components.runtime.PermissionResultHandler;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

@DesignerComponent(version = 1, description = "HAYDUTLAR CHAT SOHBET SISTEMLERI",
    category = ComponentCategory.EXTENSION, nonVisible = true, iconName = "images/extension.png")
@SimpleObject(external = true)
@UsesPermissions(permissionNames = "android.permission.INTERNET, android.permission.POST_NOTIFICATIONS")
public class HaydutlarChat extends AndroidNonvisibleComponent implements ActivityResultListener {

  private final Context context;
  private final SharedPreferences kayit;
  private final SecureRandom rastgele = new SecureRandom();
  private int resimKodu;

  public HaydutlarChat(ComponentContainer container) {
    super(container.$form());
    context = container.$context();
    kayit = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    agGuncelle();
  }

  private synchronized void agGuncelle() {
    int uid = android.os.Process.myUid();
    long tx = Math.max(0, TrafficStats.getUidTxBytes(uid));
    long rx = Math.max(0, TrafficStats.getUidRxBytes(uid));
    long sonTx = kayit.getLong("sonTx", tx);
    long sonRx = kayit.getLong("sonRx", rx);
    kayit.edit()
        .putLong("giden", kayit.getLong("giden", 0) + (tx >= sonTx ? tx - sonTx : tx))
        .putLong("gelen", kayit.getLong("gelen", 0) + (rx >= sonRx ? rx - sonRx : rx))
        .putLong("sonTx", tx).putLong("sonRx", rx).apply();
  }

  @SimpleFunction(description = "Gonderilen veri (bayt)")
  public long GonderilenVeri() { agGuncelle(); return kayit.getLong("giden", 0); }

  @SimpleFunction(description = "Alinan veri (bayt)")
  public long AlinanVeri() { agGuncelle(); return kayit.getLong("gelen", 0); }

  @SimpleFunction(description = "Toplam veri (bayt)")
  public long ToplamVeri() { return GonderilenVeri() + AlinanVeri(); }

  @SimpleFunction(description = "Bayti KB, MB, GB olarak yazar")
  public String VeriBicimlendir(long bayt) {
    if (bayt < 1024) return bayt + " B";
    if (bayt < 1048576) return String.format("%.1f KB", bayt / 1024.0);
    if (bayt < 1073741824) return String.format("%.1f MB", bayt / 1048576.0);
    return String.format("%.2f GB", bayt / 1073741824.0);
  }

  @SimpleFunction(description = "Ag sayacini sifirlar")
  public void AgSayaciniSifirla() {
    agGuncelle();
    kayit.edit().putLong("giden", 0).putLong("gelen", 0).apply();
  }

  @SimpleFunction(description = "Android 13+ icin bildirim izni ister")
  public void BildirimIzniIste() {
    if (Build.VERSION.SDK_INT < 33) { BildirimIzniSonucu(true); return; }
    form.askPermission("android.permission.POST_NOTIFICATIONS", new PermissionResultHandler() {
      @Override
      public void HandlePermissionResponse(String izin, boolean verildi) {
        BildirimIzniSonucu(verildi);
      }
    });
  }

  @SimpleEvent
  public void BildirimIzniSonucu(boolean verildi) {
    EventDispatcher.dispatchEvent(this, "BildirimIzniSonucu", verildi);
  }

  @SimpleFunction(description = "Bildirim gosterir; ayni numara eskisini gunceller")
  public void BildirimGoster(int numara, String baslik, String icerik) {
    NotificationManager yonetici =
        (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      yonetici.createNotificationChannel(new NotificationChannel(
          "haydutlar_mesaj", "Mesajlar", NotificationManager.IMPORTANCE_HIGH));
      b = new Notification.Builder(context, "haydutlar_mesaj");
    } else {
      b = new Notification.Builder(context);
    }
    Intent ac = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
    int bayrak = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0);
    b.setSmallIcon(context.getApplicationInfo().icon)
        .setContentTitle(baslik)
        .setContentText(icerik)
        .setStyle(new Notification.BigTextStyle().bigText(icerik))
        .setContentIntent(PendingIntent.getActivity(context, numara, ac, bayrak))
        .setAutoCancel(true);
    yonetici.notify(numara, b.build());
  }

  @SimpleFunction
  public void BildirimSil(int numara) {
    ((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(numara);
  }

  @SimpleFunction(description = "Galeriden resim secer (depolama izni gerekmez)")
  public void ResimSec() {
    if (resimKodu == 0) resimKodu = form.registerForActivityResult(this);
    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
    i.setType("image/*");
    i.addCategory(Intent.CATEGORY_OPENABLE);
    form.startActivityForResult(i, resimKodu);
  }

  @Override
  public void resultReturned(int istek, int sonuc, Intent veri) {
    if (istek != resimKodu) return;
    if (sonuc != Activity.RESULT_OK || veri == null || veri.getData() == null) {
      ResimHatasi("Resim secilmedi");
      return;
    }
    final Uri uri = veri.getData();
    new Thread(new Runnable() {
      public void run() {
        try {
          final File hedef = new File(context.getExternalFilesDir(null),
              "resim_" + System.currentTimeMillis() + ".jpg");
          InputStream giris = context.getContentResolver().openInputStream(uri);
          OutputStream cikis = new FileOutputStream(hedef);
          try { kopyala(giris, cikis); } finally { giris.close(); cikis.close(); }
          form.runOnUiThread(new Runnable() {
            public void run() { ResimSecildi(hedef.getAbsolutePath(), uri.toString()); }
          });
        } catch (final Exception e) {
          form.runOnUiThread(new Runnable() {
            public void run() { ResimHatasi(String.valueOf(e.getMessage())); }
          });
        }
      }
    }).start();
  }

  @SimpleEvent
  public void ResimSecildi(String dosyaYolu, String uri) {
    EventDispatcher.dispatchEvent(this, "ResimSecildi", dosyaYolu, uri);
  }

  @SimpleEvent
  public void ResimHatasi(String mesaj) {
    EventDispatcher.dispatchEvent(this, "ResimHatasi", mesaj);
  }

  @SimpleFunction(description = "En az ve en cok dahil rastgele tam sayi")
  public int RastgeleSayi(int enAz, int enCok) {
    long alt = Math.min(enAz, enCok), ust = Math.max(enAz, enCok);
    return (int) (alt + (long) (rastgele.nextDouble() * (ust - alt + 1)));
  }

  private File yedekDosyasi() {
    return new File(context.getExternalFilesDir(null), "mesaj_yedegi.hyd");
  }

  private Cipher sifreci(int mod, String parola, byte[] tuz, byte[] iv) throws Exception {
    byte[] anahtar = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        .generateSecret(new PBEKeySpec(parola.toCharArray(), tuz, 100000, 256)).getEncoded();
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(mod, new SecretKeySpec(anahtar, "AES"), new GCMParameterSpec(128, iv));
    return c;
  }

  @SimpleFunction(description = "Mesaj metnini (ornegin JSON) parolayla sifreleyip yedekler")
  public void MesajlariYedekle(final String mesajlar, final String parola) {
    if (parola.length() < 6) { YedekDurumu(false, "Parola en az 6 karakter olmali"); return; }
    new Thread(new Runnable() {
      public void run() {
        try {
          byte[] tuz = new byte[16], iv = new byte[12];
          rastgele.nextBytes(tuz);
          rastgele.nextBytes(iv);
          byte[] sifreli = sifreci(Cipher.ENCRYPT_MODE, parola, tuz, iv)
              .doFinal(mesajlar.getBytes("UTF-8"));
          File gecici = new File(yedekDosyasi().getPath() + ".tmp");
          OutputStream o = new FileOutputStream(gecici);
          try { o.write(tuz); o.write(iv); o.write(sifreli); } finally { o.close(); }
          if (!gecici.renameTo(yedekDosyasi())) throw new IOException("Dosya kaydedilemedi");
          durumBildir(true, "Yedekleme tamamlandi", null);
        } catch (Exception e) {
          durumBildir(false, "Yedekleme basarisiz: " + e.getMessage(), null);
        }
      }
    }).start();
  }

  @SimpleFunction(description = "Yedegi parolayla geri yukler")
  public void YedegiGeriYukle(final String parola) {
    new Thread(new Runnable() {
      public void run() {
        try {
          ByteArrayOutputStream tampon = new ByteArrayOutputStream();
          InputStream i = new FileInputStream(yedekDosyasi());
          try { kopyala(i, tampon); } finally { i.close(); }
          byte[] d = tampon.toByteArray();
          byte[] acik = sifreci(Cipher.DECRYPT_MODE, parola,
              Arrays.copyOfRange(d, 0, 16), Arrays.copyOfRange(d, 16, 28))
              .doFinal(d, 28, d.length - 28);
          durumBildir(true, "Geri yukleme tamamlandi", new String(acik, "UTF-8"));
        } catch (Exception e) {
          durumBildir(false, "Yedek yok, parola yanlis veya dosya bozuk", null);
        }
      }
    }).start();
  }

  private void durumBildir(final boolean tamam, final String mesaj, final String veri) {
    form.runOnUiThread(new Runnable() {
      public void run() {
        if (veri != null) YedekGeriYuklendi(veri);
        YedekDurumu(tamam, mesaj);
      }
    });
  }

  @SimpleEvent
  public void YedekDurumu(boolean basarili, String mesaj) {
    EventDispatcher.dispatchEvent(this, "YedekDurumu", basarili, mesaj);
  }

  @SimpleEvent
  public void YedekGeriYuklendi(String mesajlar) {
    EventDispatcher.dispatchEvent(this, "YedekGeriYuklendi", mesajlar);
  }

  @SimpleFunction(description = "Yerel IPv4 adresi")
  public String YerelIP() {
    try {
      for (NetworkInterface ag : Collections.list(NetworkInterface.getNetworkInterfaces())) {
        if (!ag.isUp() || ag.isLoopback()) continue;
        for (InetAddress a : Collections.list(ag.getInetAddresses())) {
          if (a instanceof Inet4Address) return a.getHostAddress();
        }
      }
    } catch (Exception e) {
      return "";
    }
    return "";
  }

  @SimpleFunction(description = "Genel IP adresini internetten sorar")
  public void GenelIPKontrol() {
    new Thread(new Runnable() {
      public void run() {
        String ip = "", hata = "";
        try {
          HttpURLConnection b = (HttpURLConnection) new URL("https://api.ipify.org").openConnection();
          b.setConnectTimeout(10000);
          b.setReadTimeout(10000);
          BufferedReader r = new BufferedReader(new InputStreamReader(b.getInputStream()));
          try { ip = r.readLine(); } finally { r.close(); }
        } catch (Exception e) {
          hata = String.valueOf(e.getMessage());
        }
        final String sonIp = ip, sonHata = hata;
        form.runOnUiThread(new Runnable() {
          public void run() { GenelIPSonucu(sonHata.length() == 0, sonIp, sonHata); }
        });
      }
    }).start();
  }

  @SimpleEvent
  public void GenelIPSonucu(boolean basarili, String ip, String hata) {
    EventDispatcher.dispatchEvent(this, "GenelIPSonucu", basarili, ip, hata);
  }

  private static void kopyala(InputStream giris, OutputStream cikis) throws IOException {
    byte[] b = new byte[8192];
    int n;
    while ((n = giris.read(b)) != -1) cikis.write(b, 0, n);
  }
}

