package com.haydutlar.chat;

import android.app.*;
import android.app.job.JobService;
import android.app.job.JobParameters;
import android.content.*;
import android.net.TrafficStats;
import android.net.Uri;
import android.location.*;
import android.provider.ContactsContract;
import android.provider.OpenableColumns;
import android.provider.DocumentsContract;
import android.database.Cursor;
import org.json.JSONObject;
import org.json.JSONArray;
import android.os.Build;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.webkit.URLUtil;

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
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.PrivateKey;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.spec.X509EncodedKeySpec;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.ECGenParameterSpec;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.security.keystore.KeyProtection;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.IsoDep;
import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;
import android.provider.Settings;
import android.content.res.Configuration;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.*;

@Extension(description = "Haydutlar Sohbet icin gelismis ag, NFC, Keystore, yedekleme, dosya ve sistem araclari")
@DesignerComponent(version = 6, description = "Haydutlar Sohbet icin gelismis ag, NFC, Keystore, yedekleme, dosya ve sistem araclari",
    category = ComponentCategory.EXTENSION, nonVisible = true, iconName = "images/extension.png")
@SimpleObject(external = true)
public class HaydutlarChat extends AndroidNonvisibleComponent implements ActivityResultListener {

  private final Context context;
  private final SharedPreferences kayit;
  private final SecureRandom rastgele = new SecureRandom();
  private static final long MAKS_YEDEK_GIRIS_BAYT = 128L * 1024L * 1024L;
  private static final long MAKS_YEDEK_KAYIT_BAYT = 64L * 1024L * 1024L;
  private static final long MAKS_YEDEK_TOPLAM_ACILMIS_BAYT = 128L * 1024L * 1024L;
  private int resimKodu;
  private int klasorKodu;
  private int yedekKodu;
  private int yedekIslem = 0;
  private String bekleyenYedek = "";
  private String bekleyenParola = "";
  private int indirmeKodu;
  private volatile boolean indirmeDevamEdiyor = false;
  private boolean resimSecimiDevamEdiyor = false;
  private File bekleyenIndirme;
  private String bekleyenIndirmeAdi = "";
  private final ArrayList<Uri> secilenResimler = new ArrayList<Uri>();
  private static volatile HaydutlarChat etkinBilesen;
  private KeyPair nfcEfemerAnahtar;
  private String nfcBekleyenKod = "";
  private String nfcBekleyenParmakIzi = "";
  private static final String NFC_AID_HEX = "F0010203040506";
  private static final String AUTO_BACKUP_ALIAS = "haydutlar_auto_backup_key";
  private static final String USER_AES_ALIAS = "haydutlar_user_data_key_v1";

  public HaydutlarChat(ComponentContainer container) {
    super(container.$form());
    context = container.$context();
    kayit = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    etkinBilesen = this;
    agGuncelle();
    if (kayit.getBoolean("agTakibiEtkin", false)) {
      agServisiniBaslat(context, kayit.getInt("agTakipAraligiMs", 60000));
      agZamanliIsiniPlanla(context);
    }
    SharedPreferences auto = context.getSharedPreferences("haydutlar_auto_backup", Context.MODE_PRIVATE);
    if (auto.getBoolean("enabled", false) && auto.getBoolean("txtCacheReady",false) && auto.contains("txtPasswordBlob")) {
      otomatikYedekIsiniPlanla(context, auto.getInt("interval", 60));
    }
  }

