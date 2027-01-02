package com.haydutlar.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Independent, read-only scanner and system-notification engine for AIX-owned temporary media folders. */
final class GeciciDepolamaIzleme {
  interface Dinleyici {
    void sistemBaslatildi(boolean basarili,String aciklama);
    void taramaTamamlandi(String sonuc);
    void bilgilerHazir(String sonuc);
    void esikKontrolEdildi(String sonuc);
    void esikAsildi(String klasor,String sonuc);
    void esikNormaleDondu(String klasor,String sonuc);
    void uyariOlusturuldu(String klasor,String bildirimKimligi);
    void ekranBelirlendi(String klasor,String ekranAdi,boolean basarili,String aciklama);
    void ekranAcildi(String klasor,String ekranAdi,boolean basarili,String aciklama);
    void zamanlamaAyarlandi(int dakika,boolean basarili,String aciklama);
    void sistemDurduruldu(boolean basarili,String aciklama);
    void hata(String kod,String aciklama);
    void taramaBitti();
    void klasorTaramasiTamamlandi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,boolean basarili,boolean tamTarama,long kontrolZamani,String hata);
    void genelTaramaTamamlandi(long toplamDosyaSayisi,int basariliKlasorSayisi,int hataliKlasorSayisi,boolean tamTarama,long kontrolZamani);
    void altKlasorTaramasiTamamlandi(String anaKlasor,String altKlasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,boolean basarili,boolean tamTarama,long kontrolZamani,String hata);
    void klasorEsigiKontrolEdildi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long esigeKalanBayt,String esigeKalanBoyut,long asimBayt,String asimBoyut,boolean esikAsildi,boolean basarili,long kontrolZamani,String hata);
    void klasorEsigiAsildi(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long asimBayt,String asimBoyut,long kontrolZamani);
    void klasorEsigiNormaleDondu(String klasor,long dosyaSayisi,long kullanilanBayt,String kullanilanBoyut,long esikBayt,String esikBoyut,long esigeKalanBayt,String esigeKalanBoyut,long kontrolZamani);
  }

  static final String PREFS = "haydutlar_gecici_depolama_izleme_v2";
  static final String ACTION_OPEN = "com.haydutlar.chat.GECICI_DEPOLAMA_OPEN_V2";
  static final String ACTION_ACTION = "com.haydutlar.chat.GECICI_DEPOLAMA_ACTION_V2";
  private static final String[] FOLDERS = {"Dosya","Ses","Muzik","Video"};
  private static final long[] LIMITS = {400L*1024L*1024L,500L*1024L*1024L,5L*1024L*1024L*1024L,10L*1024L*1024L*1024L};
  private static final int[] IDS = {0x48434721,0x48434722,0x48434723,0x48434724};
  private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
  private static volatile Dinleyici listener;
  private GeciciDepolamaIzleme() {}

  static void dinleyiciAyarla(Dinleyici d) { listener=d; }
  static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE); }

  static void baslat(final Context c,final Dinleyici d) {
    dinleyiciAyarla(d);
    try {
      SharedPreferences p=prefs(c);
      if(p.getBoolean("enabled",false)) {
        if(d!=null)d.sistemBaslatildi(true,"Geçici depolama sistemi zaten çalışıyor.");
        return;
      }
      File root=kokDizini(c,true);
      for(String name:FOLDERS) {
        File dir=new File(root,name);
        if(!dir.isDirectory()&&!dir.mkdirs()) throw new IOException("Geçici medya alt klasörü oluşturulamadı: "+name);
        guvenliAltKlasor(root,dir);
        if(!dir.canRead()) throw new IOException("Geçici medya alt klasörü okunamıyor: "+name);
      }
      p.edit().putBoolean("enabled",true).apply();
      zamanlamayiUygula(c);
      if(d!=null)d.sistemBaslatildi(true,"Geçici depolama sistemi başlatıldı.");
      kontrolEt(c,d);
    } catch(Exception e) {
      if(d!=null)d.sistemBaslatildi(false,e.getMessage()==null?"Geçici depolama sistemi başlatılamadı.":e.getMessage());
      hata(d,hataKodu(e),e.getMessage());
    }
  }

  static void durdur(Context c,Dinleyici d) {
    prefs(c).edit().putBoolean("enabled",false).apply();
    GeciciDepolamaTaramaServisi.durdur(c);
    if(d!=null)d.sistemDurduruldu(true,"Yeni ve planlanmış taramalar durduruldu. Mevcut bildirimler korundu.");
  }

  static void taramayiBaslat(Context c,Dinleyici d) {
    if(!prefs(c).getBoolean("enabled",false)) { hata(d,"SISTEM_DURDURULMUS","Önce GeciciDepolamaSisteminiBaslat çağrılmalıdır."); return; }
    kontrolEt(c,d);
  }

  static void bilgileriGetir(Context c,Dinleyici d) {
    String report=prefs(c).getString("lastReport","");
    if(report.length()==0) { hata(d,"TARAMA_VERISI_YOK","Henüz başarılı bir geçici depolama taraması bulunmuyor."); return; }
    if(d!=null)d.bilgilerHazir(report);
  }

  static void esikleriKontrolEt(Context c,Dinleyici d) {
    String raw=prefs(c).getString("lastReport","");
    if(raw.length()==0) { hata(d,"TARAMA_VERISI_YOK","Eşik kontrolü için önce tarama yapılmalıdır."); return; }
    try {
      JSONObject report=new JSONObject(raw);
      JSONObject checked=esikRaporu(report);
      if(d!=null)d.esikKontrolEdildi(checked.toString());
      klasorEsikOlaylariniGonder(report,d);
      if(report.optBoolean("tamTarama",false))uyarilariOlustur(c,report,d);
    } catch(Exception e) { hata(d,"ESIK_KONTROL_HATASI",e.getMessage()); }
  }

  static void uyarilariOlustur(Context c,Dinleyici d) {
    String raw=prefs(c).getString("lastReport","");
    if(raw.length()==0) { hata(d,"TARAMA_VERISI_YOK","Uyarı oluşturmak için önce tarama yapılmalıdır."); return; }
    try { uyarilariOlustur(c,new JSONObject(raw),d); }
    catch(Exception e) { hata(d,"UYARI_OLUSTURMA_HATASI",e.getMessage()); }
  }

  static void ekranBelirle(Context c,String folder,String screen,Dinleyici d) {
    try {
      if(!klasorGecerli(folder))throw new IllegalArgumentException("Klasör Dosya, Ses, Muzik veya Video olmalıdır.");
      String value=ekranAdiDogrula(screen);
      ekranEtkinliginiDogrula(c,value);
      JSONObject routes=new JSONObject(prefs(c).getString("screenRoutes","{}"));
      routes.put(folder,value);
      if(!prefs(c).edit().putString("screenRoutes",routes.toString()).commit())throw new IOException("Bildirim ekranı kalıcı olarak kaydedilemedi.");
      if(d!=null)d.ekranBelirlendi(folder,value,true,"Bildirim hedef ekranı kaydedildi.");
    } catch(Exception e) {
      if(d!=null)d.ekranBelirlendi(folder,screen==null?"":screen,false,e.getMessage()==null?"Ekran adı geçersiz.":e.getMessage());
      hata(d,"BILDIRIM_EKRANI_GECERSIZ",e.getMessage());
    }
  }

  static void zamanlamaAyarla(Context c,int dakika,Dinleyici d) {
    try {
      if(dakika<15||dakika>10080)throw new IllegalArgumentException("Tarama aralığı 15 ile 10080 dakika arasında olmalıdır.");
      prefs(c).edit().putInt("intervalMinutes",dakika).commit();
      if(prefs(c).getBoolean("enabled",false))GeciciDepolamaTaramaServisi.zamanla(c,dakika);
      if(d!=null)d.zamanlamaAyarlandi(dakika,true,"Tarama aralığı kaydedildi. Android çalışma koşullarına göre gerçek çalışma zamanı değişebilir.");
    } catch(Exception e) {
      if(d!=null)d.zamanlamaAyarlandi(dakika,false,e.getMessage());
      hata(d,"ZAMANLAMA_HATASI",e.getMessage());
    }
  }

  static void zamanlamayiUygula(Context c) {
    SharedPreferences p=prefs(c);
    if(!p.getBoolean("enabled",false)) { GeciciDepolamaTaramaServisi.durdur(c); return; }
    int minutes=p.getInt("intervalMinutes",15);
    GeciciDepolamaTaramaServisi.zamanla(c,Math.max(15,minutes));
  }

  static void kontrolEt(final Context context,final Dinleyici callback) {
    if(!prefs(context).getBoolean("enabled",false))return;
    if(!RUNNING.compareAndSet(false,true)) { hata(callback,"TARAMA_DEVAM_EDIYOR","Önceki depolama taraması henüz tamamlanmadı."); if(callback!=null)callback.taramaBitti(); return; }
    final Context app=context.getApplicationContext();
    final Handler main=new Handler(Looper.getMainLooper());
    new Thread(new Runnable(){public void run(){
      try {
        final JSONObject report=tara(app);
        prefs(app).edit().putString("lastReport",report.toString()).putLong("lastScan",report.optLong("kontrolZamani",System.currentTimeMillis())).apply();
        main.post(new Runnable(){public void run(){
          try {
            if(callback!=null)callback.taramaTamamlandi(report.toString());
            if(callback!=null)callback.bilgilerHazir(report.toString());
            klasorTaramasiOlaylariniGonder(report,callback);
            altKlasorOlaylariniGonder(app,report,callback);
            if(report.optBoolean("tamTarama",false)) {
              try {
                JSONObject checks=esikRaporu(report);
                if(callback!=null)callback.esikKontrolEdildi(checks.toString());
                klasorEsikOlaylariniGonder(report,callback);
                uyarilariOlustur(app,report,callback);
              } catch(Exception e) {
                hata(callback,"ESIK_KONTROL_HATASI",e.getMessage());
              }
            }
          } finally { if(callback!=null)callback.taramaBitti(); RUNNING.set(false); }
        }});
      } catch(final Exception e) {
        main.post(new Runnable(){public void run(){try{hata(callback,hataKodu(e),e.getMessage());}finally{if(callback!=null)callback.taramaBitti();RUNNING.set(false);}}});
      }
    }},"Haydutlar-GeciciDepolama-Tarama").start();
  }

  private static File kokDizini(Context c,boolean create) throws IOException {
    if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))throw new IOException("Ortak depolama bağlı değil.");
    if(Build.VERSION.SDK_INT>=30&&!Environment.isExternalStorageManager()&&!Environment.isExternalStorageLegacy())throw new IOException("ALL_FILES_ACCESS_REQUIRED");
    if(Build.VERSION.SDK_INT==29&&(c.getApplicationInfo().targetSdkVersion>29||!Environment.isExternalStorageLegacy()))throw new IOException("ANDROID10_LEGACY_STORAGE_UNAVAILABLE");
    if(Build.VERSION.SDK_INT>=23&&Build.VERSION.SDK_INT<=29&&c.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")!=PackageManager.PERMISSION_GRANTED)throw new IOException("WRITE_EXTERNAL_STORAGE_REQUIRED");
    File base=Environment.getExternalStorageDirectory();
    File root=new File(base,"HaydutlarChat/GeciciMedya");
    String bp=base.getCanonicalPath(),rp=root.getCanonicalPath();
    if(!rp.startsWith(bp+File.separator))throw new SecurityException("Geçici medya ana klasörü ortak depolama kökünün dışında.");
    if(create&&!root.isDirectory()&&!root.mkdirs())throw new IOException("AIX geçici medya klasörü oluşturulamadı.");
    if(!root.isDirectory()||!root.canRead())throw new IOException("AIX geçici medya klasörüne erişilemiyor.");
    return root;
  }

  private static void guvenliAltKlasor(File root,File dir)throws IOException {
    String r=root.getCanonicalPath(),d=dir.getCanonicalPath();
    if(!d.startsWith(r+File.separator))throw new SecurityException("Geçici medya alt klasörü ana klasörün dışında.");
  }

  private static final class Sayim {
    long dosyaSayisi=0L;
    long kullanilanBayt=0L;
    boolean tam=true;
    final StringBuilder hatalar=new StringBuilder();
    void hata(String value) {
      tam=false;
      if(hatalar.length()>0)hatalar.append(" | ");
      if(value!=null&&value.length()>0)hatalar.append(value);
      if(hatalar.length()>1200)hatalar.setLength(1200);
    }
    String hataMetni(){return hatalar.toString();}
  }

  private static JSONObject tara(Context c)throws Exception {
    File root=null;String rootError="";
    try {root=kokDizini(c,false);} catch(Exception e) {rootError=e.getMessage()==null?"Geçici medya kök dizinine erişilemiyor.":e.getMessage();}
    JSONObject report=new JSONObject();
    JSONArray folders=new JSONArray(),errors=new JSONArray();
    long totalCount=0L,totalBytes=0L;
    boolean complete=true;
    int successfulFolders=0,failedFolders=0;
    long now=System.currentTimeMillis();
    for(int i=0;i<FOLDERS.length;i++) {
      String name=FOLDERS[i];
      JSONObject item=new JSONObject();
      Sayim stats=new Sayim();
      boolean accessible=true;
      File dir=new File(root,name);
      try {
        if(root==null)throw new IOException(rootError);
        if(!dir.exists())throw new IOException("AIX klasörü henüz oluşturulmamış: "+name);
        if(!dir.isDirectory()||!dir.canRead())throw new IOException("Klasör okunamıyor: "+name);
        guvenliAltKlasor(root,dir);
        taraDizinKismi(dir,dir.getCanonicalPath(),stats,new HashSet<String>());
      } catch(Exception e) {
        accessible=false;
        stats.hata(e.getMessage()==null?"Klasör taranamadı.":e.getMessage());
      }
      boolean ok=accessible&&stats.tam;
      if(!ok){complete=false;failedFolders++;}else successfulFolders++;
      item.put("klasor",name);item.put("basarili",ok);item.put("tamTarama",ok);
      item.put("kismiTarama",accessible&&!stats.tam);item.put("hata",stats.hataMetni());
      item.put("dosyaSayisi",stats.dosyaSayisi);item.put("kullanilanBayt",stats.kullanilanBayt);
      item.put("kullanilan",boyut(stats.kullanilanBayt));item.put("kullanilanBoyut",boyut(stats.kullanilanBayt));
      item.put("esikBayt",LIMITS[i]);item.put("esik",boyut(LIMITS[i]));item.put("esikBoyut",boyut(LIMITS[i]));
      long remaining=Math.max(0L,LIMITS[i]-stats.kullanilanBayt);
      long exceeded=Math.max(0L,stats.kullanilanBayt-LIMITS[i]);
      item.put("esigeKalanBayt",remaining);item.put("esigeKalanBoyut",boyut(remaining));
      item.put("asimBayt",exceeded);item.put("asim",boyut(exceeded));item.put("asimBoyut",boyut(exceeded));
      item.put("esikAsildi",ok&&stats.kullanilanBayt>LIMITS[i]);item.put("kontrolZamani",now);
      folders.put(item);
      totalCount+=stats.dosyaSayisi;totalBytes+=stats.kullanilanBayt;
      if(!ok){JSONObject err=new JSONObject();err.put("klasor",name);err.put("aciklama",stats.hataMetni());err.put("kismiTarama",accessible&&!stats.tam);errors.put(err);}
    }
    report.put("basarili",complete);report.put("tamTarama",complete);report.put("kontrolZamani",now);
    report.put("sonTaramaZamani",new SimpleDateFormat("dd.MM.yyyy HH:mm:ss",Locale.ROOT).format(new Date(now)));
    report.put("klasorler",folders);report.put("toplamDosyaSayisi",totalCount);
    report.put("toplamKullanilanBayt",totalBytes);report.put("toplamKullanilan",boyut(totalBytes));
    report.put("basariliKlasorSayisi",successfulFolders);report.put("hataliKlasorSayisi",failedFolders);
    report.put("hatalar",errors);
    return report;
  }

  private static void taraDizinKismi(File dir,String boundary,Sayim stats,Set<String> visited) {
    try {
      String canonical=dir.getCanonicalPath();
      if(!canonical.equals(boundary)&&!canonical.startsWith(boundary+File.separator)) {
        stats.hata("Tarama yolu izin verilen klasörün dışına çıktı: "+dir.getName());return;
      }
      if(!visited.add(canonical))return;
      File[] entries=dir.listFiles();
      if(entries==null){stats.hata("Klasör listelenemedi: "+dir.getName());return;}
      for(File file:entries) {
        try {
          String path=file.getCanonicalPath();
          if(!path.startsWith(boundary+File.separator)){stats.hata("Sembolik bağlantı klasör sınırının dışına çıkıyor: "+file.getName());continue;}
          if(file.isDirectory())taraDizinKismi(file,boundary,stats,visited);
          else if(file.isFile()) {
            if(!file.canRead()){stats.hata("Dosya okunamıyor: "+file.getName());continue;}
            long size=file.length();
            if(size<0L||Long.MAX_VALUE-stats.kullanilanBayt<size){stats.hata("Dosya boyutu okunamadı veya sayısal sınırı aştı: "+file.getName());continue;}
            stats.dosyaSayisi++;stats.kullanilanBayt+=size;
          }
        } catch(Exception e) {stats.hata(e.getMessage()==null?"Dosya veya alt klasör okunamadı.":e.getMessage());}
      }
    } catch(Exception e) {stats.hata(e.getMessage()==null?"Klasör taranamadı.":e.getMessage());}
  }

  private static void klasorTaramasiOlaylariniGonder(JSONObject report,Dinleyici d) {
    if(d==null)return;
    JSONArray folders=report.optJSONArray("klasorler");
    if(folders==null)return;
    for(int i=0;i<folders.length();i++) {
      JSONObject item=folders.optJSONObject(i);if(item==null)continue;
      d.klasorTaramasiTamamlandi(item.optString("klasor",""),item.optLong("dosyaSayisi",0L),
        item.optLong("kullanilanBayt",0L),item.optString("kullanilanBoyut",item.optString("kullanilan","")),
        item.optBoolean("basarili",false),item.optBoolean("tamTarama",false),
        item.optLong("kontrolZamani",report.optLong("kontrolZamani",0L)),item.optString("hata",""));
    }
    d.genelTaramaTamamlandi(report.optLong("toplamDosyaSayisi",0L),
      report.optInt("basariliKlasorSayisi",0),report.optInt("hataliKlasorSayisi",0),
      report.optBoolean("tamTarama",false),report.optLong("kontrolZamani",0L));
  }

  private static void klasorEsikOlaylariniGonder(JSONObject report,Dinleyici d) {
    if(d==null)return;
    JSONArray folders=report.optJSONArray("klasorler");if(folders==null)return;
    for(int i=0;i<folders.length();i++) {
      JSONObject item=folders.optJSONObject(i);if(item==null)continue;
      String name=item.optString("klasor","");
      long used=item.optLong("kullanilanBayt",0L),limit=item.optLong("esikBayt",0L);
      boolean ok=item.optBoolean("basarili",false);
      long remaining=Math.max(0L,limit-used),exceeded=Math.max(0L,used-limit);
      d.klasorEsigiKontrolEdildi(name,item.optLong("dosyaSayisi",0L),used,
        item.optString("kullanilanBoyut",item.optString("kullanilan","")),limit,
        item.optString("esikBoyut",item.optString("esik","")),remaining,boyut(remaining),
        exceeded,boyut(exceeded),ok&&used>limit,ok,
        item.optLong("kontrolZamani",report.optLong("kontrolZamani",0L)),item.optString("hata",""));
    }
  }

  private static void altKlasorOlaylariniGonder(Context c,JSONObject report,Dinleyici d) {
    if(d==null)return;
    JSONArray folders=report.optJSONArray("klasorler");if(folders==null)return;
    try {
      File root=kokDizini(c,false);long now=report.optLong("kontrolZamani",System.currentTimeMillis());
      for(int i=0;i<folders.length();i++) {
        JSONObject item=folders.optJSONObject(i);if(item==null)continue;
        String parentName=item.optString("klasor","");
        File parent=new File(root,parentName);
        if(parent.isDirectory()&&parent.canRead()) {
          String boundary=parent.getCanonicalPath();
          altKlasorleriGonder(parent,parentName,"",boundary,now,d,new HashSet<String>());
        }
      }
    } catch(Exception e) { hata(d,"ALT_KLASOR_TARAMA_HATASI",e.getMessage()); }
  }

  // One post-order traversal calculates every nested directory's subtree totals.
  // This avoids rescanning the same large media tree once for every child folder.
  private static Sayim altKlasorleriGonder(File directory,String anaKlasor,String relative,
      String rootBoundary,long now,Dinleyici d,Set<String> visited) {
    Sayim stats=new Sayim();
    try {
      String canonical=directory.getCanonicalPath();
      if(!canonical.equals(rootBoundary)&&!canonical.startsWith(rootBoundary+File.separator)) {
        stats.hata("Alt klasör ana klasörün dışına çıkıyor: "+directory.getName());
        return stats;
      }
      if(!visited.add(canonical))return stats;
      File[] children=directory.listFiles();
      if(children==null) {
        stats.hata("Alt klasör listelenemedi: "+(relative.length()==0?anaKlasor:relative));
      } else {
        for(File child:children) {
          try {
            String childPath=child.getCanonicalPath();
            if(!childPath.startsWith(rootBoundary+File.separator)) {
              stats.hata("Sembolik bağlantı ana klasörün dışına çıkıyor: "+child.getName());
              continue;
            }
            if(child.isDirectory()) {
              String childRelative=relative.length()==0?child.getName():relative+"/"+child.getName();
              Sayim sub=altKlasorleriGonder(child,anaKlasor,childRelative,rootBoundary,now,d,visited);
              stats.dosyaSayisi+=sub.dosyaSayisi;
              if(Long.MAX_VALUE-stats.kullanilanBayt<sub.kullanilanBayt)stats.hata("Alt klasör byte toplamı sayısal sınırı aştı.");
              else stats.kullanilanBayt+=sub.kullanilanBayt;
              if(!sub.tam)stats.hata(sub.hataMetni());
            } else if(child.isFile()) {
              if(!child.canRead()){stats.hata("Dosya okunamıyor: "+child.getName());continue;}
              long size=child.length();
              if(size<0L||Long.MAX_VALUE-stats.kullanilanBayt<size){stats.hata("Dosya boyutu okunamadı veya sayısal sınırı aştı: "+child.getName());continue;}
              stats.dosyaSayisi++;stats.kullanilanBayt+=size;
            }
          } catch(Exception e) {stats.hata(e.getMessage()==null?"Alt klasör öğesi okunamadı.":e.getMessage());}
        }
      }
    } catch(Exception e) {stats.hata(e.getMessage()==null?"Alt klasör taranamadı.":e.getMessage());}
    if(relative.length()>0) {
      boolean ok=stats.tam;
      d.altKlasorTaramasiTamamlandi(anaKlasor,relative,stats.dosyaSayisi,
        stats.kullanilanBayt,boyut(stats.kullanilanBayt),ok,ok,now,stats.hataMetni());
    }
    return stats;
  }

  private static void taraDizin(File dir,String boundary,long[] totals,Set<String> visited)throws IOException {
    String canonical=dir.getCanonicalPath();
    if(!canonical.equals(boundary)&&!canonical.startsWith(boundary+File.separator))throw new SecurityException("Tarama yolu izin verilen klasörün dışına çıktı.");
    if(!visited.add(canonical))return;
    File[] entries=dir.listFiles();
    if(entries==null)throw new IOException("Klasör listelenemedi: "+dir.getName());
    for(File f:entries) {
      String path=f.getCanonicalPath();
      if(!path.startsWith(boundary+File.separator))throw new SecurityException("Sembolik bağlantı klasör sınırının dışına çıkıyor: "+f.getName());
      if(f.isDirectory())taraDizin(f,boundary,totals,visited);
      else if(f.isFile()) {
        if(!f.canRead())throw new IOException("Dosya okunamıyor: "+f.getName());
        long size=Math.max(0L,f.length());
        if(Long.MAX_VALUE-totals[1]<size)throw new IOException("Dosya boyutu toplamı sayısal sınırı aştı.");
        totals[0]++;totals[1]+=size;
      }
    }
  }

  private static JSONObject esikRaporu(JSONObject report)throws Exception {
    JSONObject out=new JSONObject();JSONArray list=new JSONArray();JSONArray folders=report.optJSONArray("klasorler");
    if(folders!=null)for(int i=0;i<folders.length();i++) {
      JSONObject item=folders.getJSONObject(i);JSONObject result=new JSONObject();
      result.put("klasor",item.optString("klasor",""));result.put("basarili",item.optBoolean("basarili",false));
      result.put("esikAsildi",item.optBoolean("basarili",false)&&item.optLong("kullanilanBayt",0L)>item.optLong("esikBayt",0L));
      long used=item.optLong("kullanilanBayt",0L),limit=item.optLong("esikBayt",0L);
      result.put("dosyaSayisi",item.optLong("dosyaSayisi",0L));
      result.put("kullanilanBayt",used);result.put("kullanilan",item.optString("kullanilanBoyut",item.optString("kullanilan","")));
      result.put("esikBayt",limit);result.put("esik",item.optString("esikBoyut",item.optString("esik","")));
      result.put("esigeKalanBayt",Math.max(0L,limit-used));
      result.put("asimBayt",Math.max(0L,used-limit));
      list.put(result);
    }
    out.put("tamTarama",report.optBoolean("tamTarama",false));out.put("klasorler",list);return out;
  }

  private static void uyarilariOlustur(Context c,JSONObject report,Dinleyici d) {
    if(!report.optBoolean("tamTarama",false))return;
    SharedPreferences p=prefs(c);JSONArray folders=report.optJSONArray("klasorler");
    if(folders==null)return;
    NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    boolean permission=Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED;
    boolean enabled=nm!=null&&(Build.VERSION.SDK_INT<24||nm.areNotificationsEnabled());
    for(int i=0;i<FOLDERS.length;i++) {
      try {
        JSONObject item=folders.getJSONObject(i);String name=FOLDERS[i];
        long bytes=item.optLong("kullanilanBayt",0L);boolean exceeded=item.optBoolean("basarili",false)&&bytes>LIMITS[i];
        boolean was=p.getBoolean("alarm_"+name,false);
        if(exceeded) {
          if(!was) {
            p.edit().putBoolean("alarm_"+name,true).apply();
            if(d!=null) {
              d.esikAsildi(name,item.toString());
              long used=item.optLong("kullanilanBayt",0L),limit=item.optLong("esikBayt",LIMITS[i]),over=Math.max(0L,used-limit);
              d.klasorEsigiAsildi(name,item.optLong("dosyaSayisi",0L),used,item.optString("kullanilanBoyut",boyut(used)),
                limit,item.optString("esikBoyut",boyut(limit)),over,boyut(over),item.optLong("kontrolZamani",report.optLong("kontrolZamani",0L)));
            }
          }
          if(permission&&enabled&&!p.getBoolean("notified_"+name,false)) {
            bildirimGoster(c,i,item,d);
            p.edit().putBoolean("notified_"+name,true).apply();
          } else if(!permission||!enabled) {
            if(!p.getBoolean("permissionNotice_"+name,false)) {
              hata(d,"BILDIRIM_IZNI_YOK","Android sistem bildirim izni kapalı veya bildirimler devre dışı: "+name);
              p.edit().putBoolean("permissionNotice_"+name,true).apply();
            }
          }
        } else if(was) {
          p.edit().putBoolean("alarm_"+name,false).putBoolean("notified_"+name,false)
            .putBoolean("permissionNotice_"+name,false).apply();
          if(nm!=null)nm.cancel(IDS[i]);
          if(d!=null) {
            d.esikNormaleDondu(name,item.toString());
            long used=item.optLong("kullanilanBayt",0L),limit=item.optLong("esikBayt",LIMITS[i]),remaining=Math.max(0L,limit-used);
            d.klasorEsigiNormaleDondu(name,item.optLong("dosyaSayisi",0L),used,item.optString("kullanilanBoyut",boyut(used)),
              limit,item.optString("esikBoyut",boyut(limit)),remaining,boyut(remaining),item.optLong("kontrolZamani",report.optLong("kontrolZamani",0L)));
          }
        }
      } catch(Exception e) { hata(d,"UYARI_HATASI",e.getMessage()); }
    }
  }

  private static void bildirimGoster(Context c,int index,JSONObject item,Dinleyici d)throws Exception {
    NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    if(nm==null)throw new IOException("Android bildirim servisi kullanılamıyor.");
    String folder=FOLDERS[index],channel="haydutlar_gecici_depolama_v2_"+folder.toLowerCase(Locale.ROOT);
    if(Build.VERSION.SDK_INT>=26&&nm.getNotificationChannel(channel)==null) {
      NotificationChannel ch=new NotificationChannel(channel,"Geçici depolama - "+folder,NotificationManager.IMPORTANCE_LOW);
      ch.setSound(null,null);ch.enableVibration(false);ch.setShowBadge(false);nm.createNotificationChannel(ch);
    }
    JSONObject routes=new JSONObject(prefs(c).getString("screenRoutes","{}"));
    String screen=ekranAdiDogrula(routes.optString(folder,"Screen1"));
    long used=item.optLong("kullanilanBayt",0L),limit=item.optLong("esikBayt",LIMITS[index]);
    String title="Geçici depolama sınırı aşıldı: "+folder;
    String body=boyut(used)+" / "+boyut(limit)+" · Aşım: "+boyut(Math.max(0L,used-limit));
    Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,channel):new Notification.Builder(c);
    b.setSmallIcon(c.getApplicationInfo().icon==0?android.R.drawable.stat_notify_error:c.getApplicationInfo().icon)
      .setContentTitle(title).setContentText(body).setAutoCancel(true).setOnlyAlertOnce(true)
      .setPriority(Notification.PRIORITY_LOW).setDefaults(0).setSound(null).setVibrate(new long[0]);
    Intent open=new Intent(c,GeciciDepolamaBildirimAlicisi.class).setAction(ACTION_OPEN)
      .putExtra("folder",folder).putExtra("screen",screen);
    PendingIntent openPi=PendingIntent.getBroadcast(c,0x48435000+index,open,pendingFlags());
    b.setContentIntent(openPi);
    Intent action=new Intent(c,GeciciDepolamaBildirimAlicisi.class).setAction(ACTION_ACTION)
      .putExtra("folder",folder).putExtra("screen",screen);
    PendingIntent actionPi=PendingIntent.getBroadcast(c,0x48435100+index,action,pendingFlags());
    b.addAction(0,"Geçici Dosyaları Yönet",actionPi);
    nm.notify(IDS[index],b.build());
    if(d!=null)d.uyariOlusturuldu(folder,String.valueOf(IDS[index]));
  }

  static boolean ekraniAc(Context c,String folder,String screen) {
    try {
      String target=ekranAdiDogrula(screen);
      Intent launch;
      if("Screen1".equals(target)) {
        launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if(launch==null)throw new IOException("Uygulamanın başlangıç ekranı bulunamadı.");
      } else {
        ComponentName component=new ComponentName(c.getPackageName(),c.getPackageName()+"."+target);
        c.getPackageManager().getActivityInfo(component,0);
        launch=new Intent().setComponent(component);
      }
      launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
      c.startActivity(launch);
      Dinleyici d=listener;
      if(d!=null)d.ekranAcildi(folder,target,true,"Bildirim hedef ekranı açıldı.");
      else bekleyenOlayiKaydet(c,"ekran",folder,target,true,"");
      return true;
    } catch(Exception e) {
      Dinleyici d=listener;
      if(d!=null)d.ekranAcildi(folder,screen==null?"":screen,false,e.getMessage()==null?"Bildirim ekranı açılamadı.":e.getMessage());
      else bekleyenOlayiKaydet(c,"ekran",folder,screen,false,e.getMessage());
      return false;
    }
  }

  static void bildirimOlayi(Context c,String action,String folder,String screen) {
    if(ACTION_OPEN.equals(action)||ACTION_ACTION.equals(action)) {
      String target=screen==null||screen.trim().length()==0?"Screen1":screen;
      ekraniAc(c,folder,target);
    }
  }

  static void bekleyenOlayiGonder(Context c) {
    String raw=prefs(c).getString("pendingEvent","");
    if(raw.length()==0||listener==null)return;
    try {
      JSONObject event=new JSONObject(raw);prefs(c).edit().remove("pendingEvent").apply();
      if("ekran".equals(event.optString("type")))listener.ekranAcildi(event.optString("folder"),event.optString("screen"),event.optBoolean("success"),event.optString("message"));
    } catch(Exception e) { prefs(c).edit().remove("pendingEvent").apply(); }
  }

  private static void bekleyenOlayiKaydet(Context c,String type,String folder,String screen,boolean success,String message) {
    try {JSONObject e=new JSONObject();e.put("type",type);e.put("folder",folder);e.put("screen",screen==null?"":screen);e.put("success",success);e.put("message",message==null?"":message);prefs(c).edit().putString("pendingEvent",e.toString()).apply();}catch(Exception ignored){}
  }

  private static String ekranAdiDogrula(String screen) {
    if(screen==null)throw new IllegalArgumentException("Ekran adı boş olamaz.");
    String value=screen.trim();
    if(!value.matches("[A-Za-z][A-Za-z0-9_]{0,63}"))throw new IllegalArgumentException("Geçersiz ekran adı.");
    return value;
  }
  private static void ekranEtkinliginiDogrula(Context c,String screen)throws Exception {
    if("Screen1".equals(screen)) {
      if(c.getPackageManager().getLaunchIntentForPackage(c.getPackageName())==null)
        throw new IOException("Uygulamanın başlangıç ekranı bulunamadı.");
      return;
    }
    ComponentName component=new ComponentName(c.getPackageName(),c.getPackageName()+"."+screen);
    c.getPackageManager().getActivityInfo(component,0);
  }

  private static boolean klasorGecerli(String folder) {
    if(folder==null)return false;for(String value:FOLDERS)if(value.equals(folder.trim()))return true;return false;
  }
  private static int pendingFlags(){return PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);}
  private static String hataKodu(Exception e) {
    String m=e.getMessage()==null?"":e.getMessage();
    if(m.contains("ALL_FILES_ACCESS_REQUIRED"))return "ALL_FILES_ACCESS_REQUIRED";
    if(m.contains("WRITE_EXTERNAL_STORAGE_REQUIRED"))return "WRITE_EXTERNAL_STORAGE_REQUIRED";
    if(m.contains("ANDROID10_LEGACY_STORAGE_UNAVAILABLE"))return "ANDROID10_LEGACY_STORAGE_UNAVAILABLE";
    return "DEPOLAMA_TARAMA_HATASI";
  }
  private static void hata(Dinleyici d,String code,String message) {
    if(d!=null)d.hata(code,message==null?"Bilinmeyen hata.":message);
  }
  static String boyut(long n) {
    if(n<1024L)return n+" B";double v=n;String[] u={"KB","MB","GB","TB"};int i=-1;
    do{v/=1024.0;i++;}while(v>=1024.0&&i<u.length-1);
    return String.format(Locale.ROOT,"%.2f %s",v,u[i]);
  }
}