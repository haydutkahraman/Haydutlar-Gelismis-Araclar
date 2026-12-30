package com.haydutlar.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Ortak otomatik yedekleme takvim motoru.
 * Hem normal sonraki çalışmayı hem geçmiş görev üretimini aynı ISO/tarih kurallarıyla hesaplar.
 */
public final class OtomatikYedeklemeTakvimMotoru {
  public static final long GECIKME_TOLERANSI_MS = 5L * 60L * 1000L;
  private static final String PREFS = "haydutlar_auto_backup";
  private OtomatikYedeklemeTakvimMotoru() {}

  public static int isoHaftaGunu(Calendar value) {
    int day=value.get(Calendar.DAY_OF_WEEK);
    return day==Calendar.SUNDAY?7:day-1;
  }

  public static long tarihiCoz(String value,boolean endOfDay) {
    try {
      if(value==null||value.trim().length()==0)return 0L;
      String text=value.trim();
      SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
      format.setLenient(false);
      ParsePosition position=new ParsePosition(0);
      Date parsed=format.parse(text,position);
      if(parsed==null||position.getIndex()!=text.length())return 0L;
      Calendar c=Calendar.getInstance();
      c.setTime(parsed);
      c.set(Calendar.HOUR_OF_DAY,endOfDay?23:0);
      c.set(Calendar.MINUTE,endOfDay?59:0);
      c.set(Calendar.SECOND,endOfDay?59:0);
      c.set(Calendar.MILLISECOND,endOfDay?999:0);
      return c.getTimeInMillis();
    } catch(Exception e) {
      return 0L;
    }
  }

  public static boolean gecikmisZamanlamaMi(long plannedAt,long now) {
    return plannedAt>0L && now>plannedAt && now-plannedAt>GECIKME_TOLERANSI_MS;
  }

