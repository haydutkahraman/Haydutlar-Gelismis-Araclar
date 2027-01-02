package com.haydutlar.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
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

/**
 * Fully isolated, read-only quota monitor for HaydutlarChat/GeciciMedya.
 * It never calls GeciciMedyaDeposu or BildirimMotoru and never mutates media files.
 */
final class GeciciDepolamaIzleme {
  interface Dinleyici {
    void kontrolTamamlandi(String sonuc);
    void esikAsildi(String klasor, String sonuc);
    void esikAltinaInildi(String klasor);
    void kontrolHatasi(String kod, String aciklama);
    void bildirimTiklandi(String klasor);
    void bildirimEylemiTiklandi(String klasor, String eylem);
    void bildirimOlusturuldu(String klasor, String bildirimId);
    void bildirimIzniGerekli();
  }

  static final String PREFS = "haydutlar_gecici_depolama_izleme_v1";
  static final String ACTION_OPEN = "com.haydutlar.chat.GECICI_DEPOLAMA_OPEN";
  static final String ACTION_ACTION = "com.haydutlar.chat.GECICI_DEPOLAMA_ACTION";
  static final String ACTION_DISMISS = "com.haydutlar.chat.GECICI_DEPOLAMA_DISMISS";
  static final String GROUP = "haydutlar_gecici_depolama_group";
  private static final String[] FOLDERS = {"Dosya","Ses","Muzik","Video"};
  private static final long[] LIMITS = {400L*1024*1024,500L*1024*1024,5L*1024*1024*1024,10L*1024*1024*1024};
  private static final int SUMMARY_ID = 0x48434700;
  private static final int[] IDS = {0x48434701,0x48434702,0x48434703,0x48434704};
  private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
  private static volatile Dinleyici listener;

  private GeciciDepolamaIzleme() {}

  static void dinleyiciAyarla(Dinleyici d) { listener=d; }

  static SharedPreferences prefs(Context c) {
    return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  static void yapilandir(Context c, String json) throws Exception {
    if (json == null || json.trim().length()==0) throw new IllegalArgumentException("Ayar JSON metni boş olamaz.");
    JSONObject input = new JSONObject(json);
    JSONObject saved = new JSONObject(prefs(c).getString("settings","{}"));
    String[] keys={"bildirimEtkin","otomatikKontrolEtkin","gorunum","kilitEkraniGizliligi","baslikSablonu","metinSablonu","genisletilmisSablon","butonMetni","butonMetinleri","eylemKodlari"};
    for(String key:keys) if(input.has(key)) saved.put(key,input.get(key));
    String style=saved.optString("gorunum","Big Text");
    if(!("Basic".equals(style)||"Big Text".equals(style)||"Inbox".equals(style)||
        "Big Picture".equals(style)||"Messaging".equals(style)||"Custom Layout".equals(style)))
      throw new IllegalArgumentException("Desteklenmeyen bildirim görünümü.");
    if(!prefs(c).edit().putString("settings",saved.toString()).commit()) throw new IOException("Bildirim ayarları kaydedilemedi.");
    if(!saved.optBoolean("bildirimEtkin",true)) {
      NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm!=null){for(int id:IDS)nm.cancel(id);nm.cancel(SUMMARY_ID);}
      SharedPreferences.Editor reset=prefs(c).edit();
      for(String folder:FOLDERS) reset.putBoolean("notified_"+folder,false);
      reset.apply();
    }
    zamanlamayiUygula(c);
  }

  static void varsayilanlariUygula(Context c) throws Exception {
    String defaults="{\"bildirimEtkin\":true,\"otomatikKontrolEtkin\":true,\"gorunum\":\"Big Text\",\"kilitEkraniGizliligi\":0}";
    if(!prefs(c).edit().putString("settings",defaults).commit())
      throw new IOException("Geçici depolama varsayılan ayarları kaydedilemedi.");
    zamanlamayiUygula(c);
  }

  static void izlemeyiBaslat(Context c, Dinleyici d) {
    dinleyiciAyarla(d);
    try {
      varsayilanlariUygula(c);
      kontrolEt(c,d);
    } catch(Exception e) {
      if(d!=null) d.kontrolHatasi("BASLATMA_HATASI",e.getMessage()==null?"Geçici depolama izleme başlatılamadı.":e.getMessage());
    }
  }

