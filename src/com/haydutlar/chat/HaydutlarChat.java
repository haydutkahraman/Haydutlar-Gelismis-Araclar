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
import com.google.appinventor.components.runtime.Clock;
// Build trigger: validate simple Clock background timer and preserved blocks.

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

@Extension(description = "Haydutlar Sohbet için Türkçe ağ ve internet trafiği araçları")
@DesignerComponent(version = 8, description = "Haydutlar Sohbet için Türkçe ağ ve internet trafiği araçları",
    category = ComponentCategory.EXTENSION, nonVisible = true, iconName = "images/extension.png")
@SimpleObject(external = true)
public class HaydutlarChat extends AndroidNonvisibleComponent {

  private final Context context;
  private final SharedPreferences kayit;
  private final SecureRandom rastgele = new SecureRandom();
  private static final long MAKS_YEDEK_GIRIS_BAYT = 128L * 1024L * 1024L;
  private static final long MAKS_YEDEK_KAYIT_BAYT = 64L * 1024L * 1024L;
  private static final long MAKS_YEDEK_TOPLAM_ACILMIS_BAYT = 128L * 1024L * 1024L;
  private int resimKodu;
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
  private final android.os.Handler agOlayHandler = new android.os.Handler(android.os.Looper.getMainLooper());
  private android.net.ConnectivityManager agBaglantiYoneticisi;
  private android.net.ConnectivityManager.NetworkCallback agAgCallback;
  private final Runnable agOlayDongusu = new Runnable() {
    @Override public void run() {
      if (etkinBilesen != HaydutlarChat.this) return;
      agGuncelle(context);
      agOlayHandler.postDelayed(this, 15000L);
    }
  };
  private KeyPair nfcEfemerAnahtar;
  private String nfcBekleyenKod = "";
  private String nfcBekleyenParmakIzi = "";
  private static final String NFC_AID_HEX = "F0010203040506";
  private static final String AUTO_BACKUP_ALIAS = "haydutlar_auto_backup_key";

  public HaydutlarChat(ComponentContainer container) {
    super(container.$form());
    context = container.$context();
    kayit = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    etkinBilesen = this;
    agGuncelle();
    // Uygulama açıkken bağlantı değişikliklerini olayla, trafik artışlarını 15 saniyede bir otomatik örnekle.
    agOlayHandler.removeCallbacks(agOlayDongusu);
    agOlayHandler.postDelayed(agOlayDongusu, 15000L);
    agAgDegisimiDinlemeyiBaslat();
    if (kayit.getBoolean("agTakibiEtkin", false)) {
      agServisiniBaslat(context, kayit.getInt("agTakipAraligiMs", 60000));
      agZamanliIsiniPlanla(context);
    }
  }