  private static String agBaglantiTuru(Context context) {
    try {
      android.net.ConnectivityManager cm = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
      if (Build.VERSION.SDK_INT >= 23) {
        android.net.Network n = cm.getActiveNetwork();
        android.net.NetworkCapabilities c = n == null ? null : cm.getNetworkCapabilities(n);
        if (c == null) return "bilinmiyor";
        if (c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) return "wifi";
        if (c.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)) return "mobil";
        return "diger";
      }
      android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
      if (ni == null || !ni.isConnected()) return "bilinmiyor";
      return ni.getType() == android.net.ConnectivityManager.TYPE_WIFI ? "wifi" :
          (ni.getType() == android.net.ConnectivityManager.TYPE_MOBILE ? "mobil" : "diger");
    } catch (Exception e) { return "bilinmiyor"; }
  }

  private static String agGunAnahtari() {
    return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date());
  }
  private static String agAyAnahtari() {
    return new java.text.SimpleDateFormat("yyyyMM", java.util.Locale.US).format(new java.util.Date());
  }

  private void agGuncelle() { agGuncelle(context); }

  private static synchronized void agGuncelle(Context context) {
    SharedPreferences kayit = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    int uid = android.os.Process.myUid();
    long tx = TrafficStats.getUidTxBytes(uid), rx = TrafficStats.getUidRxBytes(uid);
    if (tx < 0 || rx < 0) return;
    boolean ilkOlcum = !kayit.contains("sonTx") || !kayit.contains("sonRx");
    long sonTx = kayit.getLong("sonTx", tx), sonRx = kayit.getLong("sonRx", rx);
    // Sayaç yeniden başladıysa (ör. telefon yeniden başlatıldıysa) yeni açılıştan beri biriken değer eklenir.
    long deltaTx = ilkOlcum ? 0 : (tx >= sonTx ? tx - sonTx : tx);
    long deltaRx = ilkOlcum ? 0 : (rx >= sonRx ? rx - sonRx : rx);
    String tur = agBaglantiTuru(context);
    String gun = agGunAnahtari(), ay = agAyAnahtari();
    boolean yeniGun = !gun.equals(kayit.getString("agGun", ""));
    boolean yeniAy = !ay.equals(kayit.getString("agAy", ""));

    long gunTx = yeniGun ? 0 : kayit.getLong("gunGiden", 0);
    long gunRx = yeniGun ? 0 : kayit.getLong("gunGelen", 0);
    long gunWifiTx = yeniGun ? 0 : kayit.getLong("gunWifiGiden", 0);
    long gunWifiRx = yeniGun ? 0 : kayit.getLong("gunWifiGelen", 0);
    long gunMobilTx = yeniGun ? 0 : kayit.getLong("gunMobilGiden", 0);
    long gunMobilRx = yeniGun ? 0 : kayit.getLong("gunMobilGelen", 0);

    long ayTx = yeniAy ? 0 : kayit.getLong("ayGiden", 0);
    long ayRx = yeniAy ? 0 : kayit.getLong("ayGelen", 0);
    long ayWifiTx = yeniAy ? 0 : kayit.getLong("ayWifiGiden", 0);
    long ayWifiRx = yeniAy ? 0 : kayit.getLong("ayWifiGelen", 0);
    long ayMobilTx = yeniAy ? 0 : kayit.getLong("ayMobilGiden", 0);
    long ayMobilRx = yeniAy ? 0 : kayit.getLong("ayMobilGelen", 0);

    // Son olcum tarihi ile yeni olcum tarihi farkliysa ara donem trafigini yeni gun/aya yazma.
    // Boylece gece yarisi veya ay degisiminde eski trafigin yeni doneme eklenmesi engellenir.
    boolean ayniGun = gun.equals(kayit.getString("sonAgGun", ""));
    boolean ayniAy = ay.equals(kayit.getString("sonAgAy", ""));
    long gunDeltaTx = ayniGun ? deltaTx : 0;
    long gunDeltaRx = ayniGun ? deltaRx : 0;
    long ayDeltaTx = ayniAy ? deltaTx : 0;
    long ayDeltaRx = ayniAy ? deltaRx : 0;

    android.content.SharedPreferences.Editor e = kayit.edit()
      .putLong("giden", kayit.getLong("giden", 0) + deltaTx)
      .putLong("gelen", kayit.getLong("gelen", 0) + deltaRx)
      .putLong("sonTx", tx).putLong("sonRx", rx)
      .putString("sonOlcumTarihSaat", new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(new java.util.Date())).remove("sonOlcumZamani")
      .putString("sonBaglantiTuru", tur)
      .putString("agGun", gun).putString("agAy", ay)
      .putString("sonAgGun", gun).putString("sonAgAy", ay)
      .putLong("gunGiden", gunTx + gunDeltaTx).putLong("gunGelen", gunRx + gunDeltaRx)
      .putLong("ayGiden", ayTx + ayDeltaTx).putLong("ayGelen", ayRx + ayDeltaRx);

    if ("wifi".equals(tur)) {
      e.putLong("wifiGiden", kayit.getLong("wifiGiden", 0) + deltaTx)
       .putLong("wifiGelen", kayit.getLong("wifiGelen", 0) + deltaRx)
       .putLong("gunWifiGiden", gunWifiTx + gunDeltaTx).putLong("gunWifiGelen", gunWifiRx + gunDeltaRx)
       .putLong("ayWifiGiden", ayWifiTx + ayDeltaTx).putLong("ayWifiGelen", ayWifiRx + ayDeltaRx);
    } else if ("mobil".equals(tur)) {
      e.putLong("mobilGiden", kayit.getLong("mobilGiden", 0) + deltaTx)
       .putLong("mobilGelen", kayit.getLong("mobilGelen", 0) + deltaRx)
       .putLong("gunMobilGiden", gunMobilTx + gunDeltaTx).putLong("gunMobilGelen", gunMobilRx + gunDeltaRx)
       .putLong("ayMobilGiden", ayMobilTx + ayDeltaTx).putLong("ayMobilGelen", ayMobilRx + ayDeltaRx);
    }
    e.apply();
  }

  @SimpleFunction(description = "Ag istatistiklerini tek seferde okur ve tum baglanti, toplam, Wi-Fi, mobil, gunluk ve aylik degerleri AgIstatistikleriHazir olayinda verir.")
  public void AgIstatistikleriniOku() {
    agGuncelle();
    long giden = kayit.getLong("giden", 0);
    long gelen = kayit.getLong("gelen", 0);
    long wifiGiden = kayit.getLong("wifiGiden", 0);
    long wifiGelen = kayit.getLong("wifiGelen", 0);
    long mobilGiden = kayit.getLong("mobilGiden", 0);
    long mobilGelen = kayit.getLong("mobilGelen", 0);
    long gunGiden = kayit.getLong("gunGiden", 0);
    long gunGelen = kayit.getLong("gunGelen", 0);
    long gunWifiGiden = kayit.getLong("gunWifiGiden", 0);
    long gunWifiGelen = kayit.getLong("gunWifiGelen", 0);
    long gunMobilGiden = kayit.getLong("gunMobilGiden", 0);
    long gunMobilGelen = kayit.getLong("gunMobilGelen", 0);
    long ayGiden = kayit.getLong("ayGiden", 0);
    long ayGelen = kayit.getLong("ayGelen", 0);
    long ayWifiGiden = kayit.getLong("ayWifiGiden", 0);
    long ayWifiGelen = kayit.getLong("ayWifiGelen", 0);
    long ayMobilGiden = kayit.getLong("ayMobilGiden", 0);
    long ayMobilGelen = kayit.getLong("ayMobilGelen", 0);
    String baglanti = agBaglantiTuru(context);
    String baglantiMetni = "wifi".equals(baglanti) ? "Wi-Fi" : ("mobil".equals(baglanti) ? "Mobil veri" :
        ("diger".equals(baglanti) ? "Diger" : "Bilinmiyor"));
    AgIstatistikleriHazir(baglantiMetni,
      giden, gelen, giden + gelen, wifiGiden, wifiGelen, mobilGiden, mobilGelen,
      gunGiden, gunGelen, gunGiden + gunGelen, gunWifiGiden, gunWifiGelen, gunMobilGiden, gunMobilGelen,
      ayGiden, ayGelen, ayGiden + ayGelen, ayWifiGiden, ayWifiGelen, ayMobilGiden, ayMobilGelen,
      agOlcumBilgisi(context));
  }
  @SimpleEvent(description = "Ag istatistiklerinin tamamini verir. Bayt degerleri VeriBicimlendir bloguna baglanabilir; toplam, Wi-Fi, mobil, gunluk ve aylik gonderim/alimi tek olayda sunulur.")
  public void AgIstatistikleriHazir(String baglantiTuru,
      long toplamDonemGonderilenBayt, long toplamDonemAlinanBayt, long toplamDonemTrafikBayt,
      long wifiGonderilenBayt, long wifiAlinanBayt, long mobilGonderilenBayt, long mobilAlinanBayt,
      long gunlukGonderilenBayt, long gunlukAlinanBayt, long gunlukToplamTrafikBayt,
      long gunlukWifiGonderilenBayt, long gunlukWifiAlinanBayt,
      long gunlukMobilGonderilenBayt, long gunlukMobilAlinanBayt,
      long aylikGonderilenBayt, long aylikAlinanBayt, long aylikToplamTrafikBayt,
      long aylikWifiGonderilenBayt, long aylikWifiAlinanBayt,
      long aylikMobilGonderilenBayt, long aylikMobilAlinanBayt, String sonOlcumBilgisi) {
    EventDispatcher.dispatchEvent(this, "AgIstatistikleriHazir", baglantiTuru,
      toplamDonemGonderilenBayt, toplamDonemAlinanBayt, toplamDonemTrafikBayt,
      wifiGonderilenBayt, wifiAlinanBayt, mobilGonderilenBayt, mobilAlinanBayt,
      gunlukGonderilenBayt, gunlukAlinanBayt, gunlukToplamTrafikBayt,
      gunlukWifiGonderilenBayt, gunlukWifiAlinanBayt,
      gunlukMobilGonderilenBayt, gunlukMobilAlinanBayt,
      aylikGonderilenBayt, aylikAlinanBayt, aylikToplamTrafikBayt,
      aylikWifiGonderilenBayt, aylikWifiAlinanBayt,
      aylikMobilGonderilenBayt, aylikMobilAlinanBayt, sonOlcumBilgisi);
  }
  // Ag olcum zamani cihaz yerel tarih-saat metni olarak saklanir.
  private static Date agOlcumTarihiniCoz(String tarihSaat) {
    if (tarihSaat == null || tarihSaat.trim().length() == 0) return null;
    try {
      java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT);
      f.setLenient(false);
      return f.parse(tarihSaat.trim());
    } catch (Exception e) { return null; }
  }

  private static String agOlcumTarihSaatiniGetir(Context context) {
    SharedPreferences p = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    String kayitli = p.getString("sonOlcumTarihSaat", "");
    if (kayitli.length() > 0 && agOlcumTarihiniCoz(kayitli) != null) return kayitli;
    long eski = p.getLong("sonOlcumZamani", 0L);
    if (eski <= 0L) return "";
    String yeni = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(new Date(eski));
    p.edit().putString("sonOlcumTarihSaat", yeni).remove("sonOlcumZamani").apply();
    return yeni;
  }

  private static String agOlcumSaatiniGetir(Context context) {
    Date d = agOlcumTarihiniCoz(agOlcumTarihSaatiniGetir(context));
    return d == null ? "" : new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(d);
  }

  private static String agOlcumGecenSureyiGetir(Context context) {
    Date d = agOlcumTarihiniCoz(agOlcumTarihSaatiniGetir(context));
    if (d == null) return "Olcum bilgisi yok";
    long dakika = Math.max(0L, (System.currentTimeMillis() - d.getTime()) / 60000L);
    long saat = dakika / 60L, kalan = dakika % 60L;
    if (saat == 0L && kalan == 0L) return "1 dakikadan az";
    if (saat == 0L) return kalan + " dakika";
    return saat + " saat" + (kalan > 0L ? " " + kalan + " dakika" : "");
  }

  private static String agOlcumBilgisi(Context context) {
    String saat = agOlcumSaatiniGetir(context);
    if (saat.length() == 0) return "Henuz ag olcumu yapilmadi";
    return "Son ag olcumu: " + saat + " | Gecen sure: " + agOlcumGecenSureyiGetir(context) + " | Son islem: Ag sayaclari guncellendi";
  }

  private static void agServisiniBaslat(Context context, int aralikMs) {
    try {
      Intent i = new Intent(context, AgTakipServisi.class);
      i.setAction(AgTakipServisi.EYLEM_BASLAT);
      i.putExtra("aralikMs", Math.max(15000, Math.min(3600000, aralikMs)));
      if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i);
      else context.startService(i);
    } catch (Exception e) {
      android.util.Log.e("HaydutlarChat", "Ag takip servisi baslatilamadi", e);
    }
  }

  @SimpleFunction(description = "Ag trafigini Android on plan hizmetiyle uygulama ekrani kapaliyken takip etmeye baslar. Aralik saniyedir.")
  public void ArkaPlanAgTakibiniBaslat(int aralikSaniye) {
    int ms = Math.max(15, Math.min(3600, aralikSaniye)) * 1000;
    kayit.edit().putBoolean("agTakibiEtkin", true).putInt("agTakipAraligiMs", ms).apply();
    agGuncelle();
    agServisiniBaslat(context, ms);
    agZamanliIsiniPlanla(context);
  }

  @SimpleFunction(description = "Arka plan ag trafigi hizmetini durdurur ve otomatik yeniden baslamayi kapatir.")
  public void ArkaPlanAgTakibiniDurdur() {
    kayit.edit().putBoolean("agTakibiEtkin", false).apply();
    try { context.stopService(new Intent(context, AgTakipServisi.class));
      android.app.job.JobScheduler js = (android.app.job.JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if (js != null) js.cancel(74022);
    }
    catch (Exception e) { android.util.Log.e("HaydutlarChat", "Ag takip servisi durdurulamadi", e); }
    agGuncelle();
  }

  private static void agZamanliIsiniPlanla(Context context) {
    if (Build.VERSION.SDK_INT < 21) return;
    try {
      android.app.job.JobScheduler js = (android.app.job.JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if (js == null) return;
      android.content.ComponentName cn = new android.content.ComponentName(context, AgTakipZamanlanmisIs.class);
      android.app.job.JobInfo info = new android.app.job.JobInfo.Builder(74022, cn)
          .setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY)
          .setPersisted(true)
          .setPeriodic(15L * 60L * 1000L)
          .build();
      js.schedule(info);
    } catch (Exception e) {
      android.util.Log.e("HaydutlarChat", "Periyodik ag isi planlanamadi", e);
    }
  }

  /** Android'in zamanladigi periyodik ag sayaci isi; kesin zaman garantisi yoktur. */
  public static class AgTakipZamanlanmisIs extends android.app.job.JobService {
    @Override public boolean onStartJob(final android.app.job.JobParameters params) {
      new Thread(new Runnable() {
        @Override public void run() {
          agGuncelle(getApplicationContext());
          jobFinished(params, false);
        }
      }).start();
      return true;
    }
    @Override public boolean onStopJob(android.app.job.JobParameters params) { return true; }
  }

  /** Cihaz yeniden baslatildiginda kullanicinin etkinlestirdigi ag takibini geri acar. */
  public static class AgTakipBaslatmaAlicisi extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
      if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
      SharedPreferences p = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
      if (!p.getBoolean("agTakibiEtkin", false)) return;
      // Android 15+ cihaz acilis yayininda dataSync on plan hizmeti baslatilmasina izin vermez.
      // Bu nedenle acilista periyodik JobScheduler isi planlanir; uygulama acilinca on plan hizmeti ayri baslatilir.
      agZamanliIsiniPlanla(context);
    }
  }

  /**
   * Android hizmeti Activity yasam dongusunden bagimsiz calisir.
   * Sistem sureci sonlandirirsa START_STICKY ile uygun oldugunda yeniden olusturulur.
   */
  public static class AgTakipServisi extends Service {
    static final String EYLEM_BASLAT = "com.haydutlar.chat.AG_TAKIP_BASLAT";
    private static final int BILDIRIM_ID = 74021;
    private static final String KANAL_ID = "haydutlar_ag_takip";
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean calisiyor = false;
    private int aralikMs = 60000;
    private final Runnable olcumDongusu = new Runnable() {
      @Override public void run() {
        if (!calisiyor) return;
        agGuncelle(getApplicationContext());
        handler.postDelayed(this, aralikMs);
      }
    };

    @Override public void onCreate() {
      super.onCreate();
      bildirimKanaliOlustur();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
      SharedPreferences p = getSharedPreferences("haydutlar_chat", MODE_PRIVATE);
      if (!p.getBoolean("agTakibiEtkin", false)) {
        durdur();
        return START_NOT_STICKY;
      }
      if (intent != null) aralikMs = intent.getIntExtra("aralikMs", p.getInt("agTakipAraligiMs", 60000));
      else aralikMs = p.getInt("agTakipAraligiMs", 60000);
      aralikMs = Math.max(15000, Math.min(3600000, aralikMs));
      p.edit().putInt("agTakipAraligiMs", aralikMs).apply();
      if (Build.VERSION.SDK_INT >= 34) {
        startForeground(BILDIRIM_ID, takipBildirimi(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
      } else {
        startForeground(BILDIRIM_ID, takipBildirimi());
      }
      calisiyor = true;
      handler.removeCallbacks(olcumDongusu);
      agGuncelle(getApplicationContext());
      handler.postDelayed(olcumDongusu, aralikMs);
      return START_STICKY;
    }

    private void bildirimKanaliOlustur() {
      if (Build.VERSION.SDK_INT >= 26) {
        NotificationManager nm = (NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(KANAL_ID) == null) {
          NotificationChannel ch = new NotificationChannel(KANAL_ID, "Haydutlar Sohbet arka plan hizmeti", NotificationManager.IMPORTANCE_LOW);
          ch.setDescription("Ag trafigi sayacinin arka planda calismasi icin surekli bildirim.");
          ch.setShowBadge(false);
          nm.createNotificationChannel(ch);
        }
      }
    }

    private Notification takipBildirimi() {
      Notification.Builder b = Build.VERSION.SDK_INT >= 26
          ? new Notification.Builder(this, KANAL_ID) : new Notification.Builder(this);
      Intent ac = getPackageManager().getLaunchIntentForPackage(getPackageName());
      if (ac != null) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        b.setContentIntent(PendingIntent.getActivity(this, BILDIRIM_ID, ac, flags));
      }
      int icon = getApplicationInfo().icon;
      if (icon == 0) icon = android.R.drawable.stat_notify_sync_noanim;
      return b.setSmallIcon(icon).setContentTitle("Haydutlar Sohbet")
          .setContentText("Arka plan ag trafigi takibi etkin")
          .setOngoing(true).setCategory(Notification.CATEGORY_SERVICE)
          .setOnlyAlertOnce(true).build();
    }

    private void durdur() {
      calisiyor = false;
      handler.removeCallbacks(olcumDongusu);
      stopForeground(true);
      stopSelf();
    }

    @Override public void onTaskRemoved(Intent rootIntent) {
      // Gorev son uygulamalar ekranindan kaldirilsa bile hizmeti bilerek durdurmuyoruz.
      super.onTaskRemoved(rootIntent);
    }

    @Override public void onTimeout(int startId, int fgsType) {
      // Android 15+ dataSync hizmet suresi dolunca hizmeti kontrollu kapat.
      durdur();
    }

    @Override public void onDestroy() {
      calisiyor = false;
      handler.removeCallbacks(olcumDongusu);
      super.onDestroy();
    }

    @Override public android.os.IBinder onBind(Intent intent) { return null; }
  }

  // SADE DURUM-ZAMAN BLOKLARI. Tum cikislar dogrudan normal metindir.
  // Saat girisleri cihaz saat diliminde HH:mm veya HH:mm:ss bicimindedir.
  private Date durumSaatiniTariheCevir(String saat, Calendar gun) throws Exception {
    if (saat == null || !saat.trim().matches("(?:[01]?[0-9]|2[0-3]):[0-5][0-9](?::[0-5][0-9])?")) {
      throw new IllegalArgumentException("Saat HH:mm veya HH:mm:ss biciminde olmali.");
    }
    String[] parcalar = saat.trim().split(":");
    int saatDegeri = Integer.parseInt(parcalar[0]);
    int dakika = Integer.parseInt(parcalar[1]);
    int saniye = parcalar.length == 3 ? Integer.parseInt(parcalar[2]) : 0;
    Calendar sonuc = (Calendar) gun.clone();
    sonuc.set(Calendar.HOUR_OF_DAY, saatDegeri);
    sonuc.set(Calendar.MINUTE, dakika);
    sonuc.set(Calendar.SECOND, saniye);
    sonuc.set(Calendar.MILLISECOND, 0);
    return sonuc.getTime();
  }

  // Gunleri toplam saate cevirir: 24 saat "1 gun" yerine "24 saat" olarak yazilir.
  private String sureyiMetneCevir(long sureMs) {
    long toplamSaniye = Math.max(0L, sureMs / 1000L);
    long toplamSaat = toplamSaniye / 3600L;
    long dakika = (toplamSaniye % 3600L) / 60L;
    long saniye = toplamSaniye % 60L;
    if (toplamSaat > 0) {
      return toplamSaat + " saat" + (dakika > 0 ? " " + dakika + " dakika" : "");
    }
    if (dakika > 0) return dakika + " dakika" + (saniye > 0 ? " " + saniye + " saniye" : "");
    return saniye + " saniye";
  }

  @SimpleFunction(description = "Verilen saatten su ana kadar gecen sureyi normal metin olarak verir. Saat HH:mm veya HH:mm:ss biciminde girilir. Gece yarisi gecisini otomatik hesaplar.")
  public String GecenSureyiHesapla(String sonSaat) {
    try {
      Calendar simdi = Calendar.getInstance();
      long simdiMs = System.currentTimeMillis();
      long baslangicMs = durumSaatiniTariheCevir(sonSaat, simdi).getTime();
      if (baslangicMs > simdiMs) {
        Calendar oncekiGun = (Calendar) simdi.clone();
        oncekiGun.add(Calendar.DAY_OF_MONTH, -1);
        baslangicMs = durumSaatiniTariheCevir(sonSaat, oncekiGun).getTime();
      }
      return sureyiMetneCevir(simdiMs - baslangicMs) + " geçti";
    } catch (Exception e) { return "Gecersiz saat"; }
  }

  @SimpleFunction(description = "Verilen saate kalan sureyi normal metin olarak verir. Saat HH:mm veya HH:mm:ss biciminde girilir. Saat gecmisse sonraki gunu hesaplar.")
  public String KalanSureyiHesapla(String hedefSaat) {
    try {
      Calendar simdi = Calendar.getInstance();
      long simdiMs = System.currentTimeMillis();
      long hedefMs = durumSaatiniTariheCevir(hedefSaat, simdi).getTime();
      if (hedefMs <= simdiMs) {
        Calendar sonrakiGun = (Calendar) simdi.clone();
        sonrakiGun.add(Calendar.DAY_OF_MONTH, 1);
        hedefMs = durumSaatiniTariheCevir(hedefSaat, sonrakiGun).getTime();
      }
      return sureyiMetneCevir(hedefMs - simdiMs) + " kaldı";
    } catch (Exception e) { return "Gecersiz saat"; }
  }

  @SimpleFunction(description = "Iki mesajin HH:mm veya HH:mm:ss saatleri arasindaki sureyi normal metin olarak verir. Ikinci saat ilk saatten kucukse gece yarisi sonrasi kabul edilir.")
  public String IkiMesajArasiSureyiHesapla(String ilkSaat, String ikinciSaat) {
    try {
      Calendar bugun = Calendar.getInstance();
      long ilkMs = durumSaatiniTariheCevir(ilkSaat, bugun).getTime();
      long ikinciMs = durumSaatiniTariheCevir(ikinciSaat, bugun).getTime();
      if (ikinciMs < ilkMs) {
        Calendar sonrakiGun = (Calendar) bugun.clone();
        sonrakiGun.add(Calendar.DAY_OF_MONTH, 1);
        ikinciMs = durumSaatiniTariheCevir(ikinciSaat, sonrakiGun).getTime();
      }
      return sureyiMetneCevir(ikinciMs - ilkMs);
    } catch (Exception e) { return "Gecersiz saat"; }
  }

  @SimpleFunction(description = "Cihazdaki guncel yerel saati HH:mm biciminde normal metin olarak verir.")
  public String SaatBilgisiniGetir() {
    try {
      return new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date());
    } catch (Exception e) { return ""; }
  }

  @SimpleFunction(description = "Bayt sayisini B, KB, MB, GB, TB, PB veya EB olarak yazar. Girise ag/veri sayaci bloklarindan birinin bayt cinsinden sayisal cikisini baglayin: AylikMobilGonderilenVeri, AylikMobilAlinanVeri, GunlukMobilGonderilenVeri, GunlukMobilAlinanVeri veya Wi-Fi sayaclari. SonAgOlcumZamani zaman damgasidir; bunu bu bloga baglamayin.")
  public String VeriBicimlendir(long bayt) {
    if (bayt < 0) return "Bilinmiyor";
    if (bayt < 1024L) return bayt + " B";
    double deger = bayt;
    String[] birimler = {"B", "KB", "MB", "GB", "TB", "PB", "EB"};
    int i = 0;
    while (deger >= 1024.0 && i < birimler.length - 1) { deger /= 1024.0; i++; }
    return String.format(java.util.Locale.US,
        deger >= 100 ? "%.0f %s" : (deger >= 10 ? "%.1f %s" : "%.2f %s"), deger, birimler[i]);
  }


  @SimpleEvent(description = "Komut blogu olarak calistirilan islemin adini, basarisini ve sonuc mesajini bildirir")
  public void IslemSonucu(String islem, boolean basarili, String mesaj) {
    EventDispatcher.dispatchEvent(this, "IslemSonucu", islem, basarili, mesaj);
  }


  private boolean bildirimIzniVarMi() {
    return Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED;
  }

  private void BildirimGoster(int numara, String baslik, String icerik) {
    if (!bildirimIzniVarMi()) return;
    NotificationManager yonetici =
        (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    if (yonetici == null) return;
    Notification.Builder b;
    if (Build.VERSION.SDK_INT >= 26) {
      if (yonetici.getNotificationChannel("haydutlar_mesaj") == null) {
        NotificationChannel kanal = new NotificationChannel(
            "haydutlar_mesaj", "Mesajlar", NotificationManager.IMPORTANCE_HIGH);
        kanal.setDescription("Haydutlar Sohbet mesaj bildirimleri");
        yonetici.createNotificationChannel(kanal);
      }
      b = new Notification.Builder(context, "haydutlar_mesaj");
    } else {
      b = new Notification.Builder(context);
    }
    Intent ac = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
    int bayrak = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    int ikon = context.getApplicationInfo().icon;
    if (ikon == 0) ikon = android.R.drawable.stat_notify_chat;
    b.setSmallIcon(ikon).setContentTitle(baslik == null ? "" : baslik)
        .setContentText(icerik == null ? "" : icerik)
        .setStyle(new Notification.BigTextStyle().bigText(icerik == null ? "" : icerik))
        .setAutoCancel(true);
    if (ac != null) b.setContentIntent(PendingIntent.getActivity(context, numara, ac, bayrak));
    yonetici.notify(numara, b.build());
  }


  @SimpleFunction(description = "Android sistem resim secicisini acarak tek resim secer")
  public void ResimSec() { resimSeciciAc(false); }

  @SimpleFunction(description = "Android sistem resim secicisinden birden fazla resim secer")
  public void CokluResimSec() { resimSeciciAc(true); }

  private void resimSeciciAc(boolean coklu) {
    if (resimSecimiDevamEdiyor) return;
    try {
      if (resimKodu == 0) resimKodu = form.registerForActivityResult(this);
      resimSecimiDevamEdiyor = true;
      Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("image/*");
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, coklu);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
      form.startActivityForResult(i, resimKodu);
    } catch (Exception e) {
      resimSecimiDevamEdiyor = false;
      android.util.Log.e("HaydutlarChat", "Resim secici acilamadi", e);
    }
  }

  @Override
  public void resultReturned(int istek, int sonuc, Intent veri) {
    if (klasorKodu != 0 && istek == klasorKodu) {
      if (sonuc != Activity.RESULT_OK || veri == null || veri.getData() == null) {
        IslemSonucu("HaydutlarKlasorunuSec",false,"Klasor secimi iptal edildi"); return;
      }
      Uri tree=veri.getData();
      try {
        int flags=veri.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        context.getContentResolver().takePersistableUriPermission(tree,flags);
        context.getSharedPreferences("haydutlar_chat_storage",Context.MODE_PRIVATE).edit().putString("rootTreeUri",tree.toString()).apply();
        haydutlarAltKlasoru(context,"Haydutlar Yedekleme","Otomatik Yedekler");
        haydutlarAltKlasoru(context,"Haydutlar Yedekleme","Manuel Yedekler");
        haydutlarAltKlasoru(context,"Haydutlar Yedekleme","Yedek Geçmişi");
        haydutlarAltKlasoru(context,"İndirilen Dosyalar","Belgeler");
        haydutlarAltKlasoru(context,"İndirilen Dosyalar","Arşivler");
        haydutlarAltKlasoru(context,"İndirilen Dosyalar","Resimler");
        haydutlarAltKlasoru(context,"İndirilen Dosyalar","Videolar");
        haydutlarAltKlasoru(context,"İndirilen Dosyalar","Diğer Dosyalar");
        haydutlarAltKlasoru(context,"Resimler");haydutlarAltKlasoru(context,"Görseller");haydutlarAltKlasoru(context,"Videolar");
        IslemSonucu("HaydutlarKlasorunuSec",true,"Haydutlar Chat klasor yapisi hazirlandi");
      } catch(Exception e){IslemSonucu("HaydutlarKlasorunuSec",false,"Klasorler olusturulamadi: "+e.getMessage());}
      return;
    }
    if (indirmeKodu != 0 && istek == indirmeKodu) {
      if (sonuc != Activity.RESULT_OK || veri == null || veri.getData() == null) {
        indirmeDevamEdiyor = false;
        File bekleyen = bekleyenIndirme;
        bekleyenIndirme = null; bekleyenIndirmeAdi = "";
        if (bekleyen != null) bekleyen.delete();
        IndirmeDurumu(false, "Kaydetme iptal edildi", ""); return;
      }
      final Uri hedef = veri.getData(); final File kaynak = bekleyenIndirme; final String ad = bekleyenIndirmeAdi;
      bekleyenIndirme = null; bekleyenIndirmeAdi = "";
      new Thread(new Runnable(){ public void run(){
        InputStream in = null; OutputStream out = null;
        try {
          if (kaynak == null || !kaynak.isFile()) throw new IOException("Gecici indirme dosyasi bulunamadi");
          in = new FileInputStream(kaynak);
          out = context.getContentResolver().openOutputStream(hedef, "wt");
          if(out == null) throw new IOException("Hedef dosya acilamadi");
          kopyala(in,out); out.flush();
          indirmeDurumuBildir(true, "Dosya kaydedildi", ad);
        } catch(Exception e){ indirmeDurumuBildir(false, "Kaydetme hatasi: "+e.getMessage(), ad); }
        finally {
          try { if(in != null) in.close(); } catch(Exception ignored) {}
          try { if(out != null) out.close(); } catch(Exception ignored) {}
          if(kaynak != null) kaynak.delete();
          indirmeDevamEdiyor = false;
        }
      }}).start();
      return;
    }
    if (yedekKodu != 0 && istek == yedekKodu) {
      if (sonuc != Activity.RESULT_OK || veri == null || veri.getData() == null) {
        yedekIslem = 0; bekleyenYedek = ""; bekleyenParola = "";
        durumBildir(false, "Yedek dosyasi secilmedi", null); return;
      }
      final Uri hedefUri = veri.getData();
      final int islem = yedekIslem;
      final String mesaj = bekleyenYedek, parola = bekleyenParola;
      yedekIslem = 0; bekleyenYedek = ""; bekleyenParola = "";
      new Thread(new Runnable() { public void run() {
        try {
          if (islem == 1) {
            byte[] arsiv = yedekZipOlustur(mesaj);
            byte[] tuz = new byte[16], iv = new byte[12];
            rastgele.nextBytes(tuz); rastgele.nextBytes(iv);
            byte[] sifreli = sifreci(Cipher.ENCRYPT_MODE, parola, tuz, iv).doFinal(arsiv);
            OutputStream cikti = context.getContentResolver().openOutputStream(hedefUri, "wt");
            if (cikti == null) throw new IOException("Secilen konuma yazilamadi");
            try {
              cikti.write("HCHAT01".getBytes("UTF-8"));
              cikti.write(tuz); cikti.write(iv); cikti.write(sifreli); cikti.flush();
            } finally { cikti.close(); }
            durumBildir(true, "Haydutlar Chat yedegi TXT verisi ve klasor yapisiyla olusturuldu", null);
          } else if (islem == 2) {
            InputStream giris = context.getContentResolver().openInputStream(hedefUri);
            if (giris == null) throw new IOException("Yedek dosyasi okunamadi");
            ByteArrayOutputStream tampon = new ByteArrayOutputStream();
            try { kopyalaSinirli(giris, tampon, MAKS_YEDEK_GIRIS_BAYT); } finally { giris.close(); }
            byte[] d = tampon.toByteArray();
            byte[] imza = "HCHAT01".getBytes("UTF-8");
            if (d.length < 35 || !Arrays.equals(imza, Arrays.copyOfRange(d,0,7)))
              throw new IOException("Bu dosya Haydutlar Chat yedegi degil veya bozuk");
            byte[] acik = sifreci(Cipher.DECRYPT_MODE, parola,
                Arrays.copyOfRange(d,7,23), Arrays.copyOfRange(d,23,35))
                .doFinal(d,35,d.length-35);
            String metin = yedekZipOku(acik);
            durumBildir(true, "Yedek dosyasi acildi", metin);
          }
        } catch (Exception e) {
          String hata = e instanceof javax.crypto.AEADBadTagException
              ? "Parola yanlis veya yedek dosyasi bozuk."
              : "Yedekleme/geri yukleme hatasi: " + e.getMessage();
          durumBildir(false, hata, null);
        }
      }}).start();
      return;
    }
    if (istek != resimKodu) return;
    resimSecimiDevamEdiyor = false;
    if (sonuc != Activity.RESULT_OK || veri == null) { return; }
    secilenResimler.clear();
    if (veri.getClipData() != null) {
      android.content.ClipData clip = veri.getClipData();
      for (int n = 0; n < clip.getItemCount(); n++) secilenResimler.add(clip.getItemAt(n).getUri());
    } else if (veri.getData() != null) secilenResimler.add(veri.getData());
    if (secilenResimler.isEmpty()) return;
    final ArrayList<Uri> kopya = new ArrayList<Uri>(secilenResimler);
    new Thread(new Runnable() {
      public void run() {
        final ArrayList<String> yollar = new ArrayList<String>();
        final ArrayList<String> uriler = new ArrayList<String>();
        try {
          File kok = context.getExternalFilesDir(null);
          if (kok == null) throw new IOException("Uygulama dosya klasorune erisilemiyor");
          for (Uri uri : kopya) {
            String mime = context.getContentResolver().getType(uri);
            String uzanti = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (uzanti == null || uzanti.trim().length() == 0) uzanti = "img";
            if ("jpeg".equalsIgnoreCase(uzanti)) uzanti = "jpg";
            File hedef = new File(kok, "resim_" + System.currentTimeMillis() + "_" + yollar.size() + "." + uzanti);
            InputStream giris = context.getContentResolver().openInputStream(uri);
            if (giris == null) throw new IOException("Secilen resim okunamadi");
            OutputStream cikis = null;
            try {
              cikis = new FileOutputStream(hedef);
              kopyala(giris, cikis); cikis.flush();
            } finally {
              try { giris.close(); } catch (Exception ignored) {}
              try { if (cikis != null) cikis.close(); } catch (Exception ignored) {}
            }
            if(haydutlarKokUri(context)!=null){
              Uri resimKlasoru=haydutlarAltKlasoru(context,"Resimler");
              Uri ortakResim=DocumentsContract.createDocument(context.getContentResolver(),resimKlasoru,
                mime==null?"application/octet-stream":mime,hedef.getName());
              if(ortakResim==null)throw new IOException("Ortak Resimler klasorune dosya eklenemedi");
              InputStream ortakIn=context.getContentResolver().openInputStream(uri);
              OutputStream ortakOut=context.getContentResolver().openOutputStream(ortakResim,"wt");
              if(ortakIn==null||ortakOut==null)throw new IOException("Secilen resim ortak depolamaya kopyalanamadi");
              try{kopyala(ortakIn,ortakOut);ortakOut.flush();}finally{try{ortakIn.close();}catch(Exception ignored){}try{ortakOut.close();}catch(Exception ignored){}}
            }
            yollar.add(hedef.getAbsolutePath()); uriler.add(uri.toString());
          }
          final org.json.JSONArray yolJson = new org.json.JSONArray();
          final org.json.JSONArray uriJson = new org.json.JSONArray();
          for (String yol : yollar) yolJson.put(yol);
          for (String uri : uriler) uriJson.put(uri);
          form.runOnUiThread(new Runnable() {
            public void run() {
              for (int n=0; n<yollar.size(); n++) ResimSecildi(yollar.get(n), uriler.get(n));
              ResimlerSecildi(android.text.TextUtils.join("\n", yollar), android.text.TextUtils.join("\n", uriler), yollar.size());
            }
          });
          // Metadata sorgulari arka planda yapilir; secim olaylari once gonderilir.
          for (int n = 0; n < yollar.size(); n++) resimBilgisiniBildir(uriler.get(n), yollar.get(n));
        } catch (final Exception e) {
          for (String yol : yollar) try { new File(yol).delete(); } catch (Exception ignored) {}
          android.util.Log.e("HaydutlarChat", "Resim secimi tamamlanamadi", e);
        }
      }
    }).start();
  }

  @SimpleEvent(description = "Secilen resim dosya yollarini ve URI degerlerini satir satir metin olarak verir")
  public void ResimlerSecildi(String dosyaYollari, String uriListesi, int adet) {
    EventDispatcher.dispatchEvent(this, "ResimlerSecildi", dosyaYollari, uriListesi, adet);
  }

  @SimpleEvent(description = "Tek bir secilen resmin kopya dosya yolunu ve kaynak URI degerini verir")
  public void ResimSecildi(String dosyaYolu, String uri) {
    EventDispatcher.dispatchEvent(this, "ResimSecildi", dosyaYolu, uri);
  }

  private void resimBilgisiniBildir(String uriMetni, String yol) {
    long boyut = -1, tarih = 0;
    String kaynak = "Bilinmiyor";
    Uri u = Uri.parse(uriMetni);
    Cursor boyutCursor = null;
    try {
      boyutCursor = context.getContentResolver().query(
          u, new String[]{OpenableColumns.SIZE}, null, null, null);
      if (boyutCursor != null && boyutCursor.moveToFirst()) {
        int si = boyutCursor.getColumnIndex(OpenableColumns.SIZE);
        if (si >= 0 && !boyutCursor.isNull(si)) boyut = boyutCursor.getLong(si);
      }
    } catch (Exception ignored) {
    } finally {
      try { if (boyutCursor != null) boyutCursor.close(); } catch (Exception ignored) {}
    }

    Cursor tarihCursor = null;
    try {
      tarihCursor = context.getContentResolver().query(
          u, new String[]{DocumentsContract.Document.COLUMN_LAST_MODIFIED}, null, null, null);
      if (tarihCursor != null && tarihCursor.moveToFirst()) {
        int ti = tarihCursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
        if (ti >= 0 && !tarihCursor.isNull(ti)) tarih = tarihCursor.getLong(ti);
      }
    } catch (Exception ignored) {
    } finally {
      try { if (tarihCursor != null) tarihCursor.close(); } catch (Exception ignored) {}
    }

    File yerelDosya = new File(yol);
    if (boyut < 0 && yerelDosya.isFile()) boyut = yerelDosya.length();
    if (tarih == 0) {
      tarih = yerelDosya.lastModified();
      kaynak = "Kopyalama tarihi (orijinal tarih saglanmadi)";
    } else {
      kaynak = "Belge son degistirilme tarihi";
    }
    final long boyutSon = boyut;
    final String boyutMetni = boyut < 0 ? "Bilinmiyor" : VeriBicimlendir(boyut);
    final String tarihSaatSon = tarih > 0 ? new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(new Date(tarih)) : "Bilinmiyor";
    final String kaynakSon = kaynak;
    form.runOnUiThread(new Runnable() { public void run() {
      ResimBilgisi(yol, boyutSon, boyutMetni, tarihSaatSon, kaynakSon);
    }});
  }

  @SimpleEvent(description = "Secilen resmin dosya boyutunu ve belge/kopyalama tarihinden elde edilen yerel saat bilgisini HH:mm metniyle verir; cekim saati garanti edilmez")
  public void ResimBilgisi(String dosyaYolu, long boyutBayt, String boyutMetni, String tarihSaat, String tarihKaynagi) {
    EventDispatcher.dispatchEvent(this, "ResimBilgisi", dosyaYolu, boyutBayt, boyutMetni, tarihSaat, tarihKaynagi);
  }

  @SimpleFunction(description = "En az ve en cok dahil rastgele tam sayi")
  public int RastgeleSayi(int enAz, int enCok) {
    long alt = Math.min(enAz, enCok), ust = Math.max(enAz, enCok);
    long aralik = ust - alt + 1L;
    long maske = aralik - 1L;
    long rastgeleDeger = rastgele.nextLong() >>> 1;
    if ((aralik & maske) == 0L) {
      rastgeleDeger &= maske;
    } else {
      long aday = rastgeleDeger;
      while (aday + maske - (rastgeleDeger = aday % aralik) < 0L) {
        aday = rastgele.nextLong() >>> 1;
      }
    }
    return (int)(alt + rastgeleDeger);
  }

  private Cipher sifreci(int mod, String parola, byte[] tuz, byte[] iv) throws Exception {
    char[] parolaKarakterleri = parola.toCharArray();
    PBEKeySpec anahtarSpec = new PBEKeySpec(parolaKarakterleri, tuz, 150000, 256);
    byte[] anahtar = null;
    try {
      anahtar = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
          .generateSecret(anahtarSpec).getEncoded();
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(mod, new SecretKeySpec(anahtar, "AES"), new GCMParameterSpec(128, iv));
      return c;
    } finally {
      anahtarSpec.clearPassword();
      Arrays.fill(parolaKarakterleri, '\0');
      if (anahtar != null) Arrays.fill(anahtar, (byte)0);
    }
  }


  private static void zipOrtakKlasor(Context c,Uri tree,Uri klasor,String yol,ZipOutputStream zip,long[] toplam,int derinlik)throws Exception{
    if(derinlik>20)throw new IOException("Arsiv klasor derinligi sinirini asti");
    String id=DocumentsContract.getDocumentId(klasor);
    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
    Cursor cur=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
    if(cur==null)return;
    try{
      while(cur.moveToNext()){
        String childId=cur.getString(0),name=cur.getString(1),mime=cur.getString(2);
        if(name==null||name.length()==0||".".equals(name)||"..".equals(name)||name.indexOf('/')>=0||name.indexOf('\\')>=0||name.toLowerCase(Locale.ROOT).endsWith(".hcb"))continue;
        Uri child=DocumentsContract.buildDocumentUriUsingTree(tree,childId);
        String entryName=yol+name;
        if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){
          zip.putNextEntry(new ZipEntry(entryName+"/"));zip.closeEntry();
          zipOrtakKlasor(c,tree,child,entryName+"/",zip,toplam,derinlik+1);
        }else{
          InputStream in=c.getContentResolver().openInputStream(child);
          if(in==null)continue;
          zip.putNextEntry(new ZipEntry(entryName));
          long n;
          try{n=kopyalaSinirli(in,zip,MAKS_YEDEK_KAYIT_BAYT);}finally{in.close();}
          zip.closeEntry();toplam[0]+=n;
          if(toplam[0]>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)throw new IOException("Arsivdeki dosyalarin toplami 128 MB sinirini asiyor");
        }
      }
    }finally{cur.close();}
  }

  private byte[] yedekZipOlustur(String mesajlar) throws Exception {
    byte[] txt=(mesajlar==null?"":mesajlar).getBytes("UTF-8");
    if(txt.length>MAKS_YEDEK_KAYIT_BAYT)throw new IOException("Mesaj yedegi 64 MB sinirini asiyor");
    ByteArrayOutputStream tampon=new ByteArrayOutputStream();
    ZipOutputStream zip=new ZipOutputStream(tampon);
    try{
      zip.putNextEntry(new ZipEntry("Haydutlar Chat/"));zip.closeEntry();
      zip.putNextEntry(new ZipEntry("Haydutlar Chat - Mesajlar.txt"));
      zip.write(txt);zip.closeEntry();
      Uri tree=haydutlarKokUri(context);
      if(tree!=null){
        Uri root=haydutlarAltKlasoru(context);
        zipOrtakKlasor(context,tree,root,"Haydutlar Chat/",zip,new long[]{txt.length},0);
      }
    }finally{zip.close();}
    if(tampon.size()>MAKS_YEDEK_GIRIS_BAYT-35L)throw new IOException("Tam arsiv 128 MB yedek sinirini asiyor");
    return tampon.toByteArray();
  }


  private void zipArsivYolunuGeriYukle(String ad,byte[] veri)throws Exception{
    if(ad==null||!ad.startsWith("Haydutlar Chat/"))return;
    String relative=ad.substring("Haydutlar Chat/".length());
    if(relative.length()==0)return;
    boolean klasor=relative.endsWith("/");
    String temiz=klasor?relative.substring(0,relative.length()-1):relative;
    String[] parcalar=temiz.split("/");
    if(parcalar.length==0||parcalar.length>20)throw new IOException("Arsiv klasor yolu gecersiz");
    for(String p:parcalar)if(p.length()==0||".".equals(p)||"..".equals(p)||p.indexOf('\\')>=0||p.indexOf(':')>=0)
      throw new IOException("Arsivde guvensiz dosya yolu algilandi");
    String[] dizinler=klasor?parcalar:Arrays.copyOf(parcalar,parcalar.length-1);
    Uri parent=haydutlarAltKlasoru(context,dizinler);
    if(klasor)return;
    String adDosya=parcalar[parcalar.length-1];
    String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(adDosya);
    String mime=ext==null?null:android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.ROOT));
    Uri hedef=dosyaBulVeyaOlustur(context,haydutlarKokUri(context),parent,adDosya,mime==null?"application/octet-stream":mime);
    haydutlarIcerikYaz(context,hedef,veri);
  }

  private String yedekZipOku(byte[] arsiv) throws Exception {
    ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(arsiv));
    String txt = null, json = null;
    long toplamAcilan = 0;
    try {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        ByteArrayOutputStream veri = new ByteArrayOutputStream();
        toplamAcilan += kopyalaSinirli(zip, veri, MAKS_YEDEK_KAYIT_BAYT);
        if (toplamAcilan > MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)
          throw new IOException("Yedek arsivinin acilmis icerigi 128 MB sinirini asiyor");
        String ad = entry.getName();
        byte[] entryBytes=veri.toByteArray();
        if(haydutlarKokUri(context)!=null)zipArsivYolunuGeriYukle(ad,entryBytes);
        if ("Haydutlar Chat.txt".equals(ad) || "Haydutlar Chat - Mesajlar.txt".equals(ad) || ad.endsWith("/Mesajlar/Haydutlar Chat.txt")) txt = new String(entryBytes, "UTF-8");
        else if ("Haydutlar Chat.json".equals(ad)) json = new String(entryBytes, "UTF-8");
        zip.closeEntry();
      }
    } finally { zip.close(); }
    if (txt != null) return txt;
    if (json != null) return json;
    throw new IOException("ZIP icinde TXT veya JSON yedegi bulunamadi");
  }


  // ORTAK ANDROID DOSYA ALANI: kullanicinin sectigi Haydutlar Chat kok klasoru.
  private static Uri haydutlarKokUri(Context c) {
    try { String raw=c.getSharedPreferences("haydutlar_chat_storage",Context.MODE_PRIVATE).getString("rootTreeUri","");
      return raw==null||raw.length()==0?null:Uri.parse(raw);
    } catch(Exception e){return null;}
  }
  private static Uri klasorBulVeyaOlustur(Context c,Uri tree,Uri parent,String ad)throws Exception{
    ContentResolver cr=c.getContentResolver();String parentId=DocumentsContract.getDocumentId(parent);
    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parentId);Cursor cur=null;
    try{cur=cr.query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
      if(cur!=null)while(cur.moveToNext()){if(ad.equals(cur.getString(1))&&DocumentsContract.Document.MIME_TYPE_DIR.equals(cur.getString(2)))
        return DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0));}
    }finally{if(cur!=null)cur.close();}
    Uri made=DocumentsContract.createDocument(cr,parent,DocumentsContract.Document.MIME_TYPE_DIR,ad);
    if(made==null)throw new IOException("Klasor olusturulamadi: "+ad);return made;
  }
  private static Uri haydutlarAltKlasoru(Context c,String... parcalar)throws Exception{
    Uri tree=haydutlarKokUri(c);if(tree==null)throw new IOException("Haydutlar Chat ana klasoru secilmedi");
    Uri rootDoc=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
    Uri current=klasorBulVeyaOlustur(c,tree,rootDoc,"Haydutlar Chat");
    for(String p:parcalar)current=klasorBulVeyaOlustur(c,tree,current,p);return current;
  }
  private static Uri haydutlarDosyaOlustur(Context c,String klasor,String ad,String mime)throws Exception{
    Uri parent=haydutlarAltKlasoru(c,"İndirilen Dosyalar",klasor);
    Uri file=DocumentsContract.createDocument(c.getContentResolver(),parent,mime==null?"application/octet-stream":mime,ad);
    if(file==null)throw new IOException("Dosya hedefi olusturulamadi");return file;
  }
  private static Uri haydutlarYedekDosyasiOlustur(Context c,String alt,String ad,String mime)throws Exception{
    Uri parent=haydutlarAltKlasoru(c,"Haydutlar Yedekleme",alt);
    Uri file=DocumentsContract.createDocument(c.getContentResolver(),parent,mime,ad);
    if(file==null)throw new IOException("Yedek dosyasi olusturulamadi");return file;
  }

  private static Uri dosyaBulVeyaOlustur(Context c,Uri tree,Uri parent,String ad,String mime)throws Exception{
    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(parent));
    Cursor cur=null;
    try{cur=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
      if(cur!=null)while(cur.moveToNext())if(ad.equals(cur.getString(1))&&!DocumentsContract.Document.MIME_TYPE_DIR.equals(cur.getString(2)))
        return DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0));
    }finally{if(cur!=null)cur.close();}
    Uri made=DocumentsContract.createDocument(c.getContentResolver(),parent,mime,ad);
    if(made==null)throw new IOException("Dosya olusturulamadi: "+ad);return made;
  }

  private static void haydutlarIcerikYaz(Context c,Uri hedef,byte[] veri)throws Exception{
    OutputStream out=c.getContentResolver().openOutputStream(hedef,"wt");
    if(out==null)throw new IOException("Ortak depolama dosyasi acilamadi");
    try{out.write(veri);out.flush();}finally{out.close();}
  }
  private static String indirmeKategorisi(String ad,String mime){
    String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(ad==null?"":ad);ext=ext==null?"":ext.toLowerCase(Locale.ROOT);
    if(mime!=null&&mime.startsWith("image/"))return "Resimler";
    if(mime!=null&&mime.startsWith("video/"))return "Videolar";
    if("zip".equals(ext)||"rar".equals(ext)||"7z".equals(ext)||"tar".equals(ext)||"gz".equals(ext))return "Arşivler";
    if(mime!=null&&(mime.startsWith("text/")||mime.contains("pdf")||mime.contains("officedocument")||mime.contains("msword")))return "Belgeler";
    return "Diğer Dosyalar";
  }
  private void haydutlarKlasorSecicisiniAc(){
    try{if(klasorKodu==0)klasorKodu=form.registerForActivityResult(this);
      Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
      if(Build.VERSION.SDK_INT>=26){Uri onceki=haydutlarKokUri(context);if(onceki!=null)i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,onceki);}
      form.startActivityForResult(i,klasorKodu);
    }catch(Exception e){IslemSonucu("HaydutlarKlasorunuSec",false,"Klasor secici acilamadi: "+e.getMessage());}
  }
  @SimpleFunction(description="Android Dosyalar uygulamasinda Haydutlar Chat ana klasorunun olusturulacagi konumu bir kez secer. Alt klasorleri uygulama otomatik olusturur.")
  public void HaydutlarKlasorunuSec(){haydutlarKlasorSecicisiniAc();}
  @SimpleFunction(description="Secilmis Haydutlar Chat ana klasorunun kalici content URI adresini verir.")
  public String HaydutlarKlasorKonumunuGetir(){try{return haydutlarAltKlasoru(context).toString();}catch(Exception e){return "";}}
  @SimpleFunction(description="Haydutlar Chat ana klasoru secilmis mi bildirir.")
  public boolean HaydutlarKlasoruHazirMi(){try{haydutlarAltKlasoru(context);return true;}catch(Exception e){return false;}}

  @SimpleFunction(description = "Yalnizca HTTPS uzerinden guvenli baglantiyle resmi, videoyu veya dosyayi indirir; HTTP ve guvensiz yonlendirmeleri reddeder")
  public void DosyaIndir(final String adres) {
    if (indirmeDevamEdiyor) {
      IndirmeDurumu(false, "Baska bir indirme islemi devam ediyor", ""); return;
    }
    if (adres == null) {
      IndirmeDurumu(false, "HTTPS adresi gerekli; HTTP baglantilari guvenlik nedeniyle kabul edilmez", ""); return;
    }
    try {
      URL ilkAdres = new URL(adres);
      if (!"https".equalsIgnoreCase(ilkAdres.getProtocol()) || ilkAdres.getHost().length() == 0) {
        IndirmeDurumu(false, "Yalnizca gecerli HTTPS adresleri kabul edilir; HTTP baglantilari engellendi", ""); return;
      }
    } catch (Exception gecersizAdres) {
      IndirmeDurumu(false, "Gecerli HTTPS URL girilmeli", ""); return;
    }
    indirmeDevamEdiyor = true;
    new Thread(new Runnable(){ public void run(){
      HttpURLConnection c = null;
      File tmp = null;
      try {
        URL hedef = new URL(adres);
        int code = -1;
        for (int yonlendirme = 0; yonlendirme <= 5; yonlendirme++) {
          if (!"https".equalsIgnoreCase(hedef.getProtocol()) || hedef.getHost().length() == 0)
            throw new IOException("HTTPS disina yonlendirme guvenlik nedeniyle engellendi");
          c = (HttpURLConnection)hedef.openConnection();
          c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setInstanceFollowRedirects(false);
          c.setRequestProperty("User-Agent", "HaydutlarChat-Android");
          code = c.getResponseCode();
          if (code == HttpURLConnection.HTTP_MOVED_PERM || code == HttpURLConnection.HTTP_MOVED_TEMP ||
              code == HttpURLConnection.HTTP_SEE_OTHER || code == 307 || code == 308) {
            String konum = c.getHeaderField("Location");
            c.disconnect(); c = null;
            if (konum == null || konum.trim().length() == 0) throw new IOException("Yonlendirme adresi eksik");
            if (yonlendirme == 5) throw new IOException("Cok fazla HTTPS yonlendirmesi");
            hedef = new URL(hedef, konum);
            continue;
          }
          break;
        }
        if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
        String ad = URLUtil.guessFileName(hedef.toString(), c.getHeaderField("Content-Disposition"), c.getContentType());
        if (ad == null) ad = "";
        StringBuilder temizAd = new StringBuilder();
        for (int i = 0; i < ad.length(); i++) {
          char ch = ad.charAt(i);
          temizAd.append(Character.isISOControl(ch) ? '_' : ch);
        }
        ad = temizAd.toString().replace('/', '_').replace('\\', '_').replace(':', '_')
            .replace('*', '_').replace('?', '_').replace('"', '_')
            .replace('<', '_').replace('>', '_').replace('|', '_').trim();
        if (ad.length() == 0 || ".".equals(ad) || "..".equals(ad)) ad = "indirilen_dosya";
        tmp = File.createTempFile("haydut_indir_", ".tmp", context.getCacheDir());
        InputStream in = c.getInputStream();
        OutputStream out = new FileOutputStream(tmp);
        try { kopyalaSinirli(in, out, 64L * 1024L * 1024L); out.flush(); }
        finally { in.close(); out.close(); }
        final File indirilen = tmp;
        final String dosyaAdi = ad;
        form.runOnUiThread(new Runnable(){ public void run(){
          try {
            if (haydutlarKokUri(context) != null) {
              new Thread(new Runnable(){public void run(){
                InputStream in=null;OutputStream out=null;
                try{
                  String mime2=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(dosyaAdi));
                  Uri hedefUri=haydutlarDosyaOlustur(context,indirmeKategorisi(dosyaAdi,mime2),dosyaAdi,mime2);
                  in=new FileInputStream(indirilen);out=context.getContentResolver().openOutputStream(hedefUri,"wt");
                  if(out==null)throw new IOException("Dosya hedefi acilamadi");
                  kopyala(in,out);out.flush();indirmeDurumuBildir(true,"Dosya Haydutlar Chat klasorune kaydedildi",dosyaAdi);
                }catch(Exception e){indirmeDurumuBildir(false,"Haydutlar klasorune kaydetme hatasi: "+e.getMessage(),dosyaAdi);}
                finally{try{if(in!=null)in.close();}catch(Exception ignored){}try{if(out!=null)out.close();}catch(Exception ignored){}
                  if(indirilen!=null)indirilen.delete();indirmeDevamEdiyor=false;}
              }}).start();return;
            }
            if (indirmeKodu == 0) indirmeKodu = form.registerForActivityResult(HaydutlarChat.this);
            bekleyenIndirme = indirilen; bekleyenIndirmeAdi = dosyaAdi;
            String mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                android.webkit.MimeTypeMap.getFileExtensionFromUrl(dosyaAdi));
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(mime == null ? "application/octet-stream" : mime);
            i.putExtra(Intent.EXTRA_TITLE, dosyaAdi);
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            form.startActivityForResult(i, indirmeKodu);
          } catch(Exception e) {
            indirilen.delete(); bekleyenIndirme = null; bekleyenIndirmeAdi = "";
            indirmeDevamEdiyor = false;
            IndirmeDurumu(false, "Kaydetme penceresi acilamadi: " + e.getMessage(), dosyaAdi);
          }
        }});
      } catch(final Exception e) {
        if (tmp != null) tmp.delete();
        form.runOnUiThread(new Runnable(){ public void run(){
          indirmeDevamEdiyor = false;
          IndirmeDurumu(false, "Indirme hatasi: " + e.getMessage(), "");
        }});
      } finally {
        if (c != null) c.disconnect();
      }
    }}).start();
  }
  @SimpleEvent(description = "Dosya indirme ve kullanicinin sectigi konuma kaydetme sonucunu bildirir")
  public void IndirmeDurumu(boolean basarili,String mesaj,String dosyaAdi){EventDispatcher.dispatchEvent(this,"IndirmeDurumu",basarili,mesaj,dosyaAdi);}


  private void manuelYedegiOrtakKlasoreKaydet(final String mesajlar,final String parola){
    new Thread(new Runnable(){public void run(){
      try{
        byte[] arsiv=yedekZipOlustur(mesajlar),tuz=new byte[16],iv=new byte[12];
        rastgele.nextBytes(tuz);rastgele.nextBytes(iv);
        byte[] sifreli=sifreci(Cipher.ENCRYPT_MODE,parola,tuz,iv).doFinal(arsiv);
        ByteArrayOutputStream paket=new ByteArrayOutputStream();
        paket.write("HCHAT01".getBytes("UTF-8"));paket.write(tuz);paket.write(iv);paket.write(sifreli);
        String ad="Haydutlar Chat_"+new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date())+".hcb";
        Uri hedef=haydutlarYedekDosyasiOlustur(context,"Manuel Yedekler",ad,"application/octet-stream");
        haydutlarIcerikYaz(context,hedef,paket.toByteArray());
        yedekIslem=0;durumBildir(true,"Klasor yapisi ve dosyalar tek sifreli HCB arsivinde yedeklendi",null);
      }catch(Exception e){yedekIslem=0;durumBildir(false,"Manuel yedek olusturulamadi: "+e.getMessage(),null);}
    }},"Haydutlar-Manuel-Yedek").start();
  }

  @SimpleFunction(description = "Mesajlari ve Haydutlar Chat klasorundeki dosyalari tek sifreli HCB arsivinde yedekler")
  public void MesajlariYedekle(final String mesajlar, final String parola) {
    if (parola == null || parola.length() < 6) { YedekDurumu(false, "Parola en az 6 karakter olmali"); return; }
    if (yedekIslem != 0) { YedekDurumu(false, "Baska bir yedekleme islemi devam ediyor"); return; }
    try {
      bekleyenYedek = mesajlar == null ? "" : mesajlar;
      bekleyenParola = parola;
      yedekIslem = 1;
      if(haydutlarKokUri(context)!=null){manuelYedegiOrtakKlasoreKaydet(bekleyenYedek,parola);return;}
      if (yedekKodu == 0) yedekKodu = form.registerForActivityResult(this);
      Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("application/octet-stream");
      i.putExtra(Intent.EXTRA_TITLE, "Haydutlar Chat.hcb");
      i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
      form.startActivityForResult(i, yedekKodu);
    } catch (Exception e) {
      yedekIslem = 0; bekleyenYedek = ""; bekleyenParola = "";
      YedekDurumu(false, "Yedek kaydetme ekrani acilamadi: " + e.getMessage());
    }
  }

  @SimpleFunction(description = "Secilen Haydutlar Chat yedegini parola ile geri yukler")
  public void YedegiGeriYukle(final String parola) {
    if (parola == null || parola.length() < 1) { YedekDurumu(false, "Yedek parolasi girilmeli"); return; }
    if (yedekIslem != 0) { YedekDurumu(false, "Baska bir yedekleme islemi devam ediyor"); return; }
    try {
      if (yedekKodu == 0) yedekKodu = form.registerForActivityResult(this);
      bekleyenParola = parola;
      bekleyenYedek = "";
      yedekIslem = 2;
      Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("*/*");
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      form.startActivityForResult(i, yedekKodu);
    } catch (Exception e) {
      yedekIslem = 0; bekleyenYedek = ""; bekleyenParola = "";
      YedekDurumu(false, "Yedek secme ekrani acilamadi: " + e.getMessage());
    }
  }

  private void durumBildir(final boolean tamam, final String mesaj, final String veri) {
    form.runOnUiThread(new Runnable() {
      public void run() {
        if (veri != null) YedekGeriYuklendi(veri);
        YedekDurumu(tamam, mesaj);
      }
    });
  }

  @SimpleEvent(description = "Yedekleme veya geri yukleme isleminin sonucunu bildirir")
  public void YedekDurumu(boolean basarili, String mesaj) {
    EventDispatcher.dispatchEvent(this, "YedekDurumu", basarili, mesaj);
  }

  @SimpleEvent(description = "Sifre acildiktan sonra yedek icindeki mesaj verisini verir")
  public void YedekGeriYuklendi(String mesajlar) {
    EventDispatcher.dispatchEvent(this, "YedekGeriYuklendi", mesajlar);
  }

  // GELISMIS BILDIRIM YONETIMI

  private void GelismisBildirimGoster(int numara, String kanalId, String baslik, String icerik, boolean otomatikKapat) {
    if (!bildirimIzniVarMi()) return;
    NotificationManager nm = (NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
    if (nm == null) return;
    String etkinKanal = kanalId == null || kanalId.trim().length() == 0 ? "haydutlar_varsayilan" : kanalId.trim();
    if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(etkinKanal) == null) {
      NotificationChannel kanal = new NotificationChannel(etkinKanal, "Haydutlar Sohbet bildirimleri", NotificationManager.IMPORTANCE_DEFAULT);
      nm.createNotificationChannel(kanal);
    }
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, etkinKanal) : new Notification.Builder(context);
    Intent ac = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
    int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    if (ac != null) b.setContentIntent(PendingIntent.getActivity(context, numara, ac, flags));
    int ikon = context.getApplicationInfo().icon;
    if (ikon == 0) ikon = android.R.drawable.stat_notify_chat;
    String baslikGuvenli = baslik == null ? "" : baslik;
    String icerikGuvenli = icerik == null ? "" : icerik;
    b.setSmallIcon(ikon).setContentTitle(baslikGuvenli)
      .setContentText(icerikGuvenli).setStyle(new Notification.BigTextStyle().bigText(icerikGuvenli))
      .setAutoCancel(otomatikKapat).setWhen(System.currentTimeMillis()).setShowWhen(true);
    if (Build.VERSION.SDK_INT < 26) b.setDefaults(Notification.DEFAULT_ALL);
    nm.notify(numara, b.build());
  }

  private void turBildirimGoster(int numara, String tur, String baslik, String icerik, boolean kapat) {
    String kanal = "haydutlar_" + tur;
    if(Build.VERSION.SDK_INT>=26) {
      NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm == null) return;
      if(nm.getNotificationChannel(kanal)==null) {
        NotificationChannel ch=new NotificationChannel(kanal, tur.equals("sesli")?"Sesli mesajlar":tur.equals("resim")?"Resimli mesajlar":tur.equals("sistem")?"Sistem duyurulari":"Normal mesajlar", NotificationManager.IMPORTANCE_HIGH);
        ch.enableVibration(true);
        if(!tur.equals("sessiz")) ch.setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build());
        nm.createNotificationChannel(ch);
      }
    }
    GelismisBildirimGoster(numara,kanal,baslik,icerik,kapat);
  }

  // MESAJ TURU SINIFLANDIRMA: ag istegi yapmaz, yalnizca URL/dosya adi uzantisini inceler; URL sorgu parametrelerini dosya adina katmaz.
  private String mesajDosyaUzantisiniBul(String kaynak) {
    if (kaynak == null) return "";
    String deger = kaynak.trim();
    if (deger.length() == 0) return "";
    try {
      Uri uri = Uri.parse(deger);
      String yol = uri.getEncodedPath();
      if (yol != null && yol.length() > 0) {
        yol = URLDecoder.decode(yol, "UTF-8");
        while (yol.endsWith("/")) yol = yol.substring(0, yol.length() - 1);
        int son = yol.lastIndexOf('/');
        deger = son >= 0 ? yol.substring(son + 1) : yol;
      }
    } catch (Exception e) {
      int soru = deger.indexOf('?'); if (soru >= 0) deger = deger.substring(0, soru);
      int kare = deger.indexOf('#'); if (kare >= 0) deger = deger.substring(0, kare);
      int bolu = deger.lastIndexOf('/'); if (bolu >= 0) deger = deger.substring(bolu + 1);
    }
    deger = deger.trim().toLowerCase(Locale.US);
    int nokta = deger.lastIndexOf('.');
    if (nokta < 0 || nokta == deger.length() - 1) return "";
    String uzanti = deger.substring(nokta + 1);
    return uzanti.matches("[a-z0-9]{1,10}") ? uzanti : "";
  }

  private String mesajUzantisiniTureCevir(String uzanti) {
    if (uzanti.length() == 0) return "";
    if (" png jpg jpeg webp gif bmp heic heif tif tiff avif svg ".contains(" " + uzanti + " ")) return "Resim";
    if (" mp3 wav ogg oga opus m4a aac amr flac mid midi caf 3gp 3gpp ".contains(" " + uzanti + " ")) return "Ses";
    if (" mp4 m4v mov mkv webm avi wmv 3g2 ".contains(" " + uzanti + " ")) return "Video";
    if (" pdf doc docx odt rtf txt md xls xlsx ods csv ppt pptx odp ".contains(" " + uzanti + " ")) return "Belge";
    if (" zip rar 7z tar gz bz2 xz ".contains(" " + uzanti + " ")) return "Arsiv";
    if (" apk aab ".contains(" " + uzanti + " ")) return "Uygulama Dosyasi";
    return "Diger Dosya";
  }

  @SimpleFunction(description = "Mesaj turunu URL veya dosya adi uzantisina gore belirler. Resim, Ses, Video, Belge, Arsiv, Uygulama Dosyasi, Diger Dosya veya Metin dondurur. Ag istegi yapmaz.")
  public String MesajTurunuDosyaUzantisindanBelirle(String mesajMetni, String dosyaURL, String dosyaAdi) {
    String urlUzantisi = mesajDosyaUzantisiniBul(dosyaURL);
    String urlTuru = mesajUzantisiniTureCevir(urlUzantisi);
    if (urlTuru.length() > 0 && !"Diger Dosya".equals(urlTuru)) return urlTuru;
    String adUzantisi = mesajDosyaUzantisiniBul(dosyaAdi);
    String adTuru = mesajUzantisiniTureCevir(adUzantisi);
    if (adTuru.length() > 0 && !"Diger Dosya".equals(adTuru)) return adTuru;
    if ((dosyaURL != null && dosyaURL.trim().length() > 0) ||
        (dosyaAdi != null && dosyaAdi.trim().length() > 0)) return "Diger Dosya";
    if (mesajMetni != null && mesajMetni.trim().length() > 0) return "Metin";
    return "Bilinmiyor";
  }

  // REHBER: yalnizca kullanici izni ile okunur
  @SimpleFunction(description = "Rehber okuma izni ister")
  public void RehberIzniIste() {
    form.askPermission("android.permission.READ_CONTACTS", new PermissionResultHandler() {
      public void HandlePermissionResponse(String izin, boolean verildi) { RehberIzniSonucu(verildi); }
    });
  }
  @SimpleEvent(description = "Rehber okuma izninin sonucunu bildirir")
  public void RehberIzniSonucu(boolean verildi) {
    EventDispatcher.dispatchEvent(this, "RehberIzniSonucu", verildi);
  }

  @SimpleFunction(description = "Rehberdeki kisileri ad ve telefon numarasi eslesik alt listeler halinde A-Z okur")
  public void RehberiOku() {
    if (Build.VERSION.SDK_INT >= 23 && context.checkSelfPermission("android.permission.READ_CONTACTS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      RehberIzniSonucu(false);
      return;
    }
    new Thread(new Runnable() { public void run() {
      final ArrayList<String[]> satirlar = new ArrayList<String[]>();
      Cursor c = null;
      try {
        c = context.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          new String[]{ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.TYPE},
          null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");
        if (c != null) while(c.moveToNext()) {
          satirlar.add(new String[]{c.getString(0), c.getString(1)==null?"":c.getString(1), c.getString(2)==null?"":c.getString(2), String.valueOf(c.getInt(3))});
        }
        final java.text.Collator collator = java.text.Collator.getInstance(new java.util.Locale("tr", "TR"));
        Collections.sort(satirlar, new Comparator<String[]>() { public int compare(String[] a, String[] b) {
          boolean al = a[1].length()>0 && Character.isLetter(a[1].codePointAt(0));
          boolean bl = b[1].length()>0 && Character.isLetter(b[1].codePointAt(0));
          if(al!=bl) return al?-1:1; int k=collator.compare(a[1],b[1]); if(k!=0)return k; return a[0].compareTo(b[0]);
        }});
        final ArrayList<Object> rehberListesi = new ArrayList<Object>();
        for(String[] r : satirlar) {
          ArrayList<Object> kisiSatiri = new ArrayList<Object>();
          kisiSatiri.add(r[1]);
          kisiSatiri.add(r[2]);
          rehberListesi.add(com.google.appinventor.components.runtime.util.YailList.makeList(kisiSatiri));
        }
        final com.google.appinventor.components.runtime.util.YailList sonuc =
          com.google.appinventor.components.runtime.util.YailList.makeList(rehberListesi);
        form.runOnUiThread(new Runnable(){ public void run(){
          RehberListesiHazir(sonuc, satirlar.size());
        }});
      } catch(final Exception e) {
        android.util.Log.e("HaydutlarChat", "Rehber okunamadi", e);
      } finally { if(c != null) c.close(); }
    }}).start();
  }
  @SimpleEvent(description = "Rehber kayitlarini [isim, telefon] alt listeleri halinde verir; her telefon numarasi ayri satirdir ve kisiSayisi satir sayisidir")
  public void RehberListesiHazir(com.google.appinventor.components.runtime.util.YailList kisiler, int kisiSayisi) {
    EventDispatcher.dispatchEvent(this, "RehberListesiHazir", kisiler, kisiSayisi);
  }



  // WHATSAPP / TELEGRAM TARZI VARSAYILAN PROFIL GORUNUMU
  // Profil fotografi yoksa isim bas harfleri dairesel avatar icinde gosterilir.
  // Varsayilan renk harften deterministik uretilir; kullanici isterse harfe ozel renk atayabilir.
  private String ilkUnicodeHarf(String metin) {
    if (metin == null || metin.length() == 0) return "?";
    int kodNoktasi = metin.codePointAt(0);
    return new String(Character.toChars(kodNoktasi)).toUpperCase(new java.util.Locale("tr", "TR"));
  }

  private String profilHarfiniBul(String isim) {
    if (isim == null || isim.trim().length() == 0) return "?";
    return ilkUnicodeHarf(isim.trim());
  }

  private String profilBasHarfleri(String isim) {
    if (isim == null || isim.trim().length() == 0) return "?";
    String[] parcalar = isim.trim().split("\\s+");
    String ilk = ilkUnicodeHarf(parcalar[0]);
    if (parcalar.length < 2 || parcalar[parcalar.length - 1].length() == 0) return ilk;
    String son = ilkUnicodeHarf(parcalar[parcalar.length - 1]);
    return ilk + son;
  }

  private String harfRenkAnahtari(String harf) {
    return "profil_harf_renk_" + profilHarfiniBul(harf);
  }

  private int[] varsayilanProfilRenkleri() {
    return new int[] {
      0xFFE91E63, 0xFF2196F3, 0xFF4CAF50, 0xFFFF9800,
      0xFF9C27B0, 0xFF009688, 0xFFFF5722, 0xFF3F51B5,
      0xFF795548, 0xFF607D8B, 0xFF00ACC1, 0xFF8BC34A
    };
  }

  @SimpleFunction(description = "Ismin profil avatarinda gosterilecek bas harflerini verir")
  public String ProfilBasHarfiGetir(String isim) {
    return profilBasHarfleri(isim);
  }

  @SimpleFunction(description = "Ismin ilk harfine ait sabit profil rengini verir")
  public int ProfilRenginiGetir(String isim) {
    String harf = profilHarfiniBul(isim);
    String anahtar = harfRenkAnahtari(harf);
    if (kayit.contains(anahtar)) return kayit.getInt(anahtar, 0xFF9E9E9E);
    int[] renkler = varsayilanProfilRenkleri();
    int indeks = harf.codePointAt(0) % renkler.length;
    return renkler[indeks];
  }

  @SimpleFunction(description = "Bir harfin profil rengini ARGB renk degeriyle belirler")
  public void HarfRenginiAyarla(String harf, int renk) {
    if (harf == null || harf.trim().length() == 0) return;
    kayit.edit().putInt(harfRenkAnahtari(harf), renk).apply();
  }

  @SimpleFunction(description = "Bir harfin profil rengini #RRGGBB veya #AARRGGBB HEX koduyla belirler")
  public void HarfRenginiHexAyarla(String harf, String renkHex) {
    if (harf == null || harf.trim().length() == 0 || renkHex == null) return;
    try {
      String kod = renkHex.trim();
      if (!kod.startsWith("#")) kod = "#" + kod;
      String hex = kod.substring(1);
      if (!hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) return;
      long sayi = Long.parseLong(hex, 16);
      int renk = hex.length() == 6 ? (int)(0xFF000000L | sayi) : (int)sayi;
      kayit.edit().putInt(harfRenkAnahtari(harf), renk).apply();
    } catch (Exception ignored) {}
  }

  @SimpleFunction(description = "Bir harfin ozel profil rengini siler ve varsayilan renge doner")
  public void HarfRenginiSifirla(String harf) {
    if (harf == null || harf.trim().length() == 0) return;
    kayit.edit().remove(harfRenkAnahtari(harf)).apply();
  }

  @SimpleFunction(description = "WhatsApp ve Telegram tarzi dairesel profil resmi dosyasi olusturur. Resim yoksa bu dosyayi Image.Picture ozelligine verin")
  public String ProfilAvatarDosyasiOlustur(String isim, int boyut) {
    Bitmap bitmap = null;
    FileOutputStream cikti = null;
    try {
      int px = Math.max(64, Math.min(1024, boyut));
      String harfler = profilBasHarfleri(isim);
      int harfAdedi = harfler.codePointCount(0, harfler.length());
      int arkaPlan = ProfilRenginiGetir(isim);
      bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
      Canvas canvas = new Canvas(bitmap);
      Paint boya = new Paint(Paint.ANTI_ALIAS_FLAG);
      boya.setColor(arkaPlan);
      canvas.drawCircle(px / 2f, px / 2f, px / 2f, boya);
      boya.setColor(Color.WHITE);
      boya.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
      boya.setTextAlign(Paint.Align.CENTER);
      boya.setTextSize(px * (harfAdedi > 1 ? 0.36f : 0.48f));
      Paint.FontMetrics fm = boya.getFontMetrics();
      float y = (px - (fm.ascent + fm.descent)) / 2f;
      canvas.drawText(harfler, px / 2f, y, boya);

      File klasor = new File(context.getCacheDir(), "haydutlar_profil");
      if (!klasor.exists() && !klasor.mkdirs()) throw new IOException("Profil klasoru olusturulamadi");
      String ad = isim == null ? "?" : isim.trim().toLowerCase(new java.util.Locale("tr", "TR"));
      String dosyaAdi;
      try {
        byte[] ozet = java.security.MessageDigest.getInstance("SHA-256").digest(ad.getBytes("UTF-8"));
        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < 12; i++) hex.append(String.format(java.util.Locale.US, "%02x", ozet[i] & 0xff));
        dosyaAdi = hex.toString();
      } catch (Exception e) {
        dosyaAdi = Integer.toHexString(ad.hashCode());
      }
      File hedef = new File(klasor, dosyaAdi + "_" + px + ".png");
      cikti = new FileOutputStream(hedef);
      if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, cikti))
        throw new IOException("Profil resmi PNG olarak kaydedilemedi");
      cikti.flush();
      return hedef.getAbsolutePath();
    } catch (Exception e) {
      android.util.Log.e("HaydutlarChat", "Profil avatar dosyasi olusturulamadi", e);
      return "";
    } finally {
      try { if (cikti != null) cikti.close(); } catch (Exception ignored) {}
      if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
    }
  }

  @SimpleFunction(description = "Konum izni ister")
  public void KonumIzniIste() {
    if (Build.VERSION.SDK_INT >= 23) {
      form.askPermission("android.permission.ACCESS_FINE_LOCATION", new PermissionResultHandler() {
        public void HandlePermissionResponse(String izin, boolean verildi) { KonumIzniSonucu(verildi); }
      });
    } else KonumIzniSonucu(true);
  }
  @SimpleEvent(description = "Konum izninin sonucunu bildirir")
  public void KonumIzniSonucu(boolean verildi) { EventDispatcher.dispatchEvent(this, "KonumIzniSonucu", verildi); }

  @SimpleFunction(description = "Cihaz konumunu ve genel IP konumunu tek islemde sorgular; iki sonucu tek olayda bildirir")
  public void KonumuGetir() {
    final boolean izinVar = Build.VERSION.SDK_INT < 23 ||
      context.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") == android.content.pm.PackageManager.PERMISSION_GRANTED ||
      context.checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION") == android.content.pm.PackageManager.PERMISSION_GRANTED;
    if (!izinVar) KonumIzniSonucu(false);
    new Thread(new Runnable(){ public void run(){
      boolean cihazOk=false; double lat=0.0, lon=0.0;
      String adres="", cihazSehir="", cihazUlke="", cihazPosta="", cihazHata="";
      if (izinVar) try {
        LocationManager lm=(LocationManager)context.getSystemService(Context.LOCATION_SERVICE);
        Location loc=null;
        try { loc=lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER); } catch(Exception ignored) {}
        try { Location gps=lm.getLastKnownLocation(LocationManager.GPS_PROVIDER); if(gps!=null&&(loc==null||gps.getTime()>loc.getTime()))loc=gps; } catch(Exception ignored) {}
        if(loc==null) throw new Exception("Son bilinen cihaz konumu bulunamadi. Konum hizmetini acip tekrar deneyin.");
        lat=loc.getLatitude(); lon=loc.getLongitude();
        if(Build.VERSION.SDK_INT>=21&&Geocoder.isPresent()) try {
          List<Address> a=new Geocoder(context,java.util.Locale.getDefault()).getFromLocation(lat,lon,1);
          if(a!=null&&!a.isEmpty()){
            Address x=a.get(0); adres=x.getAddressLine(0)==null?"":x.getAddressLine(0);
            cihazSehir=x.getLocality();
            if(cihazSehir==null||cihazSehir.trim().length()==0)cihazSehir=x.getSubAdminArea();
            if(cihazSehir==null||cihazSehir.trim().length()==0)cihazSehir=x.getAdminArea();
            cihazUlke=x.getCountryName()==null?"":x.getCountryName();
            cihazPosta=x.getPostalCode()==null?"":x.getPostalCode();
          }
        } catch(Exception ignored) {}
        cihazOk=true;
      } catch(Exception e) { cihazHata=e.getMessage()==null?"Cihaz konumu alinamadi":e.getMessage(); android.util.Log.w("HaydutlarChat","Cihaz konumu alinamadi",e); }
      else cihazHata="Cihaz konum izni verilmedi";

      String ip="", ipUlke="", ipKod="", ipSehir="", ipBolge="", ipPosta="", ipOrg="", ipSaat="", hata1="", hata2="";
      try {
        JSONObject j=ipJsonOku("https://ipapi.co/json/");
        ip=ipDeger(j,"ip"); ipUlke=ipDeger(j,"country_name"); ipKod=ipDeger(j,"country_code");
        ipSehir=ipDeger(j,"city"); ipBolge=ipDeger(j,"region"); ipPosta=ipDeger(j,"postal");
        ipOrg=ipDeger(j,"org"); ipSaat=ipDeger(j,"timezone");
      } catch(Exception e){hata1=String.valueOf(e.getMessage());}
      if(ip.length()==0||ipUlke.length()==0||ipKod.length()==0||ipSehir.length()==0||ipBolge.length()==0||ipOrg.length()==0||ipSaat.length()==0) try {
        JSONObject j=ipJsonOku("https://ipwho.is/");
        JSONObject baglanti=j.optJSONObject("connection"), zaman=j.optJSONObject("timezone");
        if(ip.length()==0)ip=ipDeger(j,"ip"); if(ipUlke.length()==0)ipUlke=ipDeger(j,"country");
        if(ipKod.length()==0)ipKod=ipDeger(j,"country_code"); if(ipSehir.length()==0)ipSehir=ipDeger(j,"city");
        if(ipBolge.length()==0)ipBolge=ipDeger(j,"region"); if(ipPosta.length()==0)ipPosta=ipDeger(j,"postal");
        if(ipOrg.length()==0&&baglanti!=null)ipOrg=ipDeger(baglanti,"isp");
        if(ipSaat.length()==0&&zaman!=null)ipSaat=ipDeger(zaman,"id");
        if(j.has("success")&&!j.optBoolean("success",true)&&ip.length()==0)throw new Exception(ipDeger(j,"message"));
      } catch(Exception e){hata2=String.valueOf(e.getMessage());}
      boolean ipOk=ip.length()>0; String ipHata="";
      if(!ipOk)ipHata="IP konum servislerinden veri alinamadi. "+hata1+" "+hata2;
      else if(ipUlke.length()==0||ipKod.length()==0||ipSehir.length()==0||ipBolge.length()==0||ipOrg.length()==0||ipSaat.length()==0)
        ipHata="IP bulundu; bazi konum alanlari servis tarafindan saglanmadi veya gizlendi.";
      final boolean fCihazOk=cihazOk,fIpOk=ipOk; final double fLat=lat,fLon=lon;
      final String fAdres=adres,fCihazSehir=cihazSehir,fCihazUlke=cihazUlke,fCihazPosta=cihazPosta;
      final String fIp=ip,fIpUlke=ipUlke,fIpKod=ipKod,fIpSehir=ipSehir,fIpBolge=ipBolge,fIpPosta=ipPosta,
        fIpOrg=ipOrg,fIpSaat=ipSaat,fCihazHata=cihazHata,fIpHata=ipHata;
      form.runOnUiThread(new Runnable(){public void run(){
        KonumVeIPKonumSonucu(fCihazOk,fLat,fLon,fAdres,fCihazSehir,fCihazUlke,fCihazPosta,
          fIpOk,fIp,fIpUlke,fIpKod,fIpSehir,fIpBolge,fIpPosta,fIpOrg,fIpSaat,fCihazHata,fIpHata);
      }});
    }}).start();
  }

  @SimpleEvent(description = "KonumuGetir isleminin cihaz ve IP konumu sonuclarini birlikte bildirir. IP konumu genel ag cikisina gore tahminidir.")
  public void KonumVeIPKonumSonucu(boolean cihazKonumuBasarili,double enlem,double boylam,String adres,
    String cihazSehri,String cihazUlkesi,String cihazPostaKodu,boolean ipKonumuBasarili,String ip,
    String ipUlkesi,String ipUlkeKodu,String ipSehri,String ipBolgesi,String ipPostaKodu,
    String ipServisSaglayici,String ipSaatDilimi,String cihazKonumHatasi,String ipKonumHatasi) {
    EventDispatcher.dispatchEvent(this,"KonumVeIPKonumSonucu",cihazKonumuBasarili,enlem,boylam,adres,
      cihazSehri,cihazUlkesi,cihazPostaKodu,ipKonumuBasarili,ip,ipUlkesi,ipUlkeKodu,ipSehri,ipBolgesi,
      ipPostaKodu,ipServisSaglayici,ipSaatDilimi,cihazKonumHatasi,ipKonumHatasi);
  }

  private JSONObject ipJsonOku(String adres) throws Exception {
    HttpURLConnection c=null;
    try {
      c=(HttpURLConnection)new URL(adres).openConnection(); c.setRequestMethod("GET");
      c.setConnectTimeout(12000); c.setReadTimeout(12000); c.setRequestProperty("Accept","application/json");
      c.setRequestProperty("User-Agent","HaydutlarChat-Android");
      int kod=c.getResponseCode(); InputStream akis=(kod>=200&&kod<300)?c.getInputStream():c.getErrorStream();
      if(akis==null)throw new IOException("HTTP "+kod+" yaniti alindi");
      StringBuilder metin=new StringBuilder(); BufferedReader okuyucu=new BufferedReader(new InputStreamReader(akis,"UTF-8"));
      try{String satir;while((satir=okuyucu.readLine())!=null)metin.append(satir);}finally{okuyucu.close();}
      if(kod<200||kod>=300)throw new IOException("HTTP "+kod+": "+metin.toString());
      return new JSONObject(metin.toString());
    } finally {if(c!=null)c.disconnect();}
  }
  private String ipDeger(JSONObject nesne,String anahtar) {
    if(nesne==null||!nesne.has(anahtar)||nesne.isNull(anahtar))return "";
    String deger=nesne.optString(anahtar,"").trim();
    return ("null".equalsIgnoreCase(deger)||"N/A".equalsIgnoreCase(deger))?"":deger;
  }

  private void indirmeDurumuBildir(final boolean basarili, final String mesaj, final String dosyaAdi) {
    form.runOnUiThread(new Runnable() {
      public void run() { IndirmeDurumu(basarili, mesaj, dosyaAdi); }
    });
  }

  private static void kopyala(InputStream giris, OutputStream cikis) throws IOException {
    byte[] b = new byte[8192];
    int n;
    while ((n = giris.read(b)) != -1) cikis.write(b, 0, n);
  }

  private static long kopyalaSinirli(InputStream giris, OutputStream cikis, long sinir) throws IOException {
    byte[] b = new byte[8192];
    long toplam = 0;
    int n;
    while ((n = giris.read(b)) != -1) {
      toplam += n;
      if (toplam > sinir) throw new IOException("Dosya izin verilen boyut sinirini asiyor");
      cikis.write(b, 0, n);
    }
    return toplam;
  }

  // ANDROID KEYSTORE: cihazda kalan anahtarlar ve diger cihaza sifreli zarf.
  private KeyStore androidKeyStore() throws Exception {
    KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null); return ks;
  }
  private void aesAnahtariOlustur(String alias) throws Exception {
    if(alias==null || !alias.matches("[A-Za-z0-9._-]{1,80}")) throw new IllegalArgumentException("Gecersiz anahtar adi");
    KeyStore ks=androidKeyStore(); if(ks.containsAlias(alias)) return;
    KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
    g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256).setKeySize(256).setRandomizedEncryptionRequired(true).build()); g.generateKey();
  }

  private static String metinPaketiOlustur(String baslik,String... alanlar){
    StringBuilder b=new StringBuilder(baslik);
    for(String alan:alanlar)b.append('\n').append(android.util.Base64.encodeToString((alan==null?"":alan).getBytes(java.nio.charset.StandardCharsets.UTF_8),android.util.Base64.NO_WRAP));
    return b.toString();
  }
  private static String[] metinPaketiCoz(String paket,String beklenenBaslik,int alanSayisi)throws Exception{
    if(paket==null)throw new IOException("Paket bos");
    String[] satirlar=paket.split("\\n",-1);
    if(satirlar.length!=alanSayisi+1||!beklenenBaslik.equals(satirlar[0]))throw new IOException("Desteklenmeyen metin paketi");
    String[] alanlar=new String[alanSayisi];
    for(int i=0;i<alanSayisi;i++)alanlar[i]=new String(android.util.Base64.decode(satirlar[i+1],android.util.Base64.DEFAULT),java.nio.charset.StandardCharsets.UTF_8);
    return alanlar;
  }

  private String aesSifrele(String alias,String veri) throws Exception {
    aesAnahtariOlustur(alias); javax.crypto.SecretKey k=(javax.crypto.SecretKey)androidKeyStore().getKey(alias,null);
    Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,k);
    byte[] encrypted=c.doFinal((veri==null?"":veri).getBytes("UTF-8"));
    return metinPaketiOlustur("HCHAT-AES-GCM-1",android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP),
      android.util.Base64.encodeToString(encrypted,android.util.Base64.NO_WRAP));
  }
  private String aesCoz(String alias,String paket) throws Exception {
    String[] alan=metinPaketiCoz(paket,"HCHAT-AES-GCM-1",2);KeyStore ks=androidKeyStore();
    if(!ks.containsAlias(alias)) throw new SecurityException("Bu cihazda gerekli cihaz anahtari yok");
    javax.crypto.SecretKey k=(javax.crypto.SecretKey)ks.getKey(alias,null);
    Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(128,android.util.Base64.decode(alan[0],android.util.Base64.DEFAULT)));
    return new String(c.doFinal(android.util.Base64.decode(alan[1],android.util.Base64.DEFAULT)),"UTF-8");
  }
  private static String hexDizisi(byte[] b) {
    StringBuilder s=new StringBuilder(); for(byte x:b) s.append(String.format(Locale.US,"%02X",x&255)); return s.toString();
  }

  private boolean CihazSifrelemeAnahtariOlusturSonuc(){
    try{aesAnahtariOlustur(USER_AES_ALIAS);return true;}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Bu cihaz icin yerel AES-256-GCM sifreleme anahtarini hazirlar; anahtar adini kullaniciya gostermez")
  public void CihazSifrelemeAnahtariOlustur(){
    boolean sonuc=CihazSifrelemeAnahtariOlusturSonuc();
    IslemSonucu("CihazSifrelemeAnahtariOlustur",sonuc,sonuc?"Cihaz sifreleme anahtari hazir.":"Cihaz anahtari hazirlanamadi.");
  }
  @SimpleFunction(description="Metni bu cihazin sifreleme anahtariyla AES-GCM kullanarak surumlu TXT paketine donusturur")
  public String CihazAnahtariylaSifrele(String metin){
    try{return aesSifrele(USER_AES_ALIAS,metin);}catch(Exception e){return "";}
  }
  @SimpleFunction(description="TXT sifre paketini yalnizca ayni cihazdaki sifreleme anahtariyla acar")
  public String CihazAnahtariylaSifreCoz(String sifreliMetin){
    try{return aesCoz(USER_AES_ALIAS,sifreliMetin);}catch(Exception e){return "";}
  }
  @SimpleFunction(description="Bu cihazda yerel sifreleme anahtari bulunup bulunmadigini bildirir")
  public boolean CihazAnahtariVarMi(){
    try{return androidKeyStore().containsAlias(USER_AES_ALIAS);}catch(Exception e){return false;}
  }
  private boolean CihazAnahtariniSilSonuc(){
    try{KeyStore ks=androidKeyStore();if(ks.containsAlias(USER_AES_ALIAS))ks.deleteEntry(USER_AES_ALIAS);return true;}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Bu cihazin yerel sifreleme anahtarini siler; bu anahtarla sifrelenmis eski veriler artik acilamaz")
  public void CihazAnahtariniSil(){
    boolean sonuc=CihazAnahtariniSilSonuc();
    IslemSonucu("CihazAnahtariniSil",sonuc,sonuc?"Cihaz sifreleme anahtari silindi.":"Cihaz anahtari silinemedi.");
  }
  private boolean CihazRSAKimligiOlusturSonuc(String anahtarAdi) {
    try {
      if(Build.VERSION.SDK_INT<23) return false;
      KeyStore ks=androidKeyStore(); if(ks.containsAlias(anahtarAdi)) return true;
      KeyPairGenerator g=KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
      g.initialize(new KeyGenParameterSpec.Builder(anahtarAdi,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
        .setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA1)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP).build());
      g.generateKeyPair(); return true;
    } catch(Exception e) { android.util.Log.e("HaydutlarChat","RSA kimlik olusturma hatasi",e); return false; }
  }

  @SimpleFunction(description="Bu cihaz icin Android Keystore icinde RSA-2048 alici kimligi olusturur")
  public void CihazRSAKimligiOlustur(String anahtarAdi) {
    boolean sonuc = CihazRSAKimligiOlusturSonuc(anahtarAdi);
    IslemSonucu("CihazRSAKimligiOlustur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Cihaz RSA acik anahtarini Base64 olarak verir; ozel anahtar Keystore disina cikmaz")
  public String CihazAcikAnahtariniGetir(String anahtarAdi) {
    try { KeyStore ks=androidKeyStore(); if(!ks.containsAlias(anahtarAdi)) return "";
      return android.util.Base64.encodeToString(ks.getCertificate(anahtarAdi).getPublicKey().getEncoded(),android.util.Base64.NO_WRAP);
    } catch(Exception e) { return ""; }
  }
  @SimpleFunction(description="Cihaz RSA acik anahtarinin SHA-256 parmak izini verir")
  public String CihazKimlikParmakIziniGetir(String anahtarAdi) {
    try { String p=CihazAcikAnahtariniGetir(anahtarAdi); if(p.length()==0) return "";
      return hexDizisi(MessageDigest.getInstance("SHA-256").digest(android.util.Base64.decode(p,android.util.Base64.DEFAULT)));
    } catch(Exception e) { return ""; }
  }
  @SimpleFunction(description="Veriyi alici cihazin RSA acik anahtariyla AES-GCM ve RSA-OAEP hibrit sifreleme kullanarak paketler")
  public String VeriyiCihazAnahtariylaSifrele(String aliciAcikAnahtarBase64,String veri) {
    try {
      PublicKey pub=KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(android.util.Base64.decode(aliciAcikAnahtarBase64,android.util.Base64.DEFAULT)));
      KeyGenerator kg=KeyGenerator.getInstance("AES"); kg.init(256); javax.crypto.SecretKey sk=kg.generateKey();
      Cipher aes=Cipher.getInstance("AES/GCM/NoPadding"); aes.init(Cipher.ENCRYPT_MODE,sk);
      byte[] body=aes.doFinal((veri==null?"":veri).getBytes("UTF-8"));
      Cipher rsa=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
      rsa.init(Cipher.ENCRYPT_MODE,pub,new OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA1,PSource.PSpecified.DEFAULT));
      return metinPaketiOlustur("HCHAT-PEER-1",
        android.util.Base64.encodeToString(aes.getIV(),android.util.Base64.NO_WRAP),
        android.util.Base64.encodeToString(rsa.doFinal(sk.getEncoded()),android.util.Base64.NO_WRAP),
        android.util.Base64.encodeToString(body,android.util.Base64.NO_WRAP));
    } catch(Exception e) { android.util.Log.e("HaydutlarChat","Alici cihaza sifreleme hatasi",e); return ""; }
  }
  @SimpleFunction(description="Alici cihaza hazirlanan HCHAT-PEER-1 paketini bu cihazdaki RSA ozel anahtariyla acar")
  public String CihazAnahtariylaVeriyiCoz(String anahtarAdi,String paketMetni) {
    byte[] raw=null;
    try {
      String[] alan=metinPaketiCoz(paketMetni,"HCHAT-PEER-1",3);
      KeyStore ks=androidKeyStore(); if(!ks.containsAlias(anahtarAdi)) return "";
      PrivateKey priv=(PrivateKey)ks.getKey(anahtarAdi,null);
      Cipher rsa=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
      rsa.init(Cipher.DECRYPT_MODE,priv,new OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA1,PSource.PSpecified.DEFAULT));
      raw=rsa.doFinal(android.util.Base64.decode(alan[1],android.util.Base64.DEFAULT));
      Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");
      aes.init(Cipher.DECRYPT_MODE,new javax.crypto.spec.SecretKeySpec(raw,"AES"),
        new GCMParameterSpec(128,android.util.Base64.decode(alan[0],android.util.Base64.DEFAULT)));
      return new String(aes.doFinal(android.util.Base64.decode(alan[2],android.util.Base64.DEFAULT)),"UTF-8");
    } catch(Exception e) { android.util.Log.e("HaydutlarChat","Cihaz verisi acilamadi",e); return ""; }
    finally { if(raw!=null) Arrays.fill(raw,(byte)0); }
  }


  // NFC HCE: bir telefon kart emulasyonu yapar, digeri okuyucu olur.
  // NFC yalnizca anahtar anlasmasini baslatir; buyuk veri aktarimi ag uzerinden yapilmalidir.
  @SimpleFunction(description="Cihazda NFC donanimi bulunup bulunmadigini bildirir")
  public boolean NFCDestegiVarMi() { return context.getPackageManager().hasSystemFeature("android.hardware.nfc"); }

  @SimpleFunction(description="Cihazin NFC Host Card Emulation yani telefon-kart emulasyonu destegini bildirir")
  public boolean NFCHCEDestegiVarMi() { return context.getPackageManager().hasSystemFeature("android.hardware.nfc.hce"); }

  @SimpleFunction(description="NFC donanim ve ayar durumunun acik olup olmadigini bildirir")
  public boolean NFCEtkinMi() {
    try { NfcAdapter a=NfcAdapter.getDefaultAdapter(context); return a!=null && a.isEnabled(); }
    catch(Exception e) { return false; }
  }

  private boolean NFCEslesmeHazirlaSonuc() {
    try {
      KeyPairGenerator g=KeyPairGenerator.getInstance("EC"); g.initialize(new ECGenParameterSpec("secp256r1"));
      nfcEfemerAnahtar=g.generateKeyPair();
      nfcBekleyenKod=""; nfcBekleyenParmakIzi="";
      kayit.edit().remove("nfc_peer_alias").remove("nfc_peer_code").remove("nfc_peer_fingerprint").putBoolean("nfc_peer_approved",false).apply();
      return true;
    } catch(Exception e) { android.util.Log.e("HaydutlarChat","NFC anahtari hazirlanamadi",e); return false; }
  }

  @SimpleFunction(description="NFC eslesmesi icin gecici ECDH P-256 anahtar ciftini hazirlar; iki cihazda da dokunmadan once cagrilmalidir")
  public void NFCEslesmeHazirla() {
    boolean sonuc = NFCEslesmeHazirlaSonuc();
    IslemSonucu("NFCEslesmeHazirla", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  private boolean NFCOkuyucuModunuBaslatSonuc() {
    try {
      NfcAdapter a=NfcAdapter.getDefaultAdapter(context);
      if(a==null || !a.isEnabled() || !(form instanceof Activity)) return false;
      if(nfcEfemerAnahtar==null && !NFCEslesmeHazirlaSonuc()) return false;
      a.enableReaderMode((Activity)form,new NfcAdapter.ReaderCallback() {
        @Override public void onTagDiscovered(Tag tag) {
          IsoDep iso=IsoDep.get(tag);
          if(iso==null) { nfcOlay(false,"Karsi cihaz ISO-DEP/HCE desteklemiyor",""); return; }
          try {
            iso.connect(); iso.setTimeout(5000);
            byte[] selected=iso.transceive(hexByte("00A4040007F001020304050600"));
            if(selected.length<2 || selected[selected.length-2]!=(byte)0x90 || selected[selected.length-1]!=(byte)0x00)
              throw new IOException("Karsi cihaz Haydutlar NFC hizmetini sunmuyor");
            byte[] pub=nfcEfemerAnahtar.getPublic().getEncoded();
            if(pub.length>240) throw new IOException("NFC acik anahtari APDU boyutunu asti");
            byte[] cmd=new byte[5+pub.length]; cmd[0]=(byte)0x80; cmd[1]=(byte)0x10; cmd[2]=0; cmd[3]=0; cmd[4]=(byte)pub.length;
            System.arraycopy(pub,0,cmd,5,pub.length);
            byte[] response=iso.transceive(cmd);
            if(response.length<3 || response[response.length-2]!=(byte)0x90 || response[response.length-1]!=(byte)0x00)
              throw new IOException("Karsi cihaz anahtar yaniti vermedi");
            nfcOrtakAnahtariKaydet(Arrays.copyOf(response,response.length-2));
            nfcOlay(true,"Anahtar anlasmasi tamamlandi. Guvenlik kodunu iki cihazda karsilastirin.",nfcBekleyenKod);
          } catch(Exception e) { nfcOlay(false,"NFC eslesme hatasi: "+e.getMessage(),""); }
          finally { try { iso.close(); } catch(Exception ignored) {} }
        }
      },NfcAdapter.FLAG_READER_NFC_A|NfcAdapter.FLAG_READER_NFC_B|NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,null);
      return true;
    } catch(Exception e) { android.util.Log.e("HaydutlarChat","NFC okuyucu baslatilamadi",e); return false; }
  }

  @SimpleFunction(description="Bu cihazi NFC okuyucu yapar; karsi cihazda NFC acik ve NFCEslesmeHazirla cagrilmis olmalidir")
  public void NFCOkuyucuModunuBaslat() {
    boolean sonuc = NFCOkuyucuModunuBaslatSonuc();
    IslemSonucu("NFCOkuyucuModunuBaslat", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }

  @SimpleFunction(description="NFC okuyucu modunu kapatir")
  public void NFCOkuyucuModunuDurdur() {
    try { NfcAdapter a=NfcAdapter.getDefaultAdapter(context); if(a!=null && form instanceof Activity) a.disableReaderMode((Activity)form); }
    catch(Exception ignored) {}
  }

  private static byte[] hexByte(String h) {
    byte[] b=new byte[h.length()/2]; for(int i=0;i<b.length;i++) b[i]=(byte)Integer.parseInt(h.substring(i*2,i*2+2),16); return b;
  }

  private byte[] hceYerelAcikAnahtar() {
    return nfcEfemerAnahtar==null?new byte[0]:nfcEfemerAnahtar.getPublic().getEncoded();
  }

  private void hceAnahtarAl(byte[] peer) {
    try { nfcOrtakAnahtariKaydet(peer); nfcOlay(true,"Diger cihaz NFC uzerinden anahtarini paylasti. Guvenlik kodunu karsilastirin.",nfcBekleyenKod); }
    catch(Exception e) { nfcOlay(false,"NFC anahtar dogrulamasi basarisiz: "+e.getMessage(),""); }
  }

  private void nfcOrtakAnahtariKaydet(byte[] peerEncoded) throws Exception {
    if(nfcEfemerAnahtar==null) throw new IllegalStateException("NFC anahtari hazir degil");
    PublicKey peer=KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(peerEncoded));
    KeyAgreement ka=KeyAgreement.getInstance("ECDH"); ka.init(nfcEfemerAnahtar.getPrivate()); ka.doPhase(peer,true);
    byte[] secret=ka.generateSecret(); byte[] key=MessageDigest.getInstance("SHA-256").digest(secret); Arrays.fill(secret,(byte)0);
    String fp=hexDizisi(MessageDigest.getInstance("SHA-256").digest(key));
    String alias="haydutlar_nfc_"+fp.substring(0,24);
    // ECDH sirri dogrudan Android Keystore'a import edilmez; cihaz anahtariyla sarilip saklanir.
    String wrapped=aesSifrele("haydut_nfc_wrap_key",android.util.Base64.encodeToString(key,android.util.Base64.NO_WRAP));
    if(wrapped.length()==0) throw new IllegalStateException("NFC ortak anahtari korunamadi");
    int code=(java.nio.ByteBuffer.wrap(key).getInt() & 0x7fffffff)%1000000;
    nfcBekleyenKod=String.format(Locale.US,"%06d",code); nfcBekleyenParmakIzi=fp;
    kayit.edit().putString("nfc_peer_alias",alias).putString("nfc_peer_wrapped_key",wrapped).putString("nfc_peer_code",nfcBekleyenKod)
      .putString("nfc_peer_fingerprint",fp).putBoolean("nfc_peer_approved",false).apply();
    Arrays.fill(key,(byte)0);
  }

  private void nfcOlay(final boolean ok,final String mesaj,final String kod) {
    form.runOnUiThread(new Runnable(){ public void run(){ NFCEslesmeSonucu(ok,mesaj,kod); }});
  }

  @SimpleFunction(description="Iki cihazda gorunen 6 haneli guvenlik kodunu karsilastirir; yalnizca ayni kod gorunuyorsa onaylayin")
  public boolean NFCGuvenlikOnayla(String gorulenKod) {
    String expected=kayit.getString("nfc_peer_code","");
    boolean ok=expected.length()==6 && expected.equals(gorulenKod==null?"":gorulenKod.trim());
    kayit.edit().putBoolean("nfc_peer_approved",ok).apply();
    NFCGuvenlikOnaySonucu(ok,ok?"Eslesme onaylandi":"Guvenlik kodu eslesmedi; veri aktarimi engellendi");
    return ok;
  }

  @SimpleFunction(description="Onaylanmis NFC eslesmesinin SHA-256 parmak izini verir")
  public String NFCEslesmeParmakIziniGetir() {
    return kayit.getBoolean("nfc_peer_approved",false)?kayit.getString("nfc_peer_fingerprint",""):"";
  }

  private byte[] nfcOrtakAnahtariniCoz() throws Exception {
    if(!kayit.getBoolean("nfc_peer_approved",false)) throw new SecurityException("NFC eslesmesi onayli degil");
    String b64=aesCoz("haydut_nfc_wrap_key",kayit.getString("nfc_peer_wrapped_key",""));
    byte[] key=android.util.Base64.decode(b64,android.util.Base64.DEFAULT);
    if(key.length!=32) throw new SecurityException("Gecersiz NFC anahtari");
    return key;
  }
  @SimpleFunction(description="Onaylanmis NFC ECDH ortak anahtariyla AES-256-GCM sifreli paket olusturur")
  public String NFCGuvenliVeriyiSifrele(String veri) {
    byte[] key=null;try{key=nfcOrtakAnahtariniCoz();Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
      c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));
      return metinPaketiOlustur("HCHAT-NFC-GCM-1",kayit.getString("nfc_peer_fingerprint",""),
        android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP),
        android.util.Base64.encodeToString(c.doFinal((veri==null?"":veri).getBytes("UTF-8")),android.util.Base64.NO_WRAP));
    }catch(Exception e){return "";}finally{if(key!=null)Arrays.fill(key,(byte)0);}
  }
  @SimpleFunction(description="Onaylanmis NFC ECDH ortak anahtariyla gelen AES-256-GCM paketi acar")
  public String NFCGuvenliVeriyiCoz(String paketMetni) {
    byte[] key=null;try{key=nfcOrtakAnahtariniCoz();String[] alan=metinPaketiCoz(paketMetni,"HCHAT-NFC-GCM-1",3);
      if(!kayit.getString("nfc_peer_fingerprint","").equals(alan[0]))return "";
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),
        new GCMParameterSpec(128,android.util.Base64.decode(alan[1],android.util.Base64.DEFAULT)));
      return new String(c.doFinal(android.util.Base64.decode(alan[2],android.util.Base64.DEFAULT)),"UTF-8");
    }catch(Exception e){return "";}finally{if(key!=null)Arrays.fill(key,(byte)0);}
  }

  @SimpleEvent(description="NFC anahtar anlasmasi sonucunu ve iki cihazda karsilastirilacak guvenlik kodunu verir")
  public void NFCEslesmeSonucu(boolean basarili,String mesaj,String guvenlikKodu) {
    EventDispatcher.dispatchEvent(this,"NFCEslesmeSonucu",basarili,mesaj,guvenlikKodu);
  }
  @SimpleEvent(description="NFC guvenlik kodu kullanici onayinin sonucunu bildirir")
  public void NFCGuvenlikOnaySonucu(boolean basarili,String mesaj) {
    EventDispatcher.dispatchEvent(this,"NFCGuvenlikOnaySonucu",basarili,mesaj);
  }

  public static class NfcHceServisi extends HostApduService {
    private static final byte[] OK=hexByte("9000");
    private static final byte[] ERROR=hexByte("6A82");
    @Override public byte[] processCommandApdu(byte[] apdu,Bundle extras) {
      if(apdu==null) return ERROR;
      if(Arrays.equals(apdu,hexByte("00A4040007F001020304050600"))) return OK;
      if(apdu.length>=6 && apdu[0]==(byte)0x80 && apdu[1]==(byte)0x10) {
        int n=apdu[4]&255; if(n==0 || apdu.length<5+n) return ERROR;
        HaydutlarChat c=etkinBilesen; if(c==null) return ERROR;
        c.hceAnahtarAl(Arrays.copyOfRange(apdu,5,5+n));
        byte[] local=c.hceYerelAcikAnahtar(); if(local.length==0 || local.length>240) return ERROR;
        byte[] out=Arrays.copyOf(local,local.length+2); out[out.length-2]=(byte)0x90; out[out.length-1]=0; return out;
      }
      return ERROR;
    }
    @Override public void onDeactivated(int reason) {}
  }


  // PAROLA KORUMALI TASINABILIR TXT YEDEKLEME MOTORU.
  private static final String TXT_YEDEK_KASA_ALIAS = "haydutlar_txt_backup_local_v1";
  private static final int TXT_YEDEK_ITERASYON = 600000;
  private static final long TXT_YEDEK_MAKS_ACIK_BAYT = 64L*1024L*1024L;
  private static final long TXT_YEDEK_MAKS_DOSYA_BAYT = 100L*1024L*1024L;

  private static SecretKey txtYerelAnahtar(Context c)throws Exception{
    if(Build.VERSION.SDK_INT<23)throw new UnsupportedOperationException("TXT otomatik yedekleme icin Android 6.0 veya yenisi gerekir");
    KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
    if(!ks.containsAlias(TXT_YEDEK_KASA_ALIAS)){
      KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
      kg.init(new KeyGenParameterSpec.Builder(TXT_YEDEK_KASA_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
          .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
          .setRandomizedEncryptionRequired(true).build());
      kg.generateKey();
    }
    return (SecretKey)ks.getKey(TXT_YEDEK_KASA_ALIAS,null);
  }
  private static String txtYerelSifrele(Context c,String plain)throws Exception{
    Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,txtYerelAnahtar(c));
    byte[] encrypted=cp.doFinal((plain==null?"":plain).getBytes("UTF-8"));
    return android.util.Base64.encodeToString(cp.getIV(),android.util.Base64.NO_WRAP)+"\n"+
        android.util.Base64.encodeToString(encrypted,android.util.Base64.NO_WRAP);
  }
  private static String txtYerelCoz(Context c,String blob)throws Exception{
    if(blob==null)throw new SecurityException("Yerel veri bulunamadi");
    String[] p=blob.split("\\n",2);if(p.length!=2)throw new SecurityException("Yerel veri bicimi bozuk");
    Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
    cp.init(Cipher.DECRYPT_MODE,txtYerelAnahtar(c),new GCMParameterSpec(128,android.util.Base64.decode(p[0],android.util.Base64.DEFAULT)));
    return new String(cp.doFinal(android.util.Base64.decode(p[1],android.util.Base64.DEFAULT)),"UTF-8");
  }
  private boolean txtYedekParolasiniSakla(String parola){
    try{
      if(parola==null||parola.length()<12||parola.length()>256)return false;
      String blob=txtYerelSifrele(context,parola);
      context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
          .putString("txtPasswordBlob",blob).remove("lastScheduledHash").apply();
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","TXT yedek parolasi korunamadi",e);return false;}
  }
  private static String txtYedekParolasiniGetir(Context c)throws Exception{
    SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    return txtYerelCoz(c,p.getString("txtPasswordBlob",null));
  }
  private static File txtYedekOnbellekDosyasi(Context c)throws IOException{
    File dir=new File(c.getFilesDir(),"haydutlar_auto_backups");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("TXT onbellek klasoru olusturulamadi");
    return new File(dir,"son_veri.cache");
  }
  private static String txtYedekOnbellekGetir(Context c)throws Exception{
    File f=txtYedekOnbellekDosyasi(c);
    if(!f.isFile()||f.length()<28||f.length()>TXT_YEDEK_MAKS_ACIK_BAYT+28L)throw new IOException("Sifreli TXT onbellegi yok veya boyut sinirini asti");
    ByteArrayOutputStream b=new ByteArrayOutputStream();InputStream in=new FileInputStream(f);
    try{kopyalaSinirli(in,b,TXT_YEDEK_MAKS_ACIK_BAYT+28L);}finally{in.close();}
    byte[] all=b.toByteArray(),iv=Arrays.copyOfRange(all,0,12),encrypted=Arrays.copyOfRange(all,12,all.length),plain;
    try{Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.DECRYPT_MODE,txtYerelAnahtar(c),new GCMParameterSpec(128,iv));plain=cp.doFinal(encrypted);}
    finally{Arrays.fill(all,(byte)0);Arrays.fill(encrypted,(byte)0);}
    try{return new String(plain,"UTF-8");}finally{Arrays.fill(plain,(byte)0);}
  }
  private boolean txtYedekOnbellegeYaz(String veri){
    File temp=null,backup=null;byte[] plain=null,encrypted=null;
    try{
      String v=firebaseMetniniNormalizeEt(veri==null?"":veri);plain=v.getBytes("UTF-8");
      if(plain.length>TXT_YEDEK_MAKS_ACIK_BAYT)return false;
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,txtYerelAnahtar(context));
      encrypted=cp.doFinal(plain);File target=txtYedekOnbellekDosyasi(context);
      temp=new File(target.getParentFile(),target.getName()+".tmp");backup=new File(target.getParentFile(),target.getName()+".bak");
      FileOutputStream out=new FileOutputStream(temp,false);
      try{out.write(cp.getIV());out.write(encrypted);out.flush();out.getFD().sync();}finally{out.close();}
      if(backup.exists())backup.delete();
      if(target.exists()&&!target.renameTo(backup))throw new IOException("Onceki TXT onbellek guvenli sekilde yedeklenemedi");
      if(!temp.renameTo(target)){if(backup.exists())backup.renameTo(target);throw new IOException("Yeni TXT onbellek etkinlestirilemedi");}
      if(backup.exists())backup.delete();
      context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit().putBoolean("txtCacheReady",true).apply();
      return true;
    }catch(Exception e){if(temp!=null&&temp.exists())temp.delete();android.util.Log.e("HaydutlarChat","TXT yedek onbellegi korunamadi",e);return false;}
    finally{if(plain!=null)Arrays.fill(plain,(byte)0);if(encrypted!=null)Arrays.fill(encrypted,(byte)0);}
  }
  private static byte[] txtPbkdf2(String parola,byte[] salt)throws Exception{
    char[] chars=parola.toCharArray();
    PBEKeySpec spec=new PBEKeySpec(chars,salt,TXT_YEDEK_ITERASYON,256);
    try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
    finally{spec.clearPassword();Arrays.fill(chars,'\0');}
  }
  private static String txtYedekAad(long created,String saltB64,String ivB64){
    return "HAYDUTLAR-TXT-BACKUP-1\nVERSION=1\nCREATED="+created+
      "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS="+TXT_YEDEK_ITERASYON+
      "\nCIPHER=AES-256-GCM\nCOMPRESSION=GZIP\nSALT="+saltB64+"\nIV="+ivB64;
  }
  private static String txtYedekOlustur(Context c,String veri,String parola)throws Exception{
    byte[] plain=(veri==null?"":veri).getBytes("UTF-8");
    if(plain.length>TXT_YEDEK_MAKS_ACIK_BAYT)throw new IOException("Acik veri 64 MB sinirini asti");
    byte[] compressed=gzipBytes(plain),salt=new byte[16],iv=new byte[12];
    SecureRandom random=new SecureRandom();random.nextBytes(salt);random.nextBytes(iv);
    String saltB64=android.util.Base64.encodeToString(salt,android.util.Base64.NO_WRAP);
    String ivB64=android.util.Base64.encodeToString(iv,android.util.Base64.NO_WRAP);
    long created=System.currentTimeMillis();
    byte[] key=txtPbkdf2(parola,salt),encrypted;
    try{
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
      cp.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cp.updateAAD(txtYedekAad(created,saltB64,ivB64).getBytes("UTF-8"));
      encrypted=cp.doFinal(compressed);
    }finally{Arrays.fill(key,(byte)0);Arrays.fill(compressed,(byte)0);Arrays.fill(plain,(byte)0);}
    File dir=new File(c.getFilesDir(),"haydutlar_auto_backups");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("TXT yedek klasoru olusturulamadi");
    String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date(created));
    File target=new File(dir,"haydutlar_yedek_"+stamp+".txt");
    if(haydutlarKokUri(c)!=null){
      Uri ortak=haydutlarYedekDosyasiOlustur(c,"Otomatik Yedekler",target.getName(),"text/plain");
      String ortakIcerik="HAYDUTLAR-TXT-BACKUP-1\nVERSION=1\nCREATED="+created+
        "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS="+TXT_YEDEK_ITERASYON+
        "\nCIPHER=AES-256-GCM\nCOMPRESSION=GZIP\nSALT="+saltB64+"\nIV="+ivB64+
        "\nDATA="+android.util.Base64.encodeToString(encrypted,android.util.Base64.NO_WRAP)+"\n";
      haydutlarIcerikYaz(c,ortak,ortakIcerik.getBytes("UTF-8"));
    }
    File temp=new File(dir,target.getName()+".tmp");
    String body="HAYDUTLAR-TXT-BACKUP-1\nVERSION=1\nCREATED="+created+
      "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS="+TXT_YEDEK_ITERASYON+
      "\nCIPHER=AES-256-GCM\nCOMPRESSION=GZIP\nSALT="+saltB64+"\nIV="+ivB64+
      "\nDATA="+android.util.Base64.encodeToString(encrypted,android.util.Base64.NO_WRAP)+"\n";
    FileOutputStream out=new FileOutputStream(temp);
    try{out.write(body.getBytes("UTF-8"));out.flush();out.getFD().sync();}finally{out.close();Arrays.fill(encrypted,(byte)0);}
    if(!temp.renameTo(target)){if(target.exists())target.delete();if(!temp.renameTo(target)){temp.delete();throw new IOException("TXT yedek dosyasi guvenli sekilde tamamlanamadi");}}
    return target.getAbsolutePath();
  }
  private static String txtYedekCoz(Context c,String dosyaYolu,String parola)throws Exception{
    File f=new File(dosyaYolu);if(!f.isFile()||f.length()>TXT_YEDEK_MAKS_DOSYA_BAYT)throw new IOException("TXT dosyasi bulunamadi veya boyut sinirini asti");
    String raw=dosyaOkuStatik(f,TXT_YEDEK_MAKS_DOSYA_BAYT);
    String[] lines=raw.split("\\n");
    if(lines.length!=10||!"HAYDUTLAR-TXT-BACKUP-1".equals(lines[0]))throw new IOException("Desteklenmeyen TXT yedek formati");
    String version=txtAlan(lines,"VERSION="),createdS=txtAlan(lines,"CREATED="),kdf=txtAlan(lines,"KDF="),
      iterations=txtAlan(lines,"ITERATIONS="),cipherName=txtAlan(lines,"CIPHER="),compression=txtAlan(lines,"COMPRESSION="),
      saltB64=txtAlan(lines,"SALT="),ivB64=txtAlan(lines,"IV="),dataB64=txtAlan(lines,"DATA=");
    if(!"1".equals(version)||!"PBKDF2-HMAC-SHA256".equals(kdf)||!String.valueOf(TXT_YEDEK_ITERASYON).equals(iterations)||
       !"AES-256-GCM".equals(cipherName)||!"GZIP".equals(compression))throw new IOException("TXT yedek baslik bilgileri uyumsuz");
    long created=Long.parseLong(createdS);byte[] salt=android.util.Base64.decode(saltB64,android.util.Base64.DEFAULT);
    byte[] iv=android.util.Base64.decode(ivB64,android.util.Base64.DEFAULT);
    if(salt.length!=16||iv.length!=12)throw new IOException("TXT yedek salt/IV uzunlugu gecersiz");
    byte[] key=txtPbkdf2(parola,salt),compressed;
    try{
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
      cp.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cp.updateAAD(txtYedekAad(created,saltB64,ivB64).getBytes("UTF-8"));
      compressed=cp.doFinal(android.util.Base64.decode(dataB64,android.util.Base64.DEFAULT));
    }finally{Arrays.fill(key,(byte)0);}
    byte[] plain=gunzipBytes(compressed,TXT_YEDEK_MAKS_ACIK_BAYT);Arrays.fill(compressed,(byte)0);
    String result=new String(plain,"UTF-8");Arrays.fill(plain,(byte)0);return result;
  }
  private static String txtAlan(String[] lines,String prefix)throws IOException{
    for(String line:lines)if(line.startsWith(prefix))return line.substring(prefix.length()).trim();
    throw new IOException("Eksik TXT alan: "+prefix);
  }
  private static String dosyaOkuStatik(File f,long max)throws Exception{
    if(!f.isFile()||f.length()>max)throw new IOException("Dosya boyut sinirini asti");
    ByteArrayOutputStream out=new ByteArrayOutputStream();InputStream in=new FileInputStream(f);
    try{kopyalaSinirli(in,out,max);}finally{in.close();}return out.toString("UTF-8");
  }
  private static void txtGecmisiEkle(Context c,long zaman,boolean ok,String mesaj,String path){
    try{
      File dir=new File(c.getFilesDir(),"haydutlar_auto_backups");if(!dir.exists())dir.mkdirs();
      File history=new File(dir,"yedek_gecmisi.txt");ArrayList<String> lines=new ArrayList<String>();
      if(history.isFile()&&history.length()<1024L*1024L){BufferedReader br=new BufferedReader(new InputStreamReader(new FileInputStream(history),"UTF-8"));try{String line;while((line=br.readLine())!=null)lines.add(line);}finally{br.close();}}
      String safe=(mesaj==null?"":mesaj).replace("\\t"," ").replace("\\r"," ").replace("\\n"," ");
      String safePath=(path==null?"":path).replace("\\t"," ").replace("\\r"," ").replace("\\n"," ");
      lines.add(zaman+"\\t"+(ok?"BASARILI":"BASARISIZ")+"\\t"+new File(safePath).getName()+"\\t"+(safePath.length()==0?0:new File(safePath).length())+"\\t"+safe);
      while(lines.size()>100)lines.remove(0);
      FileOutputStream out=new FileOutputStream(history,false);try{for(String line:lines){out.write(line.getBytes("UTF-8"));out.write('\n');}out.flush();out.getFD().sync();}finally{out.close();}
      if(haydutlarKokUri(c)!=null){
        Uri folder=haydutlarAltKlasoru(c,"Haydutlar Yedekleme","Yedek Geçmişi");
        Uri tree=haydutlarKokUri(c);
        Uri publicHistory=dosyaBulVeyaOlustur(c,tree,folder,"yedek_gecmisi.txt","text/plain");
        haydutlarIcerikYaz(c,publicHistory,dosyaOkuStatik(history,1024L*1024L).getBytes("UTF-8"));
      }
    }catch(Exception e){android.util.Log.e("HaydutlarChat","TXT yedek gecmisi yazilamadi",e);}
  }
  private static void otomatikYedekIsiniPlanla(Context c,int dakika){
    try{
      android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(js==null)return;
      android.content.ComponentName cn=new android.content.ComponentName(c,OtomatikYedekServisi.class);
      long ms=Math.max(15,Math.min(525600,dakika))*60L*1000L;
      android.app.job.JobInfo info=new android.app.job.JobInfo.Builder(74110,cn).setPersisted(true).setPeriodic(ms).build();
      js.schedule(info);
    }catch(Exception e){android.util.Log.e("HaydutlarChat","TXT otomatik yedek planlanamadi",e);}
  }
  private boolean OtomatikYedeklemeZamanlaSonuc(String veri,int aralikDakika){
    try{
      if(haydutlarKokUri(context)==null)return false;
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(!p.contains("txtPasswordBlob"))return false;
      String v=firebaseMetniniNormalizeEt(veri==null?"":veri);if(v.getBytes("UTF-8").length>TXT_YEDEK_MAKS_ACIK_BAYT)return false;
      if(!txtYedekOnbellegeYaz(v))return false;
      String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(v.getBytes("UTF-8")));
      int interval=Math.max(15,Math.min(525600,aralikDakika));
      p.edit().putString("lastInputHash",hash).putInt("interval",interval).putBoolean("enabled",true).apply();
      otomatikYedekIsiniPlanla(context,interval);return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","TXT otomatik yedek kurulumu basarisiz",e);return false;}
  }
  @SimpleFunction(description="Otomatik TXT yedekleme icin en az 12 karakterli parola belirler. Parola cihazda Android Keystore ile korunur; olusturulan TXT dosyalari ayni parola ile baska cihazda da acilabilir.")
  public void OtomatikYedeklemeParolasiniAyarla(String parola){
    boolean sonuc=txtYedekParolasiniSakla(parola);
    IslemSonucu("OtomatikYedeklemeParolasiniAyarla",sonuc,sonuc?"Yedekleme parolasi guvenli yerel kasaya kaydedildi.":"Parola kaydedilemedi; en az 12 karakter kullanin.");
  }
  @SimpleFunction(description="Paylasilan Haydutlar Chat klasoru secildikten sonra parola korumali TXT otomatik yedek gorevini kurar. Veri uygulamanin verdigi guncel metin anlik goruntusudur; aralik dakika cinsindendir.")
  public void OtomatikYedeklemeZamanla(String veri,int aralikDakika){
    boolean sonuc=OtomatikYedeklemeZamanlaSonuc(veri,aralikDakika);
    IslemSonucu("OtomatikYedeklemeZamanla",sonuc,sonuc?"TXT otomatik yedekleme planlandi.":"Once HaydutlarKlasorunuSec bloguyla ortak klasoru secin, yedekleme parolasini ayarlayin ve veri boyutunu kontrol edin.");
  }
  private boolean OtomatikYedeklemeyiDurdurSonuc(){
    try{context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit().putBoolean("enabled",false).apply();
      android.app.job.JobScheduler js=(android.app.job.JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(js!=null)js.cancel(74110);return true;
    }catch(Exception e){return false;}
  }
  @SimpleFunction(description="TXT otomatik yedekleme gorevini duraklatir; olusturulmus dosyalar ve gecmis korunur.")
  public void OtomatikYedeklemeyiDurdur(){boolean ok=OtomatikYedeklemeyiDurdurSonuc();IslemSonucu("OtomatikYedeklemeyiDurdur",ok,ok?"Yedekleme duraklatildi.":"Yedekleme duraklatilamadi.");}
  private boolean OtomatikYedeklemeyeDevamEtSonuc(){
    if(haydutlarKokUri(context)==null)return false;
    SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    if(!p.getBoolean("txtCacheReady",false)||!p.contains("txtPasswordBlob"))return false;
    p.edit().putBoolean("enabled",true).apply();otomatikYedekIsiniPlanla(context,p.getInt("interval",1440));return true;
  }
  @SimpleFunction(description="Kaydedilmis TXT otomatik yedekleme gorevini devam ettirir.")
  public void OtomatikYedeklemeyeDevamEt(){boolean ok=OtomatikYedeklemeyeDevamEtSonuc();IslemSonucu("OtomatikYedeklemeyeDevamEt",ok,ok?"TXT yedekleme devam ediyor.":"Yedekleme ayarlari veya veri onbellegi bulunamadi.");}
  @SimpleFunction(description="Otomatik TXT yedekleme durumunu Etkin, Duraklatildi veya Tanimlanmadi olarak verir.")
  public String OtomatikYedeklemeDurumunuGetir(){
    SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    return !p.getBoolean("txtCacheReady",false)||!p.contains("txtPasswordBlob")?"Tanimlanmadi":(p.getBoolean("enabled",false)?"Etkin":"Duraklatildi");
  }
  @SimpleFunction(description="TXT otomatik yedekleme gecmisini sekmeyle ayrilmis duz metin satirlari olarak verir.")
  public String OtomatikYedeklemeGecmisiGetir(){
    try{File f=new File(context.getFilesDir(),"haydutlar_auto_backups/yedek_gecmisi.txt");return f.isFile()?dosyaOkuSinirli(f,1024L*1024L):"";}catch(Exception e){return "";}
  }
  @SimpleFunction(description="TXT yedek dosyasinin surumunu verir; desteklenmeyen veya bozuk dosyada -1.")
  public int OtomatikYedeklemeSurumunuGetir(String dosyaYolu){
    try{String head=dosyaOkuSinirli(new File(dosyaYolu),TXT_YEDEK_MAKS_DOSYA_BAYT);if(!head.startsWith("HAYDUTLAR-TXT-BACKUP-1\\n"))return -1;return Integer.parseInt(txtAlan(head.split("\\n"),"VERSION="));}catch(Exception e){return -1;}
  }
  private String dosyaOkuSinirli(File f,long max)throws Exception{return dosyaOkuStatik(f,max);}
  @SimpleFunction(description="Bu cihazda kayitli yedekleme parolasiyla TXT dosyasinin GCM butunlugunu ve sikistirilmis icerigini dogrular.")
  public boolean OtomatikYedeklemeDogrula(String dosyaYolu){
    try{return txtYedekCoz(context,dosyaYolu,txtYedekParolasiniGetir(context))!=null;}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Parola kullanarak tasinabilir TXT yedegi acar ve orijinal veri metnini verir. Dosya baska cihazda da ayni parola ile acilabilir.")
  public String OtomatikYedeklemeTXTiceriginiGetir(String dosyaYolu,String parola){
    try{return txtYedekCoz(context,dosyaYolu,parola);}catch(Exception e){android.util.Log.e("HaydutlarChat","TXT yedek acilamadi",e);return "";}
  }
  @SimpleFunction(description="Verilen parola ile TXT yedegini dogrular; yanlis parola, bozuk veri veya desteklenmeyen formatta false verir.")
  public boolean OtomatikYedeklemeTXTParolaylaDogrula(String dosyaYolu,String parola){
    try{txtYedekCoz(context,dosyaYolu,parola);return true;}catch(Exception e){return false;}
  }
  @SimpleEvent(description="Otomatik TXT yedek gorevinin sonucunu, dosya yolunu ve zamanini bildirir.")
  public void OtomatikYedeklemeSonucu(boolean basarili,String mesaj,String dosyaYolu,long zaman){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",basarili,mesaj,dosyaYolu,zaman);
  }
  public static class OtomatikYedekServisi extends JobService{
    @Override public boolean onStartJob(final JobParameters params){
      new Thread(new Runnable(){public void run(){
        Context c=getApplicationContext();SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
        boolean ok=false;String msg="";String path="";long now=System.currentTimeMillis();
        try{
          if(!p.getBoolean("enabled",false))throw new IllegalStateException("TXT yedekleme etkin degil");
          if(haydutlarKokUri(c)==null)throw new IllegalStateException("Haydutlar Chat ortak klasor izni bulunamadi; klasoru yeniden secin");
          String plain=txtYedekOnbellekGetir(c),password=txtYedekParolasiniGetir(c);
          if(plain.getBytes("UTF-8").length>TXT_YEDEK_MAKS_ACIK_BAYT)throw new IOException("Veri boyut sinirini asti");
          String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(plain.getBytes("UTF-8")));
          if(hash.equals(p.getString("lastScheduledHash",""))){ok=true;msg="Veri degismedi; yeni TXT yedegi olusturulmadi";path=p.getString("lastPath","");}
          else{path=txtYedekOlustur(c,plain,password);ok=true;msg="Sifreli TXT yedegi olusturuldu";
            p.edit().putString("lastScheduledHash",hash).putString("lastPath",path).putLong("lastTime",now).apply();}
        }catch(Exception e){msg="TXT yedekleme basarisiz: "+e.getMessage();}
        txtGecmisiEkle(c,now,ok,msg,path);
        final boolean fOk=ok;final String fMsg=msg;final String fPath=path;final long fNow=now;
        final HaydutlarChat active=etkinBilesen;
        if(active!=null)active.form.runOnUiThread(new Runnable(){public void run(){active.OtomatikYedeklemeSonucu(fOk,fMsg,fPath,fNow);}});
        jobFinished(params,false);
      }},"Haydutlar-TXT-Yedek").start();return true;
    }
    @Override public boolean onStopJob(JobParameters params){return true;}
  }

  private static String autoCrypto(Context c,String input,boolean encrypt)throws Exception{
    KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
    if(!ks.containsAlias(AUTO_BACKUP_ALIAS))throw new SecurityException("Otomatik yedek anahtari bulunamadi");
    javax.crypto.SecretKey key=(javax.crypto.SecretKey)ks.getKey(AUTO_BACKUP_ALIAS,null);
    if(encrypt){
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,key);
      byte[] data=cp.doFinal((input==null?"":input).getBytes("UTF-8"));
      return metinPaketiOlustur("HCHAT-AES-GCM-1",android.util.Base64.encodeToString(cp.getIV(),2),
        android.util.Base64.encodeToString(data,2));
    }
    String[] fields=metinPaketiCoz(input,"HCHAT-AES-GCM-1",2);
    Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
    cp.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,android.util.Base64.decode(fields[0],2)));
    return new String(cp.doFinal(android.util.Base64.decode(fields[1],2)),"UTF-8");
  }
  private static String autoDeltaOlustur(Context c,String veri)throws Exception{
    byte[] all=veri.getBytes("UTF-8");if(all.length>64L*1024L*1024L)throw new IOException("Yedek 64 MB sinirini asti");
    int chunk=65536;File root=new File(c.getFilesDir(),"haydutlar_auto_chunks"),dir=new File(c.getFilesDir(),"haydutlar_auto_backups");
    if(!root.exists()&&!root.mkdirs())throw new IOException("Parca klasoru olusturulamadi");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("Yedek klasoru olusturulamadi");
    JSONArray refs=new JSONArray();
    for(int off=0;off<all.length;off+=chunk){byte[] part=Arrays.copyOfRange(all,off,Math.min(all.length,off+chunk));
      String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(part));File f=new File(root,hash+".chunk");
      if(!f.isFile()){String enc=autoCrypto(c,android.util.Base64.encodeToString(part,2),true);
        FileOutputStream out=new FileOutputStream(f);try{out.write(enc.getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}}
      refs.put(hash);Arrays.fill(part,(byte)0);
    }
    JSONObject m=new JSONObject();m.put("format","HAYDUTLAR-HCA-DELTA-1");m.put("version",1);m.put("timestamp",System.currentTimeMillis());
    m.put("chunkSize",chunk);m.put("totalBytes",all.length);m.put("chunkCount",refs.length());m.put("chunks",refs);
    File outFile=new File(dir,"otomatik_artimli_"+System.currentTimeMillis()+".hca");FileOutputStream out=new FileOutputStream(outFile);
    try{out.write(m.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}return outFile.getAbsolutePath();
  }

  // UYGULAMA OZELI DOSYA SISTEMI: yalnizca filesDir altinda erisim.
  private File guvenliDosya(String goreli) throws IOException {
    if(goreli==null || goreli.trim().length()==0 || new File(goreli).isAbsolute()) throw new IOException("Gecersiz goreli yol");
    File root=new File(context.getFilesDir(),"haydutlar_dosyalar");
    if(!root.exists() && !root.mkdirs()) throw new IOException("Dosya alani olusturulamadi");
    File f=new File(root,goreli); String rootPath=root.getCanonicalPath();
    String fp=f.getCanonicalPath(); String base=rootPath+File.separator;
    if(!fp.equals(rootPath) && !fp.startsWith(base)) throw new SecurityException("Uygulama dosya alani disina cikilamaz");
    return f;
  }

  private boolean DosyaKlasoruOlusturSonuc(String goreliKlasor) {
    try { File f=guvenliDosya(goreliKlasor); return f.mkdirs() || f.isDirectory(); } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Uygulamaya ozel dosya alaninda klasor olusturur")
  public void DosyaKlasoruOlustur(String goreliKlasor) {
    boolean sonuc = DosyaKlasoruOlusturSonuc(goreliKlasor);
    IslemSonucu("DosyaKlasoruOlustur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean DosyaYazSonuc(String goreliYol,String icerik) {
    try { if(icerik!=null && icerik.getBytes("UTF-8").length>16L*1024L*1024L) return false;
      File f=guvenliDosya(goreliYol); File p=f.getParentFile(); if(p!=null && !p.exists()) p.mkdirs();
      FileOutputStream o=new FileOutputStream(f); try { o.write((icerik==null?"":icerik).getBytes("UTF-8")); o.flush(); o.getFD().sync(); } finally { o.close(); } return true;
    } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Uygulamaya ozel dosya alanina UTF-8 metin yazar")
  public void DosyaYaz(String goreliYol,String icerik) {
    boolean sonuc = DosyaYazSonuc(goreliYol, icerik);
    IslemSonucu("DosyaYaz", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Uygulamaya ozel dosya alanindaki UTF-8 metin dosyasini okur; en fazla 16 MB")
  public String DosyaOku(String goreliYol) {
    try { return dosyaOkuSinirli(guvenliDosya(goreliYol),16L*1024L*1024L); } catch(Exception e) { return ""; }
  }
  @SimpleFunction(description="Uygulamaya ozel dosyanin varligini kontrol eder")
  public boolean DosyaVarMi(String goreliYol) { try { return guvenliDosya(goreliYol).isFile(); } catch(Exception e) { return false; } }
  @SimpleFunction(description="Uygulamaya ozel dosyanin bayt cinsinden boyutunu verir")
  public long DosyaBoyutunuGetir(String goreliYol) { try { File f=guvenliDosya(goreliYol); return f.isFile()?f.length():0; } catch(Exception e) { return 0; } }
  private boolean DosyaSilSonuc(String goreliYol) { try { return guvenliDosya(goreliYol).delete(); } catch(Exception e) { return false; } }

  @SimpleFunction(description="Uygulamaya ozel dosyayi siler")
  public void DosyaSil(String goreliYol) {
    boolean sonuc = DosyaSilSonuc(goreliYol);
    IslemSonucu("DosyaSil", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean DosyaYenidenAdlandirSonuc(String eskiYol,String yeniYol) {
    try { File a=guvenliDosya(eskiYol),b=guvenliDosya(yeniYol); if(!a.exists()||b.exists()) return false;
      File p=b.getParentFile(); if(p!=null&&!p.exists()) p.mkdirs(); return a.renameTo(b);
    } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Uygulamaya ozel dosyayi yeni goreli yola tasir veya yeniden adlandirir")
  public void DosyaYenidenAdlandir(String eskiYol,String yeniYol) {
    boolean sonuc = DosyaYenidenAdlandirSonuc(eskiYol, yeniYol);
    IslemSonucu("DosyaYenidenAdlandir", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Uygulamaya ozel klasor icerigini ad, tur ve boyut bilgileriyle okunabilir metin olarak verir")
  public String DosyaListesiGetir(String goreliKlasor) {
    try { File d=guvenliDosya(goreliKlasor); if(!d.isDirectory()) return "Klasor bulunamadi.";
      StringBuilder sonuc=new StringBuilder(); File[] fs=d.listFiles();
      if(fs!=null) for(File f:fs) { if(sonuc.length()>0) sonuc.append("\n");
        sonuc.append(f.isDirectory()?"KLASOR":"DOSYA").append(": ").append(f.getName());
        if(f.isFile()) sonuc.append(" | BOYUT: ").append(f.length()).append(" bayt");
      }
      return sonuc.length()==0?"Klasor bos.":sonuc.toString();
    } catch(Exception e) { return "Klasor listelenemedi."; }
  }
  @SimpleFunction(description="Uygulamaya ozel dosyanin SHA-256 ozetini hesaplar; en fazla 128 MB")
  public String DosyaSHA256Getir(String goreliYol) {
    try { File f=guvenliDosya(goreliYol); if(!f.isFile()||f.length()>128L*1024L*1024L) return "";
      MessageDigest md=MessageDigest.getInstance("SHA-256"); InputStream in=new FileInputStream(f); byte[] b=new byte[8192]; int n;
      try { while((n=in.read(b))!=-1) md.update(b,0,n); } finally { in.close(); } return hexDizisi(md.digest());
    } catch(Exception e) { return ""; }
  }

  // SISTEM TEMA/DIL VE PROFIL RENK PALETI
  @SimpleFunction(description="Android sistem koyu tema kullaniyorsa true dondurur")
  public boolean SistemKoyuTemaMi() {
    try { return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES; }
    catch(Exception e) { return false; }
  }
  @SimpleFunction(description="Android sistem animasyon ayarlarindan pencere ve gecis animasyonlarinin acikligini bildirir")
  public boolean SistemAnimasyonlariEtkinMi() {
    try { float a=Settings.Global.getFloat(context.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1f);
      float t=Settings.Global.getFloat(context.getContentResolver(),Settings.Global.TRANSITION_ANIMATION_SCALE,1f); return a>0f || t>0f;
    } catch(Exception e) { return true; }
  }
  @SimpleFunction(description="Android sistem dilini BCP-47 etiketinde verir; ornek tr-TR")
  public String SistemDiliniGetir() {
    try { if(Build.VERSION.SDK_INT>=24) return context.getResources().getConfiguration().getLocales().get(0).toLanguageTag();
      return Locale.getDefault().toString(); } catch(Exception e) { return Locale.getDefault().toString(); }
  }
  @SimpleFunction(description="Profil renk paletini satir satir HEX renk kodlari olarak verir")
  public String ProfilRenkPaletiGetir() {
    try { StringBuilder a=new StringBuilder(); for(int c:varsayilanProfilRenkleri()) {
      if(a.length()>0)a.append("\n"); a.append(String.format(Locale.US,"#%08X",c)); } return a.toString(); }
    catch(Exception e) { return ""; }
  }
  private boolean ProfilRenkPaletiUygulaSonuc(String harf,int indeks) {
    int[] p=varsayilanProfilRenkleri(); if(harf==null||harf.trim().length()==0||indeks<0||indeks>=p.length) return false;
    kayit.edit().putInt(harfRenkAnahtari(harf),p[indeks]).apply(); return true;
  }

  @SimpleFunction(description="Profil harfine varsayilan paletten 0 tabanli renk atar")
  public void ProfilRenkPaletiUygula(String harf,int indeks) {
    boolean sonuc = ProfilRenkPaletiUygulaSonuc(harf, indeks);
    IslemSonucu("ProfilRenkPaletiUygula", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }


  private boolean OtomatikYedeklemeVerisiniGuncelleSonuc(String veri) {
    try {
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(!p.getBoolean("txtCacheReady",false)||!p.contains("txtPasswordBlob")) return false;
      String v=veri==null?"":veri;
      if(v.getBytes("UTF-8").length>TXT_YEDEK_MAKS_ACIK_BAYT)return false;
      String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(v.getBytes("UTF-8")));
      if(hash.equals(p.getString("lastInputHash","")))return false;
      if(!txtYedekOnbellegeYaz(v))return false;
      p.edit().putString("lastInputHash",hash).putLong("lastChangeAt",System.currentTimeMillis()).apply();
      return true;
    } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Otomatik TXT yedek gorevinde saklanacak son veri goruntusunu sifreli yerel onbellekte gunceller")
  public void OtomatikYedeklemeVerisiniGuncelle(String veri) {
    boolean sonuc = OtomatikYedeklemeVerisiniGuncelleSonuc(veri);
    IslemSonucu("OtomatikYedeklemeVerisiniGuncelle", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  @SimpleFunction(description="Eski HCA yedek icerigini acmak icin geriye donuk uyumluluk blogu")
  public String OtomatikYedeklemeIceriginiGetir(String dosyaYolu) {
    try {
      JSONObject j=new JSONObject(dosyaOkuSinirli(new File(dosyaYolu),70L*1024L*1024L));
      String fmt=j.optString("format");if(j.optInt("version",-1)!=1)return "";
      if("HAYDUTLAR-AUTO-1".equals(fmt))return firebaseMetniniNormalizeEt(aesCoz(AUTO_BACKUP_ALIAS,j.getString("payload")));
      if("HAYDUTLAR-HCA-DELTA-1".equals(fmt))return firebaseMetniniNormalizeEt(OtomatikYedeklemeArtimliYedegiGeriKurDahili(dosyaYolu));
      return "";
    } catch(Exception e) { return ""; }
  }

  @SimpleFunction(description="Son basarili otomatik yedek dosyasinin uygulama ici tam yolunu verir")
  public String OtomatikYedeklemeSonDosyaYolunuGetir() {
    return context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getString("lastPath","");
  }

  @SimpleFunction(description="Son basarili otomatik yedeklemenin Unix milisaniye zamanini verir")
  public long OtomatikYedeklemeSonZamaniniGetir() {
    return context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getLong("lastTime",0);
  }

  private boolean TemaTercihiniAyarlaSonuc(String tema) {
    if(tema==null) return false;
    String t=tema.trim().toLowerCase(Locale.US);
    if(!t.equals("sistem") && !t.equals("acik") && !t.equals("koyu")) return false;
    kayit.edit().putString("uygulamaTemaTercihi",t).apply();
    try {
      if(Build.VERSION.SDK_INT>=31) {
        android.app.UiModeManager ui=(android.app.UiModeManager)context.getSystemService(Context.UI_MODE_SERVICE);
        if(ui!=null) {
          int mode=t.equals("koyu")?android.app.UiModeManager.MODE_NIGHT_YES:
            (t.equals("acik")?android.app.UiModeManager.MODE_NIGHT_NO:android.app.UiModeManager.MODE_NIGHT_AUTO);
          ui.setApplicationNightMode(mode);
        }
      }
      TemaTercihiDegisti(t,true,"Tema tercihi kaydedildi");
      if(form instanceof Activity) ((Activity)form).recreate();
      return true;
    } catch(Exception e) {
      TemaTercihiDegisti(t,false,"Tercih kaydedildi ancak Android uygulama temasi bu surumde dogrudan degistirilemedi");
      return Build.VERSION.SDK_INT<31;
    }
  }

  @SimpleFunction(description="Uygulama tema tercihini sistem, acik veya koyu olarak kaydeder; Android 12+ cihazlarda uygulama gece modunu da ayarlar")
  public void TemaTercihiniAyarla(String tema) {
    boolean sonuc = TemaTercihiniAyarlaSonuc(tema);
    IslemSonucu("TemaTercihiniAyarla", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  @SimpleFunction(description="Uygulamanin kaydedilmis tema tercihini sistem, acik veya koyu olarak verir")
  public String TemaTercihiniGetir() { return kayit.getString("uygulamaTemaTercihi","sistem"); }

  @SimpleEvent(description="Uygulama tema tercihi degistirildiginde sonucunu bildirir")
  public void TemaTercihiDegisti(String tema,boolean basarili,String mesaj) {
    EventDispatcher.dispatchEvent(this,"TemaTercihiDegisti",tema,basarili,mesaj);
  }


  // EK GUVENLIK KATMANI: anahtar rotasyonu, kurtarma, cihaz puani, oturum ve tek kullanim.
  private static String guvenliEtiket(String s) {
    if(s==null || !s.matches("[A-Za-z0-9._-]{1,48}")) throw new IllegalArgumentException("Gecersiz kimlik");
    return s;
  }
  @SimpleFunction(description="Belirtilen Keystore AES anahtarini rotasyonla yeni surume tasir; eski anahtari otomatik silmez")
  public String AnahtariRoteEt(String anahtarKokAdi) {
    try {
      String root=guvenliEtiket(anahtarKokAdi);
      SharedPreferences p=context.getSharedPreferences("haydutlar_key_versions",Context.MODE_PRIVATE);
      int v=p.getInt(root,1)+1; String alias=root+"_v"+v;
      aesAnahtariOlustur(alias); p.edit().putInt(root,v).apply();
      return alias;
    } catch(Exception e) { return ""; }
  }
  @SimpleFunction(description="Anahtar kok adinin su anki surumlu Keystore alias adini verir")
  public String GuncelAnahtarSurumunuGetir(String anahtarKokAdi) {
    try { String root=guvenliEtiket(anahtarKokAdi); int v=context.getSharedPreferences("haydutlar_key_versions",Context.MODE_PRIVATE).getInt(root,1);
      return root+"_v"+v; } catch(Exception e) { return ""; }
  }

  @SimpleFunction(description="Parola korumali tasinabilir AES-256 anahtari olusturur, Android Keystore'a yukler ve ayni anahtarin metin tabanli sifreli yedek paketini verir; Android 6+ gerekir")
  public String AnahtarYedeklemePaketiOlustur(String anahtarAdi,String kurtarmaParolasi) {
    byte[] raw=null,wrapBytes=null; char[] parola=null; PBEKeySpec spec=null;
    try {
      if(Build.VERSION.SDK_INT<23 || kurtarmaParolasi==null || kurtarmaParolasi.length()<12) return "";
      String alias=guvenliEtiket(anahtarAdi);
      if(alias.length()==0 || androidKeyStore().containsAlias(alias)) return "";
      raw=new byte[32]; byte[] salt=new byte[16]; rastgele.nextBytes(raw); rastgele.nextBytes(salt);
      parola=kurtarmaParolasi.toCharArray(); spec=new PBEKeySpec(parola,salt,600000,256);
      wrapBytes=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(wrapBytes,"AES"));
      byte[] enc=c.doFinal(raw);
      KeyProtection protection=new KeyProtection.Builder(KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setRandomizedEncryptionRequired(true).build();
      KeyStore ks=androidKeyStore();
      ks.setEntry(alias,new KeyStore.SecretKeyEntry(new SecretKeySpec(raw,"AES")),protection);
      StringBuilder paket=new StringBuilder("HAYDUTLAR-KEY-BACKUP-1\n");
      paket.append("NAME=").append(alias).append("\n");
      paket.append("ITERATIONS=600000\n");
      paket.append("SALT=").append(android.util.Base64.encodeToString(salt,android.util.Base64.NO_WRAP)).append("\n");
      paket.append("IV=").append(android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP)).append("\n");
      paket.append("KEY=").append(android.util.Base64.encodeToString(enc,android.util.Base64.NO_WRAP));
      return paket.toString();
    }catch(Exception e){return "";}
    finally{if(raw!=null)Arrays.fill(raw,(byte)0);if(wrapBytes!=null)Arrays.fill(wrapBytes,(byte)0);
      if(parola!=null)Arrays.fill(parola,'\0');if(spec!=null)spec.clearPassword();}
  }
  @SimpleFunction(description="Parola korumali tasinabilir AES anahtarini acar, Android Keystore'a ayni alias ile yukler ve geriye uyumluluk icin Base64 anahtar malzemesini verir; Android 6+ gerekir")
  public String AnahtarYedegindenGeriYukle(String paket,String kurtarmaParolasi) {
    byte[] raw=null,wrapBytes=null; char[] parola=null; PBEKeySpec spec=null;
    try {
      if(Build.VERSION.SDK_INT<23 || kurtarmaParolasi==null || kurtarmaParolasi.length()<12) return "";
      JSONObject j;
      String paketMetni=paket==null?"":paket.trim();
      if(paketMetni.startsWith("{")) {
        j=new JSONObject(paketMetni); // Onceki surumlerin paketleriyle geriye uyumluluk.
      } else {
        String[] satirlar=paketMetni.split("\\r?\\n");
        if(satirlar.length<6 || !"HAYDUTLAR-KEY-BACKUP-1".equals(satirlar[0]))return "";
        j=new JSONObject();j.put("format","HCHAT-PORTABLE-KEY-1");
        for(int i=1;i<satirlar.length;i++){int esittir=satirlar[i].indexOf('=');if(esittir<=0)continue;
          j.put(satirlar[i].substring(0,esittir),satirlar[i].substring(esittir+1));}
      }
      if(!"HCHAT-PORTABLE-KEY-1".equals(j.optString("format"))) return "";
      String alias=guvenliEtiket(j.getString("name"));
      if(alias.length()==0 || androidKeyStore().containsAlias(alias)) return "";
      int iterations=j.optInt("iterations",210000);
      if(iterations<100000 || iterations>1000000) return "";
      byte[] salt=android.util.Base64.decode(j.getString("salt"),0);
      byte[] iv=android.util.Base64.decode(j.getString("iv"),0);
      byte[] encrypted=android.util.Base64.decode(j.getString("key"),0);
      if(salt.length!=16 || iv.length!=12 || encrypted.length!=48) return "";
      parola=kurtarmaParolasi.toCharArray(); spec=new PBEKeySpec(parola,salt,iterations,256);
      wrapBytes=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(wrapBytes,"AES"),new GCMParameterSpec(128,iv));
      raw=c.doFinal(encrypted);
      if(raw.length!=32) return "";
      KeyProtection protection=new KeyProtection.Builder(KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setRandomizedEncryptionRequired(true).build();
      KeyStore ks=androidKeyStore();
      ks.setEntry(alias,new KeyStore.SecretKeyEntry(new SecretKeySpec(raw,"AES")),protection);
      return android.util.Base64.encodeToString(raw,android.util.Base64.NO_WRAP);
    }catch(Exception e){return "";}
    finally{if(raw!=null)Arrays.fill(raw,(byte)0);if(wrapBytes!=null)Arrays.fill(wrapBytes,(byte)0);
      if(parola!=null)Arrays.fill(parola,'\0');if(spec!=null)spec.clearPassword();}
  }
  @SimpleFunction(description="Cihazin guvenlik durumunu 0-100 arasi puan ve gerekcelerle okunabilir metin olarak verir; kesin guvenlik sertifikasi degildir")
  public String CihazGuvenlikPuaniniGetir() {
    int score=100; JSONArray issues=new JSONArray();
    try {
      android.app.KeyguardManager km=(android.app.KeyguardManager)context.getSystemService(Context.KEYGUARD_SERVICE);
      boolean lock=Build.VERSION.SDK_INT>=23 ? km.isDeviceSecure() : km.isKeyguardSecure();
      if(!lock){score-=35;issues.put("Ekran kilidi guclu degil");}
      String yama=Build.VERSION.SDK_INT>=23 ? Build.VERSION.SECURITY_PATCH : "";
      if(yama==null || yama.length()==0){score-=10;issues.put("Guvenlik yama bilgisi yok");}
      int adb=Settings.Global.getInt(context.getContentResolver(),Settings.Global.ADB_ENABLED,0);
      if(adb==1){score-=15;issues.put("USB hata ayiklama acik");}
      int dev=Settings.Global.getInt(context.getContentResolver(),Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,0);
      if(dev==1){score-=5;issues.put("Gelistirici secenekleri acik");}
    } catch(Exception e){score-=10;issues.put("Bazi guvenlik kontrolleri okunamadi");}
    try { JSONObject j=new JSONObject(); j.put("puan",Math.max(0,score)); j.put("kontrol","yerel_gostergeler"); j.put("uyarilar",issues); j.put("yama",Build.VERSION.SDK_INT>=23?Build.VERSION.SECURITY_PATCH:""); j.put("android",Build.VERSION.SDK_INT); return jsonMetniniDuzYaziyaCevir(j.toString()); }
    catch(Exception e){return "PUAN: 0";}
  }
  @SimpleFunction(description="Yeni bir uygulama oturumu kaydi acar ve oturum kimligini verir")
  public String GuvenliOturumBaslat(String kullaniciKimligi,String cihazEtiketi) {
    try {
      if(kullaniciKimligi==null || kullaniciKimligi.trim().length()==0) return "";
      String id=UUID.randomUUID().toString();
      SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("sessions","[]")); JSONObject j=new JSONObject();
      j.put("id",id); j.put("user",kullaniciKimligi); j.put("device",cihazEtiketi==null?"":cihazEtiketi);
      j.put("created",System.currentTimeMillis()); j.put("active",true); j.put("fingerprint",CihazKimlikParmakIziniGetir("haydutlar_device_identity"));
      a.put(j); p.edit().putString("sessions",a.toString()).apply(); return id;
    } catch(Exception e){return "";}
  }
  @SimpleFunction(description="Kayitli guvenli oturumlari okunabilir satirlar halinde listeler")
  public String GuvenliOturumlariGetir(){return jsonMetniniDuzYaziyaCevir(context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE).getString("sessions","[]"));}
  private boolean GuvenliOturumuSonlandirSonuc(String oturumKimligi){
    try { SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE); JSONArray a=new JSONArray(p.getString("sessions","[]")); JSONArray b=new JSONArray(); boolean found=false;
      for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i); if(j.optString("id").equals(oturumKimligi)){j.put("active",false);j.put("ended",System.currentTimeMillis());found=true;} b.put(j);}
      p.edit().putString("sessions",b.toString()).apply(); return found;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Verilen oturumu sonlandirir")
  public void GuvenliOturumuSonlandir(String oturumKimligi) {
    boolean sonuc = GuvenliOturumuSonlandirSonuc(oturumKimligi);
    IslemSonucu("GuvenliOturumuSonlandir", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Tum guvenli oturumlari sonlandirir")
  public int TumGuvenliOturumlariSonlandir(){
    try { SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE); JSONArray a=new JSONArray(p.getString("sessions","[]")); int n=0;
      for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);if(j.optBoolean("active",false)){j.put("active",false);j.put("ended",System.currentTimeMillis());n++;}}
      p.edit().putString("sessions",a.toString()).apply(); return n;
    }catch(Exception e){return 0;}
  }
  @SimpleFunction(description="Bir verinin SHA-256 ozetini hesaplar")
  public boolean VeriSHA256Dogrula(String veri,String beklenenSHA256){
    try {String actual=hexDizisi(MessageDigest.getInstance("SHA-256").digest((veri==null?"":veri).getBytes("UTF-8")));
      return actual.equalsIgnoreCase(beklenenSHA256==null?"":beklenenSHA256.trim());}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Tek kullanimlik Keystore AES anahtari olusturur ve alias adini verir")
  public String TekKullanimlikAnahtarOlustur(){
    try {String alias="haydut_one_"+UUID.randomUUID().toString().replace("-",""); aesAnahtariOlustur(alias); return alias;}catch(Exception e){return "";}
  }
  @SimpleFunction(description="Tek kullanimlik anahtarla sifreler ve islem sonunda anahtari siler")
  public String TekKullanimlikSifreleVeSil(String anahtarAdi,String veri){
    try {String out=aesSifrele(anahtarAdi,veri); if(out.length()==0)return ""; androidKeyStore().deleteEntry(anahtarAdi); return out;}catch(Exception e){return "";}
  }
  private boolean GuvenliDosyaVeAnahtarSilSonuc(String goreliYol,String anahtarAdi){
    boolean fileOk=true,keyOk=true;
    try {File f=guvenliDosya(goreliYol); if(f.exists()){RandomAccessFile r=new RandomAccessFile(f,"rw");try{byte[] z=new byte[8192];long left=f.length();while(left>0){int n=(int)Math.min(z.length,left);r.write(z,0,n);left-=n;}r.getFD().sync();}finally{r.close();} fileOk=f.delete();}}catch(Exception e){fileOk=false;}
    try {if(anahtarAdi!=null && anahtarAdi.length()>0){KeyStore ks=androidKeyStore();if(ks.containsAlias(anahtarAdi))ks.deleteEntry(anahtarAdi);}}catch(Exception e){keyOk=false;}
    return fileOk&&keyOk;
  }

  @SimpleFunction(description="Uygulama ozel dosyasini ve belirtilen Keystore anahtarini siler; fiziksel flash hucre silinmesini garanti etmez")
  public void GuvenliDosyaVeAnahtarSil(String goreliYol,String anahtarAdi) {
    boolean sonuc = GuvenliDosyaVeAnahtarSilSonuc(goreliYol, anahtarAdi);
    IslemSonucu("GuvenliDosyaVeAnahtarSil", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }


  // .HCA YEDEKLEME YONETICISI EK BLOKLARI. .HCB AKISINA DOKUNMAZ.
  private static byte[] gzipBytes(byte[] in) throws IOException {
    ByteArrayOutputStream b=new ByteArrayOutputStream(); GZIPOutputStream g=new GZIPOutputStream(b);
    try { g.write(in); } finally { g.close(); } return b.toByteArray();
  }
  private static byte[] gunzipBytes(byte[] in,long limit) throws IOException {
    GZIPInputStream g=new GZIPInputStream(new ByteArrayInputStream(in)); ByteArrayOutputStream b=new ByteArrayOutputStream();
    try { byte[] buf=new byte[8192]; int n; while((n=g.read(buf))!=-1){if(b.size()+n>limit)throw new IOException("Acik veri boyut sinirini asti");b.write(buf,0,n);} }
    finally {g.close();} return b.toByteArray();
  }
  private boolean OtomatikYedeklemeTakvimiAyarlaSonuc(String veri,String takvim){
    int dakika;
    if("gunluk".equalsIgnoreCase(takvim)) dakika=1440;
    else if("haftalik".equalsIgnoreCase(takvim)) dakika=10080;
    else if("aylik".equalsIgnoreCase(takvim)) dakika=43200;
    else return false;
    return OtomatikYedeklemeZamanlaSonuc(veri,dakika);
  }

  @SimpleFunction(description="Yeni .hca otomatik yedekleme sistemini gunluk, haftalik veya aylik takvimle planlar; .hcb sisteminden bagimsizdir")
  public void OtomatikYedeklemeTakvimiAyarla(String veri,String takvim) {
    boolean sonuc = OtomatikYedeklemeTakvimiAyarlaSonuc(veri, takvim);
    IslemSonucu("OtomatikYedeklemeTakvimiAyarla", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean OtomatikYedeklemeDegisiklikVarsaGuncelleSonuc(String veri){
    try {
      String v=veri==null?"":veri;
      String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(v.getBytes("UTF-8")));
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(hash.equals(p.getString("lastInputHash",""))) return false;
      if(!OtomatikYedeklemeVerisiniGuncelleSonuc(v)) return false;
      p.edit().putString("lastInputHash",hash).putLong("lastChangeAt",System.currentTimeMillis()).apply(); return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Yeni otomatik yedekleme sistemine veri verisini yalnizca SHA-256 ozeti degistiyse kaydeder")
  public void OtomatikYedeklemeDegisiklikVarsaGuncelle(String veri) {
    boolean sonuc = OtomatikYedeklemeDegisiklikVarsaGuncelleSonuc(veri);
    IslemSonucu("OtomatikYedeklemeDegisiklikVarsaGuncelle", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Yeni .hca yedek verisini GZIP ile sikistirir ve Base64 olarak verir; .hcb formatini degistirmez")
  public String OtomatikYedekVerisiniSikistir(String veri){
    try{return android.util.Base64.encodeToString(gzipBytes((veri==null?"":veri).getBytes("UTF-8")),android.util.Base64.NO_WRAP);}
    catch(Exception e){return "";}
  }
  @SimpleFunction(description="GZIP sikistirmali yedek verisini Base64 girdisinden acar; acilan veri en fazla 64 MB")
  public String OtomatikYedekVerisiniAc(String base64){
    try{return new String(gunzipBytes(android.util.Base64.decode(base64,android.util.Base64.DEFAULT),64L*1024L*1024L),"UTF-8");}
    catch(Exception e){return "";}
  }
  @SimpleFunction(description="Iki sifreli TXT yedegini yerel yedekleme parolasi ile acar ve icerik SHA-256 ozetlerini karsilastirir; JSON kullanmaz.")
  public String OtomatikYedekleriKarsilastir(String ilkDosya,String ikinciDosya){
    try{
      String parola=txtYedekParolasiniGetir(context);
      String a=txtYedekCoz(context,ilkDosya,parola),b=txtYedekCoz(context,ikinciDosya,parola);
      String ha=hexDizisi(MessageDigest.getInstance("SHA-256").digest(a.getBytes("UTF-8")));
      String hb=hexDizisi(MessageDigest.getInstance("SHA-256").digest(b.getBytes("UTF-8")));
      return "AYNI_ICERIK="+String.valueOf(ha.equals(hb))+"\\nILK_SHA256="+ha+"\\nIKINCI_SHA256="+hb+
        "\\nILK_SIFRELI_BOYUT="+new File(ilkDosya).length()+"\\nIKINCI_SIFRELI_BOYUT="+new File(ikinciDosya).length();
    }catch(Exception e){return "BASARILI=false\\nHATA=Yedek okunamadi, parola yanlis veya dosya bozuk";}
  }
  @SimpleFunction(description="Sifreli TXT yedeginin surum, olusturulma zamani ve boyut bilgilerini duz metin olarak verir; icerigi geri yuklemez.")
  public String OtomatikYedeklemeGeriYuklemeOnizle(String dosyaYolu){
    try{
      String parola=txtYedekParolasiniGetir(context);
      String plain=txtYedekCoz(context,dosyaYolu,parola);
      String raw=dosyaOkuSinirli(new File(dosyaYolu),TXT_YEDEK_MAKS_DOSYA_BAYT);
      String created=txtAlan(raw.split("\\n"),"CREATED=");
      return "GECERLI=true\\nFORMAT=HAYDUTLAR-TXT-BACKUP-1\\nSURUM=1\\nOLUSTURULMA="+created+
        "\\nSIFRELI_BOYUT="+new File(dosyaYolu).length()+"\\nACILMIS_KARAKTER="+plain.length();
    }catch(Exception e){return "GECERLI=false\\nHATA=Parola yanlis, dosya bozuk veya format desteklenmiyor";}
  }
  private static boolean isJsonMetin(String s){try{new JSONObject(s);return true;}catch(Exception e){try{new JSONArray(s);return true;}catch(Exception x){return false;}}}
  // Dahili servis yanitlarini blok kullanicisina ham veri bicimini gostermeden okunabilir metne cevirir.
  private static void jsonDegeriniSatirlaraYaz(Object deger,String yol,StringBuilder sonuc) throws Exception {
    if(deger instanceof JSONObject) {
      JSONObject nesne=(JSONObject)deger; java.util.Iterator<String> it=nesne.keys();
      while(it.hasNext()){String anahtar=it.next();String yeni=yol.length()==0?anahtar:yol+"."+anahtar;
        jsonDegeriniSatirlaraYaz(nesne.get(anahtar),yeni,sonuc);}
    } else if(deger instanceof JSONArray) {
      JSONArray dizi=(JSONArray)deger;
      for(int i=0;i<dizi.length();i++) jsonDegeriniSatirlaraYaz(dizi.get(i),yol+"["+(i+1)+"]",sonuc);
      if(dizi.length()==0) sonuc.append(yol).append(": (bos liste)\n");
    } else if(deger instanceof String && (((String)deger).trim().startsWith("{") || ((String)deger).trim().startsWith("["))) {
      String ic=(String)deger; String t=ic.trim();
      try {
        Object alt=t.startsWith("{")?(Object)new JSONObject(t):(Object)new JSONArray(t);
        jsonDegeriniSatirlaraYaz(alt,yol,sonuc);
      } catch(Exception e) {
        sonuc.append(yol.length()==0?"DEGER":yol).append(": ").append(ic).append('\n');
      }
    } else {
      sonuc.append(yol.length()==0?"DEGER":yol).append(": ");
      if(deger==null||deger==JSONObject.NULL)sonuc.append("");
      else sonuc.append(String.valueOf(deger));
      sonuc.append('\n');
    }
  }
  private static String jsonMetniniDuzYaziyaCevir(String ham) {
    if(ham==null||ham.trim().length()==0)return "";
    String t=ham.trim();
    if(!t.startsWith("{")&&!t.startsWith("["))return ham;
    try {
      Object deger=t.startsWith("{")?(Object)new JSONObject(t):(Object)new JSONArray(t);
      StringBuilder sonuc=new StringBuilder();jsonDegeriniSatirlaraYaz(deger,"",sonuc);
      if(sonuc.length()>0)sonuc.setLength(sonuc.length()-1);
      return sonuc.toString();
    } catch(Exception e) {return "Sonuc metni okunamadi.";}
  }
  // Yapilandirilmis verinin kullaniciya acik, tur-korumali TXT temsili.
  private static final String METIN_BELGESI_BASLIK="HAYDUTLAR-TEXT-1";
  private static class MetinKare {
    Object deger;
    String anahtar;
    MetinKare(Object v){deger=v;}
  }
  private static String metinAlaniniKacir(String value){
    StringBuilder b=new StringBuilder();
    for(int i=0;i<value.length();i++){char c=value.charAt(i);
      if(c=='\\')b.append("\\\\");else if(c=='\t')b.append("\\t");else if(c=='\n')b.append("\\n");else if(c=='\r')b.append("\\r");else b.append(c);
    }return b.toString();
  }
  private static String metinAlaniniAc(String value)throws IOException{
    StringBuilder b=new StringBuilder();
    for(int i=0;i<value.length();i++){char c=value.charAt(i);
      if(c!='\\'){b.append(c);continue;}
      if(++i>=value.length())throw new IOException("Metin kacis dizisi eksik");
      char e=value.charAt(i);
      if(e=='\\')b.append('\\');else if(e=='t')b.append('\t');else if(e=='n')b.append('\n');else if(e=='r')b.append('\r');
      else throw new IOException("Metin kacis dizisi gecersiz");
    }return b.toString();
  }
  private static void metinSatiriEkle(StringBuilder out,String tur,String value){
    out.append(tur);if(value!=null)out.append('\t').append(metinAlaniniKacir(value));out.append('\n');
  }
  private static void metinDugumunuYaz(Object value,StringBuilder out,int depth)throws Exception{
    if(depth>64)throw new IOException("Veri ic ice gecme sinirini asti");
    if(value==null||value==JSONObject.NULL){metinSatiriEkle(out,"Z",null);return;}
    if(value instanceof JSONObject){
      out.append("O\n");JSONObject object=(JSONObject)value;java.util.Iterator<String> keys=object.keys();
      while(keys.hasNext()){String key=keys.next();metinSatiriEkle(out,"K",key);metinDugumunuYaz(object.get(key),out,depth+1);}
      out.append("E\n");return;
    }
    if(value instanceof JSONArray){
      out.append("A\n");JSONArray array=(JSONArray)value;
      for(int i=0;i<array.length();i++)metinDugumunuYaz(array.get(i),out,depth+1);
      out.append("E\n");return;
    }
    if(value instanceof String){metinSatiriEkle(out,"S",(String)value);return;}
    if(value instanceof Boolean){metinSatiriEkle(out,"B",String.valueOf(value));return;}
    if(value instanceof Number){double d=((Number)value).doubleValue();if(Double.isNaN(d)||Double.isInfinite(d))throw new IOException("Gecersiz sayisal deger");
      metinSatiriEkle(out,"N",String.valueOf(value));return;}
    metinSatiriEkle(out,"S",String.valueOf(value));
  }
  private static String firebaseDegeriniMetinBelgesineCevir(Object value)throws Exception{
    StringBuilder out=new StringBuilder(METIN_BELGESI_BASLIK).append('\n');
    metinDugumunuYaz(value,out,0);
    if(out.length()>64L*1024L*1024L)throw new IOException("Metin belgesi 64 MB sinirini asti");
    return out.toString();
  }
  private static void metinDegeriniEkle(Object[] root,ArrayList<MetinKare> stack,Object value)throws Exception{
    if(stack.isEmpty()){if(root[0]!=null)throw new IOException("Birden fazla kok deger var");root[0]=value;return;}
    MetinKare parent=stack.get(stack.size()-1);
    if(parent.deger instanceof JSONObject){
      if(parent.anahtar==null)throw new IOException("Nesne alani icin ad eksik");
      ((JSONObject)parent.deger).put(parent.anahtar,value);parent.anahtar=null;
    }else if(parent.deger instanceof JSONArray)((JSONArray)parent.deger).put(value);
    else throw new IOException("Metin belge kapsayicisi gecersiz");
  }
  private static Object firebaseMetinBelgesiniCoz(String source)throws Exception{
    if(source==null||!source.startsWith(METIN_BELGESI_BASLIK+"\n"))throw new IOException("Desteklenmeyen metin belge basligi");
    String[] lines=source.split("\n",-1);ArrayList<MetinKare> stack=new ArrayList<MetinKare>();Object[] root=new Object[1];int records=0;
    for(int i=1;i<lines.length;i++){
      String line=lines[i];if(i==lines.length-1&&line.length()==0)continue;if(line.length()==0)throw new IOException("Bos metin kaydi");
      if(++records>200000)throw new IOException("Metin kaydi sayisi siniri asildi");
      int tab=line.indexOf('\t');String type=tab<0?line:line.substring(0,tab);String raw=tab<0?"":line.substring(tab+1);
      if("K".equals(type)){
        if(stack.isEmpty()||!(stack.get(stack.size()-1).deger instanceof JSONObject))throw new IOException("Beklenmeyen alan adi");
        MetinKare f=stack.get(stack.size()-1);if(f.anahtar!=null)throw new IOException("Onceki alanin degeri eksik");f.anahtar=metinAlaniniAc(raw);
      }else if("O".equals(type)||"A".equals(type)){
        if(tab>=0)throw new IOException("Kapsayici kaydi gecersiz");
        Object container="O".equals(type)?(Object)new JSONObject():(Object)new JSONArray();
        metinDegeriniEkle(root,stack,container);stack.add(new MetinKare(container));
      }else if("E".equals(type)){
        if(tab>=0||stack.isEmpty())throw new IOException("Kapsayici kapanisi gecersiz");
        MetinKare f=stack.get(stack.size()-1);if(f.anahtar!=null)throw new IOException("Nesne alani degeri eksik");stack.remove(stack.size()-1);
      }else{
        Object value;
        if("S".equals(type))value=metinAlaniniAc(raw);
        else if("N".equals(type)){if(!raw.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))throw new IOException("Sayisal alan gecersiz");
          try{value=raw.indexOf('.')<0&&raw.indexOf('e')<0&&raw.indexOf('E')<0? (Object)Long.valueOf(raw):(Object)Double.valueOf(raw);}catch(Exception ex){value=Double.valueOf(raw);}}
        else if("B".equals(type)){if(!"true".equals(raw)&&!"false".equals(raw))throw new IOException("Mantiksal alan gecersiz");value=Boolean.valueOf(raw);}
        else if("Z".equals(type)){if(tab>=0)throw new IOException("Bos deger kaydi gecersiz");value=JSONObject.NULL;}
        else throw new IOException("Bilinmeyen metin kaydi");
        metinDegeriniEkle(root,stack,value);
      }
    }
    if(!stack.isEmpty()||root[0]==null)throw new IOException("Metin belgesi tamamlanmamis");
    return root[0];
  }
  private static String firebaseMetniniNormalizeEt(String value){
    if(value==null)return "";
    if(value.startsWith(METIN_BELGESI_BASLIK+"\n"))return value;
    String t=value.trim();
    if(!(t.startsWith("{")||t.startsWith("[")||t.startsWith("\"")||"null".equals(t)||"true".equals(t)||"false".equals(t)||
       t.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")))return value;
    return firebaseGelenVerisiniMetneCevir(t);
  }
  private static String firebaseWireDegeriniHazirla(String text)throws Exception{
    if(text!=null&&text.startsWith(METIN_BELGESI_BASLIK+"\n"))return firebaseDegeriniWireYaz(firebaseMetinBelgesiniCoz(text));
    return JSONObject.quote(text==null?"":text);
  }
  private static String firebaseDegeriniWireYaz(Object value)throws Exception{
    if(value==null||value==JSONObject.NULL)return "null";
    if(value instanceof JSONObject||value instanceof JSONArray)return value.toString();
    if(value instanceof String)return JSONObject.quote((String)value);
    if(value instanceof Number||value instanceof Boolean)return String.valueOf(value);
    return JSONObject.quote(String.valueOf(value));
  }
  private static String firebaseGelenVerisiniMetneCevir(String raw){
    if(raw==null||raw.trim().length()==0)raw="null";
    try{
      String t=raw.trim();Object value;
      if(t.startsWith("{"))value=new JSONObject(t);
      else if(t.startsWith("["))value=new JSONArray(t);
      else if("null".equals(t))value=JSONObject.NULL;
      else if("true".equals(t)||"false".equals(t))value=Boolean.valueOf(t);
      else if(t.startsWith("\""))value=new JSONArray("["+t+"]").get(0);
      else if(t.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))value=t.indexOf('.')<0&&t.indexOf('e')<0&&t.indexOf('E')<0?(Object)Long.valueOf(t):(Object)Double.valueOf(t);
      else return raw;
      return firebaseDegeriniMetinBelgesineCevir(value);
    }catch(Exception e){return raw;}
  }
  private static String firebaseIstekAdresiniHazirla(String base,String path,String token,boolean yazma)throws Exception{
    if(base==null||!base.trim().startsWith("https://"))throw new IOException("HTTPS veri tabani adresi gerekli");
    String clean=base.trim();while(clean.endsWith("/"))clean=clean.substring(0,clean.length()-1);
    URL parsed=new URL(clean);String host=parsed.getHost().toLowerCase(Locale.US);
    if(!"https".equalsIgnoreCase(parsed.getProtocol())||parsed.getUserInfo()!=null||parsed.getQuery()!=null||parsed.getRef()!=null||
       (parsed.getPath()!=null&&parsed.getPath().length()>0&&!"/".equals(parsed.getPath()))||(parsed.getPort()!=-1&&parsed.getPort()!=443)||
       !(host.endsWith(".firebasedatabase.app")||host.endsWith(".firebaseio.com")))throw new IOException("Yalnizca gecerli Firebase HTTPS veri tabani adresi kabul edilir");
    String p=path==null?"":path.trim();while(p.startsWith("/"))p=p.substring(1);while(p.endsWith("/"))p=p.substring(0,p.length()-1);
    if(yazma&&p.length()==0)throw new IOException("Guvenlik icin veri tabani kokune yazma engellendi");
    if(p.endsWith(".json"))throw new IOException("Konum adina dosya uzantisi eklemeyin");
    if(p.length()>0){String[] parts=p.split("/");for(String part:parts){
      if(part.length()==0||".".equals(part)||"..".equals(part))throw new IOException("Veri konumu gecersiz");
      for(int i=0;i<part.length();i++){char ch=part.charAt(i);if(ch=='.'||ch=='#'||ch=='
    StringBuilder url=new StringBuilder(clean).append("/");if(p.length()>0)url.append(Uri.encode(p,"/"));url.append(".json");
    if(token!=null&&token.length()>0)url.append("?auth=").append(URLEncoder.encode(token,"UTF-8"));
    return url.toString();
  }
  private String firebaseMetinIstek(String method,String base,String path,String token,String payload){
    HttpURLConnection connection=null;
    try{
      String address=firebaseIstekAdresiniHazirla(base,path,token,"PUT".equals(method));
      byte[] bytes=payload==null?new byte[0]:payload.getBytes("UTF-8");
      if(bytes.length>64L*1024L*1024L)return "BASARILI=false\nHATA=Veri 64 MB sinirini asti";
      connection=(HttpURLConnection)new URL(address).openConnection();connection.setRequestMethod(method);
      connection.setConnectTimeout(15000);connection.setReadTimeout(30000);connection.setRequestProperty("Accept","application/json");
      if("PUT".equals(method)){connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
        connection.setFixedLengthStreamingMode(bytes.length);OutputStream out=connection.getOutputStream();try{out.write(bytes);out.flush();}finally{out.close();}}
      int status=connection.getResponseCode();InputStream response=status>=200&&status<300?connection.getInputStream():connection.getErrorStream();String body="";
      if(response!=null){ByteArrayOutputStream out=new ByteArrayOutputStream();try{kopyalaSinirli(response,out,64L*1024L*1024L);}finally{response.close();}body=out.toString("UTF-8");}
      boolean ok=status>=200&&status<300;String content=firebaseGelenVerisiniMetneCevir(body);
      return "BASARILI="+ok+"\nHTTP_KODU="+status+"\nISLEM="+("GET".equals(method)?"VERI_ALMA":"VERI_GONDERME")+"\nKONUM="+(path==null?"":path)+"\n"+(ok?"VERI:\n":"HATA:\n")+content;
    }catch(Exception e){return "BASARILI=false\nHATA="+(e.getMessage()==null?"Ag istegi tamamlanamadi":e.getMessage());}
    finally{if(connection!=null)connection.disconnect();}
  }
  private void firebaseMetinAktariminiBaslat(final String islem,final String method,final String base,final String path,final String token,final String payload){
    new Thread(new Runnable(){public void run(){
      final String result=firebaseMetinIstek(method,base,path,token,payload);final boolean ok=result.startsWith("BASARILI=true\n");
      form.runOnUiThread(new Runnable(){public void run(){FirebaseMetinAktarimSonucu(islem,ok,result);}});
    }},"Haydutlar-Firebase-Metin").start();
  }

  @SimpleFunction(description="Yerel parola ile dogrulanmis TXT yedeginin acilmis veri metnini verir; veriyi otomatik olarak baska bir yere yazmaz.")
  public String OtomatikYedeklemeGeriYuklemeIceriginiGetir(String dosyaYolu){
    try{return txtYedekCoz(context,dosyaYolu,txtYedekParolasiniGetir(context));}catch(Exception e){return "";}
  }
  private boolean OtomatikYedegiDisariAktarSonuc(String kaynakYolu,String hedefYol){
    try {
      File src=new File(kaynakYolu),dst=new File(hedefYol);
      if(!src.isFile() || src.length()>TXT_YEDEK_MAKS_DOSYA_BAYT || src.getCanonicalPath().equals(dst.getCanonicalPath())) return false;
      File parent=dst.getParentFile(); if(parent!=null&&!parent.exists()&&!parent.mkdirs())return false;
      InputStream in=new FileInputStream(src); OutputStream out=new FileOutputStream(dst);
      try{kopyalaSinirli(in,out,TXT_YEDEK_MAKS_DOSYA_BAYT);out.flush();}finally{in.close();out.close();}
      return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Uygulama ozelindeki sifreli TXT yedegini kullanicinin belirttigi hedef dosyaya aktarir; hedefe yazma izni gerekir")
  public void OtomatikYedegiDisariAktar(String kaynakYolu,String hedefYol) {
    boolean sonuc = OtomatikYedegiDisariAktarSonuc(kaynakYolu, hedefYol);
    IslemSonucu("OtomatikYedegiDisariAktar", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Yeni otomatik yedekleme sisteminin son degisiklik zamanini Unix milisaniye olarak verir")
  public long OtomatikYedeklemeSonDegisiklikZamani(){return context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getLong("lastChangeAt",0);}
  @SimpleFunction(description="Yeni otomatik yedekleme sisteminin son veri SHA-256 ozetini verir")
  public String OtomatikYedeklemeVeriOzetiniGetir(){return context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getString("lastInputHash","");}


  // NFC SONRASI ORTAK OTURUM VE AKTARIM DURUMU. GERCEK TASIMA ICIN UYGULAMA TASIMA KANALINI SAGLAMALIDIR.
  @SimpleFunction(description="Wi-Fi, mobil ag veya Bluetooth baglanti durumunu okunabilir metinle bildirir; NFC eslesmesini tek basina aktarim kanali saymaz")
  public String CihazlarArasiBaglantiDurumuGetir(){
    try{
      JSONObject j=new JSONObject(); j.put("ag",agBaglantiTuru(context));
      android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
      android.net.NetworkInfo ni=cm==null?null:cm.getActiveNetworkInfo();
      j.put("internet",ni!=null&&ni.isConnected());
      j.put("nfc",NFCEtkinMi());
      j.put("bluetooth",context.getPackageManager().hasSystemFeature("android.hardware.bluetooth"));
      j.put("wifiDirect",context.getPackageManager().hasSystemFeature("android.hardware.wifi.direct"));
      JSONArray ips=new JSONArray();java.util.Enumeration<java.net.NetworkInterface> nets=java.net.NetworkInterface.getNetworkInterfaces();
      while(nets!=null&&nets.hasMoreElements()){java.net.NetworkInterface ni2=nets.nextElement();java.util.Enumeration<java.net.InetAddress> addrs=ni2.getInetAddresses();
        while(addrs.hasMoreElements()){java.net.InetAddress ip=addrs.nextElement();if(!ip.isLoopbackAddress()&&ip instanceof java.net.Inet4Address&&ip.isSiteLocalAddress())ips.put(ip.getHostAddress());}}
      j.put("yerelIPv4",ips);return jsonMetniniDuzYaziyaCevir(j.toString());
    }catch(Exception e){return "INTERNET: kullanilamiyor";}
  }
  @SimpleFunction(description="Onayli NFC eslesmesi ve ag erisimi varsa ortak oturum kaydi acar; veri tasima soketi kurmaz")
  public String OrtakSifreliOturumBaslat(String oturumEtiketi){
    try{
      if(!kayit.getBoolean("nfc_peer_approved",false)||kayit.getString("nfc_peer_alias","").length()==0)return "";
      String network=agBaglantiTuru(context); if("bilinmiyor".equals(network))return "";
      String id=UUID.randomUUID().toString();
      JSONObject j=new JSONObject(); j.put("id",id); j.put("etiket",oturumEtiketi==null?"":oturumEtiketi);
      j.put("baslangic",System.currentTimeMillis()); j.put("aktif",true); j.put("parmakIzi",kayit.getString("nfc_peer_fingerprint",""));
      j.put("ag",network);
      kayit.edit().putString("ortakSifreliOturum",j.toString()).apply(); return id;
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Ortak sifreli oturumun aktiflik ve eslesme bilgilerini okunabilir metin olarak verir")
  public String OrtakSifreliOturumDurumunuGetir(){
    try{
      JSONObject j=new JSONObject(kayit.getString("ortakSifreliOturum","{}"));
      boolean active=j.optBoolean("aktif",false)&&kayit.getBoolean("nfc_peer_approved",false);
      j.put("aktif",active); j.put("baglanti",agBaglantiTuru(context)); return jsonMetniniDuzYaziyaCevir(j.toString());
    }catch(Exception e){return "AKTIF: false";}
  }
  private boolean OrtakSifreliOturumuKapatSonuc(){
    try{
      JSONObject j=new JSONObject(kayit.getString("ortakSifreliOturum","{}")); j.put("aktif",false); j.put("bitis",System.currentTimeMillis());
      kayit.edit().putString("ortakSifreliOturum",j.toString()).putInt("aktarimYuzdesi",0).apply(); return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Ortak sifreli oturumu kapatir ve aktarim durumunu sifirlar")
  public void OrtakSifreliOturumuKapat() {
    boolean sonuc = OrtakSifreliOturumuKapatSonuc();
    IslemSonucu("OrtakSifreliOturumuKapat", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean CihazlarArasiAktarimYuzdesiAyarlaSonuc(int yuzde){
    try {
      if(yuzde<0||yuzde>100||!new JSONObject(kayit.getString("ortakSifreliOturum","{}")).optBoolean("aktif",false))return false;
      kayit.edit().putInt("aktarimYuzdesi",yuzde).apply(); return true;
    } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Aktarim yuzdesini 0-100 araliginda kaydeder; aktarimi gerceklestirmez, arayuz ilerleme durumunu tutar")
  public void CihazlarArasiAktarimYuzdesiAyarla(int yuzde) {
    boolean sonuc = CihazlarArasiAktarimYuzdesiAyarlaSonuc(yuzde);
    IslemSonucu("CihazlarArasiAktarimYuzdesiAyarla", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Ortak oturumun kaydedilmis aktarim yuzdesini verir")
  public int CihazlarArasiAktarimYuzdesiniGetir(){return kayit.getInt("aktarimYuzdesi",0);}
  @SimpleFunction(description="Alinan aktarim verisinin SHA-256 ozetini beklenen ozetle karsilastirir; basariliysa oturum aktarimini tamamlandi isaretler")
  public boolean CihazlarArasiAktarimTamamlandiDogrula(String alinanVeri,String beklenenSHA256){
    try{
      if(!new JSONObject(kayit.getString("ortakSifreliOturum","{}")).optBoolean("aktif",false))return false;
      boolean ok=VeriSHA256Dogrula(alinanVeri,beklenenSHA256);
      if(ok)kayit.edit().putInt("aktarimYuzdesi",100).putLong("aktarimTamamlanmaZamani",System.currentTimeMillis()).apply();
      return ok;
    }catch(Exception e){return false;}
  }

  // GERCEK ARTIMLI HCA: SHA-256 parca dedup, sifreli parca depolama ve manifest.
  @SimpleFunction(description="Veriyi SHA-256 parcalarina ayirip yalnizca yeni parcalari sifreli saklar; manifest yolu dondurur")
  public String OtomatikYedeklemeArtimliYedekOlustur(String veri,int parcaBoyutu){
    try{byte[] all=(veri==null?"":veri).getBytes("UTF-8");if(all.length>64L*1024L*1024L)return "";
      int chunk=Math.max(16384,Math.min(262144,parcaBoyutu));
      File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");if(!root.exists()&&!root.mkdirs())return "";
      File backups=new File(context.getFilesDir(),"haydutlar_auto_backups");if(!backups.exists()&&!backups.mkdirs())return "";
      JSONArray refs=new JSONArray();int count=0;
      for(int off=0;off<all.length;off+=chunk){int len=Math.min(chunk,all.length-off);byte[] part=Arrays.copyOfRange(all,off,off+len);
        String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(part));File cf=new File(root,hash+".chunk");
        if(!cf.isFile()){String enc=aesSifrele(AUTO_BACKUP_ALIAS,android.util.Base64.encodeToString(part,android.util.Base64.NO_WRAP));
          FileOutputStream out=new FileOutputStream(cf);try{out.write(enc.getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}}
        refs.put(hash);count++;Arrays.fill(part,(byte)0);
      }
      JSONObject m=new JSONObject();m.put("format","HAYDUTLAR-HCA-DELTA-1");m.put("version",1);m.put("timestamp",System.currentTimeMillis());
      m.put("chunkSize",chunk);m.put("totalBytes",all.length);m.put("chunkCount",count);m.put("chunks",refs);
      File mf=new File(backups,"artimli_"+System.currentTimeMillis()+".hca");FileOutputStream out=new FileOutputStream(mf);
      try{out.write(m.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}return mf.getAbsolutePath();
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Artimli yedek hatasi",e);return "";}
  }
  private String OtomatikYedeklemeArtimliYedegiGeriKurDahili(String manifestYolu){
    ByteArrayOutputStream all=new ByteArrayOutputStream();try{
      JSONObject m=new JSONObject(dosyaOkuSinirli(new File(manifestYolu),90L*1024L*1024L));
      if("HAYDUTLAR-HCA-PORTABLE-1".equals(m.optString("format"))){
        JSONObject manifest=new JSONObject(m.getString("manifest"));JSONArray packed=m.getJSONArray("chunks");
        File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");if(!root.exists()&&!root.mkdirs())return "";
        for(int i=0;i<packed.length();i++){JSONObject item=packed.getJSONObject(i);String hash=item.getString("hash");
          if(!hash.matches("[A-F0-9]{64}"))return "";byte[] part=android.util.Base64.decode(item.getString("data"),2);
          if(!sha256Hex(part).equals(hash))return "";String enc=aesSifrele(AUTO_BACKUP_ALIAS,android.util.Base64.encodeToString(part,2));
          File cf=new File(root,hash+".chunk");FileOutputStream fo=new FileOutputStream(cf);try{fo.write(enc.getBytes("UTF-8"));fo.getFD().sync();}finally{fo.close();}
          Arrays.fill(part,(byte)0);
        }
        File dir=new File(context.getFilesDir(),"haydutlar_auto_backups");if(!dir.exists()&&!dir.mkdirs())return "";
        File mf=File.createTempFile("haydutlar_portable_",".hca",dir);FileOutputStream mo=new FileOutputStream(mf);
        try{mo.write(manifest.toString().getBytes("UTF-8"));mo.getFD().sync();}finally{mo.close();}
        return OtomatikYedeklemeArtimliYedegiGeriKurDahili(mf.getAbsolutePath());
      }
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(m.optString("format"))||m.optInt("version")!=1)return "";
      JSONArray refs=m.getJSONArray("chunks");if(refs.length()>4096)return "";File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      for(int i=0;i<refs.length();i++){String hash=refs.getString(i);if(!hash.matches("[A-F0-9]{64}"))return "";
        String enc=dosyaOkuSinirli(new File(root,hash+".chunk"),1024L*1024L);
        byte[] part=android.util.Base64.decode(aesCoz(AUTO_BACKUP_ALIAS,enc),2);
        if(!sha256Hex(part).equals(hash))return "";
        if(all.size()+part.length>64L*1024L*1024L)return "";all.write(part);Arrays.fill(part,(byte)0);}
      if(all.size()!=m.optLong("totalBytes",-1))return "";return all.toString("UTF-8");
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Artimli yedegi dogrulayarak orijinal veriyi tur-korumali metin belgesi olarak verir")
  public String OtomatikYedeklemeArtimliYedegiGeriKur(String manifestYolu){
    return firebaseMetniniNormalizeEt(OtomatikYedeklemeArtimliYedegiGeriKurDahili(manifestYolu));
  }

  private boolean OtomatikYedeklemeTasinabilirArtimliPaketiOlusturSonuc(String manifestYolu,String hedefYolu,String parola){
    File temp=null;try{
      JSONObject manifest=new JSONObject(dosyaOkuSinirli(new File(manifestYolu),4L*1024L*1024L));
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format")))return false;
      JSONArray refs=manifest.getJSONArray("chunks"),packed=new JSONArray();File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      if(refs.length()>4096)return false;long total=0;
      for(int i=0;i<refs.length();i++){String hash=refs.getString(i);if(!hash.matches("[A-F0-9]{64}"))return false;
        String encrypted=dosyaOkuSinirli(new File(root,hash+".chunk"),1024L*1024L);
        byte[] part=android.util.Base64.decode(aesCoz(AUTO_BACKUP_ALIAS,encrypted),2);
        if(!sha256Hex(part).equals(hash))return false;total+=part.length;if(total>48L*1024L*1024L)return false;
        JSONObject item=new JSONObject();item.put("hash",hash);item.put("data",android.util.Base64.encodeToString(part,2));packed.put(item);Arrays.fill(part,(byte)0);
      }
      if(total!=manifest.optLong("totalBytes",-1))return false;
      JSONObject portable=new JSONObject();portable.put("format","HAYDUTLAR-HCA-PORTABLE-1");portable.put("version",1);
      portable.put("manifest",manifest.toString());portable.put("chunks",packed);
      temp=new File(context.getCacheDir(),"portable_"+System.currentTimeMillis()+".hca");
      FileOutputStream out=new FileOutputStream(temp);try{out.write(portable.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}
      return OtomatikYedeklemeParolaylaKilitleSonuc(temp.getAbsolutePath(),hedefYolu,parola);
    }catch(Exception e){return false;}finally{if(temp!=null)temp.delete();}
  }

  @SimpleFunction(description="Artimli HCA manifestini ve butun parcalarini parola korumali tek tasinabilir dosyaya paketler")
  public void OtomatikYedeklemeTasinabilirArtimliPaketiOlustur(String manifestYolu,String hedefYolu,String parola) {
    boolean sonuc = OtomatikYedeklemeTasinabilirArtimliPaketiOlusturSonuc(manifestYolu, hedefYolu, parola);
    IslemSonucu("OtomatikYedeklemeTasinabilirArtimliPaketiOlustur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  private boolean OtomatikYedeklemeParolaylaKilitleSonuc(String kaynakYolu,String hedefYolu,String parola){
    byte[] raw=null;try{if(parola==null||parola.length()<12)return false;File src=new File(kaynakYolu);if(!src.isFile()||src.length()>70L*1024L*1024L)return false;
      raw=dosyaOkuSinirli(src,70L*1024L*1024L).getBytes("UTF-8");byte[] salt=new byte[16];rastgele.nextBytes(salt);byte[] compressed=gzipBytes(raw);
      javax.crypto.SecretKey k=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(parola.toCharArray(),salt,210000,256));
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(k.getEncoded(),"AES"));byte[] encrypted=c.doFinal(compressed);
      JSONObject j=new JSONObject();j.put("format","HAYDUTLAR-HCA-LOCK-1");j.put("version",1);j.put("salt",android.util.Base64.encodeToString(salt,2));
      j.put("iv",android.util.Base64.encodeToString(c.getIV(),2));j.put("data",android.util.Base64.encodeToString(encrypted,2));
      File dst=new File(hedefYolu);File parent=dst.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())return false;
      FileOutputStream out=new FileOutputStream(dst);try{out.write(j.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}return true;
    }catch(Exception e){return false;}finally{if(raw!=null)Arrays.fill(raw,(byte)0);}
  }

  @SimpleFunction(description="HCA yedegini kullanici parolasi ile AES-GCM ikinci katmanda kilitleyip hedefe yazar; parola en az 12 karakter")
  public void OtomatikYedeklemeParolaylaKilitle(String kaynakYolu,String hedefYolu,String parola) {
    boolean sonuc = OtomatikYedeklemeParolaylaKilitleSonuc(kaynakYolu, hedefYolu, parola);
    IslemSonucu("OtomatikYedeklemeParolaylaKilitle", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean OtomatikYedeklemeKilidiniAcSonuc(String kilitliYol,String parola,String hedefYol){
    byte[] plain=null;try{if(parola==null||parola.length()<12)return false;JSONObject j=new JSONObject(dosyaOkuSinirli(new File(kilitliYol),90L*1024L*1024L));
      if(!"HAYDUTLAR-HCA-LOCK-1".equals(j.optString("format"))||j.optInt("version")!=1)return false;
      javax.crypto.SecretKey k=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(parola.toCharArray(),android.util.Base64.decode(j.getString("salt"),2),210000,256));
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(k.getEncoded(),"AES"),new GCMParameterSpec(128,android.util.Base64.decode(j.getString("iv"),2)));
      plain=gunzipBytes(c.doFinal(android.util.Base64.decode(j.getString("data"),2)),70L*1024L*1024L);JSONObject check=new JSONObject(new String(plain,"UTF-8"));
      String fmt=check.optString("format");if(!"HAYDUTLAR-AUTO-1".equals(fmt)&&!"HAYDUTLAR-HCA-DELTA-1".equals(fmt)&&!"HAYDUTLAR-HCA-PORTABLE-1".equals(fmt))return false;
      File dst=new File(hedefYol);File parent=dst.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())return false;
      FileOutputStream out=new FileOutputStream(dst);try{out.write(plain);out.getFD().sync();}finally{out.close();}return true;
    }catch(Exception e){return false;}finally{if(plain!=null)Arrays.fill(plain,(byte)0);}
  }

  @SimpleFunction(description="Parola kilitli HCA paketini acar, HCA icerik turunu dogrular ve hedef dosyaya yazar")
  public void OtomatikYedeklemeKilidiniAc(String kilitliYol,String parola,String hedefYol) {
    boolean sonuc = OtomatikYedeklemeKilidiniAcSonuc(kilitliYol, parola, hedefYol);
    IslemSonucu("OtomatikYedeklemeKilidiniAc", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="HCA dosyasinin SHA-256 ozetini verir")
  public String OtomatikYedeklemeSHA256Getir(String dosyaYolu){try{File f=new File(dosyaYolu);if(!f.isFile()||f.length()>90L*1024L*1024L)return "";
    MessageDigest md=MessageDigest.getInstance("SHA-256");InputStream in=new FileInputStream(f);byte[] b=new byte[8192];int n;try{while((n=in.read(b))!=-1)md.update(b,0,n);}finally{in.close();}return hexDizisi(md.digest());
    }catch(Exception e){return "";}}



  private String OtomatikYedeklemeVeritabaninaGeriYukleDahili(String yedekYolu,String veritabaniURL,String dugumYolu,String kimlikTokeni){
    if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper()) return "{\"basarili\":false,\"hata\":\"Ana is parcaciginda ag istegi engellendi; OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat blogunu kullanin\"}";
    HttpURLConnection conn=null;
    try{
      if(veritabaniURL==null||!veritabaniURL.startsWith("https://"))return "{\"basarili\":false,\"hata\":\"HTTPS Firebase RTDB adresi gerekli\"}";
      JSONObject backup=new JSONObject(dosyaOkuSinirli(new File(yedekYolu),90L*1024L*1024L));String fmt=backup.optString("format"),content;
      if("HAYDUTLAR-AUTO-1".equals(fmt))content=aesCoz(AUTO_BACKUP_ALIAS,backup.getString("payload"));
      else if("HAYDUTLAR-HCA-DELTA-1".equals(fmt)||"HAYDUTLAR-HCA-PORTABLE-1".equals(fmt))content=OtomatikYedeklemeArtimliYedegiGeriKurDahili(yedekYolu);
      else return "{\"basarili\":false,\"hata\":\"Desteklenmeyen yedek formati\"}";
      if(content.startsWith(METIN_BELGESI_BASLIK+"\n"))content=firebaseWireDegeriniHazirla(content);
      else if(!isJsonMetin(content))return "{\"basarili\":false,\"hata\":\"Yedek metin belgesi veya desteklenen eski veri biciminde degil\"}";
      String base=veritabaniURL.trim();while(base.endsWith("/"))base=base.substring(0,base.length()-1);
      java.net.URL u=new java.net.URL(base);String host=u.getHost().toLowerCase(Locale.US);
      if(!(host.endsWith(".firebasedatabase.app")||host.endsWith(".firebaseio.com")))return "{\"basarili\":false,\"hata\":\"Yalnizca Firebase Realtime Database HTTPS adresi kabul edilir\"}";
      String path=dugumYolu==null?"":dugumYolu.trim();while(path.startsWith("/"))path=path.substring(1);while(path.endsWith("/"))path=path.substring(0,path.length()-1);if(path.length()==0)return "{\"basarili\":false,\"hata\":\"Guvenlik icin veritabani kokune geri yukleme engellendi; hedef dugum belirtin\"}";
      StringBuilder full=new StringBuilder(base).append("/");if(path.length()>0)full.append(android.net.Uri.encode(path,"/"));full.append(".json");
      if(kimlikTokeni!=null&&kimlikTokeni.length()>0)full.append("?auth=").append(java.net.URLEncoder.encode(kimlikTokeni,"UTF-8"));
      conn=(HttpURLConnection)new java.net.URL(full.toString()).openConnection();conn.setRequestMethod("PUT");conn.setConnectTimeout(15000);conn.setReadTimeout(30000);conn.setDoOutput(true);
      conn.setRequestProperty("Content-Type","application/json; charset=utf-8");byte[] bytes=content.getBytes("UTF-8");
      if(bytes.length>64L*1024L*1024L)return "{\"basarili\":false,\"hata\":\"Geri yukleme 64 MB sinirini asti\"}";
      conn.setFixedLengthStreamingMode(bytes.length);OutputStream out=conn.getOutputStream();try{out.write(bytes);out.flush();}finally{out.close();}
      int status=conn.getResponseCode();InputStream response=status>=200&&status<400?conn.getInputStream():conn.getErrorStream();String body="";
      if(response!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();try{kopyalaSinirli(response,b,1024L*1024L);}finally{response.close();}body=b.toString("UTF-8");}
      JSONObject result=new JSONObject();result.put("basarili",status>=200&&status<300);result.put("httpKodu",status);result.put("hedef",path.length()==0?"/":path);result.put("yanit",body);return result.toString();
    }catch(Exception e){try{JSONObject j=new JSONObject();j.put("basarili",false);j.put("hata",e.getMessage());return j.toString();}catch(Exception ignored){return "{\"basarili\":false}";}}
    finally{if(conn!=null)conn.disconnect();}
  }



  @SimpleFunction(description="Firebase veri konumundaki kaydi arka planda alir ve tur-korumali TXT metin belgesi olarak bildirir. Kok konum okunabilir.")
  public void FirebaseVerisiniMetinOlarakGetir(final String veritabaniURL,final String dugumYolu,final String kimlikTokeni){
    firebaseMetinAktariminiBaslat("ALMA","GET",veritabaniURL,dugumYolu,kimlikTokeni,null);
    IslemSonucu("FirebaseVerisiniMetinOlarakGetir",true,"Veri alma istegi baslatildi; sonuc FirebaseMetinAktarimSonucu olayinda bildirilecek.");
  }
  @SimpleFunction(description="Verilen metin belgesini Firebase veri konumuna arka planda gonderir. Duz metin degerleri metin olarak saklanir; tur-korumali belge yapisi korunur.")
  public void FirebaseVerisiniMetinOlarakGonder(final String veritabaniURL,final String dugumYolu,final String kimlikTokeni,final String veriMetni){
    try{
      final String wire=firebaseWireDegeriniHazirla(veriMetni);
      firebaseMetinAktariminiBaslat("GONDERME","PUT",veritabaniURL,dugumYolu,kimlikTokeni,wire);
      IslemSonucu("FirebaseVerisiniMetinOlarakGonder",true,"Veri gonderme istegi baslatildi; sonuc FirebaseMetinAktarimSonucu olayinda bildirilecek.");
    }catch(Exception e){IslemSonucu("FirebaseVerisiniMetinOlarakGonder",false,"Metin belgesi okunamadi; veri gonderilmedi.");}
  }
  @SimpleEvent(description="Firebase veri alma veya gonderme isleminin basarisini ve TXT bicimindeki sonucunu bildirir.")
  public void FirebaseMetinAktarimSonucu(String islem,boolean basarili,String sonucMetni){
    EventDispatcher.dispatchEvent(this,"FirebaseMetinAktarimSonucu",islem,basarili,sonucMetni);
  }

  @SimpleFunction(description="Dogrulanmis yedegi secilen Firebase veri konumuna geri yukler ve sonucu okunabilir metin olarak verir")
  public String OtomatikYedeklemeVeritabaninaGeriYukle(String yedekYolu,String veritabaniURL,String dugumYolu,String kimlikTokeni){
    return jsonMetniniDuzYaziyaCevir(OtomatikYedeklemeVeritabaninaGeriYukleDahili(yedekYolu,veritabaniURL,dugumYolu,kimlikTokeni));
  }

  private boolean OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslatSonuc(final String yedekYolu,final String veritabaniURL,final String dugumYolu,final String kimlikTokeni){
    if(yedekYolu==null||veritabaniURL==null||dugumYolu==null)return false;
    new Thread(new Runnable(){public void run(){
      final String result=OtomatikYedeklemeVeritabaninaGeriYukleDahili(yedekYolu,veritabaniURL,dugumYolu,kimlikTokeni);
      try{final JSONObject j=new JSONObject(result);form.runOnUiThread(new Runnable(){public void run(){
        OtomatikYedeklemeVeritabaniSonucu(j.optBoolean("basarili",false),jsonMetniniDuzYaziyaCevir(result));
      }});}catch(Exception e){form.runOnUiThread(new Runnable(){public void run(){OtomatikYedeklemeVeritabaniSonucu(false,jsonMetniniDuzYaziyaCevir(result));}});}
    }},"Haydutlar-DB-GeriYukleme").start();return true;
  }

  @SimpleFunction(description="Firebase Realtime Database geri yuklemesini arka planda baslatir; sonuc OtomatikYedeklemeVeritabaniSonucu olayiyla bildirilir")
  public void OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat(final String yedekYolu,final String veritabaniURL,final String dugumYolu,final String kimlikTokeni) {
    boolean sonuc = OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslatSonuc(yedekYolu, veritabaniURL, dugumYolu, kimlikTokeni);
    IslemSonucu("OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }
  @SimpleEvent(description="Arka planda calisan Firebase Realtime Database geri yuklemesinin okunabilir sonucunu bildirir")
  public void OtomatikYedeklemeVeritabaniSonucu(boolean basarili,String sonucMetni){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeVeritabaniSonucu",basarili,sonucMetni);
  }


  // GERCEK CIHAZLAR ARASI TASIMA: NFC ile onaylanmis ortak anahtar + ayni yerel ag TCP.
  private volatile java.net.ServerSocket cihazAktarimSunucusu;
  private volatile boolean cihazAktarimSunucusuCalisiyor=false;
  private static final long CIHAZ_AKTARIM_MAKS=64L*1024L*1024L;

  private void aktarimOlay(final boolean ok,final String mesaj,final String yol,final long bayt){
    form.runOnUiThread(new Runnable(){public void run(){CihazlarArasiAktarimSonucu(ok,mesaj,yol,bayt);}});
  }
  private static String sha256Hex(byte[] b)throws Exception{return hexDizisi(MessageDigest.getInstance("SHA-256").digest(b));}

  private boolean CihazlarArasiSunucuyuBaslatSonuc(final int port,final String hedefGoreliYol){
    if(port<1024||port>65535||hedefGoreliYol==null||hedefGoreliYol.trim().length()==0||!kayit.getBoolean("nfc_peer_approved",false))return false;
    try{
      if(cihazAktarimSunucusu!=null)cihazAktarimSunucusu.close();
      final java.net.ServerSocket server=new java.net.ServerSocket();server.setReuseAddress(true);
      server.bind(new java.net.InetSocketAddress(port),1);server.setSoTimeout(120000);
      cihazAktarimSunucusu=server;cihazAktarimSunucusuCalisiyor=true;
      new Thread(new Runnable(){public void run(){
        boolean ok=false;String message="Aktarim basarisiz";long size=0;
        try{
          java.net.Socket socket=server.accept();socket.setSoTimeout(120000);
          DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
          byte[] challenge=new byte[32];rastgele.nextBytes(challenge);
          DataOutputStream challengeOut=new DataOutputStream(socket.getOutputStream());
          challengeOut.write(challenge);challengeOut.flush();
          byte[] receivedMac=new byte[32];in.readFully(receivedMac);
          byte[] authKey=nfcOrtakAnahtariniCoz(),expectedMac;
          try{javax.crypto.Mac authMac=javax.crypto.Mac.getInstance("HmacSHA256");
            authMac.init(new SecretKeySpec(authKey,"HmacSHA256"));expectedMac=authMac.doFinal(challenge);
          }finally{Arrays.fill(authKey,(byte)0);Arrays.fill(challenge,(byte)0);}
          if(!MessageDigest.isEqual(receivedMac,expectedMac))throw new SecurityException("Gonderici NFC ortak anahtariyla dogrulanamadi");
          Arrays.fill(receivedMac,(byte)0);Arrays.fill(expectedMac,(byte)0);
          if(!"HCHAT-FILE-1".equals(in.readUTF()))throw new IOException("Protokol uyusmuyor");
          long plainLen=in.readLong();String expected=in.readUTF();int ivLen=in.readInt();
          if(plainLen<0||plainLen>CIHAZ_AKTARIM_MAKS||ivLen!=12||!expected.matches("[A-F0-9]{64}"))throw new IOException("Gecersiz aktarim basligi");
          byte[] iv=new byte[ivLen];in.readFully(iv);long encLen=in.readLong();
          if(encLen<16||encLen>CIHAZ_AKTARIM_MAKS+32)throw new IOException("Sifreli veri boyutu gecersiz");
          byte[] encrypted=new byte[(int)encLen];int off=0;
          while(off<encrypted.length){int n=in.read(encrypted,off,Math.min(8192,encrypted.length-off));if(n<0)throw new EOFException("Aktarim yarim kaldi");off+=n;kayit.edit().putInt("aktarimYuzdesi",(int)(off*100L/encrypted.length)).apply();}
          byte[] key=nfcOrtakAnahtariniCoz(),plain;
          try{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));plain=c.doFinal(encrypted);}
          finally{Arrays.fill(key,(byte)0);Arrays.fill(encrypted,(byte)0);}
          if(plain.length!=plainLen||!sha256Hex(plain).equals(expected))throw new SecurityException("SHA-256 veya uzunluk dogrulamasi basarisiz");
          File dst=guvenliDosya(hedefGoreliYol);File parent=dst.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())throw new IOException("Hedef klasor olusturulamadi");
          FileOutputStream out=new FileOutputStream(dst);try{out.write(plain);out.flush();out.getFD().sync();}finally{out.close();Arrays.fill(plain,(byte)0);}
          size=plainLen;DataOutputStream ack=new DataOutputStream(socket.getOutputStream());ack.writeUTF("OK:"+expected);ack.flush();ok=true;message="Sifreli aktarim alindi, SHA-256 dogrulandi ve gondericiye onay verildi";kayit.edit().putInt("aktarimYuzdesi",100).apply();socket.close();
        }catch(Exception e){message="Aktarim hatasi: "+e.getMessage();kayit.edit().putInt("aktarimYuzdesi",0).apply();}
        finally{cihazAktarimSunucusuCalisiyor=false;try{server.close();}catch(Exception ignored){}cihazAktarimSunucusu=null;aktarimOlay(ok,message,ok?hedefGoreliYol:"",size);}
      }},"Haydutlar-Cihaz-Alici").start();return true;
    }catch(Exception e){cihazAktarimSunucusuCalisiyor=false;return false;}
  }

  @SimpleFunction(description="NFC ile onaylanmis cihazla ayni Wi-Fi/LAN uzerinden guvenli TCP dosya alicisini baslatir. Port 1024-65535; hedef yol uygulama dosya alanina gorelidir")
  public void CihazlarArasiSunucuyuBaslat(final int port,final String hedefGoreliYol) {
    boolean sonuc = CihazlarArasiSunucuyuBaslatSonuc(port, hedefGoreliYol);
    IslemSonucu("CihazlarArasiSunucuyuBaslat", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }

  private boolean CihazlarArasiDosyaGonderSonuc(final String hedefIP,final int port,final String kaynakGoreliYol){
    if(hedefIP==null||port<1024||port>65535||!kayit.getBoolean("nfc_peer_approved",false))return false;
    try{
      final File src=guvenliDosya(kaynakGoreliYol);if(!src.isFile()||src.length()>CIHAZ_AKTARIM_MAKS)return false;
      new Thread(new Runnable(){public void run(){
        boolean ok=false;String msg="Aktarim basarisiz";long size=0;
        try{
          // Ikili dosyalari metin olarak degistirmeden oku.
          byte[] plain;ByteArrayOutputStream raw=new ByteArrayOutputStream();InputStream fin=new FileInputStream(src);
          try{kopyalaSinirli(fin,raw,CIHAZ_AKTARIM_MAKS);}finally{fin.close();}plain=raw.toByteArray();
          String hash=sha256Hex(plain);byte[] key=nfcOrtakAnahtariniCoz(),encrypted,iv;
          Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));iv=c.getIV();encrypted=c.doFinal(plain);
          java.net.Socket socket=new java.net.Socket();socket.connect(new java.net.InetSocketAddress(hedefIP,port),15000);socket.setSoTimeout(120000);
          DataInputStream challengeIn=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
          byte[] challenge=new byte[32];challengeIn.readFully(challenge);
          javax.crypto.Mac authMac=javax.crypto.Mac.getInstance("HmacSHA256");authMac.init(new SecretKeySpec(key,"HmacSHA256"));
          byte[] responseMac=authMac.doFinal(challenge);Arrays.fill(challenge,(byte)0);Arrays.fill(key,(byte)0);
          DataOutputStream out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
          out.write(responseMac);Arrays.fill(responseMac,(byte)0);out.flush();
          out.writeUTF("HCHAT-FILE-1");out.writeLong(plain.length);out.writeUTF(hash);out.writeInt(iv.length);out.write(iv);out.writeLong(encrypted.length);
          int off=0;while(off<encrypted.length){int n=Math.min(8192,encrypted.length-off);out.write(encrypted,off,n);off+=n;kayit.edit().putInt("aktarimYuzdesi",(int)(off*100L/encrypted.length)).apply();}
          out.flush();socket.shutdownOutput();String ackText=challengeIn.readUTF();socket.close();if(!("OK:"+hash).equals(ackText))throw new SecurityException("Alici dogrulama onayi vermedi");size=plain.length;ok=true;msg="Dosya sifreli gonderildi ve alicida SHA-256 dogrulandi";
          Arrays.fill(plain,(byte)0);Arrays.fill(encrypted,(byte)0);
        }catch(Exception e){msg="Gonderim hatasi: "+e.getMessage();kayit.edit().putInt("aktarimYuzdesi",0).apply();}
        aktarimOlay(ok,msg,hedefIP+":"+port,size);
      }},"Haydutlar-Cihaz-Gonderici").start();return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="NFC ile onaylanmis diger cihaza ayni Wi-Fi/LAN uzerinden dosyayi AES-256-GCM sifreleyerek gonderir; hedef IP ve port alici cihazdan alinmalidir")
  public void CihazlarArasiDosyaGonder(final String hedefIP,final int port,final String kaynakGoreliYol) {
    boolean sonuc = CihazlarArasiDosyaGonderSonuc(hedefIP, port, kaynakGoreliYol);
    IslemSonucu("CihazlarArasiDosyaGonder", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }
  private boolean CihazlarArasiSunucuyuDurdurSonuc(){
    cihazAktarimSunucusuCalisiyor=false;try{if(cihazAktarimSunucusu!=null)cihazAktarimSunucusu.close();cihazAktarimSunucusu=null;return true;}catch(Exception e){return false;}
  }

  @SimpleFunction(description="Calisan cihazlar arasi TCP aktarim sunucusunu durdurur")
  public void CihazlarArasiSunucuyuDurdur() {
    boolean sonuc = CihazlarArasiSunucuyuDurdurSonuc();
    IslemSonucu("CihazlarArasiSunucuyuDurdur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleEvent(description="Gercek cihazlar arasi sifreli dosya aktariminin sonucunu bildirir")
  public void CihazlarArasiAktarimSonucu(boolean basarili,String mesaj,String yol,long bayt){
    EventDispatcher.dispatchEvent(this,"CihazlarArasiAktarimSonucu",basarili,mesaj,yol,bayt);
  }



  private void akilliBildirim(String anahtar,int id,String baslik,String icerik) {
    if (kayit.getBoolean(anahtar,false)) BildirimGoster(id,baslik,icerik);
  }
  private void akilliDosyaBildirimi(String ad){akilliBildirim("akilli_bildirim_dosya",74031,"Dosya aktarimi tamamlandi",ad);}
  private void akilliYedekBildirimi(String ad){akilliBildirim("akilli_bildirim_yedek",74032,"Yedekleme tamamlandi",ad);}


  // CEVRIMDISI HAVA EFEKTLERI: veriler SharedPreferences'ta yerel tutulur.

  private HavaKaplamaView havaKaplama;
  private final android.os.Handler havaHandler = new android.os.Handler(android.os.Looper.getMainLooper());

  private void havaGorunumunuYenile() {
    form.runOnUiThread(new Runnable() {
      @Override public void run() {
        if (havaKaplama != null) havaKaplama.invalidate();
      }
    });
  }

  private boolean HavaEfektleriniEkranaUygulaSonuc() {
    try {
      android.view.View content = form.findViewById(android.R.id.content);
      if (!(content instanceof android.view.ViewGroup)) return false;
      final android.view.ViewGroup root = (android.view.ViewGroup) content;
      if (havaKaplama != null && havaKaplama.getParent() == root) {
        havaKaplama.setVisibility(View.VISIBLE);
        havaKaplama.invalidate();
        return true;
      }
      if (havaKaplama != null && havaKaplama.getParent() instanceof android.view.ViewGroup) {
        ((android.view.ViewGroup) havaKaplama.getParent()).removeView(havaKaplama);
      }
      havaKaplama = new HavaKaplamaView(context);
      havaKaplama.setClickable(false);
      havaKaplama.setFocusable(false);
      if (Build.VERSION.SDK_INT >= 21) havaKaplama.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
      root.addView(havaKaplama, lp);
      havaKaplama.bringToFront();
      return true;
    } catch (Exception e) {
      android.util.Log.e("HaydutlarChat", "Yerel hava kaplamasi eklenemedi", e);
      return false;
    }
  }

  @SimpleFunction(description="Yerel hava animasyonlarini WebViewer kullanmadan Android ekraninin uzerinde gosterir. AIX kendi Canvas cizimini kullanir.")
  public void HavaEfektleriniEkranaUygula() {
    boolean sonuc = HavaEfektleriniEkranaUygulaSonuc();
    IslemSonucu("HavaEfektleriniEkranaUygula", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  @SimpleFunction(description="Ekrandaki yerel hava animasyon katmanini kaldirir; diger AIX ozelliklerini etkilemez.")
  public void HavaEfektleriniEkrandanKaldir() {
    form.runOnUiThread(new Runnable() {
      @Override public void run() {
        try {
          if (havaKaplama != null && havaKaplama.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) havaKaplama.getParent()).removeView(havaKaplama);
          }
          havaKaplama = null;
        } catch (Exception e) {
          android.util.Log.e("HaydutlarChat", "Yerel hava kaplamasi kaldirilamadi", e);
        }
      }
    });
  }

  private class HavaKaplamaView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long baslangic = android.os.SystemClock.uptimeMillis();
    HavaKaplamaView(Context c) { super(c); setWillNotDraw(false); }
    private float mod(float v,float m) { return ((v % m) + m) % m; }
    @Override protected void onDraw(Canvas c) {
      super.onDraw(c);
      final float w=getWidth(), h=getHeight();
      if(w<=0||h<=0) return;
      final long t=android.os.SystemClock.uptimeMillis()-baslangic;
      final int d=Math.max(1,Math.min(100,kayit.getInt("yerel_hava_yogunluk",45)));
      final int n=Math.max(5,Math.min(90,d*9/10));
      boolean snow=havaEtkin("kar"), rain=havaEtkin("yagmur"), fog=havaEtkin("sis");
      boolean cloud=havaEtkin("bulut"), sun=havaEtkin("gunes"), storm=havaEtkin("firtina");
      if(!snow&&!rain&&!fog&&!cloud&&!sun&&!storm) return;
      String tema=kayit.getString("yerel_hava_tema","otomatik");
      boolean dinamikTema=kayit.getBoolean("yerel_hava_dinamik_tema",true);
      int yerelSaat=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
      boolean gece="gece".equals(tema) ||
          (dinamikTema && "otomatik".equals(tema) && (yerelSaat>=19 || yerelSaat<6));
      p.setStyle(Paint.Style.FILL);
      if(gece){
        // Canvas katmani saydam kalir; yalnizca hafif gece tonu ve dekoratif gokyuzu cizilir.
        p.setColor(Color.argb(18,4,12,30));
        c.drawRect(0,0,w,h,p);
        p.setColor(Color.argb(190,220,232,255));
        float mr=Math.min(w,h)*0.035f, mx=w*0.82f, my=h*0.13f;
        android.graphics.Path ay=new android.graphics.Path();
        ay.moveTo(mx+mr*0.35f,my-mr);
        ay.cubicTo(mx-mr*0.75f,my-mr*0.72f,mx-mr*0.75f,my+mr*0.72f,mx+mr*0.35f,my+mr);
        ay.cubicTo(mx-mr*0.05f,my+mr*0.42f,mx-mr*0.05f,my-mr*0.42f,mx+mr*0.35f,my-mr);
        ay.close();
        c.drawPath(ay,p);
        for(int i=0;i<18;i++){
          float sx=mod(i*83.7f,w), sy=mod(i*47.9f,h*0.55f);
          int alpha=90+(int)(75*(0.5+0.5*Math.sin(t/700.0+i)));
          p.setColor(Color.argb(alpha,240,246,255));
          c.drawCircle(sx,sy,1.1f+(i%3)*0.45f,p);
        }
      }
      if(sun && !gece){
        p.setColor(Color.argb(170,255,218,105));
        float r=Math.min(w,h)*0.075f;
        c.drawCircle(w-r*1.8f,h*0.16f,r,p);
        p.setColor(Color.argb(35,255,225,130));
        c.drawCircle(w-r*1.8f,h*0.16f,r*1.65f,p);
      }
      if(cloud){
        p.setColor(gece ? Color.argb(115,150,164,185) : Color.argb(125,245,249,255));
        for(int i=0;i<4;i++){
          float x=mod(i*w*0.38f+(t*0.018f),w+180)-90;
          float y=h*(0.13f+i*0.115f);
          c.drawCircle(x,y,Math.min(w,h)*0.045f,p);
          c.drawCircle(x+Math.min(w,h)*0.055f,y-10,Math.min(w,h)*0.055f,p);
          c.drawCircle(x+Math.min(w,h)*0.11f,y,Math.min(w,h)*0.04f,p);
        }
      }
      if(fog){
        for(int i=0;i<5;i++){
          p.setColor(Color.argb(24+i%2*12,235,243,250));
          float y=h*(0.40f+i*0.115f)+(float)Math.sin(t/1800.0+i)*h*0.018f;
          c.drawRoundRect(-w*0.15f,y,w*1.15f,y+h*0.075f,h*0.04f,h*0.04f,p);
        }
      }
      if(snow){
        p.setColor(Color.argb(220,255,255,255));
        p.setStrokeWidth(1.4f);
        for(int i=0;i<n;i++){
          float x=mod(i*73.7f+(float)Math.sin(t/900.0+i)*18,w);
          float y=mod(i*97.3f+t*(0.025f+(i%5)*0.009f),h);
          float r=1.5f+(i%4)*0.8f;
          c.drawCircle(x,y,r,p);
        }
      }
      if(rain){
        p.setColor(Color.argb(150,190,222,255));
        p.setStrokeWidth(1.6f);
        for(int i=0;i<n;i++){
          float x=mod(i*53.9f-t*0.035f,w);
          float y=mod(i*83.1f+t*(0.32f+(i%4)*0.055f),h);
          c.drawLine(x,y,x-5,y+14+(i%4)*2,p);
        }
      }
      if(storm){
        long phase=t%6500L;
        if(phase>4200L&&phase<4380L || phase>4550L&&phase<4650L){
          p.setColor(Color.argb(75,255,255,255)); c.drawRect(0,0,w,h,p);
        }
        if(phase>4200L&&phase<4650L){
          p.setColor(Color.argb(230,255,244,170));p.setStrokeWidth(5f);
          PathEffectDummy.drawBolt(c,p,w*0.68f,h*0.20f,h*0.25f);
        }
      }
      if(snow||rain||fog||cloud||(sun&&!gece)||storm||gece) postInvalidateDelayed(33);
    }
  }

  private static final class PathEffectDummy {
    static void drawBolt(Canvas c,Paint p,float x,float y,float len) {
      android.graphics.Path path=new android.graphics.Path();
      path.moveTo(x,y);path.lineTo(x-18,y+len*0.42f);path.lineTo(x+2,y+len*0.42f);
      path.lineTo(x-24,y+len);p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeCap(Paint.Cap.ROUND);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
    }
  }

  private void havaAyarla(String anahtar,boolean etkin){kayit.edit().putBoolean("yerel_hava_"+anahtar,etkin).apply();}
  private boolean havaEtkin(String anahtar){return kayit.getBoolean("yerel_hava_"+anahtar,false);}

  @SimpleFunction(description="Yerel hava gorunumunu sec: kar, yagmur, sis, bulut, gunes, firtina veya temiz. Gercek hava verisi almaz. Gecersiz deger verilirse mevcut efektler korunur.")
  public void HavaKosulunuSec(String kosul){
    if(kosul==null){
      IslemSonucu("HavaKosulunuSec",false,"Kosul bos olamaz. Desteklenen degerler: kar, yagmur, sis, bulut, gunes, firtina, temiz.");
      return;
    }
    String k=kosul.trim().toLowerCase(Locale.ROOT);
    boolean kar=k.equals("kar")||k.equals("snow");
    boolean yagmur=k.equals("yagmur")||k.equals("yağmur")||k.equals("rain");
    boolean sis=k.equals("sis")||k.equals("fog");
    boolean bulut=k.equals("bulut")||k.equals("bulutlu")||k.equals("cloud");
    boolean gunes=k.equals("gunes")||k.equals("güneş")||k.equals("gunesli")||k.equals("sun");
    boolean firtina=k.equals("firtina")||k.equals("fırtına")||k.equals("simsek")||k.equals("şimşek")||k.equals("storm");
    boolean temiz=k.equals("temiz")||k.equals("clear");
    if(!(kar||yagmur||sis||bulut||gunes||firtina||temiz)){
      IslemSonucu("HavaKosulunuSec",false,"Gecersiz kosul. Desteklenen degerler: kar, yagmur, sis, bulut, gunes, firtina, temiz.");
      return;
    }
    havaAyarla("kar",kar);
    havaAyarla("yagmur",yagmur);
    havaAyarla("sis",sis);
    havaAyarla("bulut",bulut);
    havaAyarla("gunes",gunes);
    havaAyarla("firtina",firtina);
    HavaEfektiDegisti(temiz?"temiz":k);
    HavaEfektleriniEkranaUygulaSonuc();
    havaGorunumunuYenile();
    IslemSonucu("HavaKosulunuSec",true,"Yerel gorunum kosulu guncellendi.");
  }
  @SimpleFunction(description="Kar animasyonunu bagimsiz acar veya kapatir.") public void KarEfektiniEtkinlestir(boolean etkin){havaAyarla("kar",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Yagmur animasyonunu bagimsiz acar veya kapatir.") public void YagmurEfektiniEtkinlestir(boolean etkin){havaAyarla("yagmur",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Sis efektini bagimsiz acar veya kapatir.") public void SisEfektiniEtkinlestir(boolean etkin){havaAyarla("sis",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Bulut efektini bagimsiz acar veya kapatir.") public void BulutEfektiniEtkinlestir(boolean etkin){havaAyarla("bulut",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Gunes efektini bagimsiz acar veya kapatir.") public void GunesEfektiniEtkinlestir(boolean etkin){havaAyarla("gunes",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Firtina ve simsek efektini bagimsiz acar veya kapatir.") public void FirtinaEfektiniEtkinlestir(boolean etkin){havaAyarla("firtina",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Tum yerel hava efektlerini kapatir.") public void TumHavaEfektleriniKapat(){havaAyarla("kar",false);havaAyarla("yagmur",false);havaAyarla("sis",false);havaAyarla("bulut",false);havaAyarla("gunes",false);havaAyarla("firtina",false);havaGorunumunuYenile();}
  @SimpleFunction(description="Animasyon yogunlugunu 1-100 araliginda ayarlar.") public void EfektYogunluguAyarla(int yogunluk){kayit.edit().putInt("yerel_hava_yogunluk",Math.max(1,Math.min(100,yogunluk))).apply();havaGorunumunuYenile();}
  @SimpleFunction(description="Otomatik yerel gunduz/gece temasini acar veya kapatir.") public void DinamikTemayiEtkinlestir(boolean etkin){kayit.edit().putBoolean("yerel_hava_dinamik_tema",etkin).apply();HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Tema modunu otomatik, gunduz veya gece olarak ayarlar.") public void GunduzGeceModuAyarla(String mod){if(mod==null)return;String m=mod.trim().toLowerCase(Locale.ROOT);if(m.equals("otomatik")||m.equals("gunduz")||m.equals("gece")){kayit.edit().putString("yerel_hava_tema",m).apply();HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}}

  @SimpleFunction(description="Cevrimdisi animasyon HTML icerigini verir. Kodular WebViewer bileseninin LoadHtml bloguna aktararak ekranda goster.")
  public String HavaEfektiHTMLGetir(){
    boolean snow=havaEtkin("kar"),rain=havaEtkin("yagmur"),fog=havaEtkin("sis"),cloud=havaEtkin("bulut"),sun=havaEtkin("gunes"),storm=havaEtkin("firtina");
    String theme=kayit.getString("yerel_hava_tema","otomatik");
    boolean dinamik=kayit.getBoolean("yerel_hava_dinamik_tema",true);
    int yerelSaat=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    boolean night="gece".equals(theme)||(dinamik&&"otomatik".equals(theme)&&(yerelSaat>=19||yerelSaat<6));
    int density=kayit.getInt("yerel_hava_yogunluk",45);
    String bg=night?"#081326":"#78b8e0";
    StringBuilder h=new StringBuilder(12000);
    h.append("<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'><meta charset='utf-8'><style>");
    h.append("html,body{margin:0;width:100%;height:100%;overflow:hidden;background:").append(bg).append(";}");
    h.append(".scene{position:relative;width:100%;height:100%;overflow:hidden;background:linear-gradient(").append(night?"#071225,#263b58":"#77b9e5,#d5eaf7").append(");}");
    h.append(".snow{position:absolute;top:-12%;color:#fff;font-size:").append(8+density/12).append("px;animation:fall linear infinite;opacity:.9}@keyframes fall{to{transform:translate3d(35px,120vh,0) rotate(360deg)}}");
    h.append(".drop{position:absolute;top:-20%;height:").append(10+density/4).append("px;width:2px;background:#c5e5ff;opacity:.75;animation:rain linear infinite}@keyframes rain{to{transform:translate3d(-30px,125vh,0)}}");
    h.append(".fog{position:absolute;left:-30%;width:160%;height:9%;border-radius:50%;background:rgba(245,250,255,.28);filter:blur(12px);animation:drift 18s ease-in-out infinite alternate}@keyframes drift{to{transform:translateX(18%)}}");
    h.append(".cloud{position:absolute;width:28vw;height:9vw;min-height:35px;border-radius:60px;background:").append(night?"#8795a8":"#f2f6f9").append(";box-shadow:0 8px 18px #0002;animation:cloud 42s linear infinite}@keyframes cloud{from{transform:translateX(-45vw)}to{transform:translateX(130vw)}}");
    h.append(".sun{position:absolute;right:12%;top:12%;width:18vw;height:18vw;border-radius:50%;background:#ffdf75;box-shadow:0 0 45px 18px #ffe89a88}");
    h.append(".flash{position:absolute;inset:0;background:#fff;opacity:0;animation:flash 7s infinite}@keyframes flash{0%,91%,94%,100%{opacity:0}92%,93%{opacity:.65}}");
    h.append(".bolt{position:absolute;left:60%;top:34%;width:0;height:0;border-left:18px solid transparent;border-right:8px solid transparent;border-top:65px solid #fff4a8;filter:drop-shadow(0 0 8px #fff);}");
    h.append("</style></head><body><div class='scene'>");
    int count=Math.max(3,Math.min(70,density*7/10));
    if(snow)for(int i=0;i<count;i++)h.append("<span class='snow' style='left:").append((i*37)%100).append("%;animation-duration:").append(5+(i%7)).append("s;animation-delay:-").append(i%9).append("s'>❄</span>");
    if(rain)for(int i=0;i<count;i++)h.append("<i class='drop' style='left:").append((i*29)%100).append("%;animation-duration:").append(1+(i%5)*.25).append("s;animation-delay:-").append(i%4).append("s'></i>");
    if(fog)for(int i=0;i<4;i++)h.append("<i class='fog' style='top:").append(42+i*13).append("%;animation-delay:-").append(i*3).append("s'></i>");
    if(cloud)for(int i=0;i<3;i++)h.append("<i class='cloud' style='top:").append(12+i*17).append("%;animation-delay:-").append(i*13).append("s'></i>");
    if(sun)h.append("<i class='sun'></i>");
    if(storm)h.append("<i class='flash'></i><i class='bolt'></i>");
    h.append("</div></body></html>");
    return h.toString();
  }
  @SimpleEvent(description="Yerel hava efekti secimi degistiginde tetiklenir.")
  public void HavaEfektiDegisti(String kosul){EventDispatcher.dispatchEvent(this,"HavaEfektiDegisti",kosul);}



}

// CI: build cleaned AIX artifact.

// Build trigger: unified status-time engine validation correction.

// Build trigger: four direct-text time blocks and updated AIX validation.

// Build trigger: exact legacy block-name validation.

// Build trigger: corrected exact-name regex validation.
||ch=='['||ch==']'||ch<0x20)throw new IOException("Veri konumu gecersiz");}
    }}
    StringBuilder url=new StringBuilder(clean).append("/");if(p.length()>0)url.append(Uri.encode(p,"/"));url.append(".json");
    if(token!=null&&token.length()>0)url.append("?auth=").append(URLEncoder.encode(token,"UTF-8"));
    return url.toString();
  }
  private String firebaseMetinIstek(String method,String base,String path,String token,String payload){
    HttpURLConnection connection=null;
    try{
      String address=firebaseIstekAdresiniHazirla(base,path,token,"PUT".equals(method));
      byte[] bytes=payload==null?new byte[0]:payload.getBytes("UTF-8");
      if(bytes.length>64L*1024L*1024L)return "BASARILI=false\nHATA=Veri 64 MB sinirini asti";
      connection=(HttpURLConnection)new URL(address).openConnection();connection.setRequestMethod(method);
      connection.setConnectTimeout(15000);connection.setReadTimeout(30000);connection.setRequestProperty("Accept","application/json");
      if("PUT".equals(method)){connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
        connection.setFixedLengthStreamingMode(bytes.length);OutputStream out=connection.getOutputStream();try{out.write(bytes);out.flush();}finally{out.close();}}
      int status=connection.getResponseCode();InputStream response=status>=200&&status<300?connection.getInputStream():connection.getErrorStream();String body="";
      if(response!=null){ByteArrayOutputStream out=new ByteArrayOutputStream();try{kopyalaSinirli(response,out,64L*1024L*1024L);}finally{response.close();}body=out.toString("UTF-8");}
      boolean ok=status>=200&&status<300;String content=firebaseGelenVerisiniMetneCevir(body);
      return "BASARILI="+ok+"\nHTTP_KODU="+status+"\nISLEM="+("GET".equals(method)?"VERI_ALMA":"VERI_GONDERME")+"\nKONUM="+(path==null?"":path)+"\n"+(ok?"VERI:\n":"HATA:\n")+content;
    }catch(Exception e){return "BASARILI=false\nHATA="+(e.getMessage()==null?"Ag istegi tamamlanamadi":e.getMessage());}
    finally{if(connection!=null)connection.disconnect();}
  }
  private void firebaseMetinAktariminiBaslat(final String islem,final String method,final String base,final String path,final String token,final String payload){
    new Thread(new Runnable(){public void run(){
      final String result=firebaseMetinIstek(method,base,path,token,payload);final boolean ok=result.startsWith("BASARILI=true\n");
      form.runOnUiThread(new Runnable(){public void run(){FirebaseMetinAktarimSonucu(islem,ok,result);}});
    }},"Haydutlar-Firebase-Metin").start();
  }

  @SimpleFunction(description="Yerel parola ile dogrulanmis TXT yedeginin acilmis veri metnini verir; veriyi otomatik olarak baska bir yere yazmaz.")
  public String OtomatikYedeklemeGeriYuklemeIceriginiGetir(String dosyaYolu){
    try{return txtYedekCoz(context,dosyaYolu,txtYedekParolasiniGetir(context));}catch(Exception e){return "";}
  }
  private boolean OtomatikYedegiDisariAktarSonuc(String kaynakYolu,String hedefYol){
    try {
      File src=new File(kaynakYolu),dst=new File(hedefYol);
      if(!src.isFile() || src.length()>TXT_YEDEK_MAKS_DOSYA_BAYT || src.getCanonicalPath().equals(dst.getCanonicalPath())) return false;
      File parent=dst.getParentFile(); if(parent!=null&&!parent.exists()&&!parent.mkdirs())return false;
      InputStream in=new FileInputStream(src); OutputStream out=new FileOutputStream(dst);
      try{kopyalaSinirli(in,out,TXT_YEDEK_MAKS_DOSYA_BAYT);out.flush();}finally{in.close();out.close();}
      return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Uygulama ozelindeki sifreli TXT yedegini kullanicinin belirttigi hedef dosyaya aktarir; hedefe yazma izni gerekir")
  public void OtomatikYedegiDisariAktar(String kaynakYolu,String hedefYol) {
    boolean sonuc = OtomatikYedegiDisariAktarSonuc(kaynakYolu, hedefYol);
    IslemSonucu("OtomatikYedegiDisariAktar", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Yeni otomatik yedekleme sisteminin son degisiklik zamanini Unix milisaniye olarak verir")
  public long OtomatikYedeklemeSonDegisiklikZamani(){return context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getLong("lastChangeAt",0);}
  @SimpleFunction(description="Yeni otomatik yedekleme sisteminin son veri SHA-256 ozetini verir")
  public String OtomatikYedeklemeVeriOzetiniGetir(){return context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getString("lastInputHash","");}


  // NFC SONRASI ORTAK OTURUM VE AKTARIM DURUMU. GERCEK TASIMA ICIN UYGULAMA TASIMA KANALINI SAGLAMALIDIR.
  @SimpleFunction(description="Wi-Fi, mobil ag veya Bluetooth baglanti durumunu okunabilir metinle bildirir; NFC eslesmesini tek basina aktarim kanali saymaz")
  public String CihazlarArasiBaglantiDurumuGetir(){
    try{
      JSONObject j=new JSONObject(); j.put("ag",agBaglantiTuru(context));
      android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
      android.net.NetworkInfo ni=cm==null?null:cm.getActiveNetworkInfo();
      j.put("internet",ni!=null&&ni.isConnected());
      j.put("nfc",NFCEtkinMi());
      j.put("bluetooth",context.getPackageManager().hasSystemFeature("android.hardware.bluetooth"));
      j.put("wifiDirect",context.getPackageManager().hasSystemFeature("android.hardware.wifi.direct"));
      JSONArray ips=new JSONArray();java.util.Enumeration<java.net.NetworkInterface> nets=java.net.NetworkInterface.getNetworkInterfaces();
      while(nets!=null&&nets.hasMoreElements()){java.net.NetworkInterface ni2=nets.nextElement();java.util.Enumeration<java.net.InetAddress> addrs=ni2.getInetAddresses();
        while(addrs.hasMoreElements()){java.net.InetAddress ip=addrs.nextElement();if(!ip.isLoopbackAddress()&&ip instanceof java.net.Inet4Address&&ip.isSiteLocalAddress())ips.put(ip.getHostAddress());}}
      j.put("yerelIPv4",ips);return jsonMetniniDuzYaziyaCevir(j.toString());
    }catch(Exception e){return "INTERNET: kullanilamiyor";}
  }
  @SimpleFunction(description="Onayli NFC eslesmesi ve ag erisimi varsa ortak oturum kaydi acar; veri tasima soketi kurmaz")
  public String OrtakSifreliOturumBaslat(String oturumEtiketi){
    try{
      if(!kayit.getBoolean("nfc_peer_approved",false)||kayit.getString("nfc_peer_alias","").length()==0)return "";
      String network=agBaglantiTuru(context); if("bilinmiyor".equals(network))return "";
      String id=UUID.randomUUID().toString();
      JSONObject j=new JSONObject(); j.put("id",id); j.put("etiket",oturumEtiketi==null?"":oturumEtiketi);
      j.put("baslangic",System.currentTimeMillis()); j.put("aktif",true); j.put("parmakIzi",kayit.getString("nfc_peer_fingerprint",""));
      j.put("ag",network);
      kayit.edit().putString("ortakSifreliOturum",j.toString()).apply(); return id;
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Ortak sifreli oturumun aktiflik ve eslesme bilgilerini okunabilir metin olarak verir")
  public String OrtakSifreliOturumDurumunuGetir(){
    try{
      JSONObject j=new JSONObject(kayit.getString("ortakSifreliOturum","{}"));
      boolean active=j.optBoolean("aktif",false)&&kayit.getBoolean("nfc_peer_approved",false);
      j.put("aktif",active); j.put("baglanti",agBaglantiTuru(context)); return jsonMetniniDuzYaziyaCevir(j.toString());
    }catch(Exception e){return "AKTIF: false";}
  }
  private boolean OrtakSifreliOturumuKapatSonuc(){
    try{
      JSONObject j=new JSONObject(kayit.getString("ortakSifreliOturum","{}")); j.put("aktif",false); j.put("bitis",System.currentTimeMillis());
      kayit.edit().putString("ortakSifreliOturum",j.toString()).putInt("aktarimYuzdesi",0).apply(); return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Ortak sifreli oturumu kapatir ve aktarim durumunu sifirlar")
  public void OrtakSifreliOturumuKapat() {
    boolean sonuc = OrtakSifreliOturumuKapatSonuc();
    IslemSonucu("OrtakSifreliOturumuKapat", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean CihazlarArasiAktarimYuzdesiAyarlaSonuc(int yuzde){
    try {
      if(yuzde<0||yuzde>100||!new JSONObject(kayit.getString("ortakSifreliOturum","{}")).optBoolean("aktif",false))return false;
      kayit.edit().putInt("aktarimYuzdesi",yuzde).apply(); return true;
    } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Aktarim yuzdesini 0-100 araliginda kaydeder; aktarimi gerceklestirmez, arayuz ilerleme durumunu tutar")
  public void CihazlarArasiAktarimYuzdesiAyarla(int yuzde) {
    boolean sonuc = CihazlarArasiAktarimYuzdesiAyarlaSonuc(yuzde);
    IslemSonucu("CihazlarArasiAktarimYuzdesiAyarla", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Ortak oturumun kaydedilmis aktarim yuzdesini verir")
  public int CihazlarArasiAktarimYuzdesiniGetir(){return kayit.getInt("aktarimYuzdesi",0);}
  @SimpleFunction(description="Alinan aktarim verisinin SHA-256 ozetini beklenen ozetle karsilastirir; basariliysa oturum aktarimini tamamlandi isaretler")
  public boolean CihazlarArasiAktarimTamamlandiDogrula(String alinanVeri,String beklenenSHA256){
    try{
      if(!new JSONObject(kayit.getString("ortakSifreliOturum","{}")).optBoolean("aktif",false))return false;
      boolean ok=VeriSHA256Dogrula(alinanVeri,beklenenSHA256);
      if(ok)kayit.edit().putInt("aktarimYuzdesi",100).putLong("aktarimTamamlanmaZamani",System.currentTimeMillis()).apply();
      return ok;
    }catch(Exception e){return false;}
  }

  // GERCEK ARTIMLI HCA: SHA-256 parca dedup, sifreli parca depolama ve manifest.
  @SimpleFunction(description="Veriyi SHA-256 parcalarina ayirip yalnizca yeni parcalari sifreli saklar; manifest yolu dondurur")
  public String OtomatikYedeklemeArtimliYedekOlustur(String veri,int parcaBoyutu){
    try{byte[] all=(veri==null?"":veri).getBytes("UTF-8");if(all.length>64L*1024L*1024L)return "";
      int chunk=Math.max(16384,Math.min(262144,parcaBoyutu));
      File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");if(!root.exists()&&!root.mkdirs())return "";
      File backups=new File(context.getFilesDir(),"haydutlar_auto_backups");if(!backups.exists()&&!backups.mkdirs())return "";
      JSONArray refs=new JSONArray();int count=0;
      for(int off=0;off<all.length;off+=chunk){int len=Math.min(chunk,all.length-off);byte[] part=Arrays.copyOfRange(all,off,off+len);
        String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(part));File cf=new File(root,hash+".chunk");
        if(!cf.isFile()){String enc=aesSifrele(AUTO_BACKUP_ALIAS,android.util.Base64.encodeToString(part,android.util.Base64.NO_WRAP));
          FileOutputStream out=new FileOutputStream(cf);try{out.write(enc.getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}}
        refs.put(hash);count++;Arrays.fill(part,(byte)0);
      }
      JSONObject m=new JSONObject();m.put("format","HAYDUTLAR-HCA-DELTA-1");m.put("version",1);m.put("timestamp",System.currentTimeMillis());
      m.put("chunkSize",chunk);m.put("totalBytes",all.length);m.put("chunkCount",count);m.put("chunks",refs);
      File mf=new File(backups,"artimli_"+System.currentTimeMillis()+".hca");FileOutputStream out=new FileOutputStream(mf);
      try{out.write(m.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}return mf.getAbsolutePath();
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Artimli yedek hatasi",e);return "";}
  }
  private String OtomatikYedeklemeArtimliYedegiGeriKurDahili(String manifestYolu){
    ByteArrayOutputStream all=new ByteArrayOutputStream();try{
      JSONObject m=new JSONObject(dosyaOkuSinirli(new File(manifestYolu),90L*1024L*1024L));
      if("HAYDUTLAR-HCA-PORTABLE-1".equals(m.optString("format"))){
        JSONObject manifest=new JSONObject(m.getString("manifest"));JSONArray packed=m.getJSONArray("chunks");
        File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");if(!root.exists()&&!root.mkdirs())return "";
        for(int i=0;i<packed.length();i++){JSONObject item=packed.getJSONObject(i);String hash=item.getString("hash");
          if(!hash.matches("[A-F0-9]{64}"))return "";byte[] part=android.util.Base64.decode(item.getString("data"),2);
          if(!sha256Hex(part).equals(hash))return "";String enc=aesSifrele(AUTO_BACKUP_ALIAS,android.util.Base64.encodeToString(part,2));
          File cf=new File(root,hash+".chunk");FileOutputStream fo=new FileOutputStream(cf);try{fo.write(enc.getBytes("UTF-8"));fo.getFD().sync();}finally{fo.close();}
          Arrays.fill(part,(byte)0);
        }
        File dir=new File(context.getFilesDir(),"haydutlar_auto_backups");if(!dir.exists()&&!dir.mkdirs())return "";
        File mf=File.createTempFile("haydutlar_portable_",".hca",dir);FileOutputStream mo=new FileOutputStream(mf);
        try{mo.write(manifest.toString().getBytes("UTF-8"));mo.getFD().sync();}finally{mo.close();}
        return OtomatikYedeklemeArtimliYedegiGeriKur(mf.getAbsolutePath());
      }
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(m.optString("format"))||m.optInt("version")!=1)return "";
      JSONArray refs=m.getJSONArray("chunks");if(refs.length()>4096)return "";File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      for(int i=0;i<refs.length();i++){String hash=refs.getString(i);if(!hash.matches("[A-F0-9]{64}"))return "";
        String enc=dosyaOkuSinirli(new File(root,hash+".chunk"),1024L*1024L);
        byte[] part=android.util.Base64.decode(aesCoz(AUTO_BACKUP_ALIAS,enc),2);
        if(!sha256Hex(part).equals(hash))return "";
        if(all.size()+part.length>64L*1024L*1024L)return "";all.write(part);Arrays.fill(part,(byte)0);}
      if(all.size()!=m.optLong("totalBytes",-1))return "";return all.toString("UTF-8");
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Artimli yedegi dogrulayarak orijinal veriyi tur-korumali metin belgesi olarak verir")
  public String OtomatikYedeklemeArtimliYedegiGeriKur(String manifestYolu){
    return firebaseMetniniNormalizeEt(OtomatikYedeklemeArtimliYedegiGeriKurDahili(manifestYolu));
  }

  private boolean OtomatikYedeklemeTasinabilirArtimliPaketiOlusturSonuc(String manifestYolu,String hedefYolu,String parola){
    File temp=null;try{
      JSONObject manifest=new JSONObject(dosyaOkuSinirli(new File(manifestYolu),4L*1024L*1024L));
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format")))return false;
      JSONArray refs=manifest.getJSONArray("chunks"),packed=new JSONArray();File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      if(refs.length()>4096)return false;long total=0;
      for(int i=0;i<refs.length();i++){String hash=refs.getString(i);if(!hash.matches("[A-F0-9]{64}"))return false;
        String encrypted=dosyaOkuSinirli(new File(root,hash+".chunk"),1024L*1024L);
        byte[] part=android.util.Base64.decode(aesCoz(AUTO_BACKUP_ALIAS,encrypted),2);
        if(!sha256Hex(part).equals(hash))return false;total+=part.length;if(total>48L*1024L*1024L)return false;
        JSONObject item=new JSONObject();item.put("hash",hash);item.put("data",android.util.Base64.encodeToString(part,2));packed.put(item);Arrays.fill(part,(byte)0);
      }
      if(total!=manifest.optLong("totalBytes",-1))return false;
      JSONObject portable=new JSONObject();portable.put("format","HAYDUTLAR-HCA-PORTABLE-1");portable.put("version",1);
      portable.put("manifest",manifest.toString());portable.put("chunks",packed);
      temp=new File(context.getCacheDir(),"portable_"+System.currentTimeMillis()+".hca");
      FileOutputStream out=new FileOutputStream(temp);try{out.write(portable.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}
      return OtomatikYedeklemeParolaylaKilitleSonuc(temp.getAbsolutePath(),hedefYolu,parola);
    }catch(Exception e){return false;}finally{if(temp!=null)temp.delete();}
  }

  @SimpleFunction(description="Artimli HCA manifestini ve butun parcalarini parola korumali tek tasinabilir dosyaya paketler")
  public void OtomatikYedeklemeTasinabilirArtimliPaketiOlustur(String manifestYolu,String hedefYolu,String parola) {
    boolean sonuc = OtomatikYedeklemeTasinabilirArtimliPaketiOlusturSonuc(manifestYolu, hedefYolu, parola);
    IslemSonucu("OtomatikYedeklemeTasinabilirArtimliPaketiOlustur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  private boolean OtomatikYedeklemeParolaylaKilitleSonuc(String kaynakYolu,String hedefYolu,String parola){
    byte[] raw=null;try{if(parola==null||parola.length()<12)return false;File src=new File(kaynakYolu);if(!src.isFile()||src.length()>70L*1024L*1024L)return false;
      raw=dosyaOkuSinirli(src,70L*1024L*1024L).getBytes("UTF-8");byte[] salt=new byte[16];rastgele.nextBytes(salt);byte[] compressed=gzipBytes(raw);
      javax.crypto.SecretKey k=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(parola.toCharArray(),salt,210000,256));
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(k.getEncoded(),"AES"));byte[] encrypted=c.doFinal(compressed);
      JSONObject j=new JSONObject();j.put("format","HAYDUTLAR-HCA-LOCK-1");j.put("version",1);j.put("salt",android.util.Base64.encodeToString(salt,2));
      j.put("iv",android.util.Base64.encodeToString(c.getIV(),2));j.put("data",android.util.Base64.encodeToString(encrypted,2));
      File dst=new File(hedefYolu);File parent=dst.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())return false;
      FileOutputStream out=new FileOutputStream(dst);try{out.write(j.toString().getBytes("UTF-8"));out.getFD().sync();}finally{out.close();}return true;
    }catch(Exception e){return false;}finally{if(raw!=null)Arrays.fill(raw,(byte)0);}
  }

  @SimpleFunction(description="HCA yedegini kullanici parolasi ile AES-GCM ikinci katmanda kilitleyip hedefe yazar; parola en az 12 karakter")
  public void OtomatikYedeklemeParolaylaKilitle(String kaynakYolu,String hedefYolu,String parola) {
    boolean sonuc = OtomatikYedeklemeParolaylaKilitleSonuc(kaynakYolu, hedefYolu, parola);
    IslemSonucu("OtomatikYedeklemeParolaylaKilitle", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean OtomatikYedeklemeKilidiniAcSonuc(String kilitliYol,String parola,String hedefYol){
    byte[] plain=null;try{if(parola==null||parola.length()<12)return false;JSONObject j=new JSONObject(dosyaOkuSinirli(new File(kilitliYol),90L*1024L*1024L));
      if(!"HAYDUTLAR-HCA-LOCK-1".equals(j.optString("format"))||j.optInt("version")!=1)return false;
      javax.crypto.SecretKey k=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(parola.toCharArray(),android.util.Base64.decode(j.getString("salt"),2),210000,256));
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(k.getEncoded(),"AES"),new GCMParameterSpec(128,android.util.Base64.decode(j.getString("iv"),2)));
      plain=gunzipBytes(c.doFinal(android.util.Base64.decode(j.getString("data"),2)),70L*1024L*1024L);JSONObject check=new JSONObject(new String(plain,"UTF-8"));
      String fmt=check.optString("format");if(!"HAYDUTLAR-AUTO-1".equals(fmt)&&!"HAYDUTLAR-HCA-DELTA-1".equals(fmt)&&!"HAYDUTLAR-HCA-PORTABLE-1".equals(fmt))return false;
      File dst=new File(hedefYol);File parent=dst.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())return false;
      FileOutputStream out=new FileOutputStream(dst);try{out.write(plain);out.getFD().sync();}finally{out.close();}return true;
    }catch(Exception e){return false;}finally{if(plain!=null)Arrays.fill(plain,(byte)0);}
  }

  @SimpleFunction(description="Parola kilitli HCA paketini acar, HCA icerik turunu dogrular ve hedef dosyaya yazar")
  public void OtomatikYedeklemeKilidiniAc(String kilitliYol,String parola,String hedefYol) {
    boolean sonuc = OtomatikYedeklemeKilidiniAcSonuc(kilitliYol, parola, hedefYol);
    IslemSonucu("OtomatikYedeklemeKilidiniAc", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="HCA dosyasinin SHA-256 ozetini verir")
  public String OtomatikYedeklemeSHA256Getir(String dosyaYolu){try{File f=new File(dosyaYolu);if(!f.isFile()||f.length()>90L*1024L*1024L)return "";
    MessageDigest md=MessageDigest.getInstance("SHA-256");InputStream in=new FileInputStream(f);byte[] b=new byte[8192];int n;try{while((n=in.read(b))!=-1)md.update(b,0,n);}finally{in.close();}return hexDizisi(md.digest());
    }catch(Exception e){return "";}}



  private String OtomatikYedeklemeVeritabaninaGeriYukleDahili(String yedekYolu,String veritabaniURL,String dugumYolu,String kimlikTokeni){
    if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper()) return "{\"basarili\":false,\"hata\":\"Ana is parcaciginda ag istegi engellendi; OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat blogunu kullanin\"}";
    HttpURLConnection conn=null;
    try{
      if(veritabaniURL==null||!veritabaniURL.startsWith("https://"))return "{\"basarili\":false,\"hata\":\"HTTPS Firebase RTDB adresi gerekli\"}";
      JSONObject backup=new JSONObject(dosyaOkuSinirli(new File(yedekYolu),90L*1024L*1024L));String fmt=backup.optString("format"),content;
      if("HAYDUTLAR-AUTO-1".equals(fmt))content=aesCoz(AUTO_BACKUP_ALIAS,backup.getString("payload"));
      else if("HAYDUTLAR-HCA-DELTA-1".equals(fmt)||"HAYDUTLAR-HCA-PORTABLE-1".equals(fmt))content=OtomatikYedeklemeArtimliYedegiGeriKurDahili(yedekYolu);
      else return "{\"basarili\":false,\"hata\":\"Desteklenmeyen yedek formati\"}";
      if(content.startsWith(METIN_BELGESI_BASLIK+"\n"))content=firebaseWireDegeriniHazirla(content);
      else if(!isJsonMetin(content))return "{\"basarili\":false,\"hata\":\"Yedek metin belgesi veya desteklenen eski veri biciminde degil\"}";
      String base=veritabaniURL.trim();while(base.endsWith("/"))base=base.substring(0,base.length()-1);
      java.net.URL u=new java.net.URL(base);String host=u.getHost().toLowerCase(Locale.US);
      if(!(host.endsWith(".firebasedatabase.app")||host.endsWith(".firebaseio.com")))return "{\"basarili\":false,\"hata\":\"Yalnizca Firebase Realtime Database HTTPS adresi kabul edilir\"}";
      String path=dugumYolu==null?"":dugumYolu.trim();while(path.startsWith("/"))path=path.substring(1);while(path.endsWith("/"))path=path.substring(0,path.length()-1);if(path.length()==0)return "{\"basarili\":false,\"hata\":\"Guvenlik icin veritabani kokune geri yukleme engellendi; hedef dugum belirtin\"}";
      StringBuilder full=new StringBuilder(base).append("/");if(path.length()>0)full.append(android.net.Uri.encode(path,"/"));full.append(".json");
      if(kimlikTokeni!=null&&kimlikTokeni.length()>0)full.append("?auth=").append(java.net.URLEncoder.encode(kimlikTokeni,"UTF-8"));
      conn=(HttpURLConnection)new java.net.URL(full.toString()).openConnection();conn.setRequestMethod("PUT");conn.setConnectTimeout(15000);conn.setReadTimeout(30000);conn.setDoOutput(true);
      conn.setRequestProperty("Content-Type","application/json; charset=utf-8");byte[] bytes=content.getBytes("UTF-8");
      if(bytes.length>64L*1024L*1024L)return "{\"basarili\":false,\"hata\":\"Geri yukleme 64 MB sinirini asti\"}";
      conn.setFixedLengthStreamingMode(bytes.length);OutputStream out=conn.getOutputStream();try{out.write(bytes);out.flush();}finally{out.close();}
      int status=conn.getResponseCode();InputStream response=status>=200&&status<400?conn.getInputStream():conn.getErrorStream();String body="";
      if(response!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();try{kopyalaSinirli(response,b,1024L*1024L);}finally{response.close();}body=b.toString("UTF-8");}
      JSONObject result=new JSONObject();result.put("basarili",status>=200&&status<300);result.put("httpKodu",status);result.put("hedef",path.length()==0?"/":path);result.put("yanit",body);return result.toString();
    }catch(Exception e){try{JSONObject j=new JSONObject();j.put("basarili",false);j.put("hata",e.getMessage());return j.toString();}catch(Exception ignored){return "{\"basarili\":false}";}}
    finally{if(conn!=null)conn.disconnect();}
  }



  @SimpleFunction(description="Firebase veri konumundaki kaydi arka planda alir ve tur-korumali TXT metin belgesi olarak bildirir. Kok konum okunabilir.")
  public void FirebaseVerisiniMetinOlarakGetir(final String veritabaniURL,final String dugumYolu,final String kimlikTokeni){
    firebaseMetinAktariminiBaslat("ALMA","GET",veritabaniURL,dugumYolu,kimlikTokeni,null);
    IslemSonucu("FirebaseVerisiniMetinOlarakGetir",true,"Veri alma istegi baslatildi; sonuc FirebaseMetinAktarimSonucu olayinda bildirilecek.");
  }
  @SimpleFunction(description="Verilen metin belgesini Firebase veri konumuna arka planda gonderir. Duz metin degerleri metin olarak saklanir; tur-korumali belge yapisi korunur.")
  public void FirebaseVerisiniMetinOlarakGonder(final String veritabaniURL,final String dugumYolu,final String kimlikTokeni,final String veriMetni){
    try{
      final String wire=firebaseWireDegeriniHazirla(veriMetni);
      firebaseMetinAktariminiBaslat("GONDERME","PUT",veritabaniURL,dugumYolu,kimlikTokeni,wire);
      IslemSonucu("FirebaseVerisiniMetinOlarakGonder",true,"Veri gonderme istegi baslatildi; sonuc FirebaseMetinAktarimSonucu olayinda bildirilecek.");
    }catch(Exception e){IslemSonucu("FirebaseVerisiniMetinOlarakGonder",false,"Metin belgesi okunamadi; veri gonderilmedi.");}
  }
  @SimpleEvent(description="Firebase veri alma veya gonderme isleminin basarisini ve TXT bicimindeki sonucunu bildirir.")
  public void FirebaseMetinAktarimSonucu(String islem,boolean basarili,String sonucMetni){
    EventDispatcher.dispatchEvent(this,"FirebaseMetinAktarimSonucu",islem,basarili,sonucMetni);
  }

  @SimpleFunction(description="Dogrulanmis yedegi secilen Firebase veri konumuna geri yukler ve sonucu okunabilir metin olarak verir")
  public String OtomatikYedeklemeVeritabaninaGeriYukle(String yedekYolu,String veritabaniURL,String dugumYolu,String kimlikTokeni){
    return jsonMetniniDuzYaziyaCevir(OtomatikYedeklemeVeritabaninaGeriYukleDahili(yedekYolu,veritabaniURL,dugumYolu,kimlikTokeni));
  }

  private boolean OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslatSonuc(final String yedekYolu,final String veritabaniURL,final String dugumYolu,final String kimlikTokeni){
    if(yedekYolu==null||veritabaniURL==null||dugumYolu==null)return false;
    new Thread(new Runnable(){public void run(){
      final String result=OtomatikYedeklemeVeritabaninaGeriYukleDahili(yedekYolu,veritabaniURL,dugumYolu,kimlikTokeni);
      try{final JSONObject j=new JSONObject(result);form.runOnUiThread(new Runnable(){public void run(){
        OtomatikYedeklemeVeritabaniSonucu(j.optBoolean("basarili",false),jsonMetniniDuzYaziyaCevir(result));
      }});}catch(Exception e){form.runOnUiThread(new Runnable(){public void run(){OtomatikYedeklemeVeritabaniSonucu(false,jsonMetniniDuzYaziyaCevir(result));}});}
    }},"Haydutlar-DB-GeriYukleme").start();return true;
  }

  @SimpleFunction(description="Firebase Realtime Database geri yuklemesini arka planda baslatir; sonuc OtomatikYedeklemeVeritabaniSonucu olayiyla bildirilir")
  public void OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat(final String yedekYolu,final String veritabaniURL,final String dugumYolu,final String kimlikTokeni) {
    boolean sonuc = OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslatSonuc(yedekYolu, veritabaniURL, dugumYolu, kimlikTokeni);
    IslemSonucu("OtomatikYedeklemeVeritabaninaGeriYuklemeyiBaslat", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }
  @SimpleEvent(description="Arka planda calisan Firebase Realtime Database geri yuklemesinin okunabilir sonucunu bildirir")
  public void OtomatikYedeklemeVeritabaniSonucu(boolean basarili,String sonucMetni){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeVeritabaniSonucu",basarili,sonucMetni);
  }


  // GERCEK CIHAZLAR ARASI TASIMA: NFC ile onaylanmis ortak anahtar + ayni yerel ag TCP.
  private volatile java.net.ServerSocket cihazAktarimSunucusu;
  private volatile boolean cihazAktarimSunucusuCalisiyor=false;
  private static final long CIHAZ_AKTARIM_MAKS=64L*1024L*1024L;

  private void aktarimOlay(final boolean ok,final String mesaj,final String yol,final long bayt){
    form.runOnUiThread(new Runnable(){public void run(){CihazlarArasiAktarimSonucu(ok,mesaj,yol,bayt);}});
  }
  private static String sha256Hex(byte[] b)throws Exception{return hexDizisi(MessageDigest.getInstance("SHA-256").digest(b));}

  private boolean CihazlarArasiSunucuyuBaslatSonuc(final int port,final String hedefGoreliYol){
    if(port<1024||port>65535||hedefGoreliYol==null||hedefGoreliYol.trim().length()==0||!kayit.getBoolean("nfc_peer_approved",false))return false;
    try{
      if(cihazAktarimSunucusu!=null)cihazAktarimSunucusu.close();
      final java.net.ServerSocket server=new java.net.ServerSocket();server.setReuseAddress(true);
      server.bind(new java.net.InetSocketAddress(port),1);server.setSoTimeout(120000);
      cihazAktarimSunucusu=server;cihazAktarimSunucusuCalisiyor=true;
      new Thread(new Runnable(){public void run(){
        boolean ok=false;String message="Aktarim basarisiz";long size=0;
        try{
          java.net.Socket socket=server.accept();socket.setSoTimeout(120000);
          DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
          byte[] challenge=new byte[32];rastgele.nextBytes(challenge);
          DataOutputStream challengeOut=new DataOutputStream(socket.getOutputStream());
          challengeOut.write(challenge);challengeOut.flush();
          byte[] receivedMac=new byte[32];in.readFully(receivedMac);
          byte[] authKey=nfcOrtakAnahtariniCoz(),expectedMac;
          try{javax.crypto.Mac authMac=javax.crypto.Mac.getInstance("HmacSHA256");
            authMac.init(new SecretKeySpec(authKey,"HmacSHA256"));expectedMac=authMac.doFinal(challenge);
          }finally{Arrays.fill(authKey,(byte)0);Arrays.fill(challenge,(byte)0);}
          if(!MessageDigest.isEqual(receivedMac,expectedMac))throw new SecurityException("Gonderici NFC ortak anahtariyla dogrulanamadi");
          Arrays.fill(receivedMac,(byte)0);Arrays.fill(expectedMac,(byte)0);
          if(!"HCHAT-FILE-1".equals(in.readUTF()))throw new IOException("Protokol uyusmuyor");
          long plainLen=in.readLong();String expected=in.readUTF();int ivLen=in.readInt();
          if(plainLen<0||plainLen>CIHAZ_AKTARIM_MAKS||ivLen!=12||!expected.matches("[A-F0-9]{64}"))throw new IOException("Gecersiz aktarim basligi");
          byte[] iv=new byte[ivLen];in.readFully(iv);long encLen=in.readLong();
          if(encLen<16||encLen>CIHAZ_AKTARIM_MAKS+32)throw new IOException("Sifreli veri boyutu gecersiz");
          byte[] encrypted=new byte[(int)encLen];int off=0;
          while(off<encrypted.length){int n=in.read(encrypted,off,Math.min(8192,encrypted.length-off));if(n<0)throw new EOFException("Aktarim yarim kaldi");off+=n;kayit.edit().putInt("aktarimYuzdesi",(int)(off*100L/encrypted.length)).apply();}
          byte[] key=nfcOrtakAnahtariniCoz(),plain;
          try{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));plain=c.doFinal(encrypted);}
          finally{Arrays.fill(key,(byte)0);Arrays.fill(encrypted,(byte)0);}
          if(plain.length!=plainLen||!sha256Hex(plain).equals(expected))throw new SecurityException("SHA-256 veya uzunluk dogrulamasi basarisiz");
          File dst=guvenliDosya(hedefGoreliYol);File parent=dst.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())throw new IOException("Hedef klasor olusturulamadi");
          FileOutputStream out=new FileOutputStream(dst);try{out.write(plain);out.flush();out.getFD().sync();}finally{out.close();Arrays.fill(plain,(byte)0);}
          size=plainLen;DataOutputStream ack=new DataOutputStream(socket.getOutputStream());ack.writeUTF("OK:"+expected);ack.flush();ok=true;message="Sifreli aktarim alindi, SHA-256 dogrulandi ve gondericiye onay verildi";kayit.edit().putInt("aktarimYuzdesi",100).apply();socket.close();
        }catch(Exception e){message="Aktarim hatasi: "+e.getMessage();kayit.edit().putInt("aktarimYuzdesi",0).apply();}
        finally{cihazAktarimSunucusuCalisiyor=false;try{server.close();}catch(Exception ignored){}cihazAktarimSunucusu=null;aktarimOlay(ok,message,ok?hedefGoreliYol:"",size);}
      }},"Haydutlar-Cihaz-Alici").start();return true;
    }catch(Exception e){cihazAktarimSunucusuCalisiyor=false;return false;}
  }

  @SimpleFunction(description="NFC ile onaylanmis cihazla ayni Wi-Fi/LAN uzerinden guvenli TCP dosya alicisini baslatir. Port 1024-65535; hedef yol uygulama dosya alanina gorelidir")
  public void CihazlarArasiSunucuyuBaslat(final int port,final String hedefGoreliYol) {
    boolean sonuc = CihazlarArasiSunucuyuBaslatSonuc(port, hedefGoreliYol);
    IslemSonucu("CihazlarArasiSunucuyuBaslat", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }

  private boolean CihazlarArasiDosyaGonderSonuc(final String hedefIP,final int port,final String kaynakGoreliYol){
    if(hedefIP==null||port<1024||port>65535||!kayit.getBoolean("nfc_peer_approved",false))return false;
    try{
      final File src=guvenliDosya(kaynakGoreliYol);if(!src.isFile()||src.length()>CIHAZ_AKTARIM_MAKS)return false;
      new Thread(new Runnable(){public void run(){
        boolean ok=false;String msg="Aktarim basarisiz";long size=0;
        try{
          // Ikili dosyalari metin olarak degistirmeden oku.
          byte[] plain;ByteArrayOutputStream raw=new ByteArrayOutputStream();InputStream fin=new FileInputStream(src);
          try{kopyalaSinirli(fin,raw,CIHAZ_AKTARIM_MAKS);}finally{fin.close();}plain=raw.toByteArray();
          String hash=sha256Hex(plain);byte[] key=nfcOrtakAnahtariniCoz(),encrypted,iv;
          Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));iv=c.getIV();encrypted=c.doFinal(plain);
          java.net.Socket socket=new java.net.Socket();socket.connect(new java.net.InetSocketAddress(hedefIP,port),15000);socket.setSoTimeout(120000);
          DataInputStream challengeIn=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
          byte[] challenge=new byte[32];challengeIn.readFully(challenge);
          javax.crypto.Mac authMac=javax.crypto.Mac.getInstance("HmacSHA256");authMac.init(new SecretKeySpec(key,"HmacSHA256"));
          byte[] responseMac=authMac.doFinal(challenge);Arrays.fill(challenge,(byte)0);Arrays.fill(key,(byte)0);
          DataOutputStream out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
          out.write(responseMac);Arrays.fill(responseMac,(byte)0);out.flush();
          out.writeUTF("HCHAT-FILE-1");out.writeLong(plain.length);out.writeUTF(hash);out.writeInt(iv.length);out.write(iv);out.writeLong(encrypted.length);
          int off=0;while(off<encrypted.length){int n=Math.min(8192,encrypted.length-off);out.write(encrypted,off,n);off+=n;kayit.edit().putInt("aktarimYuzdesi",(int)(off*100L/encrypted.length)).apply();}
          out.flush();socket.shutdownOutput();String ackText=challengeIn.readUTF();socket.close();if(!("OK:"+hash).equals(ackText))throw new SecurityException("Alici dogrulama onayi vermedi");size=plain.length;ok=true;msg="Dosya sifreli gonderildi ve alicida SHA-256 dogrulandi";
          Arrays.fill(plain,(byte)0);Arrays.fill(encrypted,(byte)0);
        }catch(Exception e){msg="Gonderim hatasi: "+e.getMessage();kayit.edit().putInt("aktarimYuzdesi",0).apply();}
        aktarimOlay(ok,msg,hedefIP+":"+port,size);
      }},"Haydutlar-Cihaz-Gonderici").start();return true;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="NFC ile onaylanmis diger cihaza ayni Wi-Fi/LAN uzerinden dosyayi AES-256-GCM sifreleyerek gonderir; hedef IP ve port alici cihazdan alinmalidir")
  public void CihazlarArasiDosyaGonder(final String hedefIP,final int port,final String kaynakGoreliYol) {
    boolean sonuc = CihazlarArasiDosyaGonderSonuc(hedefIP, port, kaynakGoreliYol);
    IslemSonucu("CihazlarArasiDosyaGonder", sonuc, sonuc ? "Komut kabul edildi; ayrintili sonuc ilgili olaydan bildirilecek." : "Komut baslatilamadi.");
  }
  private boolean CihazlarArasiSunucuyuDurdurSonuc(){
    cihazAktarimSunucusuCalisiyor=false;try{if(cihazAktarimSunucusu!=null)cihazAktarimSunucusu.close();cihazAktarimSunucusu=null;return true;}catch(Exception e){return false;}
  }

  @SimpleFunction(description="Calisan cihazlar arasi TCP aktarim sunucusunu durdurur")
  public void CihazlarArasiSunucuyuDurdur() {
    boolean sonuc = CihazlarArasiSunucuyuDurdurSonuc();
    IslemSonucu("CihazlarArasiSunucuyuDurdur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleEvent(description="Gercek cihazlar arasi sifreli dosya aktariminin sonucunu bildirir")
  public void CihazlarArasiAktarimSonucu(boolean basarili,String mesaj,String yol,long bayt){
    EventDispatcher.dispatchEvent(this,"CihazlarArasiAktarimSonucu",basarili,mesaj,yol,bayt);
  }



  private void akilliBildirim(String anahtar,int id,String baslik,String icerik) {
    if (kayit.getBoolean(anahtar,false)) BildirimGoster(id,baslik,icerik);
  }
  private void akilliDosyaBildirimi(String ad){akilliBildirim("akilli_bildirim_dosya",74031,"Dosya aktarimi tamamlandi",ad);}
  private void akilliYedekBildirimi(String ad){akilliBildirim("akilli_bildirim_yedek",74032,"Yedekleme tamamlandi",ad);}


  // CEVRIMDISI HAVA EFEKTLERI: veriler SharedPreferences'ta yerel tutulur.

  private HavaKaplamaView havaKaplama;
  private final android.os.Handler havaHandler = new android.os.Handler(android.os.Looper.getMainLooper());

  private void havaGorunumunuYenile() {
    form.runOnUiThread(new Runnable() {
      @Override public void run() {
        if (havaKaplama != null) havaKaplama.invalidate();
      }
    });
  }

  private boolean HavaEfektleriniEkranaUygulaSonuc() {
    try {
      android.view.View content = form.findViewById(android.R.id.content);
      if (!(content instanceof android.view.ViewGroup)) return false;
      final android.view.ViewGroup root = (android.view.ViewGroup) content;
      if (havaKaplama != null && havaKaplama.getParent() == root) {
        havaKaplama.setVisibility(View.VISIBLE);
        havaKaplama.invalidate();
        return true;
      }
      if (havaKaplama != null && havaKaplama.getParent() instanceof android.view.ViewGroup) {
        ((android.view.ViewGroup) havaKaplama.getParent()).removeView(havaKaplama);
      }
      havaKaplama = new HavaKaplamaView(context);
      havaKaplama.setClickable(false);
      havaKaplama.setFocusable(false);
      if (Build.VERSION.SDK_INT >= 21) havaKaplama.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
      root.addView(havaKaplama, lp);
      havaKaplama.bringToFront();
      return true;
    } catch (Exception e) {
      android.util.Log.e("HaydutlarChat", "Yerel hava kaplamasi eklenemedi", e);
      return false;
    }
  }

  @SimpleFunction(description="Yerel hava animasyonlarini WebViewer kullanmadan Android ekraninin uzerinde gosterir. AIX kendi Canvas cizimini kullanir.")
  public void HavaEfektleriniEkranaUygula() {
    boolean sonuc = HavaEfektleriniEkranaUygulaSonuc();
    IslemSonucu("HavaEfektleriniEkranaUygula", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  @SimpleFunction(description="Ekrandaki yerel hava animasyon katmanini kaldirir; diger AIX ozelliklerini etkilemez.")
  public void HavaEfektleriniEkrandanKaldir() {
    form.runOnUiThread(new Runnable() {
      @Override public void run() {
        try {
          if (havaKaplama != null && havaKaplama.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) havaKaplama.getParent()).removeView(havaKaplama);
          }
          havaKaplama = null;
        } catch (Exception e) {
          android.util.Log.e("HaydutlarChat", "Yerel hava kaplamasi kaldirilamadi", e);
        }
      }
    });
  }

  private class HavaKaplamaView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long baslangic = android.os.SystemClock.uptimeMillis();
    HavaKaplamaView(Context c) { super(c); setWillNotDraw(false); }
    private float mod(float v,float m) { return ((v % m) + m) % m; }
    @Override protected void onDraw(Canvas c) {
      super.onDraw(c);
      final float w=getWidth(), h=getHeight();
      if(w<=0||h<=0) return;
      final long t=android.os.SystemClock.uptimeMillis()-baslangic;
      final int d=Math.max(1,Math.min(100,kayit.getInt("yerel_hava_yogunluk",45)));
      final int n=Math.max(5,Math.min(90,d*9/10));
      boolean snow=havaEtkin("kar"), rain=havaEtkin("yagmur"), fog=havaEtkin("sis");
      boolean cloud=havaEtkin("bulut"), sun=havaEtkin("gunes"), storm=havaEtkin("firtina");
      if(!snow&&!rain&&!fog&&!cloud&&!sun&&!storm) return;
      String tema=kayit.getString("yerel_hava_tema","otomatik");
      boolean dinamikTema=kayit.getBoolean("yerel_hava_dinamik_tema",true);
      int yerelSaat=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
      boolean gece="gece".equals(tema) ||
          (dinamikTema && "otomatik".equals(tema) && (yerelSaat>=19 || yerelSaat<6));
      p.setStyle(Paint.Style.FILL);
      if(gece){
        // Canvas katmani saydam kalir; yalnizca hafif gece tonu ve dekoratif gokyuzu cizilir.
        p.setColor(Color.argb(18,4,12,30));
        c.drawRect(0,0,w,h,p);
        p.setColor(Color.argb(190,220,232,255));
        float mr=Math.min(w,h)*0.035f, mx=w*0.82f, my=h*0.13f;
        android.graphics.Path ay=new android.graphics.Path();
        ay.moveTo(mx+mr*0.35f,my-mr);
        ay.cubicTo(mx-mr*0.75f,my-mr*0.72f,mx-mr*0.75f,my+mr*0.72f,mx+mr*0.35f,my+mr);
        ay.cubicTo(mx-mr*0.05f,my+mr*0.42f,mx-mr*0.05f,my-mr*0.42f,mx+mr*0.35f,my-mr);
        ay.close();
        c.drawPath(ay,p);
        for(int i=0;i<18;i++){
          float sx=mod(i*83.7f,w), sy=mod(i*47.9f,h*0.55f);
          int alpha=90+(int)(75*(0.5+0.5*Math.sin(t/700.0+i)));
          p.setColor(Color.argb(alpha,240,246,255));
          c.drawCircle(sx,sy,1.1f+(i%3)*0.45f,p);
        }
      }
      if(sun && !gece){
        p.setColor(Color.argb(170,255,218,105));
        float r=Math.min(w,h)*0.075f;
        c.drawCircle(w-r*1.8f,h*0.16f,r,p);
        p.setColor(Color.argb(35,255,225,130));
        c.drawCircle(w-r*1.8f,h*0.16f,r*1.65f,p);
      }
      if(cloud){
        p.setColor(gece ? Color.argb(115,150,164,185) : Color.argb(125,245,249,255));
        for(int i=0;i<4;i++){
          float x=mod(i*w*0.38f+(t*0.018f),w+180)-90;
          float y=h*(0.13f+i*0.115f);
          c.drawCircle(x,y,Math.min(w,h)*0.045f,p);
          c.drawCircle(x+Math.min(w,h)*0.055f,y-10,Math.min(w,h)*0.055f,p);
          c.drawCircle(x+Math.min(w,h)*0.11f,y,Math.min(w,h)*0.04f,p);
        }
      }
      if(fog){
        for(int i=0;i<5;i++){
          p.setColor(Color.argb(24+i%2*12,235,243,250));
          float y=h*(0.40f+i*0.115f)+(float)Math.sin(t/1800.0+i)*h*0.018f;
          c.drawRoundRect(-w*0.15f,y,w*1.15f,y+h*0.075f,h*0.04f,h*0.04f,p);
        }
      }
      if(snow){
        p.setColor(Color.argb(220,255,255,255));
        p.setStrokeWidth(1.4f);
        for(int i=0;i<n;i++){
          float x=mod(i*73.7f+(float)Math.sin(t/900.0+i)*18,w);
          float y=mod(i*97.3f+t*(0.025f+(i%5)*0.009f),h);
          float r=1.5f+(i%4)*0.8f;
          c.drawCircle(x,y,r,p);
        }
      }
      if(rain){
        p.setColor(Color.argb(150,190,222,255));
        p.setStrokeWidth(1.6f);
        for(int i=0;i<n;i++){
          float x=mod(i*53.9f-t*0.035f,w);
          float y=mod(i*83.1f+t*(0.32f+(i%4)*0.055f),h);
          c.drawLine(x,y,x-5,y+14+(i%4)*2,p);
        }
      }
      if(storm){
        long phase=t%6500L;
        if(phase>4200L&&phase<4380L || phase>4550L&&phase<4650L){
          p.setColor(Color.argb(75,255,255,255)); c.drawRect(0,0,w,h,p);
        }
        if(phase>4200L&&phase<4650L){
          p.setColor(Color.argb(230,255,244,170));p.setStrokeWidth(5f);
          PathEffectDummy.drawBolt(c,p,w*0.68f,h*0.20f,h*0.25f);
        }
      }
      if(snow||rain||fog||cloud||(sun&&!gece)||storm||gece) postInvalidateDelayed(33);
    }
  }

  private static final class PathEffectDummy {
    static void drawBolt(Canvas c,Paint p,float x,float y,float len) {
      android.graphics.Path path=new android.graphics.Path();
      path.moveTo(x,y);path.lineTo(x-18,y+len*0.42f);path.lineTo(x+2,y+len*0.42f);
      path.lineTo(x-24,y+len);p.setStyle(Paint.Style.STROKE);p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeCap(Paint.Cap.ROUND);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
    }
  }

  private void havaAyarla(String anahtar,boolean etkin){kayit.edit().putBoolean("yerel_hava_"+anahtar,etkin).apply();}
  private boolean havaEtkin(String anahtar){return kayit.getBoolean("yerel_hava_"+anahtar,false);}

  @SimpleFunction(description="Yerel hava gorunumunu sec: kar, yagmur, sis, bulut, gunes, firtina veya temiz. Gercek hava verisi almaz. Gecersiz deger verilirse mevcut efektler korunur.")
  public void HavaKosulunuSec(String kosul){
    if(kosul==null){
      IslemSonucu("HavaKosulunuSec",false,"Kosul bos olamaz. Desteklenen degerler: kar, yagmur, sis, bulut, gunes, firtina, temiz.");
      return;
    }
    String k=kosul.trim().toLowerCase(Locale.ROOT);
    boolean kar=k.equals("kar")||k.equals("snow");
    boolean yagmur=k.equals("yagmur")||k.equals("yağmur")||k.equals("rain");
    boolean sis=k.equals("sis")||k.equals("fog");
    boolean bulut=k.equals("bulut")||k.equals("bulutlu")||k.equals("cloud");
    boolean gunes=k.equals("gunes")||k.equals("güneş")||k.equals("gunesli")||k.equals("sun");
    boolean firtina=k.equals("firtina")||k.equals("fırtına")||k.equals("simsek")||k.equals("şimşek")||k.equals("storm");
    boolean temiz=k.equals("temiz")||k.equals("clear");
    if(!(kar||yagmur||sis||bulut||gunes||firtina||temiz)){
      IslemSonucu("HavaKosulunuSec",false,"Gecersiz kosul. Desteklenen degerler: kar, yagmur, sis, bulut, gunes, firtina, temiz.");
      return;
    }
    havaAyarla("kar",kar);
    havaAyarla("yagmur",yagmur);
    havaAyarla("sis",sis);
    havaAyarla("bulut",bulut);
    havaAyarla("gunes",gunes);
    havaAyarla("firtina",firtina);
    HavaEfektiDegisti(temiz?"temiz":k);
    HavaEfektleriniEkranaUygulaSonuc();
    havaGorunumunuYenile();
    IslemSonucu("HavaKosulunuSec",true,"Yerel gorunum kosulu guncellendi.");
  }
  @SimpleFunction(description="Kar animasyonunu bagimsiz acar veya kapatir.") public void KarEfektiniEtkinlestir(boolean etkin){havaAyarla("kar",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Yagmur animasyonunu bagimsiz acar veya kapatir.") public void YagmurEfektiniEtkinlestir(boolean etkin){havaAyarla("yagmur",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Sis efektini bagimsiz acar veya kapatir.") public void SisEfektiniEtkinlestir(boolean etkin){havaAyarla("sis",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Bulut efektini bagimsiz acar veya kapatir.") public void BulutEfektiniEtkinlestir(boolean etkin){havaAyarla("bulut",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Gunes efektini bagimsiz acar veya kapatir.") public void GunesEfektiniEtkinlestir(boolean etkin){havaAyarla("gunes",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Firtina ve simsek efektini bagimsiz acar veya kapatir.") public void FirtinaEfektiniEtkinlestir(boolean etkin){havaAyarla("firtina",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Tum yerel hava efektlerini kapatir.") public void TumHavaEfektleriniKapat(){havaAyarla("kar",false);havaAyarla("yagmur",false);havaAyarla("sis",false);havaAyarla("bulut",false);havaAyarla("gunes",false);havaAyarla("firtina",false);havaGorunumunuYenile();}
  @SimpleFunction(description="Animasyon yogunlugunu 1-100 araliginda ayarlar.") public void EfektYogunluguAyarla(int yogunluk){kayit.edit().putInt("yerel_hava_yogunluk",Math.max(1,Math.min(100,yogunluk))).apply();havaGorunumunuYenile();}
  @SimpleFunction(description="Otomatik yerel gunduz/gece temasini acar veya kapatir.") public void DinamikTemayiEtkinlestir(boolean etkin){kayit.edit().putBoolean("yerel_hava_dinamik_tema",etkin).apply();HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Tema modunu otomatik, gunduz veya gece olarak ayarlar.") public void GunduzGeceModuAyarla(String mod){if(mod==null)return;String m=mod.trim().toLowerCase(Locale.ROOT);if(m.equals("otomatik")||m.equals("gunduz")||m.equals("gece")){kayit.edit().putString("yerel_hava_tema",m).apply();HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}}

  @SimpleFunction(description="Cevrimdisi animasyon HTML icerigini verir. Kodular WebViewer bileseninin LoadHtml bloguna aktararak ekranda goster.")
  public String HavaEfektiHTMLGetir(){
    boolean snow=havaEtkin("kar"),rain=havaEtkin("yagmur"),fog=havaEtkin("sis"),cloud=havaEtkin("bulut"),sun=havaEtkin("gunes"),storm=havaEtkin("firtina");
    String theme=kayit.getString("yerel_hava_tema","otomatik");
    boolean dinamik=kayit.getBoolean("yerel_hava_dinamik_tema",true);
    int yerelSaat=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    boolean night="gece".equals(theme)||(dinamik&&"otomatik".equals(theme)&&(yerelSaat>=19||yerelSaat<6));
    int density=kayit.getInt("yerel_hava_yogunluk",45);
    String bg=night?"#081326":"#78b8e0";
    StringBuilder h=new StringBuilder(12000);
    h.append("<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'><meta charset='utf-8'><style>");
    h.append("html,body{margin:0;width:100%;height:100%;overflow:hidden;background:").append(bg).append(";}");
    h.append(".scene{position:relative;width:100%;height:100%;overflow:hidden;background:linear-gradient(").append(night?"#071225,#263b58":"#77b9e5,#d5eaf7").append(");}");
    h.append(".snow{position:absolute;top:-12%;color:#fff;font-size:").append(8+density/12).append("px;animation:fall linear infinite;opacity:.9}@keyframes fall{to{transform:translate3d(35px,120vh,0) rotate(360deg)}}");
    h.append(".drop{position:absolute;top:-20%;height:").append(10+density/4).append("px;width:2px;background:#c5e5ff;opacity:.75;animation:rain linear infinite}@keyframes rain{to{transform:translate3d(-30px,125vh,0)}}");
    h.append(".fog{position:absolute;left:-30%;width:160%;height:9%;border-radius:50%;background:rgba(245,250,255,.28);filter:blur(12px);animation:drift 18s ease-in-out infinite alternate}@keyframes drift{to{transform:translateX(18%)}}");
    h.append(".cloud{position:absolute;width:28vw;height:9vw;min-height:35px;border-radius:60px;background:").append(night?"#8795a8":"#f2f6f9").append(";box-shadow:0 8px 18px #0002;animation:cloud 42s linear infinite}@keyframes cloud{from{transform:translateX(-45vw)}to{transform:translateX(130vw)}}");
    h.append(".sun{position:absolute;right:12%;top:12%;width:18vw;height:18vw;border-radius:50%;background:#ffdf75;box-shadow:0 0 45px 18px #ffe89a88}");
    h.append(".flash{position:absolute;inset:0;background:#fff;opacity:0;animation:flash 7s infinite}@keyframes flash{0%,91%,94%,100%{opacity:0}92%,93%{opacity:.65}}");
    h.append(".bolt{position:absolute;left:60%;top:34%;width:0;height:0;border-left:18px solid transparent;border-right:8px solid transparent;border-top:65px solid #fff4a8;filter:drop-shadow(0 0 8px #fff);}");
    h.append("</style></head><body><div class='scene'>");
    int count=Math.max(3,Math.min(70,density*7/10));
    if(snow)for(int i=0;i<count;i++)h.append("<span class='snow' style='left:").append((i*37)%100).append("%;animation-duration:").append(5+(i%7)).append("s;animation-delay:-").append(i%9).append("s'>❄</span>");
    if(rain)for(int i=0;i<count;i++)h.append("<i class='drop' style='left:").append((i*29)%100).append("%;animation-duration:").append(1+(i%5)*.25).append("s;animation-delay:-").append(i%4).append("s'></i>");
    if(fog)for(int i=0;i<4;i++)h.append("<i class='fog' style='top:").append(42+i*13).append("%;animation-delay:-").append(i*3).append("s'></i>");
    if(cloud)for(int i=0;i<3;i++)h.append("<i class='cloud' style='top:").append(12+i*17).append("%;animation-delay:-").append(i*13).append("s'></i>");
    if(sun)h.append("<i class='sun'></i>");
    if(storm)h.append("<i class='flash'></i><i class='bolt'></i>");
    h.append("</div></body></html>");
    return h.toString();
  }
  @SimpleEvent(description="Yerel hava efekti secimi degistiginde tetiklenir.")
  public void HavaEfektiDegisti(String kosul){EventDispatcher.dispatchEvent(this,"HavaEfektiDegisti",kosul);}



}

// CI: build cleaned AIX artifact.

// Build trigger: unified status-time engine validation correction.

// Build trigger: four direct-text time blocks and updated AIX validation.

// Build trigger: exact legacy block-name validation.

// Build trigger: corrected exact-name regex validation.