  static void zamanlamayiUygula(Context c) {
    try {
      JSONObject settings=new JSONObject(prefs(c).getString("settings","{}"));
      if(settings.optBoolean("otomatikKontrolEtkin",false)) GeciciDepolamaTaramaServisi.zamanla(c);
      else GeciciDepolamaTaramaServisi.durdur(c);
    } catch(Exception e) { android.util.Log.e("GeciciDepolamaIzleme","Tarama zamanlaması uygulanamadı.",e); }
  }

  static String durumGetir(Context c) {
    SharedPreferences p=prefs(c);
    JSONObject result=new JSONObject();
    try {
      JSONObject settings=new JSONObject(p.getString("settings","{}"));
      result.put("bildirimEtkin",settings.optBoolean("bildirimEtkin",true));
      result.put("otomatikKontrolEtkin",settings.optBoolean("otomatikKontrolEtkin",true));
      result.put("kontrolAraligiDakika",15);
      result.put("sonKontrol",p.getLong("lastScan",0L));
      JSONArray alarms=new JSONArray();
      for(String folder:FOLDERS) {
        JSONObject item=new JSONObject();
        item.put("klasor",folder);
        item.put("alarmEtkin",p.getBoolean("alarm_"+folder,false));
        item.put("bildirimKapatildi",p.getBoolean("dismissed_"+folder,false));
        alarms.put(item);
      }
      result.put("alarmlar",alarms);
    } catch(Exception ignored) {}
    return result.toString();
  }

