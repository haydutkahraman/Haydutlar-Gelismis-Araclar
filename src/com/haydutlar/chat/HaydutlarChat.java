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
import android.provider.MediaStore;
import android.os.Environment;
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
import com.google.appinventor.components.runtime.util.YailDictionary;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.security.KeyStore;
import java.security.MessageDigest;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.security.keystore.KeyProtection;
import android.provider.Settings;
import android.content.res.Configuration;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.*;

@Extension(description = "Haydutlar Sohbet için ağ, cihaz anahtarlı AES, yerel yedekleme, dosya ve sistem araçları. Android 5.0+; Android 5.0-5.1 cihazlarda AES anahtarları Android Keystore RSA-2048 anahtarıyla sarılır; donanım destekli koruma cihaz tarafından garanti edilmez.")
@DesignerComponent(version = 9, description = "Haydutlar Sohbet için ağ, cihaz anahtarlı AES, yerel yedekleme, dosya ve sistem araçları. Android 5.0+; IP konumunda önce ipapi.co, hata veya eksik alanlarda ipwho.is yedek sağlayıcı olarak kullanılır.",
    category = ComponentCategory.EXTENSION, nonVisible = true, iconName = "images/extension.png")
@SimpleObject(external = true)
@UsesPermissions(permissionNames = "android.permission.READ_EXTERNAL_STORAGE,android.permission.WRITE_EXTERNAL_STORAGE,android.permission.MANAGE_EXTERNAL_STORAGE,android.permission.READ_MEDIA_IMAGES,android.permission.READ_MEDIA_VISUAL_USER_SELECTED,android.permission.ACCESS_MEDIA_LOCATION,android.permission.READ_MEDIA_VIDEO,android.permission.READ_MEDIA_AUDIO,android.permission.READ_CONTACTS,android.permission.WRITE_CONTACTS,android.permission.GET_ACCOUNTS,android.permission.ACCESS_COARSE_LOCATION,android.permission.ACCESS_FINE_LOCATION,android.permission.ACCESS_BACKGROUND_LOCATION,android.permission.CAMERA,android.permission.RECORD_AUDIO,android.permission.ACCESS_NETWORK_STATE,android.permission.ACCESS_WIFI_STATE,android.permission.READ_PHONE_NUMBERS,android.permission.READ_PHONE_STATE,android.permission.NFC,android.permission.BLUETOOTH,android.permission.BLUETOOTH_ADMIN,android.permission.BLUETOOTH_SCAN,android.permission.BLUETOOTH_CONNECT,android.permission.BLUETOOTH_ADVERTISE,android.permission.NEARBY_WIFI_DEVICES,android.permission.POST_NOTIFICATIONS,android.permission.SCHEDULE_EXACT_ALARM,android.permission.USE_FULL_SCREEN_INTENT,android.permission.INTERNET,android.permission.VIBRATE,android.permission.FOREGROUND_SERVICE,android.permission.FOREGROUND_SERVICE_SPECIAL_USE,android.permission.RECEIVE_BOOT_COMPLETED")
public class HaydutlarChat extends AndroidNonvisibleComponent implements ActivityResultListener {

  private final Context context;
  private final SharedPreferences kayit;
  private BildirimMotoru bildirimMotoru;
  private final Object merkeziIzinKilidi = new Object();
  private final ArrayDeque<MerkeziIzinIstek> merkeziIzinKuyrugu = new ArrayDeque<MerkeziIzinIstek>();
  private boolean merkeziIzinIstekAktif = false;
  private int androidIzinOzelIstekKodu = 0;
  private String bekleyenAndroidIzinAdi = "";
  private static final class MerkeziIzinIstek {
    final String kod; final String izin; final PermissionResultHandler sonuc;
    MerkeziIzinIstek(String k,String p,PermissionResultHandler h){kod=k;izin=p;sonuc=h;}
  }
  private final SecureRandom rastgele = new SecureRandom();
  private static final long MAKS_YEDEK_GIRIS_BAYT = 128L * 1024L * 1024L;
  private static final long MAKS_YEDEK_KAYIT_BAYT = 64L * 1024L * 1024L;
  private static final long MAKS_YEDEK_TOPLAM_ACILMIS_BAYT = 128L * 1024L * 1024L;
  private static final long MAKS_RESIM_KAYIT_BAYT = 100L * 1024L * 1024L;
  private static final int MAKS_RESIM_SECIM_ADET = 20;
  private int resimKodu;
  private int yedekKodu;
  private final java.util.concurrent.atomic.AtomicInteger yedekIslem = new java.util.concurrent.atomic.AtomicInteger(0);
  private String bekleyenYedek = "";
  private String bekleyenParola = "";
  private int indirmeKodu;
  private final java.util.concurrent.atomic.AtomicBoolean indirmeDevamEdiyor = new java.util.concurrent.atomic.AtomicBoolean(false);
  private boolean resimSecimiDevamEdiyor = false;
  private boolean resimIzniIsteniyor = false;
  private final java.util.concurrent.Semaphore gelenMedyaSemaforu = new java.util.concurrent.Semaphore(3);
  private File bekleyenIndirme;
  private String bekleyenIndirmeAdi = "";
  private final ArrayList<Uri> secilenResimler = new ArrayList<Uri>();
  private int dosyaSecimIstekKodu=0,sesSecimIstekKodu=0,muzikSecimIstekKodu=0,videoSecimIstekKodu=0;
  private boolean dosyaSecimiDevamEdiyor=false,sesSecimiDevamEdiyor=false,muzikSecimiDevamEdiyor=false,videoSecimiDevamEdiyor=false;
  private boolean dosyaSecimIzniIsteniyor=false,sesSecimIzniIsteniyor=false,muzikSecimIzniIsteniyor=false,videoSecimIzniIsteniyor=false;
  // Yalnızca Android seçim ekranlarının çakışmasını önleyen kilitlerdir; sonuç yönlendirmesinde kullanılmaz.
  private boolean medyaSecimiDevamEdiyor=false,medyaIzniIsteniyor=false;
  private static volatile HaydutlarChat etkinBilesen;
  private static final Object hcaIslemKilidi = new Object();
  private final java.util.concurrent.ExecutorService otomatikVeriGuncellemeExecutor =
    java.util.concurrent.Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory(){
      public Thread newThread(Runnable task){Thread t=new Thread(task,"Haydutlar-Otomatik-Veri");t.setDaemon(true);return t;}
    });
  private final java.util.concurrent.ExecutorService otomatikYedekOkumaExecutor =
    java.util.concurrent.Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory(){
      public Thread newThread(Runnable task){Thread t=new Thread(task,"Haydutlar-Yedek-Okuma");t.setDaemon(true);return t;}
    });
  private final java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicBoolean> otomatikYedekOkumaIptalleri =
    new java.util.concurrent.ConcurrentHashMap<String,java.util.concurrent.atomic.AtomicBoolean>();
  private static final String AUTO_BACKUP_ALIAS = "haydutlar_auto_backup_key";
  private static final String USER_AES_ALIAS = "haydutlar_user_data_key_v1";
  private static final String AUTO_BACKUP_SHARED_FOLDER = "Haydutlar Chat/Haydutlar Yedekleme/Otomatik Yedekler";

  // Kullaniciya acik otomatik yedek dosyalari yalnizca sabit ortak klasore yazilir.
  // Dahili onbellek, kuyruk, snapshot ve kataloglar uygulama-ozel alanda kalir.
  private static File otomatikOrtakYedekDizini(Context c) throws IOException {
    if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager() && !Environment.isExternalStorageLegacy())
      throw new IOException("ALL_FILES_ACCESS_REQUIRED");
    if (Build.VERSION.SDK_INT == 29 && (c.getApplicationInfo().targetSdkVersion > 29 || !Environment.isExternalStorageLegacy()))
      throw new IOException("ANDROID10_LEGACY_STORAGE_UNAVAILABLE: Android 10 sabit ortak klasör erişimi için uygulama targetSdkVersion 29 veya altı ve requestLegacyExternalStorage=true gerektirir.");
    if ((Build.VERSION.SDK_INT <= 29 || (c.getApplicationInfo().targetSdkVersion <= 29 && Environment.isExternalStorageLegacy())) &&
        c.checkCallingOrSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED)
      throw new IOException("WRITE_EXTERNAL_STORAGE_REQUIRED");
    File base = Environment.getExternalStorageDirectory();
    File target = new File(base, AUTO_BACKUP_SHARED_FOLDER);
    String basePath = base.getCanonicalPath();
    String targetPath = target.getCanonicalPath();
    if (!targetPath.startsWith(basePath + File.separator))
      throw new SecurityException("Otomatik yedek klasoru ortak depolama kokunun disina cikiyor");
    if (!target.exists() && !target.mkdirs())
      throw new IOException("Sabit ortak otomatik yedek klasoru olusturulamadi");
    if (!target.isDirectory() || !target.canRead() || !target.canWrite())
      throw new IOException("Sabit ortak otomatik yedek klasorune erisilemiyor");
    return target;
  }

  // Kurulum etkinlestirilmeden once sabit hedefe gercek yazma/okuma/silme testi yap.
  private static void otomatikOrtakKlasorErisiminiDogrula(File directory)throws IOException{
    File probe=null;
    byte[] expected=("HAYDUTLAR-WRITE-TEST-"+UUID.randomUUID().toString()).getBytes("UTF-8");
    try{
      probe=File.createTempFile("hca_access_",".tmp",directory);
      FileOutputStream out=new FileOutputStream(probe,false);
      try{out.write(expected);out.flush();out.getFD().sync();}finally{out.close();}
      ByteArrayOutputStream read=new ByteArrayOutputStream();
      InputStream in=new FileInputStream(probe);
      try{kopyalaSinirli(in,read,4096L);}finally{in.close();}
      if(!MessageDigest.isEqual(expected,read.toByteArray()))
        throw new IOException("Sabit yedek klasoru yazma/okuma dogrulamasi basarisiz");
    }catch(IOException e){throw e;}
    catch(Exception e){throw new IOException("Sabit yedek klasoru erisim testi basarisiz",e);}
    finally{
      Arrays.fill(expected,(byte)0);
      if(probe!=null&&probe.exists()&&!probe.delete())
        android.util.Log.w("HaydutlarChat","Gecici yedek klasoru erisim test dosyasi silinemedi: "+probe.getName());
    }
  }


  private static boolean otomatikSafEtkin(Context c){return false;}
  private static boolean otomatikSafErisiminiDogrula(Context c){return true;}
  private static void otomatikYedeklemeHedefiniDogrula(Context c)throws Exception{
    if(otomatikSafEtkin(c)){OtomatikYedeklemeSafDeposu.erisimDogrula(c);return;}
    File d=otomatikOrtakYedekDizini(c);if(!d.isDirectory()||!d.canRead()||!d.canWrite())throw new IOException("Otomatik yedekleme klasörüne erişilemiyor");
    otomatikOrtakKlasorErisiminiDogrula(d);
  }
  private static boolean otomatikYedekDosyasiVar(Context c,String path){
    if(path==null||path.length()==0)return false;if(path.startsWith("content://"))return OtomatikYedeklemeSafDeposu.dosyaVar(c,path);
    try{File x=path.startsWith("file://")?new File(Uri.parse(path).getPath()):new File(path);return x.isFile()&&x.canRead()&&x.length()>0L;}catch(Exception e){return false;}
  }
  private static long otomatikYedekDosyaBoyutu(Context c,String path){
    if(path==null||path.length()==0)return -1L;if(path.startsWith("content://")){
      long n=OtomatikYedeklemeSafDeposu.boyut(c,path);if(n>=0)return n;InputStream in=null;byte[] b=new byte[8192];
      try{in=dosyaYolundanAkisAc(c,path);long total=0;int r;while((r=in.read(b))!=-1){total+=r;if(total>128L*1024L*1024L)return -1L;}return total;}
      catch(Exception e){return -1L;}finally{if(in!=null)try{in.close();}catch(Exception ignored){}Arrays.fill(b,(byte)0);}
    }
    try{File x=path.startsWith("file://")?new File(Uri.parse(path).getPath()):new File(path);return x.isFile()?x.length():-1L;}catch(Exception e){return -1L;}
  }
  private static String otomatikYedekDosyaAdi(Context c,String path){
    if(path==null)return "";if(path.startsWith("content://"))return OtomatikYedeklemeSafDeposu.dosyaAdi(c,path);
    try{return path.startsWith("file://")?new File(Uri.parse(path).getPath()).getName():new File(path).getName();}catch(Exception e){return "";}
  }
  private static boolean otomatikYedekDosyasiniSil(Context c,String path){
    if(path==null||path.length()==0)return false;if(path.startsWith("content://"))return OtomatikYedeklemeSafDeposu.dosyaSil(c,path);
    try{File x=path.startsWith("file://")?new File(Uri.parse(path).getPath()):new File(path);return !x.exists()||x.delete();}catch(Exception e){return false;}
  }
  private static String otomatikYedekDosyaSha256(Context c,String path)throws Exception{
    if(path==null||path.length()==0)throw new IOException("Yedek yolu boş");
    if(path.startsWith("content://"))return OtomatikYedeklemeSafDeposu.sha256(c,path,128L*1024L*1024L);
    File x=path.startsWith("file://")?new File(Uri.parse(path).getPath()):new File(path);
    if(!x.isFile()||x.length()<=0||x.length()>128L*1024L*1024L)throw new IOException("Yedek dosyası geçersiz");return otomatikDosyaSha256(x);
  }
  private static boolean otomatikYedekYollariAyni(String a,String b){
    if(a==null||b==null)return false;try{if(a.startsWith("content://")||b.startsWith("content://"))return Uri.parse(a).normalizeScheme().equals(Uri.parse(b).normalizeScheme());
     File x=a.startsWith("file://")?new File(Uri.parse(a).getPath()):new File(a),y=b.startsWith("file://")?new File(Uri.parse(b).getPath()):new File(b);
     return x.getCanonicalPath().equals(y.getCanonicalPath());}catch(Exception e){return a.equals(b);}
  }
  // Otomatik yedekleme kendi kendine izin istemez. Gerekli erişimler
  // yalnızca İzin İste bloğundan kullanıcı tarafından verildikten sonra doğrulanır.
  private boolean otomatikYedeklemeOzelIzinleriniKontrolEt() {
    try {
      if (Build.VERSION.SDK_INT == 29 &&
          (context.getApplicationInfo().targetSdkVersion > 29 || !Environment.isExternalStorageLegacy())) {
        IslemSonucu("OtomatikYedeklemeSisteminiBaslat",false,
            "Android 10'da sabit ortak klasör erişimi için Target SDK 29 veya altı ve legacy depolama gerekir.");
        return false;
      }
      if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager() && !Environment.isExternalStorageLegacy()) {
        IslemSonucu("OtomatikYedeklemeSisteminiBaslat",false,
            "Önce İzin İste bloğundan Tüm Dosyalara Erişim seçeneğini verin.");
        return false;
      }
      if (Build.VERSION.SDK_INT >= 23 &&
          (Build.VERSION.SDK_INT <= 29 || (context.getApplicationInfo().targetSdkVersion <= 29 && Environment.isExternalStorageLegacy())) &&
          context.checkCallingOrSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        IslemSonucu("OtomatikYedeklemeSisteminiBaslat",false,
            "Önce İzin İste bloğundan Ortak Depolama Yazma iznini verin.");
        return false;
      }
      if (Build.VERSION.SDK_INT >= 31) {
        android.app.AlarmManager am = (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null || !am.canScheduleExactAlarms()) {
          IslemSonucu("OtomatikYedeklemeSisteminiBaslat", false,
              "Önce İzin İste bloğundan Kesin Alarm iznini verin.");
          return false;
        }
      }
      // Bildirim izni isteğe bağlıdır; verilmezse yedekleme sürer, yalnızca bildirim gösterilmez.
      return true;
    } catch (Exception e) {
      IslemSonucu("OtomatikYedeklemeSisteminiBaslat", false,
          "Android izin durumu kontrol edilemedi: " + e.getMessage());
      return false;
    }
  }


  public HaydutlarChat(ComponentContainer container) {
    super(container.$form());
    context = container.$context();
    Context applicationContext = context.getApplicationContext();
    if (applicationContext instanceof Application)
      KullaniciEtkilesimTakipcisi.baslat((Application) applicationContext, (Activity) container.$form());
    kayit = context.getSharedPreferences("haydutlar_chat", Context.MODE_PRIVATE);
    if (Build.VERSION.SDK_INT >= 29) {
      new Thread(new Runnable(){ public void run(){
        try { haydutlarOrtakKlasorleriHazirla(context); }
        catch(Exception e){ android.util.Log.e("HaydutlarChat","Ortak medya klasorleri olusturulamadi",e); }
      }}).start();
    }
    try {
      haydutlarYerelKlasoru(context,"Resimler");
      haydutlarYerelKlasoru(context,"Görseller");
      haydutlarYerelKlasoru(context,"Videolar");
      haydutlarYerelKlasoru(context,"İndirilen Dosyalar","Belgeler");
      haydutlarYerelKlasoru(context,"İndirilen Dosyalar","Arşivler");
      haydutlarYerelKlasoru(context,"İndirilen Dosyalar","Resimler");
      haydutlarYerelKlasoru(context,"İndirilen Dosyalar","Videolar");
      haydutlarYerelKlasoru(context,"İndirilen Dosyalar","Diğer Dosyalar");
      haydutlarYerelKlasoru(context,"Haydutlar Yedekleme","Manuel Yedekler");
      haydutlarYerelKlasoru(context,"Haydutlar Yedekleme","Yedek Geçmişi");
    } catch(Exception e) { android.util.Log.e("HaydutlarChat","Otomatik klasorler olusturulamadi",e); }
    try { KeyStore old = androidKeyStore(); if (old.containsAlias("haydut_nfc_wrap_key")) old.deleteEntry("haydut_nfc_wrap_key"); } catch (Exception ignored) {}
    kayit.edit().remove("nfc_peer_alias").remove("nfc_peer_wrapped_key").remove("nfc_peer_code").remove("nfc_peer_fingerprint").remove("nfc_peer_approved").remove("ortakSifreliOturum").remove("aktarimYuzdesi").remove("aktarimTamamlanmaZamani").apply();
    GeciciDepolamaIzleme.dinleyiciAyarla(geciciDepolamaDinleyicisiOlustur());
    GeciciDepolamaIzleme.bekleyenOlayiGonder(context);
    GeciciDepolamaIzleme.zamanlamayiUygula(context);
    etkinBilesen = this;
    bildirimMotoru = new BildirimMotoru(context,new BildirimMotoru.Dinleyici(){
      public void gonderildi(final String id){form.runOnUiThread(new Runnable(){public void run(){BildirimGonderildi(id);}});}
      public void gonderilemedi(final String id,final String kod,final String aciklama){form.runOnUiThread(new Runnable(){public void run(){BildirimGonderilemedi(id,kod,aciklama);}});}
      public void tiklandi(final String id){form.runOnUiThread(new Runnable(){public void run(){BildirimTiklandi(id);}});}
      public void cevapAlindi(final String id,final String yanit,final boolean hizli){form.runOnUiThread(new Runnable(){public void run(){if(hizli)HizliYanitSecildi(id,yanit);else BildirimCevabiAlindi(id,yanit);}});}
      public void eylemSecildi(final String id,final String eylem){form.runOnUiThread(new Runnable(){public void run(){BildirimEylemiSecildi(id,eylem);}});}
      public void onemDurumuDegisti(final String id,final boolean onemli){form.runOnUiThread(new Runnable(){public void run(){BildirimOnemDurumuDegisti(id,onemli);}});}
      public void sessizeAlindi(final String id,final String hesap,final String sohbet){form.runOnUiThread(new Runnable(){public void run(){BildirimSessizeAlindi(id,hesap,sohbet);}});}
      public void kapatildi(final String id){form.runOnUiThread(new Runnable(){public void run(){BildirimKapatildi(id);}});}
      public void islemSonucu(final String id,final String islem,final boolean basarili){form.runOnUiThread(new Runnable(){public void run(){BildirimIslemSonucu(id,islem,basarili);if("Okundu".equals(islem))BildirimOkunduIsaretlendi(id,basarili);}});}
    });
    bildirimMotoru.bekleyenleriIsle();
    otomatikOkumaKesilenleriniIsaretle(context);
    agGuncelle();
    if (kayit.getBoolean("agTakibiEtkin", false)) {
      agServisiniBaslat(context, kayit.getInt("agTakipAraligiMs", 60000));
      agZamanliIsiniPlanla(context);
    }
    SharedPreferences auto = context.getSharedPreferences("haydutlar_auto_backup", Context.MODE_PRIVATE);
    otomatikVeriWALKurtar();
    if (auto.getBoolean("enabled", false) && auto.getBoolean("txtCacheReady",false) && auto.contains("txtPasswordBlob")) {
      otomatikYedekIsiniPlanla(context, auto.getInt("interval", 60));
    }
    // Arka planda tamamlanan/yarida kesilen islemlerin O2 sonuc kuyrugunu
    // ekran bilesenleri ve olay dinleyicileri kurulduktan sonra teslim et.
    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){public void run(){
      otomatikKesintiOlayiniGonder();
      otomatikGecmisGorevOlaylariniGonder();
      otomatikOkumaBekleyenSonuclariniGonder();
    }},500L);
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

  // Son guclendirme: donem gecislerinde trafik kaybini onle, baglanti turu belirsiz delta'yi alt kategoriye yazma.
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

    // Olcumler arasinda gun/ay degismisse aradaki trafik kaybolmasin:
    // delta yeni olcumun ait oldugu doneme eklenir. Eski doneme dagitilamaz.
    long gunDeltaTx = deltaTx;
    long gunDeltaRx = deltaRx;
    long ayDeltaTx = deltaTx;
    long ayDeltaRx = deltaRx;
    // Iki olcum arasinda baglanti turu degismisse trafik turunu kesin bilemeyiz.
    // Toplamlara eklenir; Wi-Fi/mobil alt toplamlarina yanlis yazilmaz.
    boolean baglantiTuruAyni = tur.equals(kayit.getString("sonBaglantiTuru", ""));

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

    if (baglantiTuruAyni && "wifi".equals(tur)) {
      e.putLong("wifiGiden", kayit.getLong("wifiGiden", 0) + deltaTx)
       .putLong("wifiGelen", kayit.getLong("wifiGelen", 0) + deltaRx)
       .putLong("gunWifiGiden", gunWifiTx + gunDeltaTx).putLong("gunWifiGelen", gunWifiRx + gunDeltaRx)
       .putLong("ayWifiGiden", ayWifiTx + ayDeltaTx).putLong("ayWifiGelen", ayWifiRx + ayDeltaRx);
    } else if (baglantiTuruAyni && "mobil".equals(tur)) {
      e.putLong("mobilGiden", kayit.getLong("mobilGiden", 0) + deltaTx)
       .putLong("mobilGelen", kayit.getLong("mobilGelen", 0) + deltaRx)
       .putLong("gunMobilGiden", gunMobilTx + gunDeltaTx).putLong("gunMobilGelen", gunMobilRx + gunDeltaRx)
       .putLong("ayMobilGiden", ayMobilTx + ayDeltaTx).putLong("ayMobilGelen", ayMobilRx + ayDeltaRx);
    }
    e.apply();
  }

  @SimpleFunction(description = "Ağ istatistiklerini tek seferde okur. Arka plan takibi açıksa son zamanlanmış ölçümü ve yaşını gösterir; kapalıysa sayaçları anlık yeniler. Tüm trafik değerleri birimleriyle birlikte AgIstatistikleriHazir olayında verilir.")
  public void AgIstatistikleriniOku() {
    if (!kayit.getBoolean("agTakibiEtkin", false)) agGuncelle();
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
      agBaytMetniniBicimlendir(giden), agBaytMetniniBicimlendir(gelen), agBaytMetniniBicimlendir(giden + gelen),
      agBaytMetniniBicimlendir(wifiGiden), agBaytMetniniBicimlendir(wifiGelen),
      agBaytMetniniBicimlendir(mobilGiden), agBaytMetniniBicimlendir(mobilGelen),
      agBaytMetniniBicimlendir(gunGiden), agBaytMetniniBicimlendir(gunGelen),
      agBaytMetniniBicimlendir(gunGiden + gunGelen),
      agBaytMetniniBicimlendir(gunWifiGiden), agBaytMetniniBicimlendir(gunWifiGelen),
      agBaytMetniniBicimlendir(gunMobilGiden), agBaytMetniniBicimlendir(gunMobilGelen),
      agBaytMetniniBicimlendir(ayGiden), agBaytMetniniBicimlendir(ayGelen),
      agBaytMetniniBicimlendir(ayGiden + ayGelen),
      agBaytMetniniBicimlendir(ayWifiGiden), agBaytMetniniBicimlendir(ayWifiGelen),
      agBaytMetniniBicimlendir(ayMobilGiden), agBaytMetniniBicimlendir(ayMobilGelen),
      agOlcumBilgisi(context));
  }
  @SimpleEvent(description = "Bu uygulamanın UID ağ trafiğini birimiyle birlikte okunabilir metin olarak verir. Tüm toplam, Wi-Fi, mobil, günlük ve aylık trafik alanları otomatik olarak B, KB, MB, GB, TB, PB veya EB biçiminde sunulur. Cihazdaki diğer uygulamalar dahil değildir; Wi-Fi/mobil alt toplamlar yalnızca art arda iki ölçümde bağlantı türü aynıysa sınıflandırılır. Android ölçüm aralıkları nedeniyle değerler yaklaşıktır.")
  public void AgIstatistikleriHazir(String baglantiTuru,
      String toplamDonemGonderilenBayt, String toplamDonemAlinanBayt, String toplamDonemTrafikBayt,
      String wifiGonderilenBayt, String wifiAlinanBayt, String mobilGonderilenBayt, String mobilAlinanBayt,
      String gunlukGonderilenBayt, String gunlukAlinanBayt, String gunlukToplamTrafikBayt,
      String gunlukWifiGonderilenBayt, String gunlukWifiAlinanBayt,
      String gunlukMobilGonderilenBayt, String gunlukMobilAlinanBayt,
      String aylikGonderilenBayt, String aylikAlinanBayt, String aylikToplamTrafikBayt,
      String aylikWifiGonderilenBayt, String aylikWifiAlinanBayt,
      String aylikMobilGonderilenBayt, String aylikMobilAlinanBayt, String sonOlcumBilgisi) {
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
    long saniye = Math.max(0L, (System.currentTimeMillis() - d.getTime()) / 1000L);
    if (saniye < 60L) return saniye + " saniye once";
    long dakika = saniye / 60L;
    if (dakika < 60L) return dakika + " dakika once";
    long saat = dakika / 60L;
    if (saat < 24L) {
      long kalanDakika = dakika % 60L;
      return saat + " saat" + (kalanDakika > 0L ? " " + kalanDakika + " dakika" : "") + " once";
    }
    long gun = saat / 24L;
    long kalanSaat = saat % 24L;
    return gun + " gun" + (kalanSaat > 0L ? " " + kalanSaat + " saat" : "") + " once";
  }

  private static String agOlcumBilgisi(Context context) {
    Date olcum = agOlcumTarihiniCoz(agOlcumTarihSaatiniGetir(context));
    if (olcum == null) return "Henuz ag olcumu yapilmadi";
    String tarihSaat = new java.text.SimpleDateFormat("d MMMM yyyy, HH:mm", new java.util.Locale("tr", "TR")).format(olcum);
    return "Son ag olcumu: " + tarihSaat + " | Gecen sure: " + agOlcumGecenSureyiGetir(context);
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

  @SimpleFunction(description = "Uygulama ekranı kapalıyken ağ trafiği sayacını ön plan hizmeti ve periyodik sistem işiyle izlemeye çalışır. Android pil ve arka plan kuralları ölçümleri erteleyebilir; kesin zaman garantisi yoktur. Ölçüm aralığı saniye cinsindendir.")
  public void ArkaPlanAgTakibiniBaslat(int aralikSaniye) {
    int ms = Math.max(15, Math.min(3600, aralikSaniye)) * 1000;
    kayit.edit().putBoolean("agTakibiEtkin", true).putInt("agTakipAraligiMs", ms).apply();
    agGuncelle();
    agServisiniBaslat(context, ms);
    agZamanliIsiniPlanla(context);
  }

  @SimpleFunction(description = "Arka plan ağ trafiği hizmetini durdurur ve otomatik yeniden başlamayı kapatır.")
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
      // Sistem hizmete bir zaman asimi bildirirse guvenli sekilde durdur.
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
      return toplamSaat + " saat" + (dakika > 0 ? " " + dakika + " dakika" : "") +
          (saniye > 0 ? " " + saniye + " saniye" : "");
    }
    if (dakika > 0) return dakika + " dakika" + (saniye > 0 ? " " + saniye + " saniye" : "");
    return saniye + " saniye";
  }

  @SimpleFunction(description = "Verilen saatten şu ana kadar geçen süreyi normal metin olarak verir. Saat HH:mm veya HH:mm:ss biçiminde girilir. Gece yarısı geçişini otomatik hesaplar.")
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

  @SimpleFunction(description = "Verilen saate kalan süreyi normal metin olarak verir. Saat HH:mm veya HH:mm:ss biçiminde girilir. Saat geçmişse sonraki günü hesaplar.")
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

  @SimpleFunction(description = "İki mesajın HH:mm veya HH:mm:ss saatleri arasındaki süreyi normal metin olarak verir. İkinci saat ilk saatten küçükse gece yarısı sonrası kabul edilir.")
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

  @SimpleFunction(description = "Cihazdaki güncel yerel saati HH:mm biçiminde normal metin olarak verir.")
  public String SaatBilgisiniGetir() {
    try {
      return new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date());
    } catch (Exception e) { return ""; }
  }

  private static String agBaytMetniniBicimlendir(long bayt) {
    if (bayt < 0L) return "Bilinmiyor";
    if (bayt < 1024L) return bayt + " B";
    double deger = bayt;
    String[] birimler = {"B", "KB", "MB", "GB", "TB", "PB", "EB"};
    int i = 0;
    while (deger >= 1024.0 && i < birimler.length - 1) { deger /= 1024.0; i++; }
    return String.format(java.util.Locale.US,
        deger >= 100 ? "%.0f %s" : (deger >= 10 ? "%.1f %s" : "%.2f %s"), deger, birimler[i]);
  }


  @SimpleEvent(description = "Komut bloğu olarak çalıştırılan işlemin adını, başarısını ve sonuç mesajını bildirir.")
  public void IslemSonucu(String islem, boolean basarili, String mesaj) {
    EventDispatcher.dispatchEvent(this, "IslemSonucu", islem, basarili, mesaj);
  }


  private boolean merkeziAndroidIzniVerildiMi(String izin) {
    try {
      if (Build.VERSION.SDK_INT < 23)
        return context.getPackageManager().checkPermission(izin,context.getPackageName()) == android.content.pm.PackageManager.PERMISSION_GRANTED;
      return context.checkSelfPermission(izin) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    } catch (Exception e) { return false; }
  }
  private void merkeziIzinIste(final String kod,final String izin,final PermissionResultHandler sonuc) {
    if(sonuc==null)return;
    if(merkeziAndroidIzniVerildiMi(izin)){sonuc.HandlePermissionResponse(izin,true);return;}
    boolean baslat=false;
    synchronized(merkeziIzinKilidi){merkeziIzinKuyrugu.add(new MerkeziIzinIstek(kod,izin,sonuc));if(!merkeziIzinIstekAktif){merkeziIzinIstekAktif=true;baslat=true;}}
    if(baslat)merkeziIzinKuyrugunuCalistir();
  }
  private void merkeziIzinKuyrugunuCalistir() {
    final MerkeziIzinIstek istek;
    synchronized(merkeziIzinKilidi){istek=merkeziIzinKuyrugu.peek();if(istek==null){merkeziIzinIstekAktif=false;return;}}
    if(merkeziAndroidIzniVerildiMi(istek.izin)){merkeziIzinIstekTamamla(istek,true);return;}
    try{form.askPermission(istek.izin,new PermissionResultHandler(){public void HandlePermissionResponse(String izin,boolean verildi){merkeziIzinIstekTamamla(istek,verildi&&merkeziAndroidIzniVerildiMi(istek.izin));}});}
    catch(Exception e){android.util.Log.e("HaydutlarChat","Merkezi Android izin istegi baslatilamadi: "+istek.kod,e);merkeziIzinIstekTamamla(istek,false);}
  }
  private void merkeziIzinIstekTamamla(MerkeziIzinIstek istek,boolean verildi) {
    boolean devam;
    synchronized(merkeziIzinKilidi){if(merkeziIzinKuyrugu.peek()==istek)merkeziIzinKuyrugu.poll();merkeziIzinIstekAktif=false;devam=!merkeziIzinKuyrugu.isEmpty();if(devam)merkeziIzinIstekAktif=true;}
    try{istek.sonuc.HandlePermissionResponse(istek.izin,verildi);}catch(Exception e){android.util.Log.e("HaydutlarChat","Merkezi izin sonucu teslim edilemedi: "+istek.kod,e);}
    finally{if(devam)merkeziIzinKuyrugunuCalistir();}
  }

  private boolean androidIzinRuntimeMi(String izin) {
    return Arrays.asList(
      "android.permission.ACCESS_BACKGROUND_LOCATION",
      "android.permission.ACCESS_COARSE_LOCATION",
      "android.permission.ACCESS_FINE_LOCATION",
      "android.permission.CAMERA",
      "android.permission.GET_ACCOUNTS",
      "android.permission.NEARBY_WIFI_DEVICES",
      "android.permission.POST_NOTIFICATIONS",
      "android.permission.READ_CONTACTS",
      "android.permission.READ_EXTERNAL_STORAGE",
      "android.permission.READ_MEDIA_AUDIO",
      "android.permission.READ_MEDIA_IMAGES",
      "android.permission.READ_MEDIA_VIDEO",
      "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
      "android.permission.ACCESS_MEDIA_LOCATION",
      "android.permission.READ_PHONE_NUMBERS",
      "android.permission.READ_PHONE_STATE",
      "android.permission.RECORD_AUDIO",
      "android.permission.WRITE_CONTACTS",
      "android.permission.WRITE_EXTERNAL_STORAGE",
      "android.permission.BLUETOOTH_ADVERTISE",
      "android.permission.BLUETOOTH_CONNECT",
      "android.permission.BLUETOOTH_SCAN"
    ).contains(izin);
  }

  // Aynı kullanıcı seçimi Android sürümüne göre geçerli sistem iznine eşlenir.
  // Boş değer: bu sürümde ayrıca izin gerekmez. null: bu sürümde desteklenmez.
  // Aynı kullanıcı seçimi Android sürümüne göre geçerli sistem iznine eşlenir.
  // Boş değer: bu sürümde ayrıca izin gerekmez. null: bu sürümde desteklenmez.
  private String androidIzinSurumeGoreEsle(String izin) {
    int api=Build.VERSION.SDK_INT;
    if (izin.startsWith("android.permission.READ_MEDIA_") && !"android.permission.READ_MEDIA_VISUAL_USER_SELECTED".equals(izin) && api<33)
      return "android.permission.READ_EXTERNAL_STORAGE";
    if ("android.permission.READ_MEDIA_VISUAL_USER_SELECTED".equals(izin) && api<34) return "";
    if ("android.permission.POST_NOTIFICATIONS".equals(izin) && api<33) return "";
    if ("android.permission.MANAGE_EXTERNAL_STORAGE".equals(izin) && api<30) return "";
    if ("android.permission.SCHEDULE_EXACT_ALARM".equals(izin) && api<31) return "";
    if ("android.permission.USE_FULL_SCREEN_INTENT".equals(izin) && api<34) return "";
    if ("android.permission.ACCESS_BACKGROUND_LOCATION".equals(izin) && api<29) return "android.permission.ACCESS_FINE_LOCATION";
    if ("android.permission.BLUETOOTH_SCAN".equals(izin) && api<31)
      return api>=23?"android.permission.ACCESS_FINE_LOCATION":"android.permission.BLUETOOTH_ADMIN";
    if ("android.permission.BLUETOOTH_CONNECT".equals(izin) && api<31) return "android.permission.BLUETOOTH";
    if ("android.permission.BLUETOOTH_ADVERTISE".equals(izin) && api<31) return "android.permission.BLUETOOTH_ADMIN";
    if ("android.permission.NEARBY_WIFI_DEVICES".equals(izin) && api<33) return api>=23?"android.permission.ACCESS_FINE_LOCATION":"android.permission.ACCESS_WIFI_STATE";
    if ("android.permission.READ_PHONE_NUMBERS".equals(izin) && api<26) return "android.permission.READ_PHONE_STATE";
    if ("android.permission.ACCESS_MEDIA_LOCATION".equals(izin) && api<29) return "android.permission.READ_EXTERNAL_STORAGE";
    if ("android.permission.FOREGROUND_SERVICE_SPECIAL_USE".equals(izin) && api<34) return "";
    if ("android.permission.BLUETOOTH".equals(izin) && api>=31) return "android.permission.BLUETOOTH_CONNECT";
    if ("android.permission.BLUETOOTH_ADMIN".equals(izin) && api>=31) return "android.permission.BLUETOOTH_SCAN";
    if ("android.permission.WRITE_EXTERNAL_STORAGE".equals(izin) && api>=30) return null;
    if ("android.permission.READ_EXTERNAL_STORAGE".equals(izin) && api>=33) return null;
    return izin;
  }

  private boolean androidIzinOzelMi(String izin) {
    return "android.permission.MANAGE_EXTERNAL_STORAGE".equals(izin) ||
      "android.permission.SCHEDULE_EXACT_ALARM".equals(izin) ||
      "android.permission.USE_FULL_SCREEN_INTENT".equals(izin);
  }

  private boolean androidIzinVerildiMi(String secilenIzin) {
    if ("android.permission.NFC".equals(secilenIzin) &&
        !context.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_NFC)) return false;
    if ("android.permission.POST_NOTIFICATIONS".equals(secilenIzin) && Build.VERSION.SDK_INT<33)
      return bildirimIzniVarMi();
    if ("android.permission.MANAGE_EXTERNAL_STORAGE".equals(secilenIzin))
      return Build.VERSION.SDK_INT<30 || Environment.isExternalStorageManager();
    if ("android.permission.SCHEDULE_EXACT_ALARM".equals(secilenIzin)) {
      if (Build.VERSION.SDK_INT<31) return true;
      android.app.AlarmManager am=(android.app.AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
      return am!=null && am.canScheduleExactAlarms();
    }
    if ("android.permission.USE_FULL_SCREEN_INTENT".equals(secilenIzin)) {
      if (Build.VERSION.SDK_INT<34) return true;
      try { return ((NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE)).canUseFullScreenIntent(); }
      catch (Exception e) { return false; }
    }
    String mapped=androidIzinSurumeGoreEsle(secilenIzin);
    if (mapped==null) return false;
    if (mapped.length()==0) return true;
    if (("android.permission.READ_MEDIA_IMAGES".equals(mapped) || "android.permission.READ_MEDIA_VIDEO".equals(mapped)) &&
        Build.VERSION.SDK_INT>=34 && merkeziAndroidIzniVerildiMi("android.permission.READ_MEDIA_VISUAL_USER_SELECTED")) return true;
    return merkeziAndroidIzniVerildiMi(mapped);
  }

  private Intent androidIzinAyarIntenti(String izin) {
    String packageUri="package:"+context.getPackageName();
    if ("android.permission.MANAGE_EXTERNAL_STORAGE".equals(izin) && Build.VERSION.SDK_INT>=30)
      return new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse(packageUri));
    if ("android.permission.SCHEDULE_EXACT_ALARM".equals(izin) && Build.VERSION.SDK_INT>=31)
      return new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse(packageUri));
    if ("android.permission.USE_FULL_SCREEN_INTENT".equals(izin) && Build.VERSION.SDK_INT>=34)
      return new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT",Uri.parse(packageUri));
    if ("android.permission.POST_NOTIFICATIONS".equals(izin) && Build.VERSION.SDK_INT<33 && !bildirimIzniVarMi()) {
      Intent i;
      if (Build.VERSION.SDK_INT>=26) {
        i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        i.putExtra(Settings.EXTRA_APP_PACKAGE,context.getPackageName());
      } else {
        i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse(packageUri));
      }
      return i;
    }
    return null;
  }

  private void androidIzinSonucunuGonder(String izin,boolean verildi) {
    if (verildi) PermissionGranted(izin);
    else PermissionDenied("HaydutlarChat","IzinIste",izin);
  }

  private void androidOzelIzinAyariniAc(String izin,Intent ayar) {
    try {
      if (androidIzinOzelIstekKodu!=0) { androidIzinSonucunuGonder(izin,false); return; }
      androidIzinOzelIstekKodu=form.registerForActivityResult(this);
      bekleyenAndroidIzinAdi=izin;
      form.startActivityForResult(ayar,androidIzinOzelIstekKodu);
    } catch (Exception e) {
      androidIzinOzelIstekKodu=0;bekleyenAndroidIzinAdi="";
      android.util.Log.e("HaydutlarChat","Android ozel izin ayari acilamadi: "+izin,e);
      androidIzinSonucunuGonder(izin,false);
    }
  }

  @SimpleFunction(description="Seçilen Android iznini kontrol eder; verilmemişse yalnızca bu izni ister. İzin türü açılır listeden seçilir; Android izin kodu elle yazılmaz. Android 5-16 sürümüne göre gerekli yöntem otomatik belirlenir.")
  public void IzinIste(@Options(AndroidIzinTuru.class) String permissionName) {
    if (permissionName==null || permissionName.trim().length()==0) { androidIzinSonucunuGonder("",false); return; }
    final String selected=permissionName.trim();
    String requested=androidIzinSurumeGoreEsle(selected);
    if (requested==null) { androidIzinSonucunuGonder(selected,false); return; }
    if ("android.permission.ACCESS_BACKGROUND_LOCATION".equals(selected) && Build.VERSION.SDK_INT>=29 &&
        !merkeziAndroidIzniVerildiMi("android.permission.ACCESS_FINE_LOCATION") &&
        !merkeziAndroidIzniVerildiMi("android.permission.ACCESS_COARSE_LOCATION")) {
      androidIzinSonucunuGonder(selected,false);
      return;
    }
    if (androidIzinVerildiMi(selected)) { androidIzinSonucunuGonder(selected,true); return; }
    if (androidIzinOzelMi(selected) || ("android.permission.POST_NOTIFICATIONS".equals(selected) && Build.VERSION.SDK_INT<33)) {
      Intent ayar=androidIzinAyarIntenti(selected);
      if (ayar==null) { androidIzinSonucunuGonder(selected,false); return; }
      androidOzelIzinAyariniAc(selected,ayar);
      return;
    }
    if (requested.length()==0) { androidIzinSonucunuGonder(selected,true); return; }
    if (!androidIzinRuntimeMi(requested)) { androidIzinSonucunuGonder(selected,false); return; }
    if ("android.permission.ACCESS_FINE_LOCATION".equals(requested) && Build.VERSION.SDK_INT>=31 &&
        !merkeziAndroidIzniVerildiMi("android.permission.ACCESS_COARSE_LOCATION")) {
      merkeziIzinIste(selected,"android.permission.ACCESS_COARSE_LOCATION",new PermissionResultHandler(){
        public void HandlePermissionResponse(String permission,boolean coarseGranted){
          if (!coarseGranted) { androidIzinSonucunuGonder(selected,false); return; }
          merkeziIzinIste(selected,"android.permission.ACCESS_FINE_LOCATION",new PermissionResultHandler(){
            public void HandlePermissionResponse(String finePermission,boolean fineGranted){
              androidIzinSonucunuGonder(selected,fineGranted && androidIzinVerildiMi(selected));
            }
          });
        }
      });
      return;
    }
    merkeziIzinIste(selected,requested,new PermissionResultHandler(){
      public void HandlePermissionResponse(String permission,boolean granted){
        boolean ok=granted && androidIzinVerildiMi(selected);
        if (!ok && Build.VERSION.SDK_INT>=34 &&
            ("android.permission.READ_MEDIA_IMAGES".equals(selected)||"android.permission.READ_MEDIA_VIDEO".equals(selected)))
          ok=merkeziAndroidIzniVerildiMi("android.permission.READ_MEDIA_VISUAL_USER_SELECTED");
        androidIzinSonucunuGonder(selected,ok);
      }
    });
  }

  @SimpleEvent(description="İstenen Android izni verildiğinde otomatik olarak çalışır.")
  public void PermissionGranted(String permissionName) {
    EventDispatcher.dispatchEvent(this,"PermissionGranted",permissionName);
  }

  @SimpleEvent(description="İstenen Android izni reddedildiğinde otomatik olarak çalışır.")
  public void PermissionDenied(String component,String functionName,String permissionName) {
    EventDispatcher.dispatchEvent(this,"PermissionDenied",component,functionName,permissionName);
  }

  private boolean bildirimIzniVarMi() {
    if (Build.VERSION.SDK_INT >= 33 &&
        context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
    if (Build.VERSION.SDK_INT >= 24) {
      NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      return nm!=null && nm.areNotificationsEnabled();
    }
    return true;
  }



  @SimpleFunction(description = "Sistem resim seçicisini açar; seçilen resimleri ortak depolamada Haydutlar Chat/Resimler altına kaydeder.")
  public void ResimSec() { resimSeciciAc(); }

  @SimpleFunction(description = "Ortak depolama klasörlerini hazırlar. Gerekli Android depolama iznini önceden İzin İste bloğundan vermiş olmanız gerekir; bu metot kendiliğinden izin istemez.")
  public void OrtakDepolamaKlasorleriniHazirla() {
    if (Build.VERSION.SDK_INT >= 29) {
      new Thread(new Runnable(){public void run(){try{haydutlarOrtakKlasorleriHazirla(context);ortakDepolamaSonucuBildir(true,"Ortak depolama klasorleri hazir.");}catch(Exception e){ortakDepolamaSonucuBildir(false,"Klasor olusturma hatasi: "+e.getMessage());}}}).start(); return;
    }
    if (Build.VERSION.SDK_INT < 23) {
      try { haydutlarEskiOrtakKlasorleriHazirla(context); ortakDepolamaSonucuBildir(true,"Ortak depolama klasorleri hazir."); }
      catch(Exception e){ortakDepolamaSonucuBildir(false,"Klasor olusturma hatasi: "+e.getMessage());} return;
    }
    if (!merkeziAndroidIzniVerildiMi("android.permission.WRITE_EXTERNAL_STORAGE")) {
      ortakDepolamaSonucuBildir(false,"Önce İzin İste bloğundan Ortak Depolama Yazma iznini seçin.");
      return;
    }
    new Thread(new Runnable(){public void run(){try{haydutlarEskiOrtakKlasorleriHazirla(context);ortakDepolamaSonucuBildir(true,"Ortak depolama klasorleri hazir.");}catch(Exception e){ortakDepolamaSonucuBildir(false,"Klasor olusturma hatasi: "+e.getMessage());}}}).start();
  }
  @SimpleEvent(description = "Ortak depolama izni ve klasör hazırlık sonucunu bildirir.")
  public void OrtakDepolamaSonucu(boolean basarili,String mesaj){EventDispatcher.dispatchEvent(this,"OrtakDepolamaSonucu",basarili,mesaj);}
  private void ortakDepolamaSonucuBildir(final boolean ok,final String mesaj){form.runOnUiThread(new Runnable(){public void run(){OrtakDepolamaSonucu(ok,mesaj);}});}

  private InetAddress gelenMedyaHedefiAdresi(URL hedef) throws Exception {
    if(hedef==null||!"https".equalsIgnoreCase(hedef.getProtocol())||
        (hedef.getPort()!=-1&&hedef.getPort()!=443)||hedef.getUserInfo()!=null)
      throw new IOException("Yalnizca kimlik bilgisi icermeyen HTTPS/443 hedeflerine izin verilir");
    String host=hedef.getHost();
    if(host==null||host.length()==0)throw new IOException("HTTPS hedef ana bilgisayari eksik");
    host=host.toLowerCase(Locale.ROOT);
    if("localhost".equals(host)||host.endsWith(".localhost")||host.endsWith(".local"))
      throw new IOException("Yerel ag hedefleri engellendi");
    InetAddress[] addresses=InetAddress.getAllByName(host);
    if(addresses==null||addresses.length==0)throw new IOException("HTTPS hedefi DNS ile cozumlenemedi");
    for(InetAddress address:addresses){
      if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isLinkLocalAddress()||
          address.isSiteLocalAddress()||address.isMulticastAddress())
        throw new IOException("Ozel veya yerel ag adresi engellendi");
      byte[] raw=address.getAddress();
      if(raw.length==4){
        int x=raw[0]&255,y=raw[1]&255;
        if(x==0||x==10||x==127||(x==100&&y>=64&&y<=127)||(x==169&&y==254)||
            (x==172&&y>=16&&y<=31)||(x==192&&(y==0||y==88||y==168))||
            (x==198&&(y==18||y==19||y==51))||(x==203&&y==0)||x>=224)
          throw new IOException("Genel olmayan veya ayrilmis IPv4 hedefi engellendi");
      }else if(raw.length==16){
        int x=raw[0]&255,y=raw[1]&255;
        boolean ula=(x&0xfe)==0xfc;
        boolean siteLocal=x==0xfe&&(y&0xc0)==0xc0;
        boolean mapped=true;for(int i=0;i<10;i++)if(raw[i]!=0)mapped=false;
        mapped=mapped&&(raw[10]&255)==255&&(raw[11]&255)==255;
        boolean globalUnicast=(x&0xe0)==0x20;
        boolean nat64=(raw[0]&255)==0&&(raw[1]&255)==0x64&&(raw[2]&255)==0xff&&(raw[3]&255)==0x9b;
        boolean sixToFour=x==0x20&&y==0x02;
        boolean teredo=x==0x20&&y==0x01&&(raw[2]&255)==0&&(raw[3]&255)==0;
        boolean documentation=x==0x20&&y==0x01&&(raw[2]&255)==0x0d&&(raw[3]&255)==0xb8;
        if(ula||siteLocal||mapped||!globalUnicast||nat64||sixToFour||teredo||documentation)
          throw new IOException("Genel olmayan, ceviri veya ayrilmis IPv6 hedefi engellendi");
      }
    }
    return addresses[0];
  }

  private HttpURLConnection guvenliHttpsBaglantisi(URL hedef,InetAddress sabitAdres)throws Exception{
    java.net.URLConnection raw=hedef.openConnection(java.net.Proxy.NO_PROXY);
    if(!(raw instanceof javax.net.ssl.HttpsURLConnection))throw new IOException("HTTPS baglantisi kurulamadı");
    javax.net.ssl.HttpsURLConnection https=(javax.net.ssl.HttpsURLConnection)raw;
    https.setSSLSocketFactory(new SabitliHttpsSocketFactory(
      (javax.net.ssl.SSLSocketFactory)javax.net.ssl.SSLSocketFactory.getDefault(),hedef.getHost(),sabitAdres));
    return https;
  }

  private static final class SabitliHttpsSocketFactory extends javax.net.ssl.SSLSocketFactory{
    private final javax.net.ssl.SSLSocketFactory delegate;
    private final String hostname;
    private final InetAddress address;
    SabitliHttpsSocketFactory(javax.net.ssl.SSLSocketFactory delegate,String hostname,InetAddress address){
      this.delegate=delegate;this.hostname=hostname;this.address=address;
    }
    public String[] getDefaultCipherSuites(){return delegate.getDefaultCipherSuites();}
    public String[] getSupportedCipherSuites(){return delegate.getSupportedCipherSuites();}
    private Socket pinned(int port,InetAddress local,int localPort)throws IOException{
      Socket socket=new Socket();
      if(local!=null)socket.bind(new InetSocketAddress(local,localPort));
      socket.connect(new InetSocketAddress(address,port),15000);socket.setSoTimeout(30000);return socket;
    }
    private Socket tls(Socket socket,int port,boolean autoClose)throws IOException{
      if(socket==null||socket.isClosed()||!socket.isConnected()||
          socket.getInetAddress()==null||!address.equals(socket.getInetAddress())){
        if(socket!=null)try{socket.close();}catch(IOException ignored){}
        throw new IOException("HTTPS soketi DNS ile sabitlenen IP adresine bagli degil");
      }
      javax.net.ssl.SSLSocket ssl=(javax.net.ssl.SSLSocket)delegate.createSocket(socket,hostname,port,autoClose);
      // setEndpointIdentificationAlgorithm API 24+; on API 21-23 HttpsURLConnection
      // applies its default HostnameVerifier after the TLS handshake.
      if(Build.VERSION.SDK_INT>=24){
        javax.net.ssl.SSLParameters parameters=ssl.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        ssl.setSSLParameters(parameters);
      }
      return ssl;
    }
    @Override public Socket createSocket()throws IOException{throw new IOException("DNS sabitleme disi soket acilmasi engellendi");}
    @Override public Socket createSocket(String host,int port)throws IOException{return tls(pinned(port,null,0),port,true);}
    @Override public Socket createSocket(String host,int port,InetAddress local,int localPort)throws IOException{return tls(pinned(port,local,localPort),port,true);}
    @Override public Socket createSocket(InetAddress host,int port)throws IOException{return tls(pinned(port,null,0),port,true);}
    @Override public Socket createSocket(InetAddress host,int port,InetAddress local,int localPort)throws IOException{return tls(pinned(port,local,localPort),port,true);}
    @Override public Socket createSocket(Socket socket,String host,int port,boolean autoClose)throws IOException{return tls(socket,port,autoClose);}
  }

  private boolean gelenMedyaHedefiGuvenli(URL hedef){
    try{gelenMedyaHedefiAdresi(hedef);return true;}catch(Exception e){return false;}
  }

  @SimpleFunction(description = "Gelen medya URI veya HTTPS adresini alınan altındaki belirtilen medya klasörüne kaydeder. Mesaj alma akışı bu bloğu çağırmalıdır.")
  public void GelenMedyayiKaydet(final String kaynakUriVeyaUrl,final String dosyaAdi,final String medyaTuru){
    if(kaynakUriVeyaUrl==null||kaynakUriVeyaUrl.trim().length()==0){GelenMedyaKaydedildi(false,"Kaynak URI veya HTTPS adresi gerekli.","");return;}
    if(!("Resimler".equals(medyaTuru)||"Videolar".equals(medyaTuru)||"Sesler".equals(medyaTuru)||"Müzikler".equals(medyaTuru)||"Dosyalar".equals(medyaTuru))){GelenMedyaKaydedildi(false,"Gecersiz medya turu.","");return;}
    if(Build.VERSION.SDK_INT>=23&&Build.VERSION.SDK_INT<29&&
        !merkeziAndroidIzniVerildiMi("android.permission.WRITE_EXTERNAL_STORAGE")){
      GelenMedyaKaydedildi(false,"Önce İzin İste bloğundan Ortak Depolama Yazma iznini seçin.","");
      return;
    }
    if(!gelenMedyaSemaforu.tryAcquire()){
      GelenMedyaKaydedildi(false,"Ayni anda en fazla 3 gelen medya kaydi yapilabilir.","");return;
    }
    try{
    new Thread(new Runnable(){public void run(){
      InputStream in=null;HttpURLConnection conn=null;Uri hedefUri=null;File hedefFile=null;
      try{
        String kaynak=kaynakUriVeyaUrl.trim(),ad=dosyaAdi==null||dosyaAdi.trim().length()==0?"gelen_"+System.currentTimeMillis():dosyaAdi.trim();
        ad=ad.replace('/','_').replace('\\','_');
        String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(ad));
        if(mime==null)mime="application/octet-stream";
        Uri kaynakUri=Uri.parse(kaynak);
        String kaynakSemasi=kaynakUri.getScheme();
        if("https".equalsIgnoreCase(kaynakSemasi)){
          URL hedef=new URL(kaynak);int kod=-1;
          for(int yon=0;yon<=5;yon++){
            InetAddress sabitAdres=gelenMedyaHedefiAdresi(hedef);
            conn=guvenliHttpsBaglantisi(hedef,sabitAdres);conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(30000);
            kod=conn.getResponseCode();
            if(kod>=300&&kod<400){String location=conn.getHeaderField("Location");conn.disconnect();conn=null;if(location==null)throw new IOException("Yonlendirme adresi eksik");hedef=new URL(hedef,location);continue;}
            if(kod<200||kod>=300)throw new IOException("Indirme HTTP kodu: "+kod);
            String cevapMime=conn.getContentType();if(cevapMime!=null&&cevapMime.length()>0)mime=cevapMime.split(";")[0].trim();
            in=conn.getInputStream();break;
          }
          if(in==null)throw new IOException("HTTPS yonlendirme siniri asildi veya akis acilamadi");
        }else if("content".equalsIgnoreCase(kaynakSemasi)||"file".equalsIgnoreCase(kaynakSemasi)){
          in=context.getContentResolver().openInputStream(kaynakUri);
          if(in==null)throw new IOException("Gelen medya kaynagi okunamadi");
          String mt=context.getContentResolver().getType(kaynakUri);if(mt!=null)mime=mt;
        }else{
          throw new IOException("Kaynak yalnizca HTTPS, content:// veya file:// URI olabilir");
        }
        String path=gelenAkisiOrtakDepolamayaYaz(in,ad,mime,medyaTuru);
        final String sonPath=path;
        GelenMedyaKaydedildi(true,"Gelen medya Alinan klasorune kaydedildi.",sonPath);
      }catch(final Exception e){GelenMedyaKaydedildi(false,"Gelen medya kaydedilemedi: "+e.getMessage(),"");}
      finally{
        if(in!=null)try{in.close();}catch(Exception ignored){}
        if(conn!=null)conn.disconnect();
        gelenMedyaSemaforu.release();
      }
    }}).start();
    }catch(Exception baslatmaHatasi){
      gelenMedyaSemaforu.release();
      GelenMedyaKaydedildi(false,"Gelen medya islemi baslatilamadi: "+baslatmaHatasi.getMessage(),"");
    }
  }
  private String gelenAkisiOrtakDepolamayaYaz(InputStream in,String ad,String mime,String tur)throws Exception{
    Uri uri=null;File file=null;OutputStream out=null;
    try{
      if(Build.VERSION.SDK_INT>=29){
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,ad);v.put(MediaStore.MediaColumns.MIME_TYPE,mime);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Haydutlar Chat/Alınan/"+tur+"/");v.put(MediaStore.MediaColumns.IS_PENDING,1);
        uri=context.getContentResolver().insert(MediaStore.Files.getContentUri("external"),v);
        if(uri==null)throw new IOException("Alinan ortak klasorunde dosya olusturulamadi");
        out=context.getContentResolver().openOutputStream(uri,"w");
      }else{
        File dir=new File(new File(Environment.getExternalStorageDirectory(),"Haydutlar Chat"),"Alınan/"+tur);
        if(!dir.exists()&&!dir.mkdirs())throw new IOException("Alinan klasoru olusturulamadi");
        file=new File(dir,ad);int n=1;while(file.exists())file=new File(dir,(n++)+"_"+ad);
        out=new FileOutputStream(file);
      }
      if(out==null)throw new IOException("Gelen medya hedefi yazmaya acilamadi");
      long kopyalanan=kopyalaSinirli(in,out,100L*1024L*1024L);
      if(kopyalanan<=0)throw new IOException("Bos gelen medya dosyasi kaydedilemez");
      out.flush();
      if(out instanceof FileOutputStream)((FileOutputStream)out).getFD().sync();
      out.close();out=null;
      if(uri!=null){
        ContentValues done=new ContentValues();done.put(MediaStore.MediaColumns.IS_PENDING,0);
        int guncellenen=context.getContentResolver().update(uri,done,null,null);
        if(guncellenen!=1)throw new IOException("Medya ortak depolamada yayımlanamadı");
        Cursor verify=null;
        try{
          verify=context.getContentResolver().query(uri,new String[]{MediaStore.MediaColumns.SIZE},null,null,null);
          if(verify!=null&&verify.moveToFirst()){
            int ix=verify.getColumnIndex(MediaStore.MediaColumns.SIZE);
            if(ix>=0&&!verify.isNull(ix)&&verify.getLong(ix)!=kopyalanan)
              throw new IOException("Gelen medya kopyasi boyut dogrulamasindan gecemedi");
          }
        }finally{if(verify!=null)verify.close();}
      }
      if(file!=null){
        if(file.length()!=kopyalanan)throw new IOException("Gelen medya kopyasi boyut dogrulamasindan gecemedi");
        android.media.MediaScannerConnection.scanFile(context,new String[]{file.getAbsolutePath()},new String[]{mime},null);
      }
      return uri!=null?uri.toString():file.getAbsolutePath();
    }catch(Exception e){if(uri!=null)try{context.getContentResolver().delete(uri,null,null);}catch(Exception ignored){}if(file!=null&&file.exists())file.delete();throw e;}
    finally{if(out!=null)try{out.close();}catch(Exception ignored){}}
  }
  @SimpleEvent(description = "Gelen medya kaydetme işleminin sonucunu ve kayıt konumunu bildirir.")
  public void GelenMedyaKaydedildi(final boolean basarili,final String mesaj,final String kayitKonumu){
    form.runOnUiThread(new Runnable(){public void run(){
      EventDispatcher.dispatchEvent(HaydutlarChat.this,"GelenMedyaKaydedildi",basarili,mesaj,kayitKonumu);
    }});
  }
  private boolean geciciMedyaDepolamaIzniHazirla(final String tur){
    if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()&&!Environment.isExternalStorageLegacy()){
      IslemSonucu(tur+"Sec",false,"Önce İzin İste bloğundan Tüm Dosyalara Erişim seçeneğini verin.");
      return false;
    }
    if(Build.VERSION.SDK_INT==29&&(context.getApplicationInfo().targetSdkVersion>29||!Environment.isExternalStorageLegacy())){
      IslemSonucu(tur+"Sec",false,"Android 10 ortak klasör erişimi için Target SDK 29 veya altı ve legacy depolama gerekir.");
      return false;
    }
    if(Build.VERSION.SDK_INT>=23&&Build.VERSION.SDK_INT<=29&&!merkeziAndroidIzniVerildiMi("android.permission.WRITE_EXTERNAL_STORAGE")){
      IslemSonucu(tur+"Sec",false,"Önce İzin İste bloğundan Ortak Depolama Yazma iznini seçin.");
      return false;
    }
    return true;
  }

  @SimpleFunction(description = "Sistem dosya seçicisini açar. Seçilen öğe bir kez yerel geçici klasöre kopyalanır; DosyaSecildi olayındaki iki konum alanı da ResimSecildi ile aynı biçimde ham mutlak dosya yolunu gösterir.")
  public void DosyaSec(){
    if(medyaSecimiDevamEdiyor||resimSecimiDevamEdiyor){IslemSonucu("DosyaSec",false,"Başka bir dosya, medya veya resim seçimi devam ediyor.");return;}
    if(!geciciMedyaDepolamaIzniHazirla("Dosya"))return;
    try{
      if(dosyaSecimIstekKodu==0)dosyaSecimIstekKodu=form.registerForActivityResult(this);
      Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
      dosyaSecimiDevamEdiyor=true;medyaSecimiDevamEdiyor=true;form.startActivityForResult(i,dosyaSecimIstekKodu);
    }catch(Exception e){dosyaSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
      android.util.Log.e("HaydutlarChat","DosyaSec secici acilamadi",e);
      IslemSonucu("DosyaSec",false,"DosyaSec açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));
    }
  }
  private void dosyaSecimSonucunuIsle(final Intent veri){ seciliMedyaSonucunuIsle(veri,"Dosya"); }

  @SimpleFunction(description = "Sistem ses seçicisini açar. Seçilen öğe bir kez yerel geçici klasöre kopyalanır; SesSecildi olayındaki iki konum alanı da ResimSecildi ile aynı biçimde ham mutlak dosya yolunu gösterir.")
  public void SesSec(){
    if(medyaSecimiDevamEdiyor||resimSecimiDevamEdiyor){IslemSonucu("SesSec",false,"Başka bir dosya, medya veya resim seçimi devam ediyor.");return;}
    if(!geciciMedyaDepolamaIzniHazirla("Ses"))return;
    try{
      if(sesSecimIstekKodu==0)sesSecimIstekKodu=form.registerForActivityResult(this);
      Intent i=new Intent(Intent.ACTION_PICK);i.setDataAndType(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,"audio/*");
      if(i.resolveActivity(context.getPackageManager())==null){i=new Intent(Intent.ACTION_GET_CONTENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("audio/*");}
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      sesSecimiDevamEdiyor=true;medyaSecimiDevamEdiyor=true;form.startActivityForResult(i,sesSecimIstekKodu);
    }catch(Exception e){sesSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
      android.util.Log.e("HaydutlarChat","SesSec secici acilamadi",e);
      IslemSonucu("SesSec",false,"SesSec açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));
    }
  }
  private void sesSecimSonucunuIsle(final Intent veri){ seciliMedyaSonucunuIsle(veri,"Ses"); }

  @SimpleFunction(description = "Sistem müzik seçicisini açar. Seçilen öğenin adı, kayıt konumu, kaynak URI ve MIME türü MuzikSecildi olayında verilir.")
  public void MuzikSec(){
    if(medyaSecimiDevamEdiyor||resimSecimiDevamEdiyor){IslemSonucu("MuzikSec",false,"Başka bir dosya, medya veya resim seçimi devam ediyor.");return;}
    if(!geciciMedyaDepolamaIzniHazirla("Muzik"))return;
    try{
      if(muzikSecimIstekKodu==0)muzikSecimIstekKodu=form.registerForActivityResult(this);
      Intent i=new Intent(Intent.ACTION_PICK);i.setDataAndType(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,"audio/*");
      if(i.resolveActivity(context.getPackageManager())==null){i=new Intent(Intent.ACTION_GET_CONTENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("audio/*");}
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      muzikSecimiDevamEdiyor=true;medyaSecimiDevamEdiyor=true;form.startActivityForResult(i,muzikSecimIstekKodu);
    }catch(Exception e){muzikSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
      android.util.Log.e("HaydutlarChat","MuzikSec secici acilamadi",e);
      IslemSonucu("MuzikSec",false,"MuzikSec açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));
    }
  }
  private boolean muzikDosyaFormatiDestekleniyor(Uri kaynak){
    String ad=secilenMedyaAdiniGetir(kaynak);
    String mime=secilenMedyaMimeTurunuGetir(kaynak,ad).toLowerCase(Locale.ROOT);
    String[] izinliMime={"audio/mpeg","audio/mp4","audio/x-m4a","audio/aac","audio/flac","audio/ogg","audio/opus",
        "audio/wav","audio/x-wav","audio/x-ms-wma","audio/aiff","audio/x-aiff","audio/midi","audio/x-midi","audio/alac"};
    for(String tur:izinliMime)if(tur.equals(mime))return true;
    String uzanti=android.webkit.MimeTypeMap.getFileExtensionFromUrl(ad);
    if(uzanti==null||uzanti.length()==0)return false;
    uzanti=uzanti.toLowerCase(Locale.ROOT);
    String[] izinliUzantilar={"mp3","m4a","m4b","aac","flac","ogg","oga","opus","wav","wma","aiff","aif","alac","ape","mid","midi","mka"};
    for(String ext:izinliUzantilar)if(ext.equals(uzanti))return true;
    return false;
  }
  private void muzikSecimSonucunuIsle(final Intent veri){ seciliMedyaSonucunuIsle(veri,"Muzik"); }

  @SimpleFunction(description = "Sistem video seçicisini açar. Seçilen öğe bir kez yerel geçici klasöre kopyalanır; VideoSecildi olayındaki iki konum alanı da ResimSecildi ile aynı biçimde ham mutlak dosya yolunu gösterir.")
  public void VideoSec(){
    if(medyaSecimiDevamEdiyor||resimSecimiDevamEdiyor){IslemSonucu("VideoSec",false,"Başka bir dosya, medya veya resim seçimi devam ediyor.");return;}
    if(!geciciMedyaDepolamaIzniHazirla("Video"))return;
    try{
      if(videoSecimIstekKodu==0)videoSecimIstekKodu=form.registerForActivityResult(this);
      Intent i;
      if(Build.VERSION.SDK_INT>=33){i=new Intent(MediaStore.ACTION_PICK_IMAGES);i.setType("video/*");}
      else{
        i=new Intent(Intent.ACTION_PICK);i.setDataAndType(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,"video/*");
        if(i.resolveActivity(context.getPackageManager())==null){i=new Intent(Intent.ACTION_GET_CONTENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("video/*");}
      }
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      videoSecimiDevamEdiyor=true;medyaSecimiDevamEdiyor=true;form.startActivityForResult(i,videoSecimIstekKodu);
    }catch(Exception e){videoSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
      android.util.Log.e("HaydutlarChat","VideoSec secici acilamadi",e);
      IslemSonucu("VideoSec",false,"VideoSec açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));
    }
  }
  private void videoSecimSonucunuIsle(final Intent veri){ seciliMedyaSonucunuIsle(veri,"Video"); }
  private ArrayList<Uri> secimUriListesiniGetir(Intent veri){
    ArrayList<Uri> secimler=new ArrayList<Uri>();
    if(veri==null)return secimler;
    try{
      android.content.ClipData clip=veri.getClipData();
      if(clip!=null){
        for(int i=0;i<clip.getItemCount();i++){
          Uri u=clip.getItemAt(i).getUri();
          if(u!=null&&!secimler.contains(u))secimler.add(u);
        }
      }
    }catch(Exception e){android.util.Log.w("HaydutlarChat","ClipData URI listesi okunamadi",e);}
    try{
      Uri data=veri.getData();
      if(data!=null&&!secimler.contains(data))secimler.add(data);
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Secim data URI okunamadi",e);}
    try{
      android.os.Parcelable stream=veri.getParcelableExtra(Intent.EXTRA_STREAM);
      if(stream instanceof Uri&&!secimler.contains((Uri)stream))secimler.add((Uri)stream);
    }catch(Exception e){android.util.Log.w("HaydutlarChat","EXTRA_STREAM URI okunamadi",e);}
    try{
      ArrayList<Uri> streams=veri.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
      if(streams!=null)for(Uri u:streams)if(u!=null&&!secimler.contains(u))secimler.add(u);
    }catch(Exception e){android.util.Log.w("HaydutlarChat","EXTRA_STREAM URI listesi okunamadi",e);}
    return secimler;
  }

  private static final class SeciliMedyaBilgisi{
    final String dosyaAdi,dosyaYolu,kaynakUri,mimeTuru,boyutMetni,tarihSaat,tarihKaynagi;final long boyutBayt;
    SeciliMedyaBilgisi(String ad,String yol,String uri,String mime,long boyut,String yazi,String tarih,String kaynak){
      dosyaAdi=ad;dosyaYolu=yol;kaynakUri=uri;mimeTuru=mime;boyutBayt=boyut;boyutMetni=yazi;tarihSaat=tarih;tarihKaynagi=kaynak;
    }
  }
  // ResimSecildi ile ayni adres standardi: olaylara URL semasi olmadan ham mutlak dosya yolu verilir.
  // Kopyalama, klasor ve katalog davranisi degismez; yalnizca disariya verilen yol bicimi normalize edilir.
  private String geciciMedyaYerelYolunuGetir(String dosyaYolu,long beklenenBoyut)throws IOException{
    if(dosyaYolu==null||dosyaYolu.trim().length()==0)throw new IOException("Geçici medya dosya yolu boş.");
    File dosya=new File(dosyaYolu);
    dosya=new File(dosya.getCanonicalPath());
    if(!dosya.isAbsolute()||!dosya.isFile()||!dosya.canRead()||dosya.length()<=0L)
      throw new IOException("Geçici medya kopyası mevcut, okunabilir ve boş olmayan bir dosya değil.");
    if(beklenenBoyut>=0L&&dosya.length()!=beklenenBoyut)
      throw new IOException("Geçici medya kopyasının boyutu kayıt kataloğuyla eşleşmiyor.");
    FileInputStream kontrol=null;
    try{kontrol=new FileInputStream(dosya);if(kontrol.read()<0)throw new IOException("Geçici medya kopyası okunamıyor veya boş.");}
    finally{if(kontrol!=null)try{kontrol.close();}catch(Exception ignored){}}
    return dosya.getAbsolutePath();
  }

  private void seciliMedyaSonucunuIsle(final Intent veri,final String tur){
    final String islem=tur+"Sec";final ArrayList<Uri> secimler=secimUriListesiniGetir(veri);
    if(secimler.isEmpty()){seciliMedyaSecimDurumunuSifirla();IslemSonucu(islem,false,"Android seçilen öğe için kullanılabilir URI döndürmedi.");return;}
    final int flags=veri==null?0:veri.getFlags();
    final int izin=flags&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    for(Uri u:secimler)if(u!=null&&"content".equalsIgnoreCase(u.getScheme())&&(flags&Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)!=0){
      try{context.getContentResolver().takePersistableUriPermission(u,izin&Intent.FLAG_GRANT_READ_URI_PERMISSION);}
      catch(Exception e){android.util.Log.d("HaydutlarChat","Kalıcı URI izni alınamadı; geçerli seçim izni kullanılacak: "+u,e);}
    }
    new Thread(new Runnable(){public void run(){
      final ArrayList<SeciliMedyaBilgisi> bilgiler=new ArrayList<SeciliMedyaBilgisi>();
      final ArrayList<String> olusturulanIslemIdleri=new ArrayList<String>();
      try{
        for(Uri u:secimler){if(u==null)continue;
          if("Muzik".equals(tur)&&!muzikDosyaFormatiDestekleniyor(u))throw new IOException("Seçilen dosya desteklenen bir müzik biçimi değil.");
          SeciliMedyaBilgisi kaynakBilgisi=secilenMedyaBilgisiniGetir(u);
          JSONObject geciciKayit=GeciciMedyaDeposu.secilenMedyayiKopyala(context,u,tur,kaynakBilgisi.dosyaAdi,kaynakBilgisi.mimeTuru,kaynakBilgisi.kaynakUri);
          String geciciYol=geciciKayit.getString("filePath");String islemID=geciciKayit.getString("id");long gercekBoyut=geciciKayit.getLong("sizeBytes");olusturulanIslemIdleri.add(islemID);
          String geciciYerelYol=geciciMedyaYerelYolunuGetir(geciciYol,gercekBoyut);
          // Video olayinda ucuncu parametre de orijinal kaynagi degil, ayni gecici kopyanin file:// URI'sini verir.
          // Orijinal content:// URI yalnizca dahili gecici medya katalogunda saklanir.
          String olayKaynakAdresi="Video".equals(tur)?Uri.fromFile(new File(geciciYerelYol)).toString():geciciYerelYol;
          bilgiler.add(new SeciliMedyaBilgisi(kaynakBilgisi.dosyaAdi,geciciYerelYol,olayKaynakAdresi,kaynakBilgisi.mimeTuru,gercekBoyut,agBaytMetniniBicimlendir(gercekBoyut),kaynakBilgisi.tarihSaat,kaynakBilgisi.tarihKaynagi));
        }
        if(bilgiler.isEmpty())throw new IOException("Seçilen öğelerden okunabilir URI alınamadı.");
        form.runOnUiThread(new Runnable(){public void run(){try{
          for(SeciliMedyaBilgisi x:bilgiler){
            if("Dosya".equals(tur))DosyaSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru);
            else if("Ses".equals(tur))SesSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru);
            else if("Muzik".equals(tur))MuzikSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru);
            else if("Video".equals(tur))VideoSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru);
            secilenMedyaDetaylariniGonder(tur,null,x);
          }
          IslemSonucu(islem,true,bilgiler.size()+" öğe geçici medya klasörüne birer kez kopyalandı ve kayıtları oluşturuldu.");
        }finally{seciliMedyaSecimDurumunuSifirla();}}});
      }catch(final Exception e){GeciciMedyaDeposu.secimKopyalariniGeriAl(context,olusturulanIslemIdleri);android.util.Log.e("HaydutlarChat",islem+" metadata/kopyalama hatası",e);
        form.runOnUiThread(new Runnable(){public void run(){IslemSonucu(islem,false,"Seçilen öğenin kaynak bilgileri okunamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));seciliMedyaSecimDurumunuSifirla();}});
      }
    }}).start();
  }
  private void seciliMedyaSecimDurumunuSifirla(){dosyaSecimiDevamEdiyor=false;sesSecimiDevamEdiyor=false;muzikSecimiDevamEdiyor=false;videoSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;}
  private SeciliMedyaBilgisi secilenMedyaBilgisiniGetir(Uri kaynak)throws Exception{
    if(kaynak==null)throw new IOException("Kaynak URI boş");
    String ad=secilenMedyaAdiniGetir(kaynak),mime=secilenMedyaMimeTurunuGetir(kaynak,ad);
    String yol=secilenMedyaGercekDosyaYolunuGetir(kaynak);long boyut=secilenMedyaBoyutunuGetir(kaynak);
    String boyutYazi=boyut>0?agBaytMetniniBicimlendir(boyut):"Bilinmiyor";
    long tarih=secilenMedyaTarihiniGetir(kaynak);
    String tarihYazi=tarih>0?new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss",Locale.ROOT).format(new Date(tarih)):"";
    String tarihKaynak=tarih>0?"Kaynak sağlayıcı/dosya metadata bilgisi":"Kaynak tarih bilgisi sağlayıcı tarafından sunulmadı";
    return new SeciliMedyaBilgisi(ad,yol,kaynak.toString(),mime,boyut,boyutYazi,tarihYazi,tarihKaynak);
  }
  private String secilenMedyaGercekDosyaYolunuGetir(Uri kaynak){
    if(kaynak==null)return "";
    if("file".equalsIgnoreCase(kaynak.getScheme()))try{File f=new File(kaynak.getPath());if(f.isFile())return f.getCanonicalPath();}catch(Exception ignored){}
    if(Build.VERSION.SDK_INT<29&&"content".equalsIgnoreCase(kaynak.getScheme())){
      Cursor c=null;try{c=context.getContentResolver().query(kaynak,new String[]{MediaStore.MediaColumns.DATA},null,null,null);
        if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(MediaStore.MediaColumns.DATA);if(ix>=0&&!c.isNull(ix)){String p=c.getString(ix);if(p!=null&&p.length()>0){File f=new File(p);if(f.isFile()&&f.canRead())return f.getCanonicalPath();}}}
      }catch(Exception e){android.util.Log.d("HaydutlarChat","Gerçek fiziksel yol sağlayıcıdan alınamadı; URI korunuyor.",e);}
      finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    }return "";
  }
  private long secilenMedyaBoyutunuGetir(Uri kaynak){
    Cursor c=null;try{c=context.getContentResolver().query(kaynak,new String[]{OpenableColumns.SIZE},null,null,null);
      if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.SIZE);if(ix>=0&&!c.isNull(ix)){long n=c.getLong(ix);if(n>0)return n;}}
    }catch(Exception e){android.util.Log.d("HaydutlarChat","OpenableColumns.SIZE alınamadı.",e);}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    android.content.res.AssetFileDescriptor afd=null;try{afd=context.getContentResolver().openAssetFileDescriptor(kaynak,"r");if(afd!=null&&afd.getLength()>=0)return afd.getLength();}
    catch(Exception e){android.util.Log.d("HaydutlarChat","AssetFileDescriptor boyutu alınamadı.",e);}
    finally{if(afd!=null)try{afd.close();}catch(Exception ignored){}}
    InputStream in=null;try{in=context.getContentResolver().openInputStream(kaynak);if(in==null)return 0L;
      byte[] buffer=new byte[65536];long toplam=0L;int n;while((n=in.read(buffer))!=-1){if(n>0){if(Long.MAX_VALUE-toplam<n)return 0L;toplam+=n;}}return toplam;
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Kaynak akışından boyut sayımı yapılamadı.",e);return 0L;}
    finally{if(in!=null)try{in.close();}catch(Exception ignored){}}
  }
  
  private String secilenMedyaImzasindanMimeTurunuGetir(Uri kaynak){
    if(kaynak==null)return null;InputStream in=null;
    try{in=context.getContentResolver().openInputStream(kaynak);if(in==null)return null;
      byte[] h=new byte[32];int n=0,r;while(n<h.length&&(r=in.read(h,n,h.length-n))>0)n+=r;
      if(n>=3&&(h[0]&255)==0xff&&(h[1]&255)==0xd8&&(h[2]&255)==0xff)return "image/jpeg";
      if(n>=8&&(h[0]&255)==0x89&&h[1]=='P'&&h[2]=='N'&&h[3]=='G'&&h[4]==13&&h[5]==10&&h[6]==26&&h[7]==10)return "image/png";
      if(n>=6&&h[0]=='G'&&h[1]=='I'&&h[2]=='F'&&h[3]=='8'&&(h[4]=='7'||h[4]=='9')&&h[5]=='a')return "image/gif";
      if(n>=12&&h[0]=='R'&&h[1]=='I'&&h[2]=='F'&&h[3]=='F'&&h[8]=='W'&&h[9]=='E'&&h[10]=='B'&&h[11]=='P')return "image/webp";
      if(n>=2&&h[0]=='B'&&h[1]=='M')return "image/bmp";
      if(n>=4&&h[0]=='I'&&h[1]=='I'&&h[2]==42&&h[3]==0)return "image/tiff";
      if(n>=4&&h[0]=='M'&&h[1]=='M'&&h[2]==0&&h[3]==42)return "image/tiff";
      if(n>=5&&h[0]=='%'&&h[1]=='P'&&h[2]=='D'&&h[3]=='F'&&h[4]=='-')return "application/pdf";
      if(n>=4&&h[0]=='P'&&h[1]=='K'&&((h[2]==3&&h[3]==4)||(h[2]==5&&h[3]==6)||(h[2]==7&&h[3]==8)))return "application/zip";
      if(n>=2&&(h[0]&255)==0x1f&&(h[1]&255)==0x8b)return "application/gzip";
      if(n>=7&&h[0]=='R'&&h[1]=='a'&&h[2]=='r'&&h[3]=='!'&&h[4]==0x1a&&h[5]==0x07)return "application/vnd.rar";
      if(n>=6&&h[0]=='7'&&h[1]=='z'&&(h[2]&255)==0xbc&&(h[3]&255)==0xaf&&h[4]==0x27&&h[5]==0x1c)return "application/x-7z-compressed";
      if(n>=4&&h[0]=='I'&&h[1]=='D'&&h[2]=='3')return "audio/mpeg";
      if(n>=2&&(h[0]&255)==255&&((h[1]&0xE0)==0xE0))return "audio/mpeg";
      if(n>=4&&h[0]=='f'&&h[1]=='L'&&h[2]=='a'&&h[3]=='C')return "audio/flac";
      if(n>=4&&h[0]=='O'&&h[1]=='g'&&h[2]=='g'&&h[3]=='S')return "audio/ogg";
      if(n>=4&&h[0]=='M'&&h[1]=='T'&&h[2]=='h'&&h[3]=='d')return "audio/midi";
      if(n>=4&&(h[0]&255)==0x1A&&(h[1]&255)==0x45&&(h[2]&255)==0xDF&&(h[3]&255)==0xA3)return "video/x-matroska";
      if(n>=12&&h[0]=='R'&&h[1]=='I'&&h[2]=='F'&&h[3]=='F'){
        if(h[8]=='W'&&h[9]=='A'&&h[10]=='V'&&h[11]=='E')return "audio/wav";
        if(h[8]=='A'&&h[9]=='V'&&h[10]=='I'&&h[11]==' ')return "video/x-msvideo";
      }
      if(n>=12&&h[4]=='f'&&h[5]=='t'&&h[6]=='y'&&h[7]=='p'){
        String brand=new String(h,8,4,"US-ASCII").trim().toLowerCase(Locale.ROOT);
        if(brand.startsWith("m4a")||brand.startsWith("m4b"))return "audio/mp4";
        if(brand.startsWith("avif")||brand.startsWith("avis"))return "image/avif";
        if(brand.startsWith("heic")||brand.startsWith("heix")||brand.startsWith("hevc")||brand.startsWith("hevx"))return "image/heic";
        if(brand.startsWith("heif")||brand.startsWith("mif1")||brand.startsWith("msf1"))return "image/heif";
        return "video/mp4";
      }
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Kaynak dosya imzası okunamadı.",e);}
    finally{if(in!=null)try{in.close();}catch(Exception ignored){}}
    return null;
  }
  private String secilenMedyaUzantisiniGetir(String mime){
    if(mime==null)return "";String m=mime.toLowerCase(Locale.ROOT);
    String ext=android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(m);
    if(ext!=null&&ext.length()>0)return ext.toLowerCase(Locale.ROOT);
    if("video/x-matroska".equals(m))return "mkv";if("video/x-msvideo".equals(m))return "avi";
    if("video/quicktime".equals(m))return "mov";if("video/x-ms-wmv".equals(m))return "wmv";
    if("audio/mpeg".equals(m))return "mp3";if("audio/flac".equals(m))return "flac";
    if("audio/ogg".equals(m))return "ogg";if("audio/opus".equals(m))return "opus";
    if("audio/wav".equals(m)||"audio/x-wav".equals(m))return "wav";
    if("audio/midi".equals(m)||"audio/x-midi".equals(m))return "mid";
    if("image/jpeg".equals(m))return "jpg";if("image/heic".equals(m))return "heic";
    if("image/heif".equals(m))return "heif";if("image/avif".equals(m))return "avif";
    if("image/webp".equals(m))return "webp";if("image/png".equals(m))return "png";
    if("image/gif".equals(m))return "gif";if("application/pdf".equals(m))return "pdf";
    if("application/zip".equals(m))return "zip";if("application/gzip".equals(m))return "gz";
    if("application/vnd.rar".equals(m))return "rar";if("application/x-7z-compressed".equals(m))return "7z";
    return "";
  }
  private String secilenMedyaMimeTurunuGetir(Uri kaynak,String ad){
    String imza=secilenMedyaImzasindanMimeTurunuGetir(kaynak);
    if(imza!=null)return imza.toLowerCase(Locale.ROOT);
    String mime=null;try{mime=context.getContentResolver().getType(kaynak);}catch(Exception e){android.util.Log.w("HaydutlarChat","Kaynak MIME sorgulanamadı.",e);}
    if(mime==null||mime.trim().length()==0||"application/octet-stream".equalsIgnoreCase(mime)||mime.endsWith("/*")){
      String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(ad);
      if(ext!=null&&ext.length()>0)mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.ROOT));
    }
    return mime==null||mime.trim().length()==0?"application/octet-stream":mime.toLowerCase(Locale.ROOT);
  }
   private String secilenMedyaAdiniGetir(Uri kaynak){
    String ad="";Cursor c=null;
    try{c=context.getContentResolver().query(kaynak,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null);
      if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(ix>=0&&!c.isNull(ix))ad=c.getString(ix);}
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Kaynak dosya adı sorgulanamadı.",e);}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    if(ad==null||ad.trim().length()==0){
      if("file".equalsIgnoreCase(kaynak.getScheme()))try{ad=new File(kaynak.getPath()).getName();}catch(Exception ignored){}
      else try{
        String son=Uri.decode(kaynak.getLastPathSegment());
        if(son!=null&&son.length()>0&&!son.matches("[0-9]{1,20}")&&son.length()<180&&son.indexOf('/')<0&&son.indexOf('\\')<0)ad=son;
      }catch(Exception ignored){}
    }
    if(ad==null||ad.trim().length()==0)ad="secilen_dosya";
    String mime=secilenMedyaImzasindanMimeTurunuGetir(kaynak);
    if(mime==null)try{mime=context.getContentResolver().getType(kaynak);}catch(Exception ignored){}
    if(ad.lastIndexOf('.')<=0){String ext=secilenMedyaUzantisiniGetir(mime);if(ext.length()>0)ad=ad+"."+ext;}
    return ad;
  }
   
   private long secilenMedyaTarihiniGetir(Uri kaynak){
    if(kaynak==null)return 0L;
    if("file".equalsIgnoreCase(kaynak.getScheme()))try{File f=new File(kaynak.getPath());if(f.isFile()&&f.lastModified()>0L)return f.lastModified();}catch(Exception ignored){}
    String[] kolonlar={DocumentsContract.Document.COLUMN_LAST_MODIFIED,MediaStore.MediaColumns.DATE_MODIFIED,MediaStore.MediaColumns.DATE_ADDED,MediaStore.Images.ImageColumns.DATE_TAKEN};
    for(String kolon:kolonlar){Cursor c=null;try{c=context.getContentResolver().query(kaynak,new String[]{kolon},null,null,null);
      if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(kolon);if(ix>=0&&!c.isNull(ix)){long v=c.getLong(ix);if(v>0)return MediaStore.Images.ImageColumns.DATE_TAKEN.equals(kolon)?v:(v<100000000000L?v*1000L:v);}}
    }catch(Exception e){android.util.Log.d("HaydutlarChat","Kaynak tarih kolonu kullanılamadı: "+kolon,e);}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}}return 0L;
  }
   private void secilenMedyaDetaylariniGonder(String tur,Uri kaynak,SeciliMedyaBilgisi bilgi){
    if(bilgi!=null)MedyaSecimDetaylari(tur,bilgi.dosyaYolu,bilgi.kaynakUri,bilgi.dosyaAdi,bilgi.mimeTuru,
      bilgi.boyutBayt>0?Long.toString(bilgi.boyutBayt):"",bilgi.boyutMetni,bilgi.tarihSaat,bilgi.tarihKaynagi);
  }
   
   @SimpleEvent(description = "Dosya, ses, müzik veya video seçimi tamamlandığında medya türünü, yerel geçici kopyanın dosya yolunu, üçüncü alanda aynı kopyanın adresini (video için file:// URI, diğer medya türleri için yerel dosya yolu), dosya adını, MIME türünü, doğrulanmış bayt boyutunu, okunabilir boyutunu ve tarih bilgisini verir. Özgün kaynak URI yalnızca dahili kayıt kataloğunda tutulur.")
   public void MedyaSecimDetaylari(String medyaTuru,String dosyaYolu,String kaynakUri,String dosyaAdi,String mimeTuru,String boyutBayt,String boyutMetni,String tarihSaat,String tarihKaynagi){
     EventDispatcher.dispatchEvent(this,"MedyaSecimDetaylari",medyaTuru,dosyaYolu,kaynakUri,dosyaAdi,mimeTuru,boyutBayt,boyutMetni,tarihSaat,tarihKaynagi);
   }

   @SimpleEvent(description = "DosyaSec işlemi tamamlandığında dosya adını, yerel geçici kopyanın ham mutlak dosya yolunu ve aynı yerel kopyayı gösteren ikinci konum alanını, MIME türünü verir. content:// URI dışarıya verilmez.")
  public void DosyaSecildi(String dosyaAdi,String kayitKonumu,String kaynakUri,String mimeTuru){
    EventDispatcher.dispatchEvent(this,"DosyaSecildi",dosyaAdi==null?"":dosyaAdi,kayitKonumu==null?"":kayitKonumu,kaynakUri==null?"":kaynakUri,mimeTuru==null?"application/octet-stream":mimeTuru);
  }
  @SimpleEvent(description = "SesSec işlemi tamamlandığında dosya adını, yerel geçici kopyanın ham mutlak dosya yolunu ve aynı yerel kopyayı gösteren ikinci konum alanını, MIME türünü verir. content:// URI dışarıya verilmez.")
  public void SesSecildi(String dosyaAdi,String kayitKonumu,String kaynakUri,String mimeTuru){
    EventDispatcher.dispatchEvent(this,"SesSecildi",dosyaAdi==null?"":dosyaAdi,kayitKonumu==null?"":kayitKonumu,kaynakUri==null?"":kaynakUri,mimeTuru==null?"application/octet-stream":mimeTuru);
  }
  @SimpleEvent(description = "MuzikSec işlemi tamamlandığında dosya adını, yerel geçici kopyanın ham mutlak dosya yolunu ve aynı yerel kopyayı gösteren ikinci konum alanını, MIME türünü verir. content:// URI dışarıya verilmez.")
  public void MuzikSecildi(String dosyaAdi,String kayitKonumu,String kaynakUri,String mimeTuru){
    EventDispatcher.dispatchEvent(this,"MuzikSecildi",dosyaAdi==null?"":dosyaAdi,kayitKonumu==null?"":kayitKonumu,kaynakUri==null?"":kaynakUri,mimeTuru==null?"application/octet-stream":mimeTuru);
  }
  @SimpleEvent(description = "VideoSec işlemi tamamlandığında dosya adını, Haydutlar Chat'in oluşturduğu geçici kopyanın ham mutlak dosya yolunu, aynı geçici kopyanın file:// URI adresini ve MIME türünü verir. Orijinal kaynak URI dışarıya verilmez; yalnızca dahili katalogda saklanır.")
  public void VideoSecildi(String dosyaAdi,String kayitKonumu,String kaynakUri,String mimeTuru){
    EventDispatcher.dispatchEvent(this,"VideoSecildi",dosyaAdi==null?"":dosyaAdi,kayitKonumu==null?"":kayitKonumu,kaynakUri==null?"":kaynakUri,mimeTuru==null?"application/octet-stream":mimeTuru);
  }
  @SimpleFunction(description = "Daha önce dört medya seçme akışında otomatik oluşturulmuş geçici medya kayıtlarını getirir. Her kayıt için GeciciMedyaKaydi olayını tetikler.")
  public void GeciciMedyaKayitlariniGetir(){
    try{JSONArray kayitlar=GeciciMedyaDeposu.kayitlariGetir(context);int toplam=kayitlar.length(),kullanimda=0,yuklenen=0,tamamlanan=0,hatali=0;long toplamBayt=0L,kullanimdaBayt=0L,yuklenenBayt=0L,tamamlananBayt=0L,hataliBayt=0L;
      for(int i=0;i<kayitlar.length();i++){JSONObject k=kayitlar.getJSONObject(i);long b=Math.max(0L,k.optLong("sizeBytes",0L));String d=k.optString("status","Kullanımda");toplamBayt+=b;if("Kullanımda".equals(d)){kullanimda++;kullanimdaBayt+=b;}else if("Yüklendi".equals(d)){yuklenen++;yuklenenBayt+=b;}else if("Tamamlandı".equals(d)){tamamlanan++;tamamlananBayt+=b;}else if("Hata".equals(d)){hatali++;hataliBayt+=b;}}
      String toplamMetin=GeciciMedyaDeposu.boyutMetni(toplamBayt),kullanimdaMetin=GeciciMedyaDeposu.boyutMetni(kullanimdaBayt),yuklenenMetin=GeciciMedyaDeposu.boyutMetni(yuklenenBayt),tamamlananMetin=GeciciMedyaDeposu.boyutMetni(tamamlananBayt),hataliMetin=GeciciMedyaDeposu.boyutMetni(hataliBayt);
      for(int i=0;i<kayitlar.length();i++){JSONObject k=kayitlar.getJSONObject(i);long b=Math.max(0L,k.optLong("sizeBytes",0L));GeciciMedyaKaydi(k.optString("id",""),k.optString("mediaType",""),k.optString("fileName",""),k.optString("filePath",""),k.optString("mimeType","application/octet-stream"),b,GeciciMedyaDeposu.boyutMetni(b),k.optString("createdAtText",""),k.optString("status","Kullanımda"),toplam,toplamBayt,toplamMetin,kullanimda,yuklenen,tamamlanan,hatali,toplam,toplamBayt,kullanimdaBayt,kullanimdaMetin,yuklenenBayt,yuklenenMetin,tamamlananBayt,tamamlananMetin,hataliBayt,hataliMetin);}
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Geçici medya kayıtları okunamadı",e);IslemSonucu("GeciciMedyaKayitlariniGetir",false,"Geçici medya kayıtları okunamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));}
  }

  @SimpleFunction(description = "Dört geçici medya klasöründeki geçici kopyaları ve ilişkili kayıtları yalnızca kullanıcı çağırdığında temizler.")
  public void GeciciMedyalariTemizle(){new Thread(new Runnable(){public void run(){final JSONObject sonuc=GeciciMedyaDeposu.temizle(context);form.runOnUiThread(new Runnable(){public void run(){TemizlemeBilgisi(sonuc.optBoolean("success",false),sonuc.optInt("cleanedCount",0),sonuc.optLong("cleanedBytes",0L),GeciciMedyaDeposu.boyutMetni(sonuc.optLong("cleanedBytes",0L)),sonuc.optInt("failedCount",0),sonuc.optLong("failedBytes",0L),sonuc.optInt("remainingCount",0),sonuc.optLong("remainingBytes",0L),sonuc.optString("operationDate",""),sonuc.optLong("cumulativeCleanedCount",0L),sonuc.optLong("cumulativeCleanedBytes",0L),GeciciMedyaDeposu.boyutMetni(sonuc.optLong("todayCleanedBytes",0L)),sonuc.optLong("totalCleanupOperations",0L));}});}},"Haydutlar-GeciciMedya-Temizlik").start();}

  @SimpleFunction(description = "Verilen işlem kimliğine ait geçici medya kaydının durumunu günceller. Geçerli değerler: Kullanımda, Yüklendi, Tamamlandı, Hata.")
  public boolean GeciciMedyaDurumunuAyarla(String islemID,String durum){return GeciciMedyaDeposu.durumAyarla(context,islemID,durum);}

  @SimpleEvent(description = "Her geçici medya kaydı için dosya bilgilerini ve aynı kayıt kümesine ait genel/durum bazlı istatistikleri verir.")
  public void GeciciMedyaKaydi(String islemID,String medyaTuru,String dosyaAdi,String dosyaYolu,String mimeTuru,long dosyaBoyutu,String dosyaBoyutuMetni,String olusturulmaTarihi,String sonDurum,int toplamDosyaSayisi,long toplamBoyutBayt,String toplamBoyutMetni,int kullanimdakiDosyaSayisi,int yuklenenDosyaSayisi,int tamamlananDosyaSayisi,int hataliDosyaSayisi,int temizlenebilirDosyaSayisi,long temizlenebilirBoyutBayt,long kullanimdakiBoyutBayt,String kullanimdakiBoyutMetni,long yuklenenBoyutBayt,String yuklenenBoyutMetni,long tamamlananBoyutBayt,String tamamlananBoyutMetni,long hataliBoyutBayt,String hataliBoyutMetni){EventDispatcher.dispatchEvent(this,"GeciciMedyaKaydi",islemID,medyaTuru,dosyaAdi,dosyaYolu,mimeTuru,dosyaBoyutu,dosyaBoyutuMetni,olusturulmaTarihi,sonDurum,toplamDosyaSayisi,toplamBoyutBayt,toplamBoyutMetni,kullanimdakiDosyaSayisi,yuklenenDosyaSayisi,tamamlananDosyaSayisi,hataliDosyaSayisi,temizlenebilirDosyaSayisi,temizlenebilirBoyutBayt,kullanimdakiBoyutBayt,kullanimdakiBoyutMetni,yuklenenBoyutBayt,yuklenenBoyutMetni,tamamlananBoyutBayt,tamamlananBoyutMetni,hataliBoyutBayt,hataliBoyutMetni);}

  @SimpleEvent(description = "Manuel geçici medya temizliğinin anlık sonucunu ve kalıcı birikimli temizlik istatistiklerini bildirir.")
  public void TemizlemeBilgisi(boolean islemBasarili,int temizlenenDosyaSayisi,long temizlenenBoyutBayt,String temizlenenBoyutMetni,int silinemeyenDosyaSayisi,long silinemeyenBoyutBayt,int kalanDosyaSayisi,long kalanBoyutBayt,String islemTarihi,long buguneKadarTemizlenenDosyaSayisi,long buguneKadarTemizlenenBoyutBayt,String buguneKadarTemizlenenBoyutMetni,long toplamTemizlemeIslemSayisi){EventDispatcher.dispatchEvent(this,"TemizlemeBilgisi",islemBasarili,temizlenenDosyaSayisi,temizlenenBoyutBayt,temizlenenBoyutMetni,silinemeyenDosyaSayisi,silinemeyenBoyutBayt,kalanDosyaSayisi,kalanBoyutBayt,islemTarihi,buguneKadarTemizlenenDosyaSayisi,buguneKadarTemizlenenBoyutBayt,buguneKadarTemizlenenBoyutMetni,toplamTemizlemeIslemSayisi);}

  private void haydutlarOrtakKlasorleriHazirla(Context c)throws Exception{
    String[] yollar={"Gönderilen","Gönderilen/Resimler","Gönderilen/Videolar","Gönderilen/Sesler","Gönderilen/Müzikler","Gönderilen/Dosyalar","Alınan","Alınan/Resimler","Alınan/Videolar","Alınan/Sesler","Alınan/Müzikler","Alınan/Dosyalar","Haydutlar Yedekleme","Haydutlar Yedekleme/Otomatik Yedekler","Haydutlar Yedekleme/Manuel Yedekler","Haydutlar Yedekleme/Yedek Geçmişi"};
    for(String yol:yollar){
      String relative="Haydutlar Chat/"+yol+"/";boolean mevcut=false;Cursor cur=null;
      try{cur=c.getContentResolver().query(MediaStore.Files.getContentUri("external"),
        new String[]{MediaStore.MediaColumns._ID},
        MediaStore.MediaColumns.RELATIVE_PATH+"=? AND "+MediaStore.MediaColumns.DISPLAY_NAME+"=?",
        new String[]{relative,".nomedia"},null);
        mevcut=cur!=null&&cur.moveToFirst();
      }finally{if(cur!=null)cur.close();}
      if(!mevcut){
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,".nomedia");
        v.put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,relative);
        Uri u=c.getContentResolver().insert(MediaStore.Files.getContentUri("external"),v);
        if(u==null)throw new IOException("Ortak klasor olusturulamadi: "+yol);
      }
    }
  }
  private static void haydutlarEskiOrtakKlasorleriHazirla(Context c)throws IOException{
    File root=new File(Environment.getExternalStorageDirectory(),"Haydutlar Chat");
    String[] yollar={"Gönderilen","Gönderilen/Resimler","Gönderilen/Videolar","Gönderilen/Sesler","Gönderilen/Müzikler","Gönderilen/Dosyalar","Alınan","Alınan/Resimler","Alınan/Videolar","Alınan/Sesler","Alınan/Müzikler","Alınan/Dosyalar","Haydutlar Yedekleme","Haydutlar Yedekleme/Otomatik Yedekler","Haydutlar Yedekleme/Manuel Yedekler","Haydutlar Yedekleme/Yedek Geçmişi"};
    for(String yol:yollar){File d=new File(root,yol);if(!d.exists()&&!d.mkdirs())throw new IOException("Klasor olusturulamadi: "+d);if(!d.isDirectory())throw new IOException("Klasor yolu gecersiz: "+d);}
  }

  private static final class OrtakResimKopyasi{
    final String konum,ad;final long boyut;
    OrtakResimKopyasi(String k,String a,long b){konum=k;ad=a;boyut=b;}
  }
  private String resimUzantisiniGetir(String mime){
    if(mime==null)return "";
    String normalized=mime.toLowerCase(Locale.ROOT);
    String ext=android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(normalized);
    if(ext!=null&&ext.length()>0)return ext.toLowerCase(Locale.ROOT);
    if("image/jpeg".equals(normalized)||"image/jpg".equals(normalized))return "jpg";
    if("image/heic".equals(normalized))return "heic";
    if("image/heif".equals(normalized))return "heif";
    if("image/avif".equals(normalized))return "avif";
    if("image/jxl".equals(normalized))return "jxl";
    if("image/x-adobe-dng".equals(normalized))return "dng";
    if("image/svg+xml".equals(normalized))return "svg";
    if("image/tiff".equals(normalized))return "tiff";
    return "";
  }
  private String resimDosyaImzasindanMimeTurunuGetir(Uri kaynak){
    if(kaynak==null)return null;
    InputStream in=null;
    try{
      in=context.getContentResolver().openInputStream(kaynak);
      if(in==null)return null;
      byte[] h=new byte[16];int n=0,r;
      while(n<h.length&&(r=in.read(h,n,h.length-n))>0)n+=r;
      if(n>=3&&(h[0]&255)==0xff&&(h[1]&255)==0xd8&&(h[2]&255)==0xff)return "image/jpeg";
      if(n>=8&&(h[0]&255)==0x89&&h[1]=='P'&&h[2]=='N'&&h[3]=='G'&&h[4]==13&&h[5]==10&&h[6]==26&&h[7]==10)return "image/png";
      if(n>=6&&h[0]=='G'&&h[1]=='I'&&h[2]=='F'&&h[3]=='8'&&(h[4]=='7'||h[4]=='9')&&h[5]=='a')return "image/gif";
      if(n>=12&&h[0]=='R'&&h[1]=='I'&&h[2]=='F'&&h[3]=='F'&&h[8]=='W'&&h[9]=='E'&&h[10]=='B'&&h[11]=='P')return "image/webp";
      if(n>=2&&h[0]=='B'&&h[1]=='M')return "image/bmp";
      if(n>=4&&h[0]=='I'&&h[1]=='I'&&h[2]==42&&h[3]==0)return "image/tiff";
      if(n>=4&&h[0]=='M'&&h[1]=='M'&&h[2]==0&&h[3]==42)return "image/tiff";
      if(n>=12&&h[4]=='J'&&h[5]=='X'&&h[6]=='L'&&h[7]==' '&&h[8]==13&&h[9]==10&&(h[10]&255)==0x87&&h[11]==10)return "image/jxl";
      if(n>=12&&h[4]=='f'&&h[5]=='t'&&h[6]=='y'&&h[7]=='p'){
        String brand=new String(h,8,4,"US-ASCII").toLowerCase(Locale.ROOT);
        if("avif".equals(brand)||"avis".equals(brand))return "image/avif";
        if("heic".equals(brand)||"heix".equals(brand)||"hevc".equals(brand)||"hevx".equals(brand))return "image/heic";
        if("heif".equals(brand)||"mif1".equals(brand)||"msf1".equals(brand))return "image/heif";
      }
    }catch(Exception e){
      android.util.Log.w("HaydutlarChat","Resim dosya imzasi okunamadi",e);
    }finally{if(in!=null)try{in.close();}catch(Exception ignored){}}
    return null;
  }
  private String resimMimeTurunuGetir(Uri kaynak,String ad)throws IOException{
    if(kaynak==null)throw new IOException("Resim URI bos");
    String mime=null;
    try{mime=context.getContentResolver().getType(kaynak);}
    catch(Exception e){android.util.Log.w("HaydutlarChat","Resim MIME turu kaynaktan alinamadi",e);}
    if(mime!=null&&mime.toLowerCase(Locale.ROOT).startsWith("image/"))
      return mime.toLowerCase(Locale.ROOT);
    // Some document providers return null or application/octet-stream for genuine images.
    // Prefer the actual file signature before relying on a potentially misleading filename.
    String signature=resimDosyaImzasindanMimeTurunuGetir(kaynak);
    if(signature!=null)return signature;
    String extension="";
    if(ad!=null){
      int dot=ad.lastIndexOf('.');
      if(dot>=0&&dot<ad.length()-1)extension=ad.substring(dot+1).toLowerCase(Locale.ROOT);
    }
    if(extension.length()==0){
      String fromUrl=android.webkit.MimeTypeMap.getFileExtensionFromUrl(ad==null?"":ad);
      if(fromUrl!=null)extension=fromUrl.toLowerCase(Locale.ROOT);
    }
    String inferred=extension.length()==0?null:android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
    if(inferred!=null&&inferred.toLowerCase(Locale.ROOT).startsWith("image/"))return inferred.toLowerCase(Locale.ROOT);
    if("jpg".equals(extension)||"jpeg".equals(extension)||"jpe".equals(extension))return "image/jpeg";
    if("heic".equals(extension))return "image/heic";
    if("heif".equals(extension))return "image/heif";
    if("avif".equals(extension))return "image/avif";
    if("jxl".equals(extension))return "image/jxl";
    if("dng".equals(extension))return "image/x-adobe-dng";
    if("svg".equals(extension))return "image/svg+xml";
    if("tif".equals(extension)||"tiff".equals(extension))return "image/tiff";
    throw new IOException("Secilen oge resim olarak dogrulanamadi (MIME, dosya uzantisi veya dosya imzasi resim gostermiyor).");
  }
  private String ortakResimAdiniGetir(Uri kaynak){
    String ad="";Cursor cur=null;
    try{
      cur=context.getContentResolver().query(kaynak,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null);
      if(cur!=null&&cur.moveToFirst()){
        int ix=cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
        if(ix>=0&&!cur.isNull(ix))ad=cur.getString(ix);
      }
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Resim adi okunamadi",e);}
    finally{if(cur!=null)try{cur.close();}catch(Exception ignored){}}
    String mime=null;
    try{mime=context.getContentResolver().getType(kaynak);}catch(Exception ignored){}
    if(mime==null||!mime.toLowerCase(Locale.ROOT).startsWith("image/")){
      String signature=resimDosyaImzasindanMimeTurunuGetir(kaynak);
      if(signature!=null)mime=signature;
    }
    if(ad==null||ad.trim().length()==0){
      String ext=resimUzantisiniGetir(mime);
      ad="resim_"+System.currentTimeMillis()+(ext.length()==0?".img":"."+ext);
    }
    StringBuilder safe=new StringBuilder();
    for(int i=0;i<ad.length();i++){
      char ch=ad.charAt(i);
      safe.append(Character.isISOControl(ch)?'_':ch);
    }
    ad=safe.toString().replace('/','_').replace('\\','_').replace(':','_')
      .replace('*','_').replace('?','_').replace('"','_').replace('<','_')
      .replace('>','_').replace('|','_').trim();
    if(ad.length()==0||".".equals(ad)||"..".equals(ad))ad="resim_"+System.currentTimeMillis()+".img";
    if(ad.lastIndexOf('.')<0){
      String ext=resimUzantisiniGetir(mime);
      if(ext.length()>0)ad=ad+"."+ext;
    }
    return ad;
  }
  private OrtakResimKopyasi resmiOrtakKlasoreKopyala(Uri kaynak)throws Exception{
    if(kaynak==null)throw new IOException("Resim URI bos");
    String ad=ortakResimAdiniGetir(kaynak);
    String mime=resimMimeTurunuGetir(kaynak,ad);
    InputStream in=null;OutputStream out=null;Uri hedefUri=null;File hedefFile=null;
    try{
      in=context.getContentResolver().openInputStream(kaynak);
      if(in==null)throw new IOException("Secilen resim okunamadi");
      long boyut;
      // dosyaYollari her Android surumunde uygulamanin File API'siyle acabilecegi
      // mutlak dosya yolu tasir. Android 10+ content:// URI'si yol diye verilmez.
      File kok=Build.VERSION.SDK_INT>=29?context.getExternalFilesDir(Environment.DIRECTORY_PICTURES):Environment.getExternalStorageDirectory();
      if(kok==null)kok=context.getFilesDir();
      File dir=new File(new File(kok,"Haydutlar Chat"),"Resimler");
      if(!dir.exists()&&!dir.mkdirs())throw new IOException("Ortak Resimler klasoru olusturulamadi");
      hedefFile=haydutlarBenzersizDosya(dir,ad);
      out=new FileOutputStream(hedefFile);
      boyut=kopyalaSinirli(in,out,MAKS_RESIM_KAYIT_BAYT);
      if(boyut<=0)throw new IOException("Bos resim dosyasi kaydedilemez");
      out.flush();if(out instanceof FileOutputStream)((FileOutputStream)out).getFD().sync();
      out.close();out=null;
      // The public byte count is derived from the completed destination file, not
      // from provider metadata or the stream counter alone.
      long gercekDosyaBoyutu=hedefFile.length();
      if(!hedefFile.isFile()||gercekDosyaBoyutu<=0L||gercekDosyaBoyutu!=boyut)
        throw new IOException("Kaydedilen resmin gerçek dosya boyutu doğrulanamadı");
      android.media.MediaScannerConnection.scanFile(context,new String[]{hedefFile.getAbsolutePath()},new String[]{mime},null);
      return new OrtakResimKopyasi(hedefFile.getAbsolutePath(),hedefFile.getName(),gercekDosyaBoyutu);
    }catch(Exception e){
      if(hedefUri!=null)try{context.getContentResolver().delete(hedefUri,null,null);}catch(Exception ignored){}
      if(hedefFile!=null&&hedefFile.exists())hedefFile.delete();
      throw e;
    }finally{
      if(in!=null)try{in.close();}catch(Exception ignored){}
      if(out!=null)try{out.close();}catch(Exception ignored){}
    }
  }
  private void ortakResimKonumunuSil(String konum){
    if(konum==null)return;
    try{
      Uri uri=Uri.parse(konum);
      if("content".equalsIgnoreCase(uri.getScheme()))context.getContentResolver().delete(uri,null,null);
      else new File("file".equalsIgnoreCase(uri.getScheme())?uri.getPath():konum).delete();
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Yarim resim kopyasi temizlenemedi",e);}
  }

  // Android 13+ yerel Photo Picker kullanilir. Android 11-12'de geri tasinmis
  // Photo Picker bazi cihazlarda Kodular Activity sonucunu teslim etmeyebildigi
  // icin dogrudan galeri ACTION_PICK akisi tercih edilir.
  private Intent resimSeciciIntentiniHazirla() throws Exception {
    if (Build.VERSION.SDK_INT >= 33) {
      Intent photoPicker = new Intent("android.provider.action.PICK_IMAGES");
      photoPicker.setType("image/*");
      photoPicker.putExtra("android.provider.extra.PICK_IMAGES_MAX", MAKS_RESIM_SECIM_ADET);
      photoPicker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      if (photoPicker.resolveActivity(context.getPackageManager()) != null) return photoPicker;
    }
    Intent galeri = new Intent(Intent.ACTION_PICK);
    galeri.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*");
    galeri.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    galeri.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    if (galeri.resolveActivity(context.getPackageManager()) != null) return galeri;
    throw new ActivityNotFoundException("Bu cihazda secim yapabilen bir sistem fotoğraf galerisi bulunamadı.");
  }

  private void resimSeciciAc() {
    if(resimSecimiDevamEdiyor||resimIzniIsteniyor||medyaSecimiDevamEdiyor||medyaIzniIsteniyor)return;
    if(Build.VERSION.SDK_INT>=23&&Build.VERSION.SDK_INT<29&&
        context.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
      resimIzniIsteniyor=true;
      form.askPermission("android.permission.WRITE_EXTERNAL_STORAGE",new PermissionResultHandler(){
        public void HandlePermissionResponse(String izin,boolean verildi){
          resimIzniIsteniyor=false;
          if(verildi&&context.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")==android.content.pm.PackageManager.PERMISSION_GRANTED)
            resimSeciciAc();
          else IslemSonucu("ResimSec",false,"Resimleri ortak Haydutlar Chat klasörüne kaydetmek için depolama izni verilmedi.");
        }
      });
      return;
    }
    try{
      if(resimKodu==0)resimKodu=form.registerForActivityResult(this);
      Intent i=resimSeciciIntentiniHazirla();
      resimSecimiDevamEdiyor=true;
      form.startActivityForResult(i,resimKodu);
    }catch(Exception e){
      resimSecimiDevamEdiyor=false;
      android.util.Log.e("HaydutlarChat","Galeri resim secici acilamadi",e);
      IslemSonucu("ResimSec",false,"Galeri açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage()));
    }
  }

  @Override
  public void resultReturned(int istek, int sonuc, Intent veri) {
    if(androidIzinOzelIstekKodu!=0&&istek==androidIzinOzelIstekKodu){
      String izin=bekleyenAndroidIzinAdi;
      androidIzinOzelIstekKodu=0;bekleyenAndroidIzinAdi="";
      androidIzinSonucunuGonder(izin,androidIzinVerildiMi(izin));
      return;
    }
    if (indirmeKodu != 0 && istek == indirmeKodu) {
      if (sonuc != Activity.RESULT_OK || veri == null || veri.getData() == null) {
        indirmeDevamEdiyor.set(false);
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
          indirmeDevamEdiyor.set(false);
        }
      }}).start();
      return;
    }
    if (yedekKodu != 0 && istek == yedekKodu) {
      if (sonuc != Activity.RESULT_OK || veri == null || veri.getData() == null) {
        yedekIslem.set(0); bekleyenYedek = ""; bekleyenParola = "";
        durumBildir(false, "Yedek dosyasi secilmedi", null); return;
      }
      final Uri hedefUri = veri.getData();
      final int islem = yedekIslem.get();
      final String mesaj = bekleyenYedek, parola = bekleyenParola;
      bekleyenYedek = ""; bekleyenParola = "";
      new Thread(new Runnable() { public void run() {
        try {
          if (islem == 1) {
            File paket=null;
            try{
              paket=hcbPaketDosyasiniOlustur(mesaj,parola);
              InputStream paketIn=new BufferedInputStream(new FileInputStream(paket));
              OutputStream hedefOut=context.getContentResolver().openOutputStream(hedefUri,"wt");
              if(hedefOut==null){paketIn.close();throw new IOException("Yedek hedefi yazmaya acilamadi");}
              try{kopyalaSinirli(paketIn,hedefOut,MAKS_YEDEK_GIRIS_BAYT+35L);hedefOut.flush();}
              finally{try{paketIn.close();}finally{hedefOut.close();}}
              durumBildir(true,"Haydutlar Chat yedegi TXT verisi ve klasor yapisiyla olusturuldu",null);
            }finally{if(paket!=null&&paket.exists())paket.delete();}
          } else if (islem == 2) {
            byte[] acik=null,tuz=new byte[16],iv=new byte[12];File arsivGecici=null;InputStream giris=null;
            try{
              giris=context.getContentResolver().openInputStream(hedefUri);
              if(giris==null)throw new IOException("Yedek dosyasi okunamadi");
              java.io.DataInputStream header=new java.io.DataInputStream(giris);
              byte[] imza=new byte[7];header.readFully(imza);
              boolean eskiHcb=Arrays.equals(imza,"HCHAT01".getBytes("UTF-8"));
              boolean yeniHcb=Arrays.equals(imza,"HCHAT02".getBytes("UTF-8"));
              if(!eskiHcb&&!yeniHcb)throw new IOException("Bu dosya taninmayan veya bozuk Haydutlar Chat yedegi");
              header.readFully(tuz);header.readFully(iv);
              arsivGecici=File.createTempFile("haydutlar_hcb_restore_",".zip",context.getCacheDir());
              Cipher hcbCipher=eskiHcb?sifreci(Cipher.DECRYPT_MODE,parola,tuz,iv):sifreciHcbV2(Cipher.DECRYPT_MODE,parola,tuz,iv);
              javax.crypto.CipherInputStream decrypted=new javax.crypto.CipherInputStream(header,hcbCipher);
              OutputStream tempOut=new BufferedOutputStream(new FileOutputStream(arsivGecici));
              try{kopyalaSinirli(decrypted,tempOut,MAKS_YEDEK_GIRIS_BAYT);tempOut.flush();}
              finally{try{decrypted.close();}finally{tempOut.close();}}
              String metin=yedekZipOku(arsivGecici);
              durumBildir(true,"Yedek dosyasi acildi",metin);
            }finally{
              if(giris!=null)try{giris.close();}catch(Exception ignored){}
              if(arsivGecici!=null&&arsivGecici.exists())arsivGecici.delete();
              if(acik!=null)Arrays.fill(acik,(byte)0);Arrays.fill(tuz,(byte)0);Arrays.fill(iv,(byte)0);
            }
          }
        } catch (Exception e) {
          if(islem==1)try{context.getContentResolver().delete(hedefUri,null,null);}catch(Exception temizleme){e.addSuppressed(temizleme);}
          String hata = hcbSifreVeyaDosyaHatasi(e)
              ? "Parola yanlis veya yedek dosyasi bozuk."
              : "Yedekleme/geri yukleme hatasi: " + e.getMessage();
          durumBildir(false, hata, null);
        } finally { yedekIslem.set(0); }
      }}).start();
      return;
    }
    if(dosyaSecimIstekKodu!=0&&istek==dosyaSecimIstekKodu){
      android.util.Log.i("HaydutlarChat","DosyaSec ActivityResult alindi; requestCode="+istek+", resultCode="+sonuc+", veri="+(veri==null?"null":"var"));
      if(sonuc!=Activity.RESULT_OK){
        dosyaSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
        IslemSonucu("DosyaSec",false,"DosyaSec seçimi iptal edildi veya Android bir sonuç döndürmedi.");return;
      }
      dosyaSecimSonucunuIsle(veri);return;
    }
    if(sesSecimIstekKodu!=0&&istek==sesSecimIstekKodu){
      android.util.Log.i("HaydutlarChat","SesSec ActivityResult alindi; requestCode="+istek+", resultCode="+sonuc+", veri="+(veri==null?"null":"var"));
      if(sonuc!=Activity.RESULT_OK){
        sesSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
        IslemSonucu("SesSec",false,"SesSec seçimi iptal edildi veya Android bir sonuç döndürmedi.");return;
      }
      sesSecimSonucunuIsle(veri);return;
    }
    if(muzikSecimIstekKodu!=0&&istek==muzikSecimIstekKodu){
      android.util.Log.i("HaydutlarChat","MuzikSec ActivityResult alindi; requestCode="+istek+", resultCode="+sonuc+", veri="+(veri==null?"null":"var"));
      if(sonuc!=Activity.RESULT_OK){
        muzikSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
        IslemSonucu("MuzikSec",false,"MuzikSec seçimi iptal edildi veya Android bir sonuç döndürmedi.");return;
      }
      muzikSecimSonucunuIsle(veri);return;
    }
    if(videoSecimIstekKodu!=0&&istek==videoSecimIstekKodu){
      android.util.Log.i("HaydutlarChat","VideoSec ActivityResult alindi; requestCode="+istek+", resultCode="+sonuc+", veri="+(veri==null?"null":"var"));
      if(sonuc!=Activity.RESULT_OK){
        videoSecimiDevamEdiyor=false;medyaSecimiDevamEdiyor=false;
        IslemSonucu("VideoSec",false,"VideoSec seçimi iptal edildi veya Android bir sonuç döndürmedi.");return;
      }
      videoSecimSonucunuIsle(veri);return;
    }
    if(istek!=resimKodu)return;
    if(sonuc!=Activity.RESULT_OK){
      resimSecimiDevamEdiyor=false;
      android.util.Log.w("HaydutlarChat","Resim secimi iptal edildi/sonuc basarisiz; resultCode="+sonuc);
      IslemSonucu("ResimSec",false,"Resim seçimi iptal edildi veya Android bir sonuç döndürmedi.");
      return;
    }
    final ArrayList<Uri> secimler=new ArrayList<Uri>();
    if(veri!=null&&veri.getClipData()!=null&&veri.getClipData().getItemCount()>0){
      android.content.ClipData clip=veri.getClipData();
      if(clip.getItemCount()>MAKS_RESIM_SECIM_ADET){
        resimSecimiDevamEdiyor=false;
        IslemSonucu("ResimSec",false,"Tek seferde en fazla "+MAKS_RESIM_SECIM_ADET+" resim secilebilir.");
        return;
      }
      for(int n=0;n<clip.getItemCount();n++){
        Uri secilen=clip.getItemAt(n).getUri();
        if(secilen!=null&&!secimler.contains(secilen))secimler.add(secilen);
      }
    }
    if(veri!=null&&veri.getData()!=null&&!secimler.contains(veri.getData()))secimler.add(veri.getData());
    if(veri!=null){
      try{
        android.os.Parcelable stream=veri.getParcelableExtra(Intent.EXTRA_STREAM);
        if(stream instanceof Uri&&!secimler.contains((Uri)stream))secimler.add((Uri)stream);
      }catch(Exception e){android.util.Log.w("HaydutlarChat","EXTRA_STREAM URI okunamadi",e);}
      try{
        ArrayList<Uri> streams=veri.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
        if(streams!=null)for(Uri u:streams)if(u!=null&&!secimler.contains(u))secimler.add(u);
      }catch(Exception e){android.util.Log.w("HaydutlarChat","EXTRA_STREAM listesi okunamadi",e);}
    }
    if(secimler.isEmpty()){
      resimSecimiDevamEdiyor=false;
      android.util.Log.e("HaydutlarChat","RESULT_OK dondu ancak resim URI yok; veriNull="+(veri==null));
      IslemSonucu("ResimSec",false,"Android RESULT_OK dondurdu ancak secilen resim URI'si vermedi.");
      return;
    }
    int izinBayraklari=veri.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    for(Uri secilen:secimler){
      if("content".equalsIgnoreCase(secilen.getScheme())&&
          veri!=null&&(veri.getFlags()&Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)!=0&&
          (izinBayraklari&Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0){
        try{context.getContentResolver().takePersistableUriPermission(secilen,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
        catch(Exception e){android.util.Log.w("HaydutlarChat","Kalıcı resim URI izni alınamadı; geçerli seçim izni kullanılacak",e);}
      }
    }
    // Keep the picker busy until every image has been copied and its metadata event is ready.
    new Thread(new Runnable(){public void run(){
      final ArrayList<String> yollar=new ArrayList<String>(),uriler=new ArrayList<String>(),adlar=new ArrayList<String>();
      final ArrayList<String> boyutBaytlari=new ArrayList<String>(),boyutMetinleri=new ArrayList<String>();
      final ArrayList<String> tarihSaatler=new ArrayList<String>(),tarihKaynaklari=new ArrayList<String>();
      final ArrayList<String> kopyalananKonumlar=new ArrayList<String>();
      long toplamResimBayti=0L;
      try{
        for(Uri uri:secimler){
          OrtakResimKopyasi kopya=resmiOrtakKlasoreKopyala(uri);
          kopyalananKonumlar.add(kopya.konum);
          if(toplamResimBayti+kopya.boyut>MAKS_RESIM_KAYIT_BAYT)
            throw new IOException("Toplam seçilen resim boyutu "+(MAKS_RESIM_KAYIT_BAYT/(1024L*1024L))+" MB sınırını aşıyor.");
          toplamResimBayti+=kopya.boyut;
          ResimSecimBilgisi bilgi=resimSecimBilgisiniHazirla(uri,kopya);
          yollar.add(bilgi.dosyaYolu);uriler.add(bilgi.kaynakUri);adlar.add(bilgi.dosyaAdi);
          // Bayt parametresi, kopyalama tamamlandığında doğrulanmış gerçek hedef dosya uzunluğundan doğrudan üretilir.
          boyutBaytlari.add(Long.toString(kopya.boyut));
          boyutMetinleri.add(bilgi.boyutMetni);tarihSaatler.add(bilgi.tarihSaat);
          tarihKaynaklari.add(bilgi.tarihKaynagi);
        }
        form.runOnUiThread(new Runnable(){public void run(){
          try{
            ResimSecildi(
              android.text.TextUtils.join("\n",yollar),
              android.text.TextUtils.join("\n",uriler),
              android.text.TextUtils.join("\n",adlar),
              android.text.TextUtils.join("\n",boyutBaytlari),
              android.text.TextUtils.join("\n",boyutMetinleri),
              android.text.TextUtils.join("\n",tarihSaatler),
              android.text.TextUtils.join("\n",tarihKaynaklari),
              yollar.size());
            IslemSonucu("ResimSec",true,yollar.size()+" resim seçildi; tüm bilgiler tek ResimSecildi olayında verildi.");
          }finally{resimSecimiDevamEdiyor=false;}
        }});
      }catch(final Exception e){
        for(String konum:kopyalananKonumlar)ortakResimKonumunuSil(konum);
        android.util.Log.e("HaydutlarChat","Resim secimi tamamlanamadi",e);
        final String hata=e.getMessage()==null?"Resim dosyalari ortak klasore kopyalanamadi":e.getMessage();
        form.runOnUiThread(new Runnable(){public void run(){
          try{IslemSonucu("ResimSec",false,"Resim seçimi tamamlanamadı: "+hata);}
          finally{resimSecimiDevamEdiyor=false;}
        }});
      }
    }}).start();
  }

  private long resimUriBoyutunuGetir(Uri uri){
    if(uri==null)return -1L;
    Cursor c=null;
    try{
      c=context.getContentResolver().query(uri,new String[]{OpenableColumns.SIZE},null,null,null);
      if(c!=null&&c.moveToFirst()){
        int index=c.getColumnIndex(OpenableColumns.SIZE);
        if(index>=0&&!c.isNull(index))return c.getLong(index);
      }
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Resim boyutu URI saglayicisindan okunamadi",e);}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    return -1L;
  }
  private long resimUriTarihiniGetir(Uri uri){
    if(uri==null)return 0L;
    if("file".equalsIgnoreCase(uri.getScheme())){
      try{File f=new File(uri.getPath());if(f.isFile()&&f.lastModified()>0L)return f.lastModified();}catch(Exception ignored){}
    }
    Cursor c=null;
    try{
      c=context.getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_LAST_MODIFIED},null,null,null);
      if(c!=null&&c.moveToFirst()){
        int index=c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
        if(index>=0&&!c.isNull(index)){long value=c.getLong(index);if(value>0L)return value<100000000000L?value*1000L:value;}
      }
    }catch(Exception e){android.util.Log.d("HaydutlarChat","Document LAST_MODIFIED yok: "+e.getMessage());}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    c=null;
    try{
      c=context.getContentResolver().query(uri,new String[]{MediaStore.MediaColumns.DATE_MODIFIED},null,null,null);
      if(c!=null&&c.moveToFirst()){
        int index=c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED);
        if(index>=0&&!c.isNull(index)){long value=c.getLong(index);if(value>0L)return value*1000L;}
      }
    }catch(Exception e){android.util.Log.d("HaydutlarChat","MediaStore DATE_MODIFIED yok: "+e.getMessage());}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    c=null;
    try{
      c=context.getContentResolver().query(uri,new String[]{MediaStore.Images.Media.DATA},null,null,null);
      if(c!=null&&c.moveToFirst()){
        int index=c.getColumnIndex(MediaStore.Images.Media.DATA);
        if(index>=0&&!c.isNull(index)){
          String path=c.getString(index);
          if(path!=null&&path.length()>0){File f=new File(path);if(f.isFile()&&f.lastModified()>0L)return f.lastModified();}
        }
      }
    }catch(Exception e){android.util.Log.d("HaydutlarChat","MediaStore DATA yolu yok: "+e.getMessage());}
    finally{if(c!=null)try{c.close();}catch(Exception ignored){}}
    return 0L;
  }
  private static final class ResimSecimBilgisi{
    final String dosyaYolu,kaynakUri,dosyaAdi,boyutMetni,tarihSaat,tarihKaynagi;
    final long boyutBayt;
    ResimSecimBilgisi(String path,String source,String name,long size,String sizeText,String date,String dateSource){
      dosyaYolu=path;kaynakUri=source;dosyaAdi=name;boyutBayt=size;
      boyutMetni=sizeText;tarihSaat=date;tarihKaynagi=dateSource;
    }
  }
  private ResimSecimBilgisi resimSecimBilgisiniHazirla(Uri kaynak,OrtakResimKopyasi kopya)throws IOException{
    // dosyaYollari ile uygulamaya verilen dosyanın gerçek uzunluğu tek doğruluk
    // kaynağıdır. Galeri/DocumentProvider SIZE metadata alanları bayt dışında,
    // eksik veya hatalı değerler döndürebildiğinden boyut hesabında kullanılmaz.
    File kaydedilenResim=new File(kopya.konum);
    if(!kaydedilenResim.isFile()||!kaydedilenResim.canRead())
      throw new IOException("Kaydedilen resim dosyası okunamıyor; boyutu doğrulanamadı");
    long boyut=kaydedilenResim.length();
    if(boyut<=0L||boyut!=kopya.boyut)
      throw new IOException("Kaydedilen resmin bayt boyutu tutarsız; seçim iptal edildi");
    long tarih=resimUriTarihiniGetir(kaynak);
    String tarihKaynagi="Kaynak dosyanın son değiştirilme tarihi";
    if(tarih<=0L){
      File saved=new File(kopya.konum);
      if(saved.isFile()){
        long last=saved.lastModified();
        if(last>0L){tarih=last;tarihKaynagi="Dosya sisteminin son değiştirilme tarihi";}
      }
    }
    if(tarih<=0L){tarih=System.currentTimeMillis();tarihKaynagi="Kopyalama zamanı (kaynak tarih bilgisi sunmadı)";}
    String boyutMetni=boyut<0L?"Bilinmiyor":agBaytMetniniBicimlendir(boyut);
    String tarihSaat=new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss",Locale.ROOT).format(new Date(tarih));
    return new ResimSecimBilgisi(kopya.konum,kaynak==null?"":kaynak.toString(),kopya.ad,boyut,boyutMetni,tarihSaat,tarihKaynagi);
  }

  @SimpleEvent(description = "Resim seçimi tamamlandığında tek veya çoklu seçilen tüm resimlerin bilgilerini bir kez verir. Her parametrede aynı sıradaki resme ait değerler satır satır bulunur; tek resimde her listede tek satır vardır. Tarih dd.MM.yyyy HH:mm:ss biçimindedir. Boyut bilinmiyorsa boyut baytı -1 olur.")
  public void ResimSecildi(String dosyaYollari,String uriListesi,String dosyaAdlari,String boyutBaytlari,
      String boyutMetinleri,String tarihSaatler,String tarihKaynaklari,int adet){
    EventDispatcher.dispatchEvent(this,"ResimSecildi",dosyaYollari,uriListesi,dosyaAdlari,boyutBaytlari,
      boyutMetinleri,tarihSaatler,tarihKaynaklari,adet);
  }

  private static int parolaKarakterSayisi(String parola){
    return parola==null?0:parola.codePointCount(0,parola.length());
  }

  private static boolean hcbSifreVeyaDosyaHatasi(Throwable hata){
    for(Throwable t=hata;t!=null;t=t.getCause()){
      if(t instanceof javax.crypto.AEADBadTagException||t instanceof javax.crypto.BadPaddingException)return true;
    }
    return false;
  }

  // HCHAT01 eski biçimi için geriye dönük uyumluluk; yeni yedekler HCHAT02 kullanır.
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


  // HCHAT02: PBKDF2-HMAC-SHA256, 310.000 iterasyon, 256-bit AES-GCM anahtari.
  private Cipher sifreciHcbV2(int mod,String parola,byte[] tuz,byte[] iv)throws Exception{
    char[] chars=parola.toCharArray();byte[] anahtar=null;
    try{
      anahtar=pbkdf2HmacSha256(chars,tuz,310000,256);
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
      c.init(mod,new SecretKeySpec(anahtar,"AES"),new GCMParameterSpec(128,iv));
      return c;
    }finally{Arrays.fill(chars,(char)0);if(anahtar!=null)Arrays.fill(anahtar,(byte)0);}
  }

  private static void zipGirisAdiniDogrula(String ad)throws IOException{
    if(ad==null||ad.length()==0||".".equals(ad)||"..".equals(ad)||ad.indexOf('/')>=0||ad.indexOf('\\')>=0||ad.indexOf(':')>=0)
      throw new IOException("Yedek dosya adi guvenli olmayan karakter iceriyor");
    for(int i=0;i<ad.length();i++)if(Character.isISOControl(ad.charAt(i)))
      throw new IOException("Yedek dosya adinda kontrol karakteri var");
  }

  private static void zipOrtakKlasor(Context c,Uri tree,Uri klasor,String yol,ZipOutputStream zip,long[] toplam,int derinlik)throws Exception{
    if(derinlik>20)throw new IOException("Arsiv klasor derinligi sinirini asti");
    String id=DocumentsContract.getDocumentId(klasor);
    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
    Cursor cur=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
    if(cur==null)throw new IOException("Ortak depolama klasoru listelenemedi: "+yol);
    try{
      while(cur.moveToNext()){
        if(++toplam[1]>10000)throw new IOException("Yedekte en fazla 10000 dosya/klasor olabilir");
        String childId=cur.getString(0),name=cur.getString(1),mime=cur.getString(2);
        if(name==null||name.length()==0||".".equals(name)||"..".equals(name)||name.indexOf('/')>=0||name.indexOf('\\')>=0||
            "Haydutlar Yedekleme".equals(name)||name.toLowerCase(Locale.ROOT).endsWith(".hcb")||
            name.toLowerCase(Locale.ROOT).endsWith(".hca")||name.toLowerCase(Locale.ROOT).endsWith(".tmp"))continue;
        Uri child=DocumentsContract.buildDocumentUriUsingTree(tree,childId);
        zipGirisAdiniDogrula(name);
        String entryName=yol+name;
        if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){
          zip.putNextEntry(new ZipEntry(entryName+"/"));zip.closeEntry();
          zipOrtakKlasor(c,tree,child,entryName+"/",zip,toplam,derinlik+1);
        }else{
          InputStream in=c.getContentResolver().openInputStream(child);
          if(in==null)throw new IOException("Yedek dosyasi okunamadi: "+entryName);
          zip.putNextEntry(new ZipEntry(entryName));
          long n;
          try{n=kopyalaSinirli(in,zip,MAKS_YEDEK_KAYIT_BAYT);}finally{in.close();}
          zip.closeEntry();toplam[0]+=n;
          if(toplam[0]>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)throw new IOException("Arsivdeki dosyalarin toplami 128 MB sinirini asiyor");
        }
      }
    }finally{cur.close();}
  }

  private static void zipYerelKlasor(File root,File current,String entryRoot,ZipOutputStream zip,long[] toplam,int derinlik)throws Exception{
    if(derinlik>20)throw new IOException("Yerel yedek klasor derinligi sinirini asti");
    String rootPath=root.getCanonicalPath(),currentPath=current.getCanonicalPath();
    if(!currentPath.equals(rootPath)&&!currentPath.startsWith(rootPath+File.separator))
      throw new SecurityException("Yerel yedek klasoru kok dizin disina cikiyor");
    File[] items=current.listFiles();if(items==null)throw new IOException("Yedek klasoru okunamiyor: "+current.getAbsolutePath());
    Arrays.sort(items,new Comparator<File>(){public int compare(File a,File b){return a.getName().compareToIgnoreCase(b.getName());}});
    for(File item:items){
      if(++toplam[1]>10000)throw new IOException("Yedekte en fazla 10000 dosya/klasor olabilir");
      String name=item.getName();
      if(name.endsWith(".tmp")||name.endsWith(".hcb")||name.endsWith(".hca"))continue;
      zipGirisAdiniDogrula(name);
      String itemPath=item.getCanonicalPath();
      if(!itemPath.startsWith(rootPath+File.separator))
        throw new SecurityException("Yedeklenecek dosya kok klasor disina cikiyor: "+name);
      String entry=entryRoot+name;
      if(item.isDirectory()){
        zip.putNextEntry(new ZipEntry(entry+"/"));zip.closeEntry();
        zipYerelKlasor(root,item,entry+"/",zip,toplam,derinlik+1);
      }else if(item.isFile()){
        long expected=item.length();
        if(expected>MAKS_YEDEK_KAYIT_BAYT)throw new IOException("Yerel dosya 64 MB sinirini asiyor: "+name);
        InputStream in=new FileInputStream(item);
        zip.putNextEntry(new ZipEntry(entry));
        long copied;try{copied=kopyalaSinirli(in,zip,MAKS_YEDEK_KAYIT_BAYT);}finally{in.close();}
        zip.closeEntry();
        if(copied!=expected||item.length()!=expected)throw new IOException("Yedekleme sirasinda dosya degisti veya eksik okundu: "+name);
        toplam[0]+=copied;
        if(toplam[0]>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)throw new IOException("Yedeklenen toplam dosya boyutu 128 MB sinirini asiyor");
      }
    }
  }

  private long utf8BaytUzunlugu(String metin){
    long toplam=0;
    for(int i=0;i<metin.length();i++){
      char c=metin.charAt(i);
      if(c<=0x7f)toplam++;
      else if(c<=0x7ff)toplam+=2;
      else if(Character.isHighSurrogate(c)&&i+1<metin.length()&&Character.isLowSurrogate(metin.charAt(i+1))){toplam+=4;i++;}
      else toplam+=3;
      if(toplam>MAKS_YEDEK_KAYIT_BAYT)return toplam;
    }
    return toplam;
  }

  // ZIP akis halinde gecici dosyaya yazilir; tum arsiv byte[] olarak RAM'e alinmaz.
  private File yedekZipDosyasiniOlustur(String mesajlar) throws Exception {
    String txt=firebaseMetniniNormalizeEt(mesajlar==null?"":mesajlar);
    long txtBayt=utf8BaytUzunlugu(txt);
    if(txtBayt>MAKS_YEDEK_KAYIT_BAYT)throw new IOException("Mesaj yedegi 64 MB sinirini asiyor");
    File arsiv=File.createTempFile("haydutlar_hcb_",".zip",context.getCacheDir());
    ZipOutputStream zip=null;
    try{
      zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(arsiv)));
      zip.putNextEntry(new ZipEntry("Haydutlar Chat/"));zip.closeEntry();
      zip.putNextEntry(new ZipEntry("Haydutlar Chat - Mesajlar.txt"));
      java.io.Writer writer=new java.io.BufferedWriter(new java.io.OutputStreamWriter(zip,"UTF-8"));
      writer.write(txt);writer.flush();zip.closeEntry();
      Uri tree=haydutlarKokUri(context);
      long[] toplam={txtBayt,0};
      if(tree!=null){
        Uri root=haydutlarAltKlasoru(context);
        zipOrtakKlasor(context,tree,root,"Haydutlar Chat/",zip,toplam,0);
      }
      File localBase=context.getExternalFilesDir(null);
      if(localBase==null)localBase=context.getFilesDir();
      File localRoot=new File(localBase,"Haydutlar Chat");
      if(localRoot.isDirectory()){
        String[] included={"Resimler","Görseller","Videolar","İndirilen Dosyalar"};
        for(String folder:included){
          File dir=new File(localRoot,folder);
          if(dir.isDirectory()){
            zip.putNextEntry(new ZipEntry("Haydutlar Chat/Uygulama Dosyalari/"+folder+"/"));zip.closeEntry();
            zipYerelKlasor(localRoot,dir,"Haydutlar Chat/Uygulama Dosyalari/"+folder+"/",zip,toplam,0);
          }
        }
      }
      zip.close();zip=null;
      if(toplam[0]>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT||arsiv.length()>MAKS_YEDEK_GIRIS_BAYT)
        throw new IOException("Tam arsiv izin verilen 128 MB sinirini asiyor");
      return arsiv;
    }catch(Exception e){if(zip!=null)try{zip.close();}catch(Exception ignored){}if(arsiv.exists())arsiv.delete();throw e;}
  }

  private File hcbPaketDosyasiniOlustur(String mesajlar,String parola)throws Exception{
    File arsiv=null,paket=null;byte[] tuz=new byte[16],iv=new byte[12];
    try{
      arsiv=yedekZipDosyasiniOlustur(mesajlar);
      rastgele.nextBytes(tuz);rastgele.nextBytes(iv);
      paket=File.createTempFile("haydutlar_hcb_crypted_",".hcb",context.getCacheDir());
      FileOutputStream raw=new FileOutputStream(paket);
      try{
        raw.write("HCHAT02".getBytes("UTF-8"));raw.write(tuz);raw.write(iv);raw.flush();
        javax.crypto.CipherOutputStream encrypted=new javax.crypto.CipherOutputStream(raw,sifreciHcbV2(Cipher.ENCRYPT_MODE,parola,tuz,iv));
        InputStream zipIn=new BufferedInputStream(new FileInputStream(arsiv));
        try{kopyalaSinirli(zipIn,encrypted,MAKS_YEDEK_GIRIS_BAYT);}finally{zipIn.close();}
        encrypted.close();
      }catch(Exception e){try{raw.close();}catch(Exception ignored){}throw e;}
      File result=paket;paket=null;return result;
    }finally{
      Arrays.fill(tuz,(byte)0);Arrays.fill(iv,(byte)0);
      if(arsiv!=null&&arsiv.exists())arsiv.delete();
      if(paket!=null&&paket.exists())paket.delete();
    }
  }

  private void zipArsivYolunuDogrula(String ad)throws Exception{
    if(ad==null||!ad.startsWith("Haydutlar Chat/"))return;
    String relative=ad.substring("Haydutlar Chat/".length());
    if(relative.length()==0)return;
    boolean klasor=relative.endsWith("/");
    String temiz=klasor?relative.substring(0,relative.length()-1):relative;
    if(temiz.length()==0)return;
    String[] parcalar=temiz.split("/");
    if(parcalar.length==0||parcalar.length>20)throw new IOException("Arsiv klasor yolu gecersiz");
    for(String p:parcalar){
      if(p.length()==0||".".equals(p)||"..".equals(p)||p.indexOf('\\')>=0||p.indexOf(':')>=0)
        throw new IOException("Arsivde guvensiz dosya yolu algilandi");
      for(int i=0;i<p.length();i++)if(Character.isISOControl(p.charAt(i)))
        throw new IOException("Arsiv yolunda kontrol karakteri algilandi");
    }
    if(relative.startsWith("Uygulama Dosyalari/")){
      String local=relative.substring("Uygulama Dosyalari/".length());
      if(local.length()>0){
        File base=context.getExternalFilesDir(null);if(base==null)base=context.getFilesDir();
        File localRoot=new File(base,"Haydutlar Chat"),target=new File(localRoot,local);
        String rootPath=localRoot.getCanonicalPath(),targetPath=target.getCanonicalPath();
        if(!targetPath.equals(rootPath)&&!targetPath.startsWith(rootPath+File.separator))
          throw new SecurityException("Geri yukleme yolu uygulama klasoru disina cikiyor");
      }
    }else if(haydutlarKokUri(context)==null){
      throw new IOException("Ortak yedek klasoru secilmemis; geri yukleme icin klasor izni gerekli.");
    }
  }

  // HCB arsivini byte[] olarak RAM'e almadan iki geciste dogrular ve geri yukler.
  private void zipArsivYolunuGeriYukle(String ad,File veri)throws Exception{
    zipArsivYolunuDogrula(ad);
    if(ad==null||!ad.startsWith("Haydutlar Chat/"))return;
    String relative=ad.substring("Haydutlar Chat/".length());
    if(relative.length()==0)return;
    boolean klasor=relative.endsWith("/");
    String temiz=klasor?relative.substring(0,relative.length()-1):relative;
    if(temiz.length()==0)return;
    String[] parcalar=temiz.split("/");
    if(relative.startsWith("Uygulama Dosyalari/")){
      String local=relative.substring("Uygulama Dosyalari/".length());
      if(local.length()==0)return;
      File base=context.getExternalFilesDir(null);if(base==null)base=context.getFilesDir();
      File localRoot=new File(base,"Haydutlar Chat"),target=new File(localRoot,local);
      String rootPath=localRoot.getCanonicalPath(),targetPath=target.getCanonicalPath();
      if(!targetPath.equals(rootPath)&&!targetPath.startsWith(rootPath+File.separator))
        throw new SecurityException("Geri yukleme yolu uygulama klasoru disina cikiyor");
      if(klasor){if(!target.exists()&&!target.mkdirs())throw new IOException("Yerel yedek klasoru olusturulamadi");return;}
      if(veri==null||!veri.isFile()||veri.length()>MAKS_YEDEK_KAYIT_BAYT)
        throw new IOException("Geri yuklenecek yerel dosya gecersiz");
      dosyayiAtomikKopyala(veri,target,MAKS_YEDEK_KAYIT_BAYT);
      return;
    }
    if(haydutlarKokUri(context)==null)throw new IOException("Ortak yedek klasoru secilmemis; geri yukleme icin klasor izni gerekli.");
    String[] dizinler=klasor?parcalar:Arrays.copyOf(parcalar,parcalar.length-1);
    Uri parent=haydutlarAltKlasoru(context,dizinler);
    if(klasor)return;
    if(veri==null||!veri.isFile()||veri.length()>MAKS_YEDEK_KAYIT_BAYT)
      throw new IOException("Geri yuklenecek ortak dosya gecersiz");
    String adDosya=parcalar[parcalar.length-1];
    String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(adDosya);
    String mime=ext==null?null:android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.ROOT));
    Uri hedef=dosyaBulVeyaOlustur(context,haydutlarKokUri(context),parent,adDosya,mime==null?"application/octet-stream":mime);
    haydutlarIcerikDosyaYaz(context,hedef,veri,MAKS_YEDEK_KAYIT_BAYT);
  }


  // HCB coklu dosya geri yukleme islemi: once tum girdiler hazirlanir ve mevcut hedefler
  // snapshot olarak korunur; herhangi bir commit basarisiz olursa onceki hedefler ters sirada geri alinir.
  private static final class HcbGeriYuklemeDosyasi {
    String arsivYolu;
    File staged;
    File yerelHedef;
    Uri ortakKlasor;
    Uri ortakHedef;
    String dosyaAdi;
    String mime;
    File snapshot;
    boolean hedefVardi;
    boolean denendi;
    boolean yeniOrtakDosya;
    boolean kurtarmaGerekli;
  }
  private Uri hcbOrtakDosyaBul(Uri tree,Uri parent,String ad)throws Exception{
    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(parent));
    Cursor cur=null;
    try{
      cur=context.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
      if(cur==null)throw new IOException("Ortak yedek hedef klasoru listelenemedi");
      while(cur.moveToNext()){
        if(ad.equals(cur.getString(1))&&!DocumentsContract.Document.MIME_TYPE_DIR.equals(cur.getString(2)))
          return DocumentsContract.buildDocumentUriUsingTree(tree,cur.getString(0));
      }
      return null;
    }finally{if(cur!=null)cur.close();}
  }
  private HcbGeriYuklemeDosyasi hcbGeriYuklemeHedefiniHazirla(String ad,File staged)throws Exception{
    zipArsivYolunuDogrula(ad);
    if(ad==null||!ad.startsWith("Haydutlar Chat/"))return null;
    String relative=ad.substring("Haydutlar Chat/".length());
    if(relative.length()==0||relative.endsWith("/"))return null;
    String[] parts=relative.split("/");
    HcbGeriYuklemeDosyasi item=new HcbGeriYuklemeDosyasi();
    item.arsivYolu=ad;item.staged=staged;
    if(relative.startsWith("Uygulama Dosyalari/")){
      String local=relative.substring("Uygulama Dosyalari/".length());
      if(local.length()==0)return null;
      File base=context.getExternalFilesDir(null);if(base==null)base=context.getFilesDir();
      File root=new File(base,"Haydutlar Chat");
      File target=new File(root,local);
      String rootPath=root.getCanonicalPath(),targetPath=target.getCanonicalPath();
      if(!targetPath.startsWith(rootPath+File.separator))throw new SecurityException("HCB yerel hedefi kok klasor disina cikiyor");
      item.yerelHedef=target;
      item.hedefVardi=target.exists();
      if(item.hedefVardi&&!target.isFile())throw new IOException("Geri yukleme hedefi normal dosya degil: "+ad);
      return item;
    }
    Uri tree=haydutlarKokUri(context);
    if(tree==null)throw new IOException("Ortak yedek klasoru secilmemis; geri yukleme icin klasor izni gerekli.");
    String[] dirs=Arrays.copyOf(parts,parts.length-1);
    item.ortakKlasor=haydutlarAltKlasoru(context,dirs);
    item.dosyaAdi=parts[parts.length-1];
    String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(item.dosyaAdi);
    String mime=ext==null?null:android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.ROOT));
    item.mime=mime==null?"application/octet-stream":mime;
    item.ortakHedef=hcbOrtakDosyaBul(tree,item.ortakKlasor,item.dosyaAdi);
    item.hedefVardi=item.ortakHedef!=null;
    return item;
  }
  private static File hcbKurtarmaKlasoru(Context c){return new File(c.getNoBackupFilesDir(),"hcb_recovery");}
  private boolean hcbSnapshotYoluGuvenli(File snap)throws IOException{
    if(snap==null)return false;
    String path=snap.getCanonicalPath();
    File[] roots=new File[]{hcbKurtarmaKlasoru(context),new File(context.getFilesDir(),"hcb_recovery")};
    for(File root:roots){String base=root.getCanonicalPath();if(path.startsWith(base+File.separator))return true;}
    return false;
  }
  private long hcbSnapshotHedefiniAl(HcbGeriYuklemeDosyasi item,long kalan)throws Exception{
    if(!item.hedefVardi)return 0L;
    File recoveryDir=hcbKurtarmaKlasoru(context);
    if(!recoveryDir.exists()&&!recoveryDir.mkdirs())throw new IOException("HCB kurtarma klasoru olusturulamadi");
    item.snapshot=File.createTempFile("hcb_rollback_"," .snapshot".trim(),recoveryDir);
    InputStream in=null;FileOutputStream out=null;long n=0;
    try{
      if(item.yerelHedef!=null){
        if(item.yerelHedef.length()>kalan)throw new IOException("HCB geri alma kopyalari toplam 128 MB sinirini asiyor");
        in=new FileInputStream(item.yerelHedef);
      }else{
        Cursor meta=null;
        try{
          meta=context.getContentResolver().query(item.ortakHedef,null,null,null,null);
          if(meta==null||!meta.moveToFirst())throw new IOException("Mevcut ortak hedef bilgisi okunamadi; HCB geri yukleme iptal edildi");
          int ix=meta.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
          if(ix<0)ix=meta.getColumnIndex(OpenableColumns.SIZE);
          long size=(ix<0||meta.isNull(ix))?-1L:meta.getLong(ix);
          if(size>kalan)throw new IOException("HCB geri alma kopyalari toplam 128 MB sinirini asiyor");
        }finally{if(meta!=null)meta.close();}
        in=context.getContentResolver().openInputStream(item.ortakHedef);
        if(in==null)throw new IOException("Mevcut ortak dosya geri alma icin okunamadi");
      }
      out=new FileOutputStream(item.snapshot);
      n=kopyalaSinirli(in,out,kalan);
      out.flush();out.getFD().sync();
      return n;
    }finally{if(in!=null)in.close();if(out!=null)out.close();}
  }
  private void hcbGeriYuklemeCommit(HcbGeriYuklemeDosyasi item)throws Exception{
    item.denendi=true;
    if(item.yerelHedef!=null){
      dosyayiAtomikKopyala(item.staged,item.yerelHedef,MAKS_YEDEK_KAYIT_BAYT);
      return;
    }
    if(item.ortakHedef==null){
      item.ortakHedef=DocumentsContract.createDocument(context.getContentResolver(),item.ortakKlasor,item.mime,item.dosyaAdi);
      if(item.ortakHedef==null)throw new IOException("Ortak geri yukleme dosyasi olusturulamadi: "+item.dosyaAdi);
      item.yeniOrtakDosya=true;
    }
    haydutlarIcerikDosyaYaz(context,item.ortakHedef,item.staged,MAKS_YEDEK_KAYIT_BAYT);
  }
  private void hcbGeriYuklemeGeriAl(HcbGeriYuklemeDosyasi item)throws Exception{
    if(!item.denendi)return;
    if(item.yerelHedef!=null){
      if(item.hedefVardi){
        if(item.snapshot==null||!item.snapshot.isFile())throw new IOException("Yerel geri alma kopyasi bulunamadi: "+item.arsivYolu);
        dosyayiAtomikKopyala(item.snapshot,item.yerelHedef,MAKS_YEDEK_GIRIS_BAYT);
      }else if(item.yerelHedef.exists()&&!item.yerelHedef.delete()){
        throw new IOException("Yeni yerel dosya geri alma sirasinda silinemedi: "+item.arsivYolu);
      }
      return;
    }
    if(item.ortakHedef==null)return;
    if(item.hedefVardi){
      if(item.snapshot==null||!item.snapshot.isFile())throw new IOException("Ortak geri alma kopyasi bulunamadi: "+item.arsivYolu);
      haydutlarIcerikDosyaYaz(context,item.ortakHedef,item.snapshot,MAKS_YEDEK_GIRIS_BAYT);
    }else{
      if(!hcbOrtakHedefSil(item.ortakHedef))
        throw new IOException("Yeni ortak dosya geri alma sirasinda silinemedi: "+item.arsivYolu);
    }
  }
  private boolean hcbOrtakHedefSil(Uri target)throws Exception{
    if(target==null)throw new IOException("HCB ortak hedef URI eksik");
    int deleted=context.getContentResolver().delete(target,null,null);
    if(deleted>0)return true;
    Cursor verify=null;
    try{
      verify=context.getContentResolver().query(target,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID},null,null,null);
      if(verify==null)throw new IOException("SAF saglayicisi silme sonucunu dogrulayamadi");
      return !verify.moveToFirst();
    }catch(FileNotFoundException e){return true;}
    finally{if(verify!=null)verify.close();}
  }
  private static byte[] hcbKurtarmaKaydiniOku(File file,int limit)throws IOException{
    if(file==null||!file.isFile()||limit<1||file.length()>limit)throw new IOException("HCB kurtarma kaydi boyut sinirini asti");
    ByteArrayOutputStream out=new ByteArrayOutputStream();InputStream in=new FileInputStream(file);
    try{byte[] b=new byte[4096];int n;long total=0;
      while((n=in.read(b))!=-1){total+=n;if(total>limit)throw new IOException("HCB kurtarma kaydi boyut sinirini asti");out.write(b,0,n);}
      return out.toByteArray();
    }finally{in.close();}
  }
  private void hcbKurtarmaKaydiniSakla(HcbGeriYuklemeDosyasi item,Exception hata){
    try{
      if(item.hedefVardi&&(item.snapshot==null||!item.snapshot.isFile()))
        throw new IOException("Mevcut hedef icin HCB kurtarma snapshot dosyasi yok");
      File recoveryDir=hcbKurtarmaKlasoru(context);
      if(!recoveryDir.exists()&&!recoveryDir.mkdirs())throw new IOException("HCB kurtarma klasoru olusturulamadi");
      SharedPreferences p=context.getSharedPreferences("haydutlar_hcb_recovery",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("pending","[]"));JSONObject j=new JSONObject();
      String id=UUID.randomUUID().toString();
      j.put("id",id);j.put("archivePath",item.arsivYolu);
      j.put("snapshot",item.snapshot==null?"":item.snapshot.getAbsolutePath());j.put("hadTarget",item.hedefVardi);
      j.put("localTarget",item.yerelHedef==null?"":item.yerelHedef.getAbsolutePath());
      j.put("sharedTarget",item.ortakHedef==null?"":item.ortakHedef.toString());
      j.put("created",System.currentTimeMillis());j.put("error",hata==null?"":hata.getClass().getSimpleName());
      File sidecar=new File(recoveryDir,"hcb_recovery_"+id+".json");
      File sideTmp=File.createTempFile("hcb_record_"," .tmp".trim(),recoveryDir);
      try{
        FileOutputStream sideOut=new FileOutputStream(sideTmp);
        try{sideOut.write(j.toString().getBytes("UTF-8"));sideOut.flush();sideOut.getFD().sync();}finally{sideOut.close();}
        if(!sideTmp.renameTo(sidecar))throw new IOException("HCB yan kurtarma kaydi atomik kaydedilemedi");
      }finally{if(sideTmp.exists())sideTmp.delete();}
      a.put(j);
      if(!p.edit().putString("pending",a.toString()).commit())
        android.util.Log.e("HaydutlarChat","HCB SharedPreferences kaydi yazilamadi; yan kurtarma kaydi korunuyor");
      item.kurtarmaGerekli=true;
    }catch(Exception kayitHatasi){
      item.kurtarmaGerekli=true;
      android.util.Log.e("HaydutlarChat","HCB kurtarma kaydi yazilamadi; kurtarma verisi korunuyor: "+
        (item.snapshot==null?"silme islemi":item.snapshot.getAbsolutePath()),kayitHatasi);
    }
  }
  @SimpleFunction(description="Başarısız HCB geri alma işlemlerinden kalan kurtarma kayıtlarını listeler. Yeni snapshot ve yan kayıtlar Android bulut yedeğine alınmayan uygulama özel alanında tutulur; eski kayıtlar da okunur.")
  public String HcbKurtarmaKayitlariniGetir(){
    JSONArray merged=new JSONArray();
    try{
      JSONArray stored=new JSONArray(context.getSharedPreferences("haydutlar_hcb_recovery",Context.MODE_PRIVATE).getString("pending","[]"));
      for(int i=0;i<stored.length();i++){JSONObject item=stored.optJSONObject(i);if(item!=null)merged.put(item);}
    }catch(Exception e){android.util.Log.e("HaydutlarChat","HCB SharedPreferences kurtarma kaydi bozuk; yan kayitlar taranacak",e);}
    try{
      java.util.HashSet<String> ids=new java.util.HashSet<String>();
      for(int i=0;i<merged.length();i++){JSONObject x=merged.optJSONObject(i);if(x!=null)ids.add(x.optString("id",""));}
      File[] dirs=new File[]{hcbKurtarmaKlasoru(context),new File(context.getFilesDir(),"hcb_recovery")};
      for(File dir:dirs){
        File[] sidecars=dir.listFiles();
        if(sidecars==null)continue;
        for(File side:sidecars){
          if(!side.isFile()||!side.getName().endsWith(".json"))continue;
          try{byte[] data=hcbKurtarmaKaydiniOku(side,64*1024);JSONObject item=new JSONObject(new String(data,"UTF-8"));
            String id=item.optString("id","");if(id.length()>0&&ids.add(id))merged.put(item);
          }catch(Exception e){android.util.Log.e("HaydutlarChat","HCB yan kurtarma kaydi okunamadi: "+side.getName(),e);}
        }
      }
    }catch(Exception e){android.util.Log.e("HaydutlarChat","HCB yan kurtarma klasoru taranamadi",e);}
    return merged.toString();
  }
  @SimpleFunction(description="Daha önce SAF sağlayıcısı erişilemediği için tamamlanamayan HCB geri alma işlemlerini yeniden dener. Sağlayıcı ve klasör izni erişilebilir olmalıdır; başarılı kayıtlar temizlenir.")
  public int HcbKurtarmaKopyalariniYenidenUygula(){
    synchronized(hcaIslemKilidi){
      SharedPreferences p=context.getSharedPreferences("haydutlar_hcb_recovery",Context.MODE_PRIVATE);
      JSONArray old;
      try{old=new JSONArray(HcbKurtarmaKayitlariniGetir());}catch(Exception e){return 0;}
      JSONArray keep=new JSONArray();int restored=0;
      for(int i=0;i<old.length();i++){
        JSONObject j=old.optJSONObject(i);if(j==null)continue;
        String recoveryId=j.optString("id","");
        if(!recoveryId.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")){keep.put(j);continue;}
        String snapshotPath=j.optString("snapshot","");
        File snap=snapshotPath.length()==0?null:new File(snapshotPath);
        try{
          boolean hadTarget=j.optBoolean("hadTarget",false);
          if(hadTarget){
            if(snap==null)throw new SecurityException("HCB snapshot yolu eksik");
            snap=snap.getCanonicalFile();
            if(!hcbSnapshotYoluGuvenli(snap)||!snap.isFile())
              throw new SecurityException("HCB snapshot dosyasi guvenli kurtarma klasoru disinda veya eksik");
          }else if(snap!=null){
            snap=snap.getCanonicalFile();
            if(!hcbSnapshotYoluGuvenli(snap))throw new SecurityException("HCB snapshot yolu guvenli kurtarma klasoru disinda");
          }
          String local=j.optString("localTarget","");
          if(local.length()>0){
            File base=context.getExternalFilesDir(null);if(base==null)base=context.getFilesDir();
            File localRoot=new File(base,"Haydutlar Chat").getCanonicalFile();
            File target=new File(local).getCanonicalFile();
            if(!target.getCanonicalPath().startsWith(localRoot.getCanonicalPath()+File.separator)||target.isDirectory())
              throw new SecurityException("HCB yerel kurtarma hedefi izin verilen klasor disinda");
            if(hadTarget)dosyayiAtomikKopyala(snap,target,MAKS_YEDEK_GIRIS_BAYT);
            else if(target.exists()&&!target.delete())throw new IOException("Yeni yerel hedef silinemedi");
          }else{
            String uriText=j.optString("sharedTarget","");
            if(uriText.length()==0)throw new IOException("SAF hedef URI kaydi yok");
            Uri target=Uri.parse(uriText),tree=haydutlarKokUri(context);
            if(tree==null||!DocumentsContract.isDocumentUri(context,target)||!DocumentsContract.isTreeUri(target)||
               !tree.getAuthority().equals(target.getAuthority())||
               !DocumentsContract.getTreeDocumentId(tree).equals(DocumentsContract.getTreeDocumentId(target)))
              throw new SecurityException("HCB ortak kurtarma URI secili SAF agacinin disinda");
            if(hadTarget)haydutlarIcerikDosyaYaz(context,target,snap,MAKS_YEDEK_GIRIS_BAYT);
            else if(!hcbOrtakHedefSil(target))throw new IOException("Yeni ortak hedef silinemedi");
          }
          restored++;
        }catch(Exception e){keep.put(j);android.util.Log.e("HaydutlarChat","HCB kurtarma yeniden denemesi basarisiz: "+j.optString("archivePath"),e);}
      }
      if(!p.edit().putString("pending",keep.toString()).commit())return 0;
      java.util.HashSet<String> pendingIds=new java.util.HashSet<String>();
      for(int i=0;i<keep.length();i++){JSONObject item=keep.optJSONObject(i);if(item!=null)pendingIds.add(item.optString("id",""));}
      for(int i=0;i<old.length();i++){
        JSONObject item=old.optJSONObject(i);if(item==null||pendingIds.contains(item.optString("id","")))continue;
        String snapshotPath=item.optString("snapshot","");
        try{
          if(snapshotPath.length()>0){
            File snap=new File(snapshotPath).getCanonicalFile();
            if(hcbSnapshotYoluGuvenli(snap)&&snap.exists()&&!snap.delete())
              android.util.Log.w("HaydutlarChat","HCB kurtarma snapshot'i temizlenemedi: "+snap.getAbsolutePath());
          }
          for(File dir:new File[]{hcbKurtarmaKlasoru(context),new File(context.getFilesDir(),"hcb_recovery")}){
            File sidecar=new File(dir,"hcb_recovery_"+item.optString("id","")+".json");
            if(sidecar.exists()&&!sidecar.delete())android.util.Log.w("HaydutlarChat","HCB yan kurtarma kaydi temizlenemedi: "+sidecar.getAbsolutePath());
          }
        }catch(Exception temizleme){android.util.Log.w("HaydutlarChat","HCB kurtarma gecici dosyalari guvenli sekilde temizlenemedi",temizleme);}
      }
      return restored;
    }
  }

  private void hcbArsivDosyalariniUygula(ArrayList<HcbGeriYuklemeDosyasi> items)throws Exception{
    long snapshotToplam=0L;
    boolean geriAlmaBasarisiz=false;
    try{
      for(HcbGeriYuklemeDosyasi item:items){
        long n=hcbSnapshotHedefiniAl(item,MAKS_YEDEK_TOPLAM_ACILMIS_BAYT-snapshotToplam);
        snapshotToplam+=n;
        if(snapshotToplam>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)
          throw new IOException("HCB geri alma kopyalari toplam 128 MB sinirini asiyor");
      }
      try{
        for(HcbGeriYuklemeDosyasi item:items)hcbGeriYuklemeCommit(item);
      }catch(Exception commitHatasi){
        for(int i=items.size()-1;i>=0;i--){
          HcbGeriYuklemeDosyasi item=items.get(i);
          if(!item.denendi)continue;
          try{hcbGeriYuklemeGeriAl(item);}
          catch(Exception geriAlmaHatasi){
            geriAlmaBasarisiz=true;
            hcbKurtarmaKaydiniSakla(item,geriAlmaHatasi);
            commitHatasi.addSuppressed(geriAlmaHatasi);
            android.util.Log.e("HaydutlarChat","HCB geri alma basarisiz; kurtarma snapshot'i korunuyor: "+
              (item.snapshot==null?"yok":item.snapshot.getAbsolutePath()),geriAlmaHatasi);
          }
        }
        throw commitHatasi;
      }
    }finally{
      for(HcbGeriYuklemeDosyasi item:items){
        // Geri alma basarisizsa tek kurtarma kopyasini silme; kullanici/gelistirici
        // cihazdaki cache snapshot'ini inceleyip elle kurtarma yapabilsin.
        if(!item.kurtarmaGerekli&&item.snapshot!=null&&item.snapshot.exists())item.snapshot.delete();
        if(item.staged!=null&&item.staged.exists())item.staged.delete();
      }
    }
  }

  private String yedekZipOku(File arsiv)throws Exception{
    java.util.zip.ZipFile z=new java.util.zip.ZipFile(arsiv);
    String txt=null,json=null;boolean ortakKlasorGerekli=false;
    long toplam=0;int adet=0;
    java.util.HashSet<String> yollar=new java.util.HashSet<String>();
    java.util.HashSet<String> normalizeYollar=new java.util.HashSet<String>();
    try{
      java.util.Enumeration<? extends ZipEntry> entries=z.entries();
      while(entries.hasMoreElements()){
        ZipEntry entry=entries.nextElement();
        if(++adet>10000)throw new IOException("Yedekte en fazla 10000 dosya/klasor olabilir");
        String ad=entry.getName();zipArsivYolunuDogrula(ad);
        if(ad!=null){
          if(!yollar.add(ad))throw new IOException("Yedekte ayni ZIP yolu birden fazla kez kullanilmis");
          String collision=ad.endsWith("/")?ad.substring(0,ad.length()-1):ad;
          collision=java.text.Normalizer.normalize(collision,java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
          if(!normalizeYollar.add(collision))throw new IOException("Yedekte buyuk/kucuk harf veya Unicode normalizasyonu cakisan ZIP yolları var");
        }
        if(ad!=null&&ad.startsWith("Haydutlar Chat/")&&!ad.startsWith("Haydutlar Chat/Uygulama Dosyalari/"))ortakKlasorGerekli=true;
        InputStream in=z.getInputStream(entry);
        try{
          if("Haydutlar Chat.txt".equals(ad)||"Haydutlar Chat - Mesajlar.txt".equals(ad)||(ad!=null&&ad.endsWith("/Mesajlar/Haydutlar Chat.txt"))||"Haydutlar Chat.json".equals(ad)){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            long n=kopyalaSinirli(in,data,MAKS_YEDEK_KAYIT_BAYT);toplam+=n;
            if(toplam>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)throw new IOException("Yedek arsivinin acilmis icerigi 128 MB sinirini asiyor");
            String value=data.toString("UTF-8");
            if("Haydutlar Chat.json".equals(ad))json=value;else txt=value;
          }else{
            byte[] buffer=new byte[8192];int n;long entryBytes=0;
            while((n=in.read(buffer))!=-1){
              entryBytes+=n;toplam+=n;
              if(entryBytes>MAKS_YEDEK_KAYIT_BAYT||toplam>MAKS_YEDEK_TOPLAM_ACILMIS_BAYT)
                throw new IOException("Yedek arsivinin acilmis icerigi izin verilen boyutu asiyor");
            }
          }
        }finally{in.close();}
      }
      if(txt==null&&json==null)throw new IOException("ZIP icinde TXT veya JSON yedegi bulunamadi");
      if(ortakKlasorGerekli&&haydutlarKokUri(context)==null)
        throw new IOException("Ortak yedek klasoru secilmemis; geri yukleme icin klasor izni gerekli.");
      // Ikinci gecis: once tum dosyalar cache'e stage edilir; sonra tum mevcut hedeflerin
      // geri alma kopyalari alinip commit edilir. Bir hedef yazilamazsa onceki dosyalar geri yuklenir.
      ArrayList<HcbGeriYuklemeDosyasi> stagedItems=new ArrayList<HcbGeriYuklemeDosyasi>();
      try{
        entries=z.entries();
        while(entries.hasMoreElements()){
          ZipEntry entry=entries.nextElement();
          if(entry.isDirectory())continue;
          File staged=File.createTempFile("hcb_entry_"," .tmp".trim(),context.getCacheDir());
          boolean keep=false;
          try{
            InputStream in=z.getInputStream(entry);FileOutputStream out=new FileOutputStream(staged);
            long written;
            try{written=kopyalaSinirli(in,out,MAKS_YEDEK_KAYIT_BAYT);out.flush();out.getFD().sync();}
            finally{try{in.close();}finally{out.close();}}
            if(written<0||(entry.getSize()>=0&&written!=entry.getSize()))
              throw new IOException("ZIP girdisi eksik veya degismis: "+entry.getName());
            HcbGeriYuklemeDosyasi item=hcbGeriYuklemeHedefiniHazirla(entry.getName(),staged);
            if(item!=null){stagedItems.add(item);keep=true;}
          }finally{if(!keep&&staged.exists())staged.delete();}
        }
        hcbArsivDosyalariniUygula(stagedItems);
      }catch(Exception restoreHatasi){
        for(HcbGeriYuklemeDosyasi item:stagedItems)
          if(item.staged!=null&&item.staged.exists())item.staged.delete();
        throw restoreHatasi;
      }
      return firebaseMetniniNormalizeEt(txt!=null?txt:json);
    }finally{z.close();}
  }

  // ORTAK ANDROID DOSYA ALANI: kullanicinin sectigi Haydutlar Chat kok klasoru.
  private static File haydutlarYerelKlasoru(Context c, String... parcalar) throws IOException {
    File root = c.getExternalFilesDir(null);
    if (root == null) root = c.getFilesDir();
    File current = new File(root, "Haydutlar Chat");
    if (!current.exists() && !current.mkdirs()) throw new IOException("Haydutlar Chat ana klasoru olusturulamadi");
    for (String parca : parcalar) {
      current = new File(current, parca);
      if (!current.exists() && !current.mkdirs()) throw new IOException("Klasor olusturulamadi: " + parca);
      if (!current.isDirectory()) throw new IOException("Klasor yolu gecersiz: " + parca);
    }
    return current;
  }
  private static File haydutlarBenzersizDosya(File klasor, String ad) {
    File hedef = new File(klasor, ad);
    if (!hedef.exists()) return hedef;
    int nokta = ad.lastIndexOf('.');
    String govde = nokta > 0 ? ad.substring(0, nokta) : ad;
    String uzanti = nokta > 0 ? ad.substring(nokta) : "";
    for (int n = 1; n < 10000; n++) {
      hedef = new File(klasor, govde + "_" + n + uzanti);
      if (!hedef.exists()) return hedef;
    }
    return new File(klasor, System.currentTimeMillis() + "_" + ad);
  }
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
  private static boolean haydutlarSecilenAgacHaydutlarKokuMu(Context c,Uri tree){
    Cursor cur=null;
    try{
      Uri rootDoc=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
      cur=c.getContentResolver().query(rootDoc,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null);
      return cur!=null&&cur.moveToFirst()&&"Haydutlar Chat".equalsIgnoreCase(cur.getString(0));
    }catch(Exception e){return false;}finally{if(cur!=null)cur.close();}
  }
  private static Uri haydutlarAltKlasoru(Context c,String... parcalar)throws Exception{
    Uri tree=haydutlarKokUri(c);if(tree==null)throw new IOException("Haydutlar Chat ana klasoru secilmedi");
    Uri rootDoc=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
    Uri current=haydutlarSecilenAgacHaydutlarKokuMu(c,tree)?rootDoc:
      klasorBulVeyaOlustur(c,tree,rootDoc,"Haydutlar Chat");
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
    ContentResolver cr=c.getContentResolver();
    byte[] eski=null;boolean eskiVardi=false;
    Cursor meta=null;
    try{
      meta=cr.query(hedef,null,null,null,null);
      if(meta==null||!meta.moveToFirst())throw new IOException("Hedef dosya bilgisi okunamadi; guvenli yazma iptal edildi");
      eskiVardi=true;
      int sizeIndex=meta.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
      if(sizeIndex<0)sizeIndex=meta.getColumnIndex(android.provider.OpenableColumns.SIZE);
      long boyut=(sizeIndex<0||meta.isNull(sizeIndex))?-1L:meta.getLong(sizeIndex);
      if(boyut>MAKS_YEDEK_GIRIS_BAYT)throw new IOException("Mevcut dosya 128 MB geri alma sinirini asiyor; guvenli yazma iptal edildi");
      InputStream oldIn=cr.openInputStream(hedef);
      if(oldIn==null)throw new IOException("Mevcut dosya guvenli geri alma icin okunamadi");
      ByteArrayOutputStream oldBytes=new ByteArrayOutputStream();
      try{kopyalaSinirli(oldIn,oldBytes,MAKS_YEDEK_GIRIS_BAYT);}finally{oldIn.close();}
      eski=oldBytes.toByteArray();
      if(boyut>=0&&eski.length!=boyut)throw new IOException("Mevcut dosya boyutu dogrulanamadi; guvenli yazma iptal edildi");
    }finally{if(meta!=null)meta.close();}
    OutputStream out=null;
    try{
      out=cr.openOutputStream(hedef,"wt");
      if(out==null)throw new IOException("Ortak depolama dosyasi acilamadi");
      out.write(veri);out.flush();out.close();out=null;
    }catch(Exception yazmaHatasi){
      if(out!=null){try{out.close();}catch(Exception kapatma){yazmaHatasi.addSuppressed(kapatma);}out=null;}
      try{
        if(eskiVardi){
          OutputStream geri=cr.openOutputStream(hedef,"wt");
          if(geri==null)throw new IOException("Eski dosya geri acilamadi");
          try{geri.write(eski==null?new byte[0]:eski);geri.flush();}finally{geri.close();}
        }else{
          if(cr.delete(hedef,null,null)<=0)throw new IOException("Yarim ortak depolama dosyasi silinemedi");
        }
      }catch(Exception geriHatasi){yazmaHatasi.addSuppressed(geriHatasi);}
      throw yazmaHatasi;
    }finally{
      if(out!=null)try{out.close();}catch(Exception ignored){}
      if(eski!=null)Arrays.fill(eski,(byte)0);
    }
  }
  private static void haydutlarIcerikDosyaYaz(Context c,Uri hedef,File kaynak,long max)throws Exception{
    ContentResolver cr=c.getContentResolver();Cursor meta=null;File yedek=null;
    try{
      try{
        meta=cr.query(hedef,null,null,null,null);
        if(meta==null||!meta.moveToFirst())throw new IOException("Hedef dosya bilgisi okunamadi; guvenli yazma iptal edildi");
        int ix=meta.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
        if(ix<0)ix=meta.getColumnIndex(android.provider.OpenableColumns.SIZE);
        long boyut=(ix<0||meta.isNull(ix))?-1L:meta.getLong(ix);
        if(boyut>MAKS_YEDEK_GIRIS_BAYT)throw new IOException("Mevcut hedef 128 MB geri alma sinirini asiyor");
        yedek=File.createTempFile(".haydut_uri_geri_","tmp",c.getCacheDir());
        InputStream eskiIn=cr.openInputStream(hedef);if(eskiIn==null)throw new IOException("Mevcut hedef geri alma icin okunamadi");
        FileOutputStream eskiOut=new FileOutputStream(yedek);
        try{kopyalaSinirli(eskiIn,eskiOut,MAKS_YEDEK_GIRIS_BAYT);eskiOut.flush();eskiOut.getFD().sync();}
        finally{try{eskiIn.close();}finally{eskiOut.close();}}
        if(boyut>=0&&yedek.length()!=boyut)throw new IOException("Mevcut hedef boyutu dogrulanamadi");
      }finally{if(meta!=null)meta.close();}
      OutputStream out=null;InputStream in=null;
      try{
        in=new FileInputStream(kaynak);out=cr.openOutputStream(hedef,"wt");
        if(out==null)throw new IOException("Ortak depolama hedefi acilamadi");
        kopyalaSinirli(in,out,max);out.flush();out.close();out=null;in.close();in=null;
        Cursor verify=null;
        try{
          verify=cr.query(hedef,null,null,null,null);
          if(verify!=null&&verify.moveToFirst()){
            int ix=verify.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
            if(ix<0)ix=verify.getColumnIndex(android.provider.OpenableColumns.SIZE);
            if(ix>=0&&!verify.isNull(ix)&&verify.getLong(ix)!=kaynak.length())
              throw new IOException("Ortak depolama kopyasi boyut dogrulamasindan gecemedi");
          }
        }finally{if(verify!=null)verify.close();}
      }catch(Exception yazmaHatasi){
        if(in!=null)try{in.close();}catch(Exception kapatma){yazmaHatasi.addSuppressed(kapatma);}
        if(out!=null)try{out.close();}catch(Exception kapatma){yazmaHatasi.addSuppressed(kapatma);}
        try{
          if(yedek==null)throw new IOException("Geri alma kopyasi bulunamadi");
          InputStream geriIn=new FileInputStream(yedek);OutputStream geriOut=cr.openOutputStream(hedef,"wt");
          if(geriOut==null)throw new IOException("Eski hedef geri acilamadi");
          try{kopyalaSinirli(geriIn,geriOut,MAKS_YEDEK_GIRIS_BAYT);geriOut.flush();}
          finally{try{geriIn.close();}finally{geriOut.close();}}
        }catch(Exception geriHatasi){yazmaHatasi.addSuppressed(geriHatasi);}
        throw yazmaHatasi;
      }
    }finally{if(yedek!=null&&yedek.exists())yedek.delete();}
  }
  private static String indirmeKategorisi(String ad,String mime){
    String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(ad==null?"":ad);ext=ext==null?"":ext.toLowerCase(Locale.ROOT);
    if(mime!=null&&mime.startsWith("image/"))return "Resimler";
    if(mime!=null&&mime.startsWith("video/"))return "Videolar";
    if("zip".equals(ext)||"rar".equals(ext)||"7z".equals(ext)||"tar".equals(ext)||"gz".equals(ext))return "Arşivler";
    if(mime!=null&&(mime.startsWith("text/")||mime.contains("pdf")||mime.contains("officedocument")||mime.contains("msword")))return "Belgeler";
    return "Diğer Dosyalar";
  }
  @SimpleFunction(description="Haydutlar Chat ortak klasörünün görünen kök yolunu verir. Android 10+ cihazlarda bu metin doğrudan dosya erişim izni değildir; içerik URI kullanın.")
  public String HaydutlarKlasorKonumunuGetir(){return new File(Environment.getExternalStorageDirectory(),"Haydutlar Chat").getAbsolutePath();}

  private String indirilenDosyayiOrtakDepolamayaKaydet(File kaynak,String ad,String mime,String kategori)throws Exception{
    if(kaynak==null||!kaynak.isFile()||kaynak.length()>64L*1024L*1024L)
      throw new IOException("Indirilen dosya yok veya 64 MB sinirini asiyor");
    if(mime==null||mime.length()==0)mime="application/octet-stream";
    if(Build.VERSION.SDK_INT>=29){
      ContentValues values=new ContentValues();
      values.put(MediaStore.MediaColumns.DISPLAY_NAME,ad);
      values.put(MediaStore.MediaColumns.MIME_TYPE,mime);
      values.put(MediaStore.MediaColumns.RELATIVE_PATH,"Haydutlar Chat/İndirilen Dosyalar/"+kategori+"/");
      values.put(MediaStore.MediaColumns.IS_PENDING,1);
      Uri uri=context.getContentResolver().insert(MediaStore.Files.getContentUri("external"),values);
      if(uri==null)throw new IOException("Ortak indirme klasorunde dosya olusturulamadi");
      InputStream in=null;OutputStream out=null;
      try{
        in=new BufferedInputStream(new FileInputStream(kaynak));
        out=context.getContentResolver().openOutputStream(uri,"w");
        if(out==null)throw new IOException("Ortak indirme dosyasi yazmaya acilamadi");
        long kopyalanan=kopyalaSinirli(in,out,64L*1024L*1024L);
        if(kopyalanan<=0||kopyalanan!=kaynak.length())throw new IOException("Indirilen dosya eksik veya bos");
        out.flush();
        if(out instanceof FileOutputStream)((FileOutputStream)out).getFD().sync();
        out.close();out=null;in.close();in=null;
        ContentValues ready=new ContentValues();ready.put(MediaStore.MediaColumns.IS_PENDING,0);
        if(context.getContentResolver().update(uri,ready,null,null)!=1)
          throw new IOException("Indirilen dosya ortak depolamada yayinlanamadi");
        Cursor verify=null;
        try{
          verify=context.getContentResolver().query(uri,new String[]{MediaStore.MediaColumns.SIZE},null,null,null);
          if(verify!=null&&verify.moveToFirst()){
            int ix=verify.getColumnIndex(MediaStore.MediaColumns.SIZE);
            if(ix>=0&&!verify.isNull(ix)&&verify.getLong(ix)!=kopyalanan)
              throw new IOException("Indirilen dosya boyut dogrulamasindan gecemedi");
          }
        }finally{if(verify!=null)verify.close();}
        return uri.toString();
      }catch(Exception e){
        if(uri!=null)try{context.getContentResolver().delete(uri,null,null);}catch(Exception ignored){}
        throw e;
      }finally{if(in!=null)try{in.close();}catch(Exception ignored){}if(out!=null)try{out.close();}catch(Exception ignored){}}
    }
    if(Build.VERSION.SDK_INT>=23&&context.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
      throw new SecurityException("Android 5-9 ortak depolama izni gerekli");
    File root=new File(Environment.getExternalStorageDirectory(),"Haydutlar Chat");
    File dir=new File(root,"İndirilen Dosyalar"+File.separator+kategori);
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("Ortak indirme klasoru olusturulamadi");
    File hedef=haydutlarBenzersizDosya(dir,ad),temp=File.createTempFile(".haydut_indir_",".tmp",dir);
    try{
      InputStream in=new BufferedInputStream(new FileInputStream(kaynak));
      FileOutputStream out=new FileOutputStream(temp);
      long kopyalanan;
      try{kopyalanan=kopyalaSinirli(in,out,64L*1024L*1024L);out.flush();out.getFD().sync();}
      finally{try{in.close();}finally{out.close();}}
      if(kopyalanan<=0||kopyalanan!=kaynak.length()||temp.length()!=kaynak.length())
        throw new IOException("Indirilen dosya eksik veya bos");
      if(!temp.renameTo(hedef))throw new IOException("Indirilen dosya ortak klasore atomik tasinamadi");
      android.media.MediaScannerConnection.scanFile(context,new String[]{hedef.getAbsolutePath()},new String[]{mime},null);
      return hedef.getAbsolutePath();
    }finally{if(temp.exists())temp.delete();}
  }

  @SimpleFunction(description = "HTTPS üzerinden dosya indirir ve uzantısını koruyarak ortak depolamadaki Haydutlar Chat/İndirilen Dosyalar klasörüne kaydeder. Güvenli olmayan HTTP yönlendirmelerini reddeder.")
  public void DosyaIndir(final String adres) {
    if (indirmeDevamEdiyor.get()) {
      IndirmeDurumu(false, "Baska bir indirme islemi devam ediyor", ""); return;
    }
    if (adres == null) {
      IndirmeDurumu(false, "HTTPS adresi gerekli; HTTP baglantilari guvenlik nedeniyle kabul edilmez", ""); return;
    }
    try {
      URL ilkAdres = new URL(adres);
      if (!"https".equalsIgnoreCase(ilkAdres.getProtocol()) || ilkAdres.getHost().length() == 0 || ilkAdres.getUserInfo()!=null) {
        IndirmeDurumu(false, "Yalnizca gecerli HTTPS adresleri kabul edilir; HTTP baglantilari engellendi", ""); return;
      }
    } catch (Exception gecersizAdres) {
      IndirmeDurumu(false, "Gecerli HTTPS URL girilmeli", ""); return;
    }
    if(Build.VERSION.SDK_INT>=23&&Build.VERSION.SDK_INT<29&&
        !merkeziAndroidIzniVerildiMi("android.permission.WRITE_EXTERNAL_STORAGE")){
      IndirmeDurumu(false,"Önce İzin İste bloğundan Ortak Depolama Yazma iznini seçin.","");
      return;
    }
    if(!indirmeDevamEdiyor.compareAndSet(false,true)){IndirmeDurumu(false,"Baska bir indirme islemi devam ediyor","");return;}
    try {
    new Thread(new Runnable(){ public void run(){
      HttpURLConnection c = null;
      File tmp = null;
      try {
        URL hedef = new URL(adres);
        int code = -1;
        for (int yonlendirme = 0; yonlendirme <= 5; yonlendirme++) {
          InetAddress sabitAdres=gelenMedyaHedefiAdresi(hedef);
          c = guvenliHttpsBaglantisi(hedef,sabitAdres);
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
        if(ad.length()>180)ad=ad.substring(0,180);
        tmp = File.createTempFile("haydut_indir_", ".tmp", context.getCacheDir());
        InputStream in = c.getInputStream();
        OutputStream out = new FileOutputStream(tmp);
        try { kopyalaSinirli(in, out, 64L * 1024L * 1024L); out.flush(); }
        finally { in.close(); out.close(); }
        final File indirilen = tmp;
        final String dosyaAdi = ad;
        form.runOnUiThread(new Runnable(){ public void run(){
            new Thread(new Runnable(){ public void run(){
              try {
                String mime2=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    android.webkit.MimeTypeMap.getFileExtensionFromUrl(dosyaAdi));
                String kategori=indirmeKategorisi(dosyaAdi,mime2);
                String kayitKonumu=indirilenDosyayiOrtakDepolamayaKaydet(indirilen,dosyaAdi,mime2,kategori);
                indirmeDurumuBildir(true,"Dosya ortak Haydutlar Chat klasorune kaydedildi: "+kayitKonumu,dosyaAdi);
              } catch(Exception e) {
                indirmeDurumuBildir(false,"Otomatik kaydetme hatasi: "+e.getMessage(),dosyaAdi);
              } finally {
                if(indirilen!=null)indirilen.delete();
                indirmeDevamEdiyor.set(false);
              }
            }}).start();

        }});
      } catch(final Exception e) {
        if (tmp != null) tmp.delete();
        form.runOnUiThread(new Runnable(){ public void run(){
          indirmeDevamEdiyor.set(false);
          IndirmeDurumu(false, "Indirme hatasi: " + e.getMessage(), "");
        }});
      } finally {
        if (c != null) c.disconnect();
      }
    }}).start();
    } catch(Exception baslatma) {
      indirmeDevamEdiyor.set(false);
      IndirmeDurumu(false,"Indirme gorevi baslatilamadi: "+baslatma.getMessage(),"");
    }
  }
  @SimpleEvent(description = "Dosya indirme ve otomatik klasöre kaydetme sonucunu bildirir.")
  public void IndirmeDurumu(boolean basarili,String mesaj,String dosyaAdi){EventDispatcher.dispatchEvent(this,"IndirmeDurumu",basarili,mesaj,dosyaAdi);}


  private void manuelYedegiOrtakKlasoreKaydet(final String mesajlar,final String parola){
    new Thread(new Runnable(){public void run(){
      File paket=null;InputStream in=null;OutputStream out=null;Uri hedef=null;
      try{
        paket=hcbPaketDosyasiniOlustur(mesajlar,parola);
        String ad="Haydutlar Chat_"+new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date())+".hcb";
        hedef=haydutlarYedekDosyasiOlustur(context,"Manuel Yedekler",ad,"application/octet-stream");
        in=new BufferedInputStream(new FileInputStream(paket));
        out=context.getContentResolver().openOutputStream(hedef,"wt");
        if(out==null)throw new IOException("Manuel yedek hedefi yazmaya acilamadi");
        kopyalaSinirli(in,out,MAKS_YEDEK_GIRIS_BAYT+35L);out.flush();
        durumBildir(true,"Klasor yapisi ve dosyalar tek sifreli HCB arsivinde yedeklendi",null);
      }catch(Exception e){
        if(hedef!=null)try{context.getContentResolver().delete(hedef,null,null);}catch(Exception ignored){}
        durumBildir(false,"Manuel yedek olusturulamadi: "+e.getMessage(),null);
      }
      finally{
        try{if(in!=null)in.close();}catch(Exception ignored){}
        try{if(out!=null)out.close();}catch(Exception ignored){}
        if(paket!=null&&paket.exists())paket.delete();
        bekleyenYedek="";bekleyenParola="";yedekIslem.set(0);
      }
    }},"Haydutlar-Manuel-Yedek").start();
  }

  @SimpleFunction(description = "Mesajları ve Haydutlar Chat klasöründeki dosyaları tek bir şifreli HCB arşivinde yedekler. Yeni HCHAT02 biçimi PBKDF2-HMAC-SHA256 (310.000 iterasyon) ve AES-256-GCM kullanır. Yeni parola 12-48 karakter uzunluğunda olmalıdır.")
  public void MesajlariYedekle(final String mesajlar, final String parola) {
    if (parolaKarakterSayisi(parola) < 12 || parolaKarakterSayisi(parola) > 48) { YedekDurumu(false, "Yeni HCB yedekleri icin parola 12-48 karakter arasinda olmali"); return; }
    if (!yedekIslem.compareAndSet(0,1)) { YedekDurumu(false, "Baska bir yedekleme islemi devam ediyor"); return; }
    try {
      bekleyenYedek = mesajlar == null ? "" : mesajlar;
      bekleyenParola = parola;
      // Islem durumu compareAndSet ile onceden ayrildi.
      if(haydutlarKokUri(context)!=null){String yedekMetni=bekleyenYedek;bekleyenYedek="";bekleyenParola="";manuelYedegiOrtakKlasoreKaydet(yedekMetni,parola);return;}
      if (yedekKodu == 0) yedekKodu = form.registerForActivityResult(this);
      Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("application/octet-stream");
      i.putExtra(Intent.EXTRA_TITLE, "Haydutlar Chat.hcb");
      i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
      form.startActivityForResult(i, yedekKodu);
    } catch (Exception e) {
      yedekIslem.set(0); bekleyenYedek = ""; bekleyenParola = "";
      YedekDurumu(false, "Yedek kaydetme ekrani acilamadi: " + e.getMessage());
    }
  }

  @SimpleFunction(description = "HCHAT02 (PBKDF2-HMAC-SHA256) yedeklerini ve geriye dönük uyumluluk için eski HCHAT01 (PBKDF2-HMAC-SHA1) yedeklerini parola ile geri yükler.")
  public void YedegiGeriYukle(final String parola) {
    if (parola == null || parola.length() < 1) { YedekDurumu(false, "Yedek parolasi girilmeli"); return; }
    if (!yedekIslem.compareAndSet(0,2)) { YedekDurumu(false, "Baska bir yedekleme islemi devam ediyor"); return; }
    try {
      if (yedekKodu == 0) yedekKodu = form.registerForActivityResult(this);
      bekleyenParola = parola;
      bekleyenYedek = "";
      // Islem durumu compareAndSet ile onceden ayrildi.
      Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("*/*");
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      form.startActivityForResult(i, yedekKodu);
    } catch (Exception e) {
      yedekIslem.set(0); bekleyenYedek = ""; bekleyenParola = "";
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

  @SimpleEvent(description = "Yedekleme veya geri yükleme işleminin sonucunu bildirir.")
  public void YedekDurumu(boolean basarili, String mesaj) {
    EventDispatcher.dispatchEvent(this, "YedekDurumu", basarili, mesaj);
  }

  @SimpleEvent(description = "Şifre açıldıktan sonra yedek içindeki mesaj verisini verir.")
  public void YedekGeriYuklendi(String mesajlar) {
    EventDispatcher.dispatchEvent(this, "YedekGeriYuklendi", mesajlar);
  }

  // YENI YEREL BILDIRIM MOTORU – eski mesaj bildirim altyapisi tamamen kaldirildi.

  private Object bildirimDegeriniJsonaCevir(Object value){
    if(value==null)return JSONObject.NULL;
    if(value instanceof YailDictionary){
      JSONObject out=new JSONObject();
      YailDictionary d=(YailDictionary)value;
      for(Object key:d.keySet())try{out.put(String.valueOf(key),bildirimDegeriniJsonaCevir(d.get(key)));}catch(Exception ignored){}
      return out;
    }
    if(value instanceof JSONObject||value instanceof JSONArray||value instanceof String||value instanceof Number||value instanceof Boolean)return value;
    if(value instanceof Iterable){
      JSONArray out=new JSONArray();
      for(Object item:(Iterable)value)out.put(bildirimDegeriniJsonaCevir(item));
      return out;
    }
    if(value.getClass().isArray()){
      JSONArray out=new JSONArray();
      int n=java.lang.reflect.Array.getLength(value);
      for(int i=0;i<n;i++)out.put(bildirimDegeriniJsonaCevir(java.lang.reflect.Array.get(value,i)));
      return out;
    }
    return String.valueOf(value);
  }

  private JSONObject bildirimYailiJsonaCevir(YailDictionary value){
    if(value==null)return new JSONObject();
    Object converted=bildirimDegeriniJsonaCevir(value);
    return converted instanceof JSONObject?(JSONObject)converted:new JSONObject();
  }

  private Object bildirimJsonDegeriniYailaCevir(Object value){
    if(value instanceof JSONObject)return bildirimJsonuYail((JSONObject)value);
    if(value instanceof JSONArray){
      JSONArray array=(JSONArray)value;
      ArrayList<Object> list=new ArrayList<Object>();
      for(int i=0;i<array.length();i++)list.add(bildirimJsonDegeriniYailaCevir(array.opt(i)));
      return com.google.appinventor.components.runtime.util.YailList.makeList(list);
    }
    if(value==JSONObject.NULL)return "";
    return value;
  }

  private YailDictionary bildirimJsonuYail(JSONObject value){
    YailDictionary result=new YailDictionary();
    if(value==null)return result;
    java.util.Iterator<String> keys=value.keys();
    while(keys.hasNext()){
      String key=keys.next();
      result.put(key,bildirimJsonDegeriniYailaCevir(value.opt(key)));
    }
    return result;
  }

  @SimpleFunction(description="Özel sohbet için hesap ve sohbet kimliğine bağlı, sonraki mesajlarda yeniden kullanılan benzersiz bildirim kimliği getirir.")
  public String OzelSohbetBildirimKimliginiGetir(String hesapID,String sohbetID){return bildirimMotoru==null?"":bildirimMotoru.sohbetBildirimKimliginiGetir(hesapID,sohbetID,false);}

  @SimpleFunction(description="Grup sohbeti için hesap ve grup kimliğine bağlı, özel sohbetlerden ayrı ve sonraki mesajlarda yeniden kullanılan benzersiz bildirim kimliği getirir.")
  public String GrupBildirimKimliginiGetir(String hesapID,String grupSohbetID){return bildirimMotoru==null?"":bildirimMotoru.sohbetBildirimKimliginiGetir(hesapID,grupSohbetID,true);}

  @SimpleFunction(description="Hesap ID, grup adı, grup ID, grup profil kimliği ve grup resmi URI'sini birlikte karşılaştırır. Beş bilgi eşleşirse önceden oluşturulan kimliği getirir; herhangi biri farklıysa yeni ve kalıcı benzersiz kimlik oluşturur. Profil ve resim URI'si boş olabilir.")
  public String BenzersizGrupBildirimKimligiOlustur(String hesapID,String grupAdi,String grupID,String grupProfilKimligi,String grupResmiURI){
    return bildirimMotoru==null?"":bildirimMotoru.benzersizGrupBildirimKimligiOlustur(hesapID,grupAdi,grupID,grupProfilKimligi,grupResmiURI);
  }

  @SimpleFunction(description="HesapID, SohbetID, sohbet adı ve gönderen kişi adı eşleştiğinde daha önce oluşturulan profil kimliğini getirir. Bu dört alandan biri değişirse yeni ve kalıcı bir profil kimliği oluşturur. Tüm alanlar zorunludur.")
  public String OzelSohbetBildirimProfilKimligiOlustur(String hesapID,String sohbetID,String sohbetAdi,String gonderenKisiAdi){
    return bildirimMotoru==null?"":bildirimMotoru.ozelSohbetBildirimProfilKimligiOlustur(hesapID,sohbetID,sohbetAdi,gonderenKisiAdi);
  }

  @SimpleFunction(description="HesapID, GrupID, grup adı ve gönderen kişi adı eşleştiğinde daha önce oluşturulan profil kimliğini getirir. Bu dört alandan biri değişirse yeni ve kalıcı bir profil kimliği oluşturur. Tüm alanlar zorunludur.")
  public String GrupSohbetBildirimProfilKimligiOlustur(String hesapID,String grupID,String grupAdi,String gonderenKisiAdi){
    return bildirimMotoru==null?"":bildirimMotoru.grupSohbetBildirimProfilKimligiOlustur(hesapID,grupID,grupAdi,gonderenKisiAdi);
  }

  @SimpleFunction(description="Yeni bildirim için HCN- önekli benzersiz UUID v4 kimliği oluşturur ve yerel olarak ayırır.")
  public String BenzersizBildirimKimligiOlustur(){
    return bildirimMotoru==null?"HCN-"+UUID.randomUUID().toString():bildirimMotoru.yeniKimlik();
  }

  @SimpleFunction(description="Yerel bildirim motoruyla bildirim gösterir. Bildirim kimliği, başlık, mesaj, öncelik, tarih, saat ve şablon adı mevcut parametrelerdir; HesapID, SohbetID ve KisiAdi ayrı metin girişleridir. VeriPaketi AIX tarafından otomatik oluşturulur. Tarih gg-AA-yyyy, saat 24 saat HH:mm veya HH:mm:ss biçimindedir.")
  public void BildirimGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String kisiAdi){
    if(bildirimMotoru!=null)bildirimMotoru.goster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,kisiAdi);
  }

  @SimpleFunction(description="Bildirim kimliğine ait kayıtlı on alanı normal, satır satır metin olarak verir. Çıktı Etiket ve metin girişli bloklara doğrudan bağlanabilir.")
  public String BildirimVerisiniMetinOlarakGetir(String bildirimKimligi){
    return bildirimMotoru==null?"":bildirimMotoru.veriyiMetinOlarakGetir(bildirimKimligi);
  }

  private void bildirimDetayPaketiniGoster(String id,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,
      String hesapID,String sohbetID,String kisiAdi,String sohbetTuru,String kisiID,String profilID,String grupID,String grupAdi,
      String medyaTuru,String medyaURI,String profilIkonuURI,String dosyaAdi,String dosyaYolu){
    if(bildirimMotoru==null)return;
    JSONObject paket=new JSONObject();
    try{
      paket.put("HesapID",hesapID==null?"":hesapID);paket.put("SohbetID",sohbetID==null?"":sohbetID);
      paket.put("KisiAdi",kisiAdi==null?"":kisiAdi);paket.put("SohbetTuru","grup".equalsIgnoreCase(sohbetTuru)?"grup":"ozel");
      paket.put("KisiID",kisiID==null?"":kisiID);paket.put("ProfilID",profilID==null?"":profilID);
      String gercekGrupID=(grupID==null||grupID.isEmpty())&&"grup".equalsIgnoreCase(sohbetTuru)?(sohbetID==null?"":sohbetID):(grupID==null?"":grupID);
      paket.put("GrupID",gercekGrupID);paket.put("GrupAdi",grupAdi==null?"":grupAdi);
      paket.put("MedyaTuru",medyaTuru==null?"":medyaTuru);paket.put("MedyaURI",medyaURI==null?"":medyaURI);
      paket.put("ProfilIkonuURI",profilIkonuURI==null?"":profilIkonuURI);
      paket.put("DosyaAdi",dosyaAdi==null?"":dosyaAdi);paket.put("DosyaYolu",dosyaYolu==null?"":dosyaYolu);
      paket.put("BildirimTuru","sohbet");
    }catch(Exception e){return;}
    bildirimMotoru.goster(id,baslik,icerik,oncelik,tarih,saat,sablonAdi,paket);
  }

  private void sistemBildirimPaketiniGoster(String id,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,
      String kategori,String sistemTuru,JSONObject ekVeri){
    if(bildirimMotoru==null)return;
    JSONObject paket=new JSONObject();
    try{
      paket.put("BildirimTuru","sistem");paket.put("Kategori",kategori==null?"Sistem":kategori);
      paket.put("SistemTuru",sistemTuru==null?"":sistemTuru);
      if(ekVeri!=null){java.util.Iterator<String> it=ekVeri.keys();while(it.hasNext()){String k=it.next();paket.put(k,ekVeri.opt(k));}}
    }catch(Exception e){return;}
    bildirimMotoru.goster(id,baslik,icerik,oncelik,tarih,saat,sablonAdi,paket);
  }

  // Geriye dönük Java uyumluluğu; Designer'da artık tek birleşik blok olarak sunulmaz.
  public void BildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String kisiAdi,String sohbetTuru,String kisiID,String profilID,String grupID,String grupAdi,String medyaTuru,String medyaURI,String profilIkonuURI){
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,kisiAdi,sohbetTuru,kisiID,profilID,grupID,grupAdi,medyaTuru,medyaURI,profilIkonuURI,"","");
  }

  // Geriye dönük Java uyumluluğu; yeni Designer blokları kategoriye göre ayrıdır.
  public void BildirimSistemGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String kategori,String sistemTuru){
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,kategori,sistemTuru,null);
  }

  @SimpleFunction(description="Özel sohbet bildiriminin ayrıntılarını gösterir. Profil kimliği, profil resmi URI'si, medya türü ve medya URI'si isteğe bağlıdır; boş bırakılabilir.")
  public void OzelSohbetBildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String kisiAdi,String kisiID,String profilID,String profilResmiURI,String medyaTuru,String medyaURI){
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,kisiAdi,"ozel",kisiID,profilID,"","",medyaTuru,medyaURI,profilResmiURI,"","");
  }

  @SimpleFunction(description="Grup sohbeti bildirim ayrıntılarını gösterir. Grup profil kimliği, grup resmi URI'si, medya türü ve medya URI'si isteğe bağlıdır.")
  public void GrupSohbetBildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String grupID,String grupAdi,String gonderenAdi,String grupProfilKimligi,String grupResmiURI,String medyaTuru,String medyaURI){
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,grupID,gonderenAdi,"grup","",grupProfilKimligi,grupID,grupAdi,medyaTuru,medyaURI,grupResmiURI,"","");
  }

  @SimpleFunction(description="Resim içeren özel veya grup sohbeti bildirimini gösterir. Medya URI'si ve profil bilgileri boş bırakılabilir; URI varsa resim önizlemesi kullanılır.")
  public void ResimBildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String sohbetTuru,String gonderenAdi,String profilID,String profilResmiURI,String resimURI){
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,gonderenAdi,sohbetTuru,"",profilID,"","", "resim",resimURI,profilResmiURI,"","");
  }

  @SimpleFunction(description="Video içeren özel veya grup sohbeti bildirimini gösterir. Video URI'si ve profil bilgileri isteğe bağlıdır.")
  public void VideoBildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String sohbetTuru,String gonderenAdi,String profilID,String profilResmiURI,String videoURI){
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,gonderenAdi,sohbetTuru,"",profilID,"","", "video",videoURI,profilResmiURI,"","");
  }

  @SimpleFunction(description="Ses veya müzik içeren özel ya da grup sohbeti bildirimini gösterir. Medya türü 'ses' veya 'muzik' olabilir; URI boş bırakılabilir.")
  public void SesBildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String sohbetTuru,String gonderenAdi,String profilID,String profilResmiURI,String medyaTuru,String sesURI){
    String tur=medyaTuru==null||medyaTuru.trim().isEmpty()?"ses":medyaTuru;
    if(!"muzik".equalsIgnoreCase(tur))tur="ses";
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,gonderenAdi,sohbetTuru,"",profilID,"","",tur,sesURI,profilResmiURI,"","");
  }

  @SimpleFunction(description="Dosya içeren özel veya grup sohbeti bildirimini gösterir. Dosya adı, dosya yolu/URI ve profil bilgileri isteğe bağlıdır.")
  public void DosyaBildirimDetayliGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String sohbetTuru,String gonderenAdi,String profilID,String profilResmiURI,String dosyaAdi,String dosyaYolu){
    bildirimDetayPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,hesapID,sohbetID,gonderenAdi,sohbetTuru,"",profilID,"","", "dosya",dosyaYolu,profilResmiURI,dosyaAdi,dosyaYolu);
  }

  @SimpleFunction(description="Yedekleme işleminin başladığını yerel bildirim olarak gösterir.")
  public void YedeklemeBasladi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String yedeklemeTuru){
    JSONObject p=new JSONObject();try{p.put("YedeklemeTuru",yedeklemeTuru==null?"":yedeklemeTuru);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Yedekleme","YedeklemeBasladi",p);
  }

  @SimpleFunction(description="Yedeklemenin tamamlandığını bildirir; dosya adı, boyutu, kayıt tarihi/saati ve dosya yolu isteğe bağlıdır.")
  public void YedeklemeTamamlandi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String dosyaAdi,String dosyaBoyutu,String kayitTarihi,String kayitSaati,String dosyaYolu){
    JSONObject p=new JSONObject();try{p.put("DosyaAdi",dosyaAdi==null?"":dosyaAdi);p.put("DosyaBoyutu",dosyaBoyutu==null?"":dosyaBoyutu);p.put("KayitTarihi",kayitTarihi==null?"":kayitTarihi);p.put("KayitSaati",kayitSaati==null?"":kayitSaati);p.put("DosyaYolu",dosyaYolu==null?"":dosyaYolu);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Yedekleme","YedeklemeTamamlandi",p);
  }

  @SimpleFunction(description="Yedekleme başarısız olduğunda hata kodu ve açıklamasıyla bildirim gösterir.")
  public void YedeklemeBasarisiz(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hataKodu,String hataAciklamasi){
    JSONObject p=new JSONObject();try{p.put("HataKodu",hataKodu==null?"":hataKodu);p.put("HataAciklamasi",hataAciklamasi==null?"":hataAciklamasi);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Yedekleme","YedeklemeBasarisiz",p);
  }

  @SimpleFunction(description="Yedekleme kontrolünde değişiklik bulunmadığında bildirim gösterir.")
  public void YedeklemeDegisiklikBulunamadi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi){
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Yedekleme","DegisiklikBulunamadi",null);
  }

  @SimpleFunction(description="Yerel dosya yolu veya content URI üzerinden yedek dosyası adını, boyutunu ve kayıt tarih/saatini sorgular; sonucu YedekDosyaBilgisiHazir olayında verir.")
  public void YedekDosyaBilgisiniGetir(String dosyaURI){
    if(dosyaURI==null||dosyaURI.trim().isEmpty()){YedekDosyaBilgisiAlinamadi("", "Dosya URI veya yolu boş.");return;}
    String ad="",yol=dosyaURI;long boyut=-1L,degisim=0L;
    try{
      Uri uri=Uri.parse(dosyaURI);
      if("content".equalsIgnoreCase(uri.getScheme())){
        Cursor c=null;
        try{
          c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null);
          if(c!=null&&c.moveToFirst()){
            int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)ad=c.getString(i);
            i=c.getColumnIndex(OpenableColumns.SIZE);if(i>=0&&!c.isNull(i))boyut=c.getLong(i);
          }
        }finally{if(c!=null)c.close();}
        Cursor tarihCursor=null;
        try{
          tarihCursor=context.getContentResolver().query(uri,new String[]{"last_modified"},null,null,null);
          if(tarihCursor!=null&&tarihCursor.moveToFirst()){
            int i=tarihCursor.getColumnIndex("last_modified");
            if(i>=0&&!tarihCursor.isNull(i)){degisim=tarihCursor.getLong(i);if(degisim>0&&degisim<100000000000L)degisim*=1000L;}
          }
        }catch(Exception ignored){}finally{if(tarihCursor!=null)tarihCursor.close();}
      }else{
        String path="file".equalsIgnoreCase(uri.getScheme())?uri.getPath():dosyaURI;
        File f=new File(path);if(!f.exists()||!f.isFile()){YedekDosyaBilgisiAlinamadi(dosyaURI,"Dosya bulunamadı veya normal bir dosya değil.");return;}
        ad=f.getName();boyut=f.length();degisim=f.lastModified();yol=f.getAbsolutePath();
      }
      if(ad==null||ad.isEmpty())ad=uri.getLastPathSegment()==null?"":uri.getLastPathSegment();
      if(boyut<0){YedekDosyaBilgisiAlinamadi(dosyaURI,"Dosya boyutu sağlayıcıdan alınamadı.");return;}
      String boyutMetni=agBaytMetniniBicimlendir(boyut);
      java.text.SimpleDateFormat df=new java.text.SimpleDateFormat("dd-MM-yyyy",java.util.Locale.US);
      java.text.SimpleDateFormat tf=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.US);
      String dt=degisim>0?df.format(new java.util.Date(degisim)):"";
      String tm=degisim>0?tf.format(new java.util.Date(degisim)):"";
      YedekDosyaBilgisiHazir(ad,boyutMetni,boyut,dt,tm,yol);
    }catch(Exception e){YedekDosyaBilgisiAlinamadi(dosyaURI,e.getMessage()==null?"Dosya bilgisi okunamadı.":e.getMessage());}
  }

  @SimpleFunction(description="Dosyanın yüklenmekte olduğunu bildirir; dosya adı, boyutu ve URI isteğe bağlıdır.")
  public void DosyaYukleniyor(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String dosyaAdi,String dosyaBoyutu,String dosyaURI){
    JSONObject p=new JSONObject();try{p.put("DosyaAdi",dosyaAdi==null?"":dosyaAdi);p.put("DosyaBoyutu",dosyaBoyutu==null?"":dosyaBoyutu);p.put("DosyaURI",dosyaURI==null?"":dosyaURI);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"DosyaAktarimi","DosyaYukleniyor",p);
  }

  @SimpleFunction(description="Dosya yüklemesinin tamamlandığını bildirir; dosya bilgileri isteğe bağlıdır.")
  public void DosyaYuklemeTamamlandi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String dosyaAdi,String dosyaBoyutu,String dosyaURI){
    JSONObject p=new JSONObject();try{p.put("DosyaAdi",dosyaAdi==null?"":dosyaAdi);p.put("DosyaBoyutu",dosyaBoyutu==null?"":dosyaBoyutu);p.put("DosyaURI",dosyaURI==null?"":dosyaURI);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"DosyaAktarimi","DosyaYuklemeTamamlandi",p);
  }

  @SimpleFunction(description="Dosyanın indirildiğini/indirilmekte olduğunu bildirir; dosya bilgileri isteğe bağlıdır.")
  public void DosyaIndiriliyor(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String dosyaAdi,String dosyaBoyutu,String dosyaURI){
    JSONObject p=new JSONObject();try{p.put("DosyaAdi",dosyaAdi==null?"":dosyaAdi);p.put("DosyaBoyutu",dosyaBoyutu==null?"":dosyaBoyutu);p.put("DosyaURI",dosyaURI==null?"":dosyaURI);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"DosyaAktarimi","DosyaIndiriliyor",p);
  }

  @SimpleFunction(description="Dosya indirmesinin tamamlandığını bildirir; dosya bilgileri isteğe bağlıdır.")
  public void DosyaIndirmeTamamlandi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String dosyaAdi,String dosyaBoyutu,String dosyaURI){
    JSONObject p=new JSONObject();try{p.put("DosyaAdi",dosyaAdi==null?"":dosyaAdi);p.put("DosyaBoyutu",dosyaBoyutu==null?"":dosyaBoyutu);p.put("DosyaURI",dosyaURI==null?"":dosyaURI);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"DosyaAktarimi","DosyaIndirmeTamamlandi",p);
  }

  @SimpleFunction(description="Yeni uygulama sürümünün hazır olduğunu bildirir. Sürüm numarası, açıklama ve indirme bağlantısı boş bırakılabilir.")
  public void UygulamaGuncellemesiSurumHazir(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String surumNumarasi,String surumAciklamasi,String indirmeBaglantisi){
    JSONObject p=new JSONObject();try{p.put("SurumNumarasi",surumNumarasi==null?"":surumNumarasi);p.put("SurumAciklamasi",surumAciklamasi==null?"":surumAciklamasi);p.put("IndirmeBaglantisi",indirmeBaglantisi==null?"":indirmeBaglantisi);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Guncelleme","SurumHazir",p);
  }

  @SimpleFunction(description="Kritik hata oluştuğunda yüksek öncelikli yerel bildirim gösterir.")
  public void KritikHataOlustu(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hataKodu,String hataKaynagi){
    JSONObject p=new JSONObject();try{p.put("HataKodu",hataKodu==null?"":hataKodu);p.put("HataKaynagi",hataKaynagi==null?"":hataKaynagi);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,Math.min(9,Math.max(8,oncelik)),tarih,saat,sablonAdi,"Kritik","KritikHata",p);
  }

  @SimpleFunction(description="İnternet bağlantısı kesildiğinde bildirim gösterir.")
  public void InternetBaglantisiKesildi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String baglantiTuru){
    JSONObject p=new JSONObject();try{p.put("BaglantiTuru",baglantiTuru==null?"":baglantiTuru);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Baglanti","InternetKesildi",p);
  }

  @SimpleFunction(description="İnternet bağlantısı yeniden kurulduğunda bildirim gösterir.")
  public void BaglantiYenidenKuruldu(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String baglantiTuru){
    JSONObject p=new JSONObject();try{p.put("BaglantiTuru",baglantiTuru==null?"":baglantiTuru);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Baglanti","YenidenKuruldu",p);
  }

  @SimpleFunction(description="Senkronizasyon durumunu bildirir. Durum ve ilerleme bilgisi isteğe bağlıdır.")
  public void SenkronizasyonDurumu(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String durum,String ilerleme){
    JSONObject p=new JSONObject();try{p.put("SenkronizasyonDurumu",durum==null?"":durum);p.put("Ilerleme",ilerleme==null?"":ilerleme);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"Senkronizasyon","Durum",p);
  }

  @SimpleFunction(description="Kullanıcı aktiflik durumunu bildirir; kullanıcı kimliği, adı ve durumu isteğe bağlıdır.")
  public void KullaniciAktifligi(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String kullaniciID,String kullaniciAdi,String aktiflikDurumu){
    JSONObject p=new JSONObject();try{p.put("KullaniciID",kullaniciID==null?"":kullaniciID);p.put("KullaniciAdi",kullaniciAdi==null?"":kullaniciAdi);p.put("AktiflikDurumu",aktiflikDurumu==null?"":aktiflikDurumu);}catch(Exception ignored){}
    sistemBildirimPaketiniGoster(bildirimKimligi,baslik,icerik,oncelik,tarih,saat,sablonAdi,"KullaniciAktifligi","Durum",p);
  }

  @SimpleFunction(description="Daha önce oluşturulmuş bildirimin başlık, içerik ve önceliğini günceller. Hesap, sohbet, kişi, medya ve diğer kayıtlı veriler otomatik korunur; VeriPaketi girişi yoktur.")
  public void BildirimGuncelle(String bildirimKimligi,String baslik,String icerik,int oncelik){
    if(bildirimMotoru!=null)bildirimMotoru.guncelle(bildirimKimligi,baslik,icerik,oncelik,(JSONObject)null);
  }

  @SimpleFunction(description="Bildirim kaydındaki özel/grup sohbet türünü metin olarak getirir.")
  public String BildirimSohbetTurunuGetir(String bildirimKimligi){return bildirimMotoru==null?"":bildirimMotoru.sohbetTurunuGetir(bildirimKimligi);}

  @SimpleFunction(description="Bildirim kaydındaki kişi profil kimliğini getirir; profil açma eyleminde kullanılır.")
  public String BildirimProfilKimliginiGetir(String bildirimKimligi){return bildirimMotoru==null?"":bildirimMotoru.profilKimliginiGetir(bildirimKimligi);}

  @SimpleFunction(description="Kullanıcıya ait hızlı yanıt metnini listeye ekler; aynı metin ikinci kez eklenmez.")
  public void BildirimHizliYanitEkle(String yanit){if(bildirimMotoru!=null)bildirimMotoru.hizliYanitEkle(yanit);}
  @SimpleFunction(description="Belirtilen hızlı yanıt metnini listeden siler.")
  public void BildirimHizliYanitSil(String yanit){if(bildirimMotoru!=null)bildirimMotoru.hizliYanitSil(yanit);}
  @SimpleFunction(description="Kayıtlı hızlı yanıtları satır satır metin olarak getirir.")
  public String BildirimHizliYanitlariGetir(){return bildirimMotoru==null?"":bildirimMotoru.hizliYanitlariMetinOlarakGetir();}
  @SimpleFunction(description="Kullanıcının kayıtlı hızlı yanıt listesini temizler.")
  public void BildirimHizliYanitlariTemizle(){if(bildirimMotoru!=null)bildirimMotoru.hizliYanitlariTemizle();}

  @SimpleFunction(description="Yerel bildirim motorunu etkinleştirir ve gerekli Android bildirim kanallarını otomatik hazırlar.")
  public void BildirimMotorunuEtkinlestir(){if(bildirimMotoru!=null)bildirimMotoru.etkinlestir();}

  @SimpleFunction(description="Yerel bildirim motorunun etkin olup olmadığını döndürür.")
  public boolean BildirimMotoruDurumunuGetir(){return bildirimMotoru!=null&&bildirimMotoru.etkinMi();}

  @SimpleFunction(description="Bildirim şablonunu kaydeder. Aynı isimli şablon büyük/küçük harf farkı gözetmeden güncellenir.")
  public void BildirimSablonuKaydet(String sablonAdi,String baslikSablonu,String icerikSablonu){
    if(bildirimMotoru!=null)bildirimMotoru.sablonKaydet(sablonAdi,baslikSablonu,icerikSablonu);
  }

  @SimpleFunction(description="Yalnızca belirtilen bildirim şablonunu siler; aktif bildirimleri silmez.")
  public void BildirimSablonunuSil(String sablonAdi){if(bildirimMotoru!=null)bildirimMotoru.sablonSil(sablonAdi);}

  @SimpleFunction(description="Kullanıcı tarafından temizlenmemiş yerel bildirim geçmişini metin biçiminde getirir.")
  public String BildirimGecmisiniGetir(){return bildirimMotoru==null?"[]":bildirimMotoru.gecmisGetir();}

  @SimpleFunction(description="Yerel bildirim geçmişini temizler; Android bildirim çubuğundaki aktif bildirimleri kaldırmaz.")
  public void BildirimGecmisiniTemizle(){if(bildirimMotoru!=null)bildirimMotoru.gecmisTemizle();}

  @SimpleFunction(description="Android tarafından hâlen aktif tutulan bildirimleri metin biçiminde getirir.")
  public String AktifBildirimleriGetir(){return bildirimMotoru==null?"[]":bildirimMotoru.aktifGetir();}

  @SimpleFunction(description="Android bildirim merkezindeki aktif bildirim sayısını döndürür; okunmamış mesaj sayısından bağımsızdır.")
  public int AktifBildirimSayisiniGetir(){return bildirimMotoru==null?0:bildirimMotoru.aktifSayisi();}

  @SimpleFunction(description="Yalnızca bu bildirim motoruna ait tercihleri Dictionary üzerinden kaydeder.")
  public void BildirimAyarlariniKaydet(YailDictionary ayarlar){if(bildirimMotoru!=null)bildirimMotoru.ayarKaydet(bildirimYailiJsonaCevir(ayarlar));}

  @SimpleFunction(description="Bu bildirim motoruna ait kayıtlı tercihleri Dictionary olarak getirir.")
  public YailDictionary BildirimAyarlariniGetir(){return bildirimMotoru==null?new YailDictionary():bildirimJsonuYail(bildirimMotoru.ayarGetir());}

  @SimpleFunction(description="Yalnızca bildirim motorunun kendi tercihlerini varsayılana döndürür; sohbet, hesap, şablon ve Android kanal kayıtlarını silmez.")
  public void BildirimAyarlariniSifirla(){if(bildirimMotoru!=null)bildirimMotoru.ayarSifirla();}

  @SimpleFunction(description="Bildirim motorunun izin, Android sürümü, aktif bildirim ve yerel geçmiş durumunu metin biçiminde tanılar.")
  public String BildirimTanilamaYap(){return bildirimMotoru==null?"{}":bildirimMotoru.tanilama();}

  @SimpleFunction(description="Kullanıcının bildirim izinlerini ve uygulama bildirim tercihlerini Android sistem ayarlarında açar.")
  public void BildirimUygulamaAyarlariniAc(){
    try{
      Intent intent=new Intent();
      if(Build.VERSION.SDK_INT>=26){
        intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        intent.putExtra(Settings.EXTRA_APP_PACKAGE,context.getPackageName());
      }else{
        intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.parse("package:"+context.getPackageName()));
      }
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      context.startActivity(intent);
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim uygulama ayarlari acilamadi",e);}
  }

  @SimpleFunction(description="Genel bildirim sesini açar veya kapatır. Android 8+ kanal tercihleri sistem ayarlarına tabidir.")
  public void BildirimSesiniAyarla(boolean etkin){if(bildirimMotoru!=null)bildirimMotoru.sesAyarla(etkin);}

  @SimpleFunction(description="Bildirim titreşimini açar veya kapatır. Android 8+ kanal tercihleri sistem ayarlarına tabidir.")
  public void BildirimTitresiminiAyarla(boolean etkin){if(bildirimMotoru!=null)bildirimMotoru.titresimAyarla(etkin);}

  @SimpleFunction(description="Sessiz saatleri ayarlar. Bildirimler görünür kalır ancak bu aralıkta ses ve titreşim kullanılmaz. saat biçimi HH:mm.")
  public void BildirimSessizSaatleriAyarla(boolean etkin,String baslangicSaati,String bitisSaati){
    if(bildirimMotoru!=null)bildirimMotoru.sessizSaatAyarla(etkin,baslangicSaati,bitisSaati);
  }

  @SimpleFunction(description="Bir sohbetin bildirimlerini susturur. sureDakika sıfırsa kalıcı, pozitifse belirtilen dakika kadar susturur.")
  public void BildirimSohbetiniSustur(String hesapID,String sohbetID,long sureDakika){
    if(bildirimMotoru!=null)bildirimMotoru.sustur(hesapID,"sohbet",sohbetID,sureDakika);
  }

  @SimpleFunction(description="Bir kişinin bildirimlerini diğer kişilerden bağımsız susturur. sureDakika sıfırsa kalıcıdır.")
  public void BildirimKisiniSustur(String hesapID,String kisiID,long sureDakika){
    if(bildirimMotoru!=null)bildirimMotoru.sustur(hesapID,"kisi",kisiID,sureDakika);
  }

  @SimpleFunction(description="Bir grubun bildirimlerini diğer gruplardan bağımsız susturur. sureDakika sıfırsa kalıcıdır.")
  public void BildirimGrubunuSustur(String hesapID,String grupID,long sureDakika){
    if(bildirimMotoru!=null)bildirimMotoru.sustur(hesapID,"grup",grupID,sureDakika);
  }

  @SimpleFunction(description="Belirtilen sohbet, kişi veya grup için daha önce ayarlanmış susturmayı kaldırır. hedefTuru sohbet, kisi veya grup olabilir.")
  public void BildirimSusturmayiKaldir(String hedefTuru,String hesapID,String hedefID){
    if(bildirimMotoru!=null)bildirimMotoru.susturmayiKaldir(hesapID,hedefTuru,hedefID);
  }

  @SimpleFunction(description="Bir sohbeti sayısal öncelikten bağımsız olarak önemli işaretler veya işareti kaldırır.")
  public void BildirimSohbetininOneminiAyarla(String hesapID,String sohbetID,String sohbetTuru,boolean onemli){if(bildirimMotoru!=null)bildirimMotoru.sohbetOneminiAyarla(hesapID,sohbetID,sohbetTuru,onemli);}

  @SimpleFunction(description="Bir sohbeti öncelikli olarak işaretler veya öncelik işaretini kaldırır.")
  public void BildirimOncelikliSohbetAyarla(String hesapID,String sohbetID,boolean oncelikli){
    if(bildirimMotoru!=null)bildirimMotoru.oncelikliSohbetAyarla(hesapID,sohbetID,oncelikli);
  }

  @SimpleFunction(description="Belirtilen bildirim kategorisini açar veya kapatır. kategori filtreleri yerel olarak saklanır.")
  public void BildirimKategoriFiltresiAyarla(String kategori,boolean etkin){
    if(bildirimMotoru!=null)bildirimMotoru.kategoriAyarla(kategori,etkin);
  }

  @SimpleFunction(description="Uygulamada o anda açık olan sohbeti bildirimsiz tutmak için hesap ve sohbet kimliğini ayarlar; aktif değilse kayıt temizlenir.")
  public void BildirimAktifSohbetiAyarla(String hesapID,String sohbetID,boolean aktif){
    if(bildirimMotoru!=null)bildirimMotoru.aktifSohbetAyarla(hesapID,sohbetID,aktif);
  }

  @SimpleFunction(description="Uygulamanın çevrimiçi/aktif durumunu bildirim motoruna bildirir; aktif sohbet denetiminde kullanılır.")
  public void BildirimCevrimiciDurumunuAyarla(boolean cevrimici){if(bildirimMotoru!=null)bildirimMotoru.cevrimiciAyarla(cevrimici);}

  @SimpleFunction(description="Bir sohbetin okunmamış mesaj sayısını günceller. Bu değer Android aktif bildirim sayısından ayrıdır.")
  public void BildirimOkunmamisSayisiniGuncelle(String hesapID,String sohbetID,int okunmamisSayisi){
    if(bildirimMotoru!=null)bildirimMotoru.okunmamisSayisiniGuncelle(hesapID,sohbetID,okunmamisSayisi);
  }

  @SimpleFunction(description="Bildirim üzerinden alınan işlemin uygulama tarafından tamamlanma sonucunu bildirir.")
  public void BildirimIslemSonucunuBildir(String bildirimKimligi,String islemAdi,boolean basarili){
    if(bildirimMotoru!=null)bildirimMotoru.islemSonucunuBildir(bildirimKimligi,islemAdi,basarili);
  }

  @SimpleEvent(description="Android bildirim yöneticisi bildirimi kabul ettiğinde çalışır; kullanıcının gördüğünü garanti etmez.")
  public void BildirimGonderildi(String bildirimKimligi){EventDispatcher.dispatchEvent(this,"BildirimGonderildi",bildirimKimligi);}

  @SimpleEvent(description="Bildirim isteği uygulama tarafında başarısız olduğunda hata kodu ve açıklamasıyla çalışır.")
  public void BildirimGonderilemedi(String bildirimKimligi,String hataKodu,String hataAciklamasi){
    EventDispatcher.dispatchEvent(this,"BildirimGonderilemedi",bildirimKimligi,hataKodu,hataAciklamasi);
  }

  @SimpleEvent(description="Yalnızca bildirimin gövdesine dokunulduğunda çalışır. Diğer alanlar BildirimVerisiniMetinOlarakGetir metodu ile kimlik üzerinden alınır.")
  public void BildirimTiklandi(String bildirimKimligi){EventDispatcher.dispatchEvent(this,"BildirimTiklandi",bildirimKimligi);}

  @SimpleEvent(description="Bildirim üzerindeki bir eylem seçildiğinde eylem adıyla çalışır.")
  public void BildirimEylemiSecildi(String bildirimKimligi,String eylemAdi){EventDispatcher.dispatchEvent(this,"BildirimEylemiSecildi",bildirimKimligi,eylemAdi);}
  @SimpleEvent(description="Bildirimden serbest metin yanıtı girildiğinde çalışır. Mesajın gönderilmesi uygulamanın mevcut sohbet gönderim akışına bırakılır.")
  public void BildirimCevabiAlindi(String bildirimKimligi,String yanitMetni){EventDispatcher.dispatchEvent(this,"BildirimCevabiAlindi",bildirimKimligi,yanitMetni);}
  @SimpleEvent(description="Kayıtlı hızlı yanıt seçeneklerinden biri seçildiğinde çalışır. Mesajın gönderilmesi uygulamanın mevcut sohbet gönderim akışına bırakılır.")
  public void HizliYanitSecildi(String bildirimKimligi,String yanitMetni){EventDispatcher.dispatchEvent(this,"HizliYanitSecildi",bildirimKimligi,yanitMetni);}

  @SimpleEvent(description="Bir sohbetin önemli işareti bildirim üzerinden değiştirildiğinde çalışır.")
  public void BildirimOnemDurumuDegisti(String bildirimKimligi,boolean onemliMi){EventDispatcher.dispatchEvent(this,"BildirimOnemDurumuDegisti",bildirimKimligi,onemliMi);}

  @SimpleEvent(description="Bildirim üzerinden bir sohbet sessize alındığında çalışır.")
  public void BildirimSessizeAlindi(String bildirimKimligi,String hesapID,String sohbetID){EventDispatcher.dispatchEvent(this,"BildirimSessizeAlindi",bildirimKimligi,hesapID,sohbetID);}

  @SimpleEvent(description="Bildirim üzerinden okundu olarak işaretleme tamamlandığında çalışır.")
  public void BildirimOkunduIsaretlendi(String bildirimKimligi,boolean basarili){EventDispatcher.dispatchEvent(this,"BildirimOkunduIsaretlendi",bildirimKimligi,basarili);}

  @SimpleEvent(description="Android kullanıcının bildirimi kapattığını algıladığında çalışır.")
  public void BildirimKapatildi(String bildirimKimligi){EventDispatcher.dispatchEvent(this,"BildirimKapatildi",bildirimKimligi);}

  @SimpleEvent(description="Bildirim üzerinden yapılan veya uygulama tarafından sonucu bildirilen işlemin sonucunu verir.")
  public void BildirimIslemSonucu(String bildirimKimligi,String islemAdi,boolean basarili){
    EventDispatcher.dispatchEvent(this,"BildirimIslemSonucu",bildirimKimligi,islemAdi,basarili);
  }

  @SimpleEvent(description="YedekDosyaBilgisiniGetir başarılı olduğunda dosya adı, okunabilir boyut, bayt cinsinden boyut, kayıt tarihi/saati ve URI/yolu verir.")
  public void YedekDosyaBilgisiHazir(String dosyaAdi,String dosyaBoyutu,long dosyaBoyutuBayt,String kayitTarihi,String kayitSaati,String dosyaURI){
    EventDispatcher.dispatchEvent(this,"YedekDosyaBilgisiHazir",dosyaAdi,dosyaBoyutu,dosyaBoyutuBayt,kayitTarihi,kayitSaati,dosyaURI);
  }

  @SimpleEvent(description="Yedek dosyasının metadata bilgileri okunamadığında hata açıklamasıyla çalışır.")
  public void YedekDosyaBilgisiAlinamadi(String dosyaURI,String hataAciklamasi){
    EventDispatcher.dispatchEvent(this,"YedekDosyaBilgisiAlinamadi",dosyaURI,hataAciklamasi);
  }

  @SimpleEvent(description="Yalnızca ayrıca onaylanmış başka bir mekanizma planlı bir bildirimi tetiklerse çalışır; bu uzantı yeni zamanlayıcı oluşturmaz.")
  public void PlanliBildirimCalisti(String bildirimKimligi){
    EventDispatcher.dispatchEvent(this,"PlanliBildirimCalisti",bildirimKimligi);
  }

  // MESAJ TURU SINIFLANDIRMA: ag istegi yapmaz, yalnizca URL/dosya adi uzantisini inceler; URL sorgu parametrelerini dosya adina katmaz.
  // REHBER: yalnizca kullanici izni ile okunur
      @SimpleFunction(description = "Rehberdeki kişileri ad ve telefon numarası eşleşmiş alt listeler hâlinde A-Z sırasıyla okur.")
  public void RehberiOku() {
    if (Build.VERSION.SDK_INT >= 23 && context.checkSelfPermission("android.permission.READ_CONTACTS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      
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
        final String hata=e.getMessage()==null?"Rehber okunamadi":e.getMessage();
        form.runOnUiThread(new Runnable(){public void run(){
          IslemSonucu("RehberiOku",false,"Rehber okunamadi: "+hata);
        }});
      } finally { if(c != null) try{c.close();}catch(Exception kapatma){android.util.Log.w("HaydutlarChat","Rehber imleci kapatilamadi",kapatma);} }
    }}).start();
  }
  @SimpleEvent(description = "Rehber kayıtlarını [isim, telefon] alt listeleri halinde verir; her telefon numarası ayrı satırdır ve kişiSayısı satır sayısıdır.")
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

  @SimpleFunction(description = "İsmin profil avatarında gösterilecek baş harflerini verir.")
  public String ProfilBasHarfiGetir(String isim) {
    return profilBasHarfleri(isim);
  }

  @SimpleFunction(description = "İsmin ilk harfine ait sabit profil rengini verir.")
  public int ProfilRenginiGetir(String isim) {
    String harf = profilHarfiniBul(isim);
    String anahtar = harfRenkAnahtari(harf);
    if (kayit.contains(anahtar)) return kayit.getInt(anahtar, 0xFF9E9E9E);
    int[] renkler = varsayilanProfilRenkleri();
    int indeks = harf.codePointAt(0) % renkler.length;
    return renkler[indeks];
  }

  @SimpleFunction(description = "Bir harfin profil rengini ARGB renk değeriyle belirler.")
  public void HarfRenginiAyarla(String harf, int renk) {
    if (harf == null || harf.trim().length() == 0) return;
    kayit.edit().putInt(harfRenkAnahtari(harf), renk).apply();
  }

  @SimpleFunction(description = "Bir harfin profil rengini #RRGGBB veya #AARRGGBB onaltılık renk koduyla belirler.")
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

  @SimpleFunction(description = "Bir harfin özel profil rengini siler ve varsayılan renge döner.")
  public void HarfRenginiSifirla(String harf) {
    if (harf == null || harf.trim().length() == 0) return;
    kayit.edit().remove(harfRenkAnahtari(harf)).apply();
  }

  @SimpleFunction(description = "WhatsApp ve Telegram tarzı dairesel profil resmi dosyası oluşturur. Profil resmi seçilmemişse bu dosyayı Image.Picture özelliğine verin.")
  public String ProfilAvatarDosyasiOlustur(String isim, int boyut) {
    Bitmap bitmap = null;
    FileOutputStream cikti = null;
    File gecici=null, yedek=null, hedefDosya=null;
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
      hedefDosya = new File(klasor, dosyaAdi + "_" + px + ".png");
      gecici=File.createTempFile(".avatar_",".png",klasor);
      cikti = new FileOutputStream(gecici);
      if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, cikti))
        throw new IOException("Profil resmi PNG olarak kaydedilemedi");
      cikti.flush();cikti.getFD().sync();cikti.close();cikti=null;
      if(hedefDosya.exists()){
        yedek=new File(klasor,hedefDosya.getName()+".old_"+System.currentTimeMillis());
        if(!hedefDosya.renameTo(yedek))throw new IOException("Mevcut profil resmi korunamadi");
      }
      if(!gecici.renameTo(hedefDosya)){
        if(yedek!=null&&yedek.exists()&&!yedek.renameTo(hedefDosya))
          throw new IOException("Profil resmi yazilamadi; eski dosya kurtarma kopyasi korunuyor: "+yedek.getAbsolutePath());
        throw new IOException("Profil resmi guvenli sekilde kaydedilemedi");
      }
      gecici=null;if(yedek!=null){yedek.delete();yedek=null;}
      return hedefDosya.getAbsolutePath();
    } catch (Exception e) {
      android.util.Log.e("HaydutlarChat", "Profil avatar dosyasi olusturulamadi", e);
      return "";
    } finally {
      try { if (cikti != null) cikti.close(); } catch (Exception ignored) {}
      if(gecici!=null&&gecici.exists())gecici.delete();
      if(yedek!=null&&yedek.exists()&&hedefDosya!=null&&!hedefDosya.exists()&&!yedek.renameTo(hedefDosya))
        android.util.Log.e("HaydutlarChat","Eski profil resmi kurtarma kopyasi korunuyor: "+yedek.getAbsolutePath());
      if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
    }
  }

      @SimpleFunction(description = "Cihazın son bilinen konumunu ve genel IP adresine göre yaklaşık konumu tek çağrıda sorgular. Cihaz ve IP sonuçları ile hata bilgileri KonumVeIPKonumSonucu olayında ayrı ayrı bildirilir.")
  public void KonumuGetir() { konumuGetir(true); }

  private void konumuGetir(final boolean ipKonumunuIste) {
    final boolean izinVar = Build.VERSION.SDK_INT < 23 ||
      context.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") == android.content.pm.PackageManager.PERMISSION_GRANTED ||
      context.checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION") == android.content.pm.PackageManager.PERMISSION_GRANTED;
    // Konum izni sonucu yalnızca izin isteği bloğundan bildirilir.
    // Veri alma bloğu izin yoksa birleşik sonuç olayında açıklayıcı hata döndürür.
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
      if(ipKonumunuIste) {
        JSONObject birinci=null, ikinci=null;
        try {
          birinci=ipJsonOku("https://ipapi.co/json/");
          if(birinci.optBoolean("error",false)) throw new IOException("ipapi.co hata yaniti: "+birinci.optString("reason","istek reddedildi"));
        } catch(Exception e) { hata1=String.valueOf(e.getMessage()); birinci=null; }
        if(birinci!=null) {
          ip=ipDeger(birinci,"ip"); ipUlke=ipDeger(birinci,"country_name"); ipKod=ipDeger(birinci,"country_code");
          ipSehir=ipDeger(birinci,"city"); ipBolge=ipDeger(birinci,"region"); ipPosta=ipDeger(birinci,"postal");
          ipOrg=ipDeger(birinci,"org"); ipSaat=ipDeger(birinci,"timezone");
        }
        boolean eksik=ip.length()==0||ipUlke.length()==0||ipKod.length()==0||ipSehir.length()==0||
          ipBolge.length()==0||ipPosta.length()==0||ipOrg.length()==0||ipSaat.length()==0;
        if(eksik) {
          try {
            ikinci=ipJsonOku("https://ipwho.is/");
            if(!ikinci.has("success")||!ikinci.optBoolean("success",false)) throw new IOException("ipwho.is hata yaniti: "+ikinci.optString("message","gecersiz veya basarisiz servis yaniti"));
            JSONObject baglanti=ikinci.optJSONObject("connection");
            JSONObject saatDilimi=ikinci.optJSONObject("timezone");
            if(ip.length()==0)ip=ipDeger(ikinci,"ip");
            if(ipUlke.length()==0)ipUlke=ipDeger(ikinci,"country");
            if(ipKod.length()==0)ipKod=ipDeger(ikinci,"country_code");
            if(ipSehir.length()==0)ipSehir=ipDeger(ikinci,"city");
            if(ipBolge.length()==0)ipBolge=ipDeger(ikinci,"region");
            if(ipPosta.length()==0)ipPosta=ipDeger(ikinci,"postal");
            if(ipOrg.length()==0)ipOrg=ipDeger(baglanti,"isp");
            if(ipSaat.length()==0)ipSaat=ipDeger(saatDilimi,"id");
          } catch(Exception e) { hata2=String.valueOf(e.getMessage()); }
        }
      }
      boolean ipOk=ip.length()>0; String ipHata=ipKonumunuIste?"":"IP konumu kullanici tarafindan istenmedi.";
      if(ipKonumunuIste&&!ipOk)ipHata="IP konum servislerinden veri alinamadi. ipapi.co: "+hata1+" | ipwho.is: "+hata2;
      else if(ipKonumunuIste&&(ipUlke.length()==0||ipKod.length()==0||ipSehir.length()==0||ipBolge.length()==0||ipPosta.length()==0||ipOrg.length()==0||ipSaat.length()==0))
        ipHata="IP bulundu; servislerin saglayamadigi bazi alanlar bos kaldi.";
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

  @SimpleEvent(description = "KonumuGetir işleminin cihaz ve IP konumu sonuçlarını birlikte bildirir. IP konumu genel ağ çıkışına göre tahminidir.")
  public void KonumVeIPKonumSonucu(boolean cihazKonumuBasarili,double enlem,double boylam,String adres,
    String cihazSehri,String cihazUlkesi,String cihazPostaKodu,boolean ipKonumuBasarili,String ip,
    String ipUlkesi,String ipUlkeKodu,String ipSehri,String ipBolgesi,String ipPostaKodu,
    String ipServisSaglayici,String ipSaatDilimi,String cihazKonumHatasi,String ipKonumHatasi) {
    EventDispatcher.dispatchEvent(this,"KonumVeIPKonumSonucu",cihazKonumuBasarili,enlem,boylam,adres,
      cihazSehri,cihazUlkesi,cihazPostaKodu,ipKonumuBasarili,ip,ipUlkesi,ipUlkeKodu,ipSehri,ipBolgesi,
      ipPostaKodu,ipServisSaglayici,ipSaatDilimi,cihazKonumHatasi,ipKonumHatasi);
  }

  private JSONObject ipJsonOku(String adres) throws Exception {
    javax.net.ssl.HttpsURLConnection c=null;
    try {
      URL hedef=new URL(adres);
      String host=hedef.getHost();
      if(!"https".equalsIgnoreCase(hedef.getProtocol())||
          (hedef.getPort()!=-1&&hedef.getPort()!=443)||hedef.getUserInfo()!=null||
          !("ipapi.co".equalsIgnoreCase(host)||"ipwho.is".equalsIgnoreCase(host)))
        throw new SecurityException("IP konum istegi yalnizca izin verilen HTTPS servislerine gidebilir");
      // Hedefler sabit ve izin listelidir. Standart TLS/hostname dogrulamasi kullanilir;
      // genel medya indirme akisindaki DNS-sabitli ozel soket katmani burada kullanilmaz.
      java.net.URLConnection raw=hedef.openConnection(java.net.Proxy.NO_PROXY);
      if(!(raw instanceof javax.net.ssl.HttpsURLConnection))throw new IOException("IP konum HTTPS baglantisi kurulamadi");
      c=(javax.net.ssl.HttpsURLConnection)raw;
      c.setInstanceFollowRedirects(false);
      c.setRequestMethod("GET");
      c.setConnectTimeout(15000);c.setReadTimeout(15000);
      c.setRequestProperty("Accept","application/json");
      c.setRequestProperty("User-Agent","HaydutlarChat-Android");
      int kod=c.getResponseCode();
      if(kod>=300&&kod<400)throw new IOException("IP konum servisi guvenilmeyen bir adrese yonlendirdi; istek durduruldu");
      InputStream akis=(kod>=200&&kod<300)?c.getInputStream():c.getErrorStream();
      if(akis==null)throw new IOException("HTTP "+kod+" yaniti alindi");
      StringBuilder metin=new StringBuilder();BufferedReader okuyucu=new BufferedReader(new InputStreamReader(akis,"UTF-8"));
      try{
        char[] buf=new char[4096];int n;
        while((n=okuyucu.read(buf))!=-1){
          if(metin.length()+n>1024*1024)throw new IOException("IP konum yaniti 1 MB sinirini asti");
          metin.append(buf,0,n);
        }
      }finally{okuyucu.close();}
      if(kod<200||kod>=300){String hata=metin.length()>512?metin.substring(0,512):metin.toString();throw new IOException("HTTP "+kod+": "+hata);}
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
  // API 21-22 AES anahtari RSA ile AndroidKeyStore ozel anahtarina sarilir. Donanim
  // destegi cihaza baglidir; eski duz AES dosyalari ilk kullanimda migrate edilir.
  private static File yazilimAesAnahtarDosyasi(Context c,String alias)throws IOException{
    if(alias==null||!alias.matches("[A-Za-z0-9._-]{1,80}"))throw new IllegalArgumentException("Gecersiz anahtar adi");
    File dir=new File(c.getFilesDir(),"haydutlar_aes_keys");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("AES anahtar klasoru olusturulamadi");
    try{return new File(dir,hexDizisi(MessageDigest.getInstance("SHA-256").digest(alias.getBytes("UTF-8")))+".key");}
    catch(Exception e){throw new IOException("AES anahtar adi turetilemedi",e);}
  }
  // API 21-22: AES anahtari dogrudan dosyada tutulmaz; AndroidKeyStore'daki RSA anahtariyla sarilir.
  // Cihaz donanimi RSA anahtarini TEE/StrongBox benzeri donanimda tutabilir; bu garanti edilmez.
  private static String rsaSarmaAlias(String alias)throws Exception{
    return "haydutlar_wrap_"+hexDizisi(MessageDigest.getInstance("SHA-256").digest(alias.getBytes("UTF-8"))).substring(0,40);
  }
  private static KeyStore rsaSarmaKeyStore()throws Exception{
    KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return ks;
  }
  private static void rsaSarmaAnahtariHazirla(Context c,String alias)throws Exception{
    KeyStore ks=rsaSarmaKeyStore();String rsaAlias=rsaSarmaAlias(alias);
    if(ks.containsAlias(rsaAlias))return;
    java.util.Calendar bas=java.util.Calendar.getInstance(),son=(java.util.Calendar)bas.clone();son.add(java.util.Calendar.YEAR,30);
    java.security.KeyPairGenerator g=java.security.KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
    android.security.KeyPairGeneratorSpec spec=new android.security.KeyPairGeneratorSpec.Builder(c)
      .setAlias(rsaAlias).setSubject(new javax.security.auth.x500.X500Principal("CN=Haydutlar-"+rsaAlias))
      .setSerialNumber(java.math.BigInteger.ONE).setStartDate(bas.getTime()).setEndDate(son.getTime())
      .setKeySize(2048).build();
    g.initialize(spec);g.generateKeyPair();
  }
  private static File yazilimAesSarmaliDosyasi(Context c,String alias)throws IOException{
    File raw=yazilimAesAnahtarDosyasi(c,alias);
    return new File(raw.getParentFile(),raw.getName().replace(".key",".wrapped"));
  }
  private static void byteDizisiniAtomikYaz(File hedef,byte[] veri)throws IOException{
    File tmp=File.createTempFile("keywrap_","tmp",hedef.getParentFile());
    try{
      FileOutputStream out=new FileOutputStream(tmp);
      try{out.write(veri);out.flush();out.getFD().sync();}finally{out.close();}
      tmp.setReadable(false,false);tmp.setReadable(true,true);tmp.setWritable(false,false);tmp.setWritable(true,true);
      if(!tmp.renameTo(hedef)){
        if(hedef.exists())throw new IOException("Anahtar sarmali hedef dosyasi zaten var");
        throw new IOException("Anahtar sarmali atomik kaydedilemedi");
      }
    }finally{if(tmp.exists())tmp.delete();}
  }
  private static synchronized SecretKey yazilimAesAnahtari(Context c,String alias,boolean olustur)throws Exception{
    File legacy=yazilimAesAnahtarDosyasi(c,alias),wrapped=yazilimAesSarmaliDosyasi(c,alias);
    if(!wrapped.isFile()&&!legacy.isFile()&&!olustur)throw new SecurityException("Bu cihazda gerekli uygulama AES anahtari yok");
    if(wrapped.isFile()&&!rsaSarmaKeyStore().containsAlias(rsaSarmaAlias(alias)))
      throw new SecurityException("RSA AndroidKeyStore anahtari kayip; sarilmis AES anahtari guvenli bicimde acilamiyor");
    rsaSarmaAnahtariHazirla(c,alias);
    byte[] raw=null;
    if(wrapped.isFile()){
      byte[] zarf=new byte[wrapped.length()>0?(int)wrapped.length():0];
      if(zarf.length!=256)throw new IOException("RSA ile sarilmis AES anahtar dosyasi boyutu gecersiz");
      FileInputStream in=new FileInputStream(wrapped);
      try{int off=0,n;while(off<zarf.length&&(n=in.read(zarf,off,zarf.length-off))!=-1)off+=n;
        if(off!=zarf.length||in.read()!=-1)throw new IOException("AES anahtar sarmali eksik veya bozuk");}
      finally{in.close();}
      try{
        java.security.Key privateKey=rsaSarmaKeyStore().getKey(rsaSarmaAlias(alias),null);
        Cipher cp=Cipher.getInstance("RSA/ECB/PKCS1Padding");cp.init(Cipher.DECRYPT_MODE,privateKey);raw=cp.doFinal(zarf);
      }finally{Arrays.fill(zarf,(byte)0);}
    }else{
      if(legacy.isFile()){
        raw=new byte[32];FileInputStream in=new FileInputStream(legacy);
        try{int off=0,n;while(off<raw.length&&(n=in.read(raw,off,raw.length-off))!=-1)off+=n;
          if(off!=32||in.read()!=-1)throw new IOException("Eski AES anahtar dosyasi bozuk");}
        finally{in.close();}
      }else{raw=new byte[32];new SecureRandom().nextBytes(raw);}
      if(raw.length!=32)throw new IOException("AES anahtar uzunlugu gecersiz");
      Cipher cp=Cipher.getInstance("RSA/ECB/PKCS1Padding");
      cp.init(Cipher.ENCRYPT_MODE,rsaSarmaKeyStore().getCertificate(rsaSarmaAlias(alias)).getPublicKey());
      byte[] zarf=cp.doFinal(raw);
      try{byteDizisiniAtomikYaz(wrapped,zarf);}finally{Arrays.fill(zarf,(byte)0);}
      if(legacy.exists()&&!legacy.delete())android.util.Log.w("HaydutlarChat","Eski acik AES anahtar dosyasi silinemedi; sarilmis kopya olusturuldu");
    }
    try{
      if(raw.length!=32)throw new IOException("Cozulen AES anahtari 256 bit degil");
      return new SecretKeySpec(raw,"AES");
    }finally{Arrays.fill(raw,(byte)0);}
  }
  private SecretKey aesAnahtariniAl(String alias,boolean olustur)throws Exception{
    if(alias==null||!alias.matches("[A-Za-z0-9._-]{1,80}"))throw new IllegalArgumentException("Gecersiz anahtar adi");
    if(Build.VERSION.SDK_INT<23)return yazilimAesAnahtari(context,alias,olustur);
    KeyStore ks=androidKeyStore();
    if(!ks.containsAlias(alias)){
      if(!olustur)throw new SecurityException("Bu cihazda gerekli Keystore anahtari yok");
      KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
      g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256).setRandomizedEncryptionRequired(true).build());g.generateKey();
    }
    return (SecretKey)ks.getKey(alias,null);
  }
  private void aesAnahtariOlustur(String alias)throws Exception{aesAnahtariniAl(alias,true);}
  private boolean aesAnahtariVarMi(String alias)throws Exception{
    return Build.VERSION.SDK_INT<23?(yazilimAesSarmaliDosyasi(context,alias).isFile()||yazilimAesAnahtarDosyasi(context,alias).isFile()):androidKeyStore().containsAlias(alias);
  }
  private boolean aesAnahtariniSil(String alias)throws Exception{
    if(Build.VERSION.SDK_INT<23){
      boolean ok=true;File f=yazilimAesAnahtarDosyasi(context,alias),w=yazilimAesSarmaliDosyasi(context,alias);
      if(f.exists()&&!f.delete())ok=false;if(w.exists()&&!w.delete())ok=false;
      try{KeyStore ks=rsaSarmaKeyStore();String ra=rsaSarmaAlias(alias);if(ks.containsAlias(ra))ks.deleteEntry(ra);}catch(Exception e){ok=false;}
      return ok;
    }
    KeyStore ks=androidKeyStore();if(ks.containsAlias(alias))ks.deleteEntry(alias);return !ks.containsAlias(alias);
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
    javax.crypto.SecretKey k=aesAnahtariniAl(alias,true);
    Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,k);
    byte[] encrypted=c.doFinal((veri==null?"":veri).getBytes("UTF-8"));
    return metinPaketiOlustur("HCHAT-AES-GCM-1",android.util.Base64.encodeToString(c.getIV(),android.util.Base64.NO_WRAP),
      android.util.Base64.encodeToString(encrypted,android.util.Base64.NO_WRAP));
  }
  private String aesCoz(String alias,String paket) throws Exception {
    String[] alan=metinPaketiCoz(paket,"HCHAT-AES-GCM-1",2);
    javax.crypto.SecretKey k=aesAnahtariniAl(alias,false);
    Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(128,android.util.Base64.decode(alan[0],android.util.Base64.DEFAULT)));
    return new String(c.doFinal(android.util.Base64.decode(alan[1],android.util.Base64.DEFAULT)),"UTF-8");
  }
  private static String hexDizisi(byte[] b) {
    StringBuilder s=new StringBuilder(); for(byte x:b) s.append(String.format(Locale.US,"%02X",x&255)); return s.toString();
  }
  private static String sha256Hex(byte[] b) throws Exception {
    return hexDizisi(MessageDigest.getInstance("SHA-256").digest(b));
  }

  private boolean CihazSifrelemeAnahtariOlusturSonuc(){
    try{aesAnahtariOlustur(USER_AES_ALIAS);return true;}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Android 5.0+ cihazlarda yerel AES-256-GCM anahtarını hazırlar. Android 6+ Keystore kullanır; Android 5.0-5.1 uygulama özel alanında yazılım anahtarı kullanır ve donanım koruması sağlamaz.")
  public void CihazSifrelemeAnahtariOlustur(){
    boolean sonuc=CihazSifrelemeAnahtariOlusturSonuc();
    IslemSonucu("CihazSifrelemeAnahtariOlustur",sonuc,sonuc?"Cihaz sifreleme anahtari hazir.":"Cihaz anahtari hazirlanamadi.");
  }
  @SimpleFunction(description="Android 5.0+ cihazlarda metni cihaz AES-GCM anahtarıyla sürümlü TXT paketine dönüştürür; Android 5.0-5.1 anahtarları uygulama özel alanında saklanır.")
  public String CihazAnahtariylaSifrele(String metin){
    try{return aesSifrele(USER_AES_ALIAS,metin);}catch(Exception e){return "";}
  }
  @SimpleFunction(description="TXT şifre paketini yalnızca aynı cihazdaki AES anahtarıyla açar; Android 5.0-5.1 anahtarı uygulama özel alanından okunur.")
  public String CihazAnahtariylaSifreCoz(String sifreliMetin){
    try{return aesCoz(USER_AES_ALIAS,sifreliMetin);}catch(Exception e){return "";}
  }
  @SimpleFunction(description="Bu cihazda yerel şifreleme anahtarı bulunup bulunmadığını bildirir.")
  public boolean CihazAnahtariVarMi(){
    try{return aesAnahtariVarMi(USER_AES_ALIAS);}catch(Exception e){return false;}
  }
  private boolean CihazAnahtariniSilSonuc(){
    try{return aesAnahtariniSil(USER_AES_ALIAS);}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Bu cihazın yerel şifreleme anahtarını siler; bu anahtarla şifrelenmiş eski veriler artık açılamaz.")
  public void CihazAnahtariniSil(){
    boolean sonuc=CihazAnahtariniSilSonuc();
    IslemSonucu("CihazAnahtariniSil",sonuc,sonuc?"Cihaz sifreleme anahtari silindi.":"Cihaz anahtari silinemedi.");
  }

      @SimpleFunction(description="Yerel anahtar veya Android ID tabanlı sabit bir kimlik özeti verir. Donanım bütünlüğünü, cihaz sahipliğini veya donanım doğrulamasını (attestation) kanıtlamaz.")
  public String CihazKimlikParmakIziniGetir(String anahtarAdi) {
    try {
      String base=guvenliEtiket(anahtarAdi);if(base.length()==0)return "";
      if(Build.VERSION.SDK_INT<23){
        String androidId=Settings.Secure.getString(context.getContentResolver(),Settings.Secure.ANDROID_ID);
        if(androidId==null||androidId.length()==0)return "";
        return hexDizisi(MessageDigest.getInstance("SHA-256").digest((context.getPackageName()+":"+androidId+":"+base).getBytes("UTF-8")));
      }
      String identityAlias=base+"_identity_ec";
      KeyStore ks=androidKeyStore();
      java.security.cert.Certificate cert=ks.getCertificate(identityAlias);
      if(cert==null){
        if(ks.containsAlias(identityAlias))return "";
        java.security.KeyPairGenerator generator=java.security.KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC,"AndroidKeyStore");
        KeyGenParameterSpec spec=new KeyGenParameterSpec.Builder(identityAlias,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
          .setAlgorithmParameterSpec(new java.security.spec.ECGenParameterSpec("secp256r1"))
          .setDigests(KeyProperties.DIGEST_SHA256).build();
        generator.initialize(spec);generator.generateKeyPair();cert=ks.getCertificate(identityAlias);
      }
      if(cert==null||cert.getPublicKey()==null)return "";
      return hexDizisi(MessageDigest.getInstance("SHA-256").digest(cert.getPublicKey().getEncoded()));
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Cihaz kimlik parmak izi olusturulamadi",e);return "";}
  }
    

  // PAROLA KORUMALI TASINABILIR TXT YEDEKLEME MOTORU.
  private static final String TXT_YEDEK_KASA_ALIAS = "haydutlar_txt_backup_local_v1";
  private static final int TXT_YEDEK_ITERASYON = 600000;
  private static final long TXT_YEDEK_MAKS_ACIK_BAYT = 64L*1024L*1024L;
  private static final long TXT_YEDEK_MAKS_DOSYA_BAYT = 100L*1024L*1024L;

  private static SecretKey txtYerelAnahtar(Context c)throws Exception{
    if(Build.VERSION.SDK_INT<23)return yazilimAesAnahtari(c,TXT_YEDEK_KASA_ALIAS,true);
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
  private boolean txtYedekOnbellegeYaz(String veri){return txtYedekOnbellegeYaz(context,veri);}
  private static boolean txtYedekOnbellegeYaz(Context c,String veri){
    File temp=null,backup=null,target=null;byte[] plain=null,encrypted=null;
    try{
      String v=firebaseMetniniNormalizeEt(veri==null?"":veri);plain=v.getBytes("UTF-8");
      if(plain.length>TXT_YEDEK_MAKS_ACIK_BAYT)return false;
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,txtYerelAnahtar(c));
      encrypted=cp.doFinal(plain);target=txtYedekOnbellekDosyasi(c);
      temp=new File(target.getParentFile(),target.getName()+".tmp");backup=new File(target.getParentFile(),target.getName()+".bak");
      if(backup.exists()){
        if(!target.exists()&&!backup.renameTo(target))throw new IOException("Onceki TXT onbellek kurtarma kopyasi geri alinamadi: "+backup.getAbsolutePath());
        else if(target.exists()&&!backup.delete())android.util.Log.w("HaydutlarChat","Eski TXT onbellek yedegi silinemedi: "+backup.getAbsolutePath());
      }
      FileOutputStream out=new FileOutputStream(temp,false);
      try{out.write(cp.getIV());out.write(encrypted);out.flush();out.getFD().sync();}finally{out.close();}
      if(target.exists()&&!target.renameTo(backup))throw new IOException("Onceki TXT onbellek guvenli sekilde yedeklenemedi");
      if(!temp.renameTo(target)){
        if(backup.exists()&&!backup.renameTo(target))
          throw new IOException("Yeni TXT onbellek etkinlestirilemedi; kurtarma kopyasi korunuyor: "+backup.getAbsolutePath());
        throw new IOException("Yeni TXT onbellek etkinlestirilemedi; onceki onbellek geri alindi");
      }
      if(backup.exists()&&!backup.delete())android.util.Log.w("HaydutlarChat","Eski TXT onbellek yedegi silinemedi: "+backup.getAbsolutePath());
      c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit().putBoolean("txtCacheReady",true).apply();
      return true;
    }catch(Exception e){
      if(temp!=null&&temp.exists())temp.delete();
      if(backup!=null&&backup.exists()&&target!=null&&!target.exists()&&!backup.renameTo(target))
        android.util.Log.e("HaydutlarChat","TXT onbellek kurtarma kopyasi korunuyor: "+backup.getAbsolutePath(),e);
      android.util.Log.e("HaydutlarChat","TXT yedek onbellegi korunamadi",e);return false;}
    finally{if(plain!=null)Arrays.fill(plain,(byte)0);if(encrypted!=null)Arrays.fill(encrypted,(byte)0);}
  }
  // Android 6/7 (API 23-25) PBKDF2WithHmacSHA256 SecretKeyFactory saglamaz.
  // Once standart provider kullanilir; algoritma bulunmazsa RFC 8018 PBKDF2-HMAC-SHA256
  // ayni UTF-8 parola kodlamasiyla Mac API'si uzerinden hesaplanir.
  private static byte[] pbkdf2HmacSha256(char[] password,byte[] salt,int iterations,int bits)throws Exception{
    if(password==null||salt==null||iterations<1||bits<8||bits%8!=0)
      throw new IllegalArgumentException("Gecersiz PBKDF2 parametreleri");
    PBEKeySpec spec=new PBEKeySpec(password,salt,iterations,bits);
    try{
      try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
      catch(java.security.NoSuchAlgorithmException destekYok){
        java.nio.ByteBuffer encodedPassword=java.nio.charset.StandardCharsets.UTF_8.encode(java.nio.CharBuffer.wrap(password));
        byte[] parolaBytes=new byte[encodedPassword.remaining()];encodedPassword.get(parolaBytes);
        if(encodedPassword.hasArray())Arrays.fill(encodedPassword.array(),(byte)0);
        else{encodedPassword.clear();while(encodedPassword.hasRemaining())encodedPassword.put((byte)0);}
        byte[] sonuc=new byte[bits/8],girdi=new byte[salt.length+4],u=null,t=null;
        try{
          Mac mac=Mac.getInstance("HmacSHA256");
          mac.init(new SecretKeySpec(parolaBytes,"HmacSHA256"));
          System.arraycopy(salt,0,girdi,0,salt.length);
          int h=mac.getMacLength(),blokSayisi=(sonuc.length+h-1)/h,offset=0;
          for(int blok=1;blok<=blokSayisi;blok++){
            girdi[salt.length]=(byte)(blok>>>24);girdi[salt.length+1]=(byte)(blok>>>16);
            girdi[salt.length+2]=(byte)(blok>>>8);girdi[salt.length+3]=(byte)blok;
            u=mac.doFinal(girdi);t=u.clone();
            for(int tur=1;tur<iterations;tur++){
              byte[] sonraki=mac.doFinal(u);Arrays.fill(u,(byte)0);u=sonraki;
              for(int k=0;k<h;k++)t[k]^=u[k];
            }
            int kopya=Math.min(h,sonuc.length-offset);
            System.arraycopy(t,0,sonuc,offset,kopya);offset+=kopya;
            Arrays.fill(u,(byte)0);Arrays.fill(t,(byte)0);u=null;t=null;
          }
          return sonuc;
        }catch(Exception e){Arrays.fill(sonuc,(byte)0);throw e;}
        finally{
          Arrays.fill(parolaBytes,(byte)0);Arrays.fill(girdi,(byte)0);
          if(u!=null)Arrays.fill(u,(byte)0);if(t!=null)Arrays.fill(t,(byte)0);
        }
      }
    }finally{spec.clearPassword();}
  }
  private static byte[] txtPbkdf2(String parola,byte[] salt)throws Exception{
    if(parola==null)throw new IllegalArgumentException("Parola bos");
    char[] chars=parola.toCharArray();
    try{return pbkdf2HmacSha256(chars,salt,TXT_YEDEK_ITERASYON,256);}
    finally{Arrays.fill(chars,'\0');}
  }

  private static boolean txtYedekBasligiMi(String header){
    return "HAYDUTLAR-TXT-BACKUP-1".equals(header)||"HAYDUTLAR-TXT-BACKUP-2".equals(header);
  }

  private static String headerLinesBaslikDegeri(String raw){
    if(raw==null)return "Bilinmiyor";
    int end=raw.indexOf('\n');return end<0?raw:raw.substring(0,end);
  }


  private static boolean txtYedekMetniMi(String raw){
    return raw!=null&&(raw.startsWith("HAYDUTLAR-TXT-BACKUP-1\n")||raw.startsWith("HAYDUTLAR-TXT-BACKUP-2\n"));
  }
  private static byte[] txtPbkdf2V2(String parola,byte[] salt)throws Exception{
    if(parola==null)throw new IllegalArgumentException("Parola bos");
    char[] chars=parola.toCharArray();
    try{return pbkdf2HmacSha256(chars,salt,TXT_YEDEK_ITERASYON,512);}
    finally{Arrays.fill(chars,'\0');}
  }
  private static byte[] txtYedekParolaKontrolOzeti(byte[] checkKey,long created,String saltB64,String ivB64)throws Exception{
    Mac mac=Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(checkKey,"HmacSHA256"));
    String material="HAYDUTLAR-TXT-PASSWORD-CHECK-2|VERSION=2|CREATED="+created+
      "|KDF=PBKDF2-HMAC-SHA256|ITERATIONS="+TXT_YEDEK_ITERASYON+
      "|CIPHER=AES-256-GCM|COMPRESSION=GZIP|SALT="+saltB64+"|IV="+ivB64;
    return mac.doFinal(material.getBytes("UTF-8"));
  }
  private static boolean txtYedekParolasiV2Dogrula(byte[] checkKey,String verifyB64,long created,String saltB64,String ivB64)throws Exception{
    byte[] expected=null,provided=null;
    try{
      expected=txtYedekParolaKontrolOzeti(checkKey,created,saltB64,ivB64);
      provided=android.util.Base64.decode(verifyB64,android.util.Base64.DEFAULT);
      return provided.length==32&&MessageDigest.isEqual(expected,provided);
    }finally{if(expected!=null)Arrays.fill(expected,(byte)0);if(provided!=null)Arrays.fill(provided,(byte)0);}
  }
  private static String txtYedekAadV2(long created,String saltB64,String ivB64,String verifyB64){
    return "HAYDUTLAR-TXT-BACKUP-2\nVERSION=2\nCREATED="+created+
      "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS="+TXT_YEDEK_ITERASYON+
      "\nCIPHER=AES-256-GCM\nCOMPRESSION=GZIP\nSALT="+saltB64+
      "\nIV="+ivB64+"\nVERIFY="+verifyB64;
  }


  private static String txtYedekAad(long created,String saltB64,String ivB64){
    return "HAYDUTLAR-TXT-BACKUP-1\nVERSION=1\nCREATED="+created+
      "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS="+TXT_YEDEK_ITERASYON+
      "\nCIPHER=AES-256-GCM\nCOMPRESSION=GZIP\nSALT="+saltB64+"\nIV="+ivB64;
  }
  private static String txtYedekOlustur(Context c,String veri,String parola)throws Exception{
    return txtYedekOlustur(c,veri,parola,null);
  }
  private static String txtYedekOlustur(Context c,String veri,String parola,JSONObject progressTask)throws Exception{

    byte[] plain=(veri==null?"":veri).getBytes("UTF-8");
    if(plain.length>TXT_YEDEK_MAKS_ACIK_BAYT)throw new IOException("Acik veri 64 MB sinirini asti");
    byte[] compressed=null,salt=new byte[16],iv=new byte[12],derived=null,key=null,checkKey=null,verifyBytes=null,encrypted=null;
    SharedPreferences progressStore=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    progressStore.edit().putInt("progress",55).putLong("lastProgressAt",System.currentTimeMillis()).commit();
    if(progressTask!=null)progressTask.put("ilerlemeYuzdesi",55);
    try{
      compressed=gzipBytes(plain);SecureRandom random=new SecureRandom();random.nextBytes(salt);random.nextBytes(iv);
      String saltB64=android.util.Base64.encodeToString(salt,android.util.Base64.NO_WRAP);
      String ivB64=android.util.Base64.encodeToString(iv,android.util.Base64.NO_WRAP);
      long created=System.currentTimeMillis();
      // PBKDF2 512-bit output is split into independent AES and password-check keys.
      derived=txtPbkdf2V2(parola,salt);
      key=Arrays.copyOfRange(derived,0,32);checkKey=Arrays.copyOfRange(derived,32,64);
      verifyBytes=txtYedekParolaKontrolOzeti(checkKey,created,saltB64,ivB64);
      String verifyB64=android.util.Base64.encodeToString(verifyBytes,android.util.Base64.NO_WRAP);
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
      cp.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cp.updateAAD(txtYedekAadV2(created,saltB64,ivB64,verifyB64).getBytes("UTF-8"));
      encrypted=cp.doFinal(compressed);
      progressStore.edit().putInt("progress",70).putLong("lastProgressAt",System.currentTimeMillis()).commit();
      if(progressTask!=null)progressTask.put("ilerlemeYuzdesi",70);

      String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date(created));
      String fileName="haydutlar_yedek_"+stamp+".txt";
      String fileText="HAYDUTLAR-TXT-BACKUP-2\nVERSION=2\nCREATED="+created+
        "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS="+TXT_YEDEK_ITERASYON+
        "\nCIPHER=AES-256-GCM\nCOMPRESSION=GZIP\nSALT="+saltB64+
        "\nIV="+ivB64+"\nVERIFY="+verifyB64+
        "\nDATA="+android.util.Base64.encodeToString(encrypted,android.util.Base64.NO_WRAP)+"\n";
      byte[] outputBytes=fileText.getBytes("UTF-8");String targetPath;
      try{
        File target=new File(otomatikOrtakYedekDizini(c),fileName);dosyayiAtomikYaz(target,outputBytes);targetPath=target.getAbsolutePath();
      }finally{Arrays.fill(outputBytes,(byte)0);}
      progressStore.edit().putInt("progress",85).putLong("lastProgressAt",System.currentTimeMillis()).commit();
      if(progressTask!=null)progressTask.put("ilerlemeYuzdesi",85);
      String verified=txtYedekCoz(c,targetPath,parola);
      if(!veri.equals(verified))throw new IOException("TXT yedek yazim sonrasi dogrulamadan gecemedi");
      progressStore.edit().putInt("progress",95).putLong("lastProgressAt",System.currentTimeMillis()).commit();
      if(progressTask!=null)progressTask.put("ilerlemeYuzdesi",95);
      return targetPath;
    }finally{
      Arrays.fill(plain,(byte)0);if(compressed!=null)Arrays.fill(compressed,(byte)0);
      Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);
      if(derived!=null)Arrays.fill(derived,(byte)0);if(key!=null)Arrays.fill(key,(byte)0);
      if(checkKey!=null)Arrays.fill(checkKey,(byte)0);if(verifyBytes!=null)Arrays.fill(verifyBytes,(byte)0);
      if(encrypted!=null)Arrays.fill(encrypted,(byte)0);
    }

  }
  private static File otomatikTamamlananKatalogDosyasi(Context c)throws IOException{
    File directory=new File(c.getFilesDir(),"haydutlar_auto_backups");
    if(!directory.exists()&&!directory.mkdirs())throw new IOException("Otomatik yedek klasoru olusturulamadi");
    return new File(directory,"tamamlanan_yedekler.json");
  }


  private static void otomatikYedekAnahtariniKaydet(Context c,String keyId,byte[] raw,boolean makeCurrent)throws Exception{
    if(keyId==null||!keyId.matches("[A-Fa-f0-9-]{16,64}")||raw==null||raw.length!=32)
      throw new SecurityException("Yedek anahtari veya kimligi gecersiz");
    SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    JSONObject ring=new JSONObject(p.getString("backupDataKeyRing","{}"));
    if(ring.has(keyId)){
      byte[] existing=android.util.Base64.decode(txtYerelCoz(c,ring.getString(keyId)),android.util.Base64.DEFAULT);
      try{if(!MessageDigest.isEqual(existing,raw))throw new SecurityException("Ayni anahtar kimligi farkli anahtar malzemesi tasiyor");}
      finally{Arrays.fill(existing,(byte)0);}
    }else{
      if(ring.length()>=100)throw new IOException("Anahtar arsivi sinirina ulasildi; eski anahtarlar otomatik silinmez");
      String protectedBlob=txtYerelSifrele(c,android.util.Base64.encodeToString(raw,android.util.Base64.NO_WRAP));
      ring.put(keyId,protectedBlob);
    }
    SharedPreferences.Editor edit=p.edit().putString("backupDataKeyRing",ring.toString()).putInt("backupDataKeyVersion",1);
    if(makeCurrent||!p.contains("backupDataKeyId"))edit.putString("backupDataKeyId",keyId);
    if(!edit.commit())throw new IOException("Yedekleme anahtari korumali kasaya kaydedilemedi");
  }
  private static String otomatikYedekAnahtarKimligi(Context c,boolean create)throws Exception{
    SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    String id=p.getString("backupDataKeyId","");JSONObject ring=new JSONObject(p.getString("backupDataKeyRing","{}"));
    if(id.length()>0&&ring.has(id))return id;
    if(!create)return "";
    byte[] raw=new byte[32];new SecureRandom().nextBytes(raw);String next=UUID.randomUUID().toString();
    try{otomatikYedekAnahtariniKaydet(c,next,raw,true);}finally{Arrays.fill(raw,(byte)0);}
    return next;
  }
  private static byte[] otomatikYedekAnahtariGetir(Context c,String keyId,boolean create)throws Exception{
    String id=keyId==null||keyId.length()==0?otomatikYedekAnahtarKimligi(c,create):keyId;
    SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    JSONObject ring=new JSONObject(p.getString("backupDataKeyRing","{}"));
    if(!ring.has(id)){
      if(!create)throw new SecurityException("Yedek anahtari bu cihazda bulunamadi: "+id);
      byte[] raw=new byte[32];new SecureRandom().nextBytes(raw);
      try{otomatikYedekAnahtariniKaydet(c,id,raw,true);}finally{Arrays.fill(raw,(byte)0);}
      ring=new JSONObject(p.getString("backupDataKeyRing","{}"));
    }
    byte[] raw=android.util.Base64.decode(txtYerelCoz(c,ring.getString(id)),android.util.Base64.DEFAULT);
    if(raw.length!=32){Arrays.fill(raw,(byte)0);throw new SecurityException("Yedek anahtari uzunlugu gecersiz");}
    return raw;
  }
  private static String otomatikChunkDosyaAdi(String hash,String keyId){
    return hash+(keyId==null||keyId.length()==0?"":"_"+keyId)+".chunk";
  }
  private static String otomatikChunkSifrele(Context c,String keyId,byte[] plain)throws Exception{
    String id=keyId==null||keyId.length()==0?otomatikYedekAnahtarKimligi(c,true):keyId;
    byte[] key=otomatikYedekAnahtariGetir(c,id,false),encrypted=null;
    try{
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));
      cp.updateAAD(("HAYDUTLAR-AUTO-CHUNK-2|"+id).getBytes("UTF-8"));encrypted=cp.doFinal(plain);
      return "HAYDUTLAR-AUTO-CHUNK-2\nKEY_ID="+id+"\nIV="+android.util.Base64.encodeToString(cp.getIV(),2)+
        "\nDATA="+android.util.Base64.encodeToString(encrypted,2);
    }finally{Arrays.fill(key,(byte)0);if(encrypted!=null)Arrays.fill(encrypted,(byte)0);}
  }
  private byte[] otomatikChunkAc(Context c,String stored)throws Exception{
    if(stored!=null&&stored.startsWith("HAYDUTLAR-AUTO-CHUNK-2")){
      String[] lines=stored.split("\\n");String id=txtAlan(lines,"KEY_ID=");
      byte[] iv=android.util.Base64.decode(txtAlan(lines,"IV="),2);
      byte[] encrypted=android.util.Base64.decode(txtAlan(lines,"DATA="),2),key=null;
      try{
        if(id.length()==0||iv.length!=12||encrypted.length<16)throw new IOException("Sifreli parca basligi gecersiz");
        key=otomatikYedekAnahtariGetir(c,id,false);
        Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
        cp.updateAAD(("HAYDUTLAR-AUTO-CHUNK-2|"+id).getBytes("UTF-8"));return cp.doFinal(encrypted);
      }finally{Arrays.fill(iv,(byte)0);Arrays.fill(encrypted,(byte)0);if(key!=null)Arrays.fill(key,(byte)0);}
    }
    return android.util.Base64.decode(aesCoz(AUTO_BACKUP_ALIAS,stored),android.util.Base64.DEFAULT);
  }


  private static JSONObject otomatikTamamlananKaydiIDGetir(Context c,String id)throws Exception{
    if(id==null||id.length()==0)return null;
    File catalog=otomatikTamamlananKatalogDosyasi(c);if(!catalog.isFile())return null;
    JSONArray records=new JSONArray(dosyaOkuStatik(catalog,4L*1024L*1024L));
    for(int i=0;i<records.length();i++){
      JSONObject item=records.getJSONObject(i);
      if(id.equals(item.optString("yedeklemeID",""))){
        String path=item.optString("dosyaYolu","");
        if(!otomatikYedekDosyasiVar(c,path)||otomatikYedekDosyaBoyutu(c,path)<=0L)throw new IOException("Zincirdeki yedek dosyası eksik veya erişilemiyor: "+id);
        return item;
      }
    }
    return null;
  }
  private static boolean otomatikArtimliZinciriDogrula(Context c,JSONObject target)throws Exception{
    if(target.optBoolean("portableStandalone",false)||!target.has("anaYedeklemeID"))return true;
    String baseId=target.optString("anaYedeklemeID","");
    JSONObject base=otomatikTamamlananKaydiIDGetir(c,baseId);
    if(base==null||!"tam".equals(base.optString("yedeklemeTuru","")))return false;
    String previous=target.optString("oncekiArtimliYedeklemeID","");
    int expected=target.optInt("zincirIndeksi",1)-1;
    HashSet<String> visited=new HashSet<String>();
    while(previous.length()>0){
      if(!visited.add(previous)||visited.size()>1000)return false;
      JSONObject record=otomatikTamamlananKaydiIDGetir(c,previous);
      if(record==null||!"artimli".equals(record.optString("yedeklemeTuru","")))return false;
      JSONObject manifest=new JSONObject(dosyaYolundanMetinOku(c,record.getString("dosyaYolu"),90L*1024L*1024L));
      if(!baseId.equals(manifest.optString("anaYedeklemeID",""))||manifest.optInt("zincirIndeksi",-1)!=expected)return false;
      previous=manifest.optString("oncekiArtimliYedeklemeID","");
      expected--;
    }
    return expected==0;
  }

  private static JSONObject otomatikSonKaydiTureGore(Context c,String type)throws Exception{
    File catalog=otomatikTamamlananKatalogDosyasi(c);if(!catalog.isFile())return null;
    JSONArray records=new JSONArray(dosyaOkuStatik(catalog,4L*1024L*1024L));
    for(int i=records.length()-1;i>=0;i--){
      JSONObject item=records.getJSONObject(i);
      if(!type.equals(item.optString("yedeklemeTuru","")))continue;
      String path=item.optString("dosyaYolu","");
      if(!otomatikYedekDosyasiVar(c,path)||otomatikYedekDosyaBoyutu(c,path)<=0L)
        throw new IOException("Son "+type+" yedeği eksik veya erişilemiyor; zincir atlanmadı");
      return item;
    }
    return null;
  }

  private static String otomatikDosyaSha256(File file)throws Exception{
    MessageDigest digest=MessageDigest.getInstance("SHA-256");InputStream input=new FileInputStream(file);
    byte[] buffer=new byte[8192];int read;
    try{while((read=input.read(buffer))!=-1)digest.update(buffer,0,read);}finally{input.close();}
    return hexDizisi(digest.digest());
  }
  private static void otomatikTamamlananYedegiKaydet(Context c,String backupId,String filePath,long createdAt,String backupType)throws Exception{
    otomatikTamamlananYedegiKaydet(c,backupId,filePath,createdAt,backupType,"",0L,"");
  }
  private static void otomatikTamamlananYedegiKaydet(Context c,String backupId,String filePath,long createdAt,String backupType,
      String periodId,long targetAt,String taskId)throws Exception{
    if(filePath==null||filePath.length()==0||!otomatikYedekDosyasiVar(c,filePath))throw new IOException("Tamamlanan yedek dosyası bulunamadı");
    long backupSize=otomatikYedekDosyaBoyutu(c,filePath);if(backupSize<=0L)throw new IOException("Tamamlanan yedek boyutu doğrulanamadı");
    String checksum=otomatikYedekDosyaSha256(c,filePath),backupName=otomatikYedekDosyaAdi(c,filePath);
    File catalog=otomatikTamamlananKatalogDosyasi(c);JSONArray records=new JSONArray();
    if(catalog.isFile()){String old=dosyaOkuStatik(catalog,4L*1024L*1024L);if(old.trim().length()>0)records=new JSONArray(old);}
    for(int i=0;i<records.length();i++)if(backupId.equals(records.getJSONObject(i).optString("yedeklemeID")))throw new IOException("Tekrarlanan yedekleme kimligi");
    JSONObject item=new JSONObject();item.put("yedeklemeID",backupId);item.put("dosyaYolu",filePath);
    item.put("dosyaURI",filePath.startsWith("content://")?filePath:"");item.put("dosyaAdi",backupName);item.put("dosyaBoyutu",backupSize);
    item.put("olusturulmaZamani",createdAt);item.put("gercekOlusturulmaZamani",createdAt);
    item.put("yedeklemeTuru",backupType);item.put("sha256",checksum);
    item.put("butunlukDurumu","Dogrulandi");item.put("durum","Tamamlandi");
    if(periodId!=null&&periodId.length()>0){
      item.put("calismaDonemiID",periodId);item.put("hedefYedeklemeZamani",targetAt);
      item.put("gorevID",taskId==null?"":taskId);
    }
    records.put(item);while(records.length()>1000)records.remove(0);
    dosyayiAtomikYaz(catalog,records.toString().getBytes("UTF-8"));
  }

  private static String otomatikGeriDonusNoktasiOlustur(Context c)throws Exception{
    String current=txtYedekOnbellekGetir(c);
    if(current==null||current.length()==0)throw new IOException("Geri donus noktasi icin mevcut uygulama verisi yok");
    String password=txtYedekParolasiniGetir(c);long now=System.currentTimeMillis();
    String path=txtYedekOlustur(c,current,password),id=UUID.randomUUID().toString();
    try{
      otomatikTamamlananYedegiKaydet(c,id,path,now,"geri_donus");
      if(!c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .putString("lastRollbackBackupId",id).putString("lastRollbackPath",path).putLong("lastRollbackAt",now).commit())
        throw new IOException("Geri donus noktasi kaydi tamamlanamadi");
      return path;
    }catch(Exception e){otomatikYedekDosyasiniSil(c,path);throw e;}
  }

  private static JSONObject otomatikSonTamamlananKaydiGetir(Context c)throws Exception{
    File catalog=otomatikTamamlananKatalogDosyasi(c);if(!catalog.isFile())return null;
    String raw=dosyaOkuStatik(catalog,4L*1024L*1024L);JSONArray records=new JSONArray(raw);
    for(int i=records.length()-1;i>=0;i--){
      JSONObject item=records.getJSONObject(i);
      if("geri_donus".equals(item.optString("yedeklemeTuru","")))continue;
      String path=item.optString("dosyaYolu","");
      if(otomatikYedekDosyasiVar(c,path)&&otomatikYedekDosyaBoyutu(c,path)>0L)return item;
    }
    return null;
  }

  private static File otomatikVeriWALDosyasi(Context c)throws IOException{
    File dir=new File(c.getFilesDir(),"haydutlar_auto_backups");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("Otomatik veri kuyruk klasoru olusturulamadi");
    return new File(dir,"veri_guncelleme_wal.json");
  }
  private static File otomatikVeriKuyrukDizini(Context c)throws IOException{
    File dir=new File(c.getFilesDir(),"haydutlar_auto_backups/veri_kuyrugu");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("Otomatik veri kuyruk dizini olusturulamadi");
    return dir;
  }
  private static File otomatikVeriKarantinaDizini(Context c)throws IOException{
    File dir=new File(c.getFilesDir(),"haydutlar_auto_backups/veri_karantina");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("Otomatik veri karantina dizini olusturulamadi");
    return dir;
  }
  private static JSONObject otomatikJsonNesnesiniCoz(String text)throws Exception{
    if(text==null)throw new IOException("Yedek veri metni bos");
    Object decoded;
    if(text.startsWith(METIN_BELGESI_BASLIK+"\n"))decoded=firebaseMetinBelgesiniCoz(text);
    else decoded=new JSONObject(text);
    if(!(decoded instanceof JSONObject))throw new IOException("Yedek kok verisi JSON nesnesi olmali");
    return (JSONObject)decoded;
  }
  private static String otomatikJsonKanonik(Object value)throws Exception{
    if(value==null||value==JSONObject.NULL)return "null";
    if(value instanceof JSONObject){
      JSONObject object=(JSONObject)value;ArrayList<String> keys=new ArrayList<String>();Iterator<String> it=object.keys();
      while(it.hasNext())keys.add(it.next());Collections.sort(keys);StringBuilder out=new StringBuilder("{");
      for(int i=0;i<keys.size();i++){if(i>0)out.append(',');String key=keys.get(i);out.append(JSONObject.quote(key)).append(':').append(otomatikJsonKanonik(object.get(key)));}
      return out.append('}').toString();
    }
    if(value instanceof JSONArray){
      JSONArray array=(JSONArray)value;StringBuilder out=new StringBuilder("[");
      for(int i=0;i<array.length();i++){if(i>0)out.append(',');out.append(otomatikJsonKanonik(array.get(i)));}
      return out.append(']').toString();
    }
    if(value instanceof String)return JSONObject.quote((String)value);
    if(value instanceof Number){double n=((Number)value).doubleValue();if(Double.isNaN(n)||Double.isInfinite(n))throw new IOException("JSON sayisi sonlu degil");return String.valueOf(value);}
    if(value instanceof Boolean)return String.valueOf(value);
    return JSONObject.quote(String.valueOf(value));
  }
  private static JSONObject otomatikKayitDegerHaritasi(Object value)throws Exception{
    JSONObject map=new JSONObject();
    if(value instanceof JSONObject){
      JSONObject obj=(JSONObject)value;ArrayList<String> keys=new ArrayList<String>();Iterator<String> it=obj.keys();
      while(it.hasNext())keys.add(it.next());Collections.sort(keys);for(String key:keys)map.put(key,obj.get(key));
    }else if(value instanceof JSONArray){
      JSONArray array=(JSONArray)value;
      for(int i=0;i<array.length();i++){
        Object record=array.get(i);String id="";
        if(record instanceof JSONObject){JSONObject row=(JSONObject)record;
          String[] idKeys={"id","uid","key","kimlik","ID","userId","contactId","messageId","profileId","mediaId"};
          for(String k:idKeys)if(row.has(k)&&!row.isNull(k)){id=String.valueOf(row.get(k));break;}}
        if(id.length()==0){String canonical=otomatikJsonKanonik(record);id="@hash:"+hexDizisi(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes("UTF-8")));}String key=id;int suffix=1;while(map.has(key))key=id+"#"+(suffix++);
        map.put(key,record);
      }
    }else map.put("__tekKayit__",value);
    return map;
  }
  private static JSONArray otomatikKayitDegisiklikleriniUret(Context c,String oldText,String newText)throws Exception{
    JSONObject oldRoot=oldText==null||oldText.length()==0?new JSONObject():otomatikJsonNesnesiniCoz(oldText),newRoot=otomatikJsonNesnesiniCoz(newText);
    String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},{"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
    String[] labels={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};JSONArray changes=new JSONArray();
    for(int i=0;i<aliases.length;i++){
      Object before=null,after=null;boolean hasBefore=false,hasAfter=false;
      for(int j=0;j<aliases[i].length;j++){if(!hasBefore&&oldRoot.has(aliases[i][j])){before=oldRoot.get(aliases[i][j]);hasBefore=true;}
        if(!hasAfter&&newRoot.has(aliases[i][j])){after=newRoot.get(aliases[i][j]);hasAfter=true;}}
      // Kategori yeni snapshot'ta yoksa boş kategori kabul edilir; eski kayıtların
      // tamamı silme/tombstone olarak WAL'a yazılmalıdır.
      JSONObject oldMap=hasBefore?otomatikKayitDegerHaritasi(before):new JSONObject();
      JSONObject newMap=hasAfter?otomatikKayitDegerHaritasi(after):new JSONObject();
      Iterator<String> oldKeys=oldMap.keys();
      while(oldKeys.hasNext()){String id=oldKeys.next();String canonical=otomatikJsonKanonik(oldMap.get(id));
        String oldHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes("UTF-8")));
        if(!newMap.has(id)){JSONObject tomb=new JSONObject();tomb.put("kategori",labels[i]);tomb.put("kayitID",id);
          tomb.put("islem","SILINDI");tomb.put("oncekiHash",oldHash);tomb.put("yeniHash","");tomb.put("olusturulmaZamani",System.currentTimeMillis());changes.put(tomb);}}
      Iterator<String> newKeys=newMap.keys();
      while(newKeys.hasNext()){String id=newKeys.next(),canonical=otomatikJsonKanonik(newMap.get(id));
        String newHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes("UTF-8"))),oldHash="";
        if(oldMap.has(id)){String oldCanonical=otomatikJsonKanonik(oldMap.get(id));oldHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(oldCanonical.getBytes("UTF-8")));}
        if(!newHash.equals(oldHash)){JSONObject change=new JSONObject();change.put("kategori",labels[i]);change.put("kayitID",id);
          change.put("islem",oldHash.length()==0?"EKLENDI":"GUNCELLENDI");change.put("oncekiHash",oldHash);change.put("yeniHash",newHash);
          change.put("payloadEnc",txtYerelSifrele(c,canonical));change.put("olusturulmaZamani",System.currentTimeMillis());changes.put(change);}}
    }
    return changes;
  }
  private static JSONObject otomatikWALKategorileri(JSONArray changes)throws Exception{
    JSONObject counts=new JSONObject();for(int i=0;i<changes.length();i++){String k=changes.getJSONObject(i).optString("kategori","");
      if(k.length()>0)counts.put(k,counts.optInt(k,0)+1);}return counts;
  }
  private static void otomatikWALSayaclariniYenile(Context c)throws Exception{
    File dir=otomatikVeriKuyrukDizini(c);File[] files=dir.listFiles();
    JSONObject pendingByCategory=new JSONObject(),failedByCategory=new JSONObject();
    String[] categories={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
    for(String category:categories){pendingByCategory.put(category,0);failedByCategory.put(category,0);}
    int pending=0,failed=0;boolean categoryCountsKnown=true;
    if(files!=null)for(File file:files){
      if(!file.isFile()||!file.getName().endsWith(".wal"))continue;
      try{
        JSONObject entry=new JSONObject(dosyaOkuStatik(file,100L*1024L*1024L));
        String status=entry.optString("durum","");
        if("BEKLIYOR".equals(status)||"KARANTINA".equals(status)){
          JSONObject counts=entry.optJSONObject("kategoriBekleyen");
          boolean bad="KARANTINA".equals(status);
          if(bad)failed++;else pending++;
          if(counts==null){categoryCountsKnown=false;continue;}
          Iterator<String> it=counts.keys();
          while(it.hasNext()){
            String k=it.next();
            if(!pendingByCategory.has(k)){categoryCountsKnown=false;continue;}
            JSONObject target=bad?failedByCategory:pendingByCategory;
            target.put(k,target.optInt(k,0)+Math.max(0,counts.optInt(k,0)));
          }
        }
      }catch(Exception ignored){failed++;categoryCountsKnown=false;}
    }
    File quarantine=otomatikVeriKarantinaDizini(c);File[] badFiles=quarantine.listFiles();
    if(badFiles!=null)for(File file:badFiles){
      if(!file.isFile()||!file.getName().endsWith(".wal"))continue;
      failed++;
      try{
        JSONObject entry=new JSONObject(dosyaOkuStatik(file,100L*1024L*1024L));
        JSONObject counts=entry.optJSONObject("kategoriBekleyen");
        if(counts==null){categoryCountsKnown=false;continue;}
        Iterator<String> it=counts.keys();
        while(it.hasNext()){
          String k=it.next();
          if(!failedByCategory.has(k)){categoryCountsKnown=false;continue;}
          failedByCategory.put(k,failedByCategory.optInt(k,0)+Math.max(0,counts.optInt(k,0)));
        }
      }catch(Exception ignored){categoryCountsKnown=false;}
    }
    boolean saved=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
      .putInt("pendingCount",pending).putInt("failedCount",failed)
      .putString("pendingByCategory",pendingByCategory.toString())
      .putString("failedByCategory",failedByCategory.toString())
      .putBoolean("categoryCountsKnown",categoryCountsKnown).commit();
    if(!saved)throw new IOException("WAL kategori sayaçları kalıcı olarak kaydedilemedi");
  }

  private static JSONObject otomatikKategoriHashleri(String raw)throws Exception{
    JSONObject hashes=new JSONObject();
    JSONObject root=otomatikJsonNesnesiniCoz(raw);
    String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
      {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
    String[] names={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
    for(int i=0;i<aliases.length;i++){
      Object value=null;boolean found=false;
      for(int j=0;j<aliases[i].length;j++)if(root.has(aliases[i][j])){value=root.get(aliases[i][j]);found=true;break;}
      if(found){
        String canonical=otomatikJsonKanonik(value);
        hashes.put(names[i],hexDizisi(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes("UTF-8"))));
      }
    }
    if(hashes.length()==0)hashes.put("tumVeri",hexDizisi(MessageDigest.getInstance("SHA-256").digest(raw.getBytes("UTF-8"))));
    return hashes;
  }
  private void otomatikVeriWALKurtar(){otomatikVeriWALKurtar(context);}
  private static boolean otomatikVeriWALKurtar(Context c){
    boolean recoveryOk=true;
    SharedPreferences recoveryPrefs=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    if(recoveryPrefs.getBoolean("dataRecoveryBlocked",false))return false;
    synchronized(hcaIslemKilidi){
      try{
        File legacy=otomatikVeriWALDosyasi(c);
        if(legacy.isFile()){
          JSONObject entry=new JSONObject(dosyaOkuStatik(legacy,100L*1024L*1024L));
          if("BEKLIYOR".equals(entry.optString("durum"))){
            String payload=txtYerelCoz(c,entry.getString("payloadEnc"));
            if(!txtYedekOnbellegeYaz(c,payload))throw new IOException("Eski WAL snapshot'i yazilamadi");
            SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
            if(!p.edit().putString("lastInputHash",entry.getString("payloadHash")).putString("categoryHashes",entry.getJSONObject("kategoriHashleri").toString())
              .putLong("lastChangeAt",entry.optLong("createdAt",System.currentTimeMillis())).putLong("dataUpdatedAt",System.currentTimeMillis())
              .putString("lastOperationStatus","Kurtarildi").putString("lastOperationId",entry.optString("operationId","")).commit())
              throw new IOException("Eski WAL metaverisi kaydedilemedi");
            if(!legacy.delete())android.util.Log.w("HaydutlarChat","Eski WAL kurtarildi fakat silinemedi");
          }
        }
        File queue=otomatikVeriKuyrukDizini(c);File[] files=queue.listFiles();
        if(files!=null){Arrays.sort(files,new Comparator<File>(){public int compare(File a,File b){return a.getName().compareTo(b.getName());}});
          for(File file:files){if(!file.isFile()||!file.getName().endsWith(".wal"))continue;JSONObject entry;
            try{entry=new JSONObject(dosyaOkuStatik(file,100L*1024L*1024L));}
            catch(Exception corrupt){recoveryOk=false;File q=otomatikVeriKarantinaDizini(c);if(!file.renameTo(new File(q,file.getName())))
                android.util.Log.e("HaydutlarChat","Bozuk WAL karantinaya tasinamadi: "+file.getName(),corrupt);continue;}
            if(!"BEKLIYOR".equals(entry.optString("durum","")))continue;
            try{
              String payload=txtYerelCoz(c,entry.getString("payloadEnc"));byte[] payloadBytes=payload.getBytes("UTF-8");
              try{String actual=hexDizisi(MessageDigest.getInstance("SHA-256").digest(payloadBytes));
                if(!actual.equals(entry.optString("payloadHash","")))throw new SecurityException("WAL snapshot ozeti uyusmuyor");
                if(!txtYedekOnbellegeYaz(c,payload))throw new IOException("WAL snapshot'i yazilamadi");
              }finally{Arrays.fill(payloadBytes,(byte)0);}
              SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
              if(!p.edit().putString("lastInputHash",entry.getString("payloadHash")).putString("categoryHashes",entry.getJSONObject("kategoriHashleri").toString())
                .putLong("lastChangeAt",entry.optLong("createdAt",System.currentTimeMillis())).putLong("dataUpdatedAt",System.currentTimeMillis())
                .putString("lastOperationStatus","Kurtarildi").putString("lastOperationId",entry.optString("operationId","")).commit())
                throw new IOException("WAL kurtarma metaverisi kaydedilemedi");
              entry.put("durum","TAMAMLANDI");entry.put("tamamlanmaZamani",System.currentTimeMillis());
              dosyayiAtomikYaz(file,entry.toString().getBytes("UTF-8"));
            }catch(Exception failure){
              recoveryOk=false;
              try{entry.put("durum","KARANTINA");entry.put("hataKodu","WAL_RECOVERY_FAILED");entry.put("hataZamani",System.currentTimeMillis());
                dosyayiAtomikYaz(file,entry.toString().getBytes("UTF-8"));}catch(Exception ignored){}
              android.util.Log.e("HaydutlarChat","Otomatik veri WAL kurtarma basarisiz",failure);
            }
          }
        }
        otomatikWALSayaclariniYenile(c);
      }catch(Exception e){
        recoveryOk=false;
        android.util.Log.e("HaydutlarChat","Otomatik veri WAL kurtarma ertelendi",e);
      }
      if(!recoveryOk){
        recoveryPrefs.edit().putBoolean("dataRecoveryBlocked",true).putBoolean("dataRecoveryWarning",true)
          .putString("lastDataRecoveryErrorCode","DATA_WAL_RECOVERY_FAILED")
          .putString("lastDataRecoveryError","Otomatik veri WAL kurtarmasi tamamlanamadi").commit();
      }
    }
    return recoveryOk;
  }


  private static JSONObject otomatikKayitHaritasi(Object value)throws Exception{
JSONObject map=new JSONObject();
 if(value instanceof JSONObject){
  JSONObject obj=(JSONObject)value;Iterator<String> keys=obj.keys();
  while(keys.hasNext()){String key=keys.next();Object record=obj.get(key);
   map.put(key,hexDizisi(MessageDigest.getInstance("SHA-256").digest(otomatikJsonKanonik(record).getBytes("UTF-8"))));}
 }else if(value instanceof JSONArray){
  JSONArray array=(JSONArray)value;
  for(int i=0;i<array.length();i++){
   Object record=array.get(i);String id="";
   if(record instanceof JSONObject){JSONObject row=(JSONObject)record;String[] idKeys={"id","uid","key","kimlik","ID","userId","contactId"};
    for(String k:idKeys)if(row.has(k)&&!row.isNull(k)){id=String.valueOf(row.get(k));break;}}
   String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(otomatikJsonKanonik(record).getBytes("UTF-8")));
   if(id.length()==0)id=hash;String key=id;int suffix=1;while(map.has(key))key=id+"#"+(suffix++);
   map.put(key,hash);
  }
 }else{
  String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(otomatikJsonKanonik(value).getBytes("UTF-8")));map.put("__tekKayit__",hash);
 }
 return map;
  }

  private static String otomatikVeriKategorisiTuru(Object value){
    if(value instanceof JSONObject)return "object";
    if(value instanceof JSONArray)return "array";
    if(value==null||value==JSONObject.NULL)return "null";
    return "scalar";
  }


  private static JSONObject otomatikJsonKarsilastir(String backupText,String currentText)throws Exception{
JSONObject backup=otomatikJsonNesnesiniCoz(backupText),current=otomatikJsonNesnesiniCoz(currentText);
 String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},{"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
 String[] labels={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
 JSONObject result=new JSONObject();JSONArray categories=new JSONArray();
 long addTotal=0,changeTotal=0,deleteTotal=0,sameTotal=0;int comparableCount=0;
 for(int i=0;i<aliases.length;i++){
  Object b=null,c=null;boolean hb=false,hc=false;
  for(int j=0;j<aliases[i].length;j++){if(!hb&&backup.has(aliases[i][j])){b=backup.get(aliases[i][j]);hb=true;}
   if(!hc&&current.has(aliases[i][j])){c=current.get(aliases[i][j]);hc=true;}}
  JSONObject item=new JSONObject();item.put("kategori",labels[i]);
  if(hb&&hc){
   String backupType=otomatikVeriKategorisiTuru(b),currentType=otomatikVeriKategorisiTuru(c);
   item.put("yedekVeriTipi",backupType);item.put("guncelVeriTipi",currentType);
   if(!backupType.equals(currentType)){
    item.put("durum","TurUyusmazligi");item.put("eklenen",-1);item.put("degisen",-1);item.put("silinen",-1);item.put("degismeyen",-1);
    categories.put(item);continue;
   }
  }
  // An absent category is an empty category. This lets full-category removal
  // be counted as deleted records instead of hiding its tombstones.
  JSONObject bm=hb?otomatikKayitHaritasi(b):new JSONObject();
  JSONObject cm=hc?otomatikKayitHaritasi(c):new JSONObject();
  long add=0,change=0,del=0,same=0;Iterator<String> it=bm.keys();
  while(it.hasNext()){String key=it.next();if(!cm.has(key))del++;else if(!bm.optString(key).equals(cm.optString(key)))change++;else same++;}
  it=cm.keys();while(it.hasNext())if(!bm.has(it.next()))add++;
  item.put("durum",!hb?(hc?"KategoriEklendi":"BosKategori"):(!hc?"KategoriSilindi":"Karsilastirildi"));
  item.put("eklenen",add);item.put("degisen",change);item.put("silinen",del);item.put("degismeyen",same);
  categories.put(item);comparableCount++;addTotal+=add;changeTotal+=change;deleteTotal+=del;sameTotal+=same;
 }
 boolean allComparable=comparableCount==6;
 result.put("karsilastirilabilir",allComparable);result.put("karsilastirilanKategoriSayisi",comparableCount);result.put("kategoriFarklari",categories);
 result.put("eklenenKayitSayisi",allComparable?addTotal:-1);result.put("degisenKayitSayisi",allComparable?changeTotal:-1);
 result.put("silinenKayitSayisi",allComparable?deleteTotal:-1);result.put("degismeyenKayitSayisi",allComparable?sameTotal:-1);
 return result;
  }


  private static JSONObject otomatikDetayKayitHaritasi(Object value,String kind)throws Exception{
JSONObject map=new JSONObject();
 if(value instanceof JSONObject){
  JSONObject obj=(JSONObject)value;Iterator<String> it=obj.keys();
  while(it.hasNext()){String id=it.next();JSONObject item=new JSONObject();item.put("index",0);item.put("value",obj.get(id));map.put(id,item);}
 }else if(value instanceof JSONArray){
  JSONArray arr=(JSONArray)value;
  for(int i=0;i<arr.length();i++){
   Object record=arr.get(i);String id="";
   if(record instanceof JSONObject){JSONObject row=(JSONObject)record;String[] ids={"id","uid","key","kimlik","ID","userId","contactId"};
    for(String k:ids)if(row.has(k)&&!row.isNull(k)){id=String.valueOf(row.get(k));break;}}
   if(id.length()==0)id=hexDizisi(MessageDigest.getInstance("SHA-256").digest(otomatikJsonKanonik(record).getBytes("UTF-8")));
   String key=id;int suffix=1;while(map.has(key))key=id+"#"+(suffix++);
   JSONObject item=new JSONObject();item.put("index",i);item.put("value",record);map.put(key,item);
  }
 }else{JSONObject item=new JSONObject();item.put("index",0);item.put("value",value);map.put("__tekKayit__",item);}
 return map;
  }
  private static JSONObject otomatikKayitDeltaOlustur(String newer,String older,String baseId,String previousId,int chainIndex)throws Exception{
    JSONObject now=new JSONObject(newer),before=new JSONObject(older),delta=new JSONObject();
    String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
      {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
    String[] labels={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
    JSONArray categoryDeltas=new JSONArray();long addTotal=0,updateTotal=0,deleteTotal=0,sameTotal=0;boolean allSix=true;
    for(int i=0;i<aliases.length;i++){
      Object newValue=null,oldValue=null;boolean hasNew=false,hasOld=false;
      for(int j=0;j<aliases[i].length;j++){
        if(!hasNew&&now.has(aliases[i][j])){newValue=now.get(aliases[i][j]);hasNew=true;}
        if(!hasOld&&before.has(aliases[i][j])){oldValue=before.get(aliases[i][j]);hasOld=true;}
      }
      if(!hasNew||!hasOld)allSix=false;
      if(!hasNew)continue;
      String kind=otomatikVeriKategorisiTuru(newValue);
      if(hasOld&&!kind.equals(otomatikVeriKategorisiTuru(oldValue)))
        throw new IOException("Kategori veri tipi değişti; güvenli delta üretilemedi: "+labels[i]);
      JSONObject newMap=otomatikDetayKayitHaritasi(newValue,kind);
      JSONObject oldMap=hasOld?otomatikDetayKayitHaritasi(oldValue,kind):new JSONObject();
      JSONArray added=new JSONArray(),updated=new JSONArray(),deleted=new JSONArray();
      long same=0;
      Iterator<String> keys=newMap.keys();
      while(keys.hasNext()){
        String id=keys.next();JSONObject next=newMap.getJSONObject(id);
        if(!oldMap.has(id))added.put(new JSONObject().put("id",id).put("index",next.optInt("index",0)).put("value",next.get("value")));
        else{
          JSONObject prior=oldMap.getJSONObject(id);
          if(!otomatikJsonKanonik(prior.get("value")).equals(otomatikJsonKanonik(next.get("value")))||
            ("array".equals(kind)&&prior.optInt("index",0)!=next.optInt("index",0)))
            updated.put(new JSONObject().put("id",id).put("index",next.optInt("index",0)).put("value",next.get("value")));
          else same++;
        }
      }
      keys=oldMap.keys();while(keys.hasNext()){String id=keys.next();if(!newMap.has(id))deleted.put(id);}
      JSONObject category=new JSONObject();category.put("kategori",labels[i]);category.put("kayitTipi",kind);
      category.put("eklenen",added);category.put("degisen",updated);category.put("silinen",deleted);
      category.put("degismeyen",same);categoryDeltas.put(category);
      addTotal+=added.length();updateTotal+=updated.length();deleteTotal+=deleted.length();sameTotal+=same;
    }
    JSONObject oldMeta=new JSONObject(),newMeta=new JSONObject();
    java.util.HashSet<String> known=new java.util.HashSet<String>();
    for(String[] group:aliases)for(String alias:group)known.add(alias);
    Iterator<String> it=now.keys();while(it.hasNext()){String k=it.next();if(!known.contains(k))newMeta.put(k,now.get(k));}
    it=before.keys();while(it.hasNext()){String k=it.next();if(!known.contains(k))oldMeta.put(k,before.get(k));}
    boolean metaChanged=!otomatikJsonKanonik(newMeta).equals(otomatikJsonKanonik(oldMeta));
    delta.put("format","HAYDUTLAR-RECORD-DELTA-1");delta.put("version",1);
    delta.put("anaYedeklemeID",baseId);delta.put("oncekiArtimliYedeklemeID",previousId);
    delta.put("zincirIndeksi",chainIndex);delta.put("kategoriDegisiklikleri",categoryDeltas);
    delta.put("rootMeta",newMeta);delta.put("ustVeriDegisti",metaChanged);delta.put("kategorilerTam",allSix);
    delta.put("eklenenKayitSayisi",addTotal);delta.put("degisenKayitSayisi",updateTotal);
    delta.put("silinenKayitSayisi",deleteTotal);delta.put("degismeyenKayitSayisi",sameTotal);
    delta.put("degisiklikVar",addTotal+updateTotal+deleteTotal>0||metaChanged);
    return delta;
  }
  private static String otomatikKayitDeltaUygula(String snapshot,String deltaText)throws Exception{
    JSONObject root=new JSONObject(snapshot),delta=new JSONObject(deltaText);
    if(!"HAYDUTLAR-RECORD-DELTA-1".equals(delta.optString("format"))||delta.optInt("version")!=1)
      throw new IOException("Artimli kayit farki formati uyumsuz");
    JSONArray categories=delta.getJSONArray("kategoriDegisiklikleri");
    String[][] aliasGroups={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
      {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
    for(int i=0;i<categories.length();i++){
      JSONObject change=categories.getJSONObject(i);String name=change.getString("kategori");
      String kind=change.getString("kayitTipi");Object current=root.has(name)?root.get(name):new JSONObject();
      JSONObject map=otomatikDetayKayitHaritasi(current,kind);
      JSONArray deleted=change.getJSONArray("silinen");
      for(int j=0;j<deleted.length();j++)map.remove(deleted.getString(j));
      JSONArray added=change.getJSONArray("eklenen"),updated=change.getJSONArray("degisen");
      JSONArray[] sets={added,updated};
      for(JSONArray set:sets)for(int j=0;j<set.length();j++){
        JSONObject item=set.getJSONObject(j);JSONObject record=new JSONObject();
        record.put("index",item.optInt("index",0));record.put("value",item.get("value"));map.put(item.getString("id"),record);
      }
      if("object".equals(kind)){
        JSONObject rebuilt=new JSONObject();Iterator<String> keys=map.keys();
        while(keys.hasNext()){String id=keys.next();rebuilt.put(id,map.getJSONObject(id).get("value"));}
        root.put(name,rebuilt);
      }else if("array".equals(kind)){
        ArrayList<JSONObject> ordered=new ArrayList<JSONObject>();Iterator<String> keys=map.keys();
        while(keys.hasNext()){JSONObject item=map.getJSONObject(keys.next());ordered.add(item);}
        for(int a=0;a<ordered.size();a++)for(int b=a+1;b<ordered.size();b++)
          if(ordered.get(b).optInt("index",0)<ordered.get(a).optInt("index",0)){
            JSONObject swap=ordered.get(a);ordered.set(a,ordered.get(b));ordered.set(b,swap);}
        JSONArray rebuilt=new JSONArray();for(JSONObject item:ordered)rebuilt.put(item.get("value"));root.put(name,rebuilt);
      }else{
        if(map.length()>0){Iterator<String> keys=map.keys();root.put(name,map.getJSONObject(keys.next()).get("value"));}
        else root.remove(name);
      }
      for(String[] group:aliasGroups)if(group[0].equals(name)){for(int z=1;z<group.length;z++)root.remove(group[z]);break;}
    }
    JSONObject meta=delta.optJSONObject("rootMeta");if(meta!=null){
      String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
        {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
      java.util.HashSet<String> known=new java.util.HashSet<String>();for(String[] group:aliases)for(String a:group)known.add(a);
      ArrayList<String> remove=new ArrayList<String>();Iterator<String> keys=root.keys();
      while(keys.hasNext()){String k=keys.next();if(!known.contains(k))remove.add(k);}
      for(String k:remove)root.remove(k);
      keys=meta.keys();while(keys.hasNext()){String k=keys.next();root.put(k,meta.get(k));}
    }
    return root.toString();
  }
  private byte[] otomatikManifestParcaVerisiniGetir(Context c,JSONObject manifest)throws Exception{
    JSONArray refs=manifest.getJSONArray("chunks");int chunkSize=manifest.optInt("chunkSize",0);
    if(refs.length()>4096||refs.length()!=manifest.optInt("chunkCount",-1)||chunkSize<16384||chunkSize>262144)
      throw new IOException("Artimli manifest parca sayisi/boyutu gecersiz");
    File root=new File(c.getFilesDir(),"haydutlar_auto_chunks");ByteArrayOutputStream all=new ByteArrayOutputStream();
    MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0;
    String keyId=manifest.optString("keyId","");
    for(int i=0;i<refs.length();i++){
      String hash=refs.getString(i);if(!hash.matches("[A-F0-9]{64}"))throw new IOException("Parca hash'i gecersiz");
      String stored=dosyaOkuSinirli(new File(root,otomatikChunkDosyaAdi(hash,keyId)),1024L*1024L);
      byte[] part=otomatikChunkAc(c,stored);
      try{
        if(part.length==0||part.length>chunkSize||!sha256Hex(part).equals(hash))throw new IOException("Artimli parca dogrulamasi basarisiz");
        total+=part.length;if(total>64L*1024L*1024L)throw new IOException("Artimli veri boyutu siniri asildi");
        digest.update(part);all.write(part);
      }finally{Arrays.fill(part,(byte)0);}
    }
    if(total!=manifest.optLong("totalBytes",-1L))throw new IOException("Artimli toplam veri boyutu uyusmuyor");
    String expected=manifest.optString("contentHash","");
    if(expected.length()>0&&!expected.equals(hexDizisi(digest.digest())))throw new IOException("Artimli delta SHA-256 dogrulamasi basarisiz");
    return all.toByteArray();
  }
  private String otomatikArtimliTamSnapshotGetir(Context c,String targetPath)throws Exception{
    JSONObject target=new JSONObject(dosyaYolundanMetinOku(c,targetPath,90L*1024L*1024L));
    if(!"record".equals(target.optString("deltaMode")))throw new IOException("Hedef artimli yedek kayit-delta biciminde degil");
    String targetId=target.optString("yedeklemeID","");
    JSONObject targetRecord=otomatikTamamlananKaydiIDGetir(c,targetId);
    if(targetRecord==null||!"artimli".equals(targetRecord.optString("yedeklemeTuru",""))||
      !otomatikYedekYollariAyni(targetRecord.optString("dosyaYolu",""),targetPath))
      throw new IOException("Hedef artimli yedek tamamlanan katalogda dogrulanamadi");
    String baseId=target.getString("anaYedeklemeID");
    JSONObject baseRecord=otomatikTamamlananKaydiIDGetir(c,baseId);
    if(baseRecord==null||!"tam".equals(baseRecord.optString("yedeklemeTuru","")))throw new IOException("Tam temel yedek bulunamadi");
    String snapshot=otomatikTamYedekIceriginiAc(c,baseRecord.getString("dosyaYolu"));
    ArrayList<JSONObject> chain=new ArrayList<JSONObject>();JSONObject cursor=target;
    int expected=target.optInt("zincirIndeksi",-1);String previousId=target.optString("yedeklemeID","");
    while(true){
      if(!baseId.equals(cursor.optString("anaYedeklemeID",""))||cursor.optInt("zincirIndeksi",-1)!=expected)
        throw new IOException("Artimli zincir sira/temel yedek uyusmazligi");
      chain.add(cursor);
      String prev=cursor.optString("oncekiArtimliYedeklemeID","");
      if(prev.length()==0){if(expected!=1)throw new IOException("Artimli zincir baslangici eksik");break;}
      JSONObject record=otomatikTamamlananKaydiIDGetir(c,prev);
      if(record==null||!"artimli".equals(record.optString("yedeklemeTuru","")))throw new IOException("Zincir baglantisi bulunamadi");
      cursor=new JSONObject(dosyaYolundanMetinOku(c,record.getString("dosyaYolu"),90L*1024L*1024L));
      if(!prev.equals(cursor.optString("yedeklemeID","")))throw new IOException("Zincir yedekleme kimligi uyusmuyor");
      expected--;
    }
    for(int i=chain.size()-1;i>=0;i--){
      byte[] deltaBytes=otomatikManifestParcaVerisiniGetir(c,chain.get(i));
      try{snapshot=otomatikKayitDeltaUygula(snapshot,new String(deltaBytes,"UTF-8"));}
      finally{Arrays.fill(deltaBytes,(byte)0);}
    }
    return snapshot;
  }
  private JSONObject otomatikTamSnapshotManifestHazirla(String sourceManifestPath)throws Exception{
JSONObject source=new JSONObject(dosyaYolundanMetinOku(context,sourceManifestPath,90L*1024L*1024L));
 String snapshot=otomatikArtimliTamSnapshotGetir(context,sourceManifestPath);
 int chunk=Math.max(16384,Math.min(262144,source.optInt("chunkSize",65536)));
 String keyId=otomatikYedekAnahtarKimligi(context,true);
 File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");if(!root.exists()&&!root.mkdirs())throw new IOException("Parça klasörü oluşturulamadı");
 byte[] all=snapshot.getBytes("UTF-8");JSONArray refs=new JSONArray();MessageDigest digest=MessageDigest.getInstance("SHA-256");
 try{
  for(int off=0;off<all.length;off+=chunk){
   byte[] part=Arrays.copyOfRange(all,off,Math.min(all.length,off+chunk));
   try{
    String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(part));File f=new File(root,otomatikChunkDosyaAdi(hash,keyId));boolean valid=false;
    if(f.isFile())try{byte[] old=otomatikChunkAc(context,dosyaOkuSinirli(f,1024L*1024L));try{valid=Arrays.equals(old,part);}finally{Arrays.fill(old,(byte)0);}}catch(Exception ignored){}
    if(!valid){String enc=otomatikChunkSifrele(context,keyId,part);byte[] encoded=enc.getBytes("UTF-8");try{dosyayiAtomikYaz(f,encoded);}finally{Arrays.fill(encoded,(byte)0);}}
    refs.put(hash);digest.update(part);
   }finally{Arrays.fill(part,(byte)0);}
  }
  long created=System.currentTimeMillis();String sourceId=source.optString("yedeklemeID","");
  JSONObject m=new JSONObject();m.put("format","HAYDUTLAR-HCA-DELTA-1");m.put("version",1);
  m.put("timestamp",source.optLong("timestamp",created));m.put("chunkSize",chunk);m.put("totalBytes",all.length);
  m.put("chunkCount",refs.length());m.put("chunks",refs);m.put("contentHash",hexDizisi(digest.digest()));
  m.put("keyVersion",2);m.put("keyId",keyId);m.put("portableStandalone",true);m.put("artimYontemi","portable-full-snapshot");
  m.put("yedeklemeID",sourceId);m.put("kaynakYedeklemeID",sourceId);
  m.put("kaynakYedeklemeTuru",source.optString("yedeklemeTuru","artimli"));
  m.put("kaynakYedeklemeZamani",source.optLong("timestamp",0L));
  m.put("kaynakAnaYedeklemeID",source.optString("anaYedeklemeID",""));
  m.put("kaynakOncekiArtimliYedeklemeID",source.optString("oncekiArtimliYedeklemeID",""));
  m.put("kaynakZincirIndeksi",source.optInt("zincirIndeksi",0));
  m.put("kaynakAnahtarKimligi",source.optString("keyId",""));
  m.put("portablePackageId",UUID.randomUUID().toString());m.put("portableCreatedAt",created);
  return m;
 }finally{Arrays.fill(all,(byte)0);}
  }


  private static String yedekDosyaHamParmakizi(Context c,String path)throws Exception{
    byte[] data=dosyaYolundanBaytOku(c,path,110L*1024L*1024L);
    try{return hexDizisi(MessageDigest.getInstance("SHA-256").digest(data));}
    finally{Arrays.fill(data,(byte)0);}
  }
  private static void genelYedekDogrulamaBaglaminiKaydet(Context c,String path,String previewId)throws Exception{
    String pathHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(path.trim().getBytes("UTF-8")));
    String fingerprint=yedekDosyaHamParmakizi(c,path);SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    if(!p.edit().putString("validatedTxtPathHash",pathHash).putString("validatedTxtFingerprint",fingerprint)
      .putString("validatedTxtPreviewId",previewId==null?"":previewId).putString("validatedTxtType","GENEL")
      .putLong("validatedTxtAt",System.currentTimeMillis()).putLong("validatedTxtExpiresAt",System.currentTimeMillis()+15L*60L*1000L)
      .remove("validatedTxtPasswordBlob").commit())throw new IOException("Yedek dogrulama baglami saklanamadi");
  }
  private static boolean genelYedekDogrulamaBaglamiGecerliMi(Context c,String path)throws Exception{
    SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    if(!"GENEL".equals(p.getString("validatedTxtType",""))||System.currentTimeMillis()>p.getLong("validatedTxtExpiresAt",0L))return false;
    String pathHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(path.trim().getBytes("UTF-8")));
    if(!pathHash.equals(p.getString("validatedTxtPathHash","")))return false;
    return yedekDosyaHamParmakizi(c,path).equals(p.getString("validatedTxtFingerprint",""));
  }

  private static String txtYedekDosyaParmakizi(Context c,String path)throws Exception{
    if(path==null||path.trim().length()==0)throw new IOException("Yedek dosya yolu bos");
    String canonical=path.trim();
    if(!canonical.startsWith("content://")){
      Uri u=Uri.parse(canonical);
      File f="file".equalsIgnoreCase(u.getScheme())?new File(u.getPath()):new File(canonical);
      canonical=f.getCanonicalPath();
    }
    MessageDigest digest=MessageDigest.getInstance("SHA-256");
    InputStream in=dosyaYolundanAkisAc(c,path);byte[] buffer=new byte[32768];long size=0L;int n;
    try{
      while((n=in.read(buffer))!=-1){
        size+=n;if(size>128L*1024L*1024L)throw new IOException("TXT_FINGERPRINT_SIZE_LIMIT");
        digest.update(buffer,0,n);
      }
    }finally{try{in.close();}finally{Arrays.fill(buffer,(byte)0);}}
    if(size<=0L)throw new IOException("Yedek dosyasi yok veya bos");
    String material=canonical+"|"+size+"|"+hexDizisi(digest.digest());
    return hexDizisi(MessageDigest.getInstance("SHA-256").digest(material.getBytes("UTF-8")));
  }
  private static void txtDogrulamaBaglaminiKaydet(Context c,String path,String password,String previewId)throws Exception{
    txtDogrulamaBaglaminiKaydet(c,path,password,previewId,txtYedekDosyaParmakizi(c,path));
  }
  private static void txtDogrulamaBaglaminiKaydet(Context c,String path,String password,String previewId,String fingerprint)throws Exception{
if(fingerprint==null||fingerprint.length()!=64||password==null||password.length()==0)throw new IOException("Yedek dosya parmak izi veya parola geçersiz");
 SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
 String pathHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(path.trim().getBytes("UTF-8")));
 String passwordBlob=txtYerelSifrele(c,password);long now=System.currentTimeMillis(),expires=now+15L*60L*1000L;
 JSONObject contexts=new JSONObject(p.getString("validatedTxtContexts","{}"));
 ArrayList<String> expired=new ArrayList<String>();Iterator<String> ids=contexts.keys();
 while(ids.hasNext()){String id=ids.next();JSONObject old=contexts.optJSONObject(id);if(old==null||now>old.optLong("expiresAt",0L))expired.add(id);}
 for(String id:expired)contexts.remove(id);
 JSONObject entry=new JSONObject();entry.put("fingerprint",fingerprint);entry.put("passwordBlob",passwordBlob);
 entry.put("previewId",previewId==null?"":previewId);entry.put("validatedAt",now);entry.put("expiresAt",expires);contexts.put(pathHash,entry);
 while(contexts.length()>20){
  String oldestId=null;long oldest=Long.MAX_VALUE;Iterator<String> it=contexts.keys();
  while(it.hasNext()){String id=it.next();JSONObject old=contexts.optJSONObject(id);long at=old==null?0L:old.optLong("validatedAt",0L);if(at<oldest){oldest=at;oldestId=id;}}
  if(oldestId==null)break;contexts.remove(oldestId);
 }
 SharedPreferences.Editor edit=p.edit();edit.putString("validatedTxtContexts",contexts.toString());
 edit.putString("validatedTxtPathHash",pathHash).putString("validatedTxtFingerprint",fingerprint)
  .putString("validatedTxtPasswordBlob",passwordBlob).putString("validatedTxtPreviewId",previewId==null?"":previewId)
  .putString("validatedTxtType","TXT").putLong("validatedTxtAt",now).putLong("validatedTxtExpiresAt",expires);
 if(!edit.commit())throw new IOException("Yedek doğrulama bağlamı saklanamadı");
  }
  private static String txtDogrulamaBaglamindanParolaGetir(Context c,String path,String suppliedPassword)throws Exception{
SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);long now=System.currentTimeMillis();
 if(path==null||path.trim().length()==0)throw new SecurityException("Yedek dosya yolu boş");
 String pathHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(path.trim().getBytes("UTF-8")));
 String fingerprint="",passwordBlob="";long expires=0L;
 JSONObject contexts=new JSONObject(p.getString("validatedTxtContexts","{}"));JSONObject entry=contexts.optJSONObject(pathHash);
 if(entry!=null){fingerprint=entry.optString("fingerprint","");passwordBlob=entry.optString("passwordBlob","");expires=entry.optLong("expiresAt",0L);}
 else if(pathHash.equals(p.getString("validatedTxtPathHash",""))){
  fingerprint=p.getString("validatedTxtFingerprint","");passwordBlob=p.getString("validatedTxtPasswordBlob","");expires=p.getLong("validatedTxtExpiresAt",0L);
 }else throw new SecurityException("Bu dosya 20. blokta doğrulanmadı");
 if(now>expires||passwordBlob.length()==0)throw new SecurityException("Yedek doğrulama süresi doldu");
 String current=txtYedekDosyaParmakizi(c,path);if(!current.equals(fingerprint))throw new SecurityException("Yedek doğrulamadan sonra değişti");
 String password=txtYerelCoz(c,passwordBlob);
 if(password==null||password.length()==0)throw new SecurityException("Doğrulanan parola güvenli kasadan alınamadı");
 if(suppliedPassword!=null){byte[] expected=password.getBytes("UTF-8"),provided=suppliedPassword.getBytes("UTF-8");
  try{if(!MessageDigest.isEqual(expected,provided))throw new SecurityException("Verilen parola 20. blokta doğrulanan parola ile aynı değil");}
  finally{Arrays.fill(expected,(byte)0);Arrays.fill(provided,(byte)0);}}
 return password;
  }
  private static String txtDogrulamaBaglamindanIcerikGetir(Context c,String path)throws Exception{
    return txtDogrulamaBaglamindanIcerikGetir(c,path,null);
  }
  private static String txtDogrulamaBaglamindanIcerikGetir(Context c,String path,String suppliedPassword)throws Exception{
    String password=txtDogrulamaBaglamindanParolaGetir(c,path,suppliedPassword);
    return txtYedekCoz(c,path,password);
  }


  private static void txtDogrulamaBaglaminiOnizlemeIcinYenile(Context c,String path,String previewId)throws Exception{
    String previouslyValidatedPassword=txtDogrulamaBaglamindanParolaGetir(c,path,null);
    String fingerprint=txtYedekDosyaParmakizi(c,path);
    txtDogrulamaBaglaminiKaydet(c,path,previouslyValidatedPassword,previewId,fingerprint);
  }

  private static String otomatikTamYedekIceriginiAc(Context c,String path)throws Exception{
    try{return txtDogrulamaBaglamindanIcerikGetir(c,path);}
    catch(Exception noFileBoundCredential){return txtYedekCoz(c,path,txtYedekParolasiniGetir(c));}
  }


  private static long txtYedekDosyaBoyutunuGetir(Context c,String dosyaYolu){
    if(dosyaYolu==null||dosyaYolu.trim().length()==0)return -1L;
    try{
      if(dosyaYolu.startsWith("content://")){
        Cursor cur=null;
        try{
          cur=c.getContentResolver().query(Uri.parse(dosyaYolu),new String[]{OpenableColumns.SIZE},null,null,null);
          if(cur!=null&&cur.moveToFirst()&&!cur.isNull(0)){
            long reported=cur.getLong(0);if(reported>=0L)return reported;
          }
        }finally{if(cur!=null)cur.close();}
        // Some SAF providers do not expose OpenableColumns.SIZE; measure by bounded streaming.
        InputStream in=dosyaYolundanAkisAc(c,dosyaYolu);byte[] buffer=new byte[8192];long total=0L;int n;
        try{while((n=in.read(buffer))!=-1){total+=n;if(total>128L*1024L*1024L)return -1L;}}
        finally{try{in.close();}finally{Arrays.fill(buffer,(byte)0);}}
        return total;
      }
      Uri uri=Uri.parse(dosyaYolu);
      File f="file".equalsIgnoreCase(uri.getScheme())?new File(uri.getPath()):new File(dosyaYolu);
      return f.isFile()?f.length():-1L;
    }catch(Exception e){return -1L;}
  }
  private static String txtYedekDosyaMetniniOku(Context c,String dosyaYolu)throws Exception{
    return dosyaYolundanMetinOku(c,dosyaYolu,TXT_YEDEK_MAKS_DOSYA_BAYT);
  }
private static String txtYedekAnahtarKimliginiGetir(Context c,String dosyaYolu){

    try{
      if(dosyaYolu==null||dosyaYolu.length()==0)return "";
      String raw=txtYedekDosyaMetniniOku(c,dosyaYolu);
      if(!txtYedekMetniMi(raw))return "";
      String[] lines=raw.split("\\n");
      String version=txtAlan(lines,"VERSION="),kdf=txtAlan(lines,"KDF=");
      String iterations=txtAlan(lines,"ITERATIONS="),cipherName=txtAlan(lines,"CIPHER=");
      String saltB64=txtAlan(lines,"SALT=");
      byte[] salt=android.util.Base64.decode(saltB64,android.util.Base64.DEFAULT);
      try{
        boolean v2="HAYDUTLAR-TXT-BACKUP-2".equals(lines[0]);
        if(salt.length!=16||!(v2?"2":"1").equals(version)||!"PBKDF2-HMAC-SHA256".equals(kdf)||
            !String.valueOf(TXT_YEDEK_ITERASYON).equals(iterations)||!"AES-256-GCM".equals(cipherName))return "";
        String descriptor="HAYDUTLAR-TXT-KEY-ID-"+version+"|"+lines[0]+"|"+kdf+"|"+iterations+"|"+cipherName+"|"+saltB64;
        String digest=hexDizisi(MessageDigest.getInstance("SHA-256").digest(descriptor.getBytes("UTF-8")));
        return "TXT-PBKDF2-SHA256-"+digest.substring(0,32);
      }finally{Arrays.fill(salt,(byte)0);}
    }catch(Exception e){return "";}

  }
  private static String txtYedekCoz(Context c,String dosyaYolu,String parola)throws Exception{

    String raw=txtYedekDosyaMetniniOku(c,dosyaYolu);
    String[] lines=raw.split("\n");
    if(lines.length<10||(!"HAYDUTLAR-TXT-BACKUP-1".equals(lines[0])&&!"HAYDUTLAR-TXT-BACKUP-2".equals(lines[0])))
      throw new IOException("Desteklenmeyen TXT yedek formati");
    boolean v2="HAYDUTLAR-TXT-BACKUP-2".equals(lines[0]);
    String version=txtAlan(lines,"VERSION="),createdS=txtAlan(lines,"CREATED="),kdf=txtAlan(lines,"KDF="),
      iterations=txtAlan(lines,"ITERATIONS="),cipherName=txtAlan(lines,"CIPHER="),compression=txtAlan(lines,"COMPRESSION="),
      saltB64=txtAlan(lines,"SALT="),ivB64=txtAlan(lines,"IV="),verifyB64=v2?txtAlan(lines,"VERIFY="):"",dataB64=txtAlan(lines,"DATA=");
    if(!(v2?"2":"1").equals(version)||!"PBKDF2-HMAC-SHA256".equals(kdf)||
       !String.valueOf(TXT_YEDEK_ITERASYON).equals(iterations)||!"AES-256-GCM".equals(cipherName)||
       !"GZIP".equals(compression)||(v2?lines.length!=11:lines.length!=10))
      throw new IOException("TXT yedek baslik bilgileri uyumsuz");
    long created=Long.parseLong(createdS);byte[] salt=android.util.Base64.decode(saltB64,android.util.Base64.DEFAULT);
    byte[] iv=android.util.Base64.decode(ivB64,android.util.Base64.DEFAULT);
    if(salt.length!=16||iv.length!=12){Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);throw new IOException("TXT yedek salt/IV uzunlugu gecersiz");}
    byte[] derived=null,key=null,checkKey=null,encrypted=null,compressed=null,plain=null;
    try{
      if(v2){
        derived=txtPbkdf2V2(parola,salt);key=Arrays.copyOfRange(derived,0,32);checkKey=Arrays.copyOfRange(derived,32,64);
        if(!txtYedekParolasiV2Dogrula(checkKey,verifyB64,created,saltB64,ivB64))
          throw new IOException("TXT_PASSWORD_VERIFICATION_FAILED");
      }else key=txtPbkdf2(parola,salt);
      encrypted=android.util.Base64.decode(dataB64,android.util.Base64.DEFAULT);
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");
      cp.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      if(v2)cp.updateAAD(txtYedekAadV2(created,saltB64,ivB64,verifyB64).getBytes("UTF-8"));
      else cp.updateAAD(txtYedekAad(created,saltB64,ivB64).getBytes("UTF-8"));
      try{compressed=cp.doFinal(encrypted);}
      catch(javax.crypto.AEADBadTagException tag){throw new IOException(v2?"TXT_DATA_INTEGRITY_FAILED":"PAROLA_VEYA_BUTUNLUK_HATASI",tag);}
      catch(javax.crypto.BadPaddingException tag){throw new IOException(v2?"TXT_DATA_INTEGRITY_FAILED":"PAROLA_VEYA_BUTUNLUK_HATASI",tag);}
      try{plain=gunzipBytes(compressed,TXT_YEDEK_MAKS_ACIK_BAYT);}
      catch(Exception gzipError){throw new IOException("TXT_GZIP_INTEGRITY_FAILED",gzipError);}
      return new String(plain,"UTF-8");
    }finally{
      Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);
      if(derived!=null)Arrays.fill(derived,(byte)0);if(key!=null)Arrays.fill(key,(byte)0);
      if(checkKey!=null)Arrays.fill(checkKey,(byte)0);if(encrypted!=null)Arrays.fill(encrypted,(byte)0);
      if(compressed!=null)Arrays.fill(compressed,(byte)0);if(plain!=null)Arrays.fill(plain,(byte)0);
    }

  }
  private static String txtYedekSatiriniAkistanOku(InputStream in,int max)throws Exception{
    ByteArrayOutputStream out=new ByteArrayOutputStream();int ch;
    while((ch=in.read())!=-1){
      if(ch=='\n')break;
      if(ch=='\r')continue;
      if(out.size()>=max)throw new IOException("TXT_HEADER_TOO_LONG");
      out.write(ch);
    }
    if(ch==-1&&out.size()==0)throw new EOFException("TXT_HEADER_TRUNCATED");
    return out.toString("US-ASCII");
  }
  private static String txtYedekHeaderDegerOku(InputStream in,String prefix)throws Exception{
    String line=txtYedekSatiriniAkistanOku(in,512);
    if(!line.startsWith(prefix))throw new IOException("CORRUPT_TXT_HEADER");
    return line.substring(prefix.length()).trim();
  }
  private void txtYedekDosyasiniAkislaCoz(Context c,String path,String password,File output,String operationId)throws Exception{

    InputStream raw=null,decoded=null,cipherStream=null,gzip=null;
    File compressedTemp=null;FileOutputStream compressedOut=null,plainOut=null;
    byte[] key=null,derived=null,checkKey=null,buffer=new byte[32768],salt=null,iv=null;
    int formatVersion=0;
    try{
      long inputSize=txtYedekDosyaBoyutunuGetir(c,path);
      raw=dosyaYolundanAkisAc(c,path);
      String header=txtYedekSatiriniAkistanOku(raw,256);
      if(!txtYedekBasligiMi(header))throw new IOException("UNSUPPORTED_TXT_FORMAT");
      formatVersion="HAYDUTLAR-TXT-BACKUP-2".equals(header)?2:1;
      String version=txtYedekHeaderDegerOku(raw,"VERSION=");
      String createdText=txtYedekHeaderDegerOku(raw,"CREATED=");
      String kdf=txtYedekHeaderDegerOku(raw,"KDF=");
      String iterations=txtYedekHeaderDegerOku(raw,"ITERATIONS=");
      String cipherName=txtYedekHeaderDegerOku(raw,"CIPHER=");
      String compression=txtYedekHeaderDegerOku(raw,"COMPRESSION=");
      String saltText=txtYedekHeaderDegerOku(raw,"SALT=");
      String ivText=txtYedekHeaderDegerOku(raw,"IV=");
      String verifyB64=formatVersion==2?txtYedekHeaderDegerOku(raw,"VERIFY="):"";
      if(!(formatVersion==2?"2":"1").equals(version)||!"PBKDF2-HMAC-SHA256".equals(kdf)||
          !String.valueOf(TXT_YEDEK_ITERASYON).equals(iterations)||
          !"AES-256-GCM".equals(cipherName)||!"GZIP".equals(compression))
        throw new IOException("UNSUPPORTED_TXT_FORMAT");
      long created=Long.parseLong(createdText);
      salt=android.util.Base64.decode(saltText,android.util.Base64.DEFAULT);
      iv=android.util.Base64.decode(ivText,android.util.Base64.DEFAULT);
      if(salt.length!=16||iv.length!=12)throw new IOException("CORRUPT_TXT_HEADER");
      String dataPrefix="DATA=";
      for(int i=0;i<dataPrefix.length();i++)if(raw.read()!=dataPrefix.charAt(i))throw new IOException("CORRUPT_TXT_DATA_FIELD");
      if(formatVersion==2){
        derived=txtPbkdf2V2(password,salt);key=Arrays.copyOfRange(derived,0,32);checkKey=Arrays.copyOfRange(derived,32,64);
        if(!txtYedekParolasiV2Dogrula(checkKey,verifyB64,created,saltText,ivText))
          throw new IOException("TXT_PASSWORD_VERIFICATION_FAILED");
      }else key=txtPbkdf2(password,salt);
      Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      if(formatVersion==2)cipher.updateAAD(txtYedekAadV2(created,saltText,ivText,verifyB64).getBytes("UTF-8"));
      else cipher.updateAAD(txtYedekAad(created,saltText,ivText).getBytes("UTF-8"));
      decoded=new android.util.Base64InputStream(raw,android.util.Base64.DEFAULT);
      cipherStream=new CipherInputStream(decoded,cipher);decoded=null;raw=null;
      compressedTemp=File.createTempFile("txt_read_cipher_"," .tmp".trim(),c.getCacheDir());
      compressedOut=new FileOutputStream(compressedTemp,false);long cipherBytes=0L;int n;
      while((n=cipherStream.read(buffer))!=-1){
        cipherBytes+=n;if(cipherBytes>80L*1024L*1024L)throw new IOException("COMPRESSED_SIZE_LIMIT");
        compressedOut.write(buffer,0,n);
        if(operationId!=null&&operationId.length()>0){
          if(otomatikOkumaIptaliIsteniyor(operationId))throw new IOException("OPERATION_CANCELLED");
          if(inputSize>0L)otomatikOkumaIlerlemesiniGonder(operationId,"TXT",20+(int)Math.min(25L,(long)(cipherBytes*25L)/Math.max(1L,inputSize)),cipherBytes,inputSize,"SifreliAkisCozuluyor");
        }
      }
      cipherStream.close();cipherStream=null;compressedOut.flush();compressedOut.getFD().sync();compressedOut.close();compressedOut=null;
      gzip=new GZIPInputStream(new BufferedInputStream(new FileInputStream(compressedTemp)));
      File parent=output.getParentFile();if(parent!=null&&!parent.exists()&&!parent.mkdirs())throw new IOException("READ_TEMP_DIR_FAILED");
      plainOut=new FileOutputStream(output,false);long plainBytes=0L;
      while((n=gzip.read(buffer))!=-1){
        plainBytes+=n;if(plainBytes>TXT_YEDEK_MAKS_ACIK_BAYT)throw new IOException("PLAINTEXT_SIZE_LIMIT");
        plainOut.write(buffer,0,n);
        if(operationId!=null&&operationId.length()>0){
          if(otomatikOkumaIptaliIsteniyor(operationId))throw new IOException("OPERATION_CANCELLED");
          otomatikOkumaIlerlemesiniGonder(operationId,"TXT",45+(int)Math.min(45L,(long)(plainBytes*45L)/Math.max(1L,TXT_YEDEK_MAKS_ACIK_BAYT)),plainBytes,TXT_YEDEK_MAKS_ACIK_BAYT,"GZIP_Aciliyor");
        }
      }
      gzip.close();gzip=null;plainOut.flush();plainOut.getFD().sync();plainOut.close();plainOut=null;
      if(plainBytes<=0L)throw new IOException("EMPTY_BACKUP_CONTENT");
      if(operationId!=null&&operationId.length()>0)otomatikOkumaIlerlemesiniGonder(operationId,"TXT",92,plainBytes,plainBytes,"TXT_Akisli_Dogrulandi");
    }catch(Exception e){
      if(output!=null&&output.exists())output.delete();
      Throwable t=e;
      while(t!=null){
        if(t instanceof javax.crypto.AEADBadTagException||t instanceof javax.crypto.BadPaddingException)
          throw new IOException(formatVersion==2?"TXT_DATA_INTEGRITY_FAILED":"PAROLA_VEYA_BUTUNLUK_HATASI",e);
        t=t.getCause();
      }
      throw e;
    }finally{
      if(raw!=null)try{raw.close();}catch(Exception ignored){}
      if(decoded!=null)try{decoded.close();}catch(Exception ignored){}
      if(cipherStream!=null)try{cipherStream.close();}catch(Exception ignored){}
      if(gzip!=null)try{gzip.close();}catch(Exception ignored){}
      if(compressedOut!=null)try{compressedOut.close();}catch(Exception ignored){}
      if(plainOut!=null)try{plainOut.close();}catch(Exception ignored){}
      if(compressedTemp!=null&&compressedTemp.exists())compressedTemp.delete();
      if(key!=null)Arrays.fill(key,(byte)0);if(derived!=null)Arrays.fill(derived,(byte)0);
      if(checkKey!=null)Arrays.fill(checkKey,(byte)0);if(salt!=null)Arrays.fill(salt,(byte)0);if(iv!=null)Arrays.fill(iv,(byte)0);
      Arrays.fill(buffer,(byte)0);
    }
  }


  private static String txtAlan(String[] lines,String prefix)throws IOException{
    for(String line:lines)if(line.startsWith(prefix))return line.substring(prefix.length()).trim();
    throw new IOException("Eksik TXT alan: "+prefix);
  }
  private static void dosyayiAtomikYaz(File hedef,byte[] veri)throws Exception{
    if(hedef==null||veri==null||hedef.isDirectory())throw new IOException("Dosya hedefi veya veri gecersiz");
    File parent=hedef.getParentFile();
    if(parent==null||(!parent.exists()&&!parent.mkdirs())||!parent.isDirectory())throw new IOException("Hedef klasor olusturulamadi");
    android.util.AtomicFile atomic=new android.util.AtomicFile(hedef);
    FileOutputStream out=null;
    try{
      out=atomic.startWrite();
      out.write(veri);
      atomic.finishWrite(out);
      out=null;
    }catch(Exception e){
      if(out!=null)atomic.failWrite(out);
      throw e;
    }
  }
  private static void dosyayiAtomikKopyala(File kaynak,File hedef,long sinir)throws Exception{
    if(kaynak==null||!kaynak.isFile()||kaynak.length()>sinir)throw new IOException("Kaynak dosya boyut sinirini asiyor");
    if(hedef==null||hedef.isDirectory()||kaynak.getCanonicalPath().equals(hedef.getCanonicalPath()))
      throw new IOException("Kaynak veya hedef dosya yolu gecersiz");
    File parent=hedef.getParentFile();
    if(parent==null||(!parent.exists()&&!parent.mkdirs())||!parent.isDirectory())throw new IOException("Hedef klasor olusturulamadi");
    android.util.AtomicFile atomic=new android.util.AtomicFile(hedef);
    FileOutputStream out=null;
    try{
      long beklenen=kaynak.length(),kopyalanan;
      out=atomic.startWrite();
      InputStream in=new FileInputStream(kaynak);
      try{kopyalanan=kopyalaSinirli(in,out,sinir);}finally{in.close();}
      if(kopyalanan!=beklenen||kaynak.length()!=beklenen)throw new IOException("Kaynak aktarim sirasinda degisti veya eksik kopyalandi");
      atomic.finishWrite(out);
      out=null;
    }catch(Exception e){
      if(out!=null)atomic.failWrite(out);
      throw e;
    }
  }

  private static String dosyaOkuStatik(File f,long max)throws Exception{
    if(!f.isFile()||f.length()>max)throw new IOException("Dosya boyut sinirini asti");
    ByteArrayOutputStream out=new ByteArrayOutputStream();InputStream in=new FileInputStream(f);
    try{kopyalaSinirli(in,out,max);}finally{in.close();}return out.toString("UTF-8");
  }
  private static InputStream dosyaYolundanAkisAc(Context c,String yol)throws Exception{
    if(yol==null||yol.trim().length()==0)throw new IOException("Dosya yolu bos");
    Uri uri=Uri.parse(yol);String scheme=uri.getScheme();
    if("content".equalsIgnoreCase(scheme)){
      InputStream in=c.getContentResolver().openInputStream(uri);
      if(in==null)throw new IOException("Icerik URI okunamadi");return in;
    }
    if("file".equalsIgnoreCase(scheme))return new FileInputStream(new File(uri.getPath()));
    return new FileInputStream(new File(yol));
  }
  private static byte[] dosyaYolundanBaytOku(Context c,String yol,long max)throws Exception{
    ByteArrayOutputStream out=new ByteArrayOutputStream();InputStream in=dosyaYolundanAkisAc(c,yol);
    try{kopyalaSinirli(in,out,max);}finally{in.close();}
    return out.toByteArray();
  }
  private static String dosyaYolundanMetinOku(Context c,String yol,long max)throws Exception{
    byte[] data=dosyaYolundanBaytOku(c,yol,max);
    try{return new String(data,"UTF-8");}finally{Arrays.fill(data,(byte)0);}
  }
  private static void dosyaYolunaYaz(Context c,String yol,byte[] data)throws Exception{
    if(yol==null||yol.trim().length()==0)throw new IOException("Hedef dosya yolu bos");
    Uri uri=Uri.parse(yol);String scheme=uri.getScheme();
    if("content".equalsIgnoreCase(scheme)){
      File tmp=File.createTempFile(".haydut_uri_yaz_","tmp",c.getCacheDir());
      try{FileOutputStream out=new FileOutputStream(tmp);try{out.write(data);out.flush();out.getFD().sync();}finally{out.close();}
        haydutlarIcerikDosyaYaz(c,uri,tmp,Math.max(data.length,1L));}
      finally{if(tmp.exists())tmp.delete();}
      return;
    }
    if("file".equalsIgnoreCase(scheme)){dosyayiAtomikYaz(new File(uri.getPath()),data);return;}
    dosyayiAtomikYaz(new File(yol),data);
  }

  private static void otomatikGuvenliDosyaYaz(Context c,String target,byte[] data,long max)throws Exception{
    if(data==null||data.length==0||data.length>max)throw new IOException("Cikti boyutu gecersiz");
    File staged=File.createTempFile("auto_backup_verified_"," .tmp".trim(),c.getCacheDir());
    try{
      FileOutputStream out=new FileOutputStream(staged);
      try{out.write(data);out.flush();out.getFD().sync();}finally{out.close();}
      if(!staged.isFile()||staged.length()!=data.length)throw new IOException("Gecici cikti boyutu dogrulanamadi");
      String expected=hexDizisi(MessageDigest.getInstance("SHA-256").digest(data));
      dosyaYolundanYolaKopyala(c,staged.getAbsolutePath(),target,max);
      byte[] check=dosyaYolundanBaytOku(c,target,max);
      try{
        if(check.length!=data.length||!expected.equals(hexDizisi(MessageDigest.getInstance("SHA-256").digest(check))))
          throw new IOException("Hedef dosya yazim sonrasi dogrulamadan gecemedi");
      }finally{Arrays.fill(check,(byte)0);}
    }finally{if(staged.exists())staged.delete();}
  }

  private static void dosyaYolundanYolaKopyala(Context c,String kaynak,String hedef,long max)throws Exception{
    if(kaynak==null||hedef==null||kaynak.equals(hedef))throw new IOException("Kaynak ve hedef ayni veya bos");
    File tmp=File.createTempFile(".haydut_yol_kopya_","tmp",c.getCacheDir());
    try{
      InputStream in=dosyaYolundanAkisAc(c,kaynak);FileOutputStream out=new FileOutputStream(tmp);
      try{kopyalaSinirli(in,out,max);out.flush();out.getFD().sync();}
      finally{try{in.close();}finally{out.close();}}
      Uri uri=Uri.parse(hedef);String scheme=uri.getScheme();
      if("content".equalsIgnoreCase(scheme))haydutlarIcerikDosyaYaz(c,uri,tmp,max);
      else if("file".equalsIgnoreCase(scheme))dosyayiAtomikKopyala(tmp,new File(uri.getPath()),max);
      else dosyayiAtomikKopyala(tmp,new File(hedef),max);
    }finally{if(tmp.exists())tmp.delete();}
  }
  private static void txtGecmisiEkleDurum(Context c,long zaman,String status,String mesaj,String path){
    try{
      File dir=new File(c.getFilesDir(),"haydutlar_auto_backups");if(!dir.exists()&&!dir.mkdirs())throw new IOException("TXT gecmis klasoru olusturulamadi");
      File history=new File(dir,"yedek_gecmisi.txt");ArrayList<String> lines=new ArrayList<String>();
      if(history.isFile()&&history.length()<1024L*1024L){BufferedReader br=new BufferedReader(new InputStreamReader(new FileInputStream(history),"UTF-8"));try{String line;while((line=br.readLine())!=null)lines.add(line);}finally{br.close();}}
      String safe=(mesaj==null?"":mesaj).replace("\t"," ").replace("\r"," ").replace("\n"," ");
      String safePath=(path==null?"":path).replace("\t"," ").replace("\r"," ").replace("\n"," ");
      Uri safeUri=Uri.parse(safePath);
      String fileLabel=("content".equalsIgnoreCase(safeUri.getScheme())||"file".equalsIgnoreCase(safeUri.getScheme()))?
        String.valueOf(safeUri.getLastPathSegment()):new File(safePath).getName();
      String safeStatus=("IPTAL".equals(status)||"CANCELLED".equals(status))?"IPTAL":("BASARILI".equals(status)?"BASARILI":"BASARISIZ");
      lines.add(zaman+"\t"+safeStatus+"\t"+fileLabel+"\t"+txtYedekDosyaBoyutunuGetir(c,safePath)+"\t"+safe);
      while(lines.size()>100)lines.remove(0);
      StringBuilder historyText=new StringBuilder();for(String line:lines)historyText.append(line).append('\n');
      dosyayiAtomikYaz(history,historyText.toString().getBytes("UTF-8"));
      if(haydutlarKokUri(c)!=null){
        Uri folder=haydutlarAltKlasoru(c,"Haydutlar Yedekleme","Yedek Geçmişi");
        Uri tree=haydutlarKokUri(c);
        Uri publicHistory=dosyaBulVeyaOlustur(c,tree,folder,"yedek_gecmisi.txt","text/plain");
        haydutlarIcerikYaz(c,publicHistory,dosyaOkuStatik(history,1024L*1024L).getBytes("UTF-8"));
      }
    }catch(Exception e){android.util.Log.e("HaydutlarChat","TXT yedek gecmisi yazilamadi",e);}
  }

  private static void txtGecmisiEkle(Context c,long zaman,boolean ok,String mesaj,String path){
    txtGecmisiEkleDurum(c,zaman,ok?"BASARILI":"BASARISIZ",mesaj,path);
  }
  private static boolean otomatikYedekAylikIsiPlanla(Context c,long oncekiZaman){
    try{
      SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      int anchor=Math.max(1,Math.min(31,p.getInt("monthAnchorDay",java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH))));
      java.util.Calendar hedef=java.util.Calendar.getInstance();
      hedef.setTimeInMillis(Math.max(System.currentTimeMillis(),oncekiZaman));
      hedef.set(java.util.Calendar.DAY_OF_MONTH,1);
      hedef.add(java.util.Calendar.MONTH,1);
      hedef.set(java.util.Calendar.DAY_OF_MONTH,Math.min(anchor,hedef.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)));
      long gecikme=Math.max(60L*1000L,hedef.getTimeInMillis()-System.currentTimeMillis());
      android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if(js==null)return false;
      android.content.ComponentName cn=new android.content.ComponentName(c,OtomatikYedekServisi.class);
      android.app.job.JobInfo info=new android.app.job.JobInfo.Builder(74110,cn).setPersisted(true)
        .setMinimumLatency(gecikme).setOverrideDeadline(gecikme+24L*60L*60L*1000L).build();
      return js.schedule(info)==android.app.job.JobScheduler.RESULT_SUCCESS;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Aylik TXT yedek planlanamadi",e);return false;}
  }

  private static long otomatikTakvimTarihiniCoz(String value,boolean endOfDay)throws Exception{
    if(value==null||value.trim().length()==0)return 0L;
    java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setLenient(false);
    java.util.Date d=f.parse(value.trim());Calendar c=Calendar.getInstance();c.setTime(d);
    c.set(Calendar.HOUR_OF_DAY,endOfDay?23:0);c.set(Calendar.MINUTE,endOfDay?59:0);
    c.set(Calendar.SECOND,endOfDay?59:0);c.set(Calendar.MILLISECOND,endOfDay?999:0);return c.getTimeInMillis();
  }

  private static void otomatikYedekBildirimGoster(Context c,int id,String title,String message){
    if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
      android.util.Log.w("HaydutlarChat","Android bildirim izni verilmediği için bu işlem için bildirim gösterilemedi.");
    }else if(Build.VERSION.SDK_INT>=24){
      NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm!=null&&!nm.areNotificationsEnabled())android.util.Log.w("HaydutlarChat","Android bildirim izni verilmediği için bu işlem için bildirim gösterilemedi.");
    }
    BildirimMotoru.otomatikYedeklemeBildirimi(c,id,title,message);
  }

  private static int otomatikIsoHaftaGunu(Calendar value){return OtomatikYedeklemeTakvimMotoru.isoHaftaGunu(value);}
  private static long otomatikSonrakiCalisma(Context c,long after){return OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(c,after);}
  private static long otomatikTakvimTarihleriniCoz(String value,boolean endOfDay){return OtomatikYedeklemeTakvimMotoru.tarihiCoz(value,endOfDay);}
  private static final String AUTO_BACKUP_ALARM_ACTION="com.haydutlar.chat.AUTO_BACKUP_ALARM";
  private static PendingIntent otomatikYedekAlarmBeklentisi(Context c){
    Intent alarm=new Intent(c,OtomatikYedekAlarmAlicisi.class);alarm.setAction(AUTO_BACKUP_ALARM_ACTION);
    int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);
    return PendingIntent.getBroadcast(c,74110,alarm,flags);
  }
  private static void otomatikYedekAlarmiIptalEt(Context c){
    try{
      AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
      PendingIntent pi=otomatikYedekAlarmBeklentisi(c);
      if(am!=null)am.cancel(pi);
      pi.cancel();
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Otomatik yedek alarmi iptal edilemedi",e);}
  }
  private static boolean otomatikYedekAlarmiKayitliMi(Context c){
    try{
      Intent alarm=new Intent(c,OtomatikYedekAlarmAlicisi.class);alarm.setAction(AUTO_BACKUP_ALARM_ACTION);
      int flags=PendingIntent.FLAG_NO_CREATE|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);
      PendingIntent pi=PendingIntent.getBroadcast(c,74110,alarm,flags);
      return pi!=null;
    }catch(Exception e){return false;}
  }
  private static boolean otomatikYedekAlarmiKur(Context c,long when,boolean saveTime){
    try{
      if(when<=0L)return false;
      if(Build.VERSION.SDK_INT==29&&!otomatikSafErisiminiDogrula(c))return false;
      if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()&&!Environment.isExternalStorageLegacy())return false;
      if(Build.VERSION.SDK_INT>=31){
        AlarmManager check=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(check==null||!check.canScheduleExactAlarms())return false;
      }
      AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am==null)return false;
      PendingIntent pi=otomatikYedekAlarmBeklentisi(c);
      if(Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
      else if(Build.VERSION.SDK_INT>=19)am.setExact(AlarmManager.RTC_WAKEUP,when,pi);
      else am.set(AlarmManager.RTC_WAKEUP,when,pi);
      if(saveTime&&!c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE)
          .edit().putLong("nextScheduledAt",when).commit()){
        am.cancel(pi);
        return false;
      }
      return true;
    }catch(SecurityException denied){
      android.util.Log.e("HaydutlarChat","Kesin alarm erisimi yok",denied);return false;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Kesin otomatik yedek alarmi kurulamadi",e);return false;}
  }
  private static boolean otomatikYedekIsiniPlanlaAt(Context c,long when){
    if(when<=System.currentTimeMillis())when=System.currentTimeMillis()+1000L;
    android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    if(js!=null)js.cancel(74110);
    return otomatikYedekAlarmiKur(c,when,true);
  }
  private static boolean otomatikYedekEskiZamanlamayiGeriKur(Context c,long oldNext){
    SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    if(!p.getBoolean("enabled",false))return true;
    if(oldNext>System.currentTimeMillis()+1000L)return otomatikYedekIsiniPlanlaAt(c,oldNext);
    return otomatikYedekIsiniPlanla(c,p.getInt("interval",1440));
  }
  /** Kesin alarm tetiklenince agir dosya islemini JobService'e devreder. */
  public static class OtomatikYedekAlarmAlicisi extends BroadcastReceiver{
    @Override public void onReceive(Context c,Intent intent){
      if(intent==null||!AUTO_BACKUP_ALARM_ACTION.equals(intent.getAction()))return;
      otomatikYedekAlarmiIptalEt(c);
      SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(Build.VERSION.SDK_INT==29&&!otomatikSafErisiminiDogrula(c)){
        p.edit().putString("lastKnownStatus","SAF_YenidenSecilmeli").putString("lastErrorCode","SAF_TREE_PERMISSION_REQUIRED").commit();return;
      }
      if(!p.getBoolean("enabled",false))return;
      if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()&&!Environment.isExternalStorageLegacy())return;
      if(Build.VERSION.SDK_INT>=31){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am==null||!am.canScheduleExactAlarms())return;
      }
      try{
        android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(js==null)return;
        android.content.ComponentName cn=new android.content.ComponentName(c,OtomatikYedekServisi.class);
        android.app.job.JobInfo job=new android.app.job.JobInfo.Builder(74110,cn)
          .setMinimumLatency(0L).setOverrideDeadline(60000L).build();
        if(js.schedule(job)!=android.app.job.JobScheduler.RESULT_SUCCESS)
          android.util.Log.e("HaydutlarChat","Kesin alarm sonrasi yedekleme isi kuyruga eklenemedi");
      }catch(Exception e){android.util.Log.e("HaydutlarChat","Kesin alarm yedekleme isini baslatamadi",e);}
    }
  }
  /** Acilis, saat dilimi ve izin degisikliklerinde otomatik yedek alarmini geri kurar. */
  public static class OtomatikYedekBaslatmaAlicisi extends BroadcastReceiver{
    @Override public void onReceive(Context c,Intent intent){
      if(intent==null)return;String action=intent.getAction();
      if(!(Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)||
          Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)||
          "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action)))return;
      SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(Build.VERSION.SDK_INT==29&&!otomatikSafErisiminiDogrula(c)){
        android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(js!=null)js.cancel(74110);otomatikYedekAlarmiIptalEt(c);
        p.edit().putString("lastKnownStatus","SAF_YenidenSecilmeli").putString("lastErrorCode","SAF_TREE_PERMISSION_REQUIRED").commit();return;
      }
      if(!p.getBoolean("enabled",false))return;
      if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()&&!Environment.isExternalStorageLegacy())return;
      if(Build.VERSION.SDK_INT>=31){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am==null||!am.canScheduleExactAlarms())return;
      }
      long now=System.currentTimeMillis(),next=p.getLong("nextScheduledAt",0L);
      boolean recalculate=Intent.ACTION_TIME_CHANGED.equals(action)||
        Intent.ACTION_TIMEZONE_CHANGED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
      // Eski hedef zaten gecmisse silme: JobService bunu kacirilmis gorev olarak
      // kaydedip bugunun verisiyle ayri bir catch-up yedegi olusturacak.
      if(recalculate&&(next<=0L||next>now)){p.edit().remove("nextScheduledAt").commit();next=0L;}
      if(next<=0L)next=otomatikSonrakiCalisma(c,now);
      if(next<=0L)return;
      long bootTime=now-android.os.SystemClock.elapsedRealtime();
      // Cihaz gorev zamaninda kapaliysa eski hedefi koru; alarm simdi tetiklenir,
      // servis once gecmis kuyrugunu kaydeder, sonra bugunun verisini ayri yedekler.
      boolean missed=next<bootTime-60000L;
      long trigger=missed?now+1000L:next;
      if(!otomatikYedekAlarmiKur(c,trigger,!missed))
        android.util.Log.e("HaydutlarChat","Acilista otomatik yedek alarmi geri kurulamadi");
    }
  }
  private static boolean otomatikUygulamaOnPlandaMi(Context c){
    try{
      android.app.ActivityManager am=(android.app.ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
      if(am==null)return false;
      List<android.app.ActivityManager.RunningAppProcessInfo> processes=am.getRunningAppProcesses();
      if(processes==null)return false;
      for(android.app.ActivityManager.RunningAppProcessInfo p:processes)
        if(c.getPackageName().equals(p.processName))return p.importance==android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
    }catch(Exception ignored){}
    return false;
  }

  private static boolean otomatikYedekIsiniPlanla(Context c,int dakika){
    try{
      SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(Build.VERSION.SDK_INT==29&&!otomatikSafErisiminiDogrula(c)){
        android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(js!=null)js.cancel(74110);otomatikYedekAlarmiIptalEt(c);
        p.edit().putString("lastKnownStatus","SAF_YenidenSecilmeli").putString("lastErrorCode","SAF_TREE_PERMISSION_REQUIRED").commit();return false;
      }
      long now=System.currentTimeMillis(),missed=p.getLong("nextScheduledAt",0L);
      if(p.getBoolean("enabled",false)&&missed>0L&&missed<now-60000L){
        String period=p.getString("activePeriodId","");
        JSONObject missedResult=otomatikGecmisGorevleriIsle(c,missed,now,period);
        p.edit().putInt("missedBackupCount",p.getInt("missedBackupCount",0)+missedResult.optInt("yeniGorevSayisi",0))
          .putInt("missedBackupFailedCount",p.getInt("missedBackupFailedCount",0)+missedResult.optInt("yeniBasarisizSayisi",0))
          .putBoolean("catchUpPending",true).putString("lastMissedQueueSummary",missedResult.toString())
          .remove("nextScheduledAt").commit();
        // Eski snapshot yoksa tarihsel yedek uydurma; mevcut veriyi simdi ayri yedekle.
        return otomatikYedekIsiniPlanlaAt(c,now+1000L);
      }
      long next=otomatikSonrakiCalisma(c,now);
      if(next<=0L){android.app.job.JobScheduler js=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(js!=null)js.cancel(74110);otomatikYedekAlarmiIptalEt(c);return false;}
      return otomatikYedekIsiniPlanlaAt(c,next);
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Otomatik yedek takvimi kaydedilemedi",e);return false;}
  }
  private boolean OtomatikYedeklemeZamanlaSonuc(int saatDakika){
    try{
      if(saatDakika<0||saatDakika>1439)return false;
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      int oldMinute=p.getInt("backupMinuteOfDay",120);long oldNext=p.getLong("nextScheduledAt",0L);
      String oldDeferredState=p.getString("deferredBackupState","");
      if(!p.edit().putInt("backupMinuteOfDay",saatDakika).remove("nextScheduledAt")
          .remove("deferredBackupState").commit())return false;
      if(p.getBoolean("enabled",false)&&!otomatikYedekIsiniPlanla(context,p.getInt("interval",1440))){
        SharedPreferences.Editor rollback=p.edit().putInt("backupMinuteOfDay",oldMinute).putLong("nextScheduledAt",oldNext);
        if(oldDeferredState.length()>0)rollback.putString("deferredBackupState",oldDeferredState);
        else rollback.remove("deferredBackupState");
        rollback.commit();
        otomatikYedekEskiZamanlamayiGeriKur(context,oldNext);return false;
      }
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Otomatik yedek saati kaydedilemedi",e);return false;}
  }
    @SimpleFunction(description="Güçlü, rastgele otomatik yedekleme parolası üretir ve korumalı yerel kasaya kaydeder. Üretilen parola yalnızca OtomatikYedeklemeParolasiHazirlandi olayında verilir.")
  public void OtomatikYedeklemeParolasiniAyarla(){
    String generated="";
    boolean saved=false;
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(p.contains("txtPasswordBlob")){
        generated=txtYedekParolasiniGetir(context);
        saved=generated!=null&&generated.length()>=12;
        if(saved){OtomatikYedeklemeParolasiHazirlandi(true,generated,"Mevcut parola güvenli kasadan geri alındı.");return;}
      }
    }catch(Exception unreadable){
      OtomatikYedeklemeParolasiHazirlandi(false,"","Kayıtlı parola güvenli kasadan okunamadı; mevcut yedekler korunuyor.");
      return;
    }
    final String alphabet="ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%*-_";
    SecureRandom secureRandom=new SecureRandom();
    StringBuilder value=new StringBuilder(28);
    for(int i=0;i<28;i++)value.append(alphabet.charAt(secureRandom.nextInt(alphabet.length())));
    generated=value.toString();
    saved=txtYedekParolasiniSakla(generated);
    OtomatikYedeklemeParolasiHazirlandi(saved,saved?generated:"",saved?"Yeni parola korumalı yerel kasaya kaydedildi.":"Parola güvenli kasaya kaydedilemedi.");
  }
  @SimpleEvent(description="Otomatik yedekleme parolasının hazırlanma sonucunu bildirir. Parola yalnızca başarılı işlemde verilir.")
  public void OtomatikYedeklemeParolasiHazirlandi(boolean basarili,String parola,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeParolasiHazirlandi",basarili,parola,mesaj);
  }
  @SimpleFunction(description="Android'in 24 saat biçimli saat seçicisini açar. 00:00–23:59 arasında seçilen saat kalıcı kaydedilir; otomatik yedekleme açıksa yeni saate göre zamanlama yenilenir. İptalde önceki ayar korunur ve sonuç OtomatikYedeklemeZamanlandi olayında bildirilir.")
  public void OtomatikYedeklemeZamanla(){
    final SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    final int currentMinute=Math.max(0,Math.min(1439,p.getInt("backupMinuteOfDay",120)));
    try{
      OtomatikYedeklemeSecicisi.saatSec((Activity)form,currentMinute/60,currentMinute%60,
        new OtomatikYedeklemeSecicisi.SaatDinleyici(){
          @Override public void secildi(int saat,int dakika){
            int minute=saat*60+dakika; boolean ok=OtomatikYedeklemeZamanlaSonuc(minute);
            String formatted=String.format(Locale.US,"%02d:%02d",saat,dakika);
            String message=ok?"Otomatik yedekleme saati "+formatted+" olarak kaydedildi.":"Saat kaydedilemedi; önceki geçerli zamanlama korundu.";
            OtomatikYedeklemeZamanlandi(ok,formatted,message);IslemSonucu("OtomatikYedeklemeZamanla",ok,message);
          }
          @Override public void iptalEdildi(){OtomatikYedeklemeZamanlandi(false,"","Saat seçimi iptal edildi; önceki ayar değiştirilmedi.");}
        });
    }catch(Exception e){
      String message="Saat seçicisi açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage());
      OtomatikYedeklemeZamanlandi(false,"",message);IslemSonucu("OtomatikYedeklemeZamanla",false,message);
    }
  }

  @SimpleEvent(description="04 numaralı saat seçicisinin sonucunu bildirir. Tarih alanı içermez; tarih aralığı 06 numaralı takvim bloğunda ayarlanır.")
  public void OtomatikYedeklemeZamanlandi(boolean basarili,String saat,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeZamanlandi",basarili,saat,mesaj);
  }
  private boolean OtomatikYedeklemeSisteminiBaslatSonuc(){
    synchronized(hcaIslemKilidi){
      if(context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getBoolean("backupRunning",false))return false;

    SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    try{
      if(!p.contains("txtPasswordBlob")||!p.getBoolean("txtCacheReady",false))return false;
      String snapshot=txtYedekOnbellekGetir(context);if(snapshot==null||snapshot.length()==0)return false;
      txtYedekParolasiniGetir(context);
      int minute=p.getInt("backupMinuteOfDay",120);if(minute<0||minute>1439)return false;
      String type=p.getString("scheduleType","gunluk");
      if(!"gunluk".equals(type)&&!"günlük".equals(type)&&!"haftalik".equals(type)&&
          !"haftalık".equals(type)&&!"aylik".equals(type)&&!"aylık".equals(type)&&
          !"ozel".equals(type)&&!"özel".equals(type)&&!"aralik".equals(type))return false;
      if(("ozel".equals(type)||"özel".equals(type)||"aralik".equals(type))&&
          (p.getInt("interval",0)<15||p.getInt("interval",0)>525600))return false;
      otomatikYedeklemeHedefiniDogrula(context);
      boolean wasEnabled=p.getBoolean("enabled",false);String previousPeriod=p.getString("activePeriodId","");
      SharedPreferences.Editor enableEdit=p.edit().putBoolean("enabled",true).putBoolean("stopRequested",false)
        .putString("lastKnownStatus","Etkin").putString("lastErrorCode","");
      if(!wasEnabled)enableEdit.putString("activePeriodId",UUID.randomUUID().toString())
        .putLong("workPeriodStartedAt",System.currentTimeMillis()).remove("stoppedAt").remove("nextScheduledAt");
      if(!enableEdit.commit())return false;
      if(otomatikYedekIsiniPlanla(context,p.getInt("interval",1440)))return true;
      p.edit().putBoolean("enabled",wasEnabled).putString("activePeriodId",previousPeriod)
        .putString("lastKnownStatus","ZamanlamaBasarisiz").putString("lastErrorCode","SCHEDULE_START_FAILED").commit();
      if(wasEnabled)otomatikYedekEskiZamanlamayiGeriKur(context,p.getLong("nextScheduledAt",0L));
      else{android.app.job.JobScheduler js=(android.app.job.JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(js!=null)js.cancel(74110);otomatikYedekAlarmiIptalEt(context);}
      return false;
    }catch(Exception e){
      p.edit().putString("lastErrorCode","SCHEDULE_START_FAILED").putString("lastKnownStatus","Baslatilamadi").commit();
      android.util.Log.e("HaydutlarChat","Otomatik yedekleme baslatilamadi",e);return false;
    }
    }
  }
  @SimpleFunction(description="Daha önce belirlenen saat ve takvime göre yerel otomatik yedekleme sistemini başlatır. Veri, tekrar türü ve tarih ayarlarını değiştirmez.")
  public void OtomatikYedeklemeSisteminiBaslat(){
    if(!otomatikYedeklemeOzelIzinleriniKontrolEt())return;
    boolean ok=OtomatikYedeklemeSisteminiBaslatSonuc();
    IslemSonucu("OtomatikYedeklemeSisteminiBaslat",ok,ok?"Otomatik yedekleme sistemi kaydedilmis takvime gore etkinlestirildi.":"Yedekleme parolasi, veri kaynagi, sabit klasor ve takvim ayarlarini kontrol edin.");
  }

  private boolean OtomatikYedeklemeyiDurdurSonuc(){
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      boolean running=p.getBoolean("backupRunning",false);
      boolean saved=p.edit().putBoolean("enabled",false).putBoolean("stopRequested",true)
        .putString("lastKnownStatus",running?"DuraklatmaBekliyor":"Duraklatildi")
        .putString("stopReason","Kullanici istegi").putString("lastStoppedPeriodId",p.getString("activePeriodId",""))
        .putLong("stoppedAt",System.currentTimeMillis()).remove("deferredBackupState").commit();
      if(!saved)return false;
      android.app.job.JobScheduler js=(android.app.job.JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if(js!=null)js.cancel(74110);
      otomatikYedekAlarmiIptalEt(context);
      return true;
    }catch(Exception e){return false;}
  }
  @SimpleFunction(description="Otomatik yedekleme görevini güvenli biçimde durdurur; takvim ayarları ve tamamlanmış yedekler korunur.")
  public void OtomatikYedeklemeyiDurdur(){boolean ok=OtomatikYedeklemeyiDurdurSonuc();IslemSonucu("OtomatikYedeklemeyiDurdur",ok,ok?"Yedekleme duraklatildi.":"Yedekleme duraklatilamadi.");}
  private static JSONObject otomatikKesilenIslemiKurtar(Context c,long now,long bootTime){
    try{
      SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      if(!p.getBoolean("backupRunning",false))return null;
      long started=p.getLong("operationStartedAt",0L);
      long progressAt=p.getLong("lastProgressAt",started);
      boolean rebooted=started>0L&&started<bootTime-60000L;
      boolean paused=p.getBoolean("jobTemporarilyPaused",false)||p.getBoolean("androidJobPaused",false);
      boolean stale=!paused&&progressAt>0L&&now-progressAt>30L*60L*1000L;
      if(!rebooted&&!stale)return null;
      String operationId=p.getString("lastOperationId",UUID.randomUUID().toString());
      String fileName=p.getString("currentFile","");
      int interruptedProgress=Math.max(0,Math.min(99,p.getInt("progress",0)));
      String message="Önceki otomatik yedekleme işlemi kesildi; tamamlanmamış dosya başarılı yedek olarak kaydedilmedi.";
      p.edit().putBoolean("backupRunning",false).putBoolean("stopRequested",false)
        .putInt("interruptedProgress",interruptedProgress)
        .putString("lastOperationStatus","YaridaKesildi").putString("lastErrorCode","INTERRUPTED_RECOVERED")
        .putString("lastError",message).putLong("lastOperationFinishedAt",now).putInt("progress",0)
        .putBoolean("interruptedPendingEvent",true).putString("interruptedOperationId",operationId)
        .putString("interruptedFileName",fileName).putLong("interruptedStartedAt",started)
        .putLong("interruptedFinishedAt",now).remove("currentFile").commit();
      JSONObject result=new JSONObject();result.put("islemID",operationId);result.put("dosyaAdi",fileName);
      result.put("baslamaZamani",started);result.put("bitisZamani",now);result.put("mesaj",message);
      return result;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Kesilen otomatik yedekleme kurtarma kaydi yazilamadi",e);return null;}
  }
  private static long otomatikTarihselSonrakiCalisma(Context c,long after){return OtomatikYedeklemeTakvimMotoru.tarihselSonrakiCalisma(c,after);}
  private static File otomatikGecmisGorevKuyruguDosyasi(Context c)throws IOException{
    File dir=new File(c.getFilesDir(),"haydutlar_auto_backups");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("Gecmis gorev kuyruk klasoru olusturulamadi");
    return new File(dir,"missed_tasks.json");
  }
  private static JSONObject otomatikGecmisGorevKuyruguOku(Context c)throws Exception{
    File file=otomatikGecmisGorevKuyruguDosyasi(c);
    if(!file.isFile())return new JSONObject().put("format","HAYDUTLAR-MISSED-TASKS-1").put("tasks",new JSONArray());
    return new JSONObject(dosyaOkuStatik(file,8L*1024L*1024L));
  }
  private static void otomatikGecmisGorevKuyruguYaz(Context c,JSONObject root)throws Exception{
    File file=otomatikGecmisGorevKuyruguDosyasi(c);byte[] data=root.toString().getBytes("UTF-8");
    android.util.AtomicFile atomic=new android.util.AtomicFile(file);FileOutputStream out=null;
    try{out=atomic.startWrite();out.write(data);out.flush();out.getFD().sync();atomic.finishWrite(out);out=null;}
    catch(Exception e){if(out!=null)atomic.failWrite(out);throw e;}
    finally{Arrays.fill(data,(byte)0);}
  }
  private static void otomatikGecmisGorevO2SonucAyarla(Context c,JSONObject task,boolean success,String errorCode,
      String message,String backupId,String path,long size,int recordCount,long finishedAt)throws Exception{
    long target=task.optLong("hedefYedeklemeZamani",0L);
    long actualStart=task.optLong("gercekBaslamaZamani",target);
    String fileName=path==null||path.length()==0?"":(path.startsWith("content://")?Uri.parse(path).getLastPathSegment():new File(path).getName());
    String uri=path!=null&&path.startsWith("content://")?path:"";
    task.put("yedeklemeID",success?backupId:"");task.put("dosyaAdi",fileName);
    task.put("dosyaYolu",success?(path!=null&&path.startsWith("content://")?"":path):"");task.put("dosyaURI",success?uri:"");
    task.put("dosyaBoyutu",success?size:0L);task.put("islenenKayitSayisi",success?recordCount:0);
    task.put("ilerlemeYuzdesi",success?100:Math.max(0,Math.min(99,task.optInt("ilerlemeYuzdesi",0))));
    task.put("baslamaZamani",actualStart);
    task.put("bitisZamani",finishedAt);task.put("sureMs",Math.max(0L,finishedAt-actualStart));
    task.put("butunlukDurumu",success?"Dogrulandi":"Dogrulanamadi");
    task.put("anahtarKimligi",success?txtYedekAnahtarKimliginiGetir(c,path):"");task.put("hataKodu",errorCode==null?"":errorCode);
    task.put("mesaj",message==null?"":message);task.put("pendingO2Event",true);
    task.put("o2EventDeliveredAt",0L);
  }
  private static JSONObject otomatikGecmisGorevleriIsle(Context c,long ilkHedefZamani,long simdi,String periodId)throws Exception{
    if(periodId==null||periodId.length()==0)periodId="legacy-"+UUID.randomUUID().toString();
    JSONObject root=otomatikGecmisGorevKuyruguOku(c);JSONArray stored=root.optJSONArray("tasks");
    if(stored==null)stored=new JSONArray();
    ArrayList<JSONObject> tasks=new ArrayList<JSONObject>();HashSet<String> ids=new HashSet<String>();
    for(int i=0;i<stored.length();i++){JSONObject task=stored.getJSONObject(i);tasks.add(task);ids.add(task.optString("taskID",""));}
    HashSet<String> completedIds=new HashSet<String>();
    File catalog=otomatikTamamlananKatalogDosyasi(c);
    if(catalog.isFile()){
      JSONArray records=new JSONArray(dosyaOkuStatik(catalog,4L*1024L*1024L));
      for(int i=0;i<records.length();i++){String id=records.getJSONObject(i).optString("gorevID","");if(id.length()>0)completedIds.add(id);}
    }
    for(JSONObject task:tasks)if(completedIds.contains(task.optString("taskID","")))task.put("durum","Tamamlandi");
    int generated=0,newTaskCount=0;long target=ilkHedefZamani;
    while(target>0L&&target<=simdi&&generated<10000){
      String taskId=UUID.nameUUIDFromBytes((periodId+"|"+target).getBytes("UTF-8")).toString();
      if(!ids.contains(taskId)){
        JSONObject task=new JSONObject();task.put("taskID",taskId);task.put("calismaDonemiID",periodId);
        task.put("hedefYedeklemeZamani",target);task.put("kuyrugaEklemeZamani",simdi);
        task.put("durum",completedIds.contains(taskId)?"Tamamlandi":"Bekliyor");
        task.put("denemeSayisi",0);task.put("gercekOlusturulmaZamani",0L);
        task.put("yedeklemeID","");task.put("dosyaYolu","");task.put("hataKodu","");tasks.add(task);ids.add(taskId);newTaskCount++;
      }
      long next=otomatikTarihselSonrakiCalisma(c,target+1000L);
      if(next<=target)break;target=next;generated++;
    }
    Collections.sort(tasks,new Comparator(){public int compare(Object aa,Object bb){
      JSONObject a=(JSONObject)aa,b=(JSONObject)bb;
      long x=a.optLong("hedefYedeklemeZamani",0L),y=b.optLong("hedefYedeklemeZamani",0L);
      if(x<y)return -1;if(x>y)return 1;return a.optString("taskID","").compareTo(b.optString("taskID",""));
    }});
    int queueCount=0,completed=0,failed=0,pending=0,newFailedCount=0;
    String password="";
    for(JSONObject task:tasks){
      String status=task.optString("durum","Bekliyor");
      boolean belongsToPeriod=periodId.equals(task.optString("calismaDonemiID",""));
      if(!belongsToPeriod&&!"Bekliyor".equals(status)&&!"YenidenDenenecek".equals(status))continue;
      queueCount++;
      if("Tamamlandi".equals(status)){completed++;continue;}
      if("Basarisiz".equals(status)){failed++;continue;}
      if("YenidenDenenecek".equals(status)&&task.optLong("yenidenDenemeZamani",0L)>System.currentTimeMillis()){pending++;continue;}
      task.put("denemeSayisi",task.optInt("denemeSayisi",0)+1);
      task.put("gercekBaslamaZamani",System.currentTimeMillis()).put("ilerlemeYuzdesi",0);
      File snapshotRoot=new File(c.getFilesDir(),"haydutlar_auto_snapshots");
      String taskId=task.optString("taskID","");
      String snapshotPath=task.optString("snapshotYolu","");
      if(snapshotPath.length()==0)snapshotPath=new File(snapshotRoot,taskId+".txt").getAbsolutePath();
      File snapshot=new File(snapshotPath).getCanonicalFile();
      String snapshotRootPath=snapshotRoot.getCanonicalPath()+File.separator;
      if(!snapshot.getPath().startsWith(snapshotRootPath)||!snapshot.getName().equals(taskId+".txt")){
        long failedAt=System.currentTimeMillis();String failMessage="Geçmiş snapshot yolu görev kimliğiyle eşleşmedi; dosya kullanılmadı.";
        task.put("durum","Basarisiz");task.put("sonucZamani",failedAt);failed++;newFailedCount++;
        otomatikGecmisGorevO2SonucAyarla(c,task,false,"HISTORICAL_SNAPSHOT_INVALID_PATH",failMessage,"","",0L,0,failedAt);
      }else if(!snapshot.isFile()||!snapshot.canRead()||snapshot.length()==0L){
        long failedAt=System.currentTimeMillis();String failMessage="Hedef zamana ait gerçek geçmiş veri görüntüsü bulunamadı; güncel veri geçmiş tarihli yedek olarak kullanılmadı.";
        task.put("durum","Basarisiz");task.put("sonucZamani",failedAt);failed++;newFailedCount++;
        otomatikGecmisGorevO2SonucAyarla(c,task,false,"HISTORICAL_SNAPSHOT_UNAVAILABLE",failMessage,"","",0L,0,failedAt);
      }else{
        String outputPath="";
        try{
          File snapshotMetaFile=new File(snapshotRoot,taskId+".meta.json");
          if(!snapshotMetaFile.isFile())throw new IOException("Geçmiş snapshot metadata kaydı bulunamadı");
          JSONObject snapshotMeta=new JSONObject(dosyaOkuStatik(snapshotMetaFile,65536L));
          if(!taskId.equals(snapshotMeta.optString("taskID",""))||
             !task.optString("calismaDonemiID","").equals(snapshotMeta.optString("calismaDonemiID",""))||
             task.optLong("hedefYedeklemeZamani",0L)!=snapshotMeta.optLong("hedefYedeklemeZamani",-1L))
            throw new IOException("Geçmiş snapshot görev veya hedef zaman bilgisiyle eşleşmiyor");
          task.put("ilerlemeYuzdesi",15);
          if(password.length()==0)password=txtYedekParolasiniGetir(c);
          String plain=txtYedekCoz(c,snapshot.getAbsolutePath(),password);
          if(plain==null||plain.length()==0)throw new IOException("Geçmiş veri görüntüsü boş veya doğrulanamadı");
          task.put("ilerlemeYuzdesi",40);
          String snapshotHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(plain.getBytes("UTF-8")));
          if(!snapshotHash.equals(snapshotMeta.optString("sha256","")))throw new IOException("Geçmiş snapshot SHA-256 doğrulaması başarısız");
          task.put("ilerlemeYuzdesi",55);
          outputPath=txtYedekOlustur(c,plain,password,task);
          task.put("ilerlemeYuzdesi",90);
          String backupId=UUID.randomUUID().toString();long created=System.currentTimeMillis();
          task.put("ilerlemeYuzdesi",95);
          otomatikTamamlananYedegiKaydet(c,backupId,outputPath,created,"tam",
            periodId,task.optLong("hedefYedeklemeZamani",0L),task.optString("taskID",""));
          task.put("ilerlemeYuzdesi",100);
          String successMessage="Geçmiş snapshot doğrulandı ve ayrı dosya olarak oluşturuldu.";
          int restoredRecords=otomatikYedeklemeKayitSayisiniGetir(plain);
          task.put("durum","Tamamlandi");task.put("gercekOlusturulmaZamani",created);
          task.put("butunlukDurumu","Dogrulandi");task.put("hataKodu","");task.put("mesaj",successMessage);
          task.put("islenenKayitSayisi",restoredRecords);
          otomatikGecmisGorevO2SonucAyarla(c,task,true,"",successMessage,backupId,outputPath,otomatikYedekDosyaBoyutu(c,outputPath),restoredRecords,created);
          completed++;
        }catch(Exception snapshotError){
          if(outputPath.length()>0)otomatikYedekDosyasiniSil(c,outputPath);
          String detail=snapshotError.getMessage()==null?"":snapshotError.getMessage().toLowerCase(Locale.ROOT);
          boolean retryable=detail.contains("depolama")||detail.contains("storage")||detail.contains("no space")||
            detail.contains("enospc")||detail.contains("permission denied")||detail.contains("erişim");
          if(retryable){
            task.put("durum","YenidenDenenecek");task.put("hataKodu","HISTORICAL_BACKUP_RETRYABLE");
            task.put("yenidenDenemeZamani",System.currentTimeMillis()+5L*60L*1000L);
            task.put("mesaj","Geçmiş snapshot doğrulandı ancak geçici depolama/erişim sorunu oluştu; sonraki devam ettirmede yeniden denenecek.");
            pending++;
          }else{
            long failedAt=System.currentTimeMillis();String failMessage="Geçmiş snapshot açılamadı veya doğrulanamadı; yedek oluşturulmadı.";
            task.put("durum","Basarisiz");
            otomatikGecmisGorevO2SonucAyarla(c,task,false,"HISTORICAL_SNAPSHOT_INVALID",failMessage,"","",0L,0,failedAt);
            failed++;newFailedCount++;
          }
          task.put("sonucZamani",System.currentTimeMillis());
        }
      }
      root.put("tasks",new JSONArray(tasks));root.put("updatedAt",System.currentTimeMillis());
      otomatikGecmisGorevKuyruguYaz(c,root);
    }
    root.put("tasks",new JSONArray(tasks));root.put("updatedAt",System.currentTimeMillis());
    root.put("sonIslenenDonemID",periodId);otomatikGecmisGorevKuyruguYaz(c,root);
    JSONObject result=new JSONObject();result.put("calismaDonemiID",periodId);
    result.put("kuyrukSayisi",queueCount);result.put("tamamlananSayisi",completed);
    result.put("basarisizSayisi",failed);result.put("bekleyenSayisi",pending);
    result.put("yeniGorevSayisi",newTaskCount);result.put("yeniBasarisizSayisi",newFailedCount);
    result.put("durum",failed>0?"GecmisVeriYok":(pending>0?"YenidenDenenecek":"Etkin"));
    result.put("mesaj",failed>0?"Geçmiş snapshot bulunmayan görevler başarısız olarak kaydedildi.":
      (pending>0?"Geçici hata alan görevler kalıcı kuyrukta yeniden deneme için bekliyor.":"Kaçırılmış görev kuyruğu kontrol edildi."));
    return result;
  }

  private boolean OtomatikYedeklemeyeDevamEtSonuc(){
    synchronized(hcaIslemKilidi){

    SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    JSONObject summary=new JSONObject();long now=System.currentTimeMillis();
    String oldPeriod=p.getString("activePeriodId","");boolean scheduleWasEnabled=p.getBoolean("enabled",false);
    long previousNext=p.getLong("nextScheduledAt",0L);
    try{
      JSONObject interrupted=otomatikKesilenIslemiKurtar(context,now,now-android.os.SystemClock.elapsedRealtime());
      if(interrupted==null&&p.getBoolean("backupRunning",false))throw new IOException("Devam ettirme sırasında başka bir yedekleme zaten çalışıyor");
      if(!p.getBoolean("txtCacheReady",false)||!p.contains("txtPasswordBlob"))throw new IOException("Yedekleme parolası veya veri önbelleği hazır değil");
      String snapshot=txtYedekOnbellekGetir(context);if(snapshot==null||snapshot.length()==0)throw new IOException("Yedeklenecek güncel veri bulunamadı");
      String password=txtYedekParolasiniGetir(context);if(password==null||password.length()<12)throw new IOException("Yedekleme parolası doğrulanamadı");
      String keyId=otomatikYedekAnahtarKimligi(context,false);if(keyId==null||keyId.length()==0)throw new IOException("Şifreleme anahtarı erişilebilir değil");
      byte[] keyProbe=otomatikYedekAnahtariGetir(context,keyId,false);
      try{if(keyProbe==null||keyProbe.length<32)throw new IOException("Şifreleme anahtarı doğrulanamadı");}
      finally{if(keyProbe!=null)Arrays.fill(keyProbe,(byte)0);}
      otomatikYedeklemeHedefiniDogrula(context);
      if(Build.VERSION.SDK_INT!=29&&otomatikOrtakYedekDizini(context).getUsableSpace()<1024L*1024L)
        throw new IOException("Sabit otomatik yedekleme klasöründe depolama alanı yetersiz");
      int interval=p.getInt("interval",1440);long firstTarget=previousNext;
      if(oldPeriod.length()==0)oldPeriod="legacy-"+UUID.randomUUID().toString();
      JSONObject queue=otomatikGecmisGorevleriIsle(context,firstTarget,now,oldPeriod);
      String newPeriod=UUID.randomUUID().toString();
      if(!p.edit().putBoolean("enabled",true).putBoolean("stopRequested",false)
          .putBoolean("catchUpPending",false).putString("lastStoppedPeriodId",oldPeriod)
          .putString("activePeriodId",newPeriod).putLong("workPeriodStartedAt",now)
          .putLong("resumedAt",now).remove("stoppedAt").remove("nextScheduledAt")
          .putString("lastKnownStatus","Etkin").putString("lastErrorCode","").commit())
        throw new IOException("Yeni çalışma dönemi kaydedilemedi");
      if(!otomatikYedekIsiniPlanla(context,interval)){
        p.edit().putBoolean("enabled",false).putString("activePeriodId",oldPeriod)
          .putString("lastKnownStatus","ZamanlamaBasarisiz").putString("lastErrorCode","SCHEDULE_RESUME_FAILED").commit();
        android.app.job.JobScheduler js=(android.app.job.JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if(js!=null)js.cancel(74110);
        throw new IOException("Android arka plan zamanlaması yeniden kurulamadı");
      }
      summary.put("durum",queue.optString("durum","Etkin"));
      summary.put("kuyrukSayisi",queue.optInt("kuyrukSayisi",0));
      summary.put("tamamlananSayisi",queue.optInt("tamamlananSayisi",0));
      summary.put("basarisizSayisi",queue.optInt("basarisizSayisi",0));
      summary.put("mesaj",queue.optString("mesaj","Otomatik yedekleme yeniden etkinleştirildi."));
      summary.put("calismaDonemiID",newPeriod);summary.put("basarili",true);
      if(interrupted!=null)summary.put("kesilenIslem",true);
      p.edit().putInt("missedBackupCount",p.getInt("missedBackupCount",0)+queue.optInt("yeniGorevSayisi",0))
        .putInt("missedBackupFailedCount",p.getInt("missedBackupFailedCount",0)+queue.optInt("yeniBasarisizSayisi",0))
        .putString("resumeLastResult",summary.toString()).commit();
      return true;
    }catch(Exception e){
      try{
        summary.put("durum","Basarisiz");summary.put("kuyrukSayisi",0);
        summary.put("tamamlananSayisi",0);summary.put("basarisizSayisi",0);
        summary.put("mesaj",e.getMessage()==null?"Otomatik yedekleme devam ettirilemedi":e.getMessage());
        summary.put("basarili",false);p.edit().putBoolean("enabled",scheduleWasEnabled)
          .putString("activePeriodId",oldPeriod).putLong("nextScheduledAt",previousNext)
          .putString("resumeLastResult",summary.toString()).putString("lastKnownStatus","DevamEttirilemedi")
          .putString("lastErrorCode","SCHEDULE_RESUME_FAILED").commit();
        if(scheduleWasEnabled)otomatikYedekEskiZamanlamayiGeriKur(context,previousNext);
        else{android.app.job.JobScheduler js=(android.app.job.JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
          if(js!=null)js.cancel(74110);otomatikYedekAlarmiIptalEt(context);}
      }catch(Exception ignored){}
      android.util.Log.e("HaydutlarChat","Otomatik yedekleme guvenli devam ettirilemedi",e);return false;
    }
    }
  }
  private synchronized void otomatikBekleyenO2SonuclariniGonder(){
    SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    try{
      JSONArray queue=new JSONArray(p.getString("pendingO2Results","[]"));int sent=0;
      while(queue.length()>0&&sent<100){
        JSONObject item=queue.getJSONObject(0);
        boolean delivered=EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",
          item.optBoolean("basarili",false),item.optString("islemID",""),
          item.optString("yedeklemeID",""),item.optString("durum","Basarisiz"),item.optString("yedeklemeTuru","tam"),
          item.optString("dosyaAdi",""),item.optString("dosyaYolu",""),item.optString("dosyaURI",""),
          item.optLong("dosyaBoyutu",0L),item.optInt("islenenKayitSayisi",0),item.optInt("ilerlemeYuzdesi",0),
          item.optLong("baslamaZamani",0L),item.optLong("bitisZamani",0L),item.optLong("sureMs",0L),
          item.optString("butunlukDurumu",""),item.optString("anahtarKimligi",""),
          item.optString("hataKodu",""),item.optString("mesaj",""));
        if(!delivered)break;
        queue.remove(0);
        if(!p.edit().putString("pendingO2Results",queue.toString()).commit()){
          android.util.Log.e("HaydutlarChat","O2 teslim kaydi kalici yazilamadi",new IOException("pendingO2Results commit failed"));
          break;
        }
        sent++;
      }
      if(sent>=100&&queue.length()>0){
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){
          public void run(){otomatikBekleyenO2SonuclariniGonder();}
        },100L);
      }
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Bekleyen O2 sonuc olaylari gonderilemedi",e);}
  }
  private void otomatikGecmisGorevOlaylariniGonder(){
    otomatikBekleyenO2SonuclariniGonder();
    try{
      File queueFile=new File(context.getFilesDir(),"haydutlar_auto_backups/missed_tasks.json");
      if(!queueFile.isFile())return;
      JSONObject root=new JSONObject(dosyaOkuStatik(queueFile,8L*1024L*1024L));
      JSONArray tasks=root.optJSONArray("tasks");if(tasks==null)return;
      int sent=0;
      for(int i=0;i<tasks.length()&&sent<1000;i++){
        JSONObject task=tasks.getJSONObject(i);if(!task.optBoolean("pendingO2Event",false))continue;
        boolean success="Tamamlandi".equals(task.optString("durum",""));
        String operationId=task.optString("taskID",UUID.randomUUID().toString());
        String backupId=success?task.optString("yedeklemeID",""):"";
        String status=success?"Tamamlandi":"Basarisiz";
        long start=task.optLong("baslamaZamani",task.optLong("hedefYedeklemeZamani",0L));
        long finish=task.optLong("bitisZamani",task.optLong("sonucZamani",System.currentTimeMillis()));
        long duration=task.optLong("sureMs",Math.max(0L,finish-start));
        boolean delivered=EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",success,operationId,backupId,status,"tam",
          task.optString("dosyaAdi",""),task.optString("dosyaYolu",""),task.optString("dosyaURI",""),
          task.optLong("dosyaBoyutu",0L),task.optInt("islenenKayitSayisi",0),
          task.optInt("ilerlemeYuzdesi",success?100:0),start,finish,duration,
          task.optString("butunlukDurumu",success?"Dogrulandi":"Dogrulanamadi"),
          task.optString("anahtarKimligi",""),task.optString("hataKodu",""),task.optString("mesaj",""));
        if(!delivered)break;
        task.put("pendingO2Event",false);task.put("o2EventDeliveredAt",System.currentTimeMillis());
        root.put("tasks",tasks);root.put("updatedAt",System.currentTimeMillis());
        otomatikGecmisGorevKuyruguYaz(context,root);sent++;
      }
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Kacirilan yedek gorevlerinin O2 olaylari gonderilemedi",e);}
  }
  private void otomatikKesintiOlayiniGonder(){
    SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    if(!p.getBoolean("interruptedPendingEvent",false))return;
    long start=p.getLong("interruptedStartedAt",0L),finish=p.getLong("interruptedFinishedAt",System.currentTimeMillis());
    String operationId=p.getString("interruptedOperationId",UUID.randomUUID().toString());
    int interruptedProgress=Math.max(0,Math.min(99,p.getInt("interruptedProgress",0)));
    boolean delivered=EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",false,operationId,"","YaridaKesildi","tam",
      p.getString("interruptedFileName",""),"","",0L,0,interruptedProgress,start,finish,Math.max(0L,finish-start),
      "Dogrulanamadi","","INTERRUPTED_RECOVERED",
      "Önceki otomatik yedekleme işlemi kesildi; tamamlanmamış dosya başarılı yedek olarak kaydedilmedi.");
    if(delivered)p.edit().putBoolean("interruptedPendingEvent",false).remove("interruptedProgress").commit();
  }
  @SimpleFunction(description="Kaydedilmiş otomatik yedekleme görevini devam ettirir; durdurulmuş sistem kendiliğinden yeniden başlamaz.")
  public void OtomatikYedeklemeyeDevamEt(){
    boolean ok=OtomatikYedeklemeyeDevamEtSonuc();SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    otomatikKesintiOlayiniGonder();
    otomatikGecmisGorevOlaylariniGonder();
    JSONObject result=new JSONObject();try{result=new JSONObject(p.getString("resumeLastResult","{}"));}catch(Exception ignored){}
    String status=result.optString("durum",ok?"Etkin":"Basarisiz");
    int queue=result.optInt("kuyrukSayisi",0),completed=result.optInt("tamamlananSayisi",0),failed=result.optInt("basarisizSayisi",0);
    String message=result.optString("mesaj",ok?"Otomatik yedekleme yeniden etkinleştirildi.":"Yedekleme ayarları veya veri önbelleği bulunamadı.");
    OtomatikYedeklemeyeDevamEdildi(ok,status,queue,completed,failed,message);
    IslemSonucu("OtomatikYedeklemeyeDevamEt",ok,message);
  }
  private static String otoDurumMetni(java.util.Map<String,?> values,String key,String fallback){
    Object value=values.get(key);return value==null?fallback:String.valueOf(value);
  }
  private static long otoDurumSayisi(java.util.Map<String,?> values,String key,long fallback){
    Object value=values.get(key);return value instanceof Number?((Number)value).longValue():fallback;
  }
  private static int otoDurumTamsayi(java.util.Map<String,?> values,String key,int fallback){
    Object value=values.get(key);return value instanceof Number?((Number)value).intValue():fallback;
  }
  private static boolean otoDurumBoolean(java.util.Map<String,?> values,String key,boolean fallback){
    Object value=values.get(key);return value instanceof Boolean?((Boolean)value).booleanValue():fallback;
  }
  @SimpleFunction(description="Otomatik yedekleme sisteminin salt okunur, tutarlı durum anlık görüntüsünü tek seferde OtomatikYedeklemeDurumuHazir olayıyla döndürür.")
  public void OtomatikYedeklemeDurumunuGetir(){
    otomatikKesintiOlayiniGonder();
    otomatikGecmisGorevOlaylariniGonder();
    final long now=System.currentTimeMillis();final String queryId=UUID.randomUUID().toString();
    boolean success=false,enabled=false,running=false,keyAccessible=false,keyVerified=false,keyRecoverable=false,stuck=false;
    String generalStatus="Bilinmiyor",lastOperationStatus="Bilinmiyor",lastOperationId="",currentFile="";
    String lastErrorCode="",lastError="",passwordStatus="Bilinmiyor",keyStatus="Bilinmiyor",keyId="";
    String recoveryStatus="Mevcut degil",recoveryPath="",backgroundStatus="Bilinmiyor";
    String integrityResult="Bilinmiyor",verifiedBackupId="",integrityError="",restoreStatus="Bilinmiyor";
    String lastRecordedStatus="Bilinmiyor",liveStatus="Canli kontrol yapilamadi",nextAction="Bilinmiyor";
    String delayReason="Bilinmiyor",dataFreshness="Bilinmiyor",stuckId="",stuckReason="",permissionsSummary="";
    String snapshotId=UUID.randomUUID().toString(),errorCode="",message="";
    int pending=0,completed=0,failed=0,retries=0,missed=0,progress=0,keyVersion=0;
    long freeBytes=-1L,requiredBytes=-1L,nextBackup=0L,lastSuccess=0L,lastChange=0L,lastUpdate=0L;
    long plannedStart=0L,actualStart=0L,delayMs=0L,lastIntegrity=0L,lastLiveCheck=now;
    long stuckWait=0L,lastProgress=0L;
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      java.util.Map<String,?> snap=p.getAll();
      enabled=otoDurumBoolean(snap,"enabled",false);
      running=otoDurumBoolean(snap,"backupRunning",false);
      lastOperationStatus=otoDurumMetni(snap,"lastOperationStatus","Bilinmiyor");
      lastOperationId=otoDurumMetni(snap,"lastOperationId","");
      currentFile=running?otoDurumMetni(snap,"currentFile",""):"";
      pending=Math.max(0,otoDurumTamsayi(snap,"pendingCount",0));
      failed=Math.max(0,otoDurumTamsayi(snap,"failedCount",0)+otoDurumTamsayi(snap,"missedBackupFailedCount",0));
      retries=Math.max(0,otoDurumTamsayi(snap,"retryCount",0));
      missed=Math.max(0,otoDurumTamsayi(snap,"missedBackupCount",0));
      progress=running?Math.max(0,Math.min(100,otoDurumTamsayi(snap,"progress",0))):0;
      lastErrorCode=otoDurumMetni(snap,"lastErrorCode","");
      lastError=otoDurumMetni(snap,"lastError","");
      if(otoDurumBoolean(snap,"dataRecoveryWarning",false)||otoDurumBoolean(snap,"dataRecoveryBlocked",false)){
        String recoveryCode=otoDurumMetni(snap,"lastDataRecoveryErrorCode","DATA_WAL_RECOVERY_FAILED");
        String recoveryMessage=otoDurumMetni(snap,"lastDataRecoveryError","Bekleyen veri gunlugu kurtarilamadi; son saglam snapshot kullaniliyor.");
        if(lastErrorCode.length()==0)lastErrorCode=recoveryCode;
        if(lastError.length()==0)lastError=recoveryMessage;
      }
      lastChange=otoDurumSayisi(snap,"lastChangeAt",0L);
      lastUpdate=otoDurumSayisi(snap,"dataUpdatedAt",0L);
      lastSuccess=otoDurumSayisi(snap,"lastTime",0L);
      nextBackup=otoDurumSayisi(snap,"nextScheduledAt",0L);
      if(nextBackup<=0L&&enabled)nextBackup=otomatikSonrakiCalisma(context,now);
      plannedStart=otoDurumSayisi(snap,"lastPlannedBackupAt",0L);
      actualStart=otoDurumSayisi(snap,"operationStartedAt",0L);
      delayMs=plannedStart>0L&&actualStart>plannedStart?actualStart-plannedStart:0L;
      delayReason=delayMs>0L?otoDurumMetni(snap,"lastScheduleDelayReason","Bilinmiyor"):"Gecikme yok";
      lastIntegrity=otoDurumSayisi(snap,"lastIntegrityAt",0L);
      integrityResult=otoDurumMetni(snap,"lastIntegrityResult","Bilinmiyor");
      verifiedBackupId=otoDurumMetni(snap,"lastVerifiedBackupId","");
      integrityError=otoDurumMetni(snap,"lastIntegrityError","");
      restoreStatus=otoDurumMetni(snap,"restoreStatus","Bilinmiyor");
      lastRecordedStatus=otoDurumMetni(snap,"lastKnownStatus","Bilinmiyor");
      lastProgress=otoDurumSayisi(snap,"lastProgressAt",actualStart);
      long threshold=Math.max(5L*60L*1000L,otoDurumSayisi(snap,"stuckThresholdMs",30L*60L*1000L));
      stuck=running&&!otoDurumBoolean(snap,"jobTemporarilyPaused",false)&&lastProgress>0L&&now-lastProgress>threshold;
      stuckId=stuck?lastOperationId:"";
      stuckWait=stuck?Math.max(0L,now-lastProgress):0L;
      stuckReason=stuck?"Son ilerleme zamanindan beri kayit guncellenmedi":(otoDurumBoolean(snap,"jobTemporarilyPaused",false)?"Android gorevi gecici duraklatti":"Takili gorev yok");
      requiredBytes=otoDurumSayisi(snap,"estimatedRequiredBytes",-1L);
      File backupDir=null;boolean safFolderAccessible=false;
      try{backupDir=otomatikOrtakYedekDizini(context);}
      catch(Exception storageAccessError){if(errorCode.length()==0)errorCode=storageAccessError.getMessage()==null?"SHARED_FOLDER_UNAVAILABLE":storageAccessError.getMessage();}
      {File storageProbe=backupDir!=null?backupDir:Environment.getExternalStorageDirectory();freeBytes=storageProbe.getUsableSpace();if(freeBytes<0L)freeBytes=-1L;}
      String catalogText="";
      File catalog=otomatikTamamlananKatalogDosyasi(context);
      if(catalog.isFile()){
        catalogText=dosyaOkuStatik(catalog,4L*1024L*1024L);
        JSONArray records=new JSONArray(catalogText);long latestCompletedAt=0L;
        for(int ri=0;ri<records.length();ri++){
          JSONObject item=records.getJSONObject(ri);
          String type=item.optString("yedeklemeTuru","");
          if(!"geri_donus".equals(type)&&"Tamamlandi".equals(item.optString("durum",""))){
            completed++;long created=item.optLong("gercekOlusturulmaZamani",item.optLong("olusturulmaZamani",0L));
            if(created>latestCompletedAt)latestCompletedAt=created;
          }
        }
        if(lastSuccess<=0L)lastSuccess=latestCompletedAt;
      }
      try{
        File missedQueueFile=new File(context.getFilesDir(),"haydutlar_auto_backups/missed_tasks.json");
        if(missedQueueFile.isFile()){
          JSONObject missedRoot=new JSONObject(dosyaOkuStatik(missedQueueFile,8L*1024L*1024L));
          JSONArray missedTasks=missedRoot.optJSONArray("tasks");
          if(missedTasks!=null)for(int mi=0;mi<missedTasks.length();mi++){
            String taskStatus=missedTasks.getJSONObject(mi).optString("durum","");
            if("Bekliyor".equals(taskStatus)||"YenidenDenenecek".equals(taskStatus))pending++;
            if("YenidenDenenecek".equals(taskStatus))retries++;
          }
        }
      }catch(Exception queueReadError){if(errorCode.length()==0)errorCode="MISSED_QUEUE_READ_FAILED";}
      String passwordBlob=otoDurumMetni(snap,"txtPasswordBlob","");
      if(passwordBlob.length()==0)passwordStatus="Mevcut degil";
      else{try{String pw=txtYedekParolasiniGetir(context);passwordStatus=pw!=null&&pw.length()>=12?"Kayitli ve erisilebilir":"Kayitli ancak dogrulanamadi";}
        catch(Exception passwordError){passwordStatus="Erisilemiyor";}}
      keyId=otoDurumMetni(snap,"backupDataKeyId","");
      keyVersion=otoDurumTamsayi(snap,"backupDataKeyVersion",0);
      if(keyId.length()>0){
        try{byte[] material=otomatikYedekAnahtariGetir(context,keyId,false);
          keyAccessible=material!=null&&material.length==32;
          if(keyAccessible){String check=hexDizisi(MessageDigest.getInstance("SHA-256").digest(material));keyVerified=check.length()==64;}
          if(material!=null)Arrays.fill(material,(byte)0);
        }catch(Exception keyError){keyAccessible=false;}
      }
      keyStatus=keyId.length()==0?"Mevcut degil":(keyAccessible?"Erisilebilir":"Erisilemiyor");
      JSONObject keyRing=new JSONObject(otoDurumMetni(snap,"backupDataKeyRing","{}"));
      keyRecoverable=keyId.length()>0&&keyRing.has(keyId)&&keyAccessible;
      if(false){recoveryPath=otoDurumMetni(snap,"lastHkeyExportPath","");
        recoveryStatus=otomatikYedekDosyasiVar(context,recoveryPath)&&otomatikYedekDosyaBoyutu(context,recoveryPath)>0L?"Hazır":
          (otoDurumSayisi(snap,"lastHkeyExportAt",0L)>0L?"Kayıtlı ancak dosya bulunamadı":"Mevcut değil");}
      else{File recoveryFile=backupDir==null?null:new File(backupDir,"Haydutlar-Anahtar-Yedegi.hkey");
        recoveryPath=recoveryFile!=null&&recoveryFile.isFile()?recoveryFile.getAbsolutePath():"";
        recoveryStatus=recoveryFile!=null&&recoveryFile.isFile()&&recoveryFile.length()>0?"Hazir":
          (otoDurumSayisi(snap,"lastHkeyExportAt",0L)>0L?"Kayitli ancak dosya bulunamadi":"Mevcut degil");}
      boolean alarmScheduled=otomatikYedekAlarmiKayitliMi(context);
      boolean exactAlarmPermission=Build.VERSION.SDK_INT<31;
      if(Build.VERSION.SDK_INT>=31){AlarmManager am=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);exactAlarmPermission=am!=null&&am.canScheduleExactAlarms();}
      boolean notificationPermission=Build.VERSION.SDK_INT<33||
        context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED;
      boolean allFilesAccess=Build.VERSION.SDK_INT<30||Environment.isExternalStorageManager()||Environment.isExternalStorageLegacy();
      boolean batteryOptimizationExempt=Build.VERSION.SDK_INT<23;
      if(Build.VERSION.SDK_INT>=23){
        android.os.PowerManager power=(android.os.PowerManager)context.getSystemService(Context.POWER_SERVICE);
        batteryOptimizationExempt=power!=null&&power.isIgnoringBatteryOptimizations(context.getPackageName());
      }
      String batteryOptimizationStatus=Build.VERSION.SDK_INT<23?"Uygulanamaz":
        (batteryOptimizationExempt?"Muaf":"Etkin; Android veya üretici erteleyebilir");
      boolean folderAccessible=backupDir!=null&&backupDir.isDirectory()&&backupDir.canRead()&&backupDir.canWrite();
      backgroundStatus=(alarmScheduled?"Kesin alarm kayitli":(enabled?"Kesin alarm kayitli degil":"Devre disi"))+
        "; Pil optimizasyonu: "+batteryOptimizationStatus;
      permissionsSummary="Bildirim izni: "+(notificationPermission?"Açık":"Kapalı")
        +"; Tüm dosyalara erişim: "+(allFilesAccess?"Açık":"Kapalı")
        +"; Kesin alarm erişimi: "+(exactAlarmPermission?"Açık":"Kapalı")
        +"; Kesin alarm: "+(alarmScheduled?"Planlı":"Planlı değil")
        +"; Pil optimizasyonu: "+batteryOptimizationStatus
        +"; Yedekleme klasörü: "+(folderAccessible?"Erişilebilir":"Erişilemiyor")
        +"; Eski depolama uyumluluğu: "+(Build.VERSION.SDK_INT==29?(folderAccessible?"Etkin":"Target SDK/legacy ayarı uygun değil"):"Uygulanamaz");
      lastError=lastError.length()==0?"":lastError;
      generalStatus=running?"Devam ediyor":(enabled?"Etkin":"Duraklatildi");
      if(passwordStatus.equals("Mevcut degil"))generalStatus="Kurulum gerekli";
      else if(enabled&&(!allFilesAccess||!exactAlarmPermission||!folderAccessible))generalStatus="IzinBekleniyor";
      nextAction=running?"Devam eden yedeklemeyi tamamla":
        (Build.VERSION.SDK_INT==29&&!folderAccessible?"Android 10 için uygulama targetSdkVersion 29 ve requestLegacyExternalStorage ayarını doğrula": 
        (enabled&&(!allFilesAccess||!exactAlarmPermission||!folderAccessible)?"Gerekli Android erişimlerini ver":
        (enabled?"Sonraki yedekleme zamanını bekle":"Kullanıcı başlatması bekleniyor")));
      dataFreshness=lastChange<=0L?"Bilinmiyor":(now-lastChange<=24L*60L*60L*1000L?"Guncel":"Eski");
      liveStatus="Canli kontrol yapildi";
      success=true;
      message="Durum snapshot'i olusturuldu";
    }catch(Exception e){
      errorCode="STATUS_READ_FAILED";
      message="Durum snapshot'i okunamadi";
      generalStatus="Bilinmiyor";
    }
    OtomatikYedeklemeDurumuHazir(queryId,success,generalStatus,enabled,running,lastOperationStatus,lastOperationId,
      pending,running?1:0,completed,failed,progress,currentFile,lastErrorCode,lastError,freeBytes,requiredBytes,
      passwordStatus,keyStatus,keyAccessible,keyVerified,keyRecoverable,keyId,keyVersion,recoveryStatus,recoveryPath,
      nextBackup,lastSuccess,lastChange,lastUpdate,now,dataFreshness,plannedStart,actualStart,delayMs,delayReason,
      backgroundStatus,missed,lastIntegrity,integrityResult,verifiedBackupId,integrityError,retries,restoreStatus,
      lastRecordedStatus,liveStatus,lastLiveCheck,nextAction,stuck,stuckId,stuckWait,stuckReason,lastProgress,
      permissionsSummary,snapshotId,errorCode,message);
  }
  @SimpleEvent(description="OtomatikYedeklemeDurumunuGetir çağrısının tek ve tutarlı durum snapshot'ını döndürür. Alanlar sırasıyla sorgu/sonuç, sistem ve kuyruk, depolama, parola-anahtar-kurtarma, zamanlama, bütünlük, geri yükleme, canlı durum, takılı görev ve izin bilgileridir. Gizli parola veya anahtar malzemesi içermez.")
  public void OtomatikYedeklemeDurumuHazir(String sorguID,boolean basarili,String genelDurum,boolean etkin,
      boolean yedeklemeDevamEdiyor,String sonIslemDurumu,String sonIslemID,int bekleyenGorevSayisi,
      int calisanGorevSayisi,int tamamlananGorevSayisi,int basarisizGorevSayisi,int ilerlemeYuzdesi,
      String islenenDosya,String sonHataKodu,String sonHataAciklamasi,long bosDepolamaBayt,
      long gerekliDepolamaBayt,String parolaDurumu,String anahtarDurumu,boolean anahtarErisilebilir,
      boolean anahtarDogrulanabilir,boolean anahtarKurtarilabilir,String anahtarKimligi,int anahtarSurumu,
      String kurtarmaPaketiDurumu,String kurtarmaPaketiYolu,long sonrakiYedeklemeZamani,
      long sonBasariliYedeklemeZamani,long sonDegisiklikZamani,long sonGuncellemeZamani,
      long durumSorgulamaZamani,String veriGuncelligi,long planlananYedeklemeZamani,
      long gercekBaslamaZamani,long zamanlamaSapmasiMs,String zamanlamaGecikmeNedeni,
      String androidArkaPlanZamanlamaDurumu,int kacirilanYedekSayisi,long sonDogrulamaZamani,
      String sonDogrulamaSonucu,String dogrulananYedekID,String dogrulamaHataKodu,
      int yenidenDenemeBekleyenGorevSayisi,String geriYuklemeDurumu,String sonKayitliDurum,
      String canliDurum,long sonCanliKontrolZamani,String sonrakiIslem,boolean takiliGorevVar,
      String takiliGorevID,long beklemeSuresiMs,String beklemeNedeni,long sonIlerlemeZamani,
      String izinDurumu,String snapshotID,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeDurumuHazir",sorguID,basarili,genelDurum,etkin,
      yedeklemeDevamEdiyor,sonIslemDurumu,sonIslemID,bekleyenGorevSayisi,calisanGorevSayisi,
      tamamlananGorevSayisi,basarisizGorevSayisi,ilerlemeYuzdesi,islenenDosya,sonHataKodu,
      sonHataAciklamasi,bosDepolamaBayt,gerekliDepolamaBayt,parolaDurumu,anahtarDurumu,
      anahtarErisilebilir,anahtarDogrulanabilir,anahtarKurtarilabilir,anahtarKimligi,anahtarSurumu,
      kurtarmaPaketiDurumu,kurtarmaPaketiYolu,sonrakiYedeklemeZamani,sonBasariliYedeklemeZamani,
      sonDegisiklikZamani,sonGuncellemeZamani,durumSorgulamaZamani,veriGuncelligi,planlananYedeklemeZamani,
      gercekBaslamaZamani,zamanlamaSapmasiMs,zamanlamaGecikmeNedeni,androidArkaPlanZamanlamaDurumu,
      kacirilanYedekSayisi,sonDogrulamaZamani,sonDogrulamaSonucu,dogrulananYedekID,dogrulamaHataKodu,
      yenidenDenemeBekleyenGorevSayisi,geriYuklemeDurumu,sonKayitliDurum,canliDurum,sonCanliKontrolZamani,
      sonrakiIslem,takiliGorevVar,takiliGorevID,beklemeSuresiMs,beklemeNedeni,sonIlerlemeZamani,
      izinDurumu,snapshotID,hataKodu,mesaj);
  }
  private static void otomatikGecmisKayitlariniSirala(ArrayList<JSONObject> entries){
    TreeMap<Long,ArrayList<JSONObject>> sorted=new TreeMap<Long,ArrayList<JSONObject>>(Collections.reverseOrder());
    for(JSONObject item:entries){
      long timestamp=item.optLong("olusturulmaZamani",0L);
      ArrayList<JSONObject> sameTime=sorted.get(timestamp);
      if(sameTime==null){sameTime=new ArrayList<JSONObject>();sorted.put(timestamp,sameTime);}
      sameTime.add(item);
    }
    entries.clear();
    for(Map.Entry<Long,ArrayList<JSONObject>> group:sorted.entrySet())entries.addAll(group.getValue());
  }
  @SimpleFunction(description="Otomatik yedekleme geçmişini kronolojik sırayla sayfalı verir. Sayfa 1'den başlar; sayfa boyutu 1-100 aralığında sınırlandırılır.")
  public String OtomatikYedeklemeGecmisiGetir(int sayfa,int sayfaBoyutu){
    JSONObject out=new JSONObject();JSONArray rows=new JSONArray();
    try{
      int requestedPage=Math.max(1,sayfa);
      int pageSize=Math.max(1,Math.min(100,sayfaBoyutu));
      File catalog=otomatikTamamlananKatalogDosyasi(context);
      JSONArray all=catalog.isFile()?new JSONArray(dosyaOkuStatik(catalog,4L*1024L*1024L)):new JSONArray();
      ArrayList<JSONObject> entries=new ArrayList<JSONObject>();
      int successful=0,missing=0,failed=0,cancelled=0;
      HashSet<String> seenHistoryIds=new HashSet<String>();
      for(int i=0;i<all.length();i++){
        JSONObject item=new JSONObject(all.getJSONObject(i).toString());
        String path=item.optString("dosyaYolu",""),historyId=item.optString("islemID","");
        if(historyId.length()==0)historyId=item.optString("yedeklemeID","");
        if(historyId.length()==0)historyId="catalog-"+path+"-"+item.optLong("olusturulmaZamani",0L);
        if(!seenHistoryIds.add(historyId))continue;
        String existingBackupId=item.optString("yedeklemeID","");
        if(existingBackupId.length()==0)item.put("yedeklemeID",historyId);
        boolean exists=otomatikYedekDosyasiVar(context,path)&&otomatikYedekDosyaBoyutu(context,path)>0L;
        item.put("dosyaMevcut",exists);item.put("dosyaErisilebilir",exists);
        if(!exists){item.put("butunlukDurumu","Dosya bulunamadi");missing++;}
        item.put("durum","geri_donus".equals(item.optString("yedeklemeTuru",""))?"GeriDonusNoktasi":"Tamamlandi");
        entries.add(item);successful++;
      }
      File legacyLog=new File(context.getFilesDir(),"haydutlar_auto_backups/yedek_gecmisi.txt");
      if(legacyLog.isFile()&&legacyLog.length()<=1024L*1024L){
        String[] logLines=dosyaOkuStatik(legacyLog,1024L*1024L).split("\\n");
        for(int logIndex=0;logIndex<logLines.length;logIndex++){
          String line=logLines[logIndex];
          String[] cols=line.split("\\t",5);if(cols.length<2)continue;
          String status=cols[1].trim();
          if(!"BASARISIZ".equals(status)&&!"IPTAL".equals(status)&&!"CANCELLED".equals(status))continue;
          JSONObject item=new JSONObject();long timestamp=0L;
          try{timestamp=Long.parseLong(cols[0]);}catch(Exception ignored){}
          String legacyId="legacy-"+timestamp+"-"+logIndex+"-"+
            hexDizisi(MessageDigest.getInstance("SHA-256").digest(line.getBytes("UTF-8")));
          if(!seenHistoryIds.add(legacyId))continue;
          item.put("islemID",legacyId);
          item.put("yedeklemeID","");item.put("durum","BASARISIZ".equals(status)?"Basarisiz":"IptalEdildi");
          item.put("olusturulmaZamani",timestamp);item.put("dosyaAdi",cols.length>2?cols[2]:"");
          long size=-1L;try{if(cols.length>3)size=Long.parseLong(cols[3]);}catch(Exception ignored){}
          item.put("dosyaBoyutu",size);item.put("mesaj",cols.length>4?cols[4]:"");
          item.put("dosyaMevcut",false);item.put("butunlukDurumu","Uygulanamaz");
          entries.add(item);if("BASARISIZ".equals(status))failed++;else cancelled++;
        }
      }
      otomatikGecmisKayitlariniSirala(entries);
      int total=entries.size();
      int totalPages=Math.max(1,(total+pageSize-1)/pageSize);
      int currentPage=Math.min(requestedPage,totalPages);
      long startLong=(long)(currentPage-1)*pageSize;
      int start=(int)Math.min((long)total,startLong);
      int end=(int)Math.min((long)total,startLong+pageSize);
      for(int i=start;i<end;i++)rows.put(entries.get(i));
      out.put("basarili",true);out.put("toplamKayitSayisi",total);
      out.put("basariliKayitSayisi",successful-missing);out.put("eksikDosyaSayisi",missing);
      out.put("basarisizKayitSayisi",failed);out.put("iptalEdilenKayitSayisi",cancelled);
      out.put("gecmisVerisi",rows);out.put("mevcutSayfa",currentPage);
      out.put("toplamSayfa",totalPages);out.put("sayfaBoyutu",pageSize);
      out.put("baslangicIndeksi",total==0?0:start+1);out.put("bitisIndeksi",end);
      out.put("oncekiSayfaVar",currentPage>1);out.put("sonrakiSayfaVar",currentPage<totalPages);
      out.put("oncekiSayfa",currentPage>1?currentPage-1:0);
      out.put("sonrakiSayfa",currentPage<totalPages?currentPage+1:0);
      out.put("kaynak","tamamlanan_yedek_katalogu+islem_gunlugu");
      out.put("mesaj","Gecmis kayitlari istenen sayfaya gore kronolojik siralandi");
      out.put("hataKodu","");
    }catch(Exception e){
      try{out.put("basarili",false);out.put("toplamKayitSayisi",-1);out.put("gecmisVerisi",new JSONArray());
        out.put("mesaj","Yedekleme gecmisi okunamadi");out.put("hataKodu","BACKUP_HISTORY_READ_FAILED");}catch(Exception ignored){}
    }
    return out.toString();
  }
    private String dosyaOkuSinirli(File f,long max)throws Exception{return dosyaOkuStatik(f,max);}
    @SimpleFunction(description="20 numaralı TXT parola doğrulama bloğunun aynı dosya için oluşturduğu, süresi dolmamış doğrulama bağlamını kullanarak içeriği verir. Doğrudan parola kabul edip doğrulama adımını atlamaz.")
  public String OtomatikYedeklemeTXTiceriginiGetir(String dosyaYolu,String parola){
    try{
      // Güvenlik: Bu blok kendi başına parola doğrulamaz. Önce 20 numaralı blok
      // aynı dosya için başarılı olmalı; yol, dosya parmak izi ve süre yeniden denetlenir.
      return firebaseMetniniNormalizeEt(txtDogrulamaBaglamindanIcerikGetir(context,dosyaYolu,parola));
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Otomatik TXT yedegini dosya, format, sifre ve butunluk acisindan dogrular. Ayrintili sonuc OtomatikYedeklemeTXTParolaDogrulamaSonucu olayiyla bildirilir.")
  public boolean OtomatikYedeklemeTXTParolaylaDogrula(String dosyaYolu,String parola){
    String resultId=UUID.randomUUID().toString(),errorCode="",status="Basarisiz",message="";
    long checkedAt=System.currentTimeMillis();boolean ok=false;String fileName=otomatikYedekDosyaAdi(context,dosyaYolu);
    try{
      if(dosyaYolu==null||dosyaYolu.trim().length()==0)throw new IOException("DOSYA_YOLU_BOS");
      if(parola==null||parola.length()==0)throw new SecurityException("PAROLA_BOS");
      String fingerprintBefore=txtYedekDosyaParmakizi(context,dosyaYolu);
      File staged=File.createTempFile("haydut_txt_verify_"," .tmp".trim(),context.getCacheDir());
      try{
        txtYedekDosyasiniAkislaCoz(context,dosyaYolu,parola,staged,"");
        BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(staged),"UTF-8"));
        String firstLine="";
        try{
          String line;
          while((line=reader.readLine())!=null){
            if(line.trim().length()>0){firstLine=line.trim();break;}
          }
        }finally{reader.close();}
        if(!"HAYDUTLAR-TEXT-1".equals(firstLine)&&!firstLine.startsWith("{")&&!firstLine.startsWith("["))
          throw new IOException("UNSUPPORTED_BACKUP_SCHEMA");
        String fingerprintAfter=txtYedekDosyaParmakizi(context,dosyaYolu);
        if(!MessageDigest.isEqual(fingerprintBefore.getBytes("US-ASCII"),fingerprintAfter.getBytes("US-ASCII")))
          throw new SecurityException("FILE_CHANGED_DURING_VALIDATION");
        txtDogrulamaBaglaminiKaydet(context,dosyaYolu,parola,resultId,fingerprintAfter);
        ok=true;status="Dogrulandi";message="TXT v2 parola dogrulayicisi, AES-GCM veri butunlugu ve GZIP dogrulandi; eski TXT v1 dosyalari geriye donuk okunur ancak parola/veri ayrimi yapamaz.";
      }finally{if(staged.exists())staged.delete();}
    }catch(Exception e){
      errorCode=txtYedekDogrulamaHataKodu(e);
      status="Dogrulanamadi";message=txtYedekDogrulamaMesaji(errorCode);
      context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .remove("validatedTxtPathHash").remove("validatedTxtFingerprint").remove("validatedTxtPasswordBlob")
        .remove("validatedTxtPreviewId").remove("validatedTxtExpiresAt").commit();
    }
    OtomatikYedeklemeTXTParolaDogrulamaSonucu(ok,fileName,errorCode,status,resultId,checkedAt,message);
    return ok;
  }
  private static String txtYedekDogrulamaHataKodu(Exception e){

    Throwable t=e;
    while(t!=null){
      String msg=t.getMessage()==null?"":t.getMessage().toUpperCase(Locale.ROOT);
      if(msg.contains("TXT_PASSWORD_VERIFICATION_FAILED"))return "PAROLA_DOGRULANAMADI";
      if(msg.contains("TXT_DATA_INTEGRITY_FAILED"))return "DOSYA_BUTUNLUK_HATASI";
      if(msg.contains("TXT_GZIP_INTEGRITY_FAILED"))return "SIKISTIRILMIS_VERI_BOZUK";
      if(t instanceof java.io.FileNotFoundException)return "DOSYA_BULUNAMADI";
      if(t instanceof SecurityException)return "ERISIM_ENGELLENDI";
      if(t instanceof javax.crypto.AEADBadTagException||t instanceof javax.crypto.BadPaddingException)
        return "PAROLA_VEYA_BUTUNLUK_HATASI";
      if(t instanceof java.util.zip.ZipException)return "SIKISTIRILMIS_VERI_BOZUK";
      if(t instanceof EOFException)return "DOSYA_EKSIK_VEYA_KESILMIS";
      t=t.getCause();
    }
    String m=e.getMessage()==null?"":e.getMessage().toUpperCase(Locale.ROOT);
    if(m.contains("PAROLA_BOS"))return "PAROLA_BOS";
    if(m.contains("DOSYA_YOLU_BOS"))return "DOSYA_YOLU_BOS";
    if(m.contains("DESTEKLENMEYEN")||m.contains("UNSUPPORTED")||m.contains("UYUMSUZ")||m.contains("FORMAT")||m.contains("SCHEMA"))return "FORMAT_DESTEKLENMIYOR";
    if(m.contains("SIKISTIRILMIS_VERI_BOZUK")||m.contains("GZIP")||m.contains("ZIP")||m.contains("SIKISTIR"))return "SIKISTIRILMIS_VERI_BOZUK";
    if(m.contains("DOSYA_YOK")||m.contains("FILE_NOT_FOUND"))return "DOSYA_BULUNAMADI";
    if(m.contains("IZIN")||m.contains("ERISIM")||m.contains("PERMISSION")||m.contains("READ_TEMP_DIR_FAILED"))return "ERISIM_ENGELLENDI";
    if(m.contains("BOYUT_LIMIT")||m.contains("SIZE_LIMIT"))return "BOYUT_SINIRI_ASILDI";
    if(m.contains("CORRUPT")||m.contains("TRUNCATED")||m.contains("SALT/IV")||m.contains("EKSİK TXT")||
        m.contains("BASE64")||m.contains("DOSYA_ICERIGI_BOS")||m.contains("EMPTY_BACKUP_CONTENT"))return "DOSYA_BOZUK";
    return "DOSYA_DOGRULANAMADI";

  }
  private static String txtYedekDogrulamaMesaji(String code){

    if("DOSYA_BULUNAMADI".equals(code))return "TXT yedek dosyasi bulunamadi.";
    if("ERISIM_ENGELLENDI".equals(code))return "Dosyayi okumak icin depolama veya SAF erisimi yok.";
    if("FORMAT_DESTEKLENMIYOR".equals(code))return "TXT yedek surumu, baslik veya veri semasi desteklenmiyor.";
    if("BOYUT_SINIRI_ASILDI".equals(code))return "Dosya, acik veri veya gecici alan boyut sinirini asti.";
    if("DOSYA_BOZUK".equals(code)||"DOSYA_EKSIK_VEYA_KESILMIS".equals(code))return "TXT dosyasi eksik, kesilmis, gecersiz baslikli veya bozuk.";
    if("SIKISTIRILMIS_VERI_BOZUK".equals(code))return "Parola kontrolu gecti ancak sifre cozumu sonrasi GZIP butunlugu bozuk.";
    if("PAROLA_DOGRULANAMADI".equals(code))return "Parola dogrulayicisi eslesmedi. Girilen parola yanlis olabilir; VERIFY ustbilgisinin degistirilmis olmasi da ayni sonucu dogurabilir.";
    if("DOSYA_BUTUNLUK_HATASI".equals(code))return "Parola dogrulayicisi eslesti ancak AES-GCM veri butunlugu kontrolu basarisiz; sifreli icerik degistirilmis veya bozulmus.";
    if("PAROLA_VEYA_BUTUNLUK_HATASI".equals(code))return "Eski TXT v1 dosyasinda parola dogrulayicisi bulunmadigindan AES-GCM hatasi yanlis parola ile veri bozulmasini ayiramiyor.";
    if("PAROLA_BOS".equals(code))return "Parola bos birakilamaz.";
    if("DOSYA_YOLU_BOS".equals(code))return "TXT dosya yolu veya URI bos.";
    return "TXT dosyasi dogrulanamadi.";

  }
  private static int otomatikYedeklemeKayitSayisiniGetir(String raw){
    try{
      JSONObject root=otomatikJsonNesnesiniCoz(raw);String[][] aliases={
        {"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
        {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
      int total=0;
      for(String[] names:aliases)for(String name:names)if(root.has(name)){
        Object value=root.get(name);
        if(value instanceof JSONArray)total+=((JSONArray)value).length();
        else if(value instanceof JSONObject)total+=((JSONObject)value).length();
        else if(value!=JSONObject.NULL)total++;
        break;
      }
      return total;
    }catch(Exception e){return 0;}
  }

  private static final String OTO_OKUMA_DIZINI="haydutlar_auto_read";
  private static final long OTO_OKUMA_MAKS_SURE_MS=24L*60L*60L*1000L;

  private static File otomatikOkumaDizini(Context c)throws IOException{
    File dir=new File(c.getFilesDir(),OTO_OKUMA_DIZINI);
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("OKUMA_DEPOLAMA_OLUSTURULAMADI");
    return dir;
  }
  private static String otomatikOkumaDosyaKimligi(String id)throws IOException{
    try{return UUID.fromString(id).toString();}catch(Exception e){throw new IOException("GECERSIZ_ISLEM_KIMLIGI");}
  }
  private static File otomatikOkumaDurumDosyasi(Context c,String id)throws Exception{
    return new File(otomatikOkumaDizini(c),otomatikOkumaDosyaKimligi(id)+".json");
  }
  private static File otomatikOkumaIcerikDosyasi(Context c,String id)throws Exception{
    return new File(otomatikOkumaDizini(c),otomatikOkumaDosyaKimligi(id)+".payload");
  }
  private static JSONObject otomatikOkumaDurumunuOku(Context c,String id)throws Exception{
    File f=otomatikOkumaDurumDosyasi(c,id);
    if(!f.isFile()||f.length()>65536L)throw new IOException("OKUMA_ISLEM_KAYDI_BULUNAMADI");
    JSONObject state=new JSONObject(dosyaOkuStatik(f,65536L));
    if(!id.equals(state.optString("islemID","")))throw new SecurityException("OKUMA_ISLEM_KIMLIGI_ESLESMIYOR");
    return state;
  }
  private static void otomatikOkumaDurumunuYaz(Context c,JSONObject state)throws Exception{
    String id=otomatikOkumaDosyaKimligi(state.optString("islemID",""));
    File target=otomatikOkumaDurumDosyasi(c,id);
    byte[] bytes=state.toString().getBytes("UTF-8");
    android.util.AtomicFile atomic=new android.util.AtomicFile(target);FileOutputStream out=null;
    try{out=atomic.startWrite();out.write(bytes);out.flush();out.getFD().sync();atomic.finishWrite(out);out=null;}
    catch(Exception e){if(out!=null)atomic.failWrite(out);throw e;}
    finally{Arrays.fill(bytes,(byte)0);}
  }
  private static JSONObject otomatikYedekKategoriOzetiGetir(String content)throws Exception{
    JSONObject root=otomatikJsonNesnesiniCoz(content);
    String[] names={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
    String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
      {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
    JSONArray categories=new JSONArray();int total=0;
    for(int i=0;i<names.length;i++){
      Object value=null;String used="";
      for(String alias:aliases[i])if(root.has(alias)){used=alias;value=root.get(alias);break;}
      int count=0;
      if(value instanceof JSONArray)count=((JSONArray)value).length();
      else if(value instanceof JSONObject)count=((JSONObject)value).length();
      else if(value!=null&&value!=JSONObject.NULL)count=1;
      total+=count;
      JSONObject row=new JSONObject();row.put("kategori",names[i]);row.put("kaynakAlani",used);
      row.put("kayitSayisi",count);row.put("durum",used.length()==0?"Yok":"Dogrulandi");categories.put(row);
    }
    JSONObject result=new JSONObject();result.put("toplamKayitSayisi",total);result.put("kategoriOzeti",categories);
    result.put("formatSurumu",root.optInt("schemaVersion",root.optInt("formatSurumu",1)));
    return result;
  }
  private boolean otomatikOkumaIptaliIsteniyor(String id){
    java.util.concurrent.atomic.AtomicBoolean flag=otomatikYedekOkumaIptalleri.get(id);
    return flag!=null&&flag.get();
  }
  private void otomatikOkumaIlerlemesiniGonder(final String id,final String type,final int progress,
      final long readBytes,final long totalBytes,final String status){
    final int p=Math.max(0,Math.min(99,progress));
    try{
      JSONObject state=otomatikOkumaDurumunuOku(context,id);
      int old=state.optInt("ilerlemeYuzdesi",0);
      long now=System.currentTimeMillis();
      if(p<old||p-old<2&&now-state.optLong("sonIlerlemeOlayi",0L)<350L)return;
      state.put("ilerlemeYuzdesi",p);state.put("okunanBayt",Math.max(0L,readBytes));
      state.put("toplamBayt",Math.max(0L,totalBytes));state.put("kontrolNoktasi",status);
      state.put("sonIlerlemeOlayi",now);state.put("guncellemeZamani",now);
      otomatikOkumaDurumunuYaz(context,state);
    }catch(Exception ignored){}
    form.runOnUiThread(new Runnable(){public void run(){
      OtomatikYedeklemeOkumaIlerlemesi(id,type,p,Math.max(0L,readBytes),Math.max(0L,totalBytes),status);
    }});
  }
  private void otomatikOkumaSonucOlayiniGonder(final JSONObject state){
    final String type=state.optString("okumaTuru","");
    final String id=state.optString("islemID","");
    form.runOnUiThread(new Runnable(){public void run(){
      synchronized(otomatikYedekOkumaIptalleri){
        try{
          JSONObject latest=otomatikOkumaDurumunuOku(context,id);
          if(latest.optBoolean("sonucOlayiGonderildi",false))return;
          String status=latest.optString("durum","");
          if(!"Tamamlandi".equals(status)&&!"Basarisiz".equals(status)&&!"IptalEdildi".equals(status))return;
          boolean ok="Tamamlandi".equals(status);
          String name=otomatikYedekDosyaAdi(context,latest.optString("kaynakYolu",""));
          String error=latest.optString("hataKodu","");
          String message=latest.optString("mesaj","");
          int total=latest.optInt("toplamKayitSayisi",0),progress=latest.optInt("ilerlemeYuzdesi",0);
          String summary=latest.optString("kategoriOzeti","{}");
          long size=latest.optLong("acilanVeriBoyutu",0L);
          String backupId=latest.optString("yedeklemeID","");
          int version=latest.optInt("formatSurumu",0);
          String algorithm=latest.optString("sikistirmaAlgoritmasi","");
          boolean delivered=false;
          if("TXT".equals(type)){
            delivered=EventDispatcher.dispatchEvent(HaydutlarChat.this,"OtomatikYedeklemeTXTicerigiHazir",
              ok,id,name,total,total,summary,progress,ok,error,message);
          }else if("GENEL".equals(type)){
            delivered=EventDispatcher.dispatchEvent(HaydutlarChat.this,"OtomatikYedeklemeIcerigiHazir",
              ok,id,backupId,name,version,total,total,summary,progress,ok,
              ok?"Dogrulandi":"Dogrulanamadi",error,message);
          }else if("SIKISTIRMA_AC".equals(type)){
            delivered=EventDispatcher.dispatchEvent(HaydutlarChat.this,"OtomatikYedekVerisiAcSonucu",
              ok,id,backupId,algorithm,size,total,progress,ok,
              ok?"Dogrulandi":"Dogrulanamadi",error,message);
          }
          if(delivered){
            latest.put("sonucOlayiGonderildi",true);
            latest.put("sonucOlayiGonderilmeZamani",System.currentTimeMillis());
            otomatikOkumaDurumunuYaz(context,latest);
          }
        }catch(Exception e){
          android.util.Log.w("HaydutlarChat","Arka plan yedek okuma terminal olayi teslim edilemedi: "+e.getClass().getSimpleName());
        }
      }
    }});
  }
  private void otomatikOkumaBekleyenSonuclariniGonder(){
    try{
      File dir=otomatikOkumaDizini(context);File[] files=dir.listFiles();if(files==null)return;
      for(File file:files){
        if(!file.isFile()||!file.getName().endsWith(".json")||file.length()>65536L)continue;
        try{
          JSONObject state=new JSONObject(dosyaOkuStatik(file,65536L));
          String status=state.optString("durum","");
          if(!state.optBoolean("sonucOlayiGonderildi",false)&&
              ("Tamamlandi".equals(status)||"Basarisiz".equals(status)||"IptalEdildi".equals(status)))
            otomatikOkumaSonucOlayiniGonder(state);
        }catch(Exception ignored){}
      }
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Bekleyen okuma sonuc olaylari taranamadi",e);}
  }
  private String otomatikOkumaIslemiBaslat(final String path,final String type){
    if(path==null||path.trim().length()==0)return "";
    final String id=UUID.randomUUID().toString();
    try{
      JSONObject state=new JSONObject();state.put("format","HAYDUTLAR-OKUMA-1");
      state.put("islemID",id);state.put("okumaTuru",type);state.put("kaynakYolu",path.trim());
      state.put("durum","Bekliyor");state.put("ilerlemeYuzdesi",0);
      state.put("baslamaZamani",System.currentTimeMillis());state.put("guncellemeZamani",System.currentTimeMillis());
      state.put("kontrolNoktasi","KuyrugaAlindi");state.put("hataKodu","");state.put("mesaj","");
      otomatikOkumaDurumunuYaz(context,state);
      final java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean(false);
      otomatikYedekOkumaIptalleri.put(id,cancel);
      otomatikYedekOkumaExecutor.execute(new Runnable(){public void run(){otomatikOkumaIsleminiCalistir(id,cancel);}});
      return id;
    }catch(Exception e){
      android.util.Log.e("HaydutlarChat","Otomatik yedek okuma gorevi kuyruga eklenemedi: "+e.getClass().getSimpleName());
      return "";
    }
  }
  private void otomatikOkumaIsleminiCalistir(String id,java.util.concurrent.atomic.AtomicBoolean cancel){
    JSONObject state=null;String plain="";String tempOutput="";
    try{
      state=otomatikOkumaDurumunuOku(context,id);
      String type=state.optString("okumaTuru",""),source=state.optString("kaynakYolu","");
      long totalBytes=otomatikYedekDosyaBoyutu(context,source);
      state.put("durum","Calisiyor");state.put("hataKodu","");state.put("mesaj","");
      state.put("baslamaZamani",state.optLong("baslamaZamani",System.currentTimeMillis()));
      state.put("kontrolNoktasi","KaynakKontrolu");otomatikOkumaDurumunuYaz(context,state);
      otomatikOkumaIlerlemesiniGonder(id,type,5,0L,totalBytes,"KaynakKontrolu");
      if(cancel.get())throw new IOException("OPERATION_CANCELLED");
      if("TXT".equals(type)){
        // 20 numarali blokta dogrulanmis ayni dosya ve 15 dakikalik baglam zorunludur.
        String password=txtDogrulamaBaglamindanParolaGetir(context,source,null);
        File staged=File.createTempFile("haydut_txt_read_"," .tmp".trim(),context.getCacheDir());
        try{
          txtYedekDosyasiniAkislaCoz(context,source,password,staged,id);
          plain=dosyaOkuStatik(staged,TXT_YEDEK_MAKS_ACIK_BAYT);
          // Re-check the same URI/path fingerprint after streaming to prevent a source swap.
          txtDogrulamaBaglamindanParolaGetir(context,source,password);
        }finally{if(staged.exists())staged.delete();}
      }else if("GENEL".equals(type)){
        if(hca2DosyaMagicMi(source,HCA2_LOCK_MAGIC)||hca2DosyaMagicMi(source,HCA3_LOCK_MAGIC)||
            hca2DosyaMagicMi(source,HCA4_LOCK_MAGIC))
          throw new IOException("PASSWORD_UNLOCK_REQUIRED");
        if(hca2DosyaMagicMi(source,OTO_COMPRESSED_FILE_MAGIC)){
          String opened=otoSikistirmaDosyasiniAc(source,id);
          JSONObject meta=new JSONObject(opened);
          if(!meta.optBoolean("basarili",false))throw new IOException("DECOMPRESSION_FILE_FAILED");
          tempOutput=meta.optString("dosyaYolu","");
          if(tempOutput.length()==0)throw new IOException("DECOMPRESSION_OUTPUT_MISSING");
          plain=dosyaOkuStatik(new File(tempOutput),TXT_YEDEK_MAKS_ACIK_BAYT);
        }else{
          plain=OtomatikYedeklemeIceriginiGetir(source);
          if(plain==null||plain.length()==0)throw new IOException("BACKUP_FORMAT_UNSUPPORTED_OR_INVALID");
        }
      }else if("SIKISTIRMA_AC".equals(type)){
        String opened=otoSikistirmaDosyasiniAc(source,id);
        JSONObject meta=new JSONObject(opened);
        if(!meta.optBoolean("basarili",false))throw new IOException("DECOMPRESSION_FILE_FAILED");
        tempOutput=meta.optString("dosyaYolu","");
        if(tempOutput.length()==0)throw new IOException("DECOMPRESSION_OUTPUT_MISSING");
        plain=dosyaOkuStatik(new File(tempOutput),TXT_YEDEK_MAKS_ACIK_BAYT);
        state.put("sikistirmaAlgoritmasi",meta.optString("sikistirmaAlgoritmasi","CHUNKED"));
        state.put("acilanVeriBoyutu",meta.optLong("acilanVeriBoyutu",plain.getBytes("UTF-8").length));
        state.put("yedeklemeID",meta.optString("yedeklemeID",""));
      }else throw new IOException("UNKNOWN_READ_TYPE");
      if(cancel.get())throw new IOException("OPERATION_CANCELLED");
      if(plain==null||plain.length()==0)throw new IOException("EMPTY_BACKUP_CONTENT");
      state.put("kontrolNoktasi","KaynakOkundu");state.put("guncellemeZamani",System.currentTimeMillis());
      otomatikOkumaDurumunuYaz(context,state);
      long parsedBytes=plain.getBytes("UTF-8").length;
      otomatikOkumaIlerlemesiniGonder(id,type,70,parsedBytes,parsedBytes,"VeriOkundu");
      JSONObject summary=otomatikYedekKategoriOzetiGetir(plain);
      JSONObject root=otomatikJsonNesnesiniCoz(plain);
      if(root.length()==0)throw new IOException("EMPTY_BACKUP_SCHEMA");
      String payload=txtYerelSifrele(context,plain);
      File payloadFile=otomatikOkumaIcerikDosyasi(context,id);
      byte[] payloadBytes=payload.getBytes("UTF-8");
      try{dosyayiAtomikYaz(payloadFile,payloadBytes);}finally{Arrays.fill(payloadBytes,(byte)0);}
      state.put("toplamKayitSayisi",summary.optInt("toplamKayitSayisi",0));
      state.put("kategoriOzeti",summary.optJSONObject("kategoriOzeti").toString());
      state.put("formatSurumu",summary.optInt("formatSurumu",1));
      if(state.optString("yedeklemeID","").length()==0)
        state.put("yedeklemeID",otomatikTamamlananYedekKimliginiYoldanGetir(context,source));
      state.put("acilanVeriBoyutu",plain.getBytes("UTF-8").length);
      state.put("payloadDosyasi",payloadFile.getName());
      state.put("payloadSha256",sha256Hex(plain.getBytes("UTF-8")));
      state.put("ilerlemeYuzdesi",100);state.put("durum","Tamamlandi");
      state.put("butunlukDurumu","Dogrulandi");state.put("kontrolNoktasi","SonucKaliciKaydedildi");
      state.put("bitisZamani",System.currentTimeMillis());state.put("guncellemeZamani",System.currentTimeMillis());
      state.put("hataKodu","");state.put("mesaj","Yedek okundu, altı veri kategorisi incelendi ve sonuç şifreli özel alana kaydedildi.");
      otomatikOkumaDurumunuYaz(context,state);
      otomatikOkumaIlerlemesiniGonder(id,type,100,plain.getBytes("UTF-8").length,plain.getBytes("UTF-8").length,"Tamamlandi");
    }catch(Exception e){
      String error=e.getMessage()==null?"BACKUP_READ_FAILED":e.getMessage();
      boolean cancelled=cancel.get()||"OPERATION_CANCELLED".equals(error);
      try{
        if(state==null)state=otomatikOkumaDurumunuOku(context,id);
        state.put("durum",cancelled?"IptalEdildi":"Basarisiz");
        state.put("hataKodu",cancelled?"OPERATION_CANCELLED":error);
        state.put("mesaj",cancelled?"Okuma kullanici istegiyle guvenli sekilde durduruldu.":"Yedek okuma veya dogrulama tamamlanamadi.");
        state.put("kontrolNoktasi","GuvenliDurdurma");
        state.put("bitisZamani",System.currentTimeMillis());state.put("guncellemeZamani",System.currentTimeMillis());
        otomatikOkumaDurumunuYaz(context,state);
      }catch(Exception saveError){android.util.Log.e("HaydutlarChat","Okuma hata durumu kalici kaydedilemedi: "+saveError.getClass().getSimpleName());}
      android.util.Log.w("HaydutlarChat","Otomatik yedek okuma basarisiz: "+error);
    }finally{
      otomatikYedekOkumaIptalleri.remove(id);
      if(plain!=null)plain="";
      if(tempOutput.length()>0&&!tempOutput.equals(otomatikOkumaDurumDosyasiYolu(context,id)))
        otomatikGeciciCozumDosyasiniTemizle(tempOutput);
      try{state=otomatikOkumaDurumunuOku(context,id);otomatikOkumaSonucOlayiniGonder(state);}catch(Exception ignored){}
    }
  }
  private static String otomatikTamamlananYedekKimliginiYoldanGetir(Context c,String path){
    try{
      File catalog=otomatikTamamlananKatalogDosyasi(c);if(!catalog.isFile())return "";
      JSONArray records=new JSONArray(dosyaOkuStatik(catalog,4L*1024L*1024L));
      for(int i=0;i<records.length();i++){
        JSONObject row=records.getJSONObject(i);
        if(otomatikYedekYollariAyni(path,row.optString("dosyaYolu","")))return row.optString("yedeklemeID","");
      }
    }catch(Exception ignored){}
    return "";
  }
  private static String otomatikOkumaDurumDosyasiYolu(Context c,String id){
    try{return otomatikOkumaDurumDosyasi(c,id).getCanonicalPath();}catch(Exception e){return "";}
  }
  private static void otomatikGeciciCozumDosyasiniTemizle(String path){
    try{File f=new File(path);String root=f.getCanonicalPath();
      if(f.isFile()&&root.contains(File.separator+"cache"+File.separator)&&
          (f.getName().startsWith("hcz_restore_")||f.getName().startsWith("hdcmp_")))f.delete();
    }catch(Exception ignored){}
  }
  private void otomatikOkumaKesilenleriniIsaretle(Context c){
    try{
      File dir=otomatikOkumaDizini(c);File[] items=dir.listFiles();if(items==null){return;}
      long now=System.currentTimeMillis();
      for(File file:items)if(file.isFile()&&file.getName().endsWith(".json")&&file.length()<=65536L){
        try{
          JSONObject state=new JSONObject(dosyaOkuStatik(file,65536L));
          String status=state.optString("durum","");
          if("Calisiyor".equals(status)||"Bekliyor".equals(status)){
            state.put("durum","Kesildi");state.put("hataKodu","PROCESS_INTERRUPTED");
            state.put("mesaj","Okuma islemi uygulama kapanmasi nedeniyle kesildi; yalnizca son kalici kontrol noktasindan guvenli yeniden baslatma yapilabilir.");
            state.put("guncellemeZamani",now);otomatikOkumaDurumunuYaz(c,state);
          }
          if(now-state.optLong("guncellemeZamani",now)>OTO_OKUMA_MAKS_SURE_MS){
            String expiredId=state.optString("islemID","");
            File payload=otomatikOkumaIcerikDosyasi(c,expiredId);
            if(payload.isFile())payload.delete();
            otomatikOkumaCheckpointTemizle(c,expiredId);file.delete();
          }
        }catch(Exception ignored){}
      }
    }catch(Exception ignored){}
  }
  private void otomatikOkumaIcerikDosyasiTemizle(String id){
    try{File f=otomatikOkumaIcerikDosyasi(context,id);if(f.isFile())f.delete();}catch(Exception ignored){}
  }
  @SimpleFunction(description="20. blokta ayni TXT dosyasi icin parola dogrulamasi zorunludur. Dosya GCM ve GZIP akisiyla uygulama-ozel gecici alana acilir; altı kategori arka planda incelenir, ilerleme ve terminal sonuc olayla bildirilir.")
  public String OtomatikYedeklemeTXTiceriginiArkaPlandaGetir(String dosyaYolu){return otomatikOkumaIslemiBaslat(dosyaYolu,"TXT");}
  @SimpleFunction(description="Desteklenen genel otomatik yedek formatlarini arka planda okur, dosya surumu ve butunlugunu denetler, altı kategoriyi salt okunur ozetler. Parola korumali HCA paketleri once 32. blokla acilmalidir.")
  public String OtomatikYedeklemeIceriginiArkaPlandaGetir(String dosyaYolu){return otomatikOkumaIslemiBaslat(dosyaYolu,"GENEL");}
  @SimpleFunction(description="GZIP/Zstandard tabanli sikistirilmis yedegi arka planda acar; acilan veri dogrulanmis uygulama-ozel alanda tutulur.")
  public String OtomatikYedekVerisiniAcArkaPlandaGetir(String dosyaYolu){return otomatikOkumaIslemiBaslat(dosyaYolu,"SIKISTIRMA_AC");}
  @SimpleFunction(description="Tamamlanan arka plan okuma isleminin sifreli ozel alanda saklanan veri icerigini islem kimligiyle getirir. Yalnizca basarili ve suresi dolmamis sonuc okunur.")
  public String OtomatikYedeklemeOkumaIceriginiGetir(String islemID){
    try{
      JSONObject state=otomatikOkumaDurumunuOku(context,islemID);
      if(!"Tamamlandi".equals(state.optString("durum","")))return "";
      File payload=otomatikOkumaIcerikDosyasi(context,islemID);
      if(!payload.isFile()||payload.length()>100L*1024L*1024L)return "";
      String encrypted=dosyaOkuStatik(payload,100L*1024L*1024L);
      String plain=txtYerelCoz(context,encrypted);
      String expected=state.optString("payloadSha256","");
      if(expected.length()>0&&!expected.equals(sha256Hex(plain.getBytes("UTF-8"))))return "";
      return plain;
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Calisan arka plan yedek okuma islemini guvenli kontrol noktasinda durdurur. Tamamlanmis dosya veya kaynak yedek degistirilmez.")
  public boolean OtomatikYedeklemeOkumaIsleminiDurdur(String islemID){
    try{
      java.util.concurrent.atomic.AtomicBoolean flag=otomatikYedekOkumaIptalleri.get(otomatikOkumaDosyaKimligi(islemID));
      if(flag==null)return false;flag.set(true);return true;
    }catch(Exception e){return false;}
  }
  @SimpleFunction(description="Uygulama kapanmasi veya guvenli iptal nedeniyle kesilen okuma islemini ayni kimlikle yeniden baslatir. Dogrulanmamis gecici parcayi devam ettirmez; kaynagi yeniden dogrulayarak guvenli sekilde isler.")
  public boolean OtomatikYedeklemeOkumasiniSurdur(String islemID){
    try{
      JSONObject state=otomatikOkumaDurumunuOku(context,islemID);
      String status=state.optString("durum","");
      if(!"Kesildi".equals(status)&&!"IptalEdildi".equals(status)&&!"Basarisiz".equals(status))return false;
      if("Tamamlandi".equals(status))return false;
      File payload=otomatikOkumaIcerikDosyasi(context,islemID);if(payload.isFile())payload.delete();
      state.put("yenidenBaslatmaOncekiIlerlemeYuzdesi",state.optInt("ilerlemeYuzdesi",0));
      state.put("yenidenBaslatmaOncekiKontrolNoktasi",state.optString("kontrolNoktasi","Bilinmiyor"));
      state.put("durum","Bekliyor");state.put("ilerlemeYuzdesi",0);state.put("hataKodu","");
      state.put("kontrolNoktasi","KaynakYenidenDogrulanacak");
      state.put("sonucOlayiGonderildi",false);
      state.put("mesaj","Ayni islem kimligiyle kaynak ve sifreleme baglami yeniden dogrulanarak guvenli yeniden baslatma yapildi.");
      state.put("guncellemeZamani",System.currentTimeMillis());otomatikOkumaDurumunuYaz(context,state);
      final String id=state.getString("islemID");final java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean(false);
      otomatikYedekOkumaIptalleri.put(id,cancel);
      otomatikYedekOkumaExecutor.execute(new Runnable(){public void run(){otomatikOkumaIsleminiCalistir(id,cancel);}});
      return true;
    }catch(Exception e){return false;}
  }

  @SimpleEvent(description="20. bloktaki TXT parola dogrulamasinin ayrintili sonucunu verir. AES-GCM kimlik dogrulama hatasinda yanlis parola ile degistirilmis sifreli icerik kriptografik olarak ayirt edilemez; bu durum ortak hata koduyla bildirilir.")
  public void OtomatikYedeklemeTXTParolaDogrulamaSonucu(boolean basarili,String dosyaAdi,String hataKodu,
      String durum,String dogrulamaID,long dogrulamaZamani,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeTXTParolaDogrulamaSonucu",basarili,dosyaAdi,hataKodu,durum,dogrulamaID,dogrulamaZamani,mesaj);
  }
  @SimpleEvent(description="Arka plan okuma islemlerinin yuzde ilerlemesini ve son kalici kontrol noktasini bildirir; icerik veya parola tasimaz.")
  public void OtomatikYedeklemeOkumaIlerlemesi(String islemID,String okumaTuru,int ilerlemeYuzdesi,
      long okunanBayt,long toplamBayt,String kontrolNoktasi){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeOkumaIlerlemesi",islemID,okumaTuru,ilerlemeYuzdesi,okunanBayt,toplamBayt,kontrolNoktasi);
  }
  @SimpleEvent(description="21. bloktaki arka plan TXT okumasinin ozetini verir. Tam veri yalnizca OtomatikYedeklemeOkumaIceriginiGetir bloguyla alinir.")
  public void OtomatikYedeklemeTXTicerigiHazir(boolean basarili,String islemID,String dosyaAdi,
      int toplamKayitSayisi,int okunanKayitSayisi,String kategoriOzeti,int ilerlemeYuzdesi,
      boolean tamamlandi,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeTXTicerigiHazir",basarili,islemID,dosyaAdi,
      toplamKayitSayisi,okunanKayitSayisi,kategoriOzeti,ilerlemeYuzdesi,tamamlandi,hataKodu,mesaj);
  }
  @SimpleEvent(description="22. bloktaki genel yedek okumasinin metadata, surum, altı kategori ve ilerleme ozetini verir. Icerik ayri guvenli bloktan alinir.")
  public void OtomatikYedeklemeIcerigiHazir(boolean basarili,String islemID,String yedeklemeID,String dosyaAdi,
      int formatSurumu,int toplamKayitSayisi,int okunanKayitSayisi,String kategoriOzeti,
      int ilerlemeYuzdesi,boolean tamamlandi,String butunlukDurumu,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeIcerigiHazir",basarili,islemID,yedeklemeID,dosyaAdi,
      formatSurumu,toplamKayitSayisi,okunanKayitSayisi,kategoriOzeti,ilerlemeYuzdesi,tamamlandi,butunlukDurumu,hataKodu,mesaj);
  }
  @SimpleEvent(description="24. bloktaki GZIP/Zstandard acma isleminin boyut, kayit, algoritma, ilerleme ve butunluk sonucunu bildirir.")
  public void OtomatikYedekVerisiAcSonucu(boolean basarili,String islemID,String yedeklemeID,String sikistirmaAlgoritmasi,
      long acilanVeriBoyutu,int acilanKayitSayisi,int ilerlemeYuzdesi,boolean tamamlandi,
      String butunlukDurumu,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedekVerisiAcSonucu",basarili,islemID,yedeklemeID,sikistirmaAlgoritmasi,
      acilanVeriBoyutu,acilanKayitSayisi,ilerlemeYuzdesi,tamamlandi,butunlukDurumu,hataKodu,mesaj);
  }
  @SimpleEvent(description="Otomatik yedekleme sonucunu 18 alanla bildirir. Parola veya anahtar malzemesi içermez; TXT yedeklerinde parola türetme bağlamı kimliğini, anahtarlı paketlerde anahtar kimliğini verir.")
  public void OtomatikYedeklemeSonucu(boolean basarili,String islemID,String yedeklemeID,String durum,
      String yedeklemeTuru,String dosyaAdi,String dosyaYolu,String dosyaURI,long dosyaBoyutu,
      int islenenKayitSayisi,int ilerlemeYuzdesi,long baslamaZamani,long bitisZamani,long sureMs,
      String butunlukDurumu,String anahtarKimligi,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",basarili,islemID,yedeklemeID,durum,
      yedeklemeTuru,dosyaAdi,dosyaYolu,dosyaURI,dosyaBoyutu,islenenKayitSayisi,ilerlemeYuzdesi,
      baslamaZamani,bitisZamani,sureMs,butunlukDurumu,anahtarKimligi,hataKodu,mesaj);
  }
  @SimpleEvent(description="Durdurulmuş otomatik yedekleme sisteminin güvenli biçimde devam ettirilmesini ve kaçırılmış görev kuyruğunun özetini bildirir.")
  public void OtomatikYedeklemeyeDevamEdildi(boolean basarili,String durum,int kuyrukSayisi,int tamamlananSayisi,int basarisizSayisi,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeyeDevamEdildi",basarili,durum,kuyrukSayisi,tamamlananSayisi,basarisizSayisi,mesaj);
  }

  public static class OtomatikYedekServisi extends JobService{
    @Override public boolean onStartJob(final JobParameters params){
      new Thread(new Runnable(){public void run(){
        Context c=getApplicationContext();SharedPreferences p=c.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
        if(Build.VERSION.SDK_INT==29&&!otomatikSafErisiminiDogrula(c)){
          p.edit().putBoolean("backupRunning",false).putString("lastKnownStatus","SAF_YenidenSecilmeli")
            .putString("lastErrorCode","SAF_TREE_PERMISSION_REQUIRED").putString("lastError","SAF klasör izni kaldırıldı; uygulamadan yeniden klasör seçin.").commit();
          jobFinished(params,false);return;
        }
        boolean dataRecoveryOk=otomatikVeriWALKurtar(c);
        p.edit().putBoolean("dataRecoveryWarning",!dataRecoveryOk)
          .putString("lastDataRecoveryErrorCode",dataRecoveryOk?"":"DATA_WAL_RECOVERY_FAILED")
          .commit();
        Calendar localNow=Calendar.getInstance();
        long now=System.currentTimeMillis();
        long bootTime=now-android.os.SystemClock.elapsedRealtime();
        int scheduledMinute=p.getInt("backupMinuteOfDay",120);
        long scheduledAt=p.getLong("nextScheduledAt",now);
        String deferredStateText=p.getString("deferredBackupState","");
        JSONObject deferredState=null;
        try{if(deferredStateText.length()>0)deferredState=new JSONObject(deferredStateText);}catch(Exception invalidDeferredState){deferredState=null;}
        long deferredOriginalAt=deferredState==null?0L:deferredState.optLong("originalTargetAt",0L);
        long deferredRetryAt=deferredState==null?0L:deferredState.optLong("retryAt",0L);
        String deferredBootId=deferredState==null?"":deferredState.optString("bootSessionId","");
        boolean deferredMarkerMatches=scheduledAt>0L&&scheduledAt==deferredRetryAt&&
          deferredOriginalAt>0L&&deferredOriginalAt<deferredRetryAt;
        boolean deferralScheduleFailed=false;
        // Saat geriye alındıysa ertelenmiş 03:00 alarmını yeniden kur; erken çalıştırma yapma.
        if(deferredMarkerMatches&&now<deferredRetryAt){
          if(otomatikYedekIsiniPlanlaAt(c,deferredRetryAt)){jobFinished(params,false);return;}
          p.edit().remove("deferredBackupState").putLong("nextScheduledAt",deferredOriginalAt)
            .putString("lastErrorCode","DEFERRED_RETRY_SCHEDULE_FAILED")
            .putString("lastError","03:00 ertelenmiş yedekleme alarmı yeniden kurulamadı; yedekleme mevcut oturumda başlatılıyor.")
            .commit();
          scheduledAt=deferredOriginalAt;
          deferredMarkerMatches=false;deferredOriginalAt=0L;deferredRetryAt=0L;deferredBootId="";
          deferralScheduleFailed=true;
        }
        String currentBootId=OtomatikYedeklemeTakvimMotoru.bootOturumKimliginiGetir(c);
        boolean deferredRetryValid=deferredMarkerMatches&&
          OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
            scheduledAt,deferredRetryAt,deferredOriginalAt,deferredBootId,currentBootId,bootTime,now);
        boolean recentUserInput=KullaniciEtkilesimTakipcisi.yakinEtkilesimVarMi(
          c,now,KullaniciEtkilesimTakipcisi.AKTIFLIK_ESIGI_MS);
        String schedulerWarning="";
        if(!deferredMarkerMatches&&!deferralScheduleFailed&&p.getBoolean("enabled",false)&&
            OtomatikYedeklemeTakvimMotoru.ertelemeGerekliMi(
              scheduledMinute,localNow,otomatikUygulamaOnPlandaMi(c),recentUserInput)){
          Calendar deferred=(Calendar)localNow.clone();
          deferred.set(Calendar.HOUR_OF_DAY,3);deferred.set(Calendar.MINUTE,0);
          deferred.set(Calendar.SECOND,0);deferred.set(Calendar.MILLISECOND,0);
          long retryAt=deferred.getTimeInMillis();
          long originalTargetAt=scheduledAt>0L?scheduledAt:now;
          try{
            JSONObject state=new JSONObject();state.put("originalTargetAt",originalTargetAt);
            state.put("retryAt",retryAt);state.put("bootSessionId",currentBootId);
            boolean saved=p.edit().putString("deferredBackupState",state.toString()).commit();
            if(saved&&otomatikYedekIsiniPlanlaAt(c,retryAt)){jobFinished(params,false);return;}
          }catch(Exception ignored){}
          p.edit().remove("deferredBackupState").putLong("nextScheduledAt",originalTargetAt)
            .putString("lastErrorCode","DEFERRED_RETRY_SCHEDULE_FAILED")
            .putString("lastError","03:00 ertelenmiş yedekleme alarmı kurulamadı; veri kaybını önlemek için yedekleme gecikmeden başlatıldı.")
            .commit();
          scheduledAt=originalTargetAt;
          schedulerWarning="03:00 erteleme alarmı kurulamadığından yedekleme gecikmeden başlatıldı.";
          deferredRetryValid=false;deferredOriginalAt=0L;
        }
        boolean ok=false,created=false,cancelled=false;String msg="";String path="";final String operationId=java.util.UUID.randomUUID().toString();String backupId="";
        long plannedAt=deferredMarkerMatches?deferredOriginalAt:scheduledAt;
        long delayMs=Math.max(0L,now-plannedAt);
        synchronized(HaydutlarChat.hcaIslemKilidi){
          if(p.getBoolean("backupRunning",false)){
            JSONObject interrupted=otomatikKesilenIslemiKurtar(c,now,bootTime);
            if(interrupted==null){jobFinished(params,true);return;}
          }
        }
        if(OtomatikYedeklemeTakvimMotoru.kacirilanZamanlamaMi(plannedAt,now,bootTime,deferredRetryValid)){
          try{
            JSONObject missed=otomatikGecmisGorevleriIsle(c,plannedAt,now,p.getString("activePeriodId",""));
            int missedFailures=missed.optInt("yeniBasarisizSayisi",0);
            int missedPending=missed.optInt("bekleyenSayisi",0);
            p.edit().remove("nextScheduledAt").remove("deferredBackupState").putBoolean("catchUpPending",missedPending>0)
              .putInt("missedBackupCount",p.getInt("missedBackupCount",0)+missed.optInt("yeniGorevSayisi",0))
              .putInt("missedBackupFailedCount",p.getInt("missedBackupFailedCount",0)+missedFailures)
              .putInt("missedBackupPendingCount",missedPending).putLong("lastMissedTargetAt",plannedAt)
              .putString("lastOperationStatus",missedFailures>0?"GecmisVeriYok":(missedPending>0?"GecmisYenidenDenenecek":"GecmisGorevlerIslendi"))
              .putString("lastErrorCode",missedFailures>0?"HISTORICAL_SNAPSHOT_UNAVAILABLE":"")
              .putString("lastError",missedFailures>0?missed.optString("mesaj","Geçmiş snapshot bulunamadı."): "")
              .putLong("lastOperationFinishedAt",now).commit();
            if(missedFailures>0)otomatikYedekBildirimGoster(c,74113,"Kaçırılan yedekler tamamlanamadı",missed.optString("mesaj","Geçmiş veriler bulunamadı."));
          }catch(Exception missedError){
            p.edit().putBoolean("catchUpPending",true).putString("lastErrorCode","MISSED_QUEUE_PROCESSING_FAILED")
              .putString("lastError",missedError.getMessage()==null?"Kaçırılan görev kuyruğu işlenemedi":missedError.getMessage()).commit();
          }
          // Geçmiş snapshot uydurulmaz. Bunun ardından bugünün gerçek verisi
          // ayrı bir gecikmeli yedek olarak alınır.
          if(p.getBoolean("enabled",false))otomatikYedekIsiniPlanlaAt(c,System.currentTimeMillis()+1000L);
          jobFinished(params,false);return;
        }
        synchronized(HaydutlarChat.hcaIslemKilidi){
          if(p.getBoolean("backupRunning",false)){jobFinished(params,true);return;}
          if(!p.edit().putBoolean("backupRunning",true).putInt("progress",0)
              .putString("currentFile","OtomatikYedekleme.txt").putLong("lastProgressAt",now)
              .putLong("lastPlannedBackupAt",plannedAt).putLong("lastActualBackupStartAt",now)
              .putString("lastScheduleDelayReason",deferredRetryValid?
                "02:00-02:59 kullanıcı etkileşimi nedeniyle 03:00 son kontrolünde başlatıldı":
                (delayMs>0L?"Android gorevi planlanan zamandan sonra calistirdi":"Gecikme yok"))
              .remove("deferredBackupState")
              .putString("lastOperationId",operationId).putString("lastOperationStatus","Basladi")
              .putLong("operationStartedAt",now).commit()){jobFinished(params,true);return;}
        }
        if(p.getBoolean("enabled",false))otomatikYedekBildirimGoster(c,74111,"Otomatik yedekleme başladı","Otomatik yedekleme işlemi başlatıldı.");
        try{
          if(!p.getBoolean("enabled",false)){cancelled=true;msg="Kullanici durdurma istegi nedeniyle yedekleme baslamadan durduruldu";}
          else{
            p.edit().putInt("progress",10).putLong("lastProgressAt",System.currentTimeMillis()).commit();
            String plain=txtYedekOnbellekGetir(c),password=txtYedekParolasiniGetir(c);
            if(plain.getBytes("UTF-8").length>TXT_YEDEK_MAKS_ACIK_BAYT)throw new IOException("Veri boyut sinirini asti");
            p.edit().putInt("progress",25).putLong("lastProgressAt",System.currentTimeMillis()).commit();
            String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(plain.getBytes("UTF-8")));
            p.edit().putInt("progress",35).putLong("lastProgressAt",System.currentTimeMillis()).commit();
            if(!p.getBoolean("enabled",false)){cancelled=true;msg="Kullanici durdurma istegi guvenli kontrol noktasinda uygulandi";}
            else if(hash.equals(p.getString("lastScheduledHash",""))){ok=true;msg="Veri degismedi; yeni yedek olusturulmadi";path="";}
            else{
              p.edit().putInt("progress",45).putLong("lastProgressAt",System.currentTimeMillis()).commit();
              path=txtYedekOlustur(c,plain,password);
              if(!p.getBoolean("enabled",false)){
                otomatikYedekDosyasiniSil(c,path);
                path="";cancelled=true;msg="Yedek dosyasi kataloglanmadan once guvenli sekilde durduruldu";
              }else{
                backupId=java.util.UUID.randomUUID().toString();
                String periodId=p.getString("activePeriodId","");
        String taskId=UUID.nameUUIDFromBytes((periodId+"|"+plannedAt).getBytes("UTF-8")).toString();
        otomatikTamamlananYedegiKaydet(c,backupId,path,System.currentTimeMillis(),"tam",periodId,plannedAt,taskId);
                p.edit().putInt("progress",95).putLong("lastProgressAt",System.currentTimeMillis()).commit();
                created=true;ok=true;msg="Sifreli TXT yedegi olusturuldu, yazimi ve katalog kaydi tamamlandi";
                p.edit().putInt("progress",100).putLong("lastProgressAt",System.currentTimeMillis()).commit();
                p.edit().putString("lastScheduledHash",hash).putString("lastPath",path).putLong("lastTime",System.currentTimeMillis()).apply();
              }
            }
          }
        }catch(Exception e){
          msg="TXT yedekleme basarisiz: "+e.getMessage();
          if(path!=null&&path.length()>0&&!created){otomatikYedekDosyasiniSil(c,path);path="";}
        }
        if(schedulerWarning.length()>0)msg=(msg.length()==0?"Otomatik yedekleme tamamlandi.":msg)+" "+schedulerWarning;
        if(!dataRecoveryOk)msg=(msg.length()==0?"Otomatik yedekleme tamamlandi.":msg)+
          " Uyari: Bekleyen veri gunlugu tam kurtarilamadi; dosya yalnizca son saglam yerel snapshot'i icerir.";
        final int fProgress=ok?100:Math.max(0,Math.min(99,p.getInt("progress",0)));
        String operationStatus=cancelled?"Durduruldu":(ok?(created?"Tamamlandi":"DegisiklikYok"):"Basarisiz");
        SharedPreferences.Editor operationEdit=p.edit().putBoolean("backupRunning",false).putInt("progress",fProgress)
          .putString("currentFile","").putLong("lastProgressAt",System.currentTimeMillis())
          .putString("lastOperationStatus",operationStatus)
          .putString("lastErrorCode",cancelled?"USER_STOPPED":(ok?"":"AUTO_BACKUP_FAILED"))
          .putString("lastError",cancelled?"":(ok?"":msg)).putBoolean("stopRequested",false)
          .putLong("lastOperationFinishedAt",System.currentTimeMillis());
        if(ok)operationEdit.putInt("retryCount",0);else if(!cancelled)operationEdit.putInt("retryCount",p.getInt("retryCount",0)+1);
        if(created)operationEdit.putLong("lastIntegrityAt",System.currentTimeMillis()).putString("lastIntegrityResult","Dogrulandi")
          .putString("lastVerifiedBackupId",backupId).putString("lastIntegrityError","")
          .putString("lastBackupId",backupId).putString("lastBackupType","tam");
        operationEdit.commit();
        if(created)otomatikYedekBildirimGoster(c,74112,"Otomatik yedekleme tamamlandı","Yedek dosyası oluşturuldu, doğrulandı ve geçmiş kataloğuna kaydedildi.");
        else if(ok)otomatikYedekBildirimGoster(c,74112,"Otomatik yedekleme kontrolü tamamlandı","Verilerde değişiklik bulunmadı; yeni yedek dosyası oluşturulmadı.");
        else if(!cancelled)otomatikYedekBildirimGoster(c,74113,"Otomatik yedekleme başarısız",msg.length()==0?"Yedekleme işlemi tamamlanamadı.":msg);
        txtGecmisiEkleDurum(c,now,cancelled?"IPTAL":(ok?"BASARILI":"BASARISIZ"),msg,created?path:"");
        final boolean fOk=ok;final boolean fCreated=created;final boolean fCancelled=cancelled;
        boolean notificationUnavailable=Build.VERSION.SDK_INT>=33&&
          c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED;
        final String fMsg=msg+(notificationUnavailable?(msg.length()>0?" ":"")+
          "Android bildirim izni verilmediği için bu işlem için bildirim gösterilemedi.":"");
        final String fPath=path;
        final String fBackupId=fCreated?backupId:"";final String fOperationId=operationId;final long fNow=now;
        final long fFinished=System.currentTimeMillis();final long fDuration=Math.max(0L,fFinished-fNow);
        final long fSize=fPath.length()==0?0L:Math.max(0L,txtYedekDosyaBoyutunuGetir(c,fPath));
        int recordCount=0;try{recordCount=otomatikYedeklemeKayitSayisiniGetir(txtYedekOnbellekGetir(c));}catch(Exception ignored){}
        final int fRecords=recordCount;
        final String fIntegrity=fCreated?"Dogrulandi":(fOk?"Uygulanmadi":(fCancelled?"Iptal":"Basarisiz"));
        String keyIdentity=txtYedekAnahtarKimliginiGetir(c,fPath);
        final String fKeyIdentity=keyIdentity;
        final String fUri=fPath.startsWith("content://")?fPath:"";
        try{
          JSONObject pending=new JSONObject();pending.put("basarili",fOk);pending.put("islemID",fOperationId);
          pending.put("yedeklemeID",fBackupId);
          pending.put("durum",fCancelled?"Durduruldu":(fOk?(fCreated?"Tamamlandi":"DegisiklikYok"):"Basarisiz"));
          pending.put("yedeklemeTuru","tam");pending.put("dosyaAdi",fPath.length()==0?"":otomatikYedekDosyaAdi(c,fPath));
          pending.put("dosyaYolu",fPath.startsWith("content://")?"":fPath);pending.put("dosyaURI",fUri);pending.put("dosyaBoyutu",fSize);
          pending.put("islenenKayitSayisi",fRecords);pending.put("ilerlemeYuzdesi",fProgress);
          pending.put("baslamaZamani",fNow);pending.put("bitisZamani",fFinished);pending.put("sureMs",fDuration);
          pending.put("butunlukDurumu",fIntegrity);pending.put("anahtarKimligi",fKeyIdentity);
          pending.put("hataKodu",fCancelled?"USER_STOPPED":(fOk?"":"AUTO_BACKUP_FAILED"));pending.put("mesaj",fMsg);
          JSONArray pendingQueue=new JSONArray(p.getString("pendingO2Results","[]"));pendingQueue.put(pending);
          if(!p.edit().putString("pendingO2Results",pendingQueue.toString()).commit())
            throw new IOException("O2 sonucu kalici kuyruga kaydedilemedi");
        }catch(Exception pendingError){
          android.util.Log.e("HaydutlarChat","O2 sonucu kalici kuyruga yazilamadi",pendingError);
        }
        final HaydutlarChat active=etkinBilesen;
        if(active!=null&&active.form!=null)active.form.runOnUiThread(new Runnable(){public void run(){
          active.otomatikBekleyenO2SonuclariniGonder();
        }});
        if(fOk&&p.getBoolean("enabled",false)){
          p.edit().remove("nextScheduledAt")
            .putBoolean("catchUpPending",p.getInt("missedBackupPendingCount",0)>0).commit();
          otomatikYedekIsiniPlanla(c,p.getInt("interval",1440));
        }
        // Kalici hata durumunda JobScheduler sonsuz tekrar yapmasin:
        // en fazla uc deneme, sonra bir sonraki takvim gorevine gec.
        int retryCount=p.getInt("retryCount",0);
        boolean retry=!fOk&&!fCancelled&&p.getBoolean("enabled",false)&&retryCount<3;
        if(!fOk&&!fCancelled&&p.getBoolean("enabled",false)&&!retry){
          p.edit().remove("nextScheduledAt").putInt("retryCount",0)
            .putString("lastErrorCode","AUTO_BACKUP_RETRIES_EXHAUSTED")
            .putString("lastKnownStatus","YenidenDenemeLimitiAsildi").commit();
          otomatikYedekIsiniPlanla(c,p.getInt("interval",1440));
        }
        jobFinished(params,retry);
      }},"Haydutlar-TXT-Yedek").start();return true;
    }
    @Override public boolean onStopJob(JobParameters params){return true;}
  }

  private static String autoCrypto(Context c,String input,boolean encrypt)throws Exception{
    javax.crypto.SecretKey key;
    if(Build.VERSION.SDK_INT<23)key=yazilimAesAnahtari(c,AUTO_BACKUP_ALIAS,true);
    else{
      KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
      if(!ks.containsAlias(AUTO_BACKUP_ALIAS))throw new SecurityException("Otomatik yedek anahtari bulunamadi");
      key=(javax.crypto.SecretKey)ks.getKey(AUTO_BACKUP_ALIAS,null);
    }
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
      if(!f.isFile()){
        String enc=autoCrypto(c,android.util.Base64.encodeToString(part,2),true);
        dosyayiAtomikYaz(f,enc.getBytes("UTF-8"));
      }else{
        String enc=dosyaOkuStatik(f,1024L*1024L);
        byte[] recovered=android.util.Base64.decode(autoCrypto(c,enc,false),2);
        try{
          if(!sha256Hex(recovered).equals(hash)||!Arrays.equals(recovered,part))
            throw new IOException("Mevcut otomatik yedek parçası bozuk veya anahtarla uyumsuz: "+hash);
        }finally{Arrays.fill(recovered,(byte)0);}
      }
      refs.put(hash);Arrays.fill(part,(byte)0);
    }
    JSONObject m=new JSONObject();m.put("format","HAYDUTLAR-HCA-DELTA-1");m.put("version",1);m.put("timestamp",System.currentTimeMillis());
    m.put("chunkSize",chunk);m.put("totalBytes",all.length);m.put("chunkCount",refs.length());m.put("chunks",refs);
    File outFile=new File(dir,"otomatik_artimli_"+System.currentTimeMillis()+".hca");dosyayiAtomikYaz(outFile,m.toString().getBytes("UTF-8"));return outFile.getAbsolutePath();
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

  @SimpleFunction(description="Uygulamaya özel dosya alanında klasör oluşturur.")
  public void DosyaKlasoruOlustur(String goreliKlasor) {
    boolean sonuc = DosyaKlasoruOlusturSonuc(goreliKlasor);
    IslemSonucu("DosyaKlasoruOlustur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean DosyaYazSonuc(String goreliYol,String icerik) {
    File temp=null,backup=null;
    try {
      byte[] data=(icerik==null?"":icerik).getBytes("UTF-8");
      if(data.length>16L*1024L*1024L)return false;
      File f=guvenliDosya(goreliYol),p=f.getParentFile();
      if(p==null||(!p.exists()&&!p.mkdirs())||!p.isDirectory())return false;
      temp=File.createTempFile(".hchat_write_",".tmp",p);
      FileOutputStream o=new FileOutputStream(temp);
      try{o.write(data);o.flush();o.getFD().sync();}finally{o.close();}
      if(f.exists()){
        backup=new File(p,f.getName()+".hchat_backup_"+System.currentTimeMillis());
        if(!f.renameTo(backup))return false;
      }
      if(!temp.renameTo(f)){
        if(backup!=null&&backup.exists()&&!backup.renameTo(f))
          android.util.Log.e("HaydutlarChat","Dosya yazma basarisiz; eski dosya kurtarma kopyasi korunuyor: "+backup.getAbsolutePath());
        return false;
      }
      if(backup!=null)backup.delete();
      return true;
    }catch(Exception e){
      if(backup!=null&&backup.exists()){
        try{File f=guvenliDosya(goreliYol);if(!f.exists())backup.renameTo(f);}catch(Exception ignored){}
      }
      return false;
    }finally{if(temp!=null&&temp.exists())temp.delete();}
  }

  @SimpleFunction(description="Uygulamaya özel dosya alanına UTF-8 metin yazar.")
  public void DosyaYaz(String goreliYol,String icerik) {
    boolean sonuc = DosyaYazSonuc(goreliYol, icerik);
    IslemSonucu("DosyaYaz", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Uygulamaya özel dosya alanındaki UTF-8 metin dosyasını okur; en fazla 16 MB.")
  public String DosyaOku(String goreliYol) {
    try { return dosyaOkuSinirli(guvenliDosya(goreliYol),16L*1024L*1024L); } catch(Exception e) { return ""; }
  }
  @SimpleFunction(description="Uygulamaya özel dosyanın varlığını kontrol eder.")
  public boolean DosyaVarMi(String goreliYol) { try { return guvenliDosya(goreliYol).isFile(); } catch(Exception e) { return false; } }
  @SimpleFunction(description="Uygulamaya özel dosyanın bayt cinsinden boyutunu verir.")
  public long DosyaBoyutunuGetir(String goreliYol) { try { File f=guvenliDosya(goreliYol); return f.isFile()?f.length():0; } catch(Exception e) { return 0; } }
  private boolean DosyaSilSonuc(String goreliYol) { try { return guvenliDosya(goreliYol).delete(); } catch(Exception e) { return false; } }

  @SimpleFunction(description="Uygulamaya özel dosyayı siler.")
  public void DosyaSil(String goreliYol) {
    boolean sonuc = DosyaSilSonuc(goreliYol);
    IslemSonucu("DosyaSil", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean DosyaYenidenAdlandirSonuc(String eskiYol,String yeniYol) {
    try { File a=guvenliDosya(eskiYol),b=guvenliDosya(yeniYol); if(!a.exists()||b.exists()) return false;
      File p=b.getParentFile(); if(p!=null&&!p.exists()) p.mkdirs(); return a.renameTo(b);
    } catch(Exception e) { return false; }
  }

  @SimpleFunction(description="Uygulamaya özel dosyayı yeni göreli yola taşır veya yeniden adlandırır.")
  public void DosyaYenidenAdlandir(String eskiYol,String yeniYol) {
    boolean sonuc = DosyaYenidenAdlandirSonuc(eskiYol, yeniYol);
    IslemSonucu("DosyaYenidenAdlandir", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Uygulamaya özel klasör içeriğini ad, tür ve boyut bilgileriyle okunabilir metin olarak verir.")
  public String DosyaListesiGetir(String goreliKlasor) {
    try {
      File d=guvenliDosya(goreliKlasor);if(!d.isDirectory())return "Klasor bulunamadi.";
      StringBuilder sonuc=new StringBuilder();File[] fs=d.listFiles();
      if(fs!=null){
        Arrays.sort(fs,new Comparator<File>(){public int compare(File a,File b){return a.getName().compareToIgnoreCase(b.getName());}});
        int adet=0;
        for(File f:fs){
          if(adet++>=1000){sonuc.append("\n... Liste 1000 kayitla sinirlandi.");break;}
          if(sonuc.length()>0)sonuc.append("\n");
          sonuc.append(f.isDirectory()?"KLASOR":"DOSYA").append(": ").append(f.getName());
          if(f.isFile())sonuc.append(" | BOYUT: ").append(f.length()).append(" bayt");
          if(sonuc.length()>256*1024){sonuc.append("\n... Cikti boyut siniri uygulandi.");break;}
        }
      }
      return sonuc.length()==0?"Klasor bos.":sonuc.toString();
    }catch(Exception e){return "Klasor listelenemedi.";}
  }
  @SimpleFunction(description="Uygulamaya özel dosyanın SHA-256 özetini hesaplar; en fazla 128 MB.")
  public String DosyaSHA256Getir(String goreliYol) {
    try { File f=guvenliDosya(goreliYol); if(!f.isFile()||f.length()>128L*1024L*1024L) return "";
      MessageDigest md=MessageDigest.getInstance("SHA-256"); InputStream in=new FileInputStream(f); byte[] b=new byte[8192]; int n;
      try { while((n=in.read(b))!=-1) md.update(b,0,n); } finally { in.close(); } return hexDizisi(md.digest());
    } catch(Exception e) { return ""; }
  }

  // SISTEM TEMA/DIL VE PROFIL RENK PALETI
  @SimpleFunction(description="Android sistem koyu tema kullanıyorsa true döndürür.")
  public boolean SistemKoyuTemaMi() {
    try { return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES; }
    catch(Exception e) { return false; }
  }
  @SimpleFunction(description="Android sistem ayarlarından pencere ve geçiş animasyonlarının etkin olup olmadığını bildirir.")
  public boolean SistemAnimasyonlariEtkinMi() {
    try {
      float a=Settings.Global.getFloat(context.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1f);
      float t=Settings.Global.getFloat(context.getContentResolver(),Settings.Global.TRANSITION_ANIMATION_SCALE,1f);
      float w=Settings.Global.getFloat(context.getContentResolver(),Settings.Global.WINDOW_ANIMATION_SCALE,1f);
      return a>0f||t>0f||w>0f;
    }catch(Exception e){return true;}
  }
  @SimpleFunction(description="Android sistem dilini BCP-47 etiketinde verir; örnek tr-TR.")
  public String SistemDiliniGetir() {
    try { if(Build.VERSION.SDK_INT>=24) return context.getResources().getConfiguration().getLocales().get(0).toLanguageTag();
      return Locale.getDefault().toString(); } catch(Exception e) { return Locale.getDefault().toString(); }
  }
  @SimpleFunction(description="Profil renk paletini satır satır HEX renk kodları olarak verir.")
  public String ProfilRenkPaletiGetir() {
    try { StringBuilder a=new StringBuilder(); for(int c:varsayilanProfilRenkleri()) {
      if(a.length()>0)a.append("\n"); a.append(String.format(Locale.US,"#%08X",c)); } return a.toString(); }
    catch(Exception e) { return ""; }
  }
  private boolean ProfilRenkPaletiUygulaSonuc(String harf,int indeks) {
    int[] p=varsayilanProfilRenkleri(); if(harf==null||harf.trim().length()==0||indeks<0||indeks>=p.length) return false;
    kayit.edit().putInt(harfRenkAnahtari(harf),p[indeks]).apply(); return true;
  }

  @SimpleFunction(description="Profil harfine varsayılan paletten 0 tabanlı renk atar.")
  public void ProfilRenkPaletiUygula(String harf,int indeks) {
    boolean sonuc = ProfilRenkPaletiUygulaSonuc(harf, indeks);
    IslemSonucu("ProfilRenkPaletiUygula", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }


  private void otomatikVeriGuncellemeSonucunuGonder(final boolean basarili,final String islemID,
      final String durum,final int islenen,final int bekleyen,final int basarisiz,final int ilerleme,
      final String hataKodu,final String mesaj){
    try{form.runOnUiThread(new Runnable(){public void run(){
      OtomatikYedeklemeVeriGuncellemeSonucu(basarili,islemID,durum,islenen,bekleyen,basarisiz,ilerleme,hataKodu,mesaj);
    }});}catch(Exception e){android.util.Log.w("HaydutlarChat","Veri guncelleme sonucu UI olayina aktarilamadi",e);}
  }

  private boolean OtomatikYedeklemeVerisiniGuncelleSonuc(String veri) {
    synchronized(hcaIslemKilidi){
    synchronized(hcaIslemKilidi){
      File wal=null;byte[] bytes=null;String operationId=UUID.randomUUID().toString();int progress=0,processed=0;
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      try{
        if(!p.contains("txtPasswordBlob")){
          p.edit().putString("lastOperationId",operationId).putString("lastOperationStatus","KurulumGerekli")
            .putString("lastErrorCode","BACKUP_PASSWORD_NOT_SET").putInt("lastOperationProgress",0).commit();
          otomatikVeriGuncellemeSonucunuGonder(false,operationId,"KurulumGerekli",0,p.getInt("pendingCount",0),
            p.getInt("failedCount",0),0,"BACKUP_PASSWORD_NOT_SET","Otomatik yedekleme parolasi hazir degil.");
          return false;
        }
        otomatikVeriWALKurtar();
        String v=firebaseMetniniNormalizeEt(veri==null?"":veri);bytes=v.getBytes("UTF-8");
        if(bytes.length>TXT_YEDEK_MAKS_ACIK_BAYT)throw new IOException("DATA_SIZE_LIMIT_EXCEEDED");
        String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(bytes));
        if(hash.equals(p.getString("lastInputHash",""))){
          p.edit().putString("lastOperationId",operationId).putString("lastOperationStatus","DegisiklikYok")
            .putInt("lastOperationProcessedCount",0).putInt("lastOperationProgress",100).putString("lastErrorCode","").commit();
          otomatikVeriGuncellemeSonucunuGonder(true,operationId,"DegisiklikYok",0,p.getInt("pendingCount",0),
            p.getInt("failedCount",0),100,"","Veri degismedi; mevcut otomatik yedek snapshot'i korundu.");
          return true;
        }
        String oldSnapshot="";try{oldSnapshot=txtYedekOnbellekGetir(context);}catch(Exception ignored){}
        JSONArray changes=otomatikKayitDegisiklikleriniUret(context,oldSnapshot,v);processed=changes.length();
        JSONObject categoryHashes=otomatikKategoriHashleri(v);long created=System.currentTimeMillis();
        progress=25;
        otomatikVeriGuncellemeSonucunuGonder(false,operationId,"Calisiyor",processed,p.getInt("pendingCount",0),
          p.getInt("failedCount",0),progress,"","Altı veri kategorisi karşılaştırıldı.");
        JSONObject entry=new JSONObject();entry.put("format","HAYDUTLAR-AUTO-DATA-WAL-2");entry.put("version",2);
        entry.put("operationId",operationId);entry.put("durum","BEKLIYOR");entry.put("createdAt",created);
        entry.put("payloadHash",hash);entry.put("payloadBoyutu",bytes.length);entry.put("kategoriHashleri",categoryHashes);
        entry.put("degisiklikSayisi",changes.length());entry.put("degisiklikler",changes);
        entry.put("kategoriBekleyen",otomatikWALKategorileri(changes));entry.put("payloadEnc",txtYerelSifrele(context,v));
        File queue=otomatikVeriKuyrukDizini(context);wal=new File(queue,String.format(Locale.US,"%013d_%s.wal",created,operationId));
        dosyayiAtomikYaz(wal,entry.toString().getBytes("UTF-8"));
        progress=55;
        p.edit().putString("lastOperationId",operationId).putString("lastOperationStatus","Kuyrukta")
          .putInt("lastOperationProcessedCount",processed).putInt("lastOperationProgress",progress).commit();
        otomatikVeriGuncellemeSonucunuGonder(false,operationId,"Calisiyor",processed,p.getInt("pendingCount",0),
          p.getInt("failedCount",0),progress,"","Sifreli degisiklik gunlugu kalici depoya yazildi.");
        if(!p.edit().putString("lastOperationId",operationId).putString("lastOperationStatus","Kuyrukta").commit())
          throw new IOException("WAL kuyruk metaverisi kaydedilemedi");
        otomatikWALSayaclariniYenile(context);
        if(!txtYedekOnbellegeYaz(v))throw new IOException("Otomatik veri snapshot'i yazilamadi");
        progress=85;
        p.edit().putInt("lastOperationProgress",progress).commit();
        otomatikVeriGuncellemeSonucunuGonder(false,operationId,"Calisiyor",processed,p.getInt("pendingCount",0),
          p.getInt("failedCount",0),progress,"","Sifreli veri snapshot'i yazildi ve dogrulaniyor.");
        if(!p.edit().putString("lastInputHash",hash).putString("categoryHashes",categoryHashes.toString())
          .putLong("lastChangeAt",created).putLong("dataUpdatedAt",System.currentTimeMillis())
          .putString("lastOperationStatus","Tamamlandi").putString("lastOperationId",operationId)
          .putInt("lastOperationProcessedCount",processed).putInt("lastOperationProgress",100).putString("lastErrorCode","")
          .putBoolean("dataRecoveryBlocked",false).putBoolean("dataRecoveryWarning",false)
          .putString("lastDataRecoveryErrorCode","").putString("lastDataRecoveryError","").commit())
          throw new IOException("Otomatik veri snapshot metaverisi kaydedilemedi");
        entry.put("durum","TAMAMLANDI");entry.put("tamamlanmaZamani",System.currentTimeMillis());
        dosyayiAtomikYaz(wal,entry.toString().getBytes("UTF-8"));otomatikWALSayaclariniYenile(context);
        otomatikVeriGuncellemeSonucunuGonder(true,operationId,"Tamamlandi",processed,p.getInt("pendingCount",0),
          p.getInt("failedCount",0),100,"","Otomatik veri guncellemesi tamamlandi ve WAL kaydi dogrulandi.");
        return true;
      }catch(Exception e){
        String code="DATA_UPDATE_FAILED";
        if(e.getMessage()!=null&&e.getMessage().contains("DATA_SIZE_LIMIT_EXCEEDED"))code="DATA_SIZE_LIMIT_EXCEEDED";
        try{p.edit().putString("lastOperationId",operationId).putString("lastOperationStatus","Hata")
          .putInt("lastOperationProcessedCount",processed).putInt("lastOperationProgress",progress)
          .putString("lastErrorCode",code).putString("lastError","Otomatik veri guncellemesi tamamlanamadi").commit();}catch(Exception ignored){}
        try{otomatikWALSayaclariniYenile(context);}catch(Exception ignored){}
        otomatikVeriGuncellemeSonucunuGonder(false,operationId,"Hata",processed,p.getInt("pendingCount",0),
          p.getInt("failedCount",0),progress,code,"Otomatik veri guncellemesi tamamlanamadi.");
        android.util.Log.e("HaydutlarChat","Otomatik veri guncelleme basarisiz",e);return false;
      }finally{if(bytes!=null)Arrays.fill(bytes,(byte)0);}
    }
  
    }
  }

  @SimpleEvent(description="Arka plandaki otomatik veri güncellemesinin ilerleme ve sonuç bilgisini bildirir.")
  public void OtomatikYedeklemeVeriGuncellemeSonucu(boolean basarili,String islemID,String durum,
      int islenenKayitSayisi,int bekleyenKayitSayisi,int basarisizKayitSayisi,int ilerlemeYuzdesi,
      String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeVeriGuncellemeSonucu",basarili,islemID,durum,
      islenenKayitSayisi,bekleyenKayitSayisi,basarisizKayitSayisi,ilerlemeYuzdesi,hataKodu,mesaj);
  }

  @SimpleFunction(description="Kodular uygulamasinin guncel veri anlik goruntusunu alir; sohbet, kisi, profil, kullanici, medya ve ayar kategorilerini yerel WAL ve sifreli onbellege aktarir. Uygulama bu bloga guncel veriyi parametreyle vermelidir.")
  public void OtomatikYedeklemeVerisiniGuncelle(final String veri) {
    try{
      otomatikVeriGuncellemeExecutor.execute(new Runnable(){public void run(){
        boolean sonuc=OtomatikYedeklemeVerisiniGuncelleSonuc(veri);
        final boolean ok=sonuc;
        try{form.runOnUiThread(new Runnable(){public void run(){
          IslemSonucu("OtomatikYedeklemeVerisiniGuncelle",ok,
            ok?"Otomatik veri guncellemesi tamamlandi.":"Otomatik veri guncellemesi basarisiz.");
        }});}catch(Exception e){android.util.Log.w("HaydutlarChat","Veri guncelleme genel sonucu gonderilemedi",e);}
      }});
    }catch(Exception e){IslemSonucu("OtomatikYedeklemeVerisiniGuncelle",false,"Arka plan veri kuyrugu baslatilamadi.");}
  }

  @SimpleFunction(description="Eski HCA yedek içeriğini açmak için geriye dönük uyumluluk bloğu.")
  public String OtomatikYedeklemeIceriginiGetir(String dosyaYolu) {
    try{
      if(hca2DosyaMagicMi(dosyaYolu,HCA2_PLAIN_MAGIC))return firebaseMetniniNormalizeEt(OtomatikYedeklemeArtimliYedegiGeriKurDahili(dosyaYolu));
      String raw=txtYedekDosyaMetniniOku(context,dosyaYolu);
      if(txtYedekMetniMi(raw))
        return firebaseMetniniNormalizeEt(txtDogrulamaBaglamindanIcerikGetir(context,dosyaYolu));
      JSONObject j=new JSONObject(dosyaYolundanMetinOku(context,dosyaYolu,90L*1024L*1024L));
      String fmt=j.optString("format");if(j.optInt("version",-1)!=1)return "";
      if("HAYDUTLAR-AUTO-1".equals(fmt))return firebaseMetniniNormalizeEt(aesCoz(AUTO_BACKUP_ALIAS,j.getString("payload")));
      if("HAYDUTLAR-HCA-DELTA-1".equals(fmt)||"HAYDUTLAR-HCA-PORTABLE-1".equals(fmt))
        return firebaseMetniniNormalizeEt(OtomatikYedeklemeArtimliYedegiGeriKurDahili(dosyaYolu));
      return "";
    }catch(Exception e){return "";}
  }

    @SimpleFunction(description="Tamamlanmış otomatik yedek kataloğundaki en son erişilebilir dosyanın gerçek uygulama içi yolunu verir; geçersiz yolları döndürmez.")
  public String OtomatikYedeklemeSonDosyaYolunuGetir(){
    try{
      JSONObject record=otomatikSonTamamlananKaydiGetir(context);
      if(record==null)return "";
      String path=record.optString("dosyaYolu","");
      return otomatikYedekDosyasiVar(context,path)?path:"";
    }catch(Exception e){return "";}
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

  @SimpleFunction(description="Uygulama tema tercihini sistem, açık veya koyu olarak kaydeder; Android 12+ cihazlarda uygulama gece modunu da ayarlar.")
  public void TemaTercihiniAyarla(String tema) {
    boolean sonuc = TemaTercihiniAyarlaSonuc(tema);
    IslemSonucu("TemaTercihiniAyarla", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  @SimpleFunction(description="Uygulamanın kaydedilmiş tema tercihini sistem, açık veya koyu olarak verir.")
  public String TemaTercihiniGetir() { return kayit.getString("uygulamaTemaTercihi","sistem"); }

  @SimpleEvent(description="Uygulama tema tercihi değiştirildiğinde sonucunu bildirir.")
  public void TemaTercihiDegisti(String tema,boolean basarili,String mesaj) {
    EventDispatcher.dispatchEvent(this,"TemaTercihiDegisti",tema,basarili,mesaj);
  }


  // EK GUVENLIK KATMANI: anahtar rotasyonu, kurtarma, cihaz puani, oturum ve tek kullanim.
  private static String guvenliEtiket(String s) {
    if(s==null || !s.matches("[A-Za-z0-9._-]{1,48}")) throw new IllegalArgumentException("Gecersiz kimlik");
    return s;
  }
  private static boolean anahtarTakmaAdiRezerveMi(String alias){
    return alias==null||alias.length()==0||AUTO_BACKUP_ALIAS.equals(alias)||USER_AES_ALIAS.equals(alias)||
      TXT_YEDEK_KASA_ALIAS.equals(alias)||alias.startsWith("haydut_one_")||alias.endsWith("_identity_ec");
  }
  private boolean tekKullanimlikAnahtarKaydet(String alias){
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_one_time_keys",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("aliases","[]"));
      for(int i=0;i<a.length();i++)if(alias.equals(a.optString(i)))return true;
      a.put(alias);return p.edit().putString("aliases",a.toString()).commit();
    }catch(Exception e){return false;}
  }
  private boolean tekKullanimlikAnahtarKayitliMi(String alias){
    try{
      JSONArray a=new JSONArray(context.getSharedPreferences("haydutlar_one_time_keys",Context.MODE_PRIVATE).getString("aliases","[]"));
      for(int i=0;i<a.length();i++)if(alias.equals(a.optString(i)))return true;
    }catch(Exception e){}
    return false;
  }
  private boolean tekKullanimlikAnahtarKaydiniSil(String alias){
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_one_time_keys",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("aliases","[]")),b=new JSONArray();
      for(int i=0;i<a.length();i++){String x=a.optString(i);if(!alias.equals(x))b.put(x);}
      return p.edit().putString("aliases",b.toString()).commit();
    }catch(Exception e){return false;}
  }
  @SimpleFunction(description="Belirtilen kök ad için yeni bir cihaz AES anahtarı sürümü oluşturur. Android 6+ Keystore, Android 5.0-5.1 uygulama özel alanı kullanır. Eski anahtarı silmez ve mevcut şifreli verileri yeniden şifrelemez.")
  public String AnahtariRoteEt(String anahtarKokAdi) {
    try{
      String root=guvenliEtiket(anahtarKokAdi);
      if("otomatik_yedekleme".equals(root)||"haydutlar_auto_backup".equals(root)){
        synchronized(hcaIslemKilidi){
          byte[] raw=new byte[32];new SecureRandom().nextBytes(raw);String id=UUID.randomUUID().toString();
          try{otomatikYedekAnahtariniKaydet(context,id,raw,true);}finally{Arrays.fill(raw,(byte)0);}
          return id;
        }
      }
      SharedPreferences p=context.getSharedPreferences("haydutlar_key_versions",Context.MODE_PRIVATE);
      int mevcut=p.getInt(root,0);if(mevcut<0||mevcut>=Integer.MAX_VALUE-1)return "";
      int v=mevcut+1;String alias=root+"_v"+v;aesAnahtariOlustur(alias);
      if(!p.edit().putInt(root,v).commit()){aesAnahtariniSil(alias);return "";}
      return alias;
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Anahtar malzemesini değil takma adını verir: anahtar kök adına ait mevcut sürümlü cihaz AES anahtarının güvenli Keystore takma adını döndürür; Android 5.0-5.1'de uygulama özel alanındaki yazılım anahtarı da desteklenir.")
  public String GuncelAnahtarSurumunuGetir(String anahtarKokAdi) {
    try{
      String root=guvenliEtiket(anahtarKokAdi);
      if("otomatik_yedekleme".equals(root)||"haydutlar_auto_backup".equals(root))
        return otomatikYedekAnahtarKimligi(context,false);
      int v=context.getSharedPreferences("haydutlar_key_versions",Context.MODE_PRIVATE).getInt(root,0);
      if(v<1)return "";String alias=root+"_v"+v;return aesAnahtariVarMi(alias)?alias:"";
    }catch(Exception e){return "";}
  }

  @SimpleFunction(description="Otomatik yedekleme verisinin AES-256 anahtarını parola korumalı HKEY kurtarma paketine dönüştürür. Paket başka cihazda anahtarı geri kurmak için kullanılır.")
  public String AnahtarYedeklemePaketiOlustur(String anahtarAdi,String kurtarmaParolasi) {
    byte[] payloadBytes=null,key=null,salt=new byte[16],iv=null,encrypted=null;
    try{
      if(kurtarmaParolasi==null||kurtarmaParolasi.length()<12||kurtarmaParolasi.length()>256)return "";
      String label=anahtarAdi==null||anahtarAdi.trim().length()==0?"otomatik_yedekleme":guvenliEtiket(anahtarAdi.trim());
      otomatikYedekAnahtarKimligi(context,true);
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      JSONObject protectedRing=new JSONObject(p.getString("backupDataKeyRing","{}"));
      JSONArray keys=new JSONArray();Iterator<String> ids=protectedRing.keys();
      while(ids.hasNext()){
        String id=ids.next();byte[] raw=otomatikYedekAnahtariGetir(context,id,false);
        try{keys.put(new JSONObject().put("keyId",id).put("key",android.util.Base64.encodeToString(raw,2)));}
        finally{Arrays.fill(raw,(byte)0);}
      }
      String currentId=p.getString("backupDataKeyId","");
      if(keys.length()==0||keys.length()>100||currentId.length()==0)return "";
      JSONObject payload=new JSONObject();payload.put("format","HAYDUTLAR-HKEY-KEYRING-1");
      payload.put("version",1);payload.put("currentKeyId",currentId);payload.put("keys",keys);
      payloadBytes=payload.toString().getBytes("UTF-8");
      new SecureRandom().nextBytes(salt);key=parolaKdfSha256(kurtarmaParolasi,salt,600000,256);
      Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"));iv=cp.getIV();
      cp.updateAAD("HAYDUTLAR-HKEY-2|2|AES-256-GCM|PBKDF2-HMAC-SHA256|600000".getBytes("UTF-8"));
      encrypted=cp.doFinal(payloadBytes);
      String packageText="HAYDUTLAR-HKEY-2\nFILENAME=Haydutlar-Anahtar-Yedegi.hkey\nNAME="+label+
        "\nKEY_VERSION=2\nKEY_COUNT="+keys.length()+"\nCURRENT_KEY_ID="+currentId+
        "\nKDF=PBKDF2-HMAC-SHA256\nITERATIONS=600000\nCIPHER=AES-256-GCM"+
        "\nSALT="+android.util.Base64.encodeToString(salt,2)+"\nIV="+android.util.Base64.encodeToString(iv,2)+
        "\nDATA="+android.util.Base64.encodeToString(encrypted,2);
      String exportPath;
      {File packageFile=new File(otomatikOrtakYedekDizini(context),"Haydutlar-Anahtar-Yedegi.hkey");
        dosyayiAtomikYaz(packageFile,packageText.getBytes("UTF-8"));exportPath=packageFile.getAbsolutePath();}
      String writtenPackage=dosyaYolundanMetinOku(context,exportPath,2L*1024L*1024L);
      if(!packageText.equals(writtenPackage))throw new IOException("HKEY dosyası yazım sonrası doğrulamadan geçemedi");
      if(!p.edit().putString("lastHkeyKeyId",currentId).putInt("lastHkeyKeyCount",keys.length())
        .putString("lastHkeyExportPath",exportPath).putLong("lastHkeyExportAt",System.currentTimeMillis()).commit())
        throw new IOException("HKEY dışa aktarma kaydı kaydedilemedi");
      return exportPath;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Otomatik yedek anahtar paketi olusturulamadi",e);return "";}
    finally{if(payloadBytes!=null)Arrays.fill(payloadBytes,(byte)0);if(key!=null)Arrays.fill(key,(byte)0);
      Arrays.fill(salt,(byte)0);if(iv!=null)Arrays.fill(iv,(byte)0);if(encrypted!=null)Arrays.fill(encrypted,(byte)0);}
  }
  @SimpleFunction(description="HKEY kurtarma paketini doğrular ve otomatik yedekleme anahtarını cihazın korumalı yerel anahtar kasasına ekler; eski anahtar sürümlerini silmez.")
  public String AnahtarYedegindenGeriYukle(String paket,String kurtarmaParolasi) {
    byte[] raw=null,wrapBytes=null; char[] parola=null; PBEKeySpec spec=null;
    try {
      if(kurtarmaParolasi==null || kurtarmaParolasi.length()<12) return "";
      JSONObject j;
      String paketMetni=paket==null?"":paket.trim();
      // Block 03 returns a path/URI; accept that value directly as well as inline HKEY text.
      if(paketMetni.startsWith("content://")||paketMetni.startsWith("file://")||new File(paketMetni).isFile())
        paketMetni=dosyaYolundanMetinOku(context,paketMetni,2L*1024L*1024L).trim();
      if(paketMetni.startsWith("HAYDUTLAR-HKEY-2")){
        String[] lines=paketMetni.split("\\r?\\n");
        if(lines.length!=12||!"2".equals(txtAlan(lines,"KEY_VERSION="))||
          !"PBKDF2-HMAC-SHA256".equals(txtAlan(lines,"KDF="))||
          !"AES-256-GCM".equals(txtAlan(lines,"CIPHER="))||!"600000".equals(txtAlan(lines,"ITERATIONS=")))return "";
        int expectedCount=Integer.parseInt(txtAlan(lines,"KEY_COUNT="));
        if(expectedCount<1||expectedCount>100)return "";
        byte[] salt=android.util.Base64.decode(txtAlan(lines,"SALT="),2);
        byte[] iv=android.util.Base64.decode(txtAlan(lines,"IV="),2);
        byte[] data=android.util.Base64.decode(txtAlan(lines,"DATA="),2);
        byte[] payload=null;
        try{
          if(salt.length!=16||iv.length!=12||data.length<32)return "";
          parola=kurtarmaParolasi.toCharArray();wrapBytes=pbkdf2HmacSha256(parola,salt,600000,256);
          Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.DECRYPT_MODE,new SecretKeySpec(wrapBytes,"AES"),new GCMParameterSpec(128,iv));
          cp.updateAAD("HAYDUTLAR-HKEY-2|2|AES-256-GCM|PBKDF2-HMAC-SHA256|600000".getBytes("UTF-8"));
          payload=cp.doFinal(data);JSONObject decoded=new JSONObject(new String(payload,"UTF-8"));
          if(!"HAYDUTLAR-HKEY-KEYRING-1".equals(decoded.optString("format"))||decoded.optInt("version")!=1)return "";
          JSONArray keys=decoded.getJSONArray("keys");if(keys.length()!=expectedCount)return "";
          String currentId=decoded.optString("currentKeyId","");if(!currentId.equals(txtAlan(lines,"CURRENT_KEY_ID=")))return "";
          SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
          JSONObject ring=new JSONObject(p.getString("backupDataKeyRing","{}"));
          ArrayList<byte[]> materials=new ArrayList<byte[]>();ArrayList<String> ids=new ArrayList<String>();
          try{
            for(int k=0;k<keys.length();k++){
              JSONObject item=keys.getJSONObject(k);String id=item.getString("keyId");
              if(!id.matches("[A-Fa-f0-9-]{16,64}"))throw new SecurityException("HKEY anahtar kimligi gecersiz");
              byte[] material=android.util.Base64.decode(item.getString("key"),2);
              if(material.length!=32){Arrays.fill(material,(byte)0);throw new SecurityException("HKEY anahtar uzunlugu gecersiz");}
              if(ring.has(id)){
                byte[] existing=android.util.Base64.decode(txtYerelCoz(context,ring.getString(id)),2);
                try{if(!MessageDigest.isEqual(existing,material))throw new SecurityException("HKEY anahtar kimligi cakismasi");}
                finally{Arrays.fill(existing,(byte)0);}
              }else{
                if(ring.length()+materials.size()>=100)throw new IOException("Anahtar arsivi sinirina ulasildi");
                materials.add(material);ids.add(id);material=null;
              }
              if(material!=null)Arrays.fill(material,(byte)0);
            }
            for(int k=0;k<materials.size();k++)
              ring.put(ids.get(k),txtYerelSifrele(context,android.util.Base64.encodeToString(materials.get(k),2)));
            if(!ring.has(currentId))throw new SecurityException("HKEY etkin anahtari pakette bulunamadi");
            if(!p.edit().putString("backupDataKeyRing",ring.toString()).putString("backupDataKeyId",currentId)
              .putInt("backupDataKeyVersion",1).putString("lastHkeyKeyId",currentId)
              .putInt("lastHkeyKeyCount",keys.length()).putLong("lastHkeyImportAt",System.currentTimeMillis()).commit())
              throw new IOException("HKEY anahtar arsivi kaydedilemedi");
            return currentId;
          }finally{for(byte[] material:materials)Arrays.fill(material,(byte)0);}
        }finally{Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);Arrays.fill(data,(byte)0);if(payload!=null)Arrays.fill(payload,(byte)0);}
      }
      if(paketMetni.startsWith("HAYDUTLAR-HKEY-1")){
        String[] lines=paketMetni.split("\\r?\\n");
        if(lines.length!=11||!"1".equals(txtAlan(lines,"KEY_VERSION="))||
          !"PBKDF2-HMAC-SHA256".equals(txtAlan(lines,"KDF="))||
          !"AES-256-GCM".equals(txtAlan(lines,"CIPHER="))||!"600000".equals(txtAlan(lines,"ITERATIONS=")))return "";
        String keyId=txtAlan(lines,"KEY_ID=");if(!keyId.matches("[A-Fa-f0-9-]{16,64}"))return "";
        byte[] salt=android.util.Base64.decode(txtAlan(lines,"SALT="),2);
        byte[] iv=android.util.Base64.decode(txtAlan(lines,"IV="),2);
        byte[] data=android.util.Base64.decode(txtAlan(lines,"DATA="),2);
        try{
          if(salt.length!=16||iv.length!=12||data.length!=48)return "";
          parola=kurtarmaParolasi.toCharArray();wrapBytes=pbkdf2HmacSha256(parola,salt,600000,256);
          Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.DECRYPT_MODE,new SecretKeySpec(wrapBytes,"AES"),new GCMParameterSpec(128,iv));
          cp.updateAAD(("HAYDUTLAR-HKEY-1|"+keyId+"|1|AES-256-GCM|PBKDF2-HMAC-SHA256|600000").getBytes("UTF-8"));
          raw=cp.doFinal(data);if(raw.length!=32)return "";
          otomatikYedekAnahtariniKaydet(context,keyId,raw,!context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).contains("backupDataKeyId"));
          return keyId;
        }finally{Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);Arrays.fill(data,(byte)0);}
      }
      if(Build.VERSION.SDK_INT<23)return "";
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
      String alias=guvenliEtiket(j.optString("name",j.optString("NAME","")));
      if(alias.length()==0 || anahtarTakmaAdiRezerveMi(alias) || androidKeyStore().containsAlias(alias)) return "";
      int iterations=j.optInt("iterations",j.optInt("ITERATIONS",210000));
      if(iterations<100000 || iterations>1000000) return "";
      byte[] salt=android.util.Base64.decode(j.optString("salt",j.optString("SALT","")),0);
      byte[] iv=android.util.Base64.decode(j.optString("iv",j.optString("IV","")),0);
      byte[] encrypted=android.util.Base64.decode(j.optString("key",j.optString("KEY","")),0);
      if(salt.length!=16 || iv.length!=12 || encrypted.length!=48) return "";
      parola=kurtarmaParolasi.toCharArray();
      wrapBytes=pbkdf2HmacSha256(parola,salt,iterations,256);
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(wrapBytes,"AES"),new GCMParameterSpec(128,iv));
      raw=c.doFinal(encrypted);
      if(raw.length!=32) return "";
      KeyProtection protection=new KeyProtection.Builder(KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setRandomizedEncryptionRequired(true).build();
      KeyStore ks=androidKeyStore();
      ks.setEntry(alias,new KeyStore.SecretKeyEntry(new SecretKeySpec(raw,"AES")),protection);
      return alias;
    }catch(Exception e){return "";}
    finally{if(raw!=null)Arrays.fill(raw,(byte)0);if(wrapBytes!=null)Arrays.fill(wrapBytes,(byte)0);
      if(parola!=null)Arrays.fill(parola,'\0');if(spec!=null)spec.clearPassword();}
  }
  @SimpleFunction(description="Ekran kilidi, hata ayıklama ve güvenlik yamasının tarihsel güncelliği gibi yerel göstergeleri puanlar; donanım veya sistem bütünlüğü sertifikası değildir.")
  public String CihazGuvenlikPuaniniGetir() {
    int score=100; JSONArray issues=new JSONArray(); String yama=Build.VERSION.SDK_INT>=23?Build.VERSION.SECURITY_PATCH:"";
    try {
      android.app.KeyguardManager km=(android.app.KeyguardManager)context.getSystemService(Context.KEYGUARD_SERVICE);
      boolean lock=km!=null&&(Build.VERSION.SDK_INT>=23?km.isDeviceSecure():km.isKeyguardSecure());
      if(!lock){score-=35;issues.put("Ekran kilidi guclu degil");}
      if(yama==null||!yama.matches("\\d{4}-\\d{2}-\\d{2}")){score-=15;issues.put("Guvenlik yama tarihi okunamadi");}
      else {
        java.text.SimpleDateFormat df=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT);df.setLenient(false);
        java.util.Date patch=df.parse(yama);long age=System.currentTimeMillis()-patch.getTime();long days=age/(24L*60L*60L*1000L);
        if(age<0){score-=10;issues.put("Guvenlik yama tarihi gelecekte gorunuyor");}
        else if(days>365){score-=35;issues.put("Guvenlik yamasi 365 gunden eski");}
        else if(days>180){score-=25;issues.put("Guvenlik yamasi 180 gunden eski");}
        else if(days>90){score-=15;issues.put("Guvenlik yamasi 90 gunden eski");}
        else if(days>60){score-=8;issues.put("Guvenlik yamasi 60 gunden eski");}
      }
      int adb=Settings.Global.getInt(context.getContentResolver(),Settings.Global.ADB_ENABLED,0);
      if(adb==1){score-=15;issues.put("USB hata ayiklama acik");}
      int dev=Settings.Global.getInt(context.getContentResolver(),Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,0);
      if(dev==1){score-=5;issues.put("Gelistirici secenekleri acik");}
    } catch(Exception e){score-=10;issues.put("Bazi guvenlik kontrolleri okunamadi");}
    try { JSONObject j=new JSONObject(); j.put("puan",Math.max(0,score)); j.put("kontrol","yerel_gostergeler"); j.put("uyarilar",issues); j.put("yama",yama); j.put("android",Build.VERSION.SDK_INT); j.put("sertifika",false); return jsonMetniniDuzYaziyaCevir(j.toString()); }
    catch(Exception e){return "PUAN: 0";}
  }
  @SimpleFunction(description="Bu cihazda yerel oturum kaydı açar; sunucu kimlik doğrulaması veya başka cihazdan oturum kapatma yapmaz. En fazla 50 kayıt ve 30 günlük geçmiş tutulur.")
  public synchronized String GuvenliOturumBaslat(String kullaniciKimligi,String cihazEtiketi) {
    try {
      if(kullaniciKimligi==null || kullaniciKimligi.trim().length()==0 || kullaniciKimligi.length()>256 || (cihazEtiketi!=null&&cihazEtiketi.length()>128)) return "";
      String id=UUID.randomUUID().toString();
      SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("sessions","[]")), b=new JSONArray();
      long now=System.currentTimeMillis(),cutoff=now-30L*24L*60L*60L*1000L;
      for(int i=0;i<a.length();i++){JSONObject old=a.optJSONObject(i);if(old!=null&&old.optLong("created",0)>=cutoff)b.put(old);}
      JSONObject j=new JSONObject();
      j.put("id",id); j.put("user",kullaniciKimligi.trim()); j.put("device",cihazEtiketi==null?"":cihazEtiketi.trim());
      j.put("created",now); j.put("active",true); j.put("fingerprint",CihazKimlikParmakIziniGetir("haydutlar_device_identity"));
      b.put(j);
      while(b.length()>50)b.remove(0);
      if(!p.edit().putString("sessions",b.toString()).commit())return "";
      return id;
    } catch(Exception e){return "";}
  }
    @SimpleFunction(description="Bu cihazda saklanan yerel oturum kayıtlarını listeler; sunucu oturumlarını göstermez. 30 günden eski kayıtları listeden çıkarır.")
  public synchronized String GuvenliOturumlariGetir(){
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("sessions","[]")),b=new JSONArray();
      long cutoff=System.currentTimeMillis()-30L*24L*60L*60L*1000L;
      for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null&&j.optLong("created",0)>=cutoff)b.put(j);}
      while(b.length()>50)b.remove(0);
      p.edit().putString("sessions",b.toString()).apply();
      return jsonMetniniDuzYaziyaCevir(b.toString());
    }catch(Exception e){return "[]";}
  }
  private boolean GuvenliOturumuSonlandirSonuc(String oturumKimligi){
    try { SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE); JSONArray a=new JSONArray(p.getString("sessions","[]")); JSONArray b=new JSONArray(); boolean found=false;
      for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i); if(j.optString("id").equals(oturumKimligi)){j.put("active",false);j.put("ended",System.currentTimeMillis());found=true;} b.put(j);}
      boolean saved=p.edit().putString("sessions",b.toString()).commit(); return found&&saved;
    }catch(Exception e){return false;}
  }

  @SimpleFunction(description="Yalnızca bu cihazdaki belirtilen yerel oturum kaydını sonlandırır; sunucu oturumlarını etkilemez.")
  public void GuvenliOturumuSonlandir(String oturumKimligi) {
    boolean sonuc = GuvenliOturumuSonlandirSonuc(oturumKimligi);
    IslemSonucu("GuvenliOturumuSonlandir", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  @SimpleFunction(description="Bu cihazda saklanan tüm yerel oturum kayıtlarını sonlandırır; sunucu oturumlarını etkilemez.")
  public int TumGuvenliOturumlariSonlandir(){
    try { SharedPreferences p=context.getSharedPreferences("haydutlar_secure_sessions",Context.MODE_PRIVATE); JSONArray a=new JSONArray(p.getString("sessions","[]")); int n=0;
      for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);if(j.optBoolean("active",false)){j.put("active",false);j.put("ended",System.currentTimeMillis());n++;}}
      if(!p.edit().putString("sessions",a.toString()).commit())return 0; return n;
    }catch(Exception e){return 0;}
  }
  @SimpleFunction(description="Verinin SHA-256 özetini hesaplar ve beklenen özetle karşılaştırır.")
  public boolean VeriSHA256Dogrula(String veri,String beklenenSHA256){
    try {String actual=hexDizisi(MessageDigest.getInstance("SHA-256").digest((veri==null?"":veri).getBytes("UTF-8")));
      return actual.equalsIgnoreCase(beklenenSHA256==null?"":beklenenSHA256.trim());}catch(Exception e){return false;}
  }
  @SimpleFunction(description="Tek kullanımlık Keystore AES anahtarı oluşturur ve takma adını verir.")
  public String TekKullanimlikAnahtarOlustur(){
    if(Build.VERSION.SDK_INT<23)return "";
    String alias="haydut_one_"+UUID.randomUUID().toString().replace("-","");
    try{
      KeyStore ks=androidKeyStore();if(ks.containsAlias(alias))return "";
      aesAnahtariOlustur(alias);
      if(!ks.containsAlias(alias)||!tekKullanimlikAnahtarKaydet(alias)){if(ks.containsAlias(alias))ks.deleteEntry(alias);return "";}
      return alias;
    }catch(Exception e){return "";}
  }
  @SimpleFunction(description="Tek kullanımlık anahtarla şifreler ve işlem sonunda anahtarı siler. Bu işlemden sonra şifreli veri çözülemez; geri alma bloğu bulunmaz.")
  public String TekKullanimlikSifreleVeSil(String anahtarAdi,String veri){
    try {
      if(anahtarAdi==null||!anahtarAdi.matches("haydut_one_[a-fA-F0-9]{32}")||!tekKullanimlikAnahtarKayitliMi(anahtarAdi))return "";
      KeyStore ks=androidKeyStore();if(!ks.containsAlias(anahtarAdi))return "";
      String out=aesSifrele(anahtarAdi,veri);
      if(out.length()==0)return "";
      ks.deleteEntry(anahtarAdi);
      if(ks.containsAlias(anahtarAdi))return "";
      if(!tekKullanimlikAnahtarKaydiniSil(anahtarAdi))android.util.Log.w("HaydutlarChat","Tek kullanimlik anahtar kaydi temizlenemedi");
      return out;
    }catch(Exception e){return "";}
  }
  private boolean GuvenliDosyaVeAnahtarSilSonuc(String goreliYol,String anahtarAdi){
    boolean fileOk=true,keyOk=true;
    try{
      File f=guvenliDosya(goreliYol);
      if(f.exists()){
        RandomAccessFile r=new RandomAccessFile(f,"rw");
        try{byte[] z=new byte[8192];long left=f.length();while(left>0){int n=(int)Math.min(z.length,left);r.write(z,0,n);left-=n;}r.getFD().sync();}
        finally{r.close();}
        fileOk=f.delete();
      }
    }catch(Exception e){fileOk=false;android.util.Log.e("HaydutlarChat","Guvenli dosya silme basarisiz",e);}
    if(anahtarAdi!=null&&anahtarAdi.length()>0){
      if(!fileOk||!anahtarAdi.matches("haydut_one_[a-fA-F0-9]{32}")||!tekKullanimlikAnahtarKayitliMi(anahtarAdi)){
        keyOk=false;
      }else{
        try{
          KeyStore ks=androidKeyStore();if(ks.containsAlias(anahtarAdi))ks.deleteEntry(anahtarAdi);
          if(ks.containsAlias(anahtarAdi))keyOk=false;
          else if(!tekKullanimlikAnahtarKaydiniSil(anahtarAdi))keyOk=false;
        }catch(Exception e){keyOk=false;android.util.Log.e("HaydutlarChat","Tek kullanimlik anahtar silinemedi",e);}
      }
    }
    return fileOk&&keyOk;
  }

  @SimpleFunction(description="Uygulamaya özel dosyayı ve yalnızca bu uzantının tek kullanımlık haydut_one_ anahtarını siler. Diğer Keystore anahtarları korunur; fiziksel flash bellek hücrelerinin silinmesi garanti edilmez.")
  public void GuvenliDosyaVeAnahtarSil(String goreliYol,String anahtarAdi) {
    boolean sonuc = GuvenliDosyaVeAnahtarSilSonuc(goreliYol, anahtarAdi);
    IslemSonucu("GuvenliDosyaVeAnahtarSil", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }


  // .HCA YEDEKLEME YONETICISI EK BLOKLARI. .HCB AKISINA DOKUNMAZ.
  private static byte[] gzipBytes(byte[] in) throws IOException {return gzipBytes(in,6);}
  private static byte[] gzipBytes(byte[] in,int level) throws IOException {
    int safeLevel=Math.max(1,Math.min(9,level));ByteArrayOutputStream b=new ByteArrayOutputStream();
    GZIPOutputStream g=new GZIPOutputStream(b){ { def.setLevel(safeLevel); } };
    try{g.write(in);}finally{g.close();}return b.toByteArray();
  }
  private static byte[] gunzipBytes(byte[] in,long limit) throws IOException {
    GZIPInputStream g=new GZIPInputStream(new ByteArrayInputStream(in)); ByteArrayOutputStream b=new ByteArrayOutputStream();
    try { byte[] buf=new byte[8192]; int n; while((n=g.read(buf))!=-1){if(b.size()+n>limit)throw new IOException("Acik veri boyut sinirini asti");b.write(buf,0,n);} }
    finally {g.close();} return b.toByteArray();
  }
  private static byte[] zstdBytes(byte[] in)throws IOException{return zstdBytes(in,3);}
  private static byte[] zstdBytes(byte[] in,int level)throws IOException{
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    com.github.luben.zstd.ZstdOutputStream z=new com.github.luben.zstd.ZstdOutputStream(out);
    try{z.setLevel(Math.max(1,Math.min(9,level)));z.write(in);z.flush();}
    finally{z.close();}
    return out.toByteArray();
  }
  private static byte[] unzstdBytes(byte[] in,long limit)throws IOException{
    com.github.luben.zstd.ZstdInputStream z=new com.github.luben.zstd.ZstdInputStream(new ByteArrayInputStream(in));
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    try{
      byte[] buffer=new byte[8192];int n;
      while((n=z.read(buffer))!=-1){
        if((long)out.size()+n>limit)throw new IOException("Zstandard acilmis veri boyut sinirini asti");
        out.write(buffer,0,n);
      }
    }finally{z.close();}
    return out.toByteArray();
  }

  private boolean OtomatikYedeklemeTakvimiAyarlaSonuc(String takvim){
    if(takvim==null)return false;
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      JSONObject cfg;String type;
      if(takvim.trim().startsWith("{")){
        cfg=new JSONObject(takvim);type=cfg.optString("tur","gunluk").toLowerCase(Locale.ROOT);
        String start=cfg.optString("baslangicTarihi",""),end=cfg.optString("bitisTarihi","");
        if(start.length()>0&&otomatikTakvimTarihleriniCoz(start,false)==0L)return false;
        if(end.length()>0&&otomatikTakvimTarihleriniCoz(end,true)==0L)return false;
        if(start.length()>0&&end.length()>0&&otomatikTakvimTarihleriniCoz(start,false)>otomatikTakvimTarihleriniCoz(end,true))return false;
        if("haftalik".equals(type)||"haftalık".equals(type)){
          JSONArray days=cfg.optJSONArray("haftaninGunleri");if(days==null||days.length()==0)return false;
          HashSet<Integer> uniqueDays=new HashSet<Integer>();
          for(int i=0;i<days.length();i++){int day=days.optInt(i,0);if(day<1||day>7||!uniqueDays.add(day))return false;}
        }
        if("aylik".equals(type)||"aylık".equals(type)){int day=cfg.optInt("ayinGunu",1);if(day<1||day>31)return false;}
      }else{type=takvim.trim().toLowerCase(Locale.ROOT);cfg=new JSONObject();}
      if(!"gunluk".equals(type)&&!"günlük".equals(type)&&!"haftalik".equals(type)&&
          !"haftalık".equals(type)&&!"aylik".equals(type)&&!"aylık".equals(type))return false;
      String oldType=p.getString("scheduleType","gunluk"),oldConfig=p.getString("calendarConfig","{}");
      long oldNext=p.getLong("nextScheduledAt",0L);
      String oldDeferredState=p.getString("deferredBackupState","");
      if(!p.edit().putString("scheduleType",type).putString("calendarConfig",cfg.toString())
          .remove("nextScheduledAt").remove("deferredBackupState").commit())return false;
      if(!p.getBoolean("enabled",false)||otomatikYedekIsiniPlanla(context,p.getInt("interval",1440)))return true;
      SharedPreferences.Editor rollback=p.edit().putString("scheduleType",oldType)
        .putString("calendarConfig",oldConfig).putLong("nextScheduledAt",oldNext);
      if(oldDeferredState.length()>0)rollback.putString("deferredBackupState",oldDeferredState);
      else rollback.remove("deferredBackupState");
      rollback.commit();
      otomatikYedekEskiZamanlamayiGeriKur(context,oldNext);
      return false;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Otomatik yedek takvimi kaydedilemedi",e);return false;}
  }
  @SimpleFunction(description="Günlük, haftalık veya aylık otomatik yedekleme takvimini sihirbazla ayarlar. Başlangıç/bitiş tarihi, haftalık günler ve aylık gün seçilebilir. Takvim kalıcı kaydedilir; otomatik yedekleme açıksa yeni takvime göre zamanlama yenilenir. İptalde önceki ayar korunur ve sonuç OtomatikYedeklemeTakvimiHazirlandi olayında bildirilir.")
  public void OtomatikYedeklemeTakvimiAyarla(){
    final SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    final String saved=p.getString("calendarConfig","{}");
    try{
      OtomatikYedeklemeSecicisi.takvimSec((Activity)form,saved,
        new OtomatikYedeklemeSecicisi.TakvimDinleyici(){
          @Override public void secildi(String takvimMetni){
            boolean ok=OtomatikYedeklemeTakvimiAyarlaSonuc(takvimMetni);
            String type="",start="",end="";
            try{JSONObject cfg=new JSONObject(takvimMetni);type=cfg.optString("tur","gunluk");start=cfg.optString("baslangicTarihi","");end=cfg.optString("bitisTarihi","");}catch(Exception ignored){}
            String message=ok?"Otomatik yedekleme takvimi kaydedildi.":"Takvim kaydedilemedi; önceki geçerli takvim korundu.";
            OtomatikYedeklemeTakvimiHazirlandi(ok,type,start,end,message);
            IslemSonucu("OtomatikYedeklemeTakvimiAyarla",ok,message);
          }
          @Override public void iptalEdildi(String message){OtomatikYedeklemeTakvimiHazirlandi(false,"","","",message);}
        });
    }catch(Exception e){
      String message="Takvim seçicisi açılamadı: "+(e.getMessage()==null?"bilinmeyen hata":e.getMessage());
      OtomatikYedeklemeTakvimiHazirlandi(false,"","","",message);
      IslemSonucu("OtomatikYedeklemeTakvimiAyarla",false,message);
    }
  }

  @SimpleEvent(description="06 numaralı takvim sihirbazının sonucunu bildirir.")
  public void OtomatikYedeklemeTakvimiHazirlandi(boolean basarili,String tekrarTuru,String baslangicTarihi,String bitisTarihi,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeTakvimiHazirlandi",basarili,tekrarTuru,baslangicTarihi,bitisTarihi,mesaj);
  }
  private boolean OtomatikYedeklemeDegisiklikVarsaGuncelleSonuc(String veri){
    synchronized(hcaIslemKilidi){
    try{
      String v=firebaseMetniniNormalizeEt(veri==null?"":veri);
      JSONObject current=otomatikKategoriHashleri(v);
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      JSONObject previous=new JSONObject(p.getString("categoryHashes","{}"));
      JSONArray changes=new JSONArray();
      java.util.Iterator<String> it=current.keys();
      while(it.hasNext()){
        String category=it.next();String now=current.optString(category,"");
        String old=previous.optString(category,"");
        if(!now.equals(old)){
          JSONObject change=new JSONObject();change.put("kategori",category);
          change.put("degisiklikTuru",old.length()==0?"IlkKayit":"Degisti");
          change.put("oncekiHash",old);change.put("yeniHash",now);changes.put(change);
        }
      }
      // A category that existed in the previous snapshot but is absent now is a deletion,
      // not an unchanged category. Record it so category removal triggers the update path.
      it=previous.keys();
      while(it.hasNext()){
        String category=it.next();
        if(!current.has(category)){
          JSONObject change=new JSONObject();change.put("kategori",category);
          change.put("degisiklikTuru","KategoriSilindi");
          change.put("oncekiHash",previous.optString(category,""));change.put("yeniHash","");
          changes.put(change);
        }
      }
      boolean changed=changes.length()>0||!p.contains("lastInputHash");
      JSONObject check=new JSONObject();check.put("islemID",UUID.randomUUID().toString());
      check.put("kontrolZamani",System.currentTimeMillis());check.put("degisiklikVar",changed);
      check.put("kategoriDegisiklikleri",changes);
      check.put("durum",changed?"DegisiklikBulundu":"DegisiklikYok");
      if(!changed){
        check.put("kayitBazliFarklar",new JSONObject().put("karsilastirilabilir",true)
          .put("eklenenKayitSayisi",0).put("degisenKayitSayisi",0).put("silinenKayitSayisi",0)
          .put("degismeyenKayitSayisi",0));
        check.put("basarili",true);
        return p.edit().putString("lastChangeCheck",check.toString()).commit();
      }
      try{if(p.contains("lastInputHash"))check.put("kayitBazliFarklar",otomatikJsonKarsilastir(txtYedekOnbellekGetir(context),v));
        else check.put("kayitBazliFarklar",new JSONObject().put("karsilastirilabilir",false));}
      catch(Exception diffError){check.put("kayitBazliFarklar",new JSONObject().put("karsilastirilabilir",false));}
      boolean updated=OtomatikYedeklemeVerisiniGuncelleSonuc(v);
      check.put("durum",updated?"GuncellemeTamamlandi":"GuncellemeBasarisiz");
      check.put("basarili",updated);
      check.put("kuyrugaEklenenSayisi",updated?context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE)
        .getInt("lastOperationProcessedCount",0):0);
      SharedPreferences.Editor resultEdit=p.edit().putString("lastChangeCheck",check.toString());
      resultEdit.commit();
      return updated;
    }catch(Exception e){return false;}
  
    }
  }

  @SimpleEvent(description="Altı veri kategorisindeki değişiklik kontrolünün sonucunu ve 10. bloğa aktarılan kayıt sayılarını bildirir.")
  public void OtomatikYedeklemeDegisiklikKontrolSonucu(boolean basarili,boolean degisiklikVar,String islemID,
      int yeniKayitSayisi,int degisenKayitSayisi,int silinenKayitSayisi,int kuyrugaEklenenSayisi,
      int bekleyenKayitSayisi,int basarisizKayitSayisi,String durum,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeDegisiklikKontrolSonucu",basarili,degisiklikVar,islemID,
      yeniKayitSayisi,degisenKayitSayisi,silinenKayitSayisi,kuyrugaEklenenSayisi,bekleyenKayitSayisi,
      basarisizKayitSayisi,durum,hataKodu,mesaj);
  }

  @SimpleFunction(description="Kodular uygulamasinin gonderdigi guncel veri anlik goruntusunu onceki sifreli yerel snapshot ile karsilastirir; yalnizca degisen kategori ve kayitlari yerel WAL altyapisina aktarir.")
  public void OtomatikYedeklemeDegisiklikVarsaGuncelle(final String veri) {
    try{
      otomatikVeriGuncellemeExecutor.execute(new Runnable(){public void run(){
        boolean sonuc=OtomatikYedeklemeDegisiklikVarsaGuncelleSonuc(veri);
        SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
        JSONObject check=new JSONObject();
        try{check=new JSONObject(p.getString("lastChangeCheck","{}"));}catch(Exception ignored){}
        JSONObject diff=check.optJSONObject("kayitBazliFarklar");
        boolean comparable=diff!=null&&diff.optBoolean("karsilastirilabilir",false);
        int yeni=comparable?diff.optInt("eklenenKayitSayisi",-1):-1;
        int degisen=comparable?diff.optInt("degisenKayitSayisi",-1):-1;
        int silinen=comparable?diff.optInt("silinenKayitSayisi",-1):-1;
        boolean changed=check.optBoolean("degisiklikVar",false);
        int queued=changed?p.getInt("lastOperationProcessedCount",0):0;
        int pending=p.getInt("pendingCount",0),failed=p.getInt("failedCount",0);
        String status=check.optString("durum",sonuc?"Tamamlandi":"Hata");
        String error=sonuc?"":p.getString("lastErrorCode","CHANGE_CHECK_FAILED");
        String message=sonuc?(changed?"Değişiklikler denetlendi ve yerel güncelleme tamamlandı.":"Değişiklik bulunmadı; veri deposu değiştirilmedi.")
          :p.getString("lastError","Değişiklik kontrolü veya yerel güncelleme başarısız oldu.");
        final boolean ok=sonuc,hasChanges=changed;final String id=check.optString("islemID","");
        final int newCount=yeni,changedCount=degisen,deletedCount=silinen,queuedCount=queued,pendingCount=pending,failedCount=failed;
        final String finalStatus=status,finalError=error,finalMessage=message;
        try{form.runOnUiThread(new Runnable(){public void run(){
          OtomatikYedeklemeDegisiklikKontrolSonucu(ok,hasChanges,id,newCount,changedCount,deletedCount,
            queuedCount,pendingCount,failedCount,finalStatus,finalError,finalMessage);
          IslemSonucu("OtomatikYedeklemeDegisiklikVarsaGuncelle",ok,finalMessage);
        }});}catch(Exception e){android.util.Log.w("HaydutlarChat","Degisiklik kontrol sonucu UI olayina aktarilamadi",e);}
      }});
    }catch(Exception e){IslemSonucu("OtomatikYedeklemeDegisiklikVarsaGuncelle",false,"Arka plan degisiklik kuyrugu baslatilamadi.");}
  }
  // V3 chunk envelope: bounded per-part buffers, authenticated by SHA-256 and resumable checkpoint metadata.
  private static int otoSikistirmaDilimSonu(String input,int start,int size){
    int end=Math.min(input.length(),start+size);
    if(end<input.length()&&end>start&&Character.isHighSurrogate(input.charAt(end-1))&&Character.isLowSurrogate(input.charAt(end)))end--;
    return end;
  }
  private int otoSikistirmaDilimBoyutu(){
    int size=262144;
    try{
      android.app.ActivityManager am=(android.app.ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
      if(am!=null){android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(mi);
        if(mi.availMem<192L*1024L*1024L)size=32768;else if(mi.availMem<384L*1024L*1024L)size=65536;}
      Intent battery=context.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
      if(battery!=null){int level=battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,-1);
        int scale=battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE,-1);
        int status=battery.getIntExtra(android.os.BatteryManager.EXTRA_STATUS,-1);
        boolean charging=status==android.os.BatteryManager.BATTERY_STATUS_CHARGING||status==android.os.BatteryManager.BATTERY_STATUS_FULL;
        if(!charging&&level>=0&&scale>0&&level*100/scale<15)size=Math.min(size,32768);}
      if(Build.VERSION.SDK_INT>=29){android.os.PowerManager pm=(android.os.PowerManager)context.getSystemService(Context.POWER_SERVICE);
        if(pm!=null&&pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE)size=Math.min(size,32768);}
    }catch(Exception ignored){}
    return Math.max(32768,Math.min(262144,size));
  }
  private static byte[] otoSikistirmaAc(String algorithm,byte[] data,long limit)throws Exception{
    if("GZIP".equals(algorithm))return gunzipBytes(data,limit);
    if("ZSTD".equals(algorithm))return unzstdBytes(data,limit);
    throw new IOException("Desteklenmeyen sıkıştırma algoritması");
  }
  private static void otoSikistirmaGeciciTemizle(File dir){
    if(dir==null||!dir.isDirectory())return;File[] files=dir.listFiles();
    if(files!=null)for(File f:files)if(f.isFile())f.delete();dir.delete();
  }
  private static final String OTO_COMPRESSED_FILE_MAGIC="HDCMP001";
  private String otoSikistirmaDosyaOlustur(String kaynakYolu,String algoritma,int level){
    long started=System.currentTimeMillis();
    File checkpointDir=null,temp=null;InputStream in=null;FileOutputStream rawOut=null;DataOutputStream out=null;
    byte[] buffer=null,part=null,gzip=null,zstd=null,compressed=null;
    try{
      String requested=algoritma==null?"AUTO":algoritma.trim().toUpperCase(Locale.US);
      if(!"AUTO".equals(requested)&&!"GZIP".equals(requested)&&!"ZSTD".equals(requested))throw new IOException("Desteklenmeyen sıkıştırma algoritması");
      if(level<1||level>9)throw new IOException("Sıkıştırma seviyesi 1-9 arasında olmalı");
      int chunkSize=Math.max(32768,Math.min(262144,otoSikistirmaDilimBoyutu()));
      MessageDigest sourceDigest=MessageDigest.getInstance("SHA-256");long sourceSize=0L;
      in=dosyaYolundanAkisAc(context,kaynakYolu);if(in==null)throw new IOException("Kaynak dosya açılamadı");
      byte[] scan=new byte[32768];int n;
      while((n=in.read(scan))!=-1){sourceSize+=n;if(sourceSize>64L*1024L*1024L)throw new IOException("Kaynak dosya 64 MB sınırını aşıyor");sourceDigest.update(scan,0,n);}
      in.close();in=null;Arrays.fill(scan,(byte)0);String sourceHash=hexDizisi(sourceDigest.digest());
      String keyId=otomatikYedekAnahtarKimligi(context,true);
      checkpointDir=new File(context.getFilesDir(),"haydutlar_compress_file_"+sourceHash.substring(0,24)+"_"+requested.toLowerCase(Locale.US)+"_"+level);
      if(!checkpointDir.exists()&&!checkpointDir.mkdirs())throw new IOException("Sıkıştırma kontrol noktası klasörü oluşturulamadı");
      JSONArray chunkMeta=new JSONArray();ArrayList<File> chunkFiles=new ArrayList<File>();
      MessageDigest secondDigest=MessageDigest.getInstance("SHA-256");long readTotal=0L,compressedTotal=0L;int index=0;
      in=dosyaYolundanAkisAc(context,kaynakYolu);if(in==null)throw new IOException("Kaynak dosya ikinci okumada açılamadı");
      buffer=new byte[chunkSize];
      while(true){
        int len=0;
        while(len<buffer.length&&(n=in.read(buffer,len,buffer.length-len))!=-1)len+=n;
        if(len==0)break;
        part=Arrays.copyOf(buffer,len);readTotal+=len;secondDigest.update(part);
        String partHash=sha256Hex(part);
        File chunkFile=new File(checkpointDir,String.format(Locale.US,"chunk_%06d.json",index));
        JSONObject record=null;boolean reused=false;
        if(chunkFile.isFile())try{
          JSONObject saved=new JSONObject(dosyaOkuSinirli(chunkFile,2L*1024L*1024L));
          if(partHash.equals(saved.optString("sha256",""))&&saved.optLong("originalSize",-1L)==len&&
              keyId.equals(saved.optString("keyId",""))){
            String savedCipherText=saved.getString("stored");
            if(!savedCipherText.startsWith("HAYDUTLAR-AUTO-CHUNK-2\nKEY_ID="+keyId+"\n"))throw new IOException("Checkpoint anahtar kimliği uyuşmuyor");
            byte[] savedCompressed=otomatikChunkAc(context,savedCipherText);
            if(savedCompressed.length!=saved.optLong("compressedSize",-1L))throw new IOException("Checkpoint sıkıştırılmış boyutu uyuşmuyor");
            byte[] restored=otoSikistirmaAc(saved.optString("algorithm",""),savedCompressed,len);
            try{reused=restored.length==len&&sha256Hex(restored).equals(partHash);if(reused)record=saved;}
            finally{Arrays.fill(savedCompressed,(byte)0);Arrays.fill(restored,(byte)0);}
          }
        }catch(Exception invalidCheckpoint){reused=false;record=null;}
        if(!reused){
          String chosen="";gzip=null;zstd=null;compressed=null;
          if("AUTO".equals(requested)||"GZIP".equals(requested)){gzip=gzipBytes(part,level);compressed=gzip;chosen="GZIP";}
          if("AUTO".equals(requested)||"ZSTD".equals(requested))try{
            zstd=zstdBytes(part,level);if(compressed==null||zstd.length<compressed.length){compressed=zstd;chosen="ZSTD";}
          }catch(Exception zstdError){if(compressed==null)throw zstdError;}
          if(compressed==null)throw new IOException("Sıkıştırma çıktısı oluşturulamadı");
          byte[] check=otoSikistirmaAc(chosen,compressed,len);
          try{if(!sha256Hex(check).equals(partHash))throw new IOException("Sıkıştırma sonrası bütünlük doğrulanamadı");}
          finally{Arrays.fill(check,(byte)0);}
          String stored=otomatikChunkSifrele(context,keyId,compressed);
          record=new JSONObject();record.put("index",index);record.put("algorithm",chosen);
          record.put("originalSize",len);record.put("compressedSize",compressed.length);
          record.put("sha256",partHash);record.put("keyId",keyId);record.put("stored",stored);
          byte[] recordBytes=record.toString().getBytes("UTF-8");
          try{if(checkpointDir.getUsableSpace()<recordBytes.length+1024L*1024L)throw new IOException("Kontrol noktası için depolama alanı yetersiz");dosyayiAtomikYaz(chunkFile,recordBytes);}
          finally{Arrays.fill(recordBytes,(byte)0);}
        }
        String storedText=record.getString("stored");
        JSONObject meta=new JSONObject();meta.put("index",index);meta.put("algorithm",record.getString("algorithm"));
        meta.put("originalSize",len);meta.put("compressedSize",record.getLong("compressedSize"));
        meta.put("storedSize",storedText.getBytes("UTF-8").length);meta.put("sha256",partHash);
        chunkMeta.put(meta);chunkFiles.add(chunkFile);compressedTotal+=record.getLong("compressedSize");
        JSONObject checkpoint=new JSONObject();checkpoint.put("format","HAYDUTLAR-COMPRESS-FILE-CHECKPOINT-1");
        checkpoint.put("sourceSha256",sourceHash);checkpoint.put("sourceSize",sourceSize);
        checkpoint.put("requestedAlgorithm",requested);checkpoint.put("compressionLevel",level);
        checkpoint.put("chunkSize",chunkSize);checkpoint.put("completedChunks",index+1);
        checkpoint.put("keyId",keyId);checkpoint.put("updatedAt",System.currentTimeMillis());
        dosyayiAtomikYaz(new File(checkpointDir,"checkpoint.json"),checkpoint.toString().getBytes("UTF-8"));
        Arrays.fill(part,(byte)0);part=null;
        if(gzip!=null){Arrays.fill(gzip,(byte)0);gzip=null;}if(zstd!=null){Arrays.fill(zstd,(byte)0);zstd=null;}
        if(compressed!=null){Arrays.fill(compressed,(byte)0);compressed=null;}
        index++;
      }
      in.close();in=null;
      if(readTotal!=sourceSize||!sourceHash.equals(hexDizisi(secondDigest.digest())))throw new IOException("Kaynak sıkıştırma sırasında değişti");
      JSONObject metadata=new JSONObject();metadata.put("yedeklemeID",UUID.randomUUID().toString());
      metadata.put("formatSurumu",1);metadata.put("olusturulmaZamani",System.currentTimeMillis());
      metadata.put("kaynakDosyaAdi",new File(kaynakYolu).getName());
      JSONArray categories=new JSONArray();
      for(String name:new String[]{"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"})categories.put(name);
      metadata.put("kategoriler",categories);
      JSONObject manifest=new JSONObject();manifest.put("format","HAYDUTLAR-COMPRESSED-FILE-1");
      manifest.put("version",1);manifest.put("algorithm","CHUNKED");manifest.put("requestedAlgorithm",requested);
      manifest.put("compressionLevel",level);manifest.put("chunkSize",chunkSize);manifest.put("chunkCount",chunkMeta.length());
      manifest.put("originalSize",sourceSize);manifest.put("compressedSize",compressedTotal);
      manifest.put("sha256",sourceHash);manifest.put("keyId",keyId);manifest.put("metadata",metadata);
      manifest.put("chunks",chunkMeta);
      byte[] manifestBytes=manifest.toString().getBytes("UTF-8");
      if(manifestBytes.length>4L*1024L*1024L)throw new IOException("Sıkıştırma manifesti boyut sınırını aşıyor");
      temp=File.createTempFile("hdcmp_"," .tmp".trim(),context.getCacheDir());
      if(temp.getUsableSpace()<compressedTotal+1024L*1024L)throw new IOException("Nihai sıkıştırma dosyası için depolama alanı yetersiz");
      rawOut=new FileOutputStream(temp,false);out=new DataOutputStream(new BufferedOutputStream(rawOut));
      out.write(OTO_COMPRESSED_FILE_MAGIC.getBytes("US-ASCII"));out.writeInt(manifestBytes.length);out.write(manifestBytes);
      out.writeInt(chunkFiles.size());
      for(File cf:chunkFiles){
        JSONObject rec=new JSONObject(dosyaOkuSinirli(cf,2L*1024L*1024L));
        byte[] stored=rec.getString("stored").getBytes("UTF-8");
        try{if(stored.length>1024L*1024L)throw new IOException("Şifreli sıkıştırma parçası boyut sınırını aşıyor");out.writeInt(stored.length);out.write(stored);}
        finally{Arrays.fill(stored,(byte)0);}
      }
      out.flush();rawOut.getFD().sync();out.close();out=null;rawOut=null;Arrays.fill(manifestBytes,(byte)0);
      JSONObject verification=new JSONObject(otoSikistirmaDosyasiniAc(temp.getAbsolutePath()));
      if(!verification.optBoolean("basarili",false))throw new IOException("Geçici sıkıştırılmış dosya doğrulanamadı");
      String verifiedPath=verification.optString("dosyaYolu","");if(verifiedPath.length()>0&&!otomatikYedekDosyasiniSil(context,verifiedPath))
        android.util.Log.w("HaydutlarChat","Geçici doğrulama dosyası silinemedi");
      String targetPath;
      {File outputDir=otomatikOrtakYedekDizini(context);
        if(outputDir.getUsableSpace()<temp.length()+1024L*1024L)throw new IOException("Nihai yedek için hedef depolama alanı yetersiz");
        File target=new File(outputDir,"sikistirilmis_"+UUID.randomUUID().toString()+".hcz");dosyayiAtomikKopyala(temp,target,100L*1024L*1024L);targetPath=target.getAbsolutePath();}
      otoSikistirmaGeciciTemizle(checkpointDir);checkpointDir=null;
      long finalSize=otomatikYedekDosyaBoyutu(context,targetPath),duration=Math.max(0L,System.currentTimeMillis()-started);
      JSONObject report=new JSONObject();report.put("basarili",true);report.put("dosyaYolu",targetPath);
      report.put("orijinalBoyutBayt",sourceSize);report.put("sikistirilmisBoyutBayt",finalSize);
      report.put("tasarrufBayt",Math.max(0L,sourceSize-finalSize));
      report.put("tasarrufYuzdesi",sourceSize==0?0.0:Math.max(0.0,(sourceSize-finalSize)*100.0/sourceSize));
      report.put("sha256",sourceHash);report.put("yedeklemeID",metadata.getString("yedeklemeID"));report.put("anahtarKimligi",keyId);
      report.put("parcaSayisi",chunkMeta.length());report.put("sureMs",Math.max(0L,duration-System.currentTimeMillis()+0L));
      report.put("kategoriOzeti",categories);report.put("tamamlandi",true);report.put("hataKodu","");
      context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .putString("compressionFileLastStatus","Tamamlandi").putString("compressionFileLastPath",targetPath)
        .putString("compressionFileLastSha256",sourceHash).putLong("compressionFileLastSize",finalSize).commit();
      return report.toString();
    }catch(Exception e){
      android.util.Log.e("HaydutlarChat","Akışlı dosya sıkıştırma başarısız; kontrol noktaları korundu",e);
      try{context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .putString("compressionFileLastStatus","Basarisiz").putString("compressionFileLastError","COMPRESSION_FILE_FAILED").commit();}catch(Exception ignored){}
      return "";
    }finally{
      if(in!=null)try{in.close();}catch(Exception ignored){}
      if(out!=null)try{out.close();}catch(Exception ignored){}
      if(rawOut!=null)try{rawOut.close();}catch(Exception ignored){}
      if(buffer!=null)Arrays.fill(buffer,(byte)0);if(part!=null)Arrays.fill(part,(byte)0);
      if(gzip!=null)Arrays.fill(gzip,(byte)0);if(zstd!=null)Arrays.fill(zstd,(byte)0);
      if(compressed!=null)Arrays.fill(compressed,(byte)0);
      if(temp!=null&&temp.exists())temp.delete();
    }
  }
  private File otoSikistirmaOkumaCheckpointDizini(String operationId)throws Exception{
    String safeId=otomatikOkumaDosyaKimligi(operationId);
    File root=new File(context.getFilesDir(),"haydutlar_auto_read_chunks");
    if(!root.exists()&&!root.mkdirs())throw new IOException("CHECKPOINT_ROOT_CREATE_FAILED");
    File dir=new File(root,safeId);
    String rootPath=root.getCanonicalPath()+File.separator;
    if(!dir.getCanonicalPath().startsWith(rootPath))throw new SecurityException("CHECKPOINT_PATH_ESCAPE");
    if(!dir.exists()&&!dir.mkdirs())throw new IOException("CHECKPOINT_DIR_CREATE_FAILED");
    return dir;
  }
  private static File otoSikistirmaOkumaCheckpointDosyasi(File dir,int index){
    return new File(dir,String.format(Locale.US,"chunk_%06d.enc",index));
  }
  private static void otoSikistirmaCheckpointTemizle(File dir){
    if(dir==null||!dir.isDirectory())return;
    File[] files=dir.listFiles();
    if(files!=null)for(File file:files)if(file.isFile()&&file.getName().matches("chunk_[0-9]{6}\\.enc"))file.delete();
    dir.delete();
  }
  private static void otomatikOkumaCheckpointTemizle(Context c,String operationId){
    if(operationId==null||operationId.length()==0)return;
    try{
      String id=UUID.fromString(operationId).toString();
      File root=new File(c.getFilesDir(),"haydutlar_auto_read_chunks");
      File dir=new File(root,id);
      String rootPath=root.getCanonicalPath()+File.separator;
      if(dir.getCanonicalPath().startsWith(rootPath))otoSikistirmaCheckpointTemizle(dir);
    }catch(Exception ignored){}
  }
  private static void otoSikistirmaKaynakAtla(DataInputStream in,int length)throws IOException{
    int remaining=length;byte[] discard=new byte[8192];
    try{
      while(remaining>0){
        int n=in.read(discard,0,Math.min(discard.length,remaining));
        if(n<0)throw new EOFException("CHECKPOINT_SOURCE_TRUNCATED");
        remaining-=n;
      }
    }finally{Arrays.fill(discard,(byte)0);}
  }
  private boolean otoSikistirmaCheckpointDogrula(File dir,JSONArray chunks,int count){
    if(count<0||count>chunks.length())return false;
    for(int i=0;i<count;i++){
      File saved=otoSikistirmaOkumaCheckpointDosyasi(dir,i);String wrapped=null,encoded=null;byte[] raw=null;
      try{
        if(!saved.isFile()||saved.length()<=0L||saved.length()>1024L*1024L)return false;
        wrapped=dosyaOkuStatik(saved,1024L*1024L);
        encoded=txtYerelCoz(context,wrapped);
        raw=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
        JSONObject meta=chunks.getJSONObject(i);
        long expected=meta.optLong("originalSize",-1L);
        if(expected<0||expected>262144L||raw.length!=expected||
            !sha256Hex(raw).equals(meta.optString("sha256","")))return false;
      }catch(Exception invalid){return false;}
      finally{if(raw!=null)Arrays.fill(raw,(byte)0);wrapped=null;encoded=null;}
    }
    return true;
  }
  private String otoSikistirmaDosyasiniAc(String kaynakYolu){return otoSikistirmaDosyasiniAc(kaynakYolu,"");}
  private String otoSikistirmaDosyasiniAc(String kaynakYolu,String operationId){
    File temp=null,checkpointDir=null;InputStream raw=null;DataInputStream in=null;FileOutputStream out=null;
    byte[] manifestBytes=null,storedBytes=null,compressed=null,part=null,buffer=null;
    String sourceSha="";int checkpointChunks=0;
    boolean resumable=operationId!=null&&operationId.length()>0;
    try{
      raw=dosyaYolundanAkisAc(context,kaynakYolu);if(raw==null)throw new IOException("Sıkıştırılmış dosya açılamadı");
      in=new DataInputStream(new BufferedInputStream(raw));byte[] magic=new byte[8];in.readFully(magic);
      if(!OTO_COMPRESSED_FILE_MAGIC.equals(new String(magic,"US-ASCII")))throw new IOException("Sıkıştırılmış dosya biçimi tanınmıyor");
      int manifestLength=in.readInt();if(manifestLength<2||manifestLength>4L*1024L*1024L)throw new IOException("Manifest boyutu geçersiz");
      manifestBytes=new byte[manifestLength];in.readFully(manifestBytes);
      JSONObject manifest=new JSONObject(new String(manifestBytes,"UTF-8"));
      if(!"HAYDUTLAR-COMPRESSED-FILE-1".equals(manifest.optString("format"))||manifest.optInt("version",-1)!=1)
        throw new IOException("Desteklenmeyen sıkıştırılmış dosya sürümü");
      long expectedSize=manifest.optLong("originalSize",-1L);String expectedHash=manifest.optString("sha256","");
      String keyId=manifest.optString("keyId","");JSONArray chunks=manifest.getJSONArray("chunks");
      int count=in.readInt();if(expectedSize<0||expectedSize>64L*1024L*1024L||expectedHash.length()!=64||
        keyId.length()==0||count<0||count>4096||count!=chunks.length()||count!=manifest.optInt("chunkCount",-1))
        throw new IOException("Sıkıştırılmış dosya başlık alanları geçersiz");
      if(context.getCacheDir().getUsableSpace()<expectedSize+1024L*1024L)
        throw new IOException("Açma işlemi için uygulama özelindeki geçici alanda yeterli depolama yok");

      JSONObject operationState=null;
      if(resumable){
        sourceSha=otomatikYedekDosyaSha256(context,kaynakYolu);
        checkpointDir=otoSikistirmaOkumaCheckpointDizini(operationId);
        operationState=otomatikOkumaDurumunuOku(context,operationId);
        String previousSha=operationState.optString("decompressionSourceSha256","");
        int candidate=operationState.optInt("decompressionCheckpointChunks",0);
        if(sourceSha.equals(previousSha)&&candidate>0&&candidate<=count&&
            otoSikistirmaCheckpointDogrula(checkpointDir,chunks,candidate)){
          checkpointChunks=candidate;
        }else{
          otoSikistirmaCheckpointTemizle(checkpointDir);
          checkpointDir=otoSikistirmaOkumaCheckpointDizini(operationId);
          checkpointChunks=0;
        }
        operationState=otomatikOkumaDurumunuOku(context,operationId);
        operationState.put("decompressionSourceSha256",sourceSha);
        operationState.put("decompressionCheckpointChunks",checkpointChunks);
        operationState.put("decompressionCheckpointBytes",0L);
        operationState.put("decompressionCheckpointUpdatedAt",System.currentTimeMillis());
        operationState.put("decompressionCheckpointDurum",checkpointChunks>0?"GeriYukleniyor":"IlkCalisma");
        otomatikOkumaDurumunuYaz(context,operationState);
      }

      temp=File.createTempFile("hcz_restore_"," .tmp".trim(),context.getCacheDir());
      out=new FileOutputStream(temp,false);MessageDigest digest=MessageDigest.getInstance("SHA-256");
      long restoredTotal=0L;buffer=new byte[32768];
      for(int i=0;i<count;i++){
        if(resumable&&otomatikOkumaIptaliIsteniyor(operationId))
          throw new IOException("OPERATION_CANCELLED");
        JSONObject meta=chunks.getJSONObject(i);
        if(meta.optInt("index",-1)!=i)throw new IOException("Parça sırası bozuk");
        int storedLength=in.readInt();long expectedStored=meta.optLong("storedSize",-1L);
        if(storedLength<=0||storedLength>1024*1024||storedLength!=expectedStored)
          throw new IOException("Şifreli parça boyutu geçersiz");
        long rawSize=meta.optLong("originalSize",-1L);
        if(rawSize<0||rawSize>262144L)throw new IOException("Açılacak parça boyutu geçersiz");

        if(i<checkpointChunks){
          // The source archive hash was checked before resuming. Skip only the exact
          // authenticated stored-byte length recorded in the source manifest.
          otoSikistirmaKaynakAtla(in,storedLength);
          File saved=otoSikistirmaOkumaCheckpointDosyasi(checkpointDir,i);
          String wrapped=dosyaOkuStatik(saved,1024L*1024L);
          String encoded=txtYerelCoz(context,wrapped);
          try{
            part=android.util.Base64.decode(encoded,android.util.Base64.DEFAULT);
          }finally{wrapped=null;encoded=null;}
          if(part.length!=rawSize||!sha256Hex(part).equals(meta.optString("sha256","")))
            throw new IOException("CHECKPOINT_CHUNK_INTEGRITY_FAILED");
        }else{
          storedBytes=new byte[storedLength];in.readFully(storedBytes);
          String stored=new String(storedBytes,"UTF-8");
          if(!stored.startsWith("HAYDUTLAR-AUTO-CHUNK-2\nKEY_ID="+keyId+"\n"))
            throw new IOException("Şifreli parça anahtar kimliği manifest ile uyuşmuyor");
          compressed=otomatikChunkAc(context,stored);
          if(compressed.length!=meta.optLong("compressedSize",-1L))
            throw new IOException("Sıkıştırılmış parça boyutu manifest ile uyuşmuyor");
          part=otoSikistirmaAc(meta.optString("algorithm",""),compressed,rawSize);
          String actual=sha256Hex(part);
          if(part.length!=rawSize||!actual.equals(meta.optString("sha256","")))
            throw new IOException("Açılan parça SHA-256 doğrulaması başarısız");
        }

        restoredTotal+=part.length;
        if(restoredTotal>expectedSize)throw new IOException("Açılan veri beklenen boyutu aşıyor");
        out.write(part);digest.update(part);

        // Persist each newly verified plaintext chunk encrypted with the app-local
        // AES-GCM key. The chunk is durable before advancing the checkpoint pointer.
        if(resumable&&i>=checkpointChunks){
          String encoded=android.util.Base64.encodeToString(part,android.util.Base64.NO_WRAP);
          String protectedChunk=txtYerelSifrele(context,encoded);
          byte[] checkpointBytes=protectedChunk.getBytes("UTF-8");
          try{
            dosyayiAtomikYaz(otoSikistirmaOkumaCheckpointDosyasi(checkpointDir,i),checkpointBytes);
          }finally{Arrays.fill(checkpointBytes,(byte)0);encoded=null;protectedChunk=null;}
          operationState=otomatikOkumaDurumunuOku(context,operationId);
          operationState.put("decompressionSourceSha256",sourceSha);
          operationState.put("decompressionCheckpointChunks",i+1);
          operationState.put("decompressionCheckpointBytes",restoredTotal);
          operationState.put("decompressionCheckpointUpdatedAt",System.currentTimeMillis());
          operationState.put("decompressionCheckpointDurum","Parca_"+(i+1)+"_Kalici");
          otomatikOkumaDurumunuYaz(context,operationState);
        }

        if(storedBytes!=null){Arrays.fill(storedBytes,(byte)0);storedBytes=null;}
        if(compressed!=null){Arrays.fill(compressed,(byte)0);compressed=null;}
        if(part!=null){Arrays.fill(part,(byte)0);part=null;}
        int chunkProgress=count==0?100:(i+1)*100/count;
        context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
          .putInt("compressionFileRestoreProgress",chunkProgress).putLong("compressionFileRestoreUpdatedAt",System.currentTimeMillis()).commit();
        if(resumable)
          otomatikOkumaIlerlemesiniGonder(operationId,"SIKISTIRMA_AC",10+(chunkProgress*80/100),
            restoredTotal,expectedSize,(i<checkpointChunks?"CheckpointGeriYuklendi_":"ParcaDogrulandi_")+(i+1));
      }
      if(in.read()!=-1)throw new IOException("Sıkıştırılmış dosyada beklenmeyen ek veri var");
      String actualHash=hexDizisi(digest.digest());
      if(restoredTotal!=expectedSize||
          !MessageDigest.isEqual(actualHash.getBytes("US-ASCII"),expectedHash.getBytes("US-ASCII")))
        throw new IOException("Açılan dosyanın boyut veya SHA-256 bütünlüğü doğrulanamadı");
      out.flush();out.getFD().sync();out.close();out=null;
      in.close();in=null;raw=null;

      if(resumable){
        String sourceShaAfter=otomatikYedekDosyaSha256(context,kaynakYolu);
        if(!MessageDigest.isEqual(sourceSha.getBytes("US-ASCII"),sourceShaAfter.getBytes("US-ASCII")))
          throw new IOException("SOURCE_CHANGED_DURING_DECOMPRESSION");
        operationState=otomatikOkumaDurumunuOku(context,operationId);
        operationState.put("decompressionCheckpointDurum","Tamamlandi");
        operationState.put("decompressionCheckpointChunks",count);
        operationState.put("decompressionCheckpointBytes",restoredTotal);
        operationState.put("decompressionCheckpointUpdatedAt",System.currentTimeMillis());
        otomatikOkumaDurumunuYaz(context,operationState);
      }

      // The verified plaintext stays in app-private cache until the restore flow consumes it.
      // Never export decompressed sensitive backup contents into shared storage by default.
      String restoredPath=temp.getAbsolutePath();temp=null;
      if(resumable){
        otoSikistirmaCheckpointTemizle(checkpointDir);checkpointDir=null;
        operationState=otomatikOkumaDurumunuOku(context,operationId);
        operationState.remove("decompressionSourceSha256");
        operationState.remove("decompressionCheckpointChunks");
        operationState.remove("decompressionCheckpointBytes");
        operationState.remove("decompressionCheckpointUpdatedAt");
        operationState.remove("decompressionCheckpointDurum");
        otomatikOkumaDurumunuYaz(context,operationState);
      }
      JSONObject result=new JSONObject();result.put("basarili",true);result.put("dosyaYolu",restoredPath);
      result.put("acilanVeriBoyutu",restoredTotal);result.put("sha256",actualHash);
      result.put("sikistirmaAlgoritmasi",manifest.optString("requestedAlgorithm",manifest.optString("algorithm","CHUNKED")));
      result.put("ilerlemeYuzdesi",100);result.put("tamamlandi",true);result.put("butunlukDurumu","Dogrulandi");result.put("anahtarKimligi",keyId);
      result.put("yedeklemeID",manifest.optJSONObject("metadata")==null?"":manifest.getJSONObject("metadata").optString("yedeklemeID",""));
      result.put("kategoriOzeti",manifest.optJSONObject("metadata")==null?new JSONArray():manifest.getJSONObject("metadata").optJSONArray("kategoriler"));
      return result.toString();
    }catch(Exception e){
      android.util.Log.e("HaydutlarChat","Akışlı dosya açma başarısız",e);
      try{context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .putInt("compressionFileRestoreProgress",0).putString("compressionFileRestoreLastError","DECOMPRESSION_FILE_FAILED").commit();}catch(Exception ignored){}
      if(resumable)
        throw new IllegalStateException(e.getMessage()==null?"DECOMPRESSION_FILE_FAILED":e.getMessage(),e);
      return "";
    }finally{
      if(in!=null)try{in.close();}catch(Exception ignored){}
      else if(raw!=null)try{raw.close();}catch(Exception ignored){}
      if(out!=null)try{out.close();}catch(Exception ignored){}
      if(temp!=null&&temp.exists())temp.delete();
      if(manifestBytes!=null)Arrays.fill(manifestBytes,(byte)0);
      if(storedBytes!=null)Arrays.fill(storedBytes,(byte)0);
      if(compressed!=null)Arrays.fill(compressed,(byte)0);
      if(part!=null)Arrays.fill(part,(byte)0);
      if(buffer!=null)Arrays.fill(buffer,(byte)0);
    }
  }

  @SimpleFunction(description="Dosya yolu veya URI verildiğinde GZIP/Zstandard ile şifreli, akış tabanlı ve parçalı HCA sıkıştırma dosyası üretir; SHA-256, altı kategori metaverisi, rapor ve kalıcı checkpoint içerir. Eski metin/Base64 girdileri geriye dönük desteklenir.")
  public String OtomatikYedekVerisiniSikistir(String kaynakYoluVeyaVeri,String algoritma,int sikistirmaSeviyesi){
    if(kaynakYoluVeyaVeri!=null&&(kaynakYoluVeyaVeri.startsWith("content://")||kaynakYoluVeyaVeri.startsWith("file://")||new File(kaynakYoluVeyaVeri).isFile()))
      return otoSikistirmaDosyaOlustur(kaynakYoluVeyaVeri,algoritma,sikistirmaSeviyesi);
    long started=System.currentTimeMillis();String input=kaynakYoluVeyaVeri==null?"":kaynakYoluVeyaVeri;
    byte[] part=null,gzip=null,zstd=null,compressed=null,encodedEnvelope=null;File checkpointDir=null;
    try{
      String requested=algoritma==null?"AUTO":algoritma.trim().toUpperCase(Locale.US);
      if(!"AUTO".equals(requested)&&!"GZIP".equals(requested)&&!"ZSTD".equals(requested))return "";
      if(sikistirmaSeviyesi<1||sikistirmaSeviyesi>9)return "";
      int chunkChars=otoSikistirmaDilimBoyutu();MessageDigest inputDigest=MessageDigest.getInstance("SHA-256");
      long originalSize=0L;
      for(int pos=0;pos<input.length();){int end=otoSikistirmaDilimSonu(input,pos,chunkChars);
        part=input.substring(pos,end).getBytes("UTF-8");originalSize+=part.length;
        if(originalSize>64L*1024L*1024L)throw new IOException("Sikistirilacak kaynakYoluVeyaVeri 64 MB sinirini asiyor");
        inputDigest.update(part);Arrays.fill(part,(byte)0);part=null;pos=end;}
      String inputHash=hexDizisi(inputDigest.digest());
      String safeAlg=requested.toLowerCase(Locale.US);
      checkpointDir=new File(context.getCacheDir(),"haydutlar_compress_"+inputHash.substring(0,24)+"_"+safeAlg+"_"+sikistirmaSeviyesi);
      if(!checkpointDir.exists()&&!checkpointDir.mkdirs())throw new IOException("Sikistirma kontrol noktasi klasoru olusturulamadi");
      File checkpointState=new File(checkpointDir,"checkpoint.json");
      if(checkpointState.isFile())try{
        JSONObject prior=new JSONObject(dosyaOkuSinirli(checkpointState,65536));
        if(inputHash.equals(prior.optString("inputSha256",""))&&requested.equals(prior.optString("requestedAlgorithm",""))&&
          prior.optInt("compressionLevel",-1)==sikistirmaSeviyesi)
          chunkChars=Math.max(32768,Math.min(262144,prior.optInt("chunkChars",chunkChars)));
      }catch(Exception invalidCheckpoint){checkpointState.delete();}
      JSONArray chunks=new JSONArray();long compressedTotal=0L;int chunkIndex=0;
      for(int pos=0;pos<input.length();){
        int end=otoSikistirmaDilimSonu(input,pos,chunkChars);part=input.substring(pos,end).getBytes("UTF-8");
        String partHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(part));
        File chunkFile=new File(checkpointDir,String.format(Locale.US,"chunk_%06d.json",chunkIndex));
        JSONObject chunkRecord=null;boolean reused=false;
        if(chunkFile.isFile())try{
          JSONObject saved=new JSONObject(dosyaOkuSinirli(chunkFile,8L*1024L*1024L));
          if(partHash.equals(saved.optString("sha256",""))&&saved.optLong("originalSize",-1L)==part.length){
            byte[] savedCompressed=android.util.Base64.decode(saved.getString("data"),android.util.Base64.DEFAULT);
            byte[] restored=otoSikistirmaAc(saved.optString("algorithm",""),savedCompressed,part.length);
            try{String restoredHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(restored));
              reused=restored.length==part.length&&MessageDigest.isEqual(restoredHash.getBytes("US-ASCII"),partHash.getBytes("US-ASCII"));}
            finally{Arrays.fill(savedCompressed,(byte)0);Arrays.fill(restored,(byte)0);}
            if(reused)chunkRecord=saved;
          }
        }catch(Exception badCheckpoint){reused=false;chunkRecord=null;}
        if(!reused){
          gzip=null;zstd=null;compressed=null;String chosenAlgorithm="";
          if("AUTO".equals(requested)||"GZIP".equals(requested)){gzip=gzipBytes(part,sikistirmaSeviyesi);compressed=gzip;chosenAlgorithm="GZIP";}
          if("AUTO".equals(requested)||"ZSTD".equals(requested))try{
            zstd=zstdBytes(part,sikistirmaSeviyesi);if(compressed==null||zstd.length<compressed.length){compressed=zstd;chosenAlgorithm="ZSTD";}
          }catch(Exception zstdError){if(compressed==null)throw zstdError;}
          if("ZSTD".equals(chosenAlgorithm)){String algorithm="ZSTD";chosenAlgorithm=algorithm;}
          if(compressed==null)throw new IOException("Sikistirma sonucu uretilemedi");
          chunkRecord=new JSONObject();chunkRecord.put("index",chunkIndex);chunkRecord.put("algorithm",chosenAlgorithm);
          chunkRecord.put("originalSize",part.length);chunkRecord.put("compressedSize",compressed.length);
          chunkRecord.put("sha256",partHash);chunkRecord.put("data",android.util.Base64.encodeToString(compressed,android.util.Base64.NO_WRAP));
          dosyayiAtomikYaz(chunkFile,chunkRecord.toString().getBytes("UTF-8"));
        }
        chunks.put(chunkRecord);compressedTotal+=chunkRecord.optLong("compressedSize",-1L);
        JSONObject checkpoint=new JSONObject();checkpoint.put("format","HAYDUTLAR-COMPRESS-CHECKPOINT-1");
        checkpoint.put("inputSha256",inputHash);checkpoint.put("requestedAlgorithm",requested);
        checkpoint.put("compressionLevel",sikistirmaSeviyesi);checkpoint.put("chunkChars",chunkChars);
        checkpoint.put("completedChunks",chunkIndex+1);checkpoint.put("updatedAt",System.currentTimeMillis());
        dosyayiAtomikYaz(checkpointState,checkpoint.toString().getBytes("UTF-8"));
        Arrays.fill(part,(byte)0);part=null;if(gzip!=null){Arrays.fill(gzip,(byte)0);gzip=null;}
        if(zstd!=null){Arrays.fill(zstd,(byte)0);zstd=null;}if(compressed!=null){Arrays.fill(compressed,(byte)0);compressed=null;}
        chunkIndex++;pos=end;
      }
      JSONObject categories=new JSONObject();JSONArray categorySummary=new JSONArray();
      String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},
        {"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
      String[] labels={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
      try{JSONObject root=new JSONObject(input);categories.put("kaynakSurumu",root.optString("version",root.optString("formatVersion","Bilinmiyor")));
        for(int k=0;k<aliases.length;k++){Object value=null;for(int z=0;z<aliases[k].length;z++)if(root.has(aliases[k][z])){value=root.get(aliases[k][z]);break;}
          JSONObject cat=new JSONObject();cat.put("kategori",labels[k]);
          if(value==null){cat.put("durum","Mevcut degil");cat.put("kayitSayisi",-1);}
          else{int count=value instanceof JSONArray?((JSONArray)value).length():(value instanceof JSONObject?((JSONObject)value).length():1);
            cat.put("durum","Hazir");cat.put("kayitSayisi",count);}categorySummary.put(cat);}
      }catch(Exception nonJson){categories.put("kaynakSurumu","Bilinmiyor");categories.put("veriSemasi","JSON disi veya taninamayan");}
      categories.put("kategoriOzeti",categorySummary);
      long duration=Math.max(0L,System.currentTimeMillis()-started);
      JSONObject report=new JSONObject();report.put("orijinalBoyutBayt",originalSize);report.put("sikistirilmisBoyutBayt",compressedTotal);
      report.put("tasarrufBayt",Math.max(0L,originalSize-compressedTotal));
      report.put("tasarrufYuzdesi",originalSize==0?0.0:Math.max(0.0,(originalSize-compressedTotal)*100.0/originalSize));
      report.put("sureMs",duration);report.put("parcaSayisi",chunkIndex);report.put("sikistirmaSeviyesi",sikistirmaSeviyesi);
      JSONObject envelope=new JSONObject();envelope.put("format","HAYDUTLAR-COMPRESSED-1");envelope.put("version",3);
      envelope.put("algorithm","CHUNKED");envelope.put("requestedAlgorithm",requested);envelope.put("compressionLevel",sikistirmaSeviyesi);
      envelope.put("originalSize",originalSize);envelope.put("compressedSize",compressedTotal);envelope.put("sha256",inputHash);
      envelope.put("backupId",UUID.randomUUID().toString());envelope.put("timestamp",System.currentTimeMillis());
      envelope.put("chunkChars",chunkChars);envelope.put("chunkCount",chunks.length());
      envelope.put("metadata",categories);envelope.put("report",report);envelope.put("chunks",chunks);
      encodedEnvelope=envelope.toString().getBytes("UTF-8");
      if(encodedEnvelope.length>90L*1024L*1024L)throw new IOException("Sikistirilmis zarf 90 MB sinirini asiyor");
      String result=android.util.Base64.encodeToString(encodedEnvelope,android.util.Base64.NO_WRAP);
      otoSikistirmaGeciciTemizle(checkpointDir);checkpointDir=null;
      context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .putString("compressionLastStatus","Tamamlandi").putString("compressionLastInputSha256",inputHash)
        .putLong("compressionLastDurationMs",duration).putLong("compressionLastOriginalBytes",originalSize)
        .putLong("compressionLastCompressedBytes",compressedTotal).remove("compressionLastError").commit();
      return result;
    }catch(Exception e){
      try{context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
        .putString("compressionLastStatus","Basarisiz").putString("compressionLastError","COMPRESSION_FAILED").commit();}catch(Exception ignored){}
      android.util.Log.e("HaydutlarChat","Otomatik yedek sikistirma basarisiz; kontrol noktasi korunuyor",e);return "";
    }finally{
      if(part!=null)Arrays.fill(part,(byte)0);if(gzip!=null)Arrays.fill(gzip,(byte)0);
      if(zstd!=null)Arrays.fill(zstd,(byte)0);if(compressed!=null)Arrays.fill(compressed,(byte)0);
      if(encodedEnvelope!=null)Arrays.fill(encodedEnvelope,(byte)0);
    }
  }
  @SimpleFunction(description="Dosya yolu/URI verildiğinde şifreli parçaları akışla çözer, GZIP/Zstandard verisini geçici dosyaya açar ve boyut ile SHA-256 bütünlüğünü doğrular. Eski Base64 zarfları da desteklenir.")
  public String OtomatikYedekVerisiniAc(String kaynakYoluVeyaBase64){
    if(kaynakYoluVeyaBase64!=null&&(kaynakYoluVeyaBase64.startsWith("content://")||kaynakYoluVeyaBase64.startsWith("file://")||new File(kaynakYoluVeyaBase64).isFile()))
      return otoSikistirmaDosyasiniAc(kaynakYoluVeyaBase64);
    byte[] encoded=null,compressed=null,raw=null;
    try{
      if(kaynakYoluVeyaBase64==null||kaynakYoluVeyaBase64.length()>120L*1024L*1024L)return "";
      encoded=android.util.Base64.decode(kaynakYoluVeyaBase64,android.util.Base64.DEFAULT);
      if(encoded.length>0&&encoded[0]=='{'){
        JSONObject envelope=new JSONObject(new String(encoded,"UTF-8"));
        if(!"HAYDUTLAR-COMPRESSED-1".equals(envelope.optString("format")))return "";
        int version=envelope.optInt("version",-1);
        if(version==3){
          long expectedOriginal=envelope.optLong("originalSize",-1L),expectedCompressed=envelope.optLong("compressedSize",-1L);
          String expectedHash=envelope.optString("sha256","");JSONArray chunks=envelope.optJSONArray("chunks");
          if(expectedOriginal<0||expectedOriginal>64L*1024L*1024L||expectedCompressed<0||
            expectedCompressed>90L*1024L*1024L||expectedHash.length()!=64||chunks==null||chunks.length()>4096)return "";
          ByteArrayOutputStream restoredAll=new ByteArrayOutputStream();MessageDigest overall=MessageDigest.getInstance("SHA-256");
          long compressedSum=0L;
          for(int k=0;k<chunks.length();k++){
            JSONObject item=chunks.getJSONObject(k);if(item.optInt("index",-1)!=k)return "";
            String chunkAlgorithm=item.optString("algorithm","");long rawSize=item.optLong("originalSize",-1L);
            long packedSize=item.optLong("compressedSize",-1L);String chunkHash=item.optString("sha256","");
            if(rawSize<0||rawSize>1024L*1024L||packedSize<0||packedSize>8L*1024L*1024L||chunkHash.length()!=64)return "";
            byte[] packed=android.util.Base64.decode(item.getString("data"),android.util.Base64.DEFAULT);byte[] rawChunk=null;
            try{
              if(packed.length!=packedSize)return "";
              rawChunk=otoSikistirmaAc(chunkAlgorithm,packed,rawSize);
              if(rawChunk.length!=rawSize)return "";
              String actualChunkHash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(rawChunk));
              if(!MessageDigest.isEqual(actualChunkHash.getBytes("US-ASCII"),chunkHash.getBytes("US-ASCII")))return "";
              if((long)restoredAll.size()+rawChunk.length>expectedOriginal)return "";
              restoredAll.write(rawChunk);overall.update(rawChunk);compressedSum+=packed.length;
            }finally{Arrays.fill(packed,(byte)0);if(rawChunk!=null)Arrays.fill(rawChunk,(byte)0);}
          }
          if(restoredAll.size()!=expectedOriginal||compressedSum!=expectedCompressed)return "";
          String actualHash=hexDizisi(overall.digest());
          if(!MessageDigest.isEqual(actualHash.getBytes("US-ASCII"),expectedHash.getBytes("US-ASCII")))return "";
          raw=restoredAll.toByteArray();return new String(raw,"UTF-8");
        }
        if(version!=1&&version!=2)return "";
        String algorithm=envelope.optString("algorithm","");
        long original=envelope.optLong("originalSize",-1L);
        long compressedSize=envelope.optLong("compressedSize",-1L);
        if(original<0||original>64L*1024L*1024L||compressedSize<0||compressedSize>70L*1024L*1024L)return "";
        compressed=android.util.Base64.decode(envelope.getString("data"),android.util.Base64.DEFAULT);
        if(compressed.length!=compressedSize)return "";
        if("GZIP".equals(algorithm))raw=gunzipBytes(compressed,64L*1024L*1024L);
        else if("ZSTD".equals(algorithm)&&version>=2)raw=unzstdBytes(compressed,64L*1024L*1024L);
        else return "";
        if(raw.length!=original)return "";
        String expected=envelope.optString("sha256","");
        if(expected.length()>0){
          String actual=hexDizisi(MessageDigest.getInstance("SHA-256").digest(raw));
          if(!MessageDigest.isEqual(actual.getBytes("US-ASCII"),expected.getBytes("US-ASCII")))return "";
        }else if(version>=2)return "";
        return new String(raw,"UTF-8");
      }
      // Geriye donuk uyumluluk: eski zarfsiz GZIP akisi.
      raw=gunzipBytes(encoded,64L*1024L*1024L);
      return new String(raw,"UTF-8");
    }catch(Exception e){return "";}
    finally{
      if(encoded!=null)Arrays.fill(encoded,(byte)0);if(compressed!=null)Arrays.fill(compressed,(byte)0);
      if(raw!=null)Arrays.fill(raw,(byte)0);
    }
  }
  @SimpleFunction(description="İki şifreli yedeği altı veri kategorisinde karşılaştırır; eksik kategorileri boş sayıp silinmiş kayıt olarak göstermez. TXT yedeklerini önce 20. blokla ayrı ayrı doğrulayabilirsin.")
  public String OtomatikYedekleriKarsilastir(String ilkDosya,String ikinciDosya){
    JSONObject out=new JSONObject();
    try{
      String first=OtomatikYedeklemeIceriginiGetir(ilkDosya);
      String second=OtomatikYedeklemeIceriginiGetir(ikinciDosya);
      if(first==null||first.length()==0||second==null||second.length()==0)
        throw new IOException("Yedeklerden biri ortak doğrulama/şifre çözme altyapısıyla açılamadı");
      JSONObject diff=otomatikJsonKarsilastir(first,second);
      out.put("basarili",diff.optBoolean("karsilastirilabilir",false));
      out.put("ilkYedeklemeDosyasi",otomatikYedekDosyaAdi(context,ilkDosya));
      out.put("ikinciYedeklemeDosyasi",otomatikYedekDosyaAdi(context,ikinciDosya));
      out.put("ilkYedekBoyutu",txtYedekDosyaBoyutunuGetir(context,ilkDosya));
      out.put("ikinciYedekBoyutu",txtYedekDosyaBoyutunuGetir(context,ikinciDosya));
      out.put("kategoriFarklari",diff.optJSONArray("kategoriFarklari"));
      boolean comparable=diff.optBoolean("karsilastirilabilir",false);
      out.put("eklenenKayitSayisi",comparable?diff.optLong("eklenenKayitSayisi",-1):-1);
      out.put("degisenKayitSayisi",comparable?diff.optLong("degisenKayitSayisi",-1):-1);
      out.put("silinenKayitSayisi",comparable?diff.optLong("silinenKayitSayisi",-1):-1);
      out.put("degismeyenKayitSayisi",comparable?diff.optLong("degismeyenKayitSayisi",-1):-1);
      out.put("hataKodu",diff.optBoolean("karsilastirilabilir",false)?"":"CATEGORY_SCHEMA_UNAVAILABLE");
      out.put("mesaj",diff.optBoolean("karsilastirilabilir",false)?"Altı veri kategorisi karşılaştırıldı":"Veri kategorileri karşılaştırmaya uygun değil");
    }catch(Exception e){
      try{out.put("basarili",false);out.put("hataKodu","BACKUP_COMPARE_FAILED");
        out.put("mesaj","Yedeklerden biri okunamadi, parola yanlis veya biçim uyumsuz");}catch(Exception ignored){}
    }
    return out.toString();
  }
  private static JSONObject hca2AcikPaketManifestiniOku(Context c,String path)throws Exception{
    InputStream raw=dosyaYolundanAkisAc(c,path);if(raw==null)throw new IOException("HCA2 dosyası açılamadı");
    DataInputStream in=new DataInputStream(new BufferedInputStream(raw));byte[] magic=new byte[8],manifestBytes=null;
    try{
      in.readFully(magic);if(!"HCAP2RAW".equals(new String(magic,"US-ASCII")))throw new IOException("HCA2 paket başlığı geçersiz");
      int length=in.readInt();if(length<2||length>4*1024*1024)throw new IOException("HCA2 manifest boyutu geçersiz");
      manifestBytes=new byte[length];in.readFully(manifestBytes);return new JSONObject(new String(manifestBytes,"UTF-8"));
    }finally{if(manifestBytes!=null)Arrays.fill(manifestBytes,(byte)0);Arrays.fill(magic,(byte)0);try{in.close();}catch(Exception ignored){}}
  }

  private static JSONObject otomatikTamamlananKaydiDosyaYolundanGetir(Context c,String path)throws Exception{
    if(path==null||path.length()==0)return null;File catalog=otomatikTamamlananKatalogDosyasi(c);if(!catalog.isFile())return null;
    JSONArray records=new JSONArray(dosyaOkuStatik(catalog,4L*1024L*1024L));
    for(int i=0;i<records.length();i++){
      JSONObject item=records.getJSONObject(i);if(!otomatikYedekYollariAyni(item.optString("dosyaYolu",""),path))continue;
      String expected=item.optString("sha256","");
      if(expected.length()==64&&!expected.equalsIgnoreCase(otomatikYedekDosyaSha256(c,path)))return null;
      return item;
    }
    return null;
  }


  @SimpleFunction(description="Doğrulanmış yedek için altı kategori ön izlemesi ve geri yükleme riskini verir; eski dosya parolasını korur, gerçek yedekleme kimliğini katalogdan/manifestten okur ve uygulama verisini değiştirmez.")
  public String OtomatikYedeklemeGeriYuklemeOnizle(String dosyaYolu){
JSONObject out=new JSONObject();
 try{
  if(dosyaYolu==null||dosyaYolu.trim().length()==0)throw new IOException("Yedek dosya yolu boş");
  boolean txt=false;String raw="",detectedFormat="Bilinmiyor",actualBackupId="";int detectedVersion=-1,manifestVersion=-1;long createdAt=0L;
  JSONObject outerManifest=null;
  boolean hca4Locked=hca2DosyaMagicMi(dosyaYolu,HCA4_LOCK_MAGIC);
  boolean hcaLegacyLocked=hca2DosyaMagicMi(dosyaYolu,HCA2_LOCK_MAGIC)||hca2DosyaMagicMi(dosyaYolu,HCA3_LOCK_MAGIC);
  if(hca4Locked||hcaLegacyLocked){
   out.put("gecerli",false);out.put("basarili",false);out.put("butunlukDurumu","Dogrulanamadi");
   out.put("uygulamaVerisineDokunuldu",false);out.put("hataKodu","PASSWORD_UNLOCK_REQUIRED");
   out.put("mesaj","Parola korumalı HCA paketi önce 32. OtomatikYedeklemeKilidiniAc bloğuyla açılmalıdır.");return out.toString();
  }
  boolean hcaPlain=hca2DosyaMagicMi(dosyaYolu,HCA2_PLAIN_MAGIC);
  if(hcaPlain){
   detectedFormat="HCA2-PLAIN";outerManifest=hca2AcikPaketManifestiniOku(context,dosyaYolu);
   detectedVersion=2;manifestVersion=outerManifest.optInt("version",-1);
   actualBackupId=outerManifest.optString("yedeklemeID",outerManifest.optString("kaynakYedeklemeID",""));
   createdAt=outerManifest.optLong("timestamp",outerManifest.optLong("kaynakYedeklemeZamani",0L));
  }else{
   raw=txtYedekDosyaMetniniOku(context,dosyaYolu);txt=txtYedekMetniMi(raw);
   if(txt){
    detectedFormat=headerLinesBaslikDegeri(raw);String[] headerLines=raw.split("\\n");
    try{detectedVersion=Integer.parseInt(txtAlan(headerLines,"VERSION="));}catch(Exception ignored){}
    try{createdAt=Long.parseLong(txtAlan(headerLines,"CREATED="));}catch(Exception ignored){}
   }else{
    outerManifest=new JSONObject(dosyaYolundanMetinOku(context,dosyaYolu,90L*1024L*1024L));
    detectedFormat=outerManifest.optString("format","Bilinmiyor");detectedVersion=outerManifest.optInt("version",-1);manifestVersion=detectedVersion;
    actualBackupId=outerManifest.optString("yedeklemeID",outerManifest.optString("kaynakYedeklemeID",""));
    createdAt=outerManifest.optLong("timestamp",0L);
   }
  }
  String plain=OtomatikYedeklemeIceriginiGetir(dosyaYolu);
  if(plain==null||plain.length()==0)throw new IOException("Yedek içeriği okunamadı veya doğrulama bağlamı geçersiz");
  String previewId=UUID.randomUUID().toString();
  if(txt)txtDogrulamaBaglaminiOnizlemeIcinYenile(context,dosyaYolu,previewId);
  else genelYedekDogrulamaBaglaminiKaydet(context,dosyaYolu,previewId);
  if(actualBackupId.length()==0){
   try{JSONObject record=otomatikTamamlananKaydiDosyaYolundanGetir(context,dosyaYolu);if(record!=null)actualBackupId=record.optString("yedeklemeID","");}
   catch(Exception ignored){}
  }
  JSONObject data=otomatikJsonNesnesiniCoz(plain);JSONObject currentDiff=null;
  try{currentDiff=otomatikJsonKarsilastir(plain,txtYedekOnbellekGetir(context));}catch(Exception ignored){}
  String[] names={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
  String[][] aliases={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},{"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
  JSONArray categories=new JSONArray();long total=0;boolean allSix=true;
  for(int i=0;i<names.length;i++){
   Object value=null;for(int j=0;j<aliases[i].length;j++)if(data.has(aliases[i][j])){value=data.get(aliases[i][j]);break;}
   JSONObject item=new JSONObject();item.put("kategori",names[i]);
   if(value==null){allSix=false;item.put("kayitSayisi",-1);item.put("durum","Eksik kategori");}
   else{int count=value instanceof JSONArray?((JSONArray)value).length():(value instanceof JSONObject?((JSONObject)value).length():1);
    item.put("kayitSayisi",count);item.put("durum","Dogrulandi");total+=count;}
   categories.put(item);
  }
  out.put("gecerli",true);out.put("basarili",allSix);out.put("onizlemeID",previewId);out.put("yedeklemeID",actualBackupId);
  out.put("format",detectedFormat);out.put("formatSurumu",detectedVersion);out.put("manifestSurumu",manifestVersion);out.put("olusturulmaZamani",createdAt);
  out.put("dosyaBoyutu",txtYedekDosyaBoyutunuGetir(context,dosyaYolu));out.put("toplamKayitSayisi",total);
  out.put("kategoriOzeti",categories);out.put("kategoriSemasiTam",allSix);
  out.put("karsilastirma",currentDiff==null?new JSONObject():currentDiff);
  boolean currentComparable=currentDiff!=null&&currentDiff.optBoolean("karsilastirilabilir",false);
  out.put("eklenecekKayitSayisi",currentComparable?currentDiff.optLong("eklenenKayitSayisi",-1):-1);
  out.put("degistirilecekKayitSayisi",currentComparable?currentDiff.optLong("degisenKayitSayisi",-1):-1);
  out.put("silinecekKayitSayisi",currentComparable?currentDiff.optLong("silinenKayitSayisi",-1):-1);
  boolean rollbackCanBeCreated=false;
  try{rollbackCanBeCreated=txtYedekOnbellekGetir(context).length()>0;txtYedekParolasiniGetir(context);}catch(Exception ignored){}
  SharedPreferences statusPrefs=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);boolean rollbackExists=false;
  try{
   String rollbackId=statusPrefs.getString("lastRollbackBackupId","");
   JSONObject rollback=otomatikTamamlananKaydiIDGetir(context,rollbackId);
   rollbackExists=rollback!=null&&"geri_donus".equals(rollback.optString("yedeklemeTuru",""))&&
    otomatikYedekYollariAyni(rollback.optString("dosyaYolu",""),statusPrefs.getString("lastRollbackPath",""));
  }catch(Exception ignored){}
  out.put("butunlukDurumu","Dogrulandi");out.put("parolaGerekli",txt);
  out.put("geriDonusNoktasiHazir",rollbackExists);out.put("geriDonusNoktasiOlusturulabilir",rollbackCanBeCreated);
  out.put("uygulamaVerisineDokunuldu",false);out.put("ilerlemeYuzdesi",100);out.put("tamamlandi",true);
  out.put("hataKodu",allSix?"":"CATEGORY_SCHEMA_INCOMPLETE");
  out.put("mesaj",allSix?"Ön izleme ve dosya doğrulaması tamamlandı; geri yükleme uygulanmadı":
   "Dosya bütünlüğü doğrulandı ancak altı veri kategorisinin tamamı yok; geri yükleme öncesi şema uyumluluğunu kontrol edin.");
 }catch(Exception e){
  try{out.put("gecerli",false);out.put("basarili",false);out.put("butunlukDurumu","Dogrulanamadi");
   out.put("uygulamaVerisineDokunuldu",false);out.put("hataKodu","RESTORE_PREVIEW_FAILED");
   out.put("mesaj","Parola/doğrulama bağlamı geçersiz, dosya bozuk, zincir eksik veya biçim uyumsuz");}catch(Exception ignored){}
 }
 return out.toString();
  }
  private static boolean isJsonMetin(String s){try{new JSONObject(s);return true;}catch(Exception e){try{new JSONArray(s);return true;}catch(Exception x){return false;}}}
  // Dahili servis yanitlarini blok kullanicisina ham veri bicimini gostermeden okunabilir metne cevirir.
  private static void jsonDegeriniSatirlaraYaz(Object deger,String yol,StringBuilder sonuc) throws Exception {
    if(deger instanceof JSONObject) {
      JSONObject nesne=(JSONObject)deger; java.util.Iterator<String> it=nesne.keys();
      while(it.hasNext()){String anahtar=it.next();String yeni=yol.length()==0?anahtar:yol+"."+anahtar;
        jsonDegeriniSatirlaraYaz(nesne.get(anahtar),yeni,sonuc);}
      if(nesne.length()==0)sonuc.append(yol.length()==0?"SONUC":" "+yol).append(": (bos nesne)\n");
    } else if(deger instanceof JSONArray) {
      JSONArray dizi=(JSONArray)deger;
      for(int i=0;i<dizi.length();i++) jsonDegeriniSatirlaraYaz(dizi.get(i),yol+"["+(i+1)+"]",sonuc);
      if(dizi.length()==0) sonuc.append(yol.length()==0?"SONUC":yol).append(": (bos liste)\n");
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
    }catch(Exception e){try{return firebaseDegeriniMetinBelgesineCevir(raw);}catch(Exception ignored){return "METIN: okunamadi";}}
  }
  @SimpleFunction(description="Yerel parola ile doğrulanmış TXT yedeğinin açılmış veri metnini verir; veriyi otomatik olarak başka bir yere yazmaz.")
  public String OtomatikYedeklemeGeriYuklemeIceriginiGetir(String dosyaYolu){
    try{
      if(genelYedekDogrulamaBaglamiGecerliMi(context,dosyaYolu))
        return firebaseMetniniNormalizeEt(OtomatikYedeklemeIceriginiGetir(dosyaYolu));
      return firebaseMetniniNormalizeEt(txtDogrulamaBaglamindanIcerikGetir(context,dosyaYolu));
    }catch(Exception e){return "";}
  }
  private boolean OtomatikYedegiDisariAktarSonuc(String kaynakYolu,String hedefYol){
    try{
      dosyaYolundanYolaKopyala(context,kaynakYolu,hedefYol,TXT_YEDEK_MAKS_DOSYA_BAYT);
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","TXT yedek disari aktarilamadi",e);return false;}
  }

  @SimpleFunction(description="Uygulamaya özel şifreli TXT yedeğini dosya yoluna veya önceden seçilmiş içerik URI hedefine aktarır. İçerik URI için okuma/yazma izni gerekir.")
  public void OtomatikYedegiDisariAktar(String kaynakYolu,String hedefYol) {
    boolean sonuc = OtomatikYedegiDisariAktarSonuc(kaynakYolu, hedefYol);
    IslemSonucu("OtomatikYedegiDisariAktar", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
    @SimpleFunction(description="Altı veri kategorisinin sayımını, boyutunu ve güncellik bilgisini içeren veri özetini verir.")
  public String OtomatikYedeklemeVeriOzetiniGetir(){
    JSONObject out=new JSONObject();
    try{
      SharedPreferences p=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
      String raw=txtYedekOnbellekGetir(context);
      JSONObject root=otomatikJsonNesnesiniCoz(raw);
      String[][] keys={{"sohbetler","chats"},{"kisiler","contacts"},{"profiller","profiles"},{"kullaniciBilgileri","userInfo"},{"medyaKayitlari","mediaRecords"},{"uygulamaAyarlari","appSettings"}};
      String[] labels={"sohbetler","kisiler","profiller","kullaniciBilgileri","medyaKayitlari","uygulamaAyarlari"};
      JSONArray categories=new JSONArray();long total=0L;long estimated=raw.getBytes("UTF-8").length;
      for(int i=0;i<keys.length;i++){
        Object value=null;for(int k=0;k<keys[i].length;k++)if(root.has(keys[i][k])){value=root.get(keys[i][k]);break;}
        JSONObject item=new JSONObject();item.put("kategori",labels[i]);
        if(value==null){item.put("kayitSayisi",-1);item.put("durum","Mevcut degil");item.put("veriBoyutuBayt",-1);}
        else{
          int count=value instanceof JSONArray?((JSONArray)value).length():(value instanceof JSONObject?((JSONObject)value).length():1);
          item.put("kayitSayisi",count);item.put("durum","Okundu");total+=count;
          // Kategori boyutunu tahmin etmek yerine, snapshot içindeki gerçek JSON
          // temsilinin UTF-8 bayt uzunluğunu ölç.
          item.put("veriBoyutuBayt",value.toString().getBytes("UTF-8").length);
        }
        // WAL tek bir atomik snapshot taşıdığı için kategori başına kuyruk/hata
        // sayısı bilinmiyorsa 0 uydurma; -1 bilinmiyor anlamına gelir.
        boolean categoryCountsKnown=p.getBoolean("categoryCountsKnown",false);
        JSONObject pendingByCategory=new JSONObject(p.getString("pendingByCategory","{}"));
        JSONObject failedByCategory=new JSONObject(p.getString("failedByCategory","{}"));
        item.put("bekleyenKayitSayisi",categoryCountsKnown?pendingByCategory.optInt(labels[i],-1):-1);
        item.put("basarisizKayitSayisi",categoryCountsKnown?failedByCategory.optInt(labels[i],-1):-1);
        item.put("sonGuncellemeZamani",p.getLong("lastChangeAt",0L));categories.put(item);
      }
      out.put("basarili",true);out.put("ozetID",UUID.randomUUID().toString());
      out.put("veriSurumu",root.optString("version","Bilinmiyor"));
      out.put("toplamKayitSayisi",total);out.put("toplamVeriBoyutu",estimated);
      out.put("bekleyenKayitSayisi",p.getInt("pendingCount",0));
      out.put("basarisizKayitSayisi",p.getInt("failedCount",0));
      out.put("sonGercekDegisiklikZamani",p.getLong("lastChangeAt",0L));
      out.put("kategoriOzeti",categories);out.put("olusturulmaZamani",System.currentTimeMillis());
      out.put("hataKodu","");out.put("mesaj","Otomatik yedekleme veri snapshot'i hazir");
    }catch(Exception e){
      try{out.put("basarili",false);out.put("ozetID",UUID.randomUUID().toString());
        out.put("toplamKayitSayisi",-1);out.put("toplamVeriBoyutu",-1);
        out.put("kategoriOzeti",new JSONArray());out.put("hataKodu","DATA_SUMMARY_UNAVAILABLE");
        out.put("mesaj","Veri onbellegi okunamadi veya JSON kategorileri taninamadi");}catch(Exception ignored){}
    }
    try{
      JSONArray categories=out.optJSONArray("kategoriOzeti");
      OtomatikYedeklemeVeriOzetiHazir(out.optBoolean("basarili",false),out.optString("ozetID",""),
        out.optString("veriSurumu","Bilinmiyor"),out.optLong("toplamKayitSayisi",-1L),
        out.optLong("toplamVeriBoyutu",-1L),out.optInt("bekleyenKayitSayisi",-1),
        out.optInt("basarisizKayitSayisi",-1),categories==null?"[]":categories.toString(),
        out.optLong("olusturulmaZamani",System.currentTimeMillis()),out.optString("hataKodu",""),
        out.optString("mesaj",""));
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Veri ozeti olayi gonderilemedi",e);}
    return out.toString();
  }

  @SimpleEvent(description="Otomatik yedekleme deposundaki altı veri kategorisinin salt okunur özetini bildirir.")
  public void OtomatikYedeklemeVeriOzetiHazir(boolean basarili,String ozetID,String veriSurumu,
      long toplamKayitSayisi,long toplamVeriBoyutu,int bekleyenKayitSayisi,int basarisizKayitSayisi,
      String kategoriOzeti,long olusturulmaZamani,String hataKodu,String mesaj){
    EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeVeriOzetiHazir",basarili,ozetID,veriSurumu,
      toplamKayitSayisi,toplamVeriBoyutu,bekleyenKayitSayisi,basarisizKayitSayisi,kategoriOzeti,
      olusturulmaZamani,hataKodu,mesaj);
  }


  // NFC SONRASI ORTAK OTURUM VE AKTARIM DURUMU. GERCEK TASIMA ICIN UYGULAMA TASIMA KANALINI SAGLAMALIDIR.


      
  // GERCEK ARTIMLI HCA: SHA-256 parca dedup, sifreli parca depolama ve manifest.
  @SimpleFunction(description="Altı veri kategorisinde yalnızca eklenen, değişen ve silinen kayıtların fark paketini oluşturur; şifreli parçalara yazar ve ana/önceki artımlı yedek zincirine bağlar.")
  public String OtomatikYedeklemeArtimliYedekOlustur(String veri,int parcaBoyutu){
    synchronized(hcaIslemKilidi){
      if(context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getBoolean("backupRunning",false))return "";
      long startedAt=System.currentTimeMillis();String operationId="",backupId="",keyId="";
      File kaynak=null;
      try{
        String icerik=veri==null?"":veri;
        int chunk=Math.max(16384,Math.min(262144,parcaBoyutu));
        File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
        if(!root.exists()&&!root.mkdirs())throw new IOException("HCA parca klasoru olusturulamadi");
        File backups=new File(context.getFilesDir(),"haydutlar_auto_backups");
        if(!backups.exists()&&!backups.mkdirs())throw new IOException("HCA manifest klasoru olusturulamadi");
        kaynak=File.createTempFile("hca_delta_",".tmp",context.getCacheDir());
        JSONObject baseRecord=otomatikSonKaydiTureGore(context,"tam");
        if(baseRecord==null)throw new IOException("Once basarili bir tam otomatik yedek olusturulmalidir");
        backupId=UUID.randomUUID().toString();operationId=UUID.randomUUID().toString();
        keyId=otomatikYedekAnahtarKimligi(context,true);
        String baseBackupId=baseRecord.optString("yedeklemeID","");
        JSONObject previousRecord=otomatikSonKaydiTureGore(context,"artimli");
        String previousId="",previousPath="";int chainIndex=1;
        HashSet<String> previousHashes=new HashSet<String>();
        String previousSnapshot;
        if(previousRecord!=null){
          previousId=previousRecord.optString("yedeklemeID","");
          previousPath=previousRecord.optString("dosyaYolu","");
          JSONObject previousManifest=new JSONObject(dosyaOkuStatik(new File(previousPath),90L*1024L*1024L));
          if(baseBackupId.equals(previousManifest.optString("anaYedeklemeID",""))){
            JSONArray oldRefs=previousManifest.optJSONArray("chunks");
            if(oldRefs==null)throw new IOException("Onceki artimli yedek manifesti bozuk");
            if(keyId.equals(previousManifest.optString("keyId","")))
              for(int z=0;z<oldRefs.length();z++)previousHashes.add(oldRefs.getString(z));
            chainIndex=previousManifest.optInt("zincirIndeksi",0)+1;
            previousSnapshot=OtomatikYedeklemeArtimliYedegiGeriKurDahili(previousPath);
          }else{
            previousId="";previousPath="";chainIndex=1;
            previousSnapshot=otomatikTamYedekIceriginiAc(context,baseRecord.getString("dosyaYolu"));
          }
        }else{
          previousSnapshot=otomatikTamYedekIceriginiAc(context,baseRecord.getString("dosyaYolu"));
        }
        if(previousSnapshot==null||previousSnapshot.length()==0)throw new IOException("Onceki yedek snapshot'i dogrulanamadi");
        JSONObject recordDelta=otomatikKayitDeltaOlustur(icerik,previousSnapshot,baseBackupId,previousId,chainIndex);
        if(!recordDelta.optBoolean("kategorilerTam",false))throw new IOException("Altı veri kategorisinin tamamı kaynak ve temel yedekte bulunmuyor");
        if(!recordDelta.optBoolean("degisiklikVar",false))return "";
        String deltaText=recordDelta.toString();
        FileOutputStream deltaOut=new FileOutputStream(kaynak,false);
        try{deltaOut.write(deltaText.getBytes("UTF-8"));deltaOut.flush();deltaOut.getFD().sync();}finally{deltaOut.close();}
        if(kaynak.length()>64L*1024L*1024L)throw new IOException("Artimli fark verisi 64 MB sinirini asiyor");
        JSONArray refs=new JSONArray();int count=0;long total=0;
        MessageDigest icerikOzeti=MessageDigest.getInstance("SHA-256");
        InputStream in=new BufferedInputStream(new FileInputStream(kaynak));
        byte[] buffer=new byte[chunk];
        try{
          while(true){
            int len=0,n;
            while(len<buffer.length&&(n=in.read(buffer,len,buffer.length-len))!=-1)len+=n;
            if(len==0)break;
            byte[] part=Arrays.copyOf(buffer,len);
            try{
              String hash=hexDizisi(MessageDigest.getInstance("SHA-256").digest(part));
              File cf=new File(root,otomatikChunkDosyaAdi(hash,keyId));
              boolean valid=false;
              if(cf.isFile()){
                byte[] recovered=null;
                try{
                  String existing=dosyaOkuSinirli(cf,1024L*1024L);
                  recovered=otomatikChunkAc(context,existing);
                  valid=sha256Hex(recovered).equals(hash)&&Arrays.equals(recovered,part);
                }catch(Exception bozuk){valid=false;}
                finally{if(recovered!=null)Arrays.fill(recovered,(byte)0);}
              }
              if(!valid){
                String enc=otomatikChunkSifrele(context,keyId,part);
                byte[] encoded=enc.getBytes("UTF-8");
                try{dosyayiAtomikYaz(cf,encoded);}finally{Arrays.fill(encoded,(byte)0);}
                String check=dosyaOkuSinirli(cf,1024L*1024L);
                byte[] recovered=otomatikChunkAc(context,check);
                try{if(!sha256Hex(recovered).equals(hash)||!Arrays.equals(recovered,part))throw new IOException("HCA parcasi yeniden olusturulamadi: "+hash);}
                finally{Arrays.fill(recovered,(byte)0);}
              }
              icerikOzeti.update(part);
              refs.put(hash);count++;total+=len;
            }finally{Arrays.fill(part,(byte)0);}
          }
        }finally{Arrays.fill(buffer,(byte)0);in.close();}
        JSONArray addedChunks=new JSONArray(),removedChunks=new JSONArray();int unchangedChunks=0;
        HashSet<String> currentHashes=new HashSet<String>();
        for(int z=0;z<refs.length();z++){String h=refs.getString(z);currentHashes.add(h);
          if(previousHashes.contains(h))unchangedChunks++;else addedChunks.put(h);}
        for(String oldHash:previousHashes)if(!currentHashes.contains(oldHash))removedChunks.put(oldHash);
        long createdAt=System.currentTimeMillis();
        JSONObject m=new JSONObject();m.put("format","HAYDUTLAR-HCA-DELTA-1");m.put("version",1);
        m.put("timestamp",createdAt);m.put("chunkSize",chunk);
        m.put("totalBytes",total);m.put("chunkCount",count);m.put("chunks",refs);
        m.put("contentHash",hexDizisi(icerikOzeti.digest()));
        m.put("yedeklemeID",backupId);m.put("islemID",operationId);
        m.put("keyVersion",2);m.put("keyId",keyId);
        m.put("anaYedeklemeID",baseBackupId);m.put("oncekiArtimliYedeklemeID",previousId);
        m.put("oncekiArtimliManifestYolu",previousPath);m.put("zincirIndeksi",chainIndex);
        m.put("eklenenParcaHashleri",addedChunks);m.put("silinenParcaHashleri",removedChunks);
        m.put("degismeyenParcaSayisi",unchangedChunks);
        m.put("deltaMode","record");
        m.put("eklenenKayitSayisi",recordDelta.optLong("eklenenKayitSayisi",-1));
        m.put("degisenKayitSayisi",recordDelta.optLong("degisenKayitSayisi",-1));
        m.put("silinenKayitSayisi",recordDelta.optLong("silinenKayitSayisi",-1));
        m.put("degismeyenKayitSayisi",recordDelta.optLong("degismeyenKayitSayisi",-1));
        m.put("kategoriFarklari",recordDelta.optJSONArray("kategoriDegisiklikleri"));
        m.put("zincirDurumu",previousId.length()==0?"Baslangic":"Bagli");
        m.put("artimYontemi","record-level-delta");
        File temp=File.createTempFile("hca_manifest_",".tmp",backups);
        File mf=new File(backups,"artimli_"+System.currentTimeMillis()+"_"+UUID.randomUUID().toString().replace("-","")+".hca");
        try{
          FileOutputStream out=new FileOutputStream(temp);
          try{out.write(m.toString().getBytes("UTF-8"));out.flush();out.getFD().sync();}finally{out.close();}
          if(!temp.renameTo(mf))throw new IOException("HCA manifest atomik olarak kaydedilemedi");
        }finally{if(temp.exists())temp.delete();}
        try{otomatikTamamlananYedegiKaydet(context,backupId,mf.getAbsolutePath(),createdAt,"artimli");}
        catch(Exception catalogError){if(mf.exists())mf.delete();throw catalogError;}
        context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).edit()
          .putLong("lastTime",createdAt).putString("lastPath",mf.getAbsolutePath())
          .putString("lastBackupId",backupId).putString("lastBackupType","artimli")
          .putLong("lastIntegrityAt",createdAt).putString("lastIntegrityResult","Dogrulandi")
          .putString("lastVerifiedBackupId",backupId).putString("lastIntegrityError","")
          .putInt("retryCount",0).commit();
        hcaYetimParcalariTemizle(backups,root);
        long finishedAt=System.currentTimeMillis();
        long processedLong=Math.max(0L,recordDelta.optLong("eklenenKayitSayisi",0L))+
          Math.max(0L,recordDelta.optLong("degisenKayitSayisi",0L))+
          Math.max(0L,recordDelta.optLong("silinenKayitSayisi",0L));
        int processed=(int)Math.min(Integer.MAX_VALUE,processedLong);
        OtomatikYedeklemeSonucu(true,operationId,backupId,"Tamamlandi","artimli",mf.getName(),
          mf.getAbsolutePath(),"",mf.length(),processed,100,startedAt,finishedAt,Math.max(0L,finishedAt-startedAt),
          "Dogrulandi",keyId,"","Artımlı yedek başarıyla oluşturuldu ve tamamlanan yedek kataloğuna kaydedildi.");
        return mf.getAbsolutePath();
      }catch(Exception e){
        long finishedAt=System.currentTimeMillis();
        if(operationId.length()==0)operationId=UUID.randomUUID().toString();
        OtomatikYedeklemeSonucu(false,operationId,"","Basarisiz","artimli","","","",0L,0,0,
          startedAt,finishedAt,Math.max(0L,finishedAt-startedAt),"Dogrulanamadi",keyId,
          "INCREMENTAL_BACKUP_FAILED","Artımlı yedek oluşturulamadı; tamamlanmamış dosya başarılı yedek olarak kaydedilmedi.");
        android.util.Log.e("HaydutlarChat","Artimli yedek hatasi",e);return "";
      }
      finally{if(kaynak!=null&&kaynak.exists())kaynak.delete();}
    }
  }

  // Yalnizca tum yerel manifestler okunup dogrulanabildiginde referanssiz HCA parcalarini siler.
  // Sifreli/bozuk/bilinmeyen manifest gorulurse guvenlik icin hicbir parcayi silmez.
  private boolean hcaYetimParcalariTemizle(File backups,File root){
    try{
      java.util.HashSet<String> kullanilan=new java.util.HashSet<String>();
      File[] manifests=backups.listFiles();
      if(manifests==null)return false;
      long simdi=System.currentTimeMillis();
      for(File mf:manifests){
        if(!mf.isFile()||!mf.getName().toLowerCase(Locale.ROOT).endsWith(".hca"))continue;
        String manifestAdi=mf.getName();
        if(manifestAdi.startsWith("hca2_import_")||manifestAdi.startsWith("haydutlar_portable_")){
          if(simdi-mf.lastModified()>24L*60L*60L*1000L&&!mf.delete())
            android.util.Log.w("HaydutlarChat","Eski yarim kalmis HCA gecici manifesti silinemedi: "+manifestAdi);
          continue;
        }
        JSONObject top=new JSONObject(dosyaOkuSinirli(mf,4L*1024L*1024L));
        String fmt=top.optString("format","");
        JSONObject manifest=top;
        if("HAYDUTLAR-HCA-PORTABLE-1".equals(fmt)){
          manifest=new JSONObject(top.getString("manifest"));
          if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format",""))||
              !top.has("chunks")||top.getJSONArray("chunks").length()!=manifest.getJSONArray("chunks").length())
            return false;
        }else if("HAYDUTLAR-HCA-LOCK-1".equals(fmt)){
          return false;
        }else if(!"HAYDUTLAR-HCA-DELTA-1".equals(fmt)&&!"HAYDUTLAR-AUTO-1".equals(fmt)){
          return false;
        }
        String innerFormat=manifest.optString("format","");
        if(!"HAYDUTLAR-HCA-DELTA-1".equals(innerFormat)&&!"HAYDUTLAR-AUTO-1".equals(innerFormat))return false;
        if("HAYDUTLAR-HCA-DELTA-1".equals(innerFormat)){
          JSONArray refs=manifest.getJSONArray("chunks");
          if(refs.length()>4096||refs.length()!=manifest.optInt("chunkCount",refs.length()))return false;
          for(int i=0;i<refs.length();i++){
            String hash=refs.getString(i);
            if(!hash.matches("[A-F0-9]{64}"))return false;
            kullanilan.add(otomatikChunkDosyaAdi(hash,manifest.optString("keyId","")));
          }
        }
      }
      File[] chunks=root.listFiles();
      if(chunks==null)return false;
      for(File file:chunks){
        String name=file.getName();
        if(name.endsWith(".chunk")){
          if(!kullanilan.contains(name)&&file.isFile()&&!file.delete())
            android.util.Log.w("HaydutlarChat","Yetim HCA parcasi silinemedi: "+name);
        }else if(name.endsWith(".tmp")&&simdi-file.lastModified()>24L*60L*60L*1000L){
          file.delete();
        }
      }
      return true;
    }catch(Exception e){
      android.util.Log.w("HaydutlarChat","HCA eski parca temizligi guvenli sekilde atlandi",e);
      return false;
    }
  }
  private String OtomatikYedeklemeArtimliYedegiGeriKurDahili(String manifestYolu){
    if(hca2DosyaMagicMi(manifestYolu,HCA2_PLAIN_MAGIC))return hca2AcikArtimliYedegiGeriKur(manifestYolu);
    ByteArrayOutputStream all=new ByteArrayOutputStream();
    ArrayList<File> yeniHcaParcalari=new ArrayList<File>();boolean hcaParcalariKalici=false;
    try{
      JSONObject m=new JSONObject(dosyaYolundanMetinOku(context,manifestYolu,90L*1024L*1024L));
      if("HAYDUTLAR-HCA-PORTABLE-1".equals(m.optString("format"))){
        JSONObject manifest=new JSONObject(m.getString("manifest"));manifest.put("portableStandalone",true);JSONArray packed=m.getJSONArray("chunks");
        if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format"))||manifest.optInt("version")!=1||
            packed.length()>4096)return "";
        JSONArray refs=manifest.getJSONArray("chunks");
        int chunkSize=manifest.optInt("chunkSize",0);
        if(refs.length()!=packed.length()||refs.length()!=manifest.optInt("chunkCount",-1)||
            chunkSize<16384||chunkSize>262144)return "";
        // Ilk gecis: butun paket parcalarini dogrula; hicbir yerel parcayi yazma.
        long toplamPaketBayt=0;MessageDigest paketOzeti=MessageDigest.getInstance("SHA-256");
        for(int i=0;i<packed.length();i++){
          JSONObject item=packed.getJSONObject(i);String hash=item.getString("hash");
          if(!hash.matches("[A-F0-9]{64}")||!hash.equals(refs.getString(i)))return "";
          byte[] part=android.util.Base64.decode(item.getString("data"),2);
          try{
            if(part.length==0||part.length>chunkSize||!sha256Hex(part).equals(hash))return "";
            toplamPaketBayt+=part.length;paketOzeti.update(part);
            if(toplamPaketBayt>64L*1024L*1024L)return "";
          }finally{Arrays.fill(part,(byte)0);}
        }
        if(toplamPaketBayt!=manifest.optLong("totalBytes",-1))return "";
        String beklenenIcerikOzeti=manifest.optString("contentHash","");
        if(beklenenIcerikOzeti.length()>0&&!beklenenIcerikOzeti.equals(hexDizisi(paketOzeti.digest())))return "";
        // Ikinci gecis: ancak tum parcalar dogrulandiktan sonra yerel sifreli parcala.
        File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");if(!root.exists()&&!root.mkdirs())return "";
        for(int i=0;i<packed.length();i++){
          JSONObject item=packed.getJSONObject(i);String hash=item.getString("hash");
          byte[] part=android.util.Base64.decode(item.getString("data"),2);
          try{
            if(!sha256Hex(part).equals(hash))throw new IOException("Tasınabilir HCA parca dogrulamasi degisti");
            String enc=otomatikChunkSifrele(context,manifest.optString("keyId",""),part);
            File cf=new File(root,otomatikChunkDosyaAdi(hash,manifest.optString("keyId","")));
            if(!cf.exists())yeniHcaParcalari.add(cf);
            dosyayiAtomikYaz(cf,enc.getBytes("UTF-8"));
          }finally{Arrays.fill(part,(byte)0);}
        }
        File dir=new File(context.getFilesDir(),"haydutlar_auto_backups");if(!dir.exists()&&!dir.mkdirs())return "";
        File mf=File.createTempFile("haydutlar_portable_",".hca",dir);
        try{
          FileOutputStream mo=new FileOutputStream(mf);
          try{mo.write(manifest.toString().getBytes("UTF-8"));mo.flush();mo.getFD().sync();}finally{mo.close();}
          String geriKurulan=OtomatikYedeklemeArtimliYedegiGeriKurDahili(mf.getAbsolutePath());
          if(geriKurulan==null||geriKurulan.length()==0)throw new IOException("HCA tasinabilir yedek geri yukleme dogrulamasindan gecemedi");
          return geriKurulan;
        }finally{mf.delete();}
      }
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(m.optString("format"))||m.optInt("version")!=1)return "";
      if(!otomatikArtimliZinciriDogrula(context,m))return "";
      if("record".equals(m.optString("deltaMode")))return otomatikArtimliTamSnapshotGetir(context,manifestYolu);
      JSONArray refs=m.getJSONArray("chunks");int chunkSize=m.optInt("chunkSize",0);
      if(refs.length()>4096||refs.length()!=m.optInt("chunkCount",-1)||chunkSize<16384||chunkSize>262144)return "";
      File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      MessageDigest geriKurOzeti=MessageDigest.getInstance("SHA-256");
      for(int i=0;i<refs.length();i++){
        String hash=refs.getString(i);if(!hash.matches("[A-F0-9]{64}"))return "";
        String enc=dosyaOkuSinirli(new File(root,otomatikChunkDosyaAdi(hash,m.optString("keyId",""))),1024L*1024L);
        byte[] part=otomatikChunkAc(context,enc);
        try{
          if(part.length==0||part.length>chunkSize||!sha256Hex(part).equals(hash))return "";
          if(all.size()+part.length>64L*1024L*1024L)return "";
          geriKurOzeti.update(part);all.write(part);
        }finally{Arrays.fill(part,(byte)0);}
      }
      if(all.size()!=m.optLong("totalBytes",-1))return "";
      String beklenenOzeti=m.optString("contentHash","");
      if(beklenenOzeti.length()>0&&!beklenenOzeti.equals(hexDizisi(geriKurOzeti.digest())))return "";
      return all.toString("UTF-8");
    }catch(Exception e){
      android.util.Log.e("HaydutlarChat","HCA artimli yedek geri yukleme hatasi",e);return "";
    }finally{
      if(!hcaParcalariKalici)for(File chunk:yeniHcaParcalari)if(chunk.exists()&&!chunk.delete())
        android.util.Log.w("HaydutlarChat","Basarisiz HCA aktarimindan kalan yeni parca silinemedi: "+chunk.getName());
    }
  }
  @SimpleFunction(description="Artımlı yedek zincirini ve parçalarını doğrular, mevcut yerel verinin geri dönüş noktasını oluşturur ve özgün snapshot içeriğini döndürür; uygulama verisine kendiliğinden yazmaz.")
  public String OtomatikYedeklemeArtimliYedegiGeriKur(String manifestYolu){
synchronized(hcaIslemKilidi){
  if(context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getBoolean("backupRunning",false))return "";
  try{
   String restored=firebaseMetniniNormalizeEt(OtomatikYedeklemeArtimliYedegiGeriKurDahili(manifestYolu));
   if(restored==null||restored.length()==0)return "";
   // Preserve the established safety behavior: checkpoint the current local data before returning restored content.
   otomatikGeriDonusNoktasiOlustur(context);
   return restored;
  }catch(Exception e){android.util.Log.e("HaydutlarChat","Artımlı geri kurma veya geri dönüş noktası oluşturma başarısız",e);return "";}
 }
  }


  // HCA2: buyuk tasinabilir yedekler icin JSON/Base64 byte[] paketi yerine
  // GZIP + AES-GCM akisli ikili zarf. Eski PORTABLE-1/LOCK-1 bicimleri okunmaya devam eder.
  private static final String HCA2_LOCK_MAGIC="HCA2LOCK";
  private static final String HCA3_LOCK_MAGIC="HCA3LOCK";
  private static final int HCA3_KDF_ITERATIONS=600000;
  private static final String HCA2_PLAIN_MAGIC="HCAP2RAW";
  private static final String HCA2_AAD="HAYDUTLAR-HCA-PORTABLE-2";
  private static final String HCA3_AAD="HAYDUTLAR-HCA-PORTABLE-3";
  private static final String HCA4_LOCK_MAGIC="HCA4LOCK";
  private static final String HCA4_AAD="HAYDUTLAR-HCA-LOCK-4";
  private boolean hca2DosyaMagicMi(String yol,String magic){
    InputStream in=null;
    try{
      in=dosyaYolundanAkisAc(context,yol);
      byte[] b=new byte[8];int pos=0,n;
      while(pos<b.length&&(n=in.read(b,pos,b.length-pos))!=-1)pos+=n;
      return pos==8&&magic.equals(new String(b,"US-ASCII"));
    }catch(Exception e){return false;}finally{if(in!=null)try{in.close();}catch(Exception ignored){}}
  }
  private boolean hca2TasinabilirPaketOlustur(String manifestYolu,String hedefYolu,String parola){
    File temp=null;byte[] salt=new byte[16],iv=new byte[12],key=null,manifestBytes=null;
    DataOutputStream data=null;DataOutputStream header=null;
    try{
      if(otomatikYedekYollariAyni(manifestYolu,hedefYolu))throw new IOException("SOURCE_TARGET_SAME: Manifest ve çıktı aynı dosya olamaz");
      if(parola==null||parola.length()<12||parola.length()>256)return false;
      String manifestText=dosyaYolundanMetinOku(context,manifestYolu,4L*1024L*1024L);
      JSONObject manifest=new JSONObject(manifestText);
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format"))||manifest.optInt("version",-1)!=1)return false;
      if("record".equals(manifest.optString("deltaMode")))manifest=otomatikTamSnapshotManifestHazirla(manifestYolu);
      if(!otomatikArtimliZinciriDogrula(context,manifest))return false;
      JSONArray refs=manifest.getJSONArray("chunks");
      int chunkSize=manifest.optInt("chunkSize",0);
      if(refs.length()>4096||refs.length()!=manifest.optInt("chunkCount",-1)||chunkSize<16384||chunkSize>262144)return false;
      manifestBytes=manifest.toString().getBytes("UTF-8");
      if(manifestBytes.length>4*1024*1024)return false;
      File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      rastgele.nextBytes(salt);rastgele.nextBytes(iv);key=parolaKdfSha256(parola,salt,HCA3_KDF_ITERATIONS,256);
      Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cipher.updateAAD(HCA3_AAD.getBytes("UTF-8"));
      temp=File.createTempFile("hca3_portable_"," .hca".trim(),context.getCacheDir());
      header=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)));
      header.write(HCA3_LOCK_MAGIC.getBytes("US-ASCII"));header.write(salt);header.write(iv);header.flush();
      CipherOutputStream encrypted=new CipherOutputStream(header,cipher);
      GZIPOutputStream gzip=new GZIPOutputStream(encrypted);
      data=new DataOutputStream(gzip);
      data.write(HCA2_PLAIN_MAGIC.getBytes("US-ASCII"));
      data.writeInt(manifestBytes.length);data.write(manifestBytes);data.writeInt(refs.length());
      MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0L;
      for(int i=0;i<refs.length();i++){
        String hash=refs.getString(i);
        if(!hash.matches("[A-F0-9]{64}"))throw new IOException("HCA manifest parca ozeti gecersiz");
        String enc=dosyaOkuSinirli(new File(root,otomatikChunkDosyaAdi(hash,manifest.optString("keyId",""))),1024L*1024L);
        byte[] part=otomatikChunkAc(context,enc);
        try{
          if(part.length==0||part.length>chunkSize||!sha256Hex(part).equals(hash))
            throw new IOException("HCA parcasi butunluk kontrolunden gecemedi: "+hash);
          total+=part.length;if(total>48L*1024L*1024L)throw new IOException("Tasinabilir HCA ham veri siniri 48 MB");
          digest.update(part);
          data.write(hash.getBytes("US-ASCII"));data.writeInt(part.length);data.write(part);
        }finally{Arrays.fill(part,(byte)0);enc=null;}
      }
      if(total!=manifest.optLong("totalBytes",-1))throw new IOException("HCA toplam veri boyutu manifest ile uyusmuyor");
      String expected=manifest.optString("contentHash","");
      if(expected.length()>0&&!expected.equals(hexDizisi(digest.digest())))
        throw new IOException("HCA toplam SHA-256 dogrulamasi basarisiz");
      data.close();data=null;header=null;
      dosyaYolundanYolaKopyala(context,temp.getAbsolutePath(),hedefYolu,64L*1024L*1024L);
      String stagedHash=otomatikYedekDosyaSha256(context,temp.getAbsolutePath());
      String targetHash=otomatikYedekDosyaSha256(context,hedefYolu);
      if(!stagedHash.equals(targetHash))throw new IOException("HCA3 çıktı dosyası yazım sonrası SHA-256 doğrulamasından geçemedi");
      hcaYetimParcalariTemizle(new File(context.getFilesDir(),"haydutlar_auto_backups"),root);
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Akisli HCA2 paketleme basarisiz",e);return false;}
    finally{
      if(data!=null)try{data.close();}catch(Exception ignored){}
      else if(header!=null)try{header.close();}catch(Exception ignored){}
      Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);
      if(key!=null)Arrays.fill(key,(byte)0);
      if(manifestBytes!=null)Arrays.fill(manifestBytes,(byte)0);
      if(temp!=null&&temp.exists())temp.delete();
    }
  }
  private boolean hca4KilitliPaketiAc(String kilitliYol,String hedefYol,String parola){
    File temp=null,compressedTemp=null;InputStream raw=null;DataInputStream header=null;
    CipherInputStream decrypted=null;FileOutputStream compressedOut=null,out=null;GZIPInputStream gzip=null;
    byte[] salt=new byte[16],iv=new byte[12],key=null,buffer=new byte[32768];
    try{
      if(parola==null||parola.length()<12||parola.length()>256)return false;
      raw=dosyaYolundanAkisAc(context,kilitliYol);if(raw==null)throw new IOException("Kilitli dosya açılamadı");
      header=new DataInputStream(new BufferedInputStream(raw));
      byte[] magic=new byte[8];header.readFully(magic);
      if(!HCA4_LOCK_MAGIC.equals(new String(magic,"US-ASCII")))return false;
      header.readFully(salt);header.readFully(iv);
      key=parolaKdfSha256(parola,salt,HCA3_KDF_ITERATIONS,256);
      Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cipher.updateAAD(HCA4_AAD.getBytes("UTF-8"));
      decrypted=new CipherInputStream(header,cipher);
      compressedTemp=File.createTempFile("hca4_cipher_"," .tmp".trim(),context.getCacheDir());
      compressedOut=new FileOutputStream(compressedTemp,false);long compressedSize=0L;int n;
      while((n=decrypted.read(buffer))!=-1){
        compressedSize+=n;if(compressedSize>80L*1024L*1024L)throw new IOException("Şifreli sıkıştırma verisi 80 MB sınırını aşıyor");
        compressedOut.write(buffer,0,n);
      }
      decrypted.close();decrypted=null;header=null;raw=null;
      compressedOut.flush();compressedOut.getFD().sync();compressedOut.close();compressedOut=null;
      temp=File.createTempFile("hca4_unlocked_"," .tmp".trim(),context.getCacheDir());
      gzip=new GZIPInputStream(new BufferedInputStream(new FileInputStream(compressedTemp)));
      out=new FileOutputStream(temp,false);long total=0L;
      while((n=gzip.read(buffer))!=-1){
        total+=n;if(total>70L*1024L*1024L)throw new IOException("Açılan yedek 70 MB sınırını aşıyor");
        out.write(buffer,0,n);
      }
      gzip.close();gzip=null;out.flush();out.getFD().sync();out.close();out=null;
      dosyaYolundanYolaKopyala(context,temp.getAbsolutePath(),hedefYol,100L*1024L*1024L);
      String stagedHash=otomatikYedekDosyaSha256(context,temp.getAbsolutePath());
      String targetHash=otomatikYedekDosyaSha256(context,hedefYol);
      if(!stagedHash.equals(targetHash))throw new IOException("HCA4 açılmış dosya hedef yazım sonrası SHA-256 doğrulamasından geçemedi");
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","HCA4 yedek kilidi acilamadi",e);return false;}
    finally{
      if(gzip!=null)try{gzip.close();}catch(Exception ignored){}
      if(decrypted!=null)try{decrypted.close();}catch(Exception ignored){}
      else if(header!=null)try{header.close();}catch(Exception ignored){}
      else if(raw!=null)try{raw.close();}catch(Exception ignored){}
      if(compressedOut!=null)try{compressedOut.close();}catch(Exception ignored){}
      if(out!=null)try{out.close();}catch(Exception ignored){}
      Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);Arrays.fill(buffer,(byte)0);
      if(key!=null)Arrays.fill(key,(byte)0);
      if(temp!=null&&temp.exists())temp.delete();if(compressedTemp!=null&&compressedTemp.exists())compressedTemp.delete();
    }
  }
  private boolean hca2KilitliPaketiAc(String kilitliYol,String hedefYol,String parola){
    File temp=null,compressedTemp=null;InputStream raw=null;DataInputStream header=null,data=null;
    CipherInputStream decrypted=null;GZIPInputStream gzip=null;FileOutputStream compressedOut=null;DataOutputStream out=null;
    byte[] salt=new byte[16],iv=new byte[12],key=null,manifestBytes=null,streamBuffer=new byte[32768];
    try{
      if(parola==null||parola.length()<12||parola.length()>256)return false;
      raw=dosyaYolundanAkisAc(context,kilitliYol);if(raw==null)throw new IOException("HCA2 dosyası açılamadı");
      header=new DataInputStream(new BufferedInputStream(raw));
      byte[] magic=new byte[8];header.readFully(magic);String magicText=new String(magic,"US-ASCII");
      int iterations;String aad;
      if(HCA2_LOCK_MAGIC.equals(magicText)){iterations=210000;aad=HCA2_AAD;}
      else if(HCA3_LOCK_MAGIC.equals(magicText)){iterations=HCA3_KDF_ITERATIONS;aad=HCA3_AAD;}
      else return false;
      header.readFully(salt);header.readFully(iv);
      key=parolaKdfSha256(parola,salt,iterations,256);
      Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cipher.updateAAD(aad.getBytes("UTF-8"));
      decrypted=new CipherInputStream(header,cipher);
      compressedTemp=File.createTempFile("hca2_cipher_"," .tmp".trim(),context.getCacheDir());
      compressedOut=new FileOutputStream(compressedTemp,false);long compressedSize=0L;int n;
      while((n=decrypted.read(streamBuffer))!=-1){
        compressedSize+=n;if(compressedSize>64L*1024L*1024L)throw new IOException("HCA2 sıkıştırılmış veri sınırı aşıldı");
        compressedOut.write(streamBuffer,0,n);
      }
      decrypted.close();decrypted=null;header=null;raw=null;
      compressedOut.flush();compressedOut.getFD().sync();compressedOut.close();compressedOut=null;
      gzip=new GZIPInputStream(new BufferedInputStream(new FileInputStream(compressedTemp)));
      data=new DataInputStream(gzip);
      byte[] plainMagic=new byte[8];data.readFully(plainMagic);
      if(!HCA2_PLAIN_MAGIC.equals(new String(plainMagic,"US-ASCII")))throw new IOException("HCA2 içerik başlığı geçersiz");
      int manifestLen=data.readInt();
      if(manifestLen<2||manifestLen>4*1024*1024)throw new IOException("HCA2 manifest boyutu geçersiz");
      manifestBytes=new byte[manifestLen];data.readFully(manifestBytes);
      JSONObject manifest=new JSONObject(new String(manifestBytes,"UTF-8"));
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format"))||manifest.optInt("version",-1)!=1)
        throw new IOException("HCA2 manifest biçimi desteklenmiyor");
      JSONArray refs=manifest.getJSONArray("chunks");int chunkSize=manifest.optInt("chunkSize",0);
      int count=data.readInt();
      if(count>4096||count<0||count!=refs.length()||count!=manifest.optInt("chunkCount",-1)||chunkSize<16384||chunkSize>262144)
        throw new IOException("HCA2 parça sayısı veya boyutu geçersiz");
      temp=File.createTempFile("hca2_unlocked_"," .hca".trim(),context.getCacheDir());
      out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)));
      out.write(HCA2_PLAIN_MAGIC.getBytes("US-ASCII"));out.writeInt(manifestLen);out.write(manifestBytes);out.writeInt(count);
      MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0L;
      for(int i=0;i<count;i++){
        byte[] hashBytes=new byte[64];data.readFully(hashBytes);String hash=new String(hashBytes,"US-ASCII");
        if(!hash.matches("[A-F0-9]{64}")||!hash.equals(refs.getString(i)))throw new IOException("HCA2 parça sırası veya özeti manifest ile uyuşmuyor");
        int len=data.readInt();if(len<=0||len>chunkSize)throw new IOException("HCA2 parça boyutu geçersiz");
        byte[] part=new byte[len];
        try{
          data.readFully(part);if(!sha256Hex(part).equals(hash))throw new IOException("HCA2 parça SHA-256 doğrulaması başarısız");
          total+=len;if(total>48L*1024L*1024L)throw new IOException("HCA2 toplam veri sınırı aşıldı");
          digest.update(part);out.write(hashBytes);out.writeInt(len);out.write(part);
        }finally{Arrays.fill(part,(byte)0);Arrays.fill(hashBytes,(byte)0);}
      }
      if(data.read()!=-1)throw new IOException("HCA2 paketinde beklenmeyen ek veri var");
      data.close();data=null;gzip=null;
      if(total!=manifest.optLong("totalBytes",-1))throw new IOException("HCA2 toplam veri boyutu doğrulanamadı");
      String expected=manifest.optString("contentHash","");
      if(expected.length()>0&&!expected.equals(hexDizisi(digest.digest())))throw new IOException("HCA2 toplam SHA-256 doğrulaması başarısız");
      out.flush();out.close();out=null;
      dosyaYolundanYolaKopyala(context,temp.getAbsolutePath(),hedefYol,64L*1024L*1024L);
      String stagedHash=otomatikYedekDosyaSha256(context,temp.getAbsolutePath());
      String targetHash=otomatikYedekDosyaSha256(context,hedefYol);
      if(!stagedHash.equals(targetHash))throw new IOException("HCA2 açılmış dosya hedef yazım sonrası SHA-256 doğrulamasından geçemedi");
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","HCA2 paket kilidi acilamadi",e);return false;}
    finally{
      if(data!=null)try{data.close();}catch(Exception ignored){}
      if(gzip!=null)try{gzip.close();}catch(Exception ignored){}
      if(decrypted!=null)try{decrypted.close();}catch(Exception ignored){}
      else if(header!=null)try{header.close();}catch(Exception ignored){}
      else if(raw!=null)try{raw.close();}catch(Exception ignored){}
      if(compressedOut!=null)try{compressedOut.close();}catch(Exception ignored){}
      if(out!=null)try{out.close();}catch(Exception ignored){}
      Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);Arrays.fill(streamBuffer,(byte)0);
      if(key!=null)Arrays.fill(key,(byte)0);if(manifestBytes!=null)Arrays.fill(manifestBytes,(byte)0);
      if(temp!=null&&temp.exists())temp.delete();if(compressedTemp!=null&&compressedTemp.exists())compressedTemp.delete();
    }
  }
  private String hca2AcikArtimliYedegiGeriKur(String yol){
    File stageRoot=null,manifestTemp=null;DataInputStream in=null;byte[] manifestBytes=null;
    ArrayList<File> yeniParcalar=new ArrayList<File>();boolean parcalarKalici=false;
    try{
      in=new DataInputStream(new BufferedInputStream(dosyaYolundanAkisAc(context,yol)));
      byte[] magic=new byte[8];in.readFully(magic);
      if(!HCA2_PLAIN_MAGIC.equals(new String(magic,"US-ASCII")))return "";
      int manifestLen=in.readInt();
      if(manifestLen<2||manifestLen>4*1024*1024)return "";
      manifestBytes=new byte[manifestLen];in.readFully(manifestBytes);
      JSONObject manifest=new JSONObject(new String(manifestBytes,"UTF-8"));String sourceKeyId=manifest.optString("keyId","");
      String localKeyId=otomatikYedekAnahtarKimligi(context,true);
      if(localKeyId==null||localKeyId.length()==0)throw new IOException("Bu cihaz için yerel HCA anahtarı hazırlanamadı");
      manifest.put("kaynakAnahtarKimligi",sourceKeyId);manifest.put("keyId",localKeyId);
      manifest.put("keyVersion",2);manifest.put("portableStandalone",true);
      manifestBytes=manifest.toString().getBytes("UTF-8");
      if(!"HAYDUTLAR-HCA-DELTA-1".equals(manifest.optString("format"))||manifest.optInt("version",-1)!=1)return "";
      JSONArray refs=manifest.getJSONArray("chunks");int chunkSize=manifest.optInt("chunkSize",0);
      int count=in.readInt();
      if(count<0||count>4096||count!=refs.length()||count!=manifest.optInt("chunkCount",-1)||chunkSize<16384||chunkSize>262144)return "";
      stageRoot=File.createTempFile("hca2_stage_","",context.getCacheDir());
      if(!stageRoot.delete()||!stageRoot.mkdirs())throw new IOException("HCA2 gecici klasoru olusturulamadi");
      MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0L;
      java.util.HashSet<String> seen=new java.util.HashSet<String>();
      for(int i=0;i<count;i++){
        byte[] hashBytes=new byte[64];in.readFully(hashBytes);
        String hash=new String(hashBytes,"US-ASCII");
        if(!hash.matches("[A-F0-9]{64}")||!hash.equals(refs.getString(i)))throw new IOException("HCA2 parca sirasi bozuk");
        int len=in.readInt();if(len<=0||len>chunkSize)throw new IOException("HCA2 parca boyutu gecersiz");
        byte[] part=new byte[len];
        try{
          in.readFully(part);
          if(!sha256Hex(part).equals(hash))throw new IOException("HCA2 parca ozeti dogrulanamadi");
          total+=len;if(total>48L*1024L*1024L)throw new IOException("HCA2 toplam veri siniri asildi");
          digest.update(part);
          if(seen.add(hash)){
            String encrypted=otomatikChunkSifrele(context,localKeyId,part);
            dosyayiAtomikYaz(new File(stageRoot,otomatikChunkDosyaAdi(hash,localKeyId)),encrypted.getBytes("UTF-8"));
          }
        }finally{Arrays.fill(part,(byte)0);Arrays.fill(hashBytes,(byte)0);}
      }
      if(in.read()!=-1)throw new IOException("HCA2 acik pakette beklenmeyen ek veri var");
      in.close();in=null;
      if(total!=manifest.optLong("totalBytes",-1))throw new IOException("HCA2 toplam boyut manifest ile uyusmuyor");
      String expected=manifest.optString("contentHash","");
      if(expected.length()>0&&!expected.equals(hexDizisi(digest.digest())))throw new IOException("HCA2 toplam SHA-256 dogrulamasi basarisiz");
      File root=new File(context.getFilesDir(),"haydutlar_auto_chunks");
      if(!root.exists()&&!root.mkdirs())throw new IOException("HCA parca klasoru olusturulamadi");
      File[] staged=stageRoot.listFiles();if(staged==null||staged.length!=seen.size())throw new IOException("HCA2 gecici parcalar eksik");
      for(File file:staged){
        File hedef=new File(root,file.getName());
        if(!hedef.exists())yeniParcalar.add(hedef);
        dosyayiAtomikKopyala(file,hedef,1024L*1024L);
      }
      File backups=new File(context.getFilesDir(),"haydutlar_auto_backups");
      if(!backups.exists()&&!backups.mkdirs())throw new IOException("HCA manifest klasoru olusturulamadi");
      manifestTemp=File.createTempFile("hca2_import_",".hca",backups);
      dosyayiAtomikYaz(manifestTemp,manifestBytes);
      String geriKurulan=OtomatikYedeklemeArtimliYedegiGeriKurDahili(manifestTemp.getAbsolutePath());
      if(geriKurulan==null||geriKurulan.length()==0)throw new IOException("HCA2 manifest/parca baglantisi dogrulanamadi");
      return geriKurulan;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","HCA2 artimli geri yukleme basarisiz",e);return "";}
    finally{
      if(!parcalarKalici)for(File chunk:yeniParcalar)if(chunk.exists()&&!chunk.delete())
        android.util.Log.w("HaydutlarChat","Basarisiz HCA2 aktarimindan kalan yeni parca silinemedi: "+chunk.getName());
      if(in!=null)try{in.close();}catch(Exception ignored){}
      if(manifestBytes!=null)Arrays.fill(manifestBytes,(byte)0);
      if(manifestTemp!=null&&manifestTemp.exists()&&!manifestTemp.delete())android.util.Log.w("HaydutlarChat","HCA2 gecici manifest dosyasi silinemedi: "+manifestTemp.getAbsolutePath());
       if(stageRoot!=null&&stageRoot.exists()){File[] files=stageRoot.listFiles();if(files!=null)for(File file:files)file.delete();stageRoot.delete();}
    }
  }

  private boolean OtomatikYedeklemeTasinabilirArtimliPaketiOlusturSonuc(String manifestYolu,String hedefYolu,String parola){
    return hca2TasinabilirPaketOlustur(manifestYolu,hedefYolu,parola);
  }

  @SimpleFunction(description="Artımlı yedek zincirini bağımsız HCA3 pakete aktarır; kaynak kimliği/zaman metadatasını korur, PBKDF2-HMAC-SHA256 600.000 iterasyon ve AES-256-GCM kullanır. Başka cihazda açıldığında parçalar o cihazın yerel anahtarına yeniden bağlanır.")
  public void OtomatikYedeklemeTasinabilirArtimliPaketiOlustur(String manifestYolu,String hedefYolu,String parola) {
    boolean sonuc=false;
    synchronized(hcaIslemKilidi){
      if(!context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE).getBoolean("backupRunning",false))
        sonuc=OtomatikYedeklemeTasinabilirArtimliPaketiOlusturSonuc(manifestYolu,hedefYolu,parola);
    }
    IslemSonucu("OtomatikYedeklemeTasinabilirArtimliPaketiOlustur", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  private static byte[] parolaKdfSha256(String parola,byte[] salt,int iterations,int bits)throws Exception{
    if(parola==null)throw new IllegalArgumentException("Parola bos");
    char[] chars=parola.toCharArray();
    try{return pbkdf2HmacSha256(chars,salt,iterations,bits);}
    finally{Arrays.fill(chars,'\0');}
  }

  private static String hcaLock2Aad(String saltB64,String ivB64){
    return "HAYDUTLAR-HCA-LOCK-2\\nVERSION=2\\nKDF=PBKDF2-HMAC-SHA256\\nITERATIONS="+HCA3_KDF_ITERATIONS+
      "\\nCIPHER=AES-256-GCM\\nCOMPRESSION=GZIP\\nSALT="+saltB64+"\\nIV="+ivB64;
  }
  private boolean OtomatikYedeklemeParolaylaKilitleSonuc(String kaynakYolu,String hedefYolu,String parola){
    File temp=null;InputStream in=null;FileOutputStream rawOut=null;DataOutputStream header=null;
    byte[] salt=new byte[16],iv=new byte[12],key=null,buffer=new byte[32768];
    try{
      if(otomatikYedekYollariAyni(kaynakYolu,hedefYolu))throw new IOException("SOURCE_TARGET_SAME: Kaynak ve hedef aynı dosya olamaz");
      if(parola==null||parola.length()<12||parola.length()>256)return false;
      in=dosyaYolundanAkisAc(context,kaynakYolu);
      if(in==null)return false;
      rastgele.nextBytes(salt);rastgele.nextBytes(iv);
      key=parolaKdfSha256(parola,salt,HCA3_KDF_ITERATIONS,256);
      Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      cipher.updateAAD(HCA4_AAD.getBytes("UTF-8"));
      temp=File.createTempFile("hca4_lock_"," .hca".trim(),context.getCacheDir());
      rawOut=new FileOutputStream(temp,false);
      header=new DataOutputStream(new BufferedOutputStream(rawOut));
      header.write(HCA4_LOCK_MAGIC.getBytes("US-ASCII"));header.write(salt);header.write(iv);header.flush();
      final DataOutputStream keepOpen=header;
      java.io.OutputStream nonClosing=new java.io.FilterOutputStream(keepOpen){
        @Override public void close() throws IOException { flush(); }
      };
      CipherOutputStream encrypted=new CipherOutputStream(nonClosing,cipher);
      GZIPOutputStream gzip=new GZIPOutputStream(encrypted);
      long total=0L;int n;
      try{
        while((n=in.read(buffer))!=-1){
          total+=n;if(total>70L*1024L*1024L)throw new IOException("Kilitlenecek yedek 70 MB sinirini asiyor");
          gzip.write(buffer,0,n);
        }
      }finally{gzip.close();}
      header.flush();rawOut.getFD().sync();header.close();header=null;rawOut=null;
      dosyaYolundanYolaKopyala(context,temp.getAbsolutePath(),hedefYolu,100L*1024L*1024L);
      return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Akisli HCA3 yedek kilitleme basarisiz",e);return false;}
    finally{
      if(in!=null)try{in.close();}catch(Exception ignored){}
      if(header!=null)try{header.close();}catch(Exception ignored){}
      if(rawOut!=null)try{rawOut.close();}catch(Exception ignored){}
      Arrays.fill(salt,(byte)0);Arrays.fill(iv,(byte)0);Arrays.fill(buffer,(byte)0);
      if(key!=null)Arrays.fill(key,(byte)0);
      if(temp!=null&&temp.exists())temp.delete();
    }
  }

  @SimpleFunction(description="HCA4 akışlı genel yedek kilidi; GZIP + PBKDF2-HMAC-SHA256 600.000 iterasyon + AES-256-GCM kullanır. Kaynak ve hedef aynı dosya olamaz; çıktı yazım sonrası SHA-256 ile doğrulanır; eski LOCK-1/2 paketleriyle uyumludur.")
  public void OtomatikYedeklemeParolaylaKilitle(String kaynakYolu,String hedefYolu,String parola) {
    boolean sonuc = OtomatikYedeklemeParolaylaKilitleSonuc(kaynakYolu, hedefYolu, parola);
    IslemSonucu("OtomatikYedeklemeParolaylaKilitle", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
  private boolean OtomatikYedeklemeKilidiniAcSonuc(String kilitliYol,String parola,String hedefYol){
    if(otomatikYedekYollariAyni(kilitliYol,hedefYol))return false;
    if(hca2DosyaMagicMi(kilitliYol,HCA4_LOCK_MAGIC))
      return hca4KilitliPaketiAc(kilitliYol,hedefYol,parola);
    if(hca2DosyaMagicMi(kilitliYol,HCA2_LOCK_MAGIC)||hca2DosyaMagicMi(kilitliYol,HCA3_LOCK_MAGIC))
      return hca2KilitliPaketiAc(kilitliYol,hedefYol,parola);
    byte[] plain=null,key=null,compressed=null,encrypted=null;
    try{
      if(parola==null||parola.length()<12||parola.length()>256)return false;
      JSONObject j=new JSONObject(dosyaYolundanMetinOku(context,kilitliYol,100L*1024L*1024L));
      String format=j.optString("format","");
      boolean legacy="HAYDUTLAR-HCA-LOCK-1".equals(format)&&j.optInt("version")==1;
      boolean current="HAYDUTLAR-HCA-LOCK-2".equals(format)&&j.optInt("version")==2&&
        HCA3_KDF_ITERATIONS==j.optInt("iterations",-1)&&"PBKDF2-HMAC-SHA256".equals(j.optString("kdf"))&&
        "AES-256-GCM".equals(j.optString("cipher"))&&"GZIP".equals(j.optString("compression"));
      if(!legacy&&!current)return false;
      byte[] salt=android.util.Base64.decode(j.getString("salt"),2);
      byte[] iv=android.util.Base64.decode(j.getString("iv"),2);
      encrypted=android.util.Base64.decode(j.getString("data"),2);
      if(salt.length!=16||iv.length!=12)return false;
      int iterations=legacy?210000:HCA3_KDF_ITERATIONS;key=parolaKdfSha256(parola,salt,iterations,256);
      Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
      c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
      if(current)c.updateAAD(hcaLock2Aad(android.util.Base64.encodeToString(salt,2),android.util.Base64.encodeToString(iv,2)).getBytes("UTF-8"));
      compressed=c.doFinal(encrypted);plain=gunzipBytes(compressed,70L*1024L*1024L);
      boolean recognized=false;
      if(plain.length>=8){
        String magic=new String(plain,0,8,"US-ASCII");
        if(HCA2_LOCK_MAGIC.equals(magic)||HCA3_LOCK_MAGIC.equals(magic)||HCA2_PLAIN_MAGIC.equals(magic))recognized=true;
      }
      String prefix=new String(plain,0,Math.min(32,plain.length),"UTF-8");
      if(prefix.startsWith("HAYDUTLAR-TXT-BACKUP-1")||prefix.startsWith("HAYDUTLAR-TXT-BACKUP-2")||prefix.startsWith("HAYDUTLAR-HKEY-1")||
        prefix.startsWith("HAYDUTLAR-HKEY-2"))recognized=true;
      if(!recognized){
        try{
          JSONObject check=new JSONObject(new String(plain,"UTF-8"));String fmt=check.optString("format");
          recognized="HAYDUTLAR-AUTO-1".equals(fmt)||"HAYDUTLAR-HCA-DELTA-1".equals(fmt)||
            "HAYDUTLAR-HCA-PORTABLE-1".equals(fmt)||"HAYDUTLAR-HCA-LOCK-1".equals(fmt)||
            "HAYDUTLAR-HCA-LOCK-2".equals(fmt);
        }catch(Exception ignored){}
      }
      if(!recognized)return false;
      otomatikGuvenliDosyaYaz(context,hedefYol,plain,70L*1024L*1024L);return true;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","HCA yedek kilidi acilamadi",e);return false;}
    finally{if(plain!=null)Arrays.fill(plain,(byte)0);if(key!=null)Arrays.fill(key,(byte)0);
      if(compressed!=null)Arrays.fill(compressed,(byte)0);if(encrypted!=null)Arrays.fill(encrypted,(byte)0);}
  }

  @SimpleFunction(description="HCA4, HCA3/LOCK-2 ve geriye dönük HCA2/LOCK-1 parola korumalı paketlerini doğrulayarak açar. Kaynak/hedef aynı olamaz; çıktı yazım sonrası SHA-256 ile doğrulanır. AES-GCM parola ve bozulma hataları ortak bildirilir.")
  public void OtomatikYedeklemeKilidiniAc(String kilitliYol,String parola,String hedefYol) {
    boolean sonuc = OtomatikYedeklemeKilidiniAcSonuc(kilitliYol, parola, hedefYol);
    IslemSonucu("OtomatikYedeklemeKilidiniAc", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }
    private void akilliBildirim(String anahtar,int id,String baslik,String icerik) {
    if (kayit.getBoolean(anahtar,false) && bildirimMotoru!=null) {
      String kimlik=bildirimMotoru.yeniKimlik();
      JSONObject veri=new JSONObject();
      try { veri.put("Kategori","Yedekleme"); veri.put("Kaynak","YerelYedekleme"); veri.put("EskiIslemKimligi",id); }
      catch(Exception ignored) {}
      bildirimMotoru.goster(kimlik,baslik,icerik,5,"","","",veri);
    }
  }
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

  @SimpleFunction(description="Yerel hava efektlerini Android ekranında mevcut Canvas çizimiyle gösterir.")
  public void HavaEfektleriniEkranaUygula() {
    boolean sonuc = HavaEfektleriniEkranaUygulaSonuc();
    IslemSonucu("HavaEfektleriniEkranaUygula", sonuc, sonuc ? "Islem basariyla tamamlandi." : "Islem gerceklestirilemedi.");
  }

  @SimpleFunction(description="Ekrandaki yerel hava animasyon katmanını kaldırır; diğer AIX özelliklerini etkilemez.")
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

  @SimpleFunction(description="Yerel hava görünümünü seç: kar, yağmur, sis, bulut, güneş, fırtına veya temiz. Gerçek hava verisi almaz. Geçersiz değer verilirse mevcut efektler korunur.")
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
  @SimpleFunction(description="Kar animasyonunu bağımsız açar veya kapatır.") public void KarEfektiniEtkinlestir(boolean etkin){havaAyarla("kar",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Yağmur animasyonunu bağımsız açar veya kapatır.") public void YagmurEfektiniEtkinlestir(boolean etkin){havaAyarla("yagmur",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Sis efektini bağımsız açar veya kapatır.") public void SisEfektiniEtkinlestir(boolean etkin){havaAyarla("sis",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Bulut efektini bağımsız açar veya kapatır.") public void BulutEfektiniEtkinlestir(boolean etkin){havaAyarla("bulut",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Güneş efektini bağımsız açar veya kapatır.") public void GunesEfektiniEtkinlestir(boolean etkin){havaAyarla("gunes",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Fırtına ve şimşek efektini bağımsız açar veya kapatır.") public void FirtinaEfektiniEtkinlestir(boolean etkin){havaAyarla("firtina",etkin);HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Tüm yerel hava efektlerini kapatır.") public void TumHavaEfektleriniKapat(){havaAyarla("kar",false);havaAyarla("yagmur",false);havaAyarla("sis",false);havaAyarla("bulut",false);havaAyarla("gunes",false);havaAyarla("firtina",false);havaGorunumunuYenile();}
  @SimpleFunction(description="Animasyon yoğunluğunu 1-100 aralığında ayarlar.") public void EfektYogunluguAyarla(int yogunluk){kayit.edit().putInt("yerel_hava_yogunluk",Math.max(1,Math.min(100,yogunluk))).apply();havaGorunumunuYenile();}
  @SimpleFunction(description="Otomatik yerel gündüz/gece temasını açar veya kapatır.") public void DinamikTemayiEtkinlestir(boolean etkin){kayit.edit().putBoolean("yerel_hava_dinamik_tema",etkin).apply();HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}
  @SimpleFunction(description="Tema modunu otomatik, gündüz veya gece olarak ayarlar.") public void GunduzGeceModuAyarla(String mod){if(mod==null)return;String m=mod.trim().toLowerCase(Locale.ROOT);if(m.equals("otomatik")||m.equals("gunduz")||m.equals("gece")){kayit.edit().putString("yerel_hava_tema",m).apply();HavaEfektleriniEkranaUygulaSonuc();havaGorunumunuYenile();}}

  @SimpleEvent(description="Yerel hava efekti seçimi değiştiğinde tetiklenir.")
  public void HavaEfektiDegisti(String kosul){EventDispatcher.dispatchEvent(this,"HavaEfektiDegisti",kosul);}


  // API21 AES fallback, persistent HCB recovery and stable message-ID dedupe finalized.
  // Final CI descriptor alignment.
  // Trigger final HCB sidecar and message-ID validation build.
  // Trigger notification success-path validation.
  // Trigger complete A-Z static audit build after HCB recovery edge-case fix.
  // Trigger final validator alignment build.
  // Rebuild after HCB recovery path validation.
  // Trigger final A-Z verification after UUID/path checks.
  // Trigger final source validator alignment.


  private GeciciDepolamaIzleme.Dinleyici geciciDepolamaDinleyicisiOlustur() {
    return new GeciciDepolamaIzleme.Dinleyici() {
      public void sistemBaslatildi(boolean basarili,String aciklama) { GeciciDepolamaSistemiBaslatildi(basarili,aciklama); }
      public void taramaTamamlandi(String sonuc) { GeciciDepolamaTaramasiTamamlandi(sonuc); }
      public void bilgilerHazir(String sonuc) { GeciciDepolamaBilgileriHazir(sonuc); }
      public void esikKontrolEdildi(String sonuc) { DepolamaEsigiKontrolEdildi(sonuc); }
      public void esikAsildi(String klasor,String sonuc) { DepolamaEsigiAsildi(klasor,sonuc); }
      public void esikNormaleDondu(String klasor,String sonuc) { DepolamaEsigiNormaleDondu(klasor,sonuc); }
      public void uyariOlusturuldu(String klasor,String bildirimKimligi) { DepolamaUyarisiOlusturuldu(klasor,bildirimKimligi); }
      public void ekranBelirlendi(String klasor,String ekranAdi,boolean basarili,String aciklama) { BildirimEkraniBelirlendi(klasor,ekranAdi,basarili,aciklama); }
      public void ekranAcildi(String klasor,String ekranAdi,boolean basarili,String aciklama) { BildirimEkraniAcildi(klasor,ekranAdi,basarili,aciklama); }
      public void zamanlamaAyarlandi(int dakika,boolean basarili,String aciklama) { GeciciDepolamaZamanlamasiAyarlandi(dakika,basarili,aciklama); }
      public void sistemDurduruldu(boolean basarili,String aciklama) { GeciciDepolamaSistemiDurduruldu(basarili,aciklama); }
      public void hata(String kod,String aciklama) { GeciciDepolamaHatasi(kod,aciklama); }
      public void taramaBitti() { }
      public void klasorTaramasiTamamlandi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,boolean basarili,boolean tamTarama,long kontrolZamani,String hata) { GeciciDepolamaKlasorTaramasiTamamlandi(klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,basarili,tamTarama,kontrolZamani,hata); }
      public void genelTaramaTamamlandi(long toplamDosyaSayisi,int basariliKlasorSayisi,int hataliKlasorSayisi,boolean tamTarama,long kontrolZamani) { GeciciDepolamaGenelTaramasiTamamlandi(toplamDosyaSayisi,basariliKlasorSayisi,hataliKlasorSayisi,tamTarama,kontrolZamani); }
      public void altKlasorTaramasiTamamlandi(String anaKlasor,String altKlasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,boolean basarili,boolean tamTarama,long kontrolZamani,String hata) { GeciciDepolamaAltKlasorTaramasiTamamlandi(anaKlasor,altKlasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,basarili,tamTarama,kontrolZamani,hata); }
      public void klasorEsigiKontrolEdildi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long esigeKalanBayt,String esigeKalanBoyut,long asimBayt,String asimBoyut,boolean esikAsildi,boolean basarili,long kontrolZamani,String hata) { DepolamaKlasorEsigiKontrolEdildi(klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,esikBayt,esikBoyut,esigeKalanBayt,esigeKalanBoyut,asimBayt,asimBoyut,esikAsildi,basarili,kontrolZamani,hata); }
      public void klasorEsigiAsildi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long asimBayt,String asimBoyut,long kontrolZamani) { DepolamaKlasorEsigiAsildi(klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,esikBayt,esikBoyut,asimBayt,asimBoyut,kontrolZamani); }
      public void klasorEsigiNormaleDondu(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long esigeKalanBayt,String esigeKalanBoyut,long kontrolZamani) { DepolamaKlasorEsigiNormaleDondu(klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,esikBayt,esikBoyut,esigeKalanBayt,esigeKalanBoyut,kontrolZamani); }
    };
  }

  @SimpleFunction(description="AIX tarafından oluşturulan HaydutlarChat/GeciciMedya klasöründeki Dosya, Ses, Muzik ve Video dizinleri için bağımsız izleme sistemini başlatır, zamanlamayı kurar ve ilk taramayı yapar.")
  public void GeciciDepolamaSisteminiBaslat() {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.baslat(context,d);
  }

  @SimpleFunction(description="Geçici medya klasörlerini hemen tarar. Sonuç uygulama içi rapor olaylarına aktarılır; bu işlem tek başına sistem bildirimi oluşturmaz.")
  public void GeciciDepolamaTaramasiniBaslat() {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.taramayiBaslat(context,d);
  }

  @SimpleFunction(description="Son taramanın klasör bazlı dosya sayısı, kullanılan alanı, genel toplamı ve tarama zamanını GeciciDepolamaBilgileriHazir olayıyla verir.")
  public void GeciciDepolamaBilgileriniGetir() {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.bilgileriGetir(context,d);
  }

  @SimpleFunction(description="Son tam tarama sonuçlarına göre Dosya, Ses, Muzik ve Video depolama eşiklerini ayrı ayrı kontrol eder.")
  public void DepolamaEsikleriniKontrolEt() {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.esikleriKontrolEt(context,d);
  }

  @SimpleFunction(description="Eşiği ilk kez aşan klasörler için yalnızca Android sistem bildirim alanında bağımsız uyarı oluşturur. Uygulama içi bildirim kartı veya liste oluşturmaz.")
  public void DepolamaUyarisiOlustur() {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.uyarilariOlustur(context,d);
  }

  @SimpleFunction(description="Belirtilen geçici medya klasörüne ait sistem bildiriminin işlem düğmesinde açılacak Kodular ekranını belirler. Klasör: Dosya, Ses, Muzik veya Video.")
  public void BildirimEkraniniBelirle(String klasor,String ekranAdi) {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.ekranBelirle(context,klasor,ekranAdi,d);
  }

  @SimpleFunction(description="Arka plan geçici depolama taramasının aralığını dakika olarak ayarlar. En düşük değer 15 dakikadır; Android gerçek çalışma zamanını pil ve sistem koşullarına göre belirleyebilir.")
  public void GeciciDepolamaZamanlamasiniAyarla(int dakika) {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.zamanlamaAyarla(context,dakika,d);
  }

  @SimpleFunction(description="Geçici depolama izleme sistemini ve planlanmış taramaları durdurur. Mevcut Android sistem bildirimlerini ve ekran yönlendirme ayarlarını silmez.")
  public void GeciciDepolamaSisteminiDurdur() {
    GeciciDepolamaIzleme.Dinleyici d=geciciDepolamaDinleyicisiOlustur();
    GeciciDepolamaIzleme.dinleyiciAyarla(d);
    GeciciDepolamaIzleme.durdur(context,d);
  }

  @SimpleEvent(description="Geçici depolama sistemi başlatıldığında veya başlatılamadığında sonucu verir.")
  public void GeciciDepolamaSistemiBaslatildi(boolean basarili,String aciklama) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaSistemiBaslatildi",basarili,aciklama); }

  @SimpleEvent(description="Dört geçici medya klasörünün taraması tamamlandığında ayrıntılı tarama raporunu verir.")
  public void GeciciDepolamaTaramasiTamamlandi(String sonuc) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaTaramasiTamamlandi",sonuc); }

  @SimpleEvent(description="Klasör bazlı dosya sayısı, kullanılan alan, genel toplam ve son tarama zamanını metin raporu olarak verir. Bu bir uygulama içi istatistik sonucudur, Android bildirimi değildir.")
  public void GeciciDepolamaBilgileriHazir(String sonuc) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaBilgileriHazir",sonuc); }

  @SimpleEvent(description="Dört klasörün eşik kontrolü sonucunu metin raporu olarak verir.")
  public void DepolamaEsigiKontrolEdildi(String sonuc) { EventDispatcher.dispatchEvent(this,"DepolamaEsigiKontrolEdildi",sonuc); }

  @SimpleEvent(description="Bir klasörün depolama eşiği ilk kez aşıldığında klasör adı ve ayrıntılı sonuçla tetiklenir.")
  public void DepolamaEsigiAsildi(String klasor,String sonuc) { EventDispatcher.dispatchEvent(this,"DepolamaEsigiAsildi",klasor,sonuc); }

  @SimpleEvent(description="Klasör kullanımı eşik değerine eşit veya altına indiğinde tetiklenir.")
  public void DepolamaEsigiNormaleDondu(String klasor,String sonuc) { EventDispatcher.dispatchEvent(this,"DepolamaEsigiNormaleDondu",klasor,sonuc); }

  @SimpleEvent(description="Android sistem bildirimi oluşturulduğunda klasör ve bildirim kimliğini verir.")
  public void DepolamaUyarisiOlusturuldu(String klasor,String bildirimKimligi) { EventDispatcher.dispatchEvent(this,"DepolamaUyarisiOlusturuldu",klasor,bildirimKimligi); }

  @SimpleEvent(description="Klasör için bildirim hedef ekranı kaydedildiğinde veya geçersiz olduğunda sonucu verir.")
  public void BildirimEkraniBelirlendi(String klasor,String ekranAdi,boolean basarili,String aciklama) { EventDispatcher.dispatchEvent(this,"BildirimEkraniBelirlendi",klasor,ekranAdi,basarili,aciklama); }

  @SimpleEvent(description="Sistem bildiriminin işlem düğmesi seçilen uygulama ekranını açtığında veya açamadığında sonucu verir.")
  public void BildirimEkraniAcildi(String klasor,String ekranAdi,boolean basarili,String aciklama) { EventDispatcher.dispatchEvent(this,"BildirimEkraniAcildi",klasor,ekranAdi,basarili,aciklama); }

  @SimpleEvent(description="Arka plan tarama aralığı kaydedildiğinde veya ayarlanamadığında sonucu verir.")
  public void GeciciDepolamaZamanlamasiAyarlandi(int dakika,boolean basarili,String aciklama) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaZamanlamasiAyarlandi",dakika,basarili,aciklama); }

  @SimpleEvent(description="Geçici depolama izleme sistemi durdurulduğunda sonucu verir.")
  public void GeciciDepolamaSistemiDurduruldu(boolean basarili,String aciklama) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaSistemiDurduruldu",basarili,aciklama); }

  @SimpleEvent(description="Depolama izni, klasör erişimi, tarama, eşik, bildirim veya yönlendirme hatalarını kod ve açıklamayla verir.")
  public void GeciciDepolamaHatasi(String kod,String aciklama) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaHatasi",kod,aciklama); }

  @SimpleEvent(description="Her izlenen klasörün tarama sonucunu ayrı parametrelerle verir.")
  public void GeciciDepolamaKlasorTaramasiTamamlandi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,boolean basarili,boolean tamTarama,long kontrolZamani,String hata) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaKlasorTaramasiTamamlandi",klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,basarili,tamTarama,kontrolZamani,hata); }

  @SimpleEvent(description="Dört ana klasörün taraması bittiğinde yalnızca genel durum sayaçlarını bir kez verir.")
  public void GeciciDepolamaGenelTaramasiTamamlandi(long toplamDosyaSayisi,int basariliKlasorSayisi,int hataliKlasorSayisi,boolean tamTarama,long kontrolZamani) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaGenelTaramasiTamamlandi",toplamDosyaSayisi,basariliKlasorSayisi,hataliKlasorSayisi,tamTarama,kontrolZamani); }

  @SimpleEvent(description="Her alt klasörün kendi alt ağacındaki dosya ve byte toplamını ayrı verir; ana klasör toplamına eklenmez.")
  public void GeciciDepolamaAltKlasorTaramasiTamamlandi(String anaKlasor,String altKlasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,boolean basarili,boolean tamTarama,long kontrolZamani,String hata) { EventDispatcher.dispatchEvent(this,"GeciciDepolamaAltKlasorTaramasiTamamlandi",anaKlasor,altKlasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,basarili,tamTarama,kontrolZamani,hata); }

  @SimpleEvent(description="Her ana klasörün eşik kontrolünü byte ve okunabilir boyut alanlarıyla ayrı verir.")
  public void DepolamaKlasorEsigiKontrolEdildi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long esigeKalanBayt,String esigeKalanBoyut,long asimBayt,String asimBoyut,boolean esikAsildi,boolean basarili,long kontrolZamani,String hata) { EventDispatcher.dispatchEvent(this,"DepolamaKlasorEsigiKontrolEdildi",klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,esikBayt,esikBoyut,esigeKalanBayt,esigeKalanBoyut,asimBayt,asimBoyut,esikAsildi,basarili,kontrolZamani,hata); }

  @SimpleEvent(description="Bir klasör eşiği ilk kez aştığında yalnızca o klasörün ayrı metriklerini verir.")
  public void DepolamaKlasorEsigiAsildi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long asimBayt,String asimBoyut,long kontrolZamani) { EventDispatcher.dispatchEvent(this,"DepolamaKlasorEsigiAsildi",klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,esikBayt,esikBoyut,asimBayt,asimBoyut,kontrolZamani); }

  @SimpleEvent(description="Önceden aşımda olan klasör normale döndüğünde yalnızca o klasörün ayrı metriklerini verir.")
  public void DepolamaKlasorEsigiNormaleDondu(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long esigeKalanBayt,String esigeKalanBoyut,long kontrolZamani) { EventDispatcher.dispatchEvent(this,"DepolamaKlasorEsigiNormaleDondu",klasor,dosyaSayisi,kullanilanBayt,kullanilanBoyut,esikBayt,esikBoyut,esigeKalanBayt,esigeKalanBoyut,kontrolZamani); }

}

// CI: build cleaned AIX artifact.

// Build trigger: unified status-time engine validation correction.

// Build trigger: four direct-text time blocks and updated AIX validation.

// Build trigger: exact legacy block-name validation.

// Build trigger: corrected exact-name regex validation.