  /**
   * Cihazın bu açılış oturumunda aynı kalıp kalmadığını belirleyen kimlik.
   * API 24+ Android BOOT_COUNT kullanır; API 21-23 için açılış epoch'u yedek kimliktir.
   */
  public static String bootOturumKimliginiGetir(Context context) {
    if(context!=null && Build.VERSION.SDK_INT>=24) {
      try {
        int count=Settings.Global.getInt(context.getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        if(count>=0)return "boot-count:"+count;
      } catch(Exception ignored) {}
    }
    long bootEpoch=System.currentTimeMillis()-SystemClock.elapsedRealtime();
    return "boot-epoch:"+ (bootEpoch/1000L);
  }

  /** 03:00 için ertelenmiş görevin aynı yerel gün içinde son kontrol olarak geçerli kalmasını sağlar. */
  public static boolean ertelenmisYenidenDenemeGecerliMi(long scheduledAt,long retryAt,
      long originalTargetAt,String scheduledBootId,String currentBootId,long bootTime,long now) {
    if(scheduledAt<=0L || retryAt<=0L || scheduledAt!=retryAt ||
        originalTargetAt<=0L || originalTargetAt>=retryAt || now<retryAt ||
        scheduledBootId==null || scheduledBootId.length()==0 ||
        currentBootId==null || currentBootId.length()==0 || !ayniYerelGunMu(retryAt,now))return false;
    if(scheduledBootId.equals(currentBootId))return true;
    // Telefon 03:00'dan önce yeniden açıldıysa görev, Android geciktirse bile
    // aynı takvim çalışmasının son kontrolüdür; 03:00'dan sonra açıldıysa kaçırılmıştır.
    if(bootTime>0L && bootTime<retryAt)return true;
    // Yeniden açılıştan sonraki ilk beş dakika normal Android teslim toleransıdır.
    return now-retryAt<=GECIKME_TOLERANSI_MS;
  }

  /** Ertelenmiş 03:00 son kontrolü dışındaki gerçek kaçırılmış görevleri belirler. */
  public static boolean kacirilanZamanlamaMi(long plannedAt,long now,long bootTime,
      boolean deferredRetryValid) {
    if(deferredRetryValid)return false;
    boolean missedByReboot=plannedAt>0L && bootTime>0L && plannedAt<bootTime-60000L;
    return missedByReboot || gecikmisZamanlamaMi(plannedAt,now);
  }

  private static boolean ayniYerelGunMu(long first,long second) {
    Calendar a=Calendar.getInstance(),b=Calendar.getInstance();
    a.setTimeInMillis(first);b.setTimeInMillis(second);
    return a.get(Calendar.YEAR)==b.get(Calendar.YEAR) &&
      a.get(Calendar.DAY_OF_YEAR)==b.get(Calendar.DAY_OF_YEAR);
  }

  /** 02:00-02:59 aralığında, yalnızca ön planda ve son iki dakikada gerçek girdi varsa erteler. */
  public static boolean ertelemeGerekliMi(int scheduledMinute,Calendar localNow,
      boolean appForeground,boolean recentUserInput) {
    return localNow!=null && scheduledMinute>=120 && scheduledMinute<180
      && localNow.get(Calendar.HOUR_OF_DAY)==2 && appForeground && recentUserInput;
  }

  public static long sonrakiCalisma(Context context,long after) {
    try {
      SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
      String type=p.getString("scheduleType","gunluk");
      int minute=p.getInt("backupMinuteOfDay",120);
      if(minute<0||minute>1439)return 0L;
      JSONObject cfg=new JSONObject(p.getString("calendarConfig","{}"));
      String startText=cfg.optString("baslangicTarihi","");
      String endText=cfg.optString("bitisTarihi","");
      long start=tarihiCoz(startText,false),end=tarihiCoz(endText,true);
      if((startText.length()>0&&start==0L)||(endText.length()>0&&end==0L)
          ||(start>0L&&end>0L&&start>end))return 0L;

      if("ozel".equals(type)||"özel".equals(type)||"aralik".equals(type)) {
        int interval=Math.max(15,Math.min(525600,p.getInt("interval",1440)));
        long reference=p.getLong("lastTime",0L);
        long next=(reference>0L?reference:System.currentTimeMillis())+interval*60L*1000L;
        if(next<=after)next=after+interval*60L*1000L;
        return end>0L&&next>end?0L:next;
      }

      Calendar base=Calendar.getInstance();
      base.setTimeInMillis(Math.max(after,System.currentTimeMillis()));
      Calendar candidate=(Calendar)base.clone();
      setTime(candidate,minute);
      if(!candidate.after(base))candidate.add(Calendar.DAY_OF_MONTH,1);
      if(start>0L&&candidate.getTimeInMillis()<start) {
        candidate.setTimeInMillis(start);
        setTime(candidate,minute);
      }
      JSONArray weekdays=cfg.optJSONArray("haftaninGunleri");
      int monthDay=Math.max(1,Math.min(31,cfg.optInt("ayinGunu",p.getInt("monthAnchorDay",1))));

      for(int tries=0;tries<370;tries++) {
        if("haftalik".equals(type)||"haftalık".equals(type)) {
          if(!isSelectedWeekday(weekdays,p.getInt("weekday",1),candidate)) {
            addDay(candidate,minute);
            continue;
          }
        } else if("aylik".equals(type)||"aylık".equals(type)) {
          setMonthlyDay(candidate,monthDay);
          if(!candidate.after(base)) {
            candidate.add(Calendar.MONTH,1);
            setMonthlyDay(candidate,monthDay);
          }
        } else if(!"gunluk".equals(type)&&!"günlük".equals(type)) {
          return 0L;
        }

        long value=candidate.getTimeInMillis();
        if((start==0L||value>=start)&&(end==0L||value<=end)&&value>after)return value;
        if(end>0L&&value>end)return 0L;
        addDay(candidate,minute);
      }
      return 0L;
    } catch(Exception e) {
      android.util.Log.e("HaydutlarChat","Sonraki otomatik yedek zamanı hesaplanamadı",e);
      return 0L;
    }
  }

  /** Kaçırılan hedefleri üretirken normal takvimle aynı gün ve ay sonu kurallarını uygular. */
  public static long tarihselSonrakiCalisma(Context context,long after) {
    try {
      SharedPreferences p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
      String type=p.getString("scheduleType","gunluk");
      int minute=p.getInt("backupMinuteOfDay",120);
      if(minute<0||minute>1439)return 0L;
      JSONObject cfg=new JSONObject(p.getString("calendarConfig","{}"));
      String startText=cfg.optString("baslangicTarihi","");
      String endText=cfg.optString("bitisTarihi","");
      long start=tarihiCoz(startText,false),end=tarihiCoz(endText,true);
      if((startText.length()>0&&start==0L)||(endText.length()>0&&end==0L)
          ||(start>0L&&end>0L&&start>end))return 0L;

      if("ozel".equals(type)||"özel".equals(type)||"aralik".equals(type)) {
        int interval=Math.max(15,Math.min(525600,p.getInt("interval",1440)));
        long next=after+interval*60L*1000L;
        return end>0L&&next>end?0L:next;
      }

      Calendar base=Calendar.getInstance();
      base.setTimeInMillis(after);
      Calendar candidate=(Calendar)base.clone();
      setTime(candidate,minute);
      if(!candidate.after(base))candidate.add(Calendar.DAY_OF_MONTH,1);
      if(start>0L&&candidate.getTimeInMillis()<start) {
        candidate.setTimeInMillis(start);
        setTime(candidate,minute);
      }
      JSONArray weekdays=cfg.optJSONArray("haftaninGunleri");
      int monthDay=Math.max(1,Math.min(31,cfg.optInt("ayinGunu",p.getInt("monthAnchorDay",1))));

      for(int tries=0;tries<4000;tries++) {
        if("aylik".equals(type)||"aylık".equals(type)) {
          setMonthlyDay(candidate,monthDay);
          if(!candidate.after(base)) {
            candidate.add(Calendar.MONTH,1);
            setMonthlyDay(candidate,monthDay);
          }
        } else if("haftalik".equals(type)||"haftalık".equals(type)) {
          if(!isSelectedWeekday(weekdays,p.getInt("weekday",1),candidate)) {
            addDay(candidate,minute);
            continue;
          }
        } else if(!"gunluk".equals(type)&&!"günlük".equals(type)) {
          return 0L;
        }

        long value=candidate.getTimeInMillis();
        if((start==0L||value>=start)&&(end==0L||value<=end)&&value>after)return value;
        if(end>0L&&value>end)return 0L;
        addDay(candidate,minute);
      }
      return 0L;
    } catch(Exception e) {
      android.util.Log.e("HaydutlarChat","Tarihsel otomatik yedek görevleri hesaplanamadı",e);
      return 0L;
    }
  }

  private static void setTime(Calendar value,int minute) {
    value.set(Calendar.HOUR_OF_DAY,minute/60);
    value.set(Calendar.MINUTE,minute%60);
    value.set(Calendar.SECOND,0);
    value.set(Calendar.MILLISECOND,0);
  }

  private static void addDay(Calendar value,int minute) {
    value.add(Calendar.DAY_OF_MONTH,1);
    setTime(value,minute);
  }

  private static void setMonthlyDay(Calendar value,int selectedDay) {
    int day=Math.max(1,Math.min(31,selectedDay));
    value.set(Calendar.DAY_OF_MONTH,1);
    value.set(Calendar.DAY_OF_MONTH,Math.min(day,value.getActualMaximum(Calendar.DAY_OF_MONTH)));
  }

  private static boolean isSelectedWeekday(JSONArray weekdays,int fallback,Calendar candidate) {
    int iso=isoHaftaGunu(candidate);
    if(weekdays!=null&&weekdays.length()>0) {
      for(int i=0;i<weekdays.length();i++)if(weekdays.optInt(i,-1)==iso)return true;
      return false;
    }
    return iso==fallback;
  }
}