  static boolean depolamaErisimiVar(Context c) {
    if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) return false;
    if(Build.VERSION.SDK_INT>=30) return Environment.isExternalStorageManager() || Environment.isExternalStorageLegacy();
    if(Build.VERSION.SDK_INT==29) return c.getApplicationInfo().targetSdkVersion<=29 && Environment.isExternalStorageLegacy();
    if(Build.VERSION.SDK_INT>=23) return c.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")==android.content.pm.PackageManager.PERMISSION_GRANTED;
    return true;
  }

  static boolean bildirimIzniVar(Context c) {
    NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    return !(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
      && (Build.VERSION.SDK_INT<24 || (nm!=null && nm.areNotificationsEnabled()));
  }

  static void kontrolEt(final Context context, final Dinleyici callback) {
    if(!RUNNING.compareAndSet(false,true)) {
      if(callback!=null) callback.kontrolHatasi("TARAMA_DEVAM_EDIYOR","Önceki depolama taraması henüz tamamlanmadı.");
      return;
    }
    final Context app=context.getApplicationContext();
    final Handler main=new Handler(Looper.getMainLooper());
    new Thread(new Runnable(){ public void run(){
      try {
        final JSONObject result=tara(app);
        final Dinleyici d=callback;
        main.post(new Runnable(){public void run(){try { if(d!=null) d.kontrolTamamlandi(result.toString()); } finally { RUNNING.set(false); }}});
      } catch(final Exception e) {
        final Dinleyici d=callback;
        Runnable deliver=new Runnable(){public void run(){try{if(d!=null)d.kontrolHatasi(hataKodu(e),e.getMessage()==null?"Tarama başarısız.":e.getMessage());}finally{RUNNING.set(false);}}};
        main.post(deliver);
      }
    }},"GeciciDepolamaIzleme").start();
  }

  private static String hataKodu(Exception e) {
    String m=e.getMessage()==null?"":e.getMessage();
    if(m.contains("ALL_FILES_ACCESS_REQUIRED")) return "ALL_FILES_ACCESS_REQUIRED";
    if(m.contains("WRITE_EXTERNAL_STORAGE_REQUIRED")) return "WRITE_EXTERNAL_STORAGE_REQUIRED";
    if(m.contains("ANDROID10_LEGACY_STORAGE_UNAVAILABLE")) return "ANDROID10_LEGACY_STORAGE_UNAVAILABLE";
    return "DEPOLAMA_TARAMA_HATASI";
  }

  private static JSONObject tara(Context c) throws Exception {
    if(!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))
      throw new IOException("Ortak depolama bağlı değil.");
    if(Build.VERSION.SDK_INT>=30 && !Environment.isExternalStorageManager() && !Environment.isExternalStorageLegacy())
      throw new IOException("ALL_FILES_ACCESS_REQUIRED");
    if(Build.VERSION.SDK_INT==29 && (c.getApplicationInfo().targetSdkVersion>29 || !Environment.isExternalStorageLegacy()))
      throw new IOException("ANDROID10_LEGACY_STORAGE_UNAVAILABLE");
    if(Build.VERSION.SDK_INT>=23 && Build.VERSION.SDK_INT<=29 &&
       c.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
      throw new IOException("WRITE_EXTERNAL_STORAGE_REQUIRED");

    File base=Environment.getExternalStorageDirectory();
    File root=new File(base,"HaydutlarChat/GeciciMedya");
    if(root.exists() && (!root.isDirectory() || !root.canRead()))
      throw new IOException("Geçici medya ana klasörü okunamıyor.");
    String basePath=base.getCanonicalPath(),rootPath=root.getCanonicalPath();
    if(!rootPath.startsWith(basePath+File.separator)) throw new SecurityException("Depolama kökü güvenli değil.");
    JSONObject result=new JSONObject();
    JSONArray folders=new JSONArray();
    long now=System.currentTimeMillis();
    SharedPreferences p=prefs(c);
    JSONObject settings=new JSONObject(p.getString("settings","{}"));
    // Complete the read-only filesystem pass before mutating any alarm state.
    long[][] allTotals=new long[FOLDERS.length][2];
    for(int i=0;i<FOLDERS.length;i++) {
      File dir=new File(root,FOLDERS[i]);
      if(dir.exists()) {
        if(!dir.isDirectory()||!dir.canRead()) throw new IOException(FOLDERS[i]+" klasörü okunamıyor.");
        String dirPath=dir.getCanonicalPath();
        if(!dirPath.startsWith(rootPath+File.separator)) throw new SecurityException(FOLDERS[i]+" klasörü izin verilen kökün dışında.");
        say(dir,dirPath,allTotals[i],new HashSet<String>());
      }
    }
    boolean notifications=settings.optBoolean("bildirimEtkin",true);
    NotificationManager notificationManager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    boolean notificationAllowed=bildirimIzniVar(c);
    // Bildirim izni yalnızca burada kontrol edilir; kullanıcıya ayrı bir olay veya izin penceresi sunulmaz.
    for(int i=0;i<FOLDERS.length;i++) {
      String name=FOLDERS[i];
      long[] totals=allTotals[i];
      boolean exceeded=totals[1]>=LIMITS[i];
      boolean was=p.getBoolean("alarm_"+name,false);
      boolean dismissed=p.getBoolean("dismissed_"+name,false);
      JSONObject item=new JSONObject();
      item.put("klasor",name); item.put("dosyaSayisi",totals[0]); item.put("kullanilanBayt",totals[1]);
      item.put("kullanilan",boyut(totals[1])); item.put("esikBayt",LIMITS[i]); item.put("esik",boyut(LIMITS[i]));
      item.put("asimBayt",Math.max(0L,totals[1]-LIMITS[i])); item.put("asim",boyut(Math.max(0L,totals[1]-LIMITS[i])));
      item.put("esikAsildi",exceeded); item.put("kontrolZamani",now);
      folders.put(item);
      if(exceeded) {
        p.edit().putBoolean("alarm_"+name,true).apply();
        if(notifications && notificationAllowed && !dismissed) {
          boolean firstNotice=!p.getBoolean("notified_"+name,false);
          bildirimGoster(c,i,totals[0],totals[1],LIMITS[i],settings,firstNotice);
          p.edit().putBoolean("notified_"+name,true).apply();
        }
        if(!was && listener!=null) {
          final String n=name, payload=item.toString();
          final Dinleyici d=listener;
          new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){d.esikAsildi(n,payload);}});
        }
      } else {
        if(was) {
          p.edit().putBoolean("alarm_"+name,false).putBoolean("dismissed_"+name,false).putBoolean("notified_"+name,false).apply();
          bildirimKaldir(c,i);
          if(listener!=null) {
            final String n=name; final Dinleyici d=listener;
            new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){d.esikAltinaInildi(n);}});
          }
        }
      }
    }
    java.util.ArrayList<String> activeFolders=new java.util.ArrayList<String>();
    for(String name:FOLDERS) if(p.getBoolean("alarm_"+name,false)) activeFolders.add(name);
    if(!activeFolders.isEmpty() && notifications && notificationAllowed) bildirimOzetiGoster(c,activeFolders);
    else if(activeFolders.isEmpty() && notificationManager!=null) notificationManager.cancel(SUMMARY_ID);
    p.edit().putLong("lastScan",now).apply();
    result.put("basarili",true);result.put("kontrolZamani",now);result.put("klasorler",folders);
    result.put("bildirimIzniVar",notificationAllowed);
    result.put("bildirimIzniGerekli",!notificationAllowed);
    result.put("bildirimGosterilebilir",notifications && notificationAllowed);
    result.put("bildirimIzniAciklamasi",notificationAllowed?"Bildirim izni kullanılabilir.":"Bildirim izni yok veya sistem bildirimleri kapalı; tarama yapıldı ancak bildirim gösterilemedi.");
    result.put("depolamaErisimiVar",true);
    result.put("depolamaIzniGerekli",false);
    result.put("depolamaErisimDurumu","ERISIM_VAR");
    result.put("depolamaErisimAciklamasi","Geçici medya klasörlerini okuma erişimi kullanılabilir.");
    return result;
  }

  private static void say(File dir,String boundary,long[] totals,Set<String> visited) throws IOException {
    String canonical=dir.getCanonicalPath();
    if(!canonical.equals(boundary) && !canonical.startsWith(boundary+File.separator))
      throw new SecurityException("Tarama yolu klasör sınırının dışına çıktı.");
    if(!visited.add(canonical)) return;
    File[] entries=dir.listFiles();
    if(entries==null) throw new IOException("Klasör listelenemedi: "+dir.getName());
    for(File f:entries) {
      String path=f.getCanonicalPath();
      if(!path.startsWith(boundary+File.separator)) continue;
      if(f.isDirectory()) say(f,boundary,totals,visited);
      else if(f.isFile()) {
        if(!f.canRead()) throw new IOException("Dosya okunamıyor: "+f.getName());
        totals[0]++; totals[1]+=Math.max(0L,f.length());
      }
    }
  }

  private static void bildirimGoster(Context c,int index,long count,long bytes,long limit,JSONObject settings,boolean firstNotice) {
    NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    if(nm==null) return;
    String channel="haydutlar_gecici_depolama_"+FOLDERS[index].toLowerCase(Locale.ROOT);
    if(Build.VERSION.SDK_INT>=26) {
      if(nm.getNotificationChannel(channel)==null) {
        NotificationChannel ch=new NotificationChannel(channel,"Geçici depolama - "+FOLDERS[index],NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(ch);
      }
      if(nm.getNotificationChannel("haydutlar_gecici_depolama_genel")==null)
        nm.createNotificationChannel(new NotificationChannel("haydutlar_gecici_depolama_genel","Geçici depolama özeti",NotificationManager.IMPORTANCE_HIGH));
    }
    String folder=FOLDERS[index];
    String title=sablon(settings.optString("baslikSablonu","Geçici depolama eşiği aşıldı: {klasor}"),folder,count,bytes,limit);
    String body=sablon(settings.optString("metinSablonu","{kullanilan} / {esik} kullanılıyor"),folder,count,bytes,limit);
    String expanded=sablon(settings.optString("genisletilmisSablon","{dosya_sayisi} dosya · {asim} eşik aşımı"),folder,count,bytes,limit);
    String style=settings.optString("gorunum","Big Text");
    Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,channel):new Notification.Builder(c);
    int visibility=settings.optInt("kilitEkraniGizliligi",Notification.VISIBILITY_PRIVATE);
    if(visibility!=Notification.VISIBILITY_PUBLIC && visibility!=Notification.VISIBILITY_PRIVATE && visibility!=Notification.VISIBILITY_SECRET) visibility=Notification.VISIBILITY_PRIVATE;
    b.setSmallIcon(c.getApplicationInfo().icon==0?android.R.drawable.stat_notify_error:c.getApplicationInfo().icon)
      .setContentTitle(title).setContentText(body).setAutoCancel(true).setGroup(GROUP).setOnlyAlertOnce(true)
      .setVisibility(visibility).setPriority(Notification.PRIORITY_HIGH);
    if("Big Text".equals(style)||"Big Picture".equals(style)||"Messaging".equals(style)||"Custom Layout".equals(style))
      b.setStyle(new Notification.BigTextStyle().bigText(expanded));
    else if("Inbox".equals(style))
      b.setStyle(new Notification.InboxStyle().addLine(body).addLine(expanded));
    Intent open=new Intent(c,GeciciDepolamaBildirimAlicisi.class).setAction(ACTION_OPEN).putExtra("folder",folder);
    PendingIntent pi=PendingIntent.getBroadcast(c,8800+index,open,pendingFlags());
    b.setContentIntent(pi);
    String actionText=settings.optString("butonMetni","Depolamayı yönet");
    JSONObject perFolderActions=settings.optJSONObject("butonMetinleri");
    if(perFolderActions!=null) actionText=perFolderActions.optString(folder,actionText);
    String actionCode="manage";
    JSONObject perFolderActionsCode=settings.optJSONObject("eylemKodlari");
    if(perFolderActionsCode!=null) actionCode=perFolderActionsCode.optString(folder,actionCode);
    Intent action=new Intent(c,GeciciDepolamaBildirimAlicisi.class).setAction(ACTION_ACTION).putExtra("folder",folder).putExtra("action",actionCode);
    b.addAction(0,actionText,PendingIntent.getBroadcast(c,8900+index,action,pendingFlags()));
    Intent dismiss=new Intent(c,GeciciDepolamaBildirimAlicisi.class).setAction(ACTION_DISMISS).putExtra("folder",folder);
    b.setDeleteIntent(PendingIntent.getBroadcast(c,9000+index,dismiss,pendingFlags()));
    nm.notify(IDS[index],b.build());
    final Dinleyici d=listener; if(firstNotice && d!=null) new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){d.bildirimOlusturuldu(folder,String.valueOf(IDS[index]));}});
  }

  private static void bildirimOzetiGoster(Context c,java.util.List<String> folders) {
    NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    if(nm==null)return;
    if(Build.VERSION.SDK_INT>=26 && nm.getNotificationChannel("haydutlar_gecici_depolama_genel")==null)
      nm.createNotificationChannel(new NotificationChannel("haydutlar_gecici_depolama_genel","Geçici depolama özeti",NotificationManager.IMPORTANCE_HIGH));
    Notification.Builder summary=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"haydutlar_gecici_depolama_genel"):new Notification.Builder(c);
    Intent open=new Intent(c,GeciciDepolamaBildirimAlicisi.class).setAction(ACTION_OPEN).putExtra("folder","Genel");
    summary.setContentIntent(PendingIntent.getBroadcast(c,8799,open,pendingFlags()));
    summary.setSmallIcon(c.getApplicationInfo().icon==0?android.R.drawable.stat_notify_error:c.getApplicationInfo().icon)
      .setContentTitle("Geçici depolama uyarısı").setContentText("Eşik aşan klasörler: "+android.text.TextUtils.join(", ",folders))
      .setGroup(GROUP).setGroupSummary(true).setOnlyAlertOnce(true).setPriority(Notification.PRIORITY_HIGH);
    nm.notify(SUMMARY_ID,summary.build());
  }

  private static int pendingFlags(){return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);}
  private static void bildirimKaldir(Context c,int index){NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm!=null)nm.cancel(IDS[index]);}
  static void bekleyenOlayiGonder(Context c) {
    String raw=prefs(c).getString("pendingEvent","");
    if(raw.length()==0 || listener==null)return;
    prefs(c).edit().remove("pendingEvent").apply();
    String[] parts=raw.split("\\|",3);
    if(parts.length<2)return;
    if(ACTION_ACTION.equals(parts[0])) listener.bildirimEylemiTiklandi(parts[1],parts.length>2?parts[2]:"");
    else if(ACTION_OPEN.equals(parts[0])) listener.bildirimTiklandi(parts[1]);
  }
  static void bildirimOlayi(Context c,String action,String folder,String actionName) {
    SharedPreferences p=prefs(c);
    if(ACTION_DISMISS.equals(action)){p.edit().putBoolean("dismissed_"+folder,true).apply();return;}
    Dinleyici d=listener;
    if(d!=null) {
      if(ACTION_ACTION.equals(action)) d.bildirimEylemiTiklandi(folder,actionName==null?"":actionName);
      else if(ACTION_OPEN.equals(action)) d.bildirimTiklandi(folder);
    } else {
      p.edit().putString("pendingEvent",action+"|"+folder+"|"+(actionName==null?"":actionName)).apply();
    }
  }
  static String boyut(long n) {
    if(n<1024L)return n+" B"; double v=n;String[] u={"KB","MB","GB","TB"};int i=-1;
    do{v/=1024.0;i++;}while(v>=1024.0&&i<u.length-1);
    return String.format(Locale.ROOT,"%.2f %s",v,u[i]);
  }
  private static String sablon(String s,String folder,long count,long bytes,long limit) {
    return s.replace("{uygulama}","Haydutlar Chat").replace("{klasor}",folder)
      .replace("{dosya_sayisi}",String.valueOf(count)).replace("{kullanilan}",boyut(bytes))
      .replace("{esik}",boyut(limit)).replace("{asim}",boyut(Math.max(0L,bytes-limit)))
      .replace("{tarih}",new SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(new Date()))
      .replace("{saat}",new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date()))
      .replace("{durum}",bytes>=limit?"Eşik aşıldı":"Normal");
  }
}