  private void agAgDegisimiDinlemeyiBaslat() {
    try {
      agBaglantiYoneticisi = (android.net.ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
      if (agBaglantiYoneticisi == null) return;
      agAgCallback = new android.net.ConnectivityManager.NetworkCallback() {
        private void olcumuKuyrugaAl() {
          agOlayHandler.post(new Runnable() {
            @Override public void run() { agGuncelle(context); }
          });
        }
        @Override public void onAvailable(android.net.Network network) { olcumuKuyrugaAl(); }
        @Override public void onLost(android.net.Network network) { olcumuKuyrugaAl(); }
        @Override public void onCapabilitiesChanged(android.net.Network network, android.net.NetworkCapabilities capabilities) {
          olcumuKuyrugaAl();
        }
      };
      if (Build.VERSION.SDK_INT >= 24) {
        agBaglantiYoneticisi.registerDefaultNetworkCallback(agAgCallback);
      } else if (Build.VERSION.SDK_INT >= 21) {
        agBaglantiYoneticisi.registerNetworkCallback(
          new android.net.NetworkRequest.Builder().build(), agAgCallback);
      }
    } catch (Exception e) {
      android.util.Log.w("HaydutlarChat", "Ağ değişikliği dinleyicisi açılamadı; 15 saniyelik ölçüm devam edecek.", e);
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
    SharedPreferences p = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    int uid = android.os.Process.myUid();
    long tx = TrafficStats.getUidTxBytes(uid);
    long rx = TrafficStats.getUidRxBytes(uid);
    if (tx < 0 || rx < 0) return;

    boolean ilkOlcum = !p.contains("sonTx") || !p.contains("sonRx");
    long oncekiTx = p.getLong("sonTx", tx);
    long oncekiRx = p.getLong("sonRx", rx);
    long deltaTx = ilkOlcum ? 0 : (tx >= oncekiTx ? tx - oncekiTx : tx);
    long deltaRx = ilkOlcum ? 0 : (rx >= oncekiRx ? rx - oncekiRx : rx);

    String tur = agBaglantiTuru(context);
    String oncekiTur = p.getString("sonBaglantiTuru", "bilinmiyor");
    String gun = agGunAnahtari();
    String ay = agAyAnahtari();
    String hafta = agHaftaAnahtari();

    boolean yeniGun = !gun.equals(p.getString("agGun", ""));
    boolean yeniAy = !ay.equals(p.getString("agAy", ""));
    boolean yeniHafta = !hafta.equals(p.getString("agHafta", ""));
    boolean ayniGun = gun.equals(p.getString("sonAgGun", ""));
    boolean ayniAy = ay.equals(p.getString("sonAgAy", ""));
    boolean ayniHafta = hafta.equals(p.getString("sonAgHafta", ""));

    long gunTx = yeniGun ? 0 : p.getLong("gunGiden", 0);
    long gunRx = yeniGun ? 0 : p.getLong("gunGelen", 0);
    long gunWifiTx = yeniGun ? 0 : p.getLong("gunWifiGiden", 0);
    long gunWifiRx = yeniGun ? 0 : p.getLong("gunWifiGelen", 0);
    long gunMobilTx = yeniGun ? 0 : p.getLong("gunMobilGiden", 0);
    long gunMobilRx = yeniGun ? 0 : p.getLong("gunMobilGelen", 0);

    long ayTx = yeniAy ? 0 : p.getLong("ayGiden", 0);
    long ayRx = yeniAy ? 0 : p.getLong("ayGelen", 0);
    long ayWifiTx = yeniAy ? 0 : p.getLong("ayWifiGiden", 0);
    long ayWifiRx = yeniAy ? 0 : p.getLong("ayWifiGelen", 0);
    long ayMobilTx = yeniAy ? 0 : p.getLong("ayMobilGiden", 0);
    long ayMobilRx = yeniAy ? 0 : p.getLong("ayMobilGelen", 0);

    long haftaTx = yeniHafta ? 0 : p.getLong("haftaGiden", 0);
    long haftaRx = yeniHafta ? 0 : p.getLong("haftaGelen", 0);
    long haftaWifiTx = yeniHafta ? 0 : p.getLong("haftaWifiGiden", 0);
    long haftaWifiRx = yeniHafta ? 0 : p.getLong("haftaWifiGelen", 0);
    long haftaMobilTx = yeniHafta ? 0 : p.getLong("haftaMobilGiden", 0);
    long haftaMobilRx = yeniHafta ? 0 : p.getLong("haftaMobilGelen", 0);

    long gunDeltaTx = ayniGun ? deltaTx : 0;
    long gunDeltaRx = ayniGun ? deltaRx : 0;
    long ayDeltaTx = ayniAy ? deltaTx : 0;
    long ayDeltaRx = ayniAy ? deltaRx : 0;
    long haftaDeltaTx = ayniHafta ? deltaTx : 0;
    long haftaDeltaRx = ayniHafta ? deltaRx : 0;

    SharedPreferences.Editor e = p.edit()
      .putLong("giden", p.getLong("giden", 0) + deltaTx)
      .putLong("gelen", p.getLong("gelen", 0) + deltaRx)
      .putLong("sonTx", tx).putLong("sonRx", rx)
      .putLong("sonOlcumZamani", System.currentTimeMillis())
      .putString("sonBaglantiTuru", tur)
      .putString("agGun", gun).putString("agAy", ay).putString("agHafta", hafta)
      .putString("sonAgGun", gun).putString("sonAgAy", ay).putString("sonAgHafta", hafta)
      .putLong("gunGiden", gunTx + gunDeltaTx).putLong("gunGelen", gunRx + gunDeltaRx)
      .putLong("ayGiden", ayTx + ayDeltaTx).putLong("ayGelen", ayRx + ayDeltaRx)
      .putLong("haftaGiden", haftaTx + haftaDeltaTx).putLong("haftaGelen", haftaRx + haftaDeltaRx);

    long wifiTx = 0, wifiRx = 0, mobilTx = 0, mobilRx = 0;
    if ("wifi".equals(tur)) {
      wifiTx = deltaTx; wifiRx = deltaRx;
      e.putLong("wifiGiden", p.getLong("wifiGiden", 0) + deltaTx)
       .putLong("wifiGelen", p.getLong("wifiGelen", 0) + deltaRx)
       .putLong("gunWifiGiden", gunWifiTx + gunDeltaTx).putLong("gunWifiGelen", gunWifiRx + gunDeltaRx)
       .putLong("ayWifiGiden", ayWifiTx + ayDeltaTx).putLong("ayWifiGelen", ayWifiRx + ayDeltaRx)
       .putLong("haftaWifiGiden", haftaWifiTx + haftaDeltaTx).putLong("haftaWifiGelen", haftaWifiRx + haftaDeltaRx);
    } else if ("mobil".equals(tur)) {
      mobilTx = deltaTx; mobilRx = deltaRx;
      e.putLong("mobilGiden", p.getLong("mobilGiden", 0) + deltaTx)
       .putLong("mobilGelen", p.getLong("mobilGelen", 0) + deltaRx)
       .putLong("gunMobilGiden", gunMobilTx + gunDeltaTx).putLong("gunMobilGelen", gunMobilRx + gunDeltaRx)
       .putLong("ayMobilGiden", ayMobilTx + ayDeltaTx).putLong("ayMobilGelen", ayMobilRx + ayDeltaRx)
       .putLong("haftaMobilGiden", haftaMobilTx + haftaDeltaTx).putLong("haftaMobilGelen", haftaMobilRx + haftaDeltaRx);
    }
    e.apply();

    HaydutlarChat b = etkinBilesen;
    if (b != null) b.agOlaylariniYayinla(oncekiTur, tur, deltaTx, deltaRx, wifiTx, wifiRx, mobilTx, mobilRx);
  }

  private static String agHaftaAnahtari() {
    Calendar c = Calendar.getInstance(new Locale("tr", "TR"));
    c.setFirstDayOfWeek(Calendar.MONDAY);
    c.setMinimalDaysInFirstWeek(4);
    c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
    c.set(Calendar.HOUR_OF_DAY, 0);
    c.set(Calendar.MINUTE, 0);
    c.set(Calendar.SECOND, 0);
    c.set(Calendar.MILLISECOND, 0);
    return new java.text.SimpleDateFormat("yyyyMMdd", Locale.US).format(c.getTime());
  }


  @SimpleFunction(description = "Bu uygulamanın kurulumundan beri gönderdiği toplam veriyi bayt olarak verir.")
  public long GonderilenVeri() { agGuncelle(); return kayit.getLong("giden", 0); }
  @SimpleFunction(description = "Bu uygulamanın kurulumundan beri aldığı toplam veriyi bayt olarak verir.")
  public long AlinanVeri() { agGuncelle(); return kayit.getLong("gelen", 0); }
  @SimpleFunction(description = "Bu uygulamanın kurulumundan beri gönderdiği ve aldığı toplam veriyi bayt olarak verir.")
  public long ToplamVeri() { return GonderilenVeri() + AlinanVeri(); }
  @SimpleFunction(description = "Aktif bağlantı türünü Wi-Fi, Mobil veri, Diğer veya Bilinmiyor olarak verir.")
  public String BaglantiTuruGetir() {
    String t = agBaglantiTuru(context);
    return "wifi".equals(t) ? "Wi-Fi" : ("mobil".equals(t) ? "Mobil veri" :
        ("diger".equals(t) ? "Diger" : "Bilinmiyor"));
  }
  @SimpleFunction(description = "Bu kurulumdan beri Wi-Fi üzerinden gönderilen veriyi bayt olarak verir. Bağlantı türüne göre örnekleme yapıldığı için dağılım tahminidir.")
  public long WifiGonderilenVeri() { agGuncelle(); return kayit.getLong("wifiGiden", 0); }
  @SimpleFunction(description = "Bu kurulumdan beri Wi-Fi üzerinden alınan veriyi bayt olarak verir. Bağlantı türüne göre örnekleme yapıldığı için dağılım tahminidir.")
  public long WifiAlinanVeri() { agGuncelle(); return kayit.getLong("wifiGelen", 0); }
  @SimpleFunction(description = "Bu kurulumdan beri mobil veri üzerinden gönderilen veriyi bayt olarak verir. Bağlantı türüne göre örnekleme yapıldığı için dağılım tahminidir.")
  public long MobilGonderilenVeri() { agGuncelle(); return kayit.getLong("mobilGiden", 0); }
  @SimpleFunction(description = "Bu kurulumdan beri mobil veri üzerinden alınan veriyi bayt olarak verir. Bağlantı türüne göre örnekleme yapıldığı için dağılım tahminidir.")
  public long MobilAlinanVeri() { agGuncelle(); return kayit.getLong("mobilGelen", 0); }
  @SimpleFunction(description = "Bugün gönderilen toplam uygulama verisini bayt olarak verir.")
  public long GunlukGonderilenVeri() { agGuncelle(); return kayit.getLong("gunGiden", 0); }
  @SimpleFunction(description = "Bugün alınan toplam uygulama verisini bayt olarak verir.")
  public long GunlukAlinanVeri() { agGuncelle(); return kayit.getLong("gunGelen", 0); }
  @SimpleFunction(description = "Bugün Wi-Fi üzerinden gönderilen veriyi bayt olarak verir.")
  public long GunlukWifiGonderilenVeri() { agGuncelle(); return kayit.getLong("gunWifiGiden", 0); }
  @SimpleFunction(description = "Bugün Wi-Fi üzerinden alınan veriyi bayt olarak verir.")
  public long GunlukWifiAlinanVeri() { agGuncelle(); return kayit.getLong("gunWifiGelen", 0); }
  @SimpleFunction(description = "Bugün mobil veri üzerinden gönderilen veriyi bayt olarak verir.")
  public long GunlukMobilGonderilenVeri() { agGuncelle(); return kayit.getLong("gunMobilGiden", 0); }
  @SimpleFunction(description = "Bugün mobil veri üzerinden alınan veriyi bayt olarak verir.")
  public long GunlukMobilAlinanVeri() { agGuncelle(); return kayit.getLong("gunMobilGelen", 0); }
  @SimpleFunction(description = "Bu ay gönderilen toplam uygulama verisini bayt olarak verir.")
  public long AylikGonderilenVeri() { agGuncelle(); return kayit.getLong("ayGiden", 0); }
  @SimpleFunction(description = "Bu ay alınan toplam uygulama verisini bayt olarak verir.")
  public long AylikAlinanVeri() { agGuncelle(); return kayit.getLong("ayGelen", 0); }
  @SimpleFunction(description = "Bu ay Wi-Fi üzerinden gönderilen veriyi bayt olarak verir.")
  public long AylikWifiGonderilenVeri() { agGuncelle(); return kayit.getLong("ayWifiGiden", 0); }
  @SimpleFunction(description = "Bu ay Wi-Fi üzerinden alınan veriyi bayt olarak verir.")
  public long AylikWifiAlinanVeri() { agGuncelle(); return kayit.getLong("ayWifiGelen", 0); }
  @SimpleFunction(description = "Bu ay mobil veri üzerinden gönderilen veriyi bayt olarak verir. Okunabilir biçime çevirmek için VeriBicimlendir bloğunu kullanın.")
  public long AylikMobilGonderilenVeri() { agGuncelle(); return kayit.getLong("ayMobilGiden", 0); }
  @SimpleFunction(description = "Bu ay mobil veri üzerinden alınan veriyi bayt olarak verir. Okunabilir biçime çevirmek için VeriBicimlendir bloğunu kullanın.")
  public long AylikMobilAlinanVeri() { agGuncelle(); return kayit.getLong("ayMobilGelen", 0); }
  @SimpleFunction(description = "Son ağ ölçümünün zamanını Unix milisaniye olarak verir. Bu değer bayt değildir; tarih-saat için Unix zaman damgası dönüştürme bloklarını kullanın.")
  public long SonAgOlcumZamani() { return kayit.getLong("sonOlcumZamani", 0); }
  @SimpleFunction(description = "Ağ istatistiklerini veri tabanına kaydetmek için JSON metni üretir; kendiliğinden veri göndermez.")
  public String AgIstatistikleriniJSON() {
    agGuncelle();
    try {
      JSONObject j = new JSONObject();
      j.put("gidenBayt", kayit.getLong("giden", 0));
      j.put("alinanBayt", kayit.getLong("gelen", 0));
      j.put("toplamBayt", kayit.getLong("giden", 0) + kayit.getLong("gelen", 0));
      j.put("wifiGidenBayt", kayit.getLong("wifiGiden", 0));
      j.put("wifiAlinanBayt", kayit.getLong("wifiGelen", 0));
      j.put("mobilGidenBayt", kayit.getLong("mobilGiden", 0));
      j.put("mobilAlinanBayt", kayit.getLong("mobilGelen", 0));
      j.put("gunlukGidenBayt", kayit.getLong("gunGiden", 0));
      j.put("gunlukAlinanBayt", kayit.getLong("gunGelen", 0));
      j.put("gunlukWifiGidenBayt", kayit.getLong("gunWifiGiden", 0));
      j.put("gunlukWifiAlinanBayt", kayit.getLong("gunWifiGelen", 0));
      j.put("gunlukMobilGidenBayt", kayit.getLong("gunMobilGiden", 0));
      j.put("gunlukMobilAlinanBayt", kayit.getLong("gunMobilGelen", 0));
      j.put("aylikGidenBayt", kayit.getLong("ayGiden", 0));
      j.put("aylikAlinanBayt", kayit.getLong("ayGelen", 0));
      j.put("aylikWifiGidenBayt", kayit.getLong("ayWifiGiden", 0));
      j.put("aylikWifiAlinanBayt", kayit.getLong("ayWifiGelen", 0));
      j.put("aylikMobilGidenBayt", kayit.getLong("ayMobilGiden", 0));
      j.put("aylikMobilAlinanBayt", kayit.getLong("ayMobilGelen", 0));
      j.put("haftalikGidenBayt", kayit.getLong("haftaGiden", 0));
      j.put("haftalikAlinanBayt", kayit.getLong("haftaGelen", 0));
      j.put("haftalikWifiGidenBayt", kayit.getLong("haftaWifiGiden", 0));
      j.put("haftalikWifiAlinanBayt", kayit.getLong("haftaWifiGelen", 0));
      j.put("haftalikMobilGidenBayt", kayit.getLong("haftaMobilGiden", 0));
      j.put("haftalikMobilAlinanBayt", kayit.getLong("haftaMobilGelen", 0));
      j.put("haftaBaslangici", kayit.getString("agHafta", agHaftaAnahtari()));
      j.put("sonBaglantiTuru", kayit.getString("sonBaglantiTuru", "bilinmiyor"));
      j.put("sonOlcumZamani", kayit.getLong("sonOlcumZamani", 0));
      j.put("olcumKapsami", "uygulama_UID_toplam_trafigi");
      j.put("wifiMobilDagilimi", "aktif_baglanti_turune_gore_tahmini");
      j.put("donemSayaciNotu", "Olcum araligi gun veya ay sinirini asarsa ara donem trafigi yeni doneme eklenmez; gunluk ve aylik degerler ornekleme sirasina baglidir.");
      return j.toString();
    } catch (Exception e) { return "{}"; }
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

  @SimpleFunction(description = "Ağ trafiğini Android ön plan hizmetiyle uygulama ekranı kapalıyken izlemeye başlar. Ölçüm aralığı saniyedir; en az 15 saniye kabul edilir.")
  public void ArkaPlanAgTakibiniBaslat(int aralikSaniye) {
    int ms = Math.max(15, Math.min(3600, aralikSaniye)) * 1000;
    kayit.edit().putBoolean("agTakibiEtkin", true).putInt("agTakipAraligiMs", ms).apply();
    agGuncelle();
    agServisiniBaslat(context, ms);
    agZamanliIsiniPlanla(context);
  }

  @SimpleFunction(description = "Arka plan ağ trafiği izlemeyi durdurur ve otomatik yeniden başlamayı kapatır.")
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


  // Ağ modülü denetim notu: 24 temel metot, 6 haftalık metot ve 6 olay korunur.
  // Haftalık trafik blokları
  @SimpleFunction(description = "Bu haftanın toplam gönderilen uygulama verisini bayt olarak verir. Hafta pazartesi başlar.")
  public long HaftalikGonderilenVeri() { agGuncelle(); return kayit.getLong("haftaGiden", 0); }
  @SimpleFunction(description = "Bu haftanın toplam alınan uygulama verisini bayt olarak verir. Hafta pazartesi başlar.")
  public long HaftalikAlinanVeri() { agGuncelle(); return kayit.getLong("haftaGelen", 0); }
  @SimpleFunction(description = "Bu hafta Wi-Fi üzerinden gönderilen veriyi bayt olarak verir.")
  public long HaftalikWifiGonderilenVeri() { agGuncelle(); return kayit.getLong("haftaWifiGiden", 0); }
  @SimpleFunction(description = "Bu hafta Wi-Fi üzerinden alınan veriyi bayt olarak verir.")
  public long HaftalikWifiAlinanVeri() { agGuncelle(); return kayit.getLong("haftaWifiGelen", 0); }
  @SimpleFunction(description = "Bu hafta mobil veri üzerinden gönderilen veriyi bayt olarak verir.")
  public long HaftalikMobilGonderilenVeri() { agGuncelle(); return kayit.getLong("haftaMobilGiden", 0); }
  @SimpleFunction(description = "Bu hafta mobil veri üzerinden alınan veriyi bayt olarak verir.")
  public long HaftalikMobilAlinanVeri() { agGuncelle(); return kayit.getLong("haftaMobilGelen", 0); }

  // Olaylar: bağlantı ve trafik değişiklikleri
  @SimpleEvent(description = "Wi-Fi, mobil veri veya diğer bağlantı türü değiştiğinde çalışır. Eski ve yeni türü verir.")
  public void BaglantiTuruDegisti(String eskiTur, String yeniTur) {
    EventDispatcher.dispatchEvent(this, "BaglantiTuruDegisti", eskiTur, yeniTur);
  }
  @SimpleEvent(description = "Yeni ağ trafik ölçümü alındığında güncel istatistik JSON metnini verir.")
  public void AgTrafikGuncellendi(String istatistikJSON) {
    EventDispatcher.dispatchEvent(this, "AgTrafikGuncellendi", istatistikJSON);
  }
  @SimpleEvent(description = "Wi-Fi bağlantısında yeni trafik ölçüldüğünde gönderilen ve alınan bayt miktarını verir.")
  public void WifiTrafikGuncellendi(long gidenBayt, long alinanBayt) {
    EventDispatcher.dispatchEvent(this, "WifiTrafikGuncellendi", gidenBayt, alinanBayt);
  }
  @SimpleEvent(description = "Mobil veri bağlantısında yeni trafik ölçüldüğünde gönderilen ve alınan bayt miktarını verir.")
  public void MobilVeriTrafikGuncellendi(long gidenBayt, long alinanBayt) {
    EventDispatcher.dispatchEvent(this, "MobilVeriTrafikGuncellendi", gidenBayt, alinanBayt);
  }
  @SimpleEvent(description = "Önceki ağ bağlantısı kesildiğinde çalışır.")
  public void AgBaglantisiKesildi() {
    EventDispatcher.dispatchEvent(this, "AgBaglantisiKesildi");
  }
  @SimpleEvent(description = "Haftalık trafik sayaçlarında yeni veri oluştuğunda haftalık istatistik JSON metnini verir.")
  public void HaftalikAgTrafikGuncellendi(String haftalikJSON) {
    EventDispatcher.dispatchEvent(this, "HaftalikAgTrafikGuncellendi", haftalikJSON);
  }

  private void agOlaylariniYayinla(String eskiTur, String yeniTur, long tx, long rx,
      long wifiTx, long wifiRx, long mobilTx, long mobilRx) {
    String eskiEtiket = agTurEtiketi(eskiTur);
    String yeniEtiket = agTurEtiketi(yeniTur);
    if (!eskiTur.equals(yeniTur)) {
      BaglantiTuruDegisti(eskiEtiket, yeniEtiket);
      if (!"bilinmiyor".equals(yeniTur) && "bilinmiyor".equals(eskiTur)) {
        // Bağlantı geri geldi; bağlantı değişikliği olayı yeterlidir.
      } else if ("bilinmiyor".equals(yeniTur)) {
        AgBaglantisiKesildi();
      }
    }
    if (tx > 0 || rx > 0) {
      AgTrafikGuncellendi(AgIstatistikleriniJSON());
      if ("wifi".equals(yeniTur) && (wifiTx > 0 || wifiRx > 0)) WifiTrafikGuncellendi(wifiTx, wifiRx);
      if ("mobil".equals(yeniTur) && (mobilTx > 0 || mobilRx > 0)) MobilVeriTrafikGuncellendi(mobilTx, mobilRx);
      HaftalikAgTrafikGuncellendi(haftalikIstatistikJSON());
    }
  }

  private static String agTurEtiketi(String tur) {
    if ("wifi".equals(tur)) return "Wi-Fi";
    if ("mobil".equals(tur)) return "Mobil veri";
    if ("diger".equals(tur)) return "Diğer";
    return "Bağlantı yok / bilinmiyor";
  }

  private String haftalikIstatistikJSON() {
    try {
      JSONObject j = new JSONObject();
      j.put("haftalikGidenBayt", kayit.getLong("haftaGiden", 0));
      j.put("haftalikAlinanBayt", kayit.getLong("haftaGelen", 0));
      j.put("haftalikWifiGidenBayt", kayit.getLong("haftaWifiGiden", 0));
      j.put("haftalikWifiAlinanBayt", kayit.getLong("haftaWifiGelen", 0));
      j.put("haftalikMobilGidenBayt", kayit.getLong("haftaMobilGiden", 0));
      j.put("haftalikMobilAlinanBayt", kayit.getLong("haftaMobilGelen", 0));
      j.put("haftaBaslangici", kayit.getString("agHafta", agHaftaAnahtari()));
      return j.toString();
    } catch (Exception e) { return "{}"; }
  }

}
