package com.haydutlar.chat;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** OS-managed periodic scanner; no permanent foreground service is kept alive. */
public final class GeciciDepolamaTaramaServisi extends JobService {
  static final int JOB_ID=0x48434710;
  static void zamanla(Context context){zamanla(context,15);}
  static void zamanla(Context context,int dakika) {
    JobScheduler scheduler=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    if(scheduler==null)return;
    int interval=Math.max(15,Math.min(10080,dakika));
    JobInfo job=new JobInfo.Builder(JOB_ID,new ComponentName(context,GeciciDepolamaTaramaServisi.class))
      .setPersisted(true).setPeriodic(interval*60L*1000L).build();
    scheduler.cancel(JOB_ID);
    scheduler.schedule(job);
  }
  static void durdur(Context context) {
    JobScheduler scheduler=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    if(scheduler!=null)scheduler.cancel(JOB_ID);
  }
  @Override public boolean onStartJob(final JobParameters params) {
    if(!GeciciDepolamaIzleme.prefs(getApplicationContext()).getBoolean("enabled",false)){
      jobFinished(params,false);return false;
    }
    GeciciDepolamaIzleme.kontrolEt(getApplicationContext(),new GeciciDepolamaIzleme.Dinleyici(){
      private void finish(){jobFinished(params,false);}
      public void sistemBaslatildi(boolean ok,String message){}
      public void taramaTamamlandi(String result){}
      public void bilgilerHazir(String result){}
      public void esikKontrolEdildi(String result){}
      public void esikAsildi(String folder,String result){}
      public void esikNormaleDondu(String folder,String result){}
      public void uyariOlusturuldu(String folder,String id){}
      public void ekranBelirlendi(String folder,String screen,boolean ok,String message){}
      public void ekranAcildi(String folder,String screen,boolean ok,String message){}
      public void zamanlamaAyarlandi(int minutes,boolean ok,String message){}
      public void sistemDurduruldu(boolean ok,String message){}
      public void hata(String code,String message){}
      public void taramaBitti(){finish();}
      public void klasorTaramasiTamamlandi(String folder,long count,long bytes,String size,boolean ok,boolean complete,long time,String error){}
      public void genelTaramaTamamlandi(long total,int success,int failed,boolean complete,long time){}
      public void altKlasorTaramasiTamamlandi(String parent,String child,long count,long bytes,String size,boolean ok,boolean complete,long time,String error){}
      public void klasorEsigiKontrolEdildi(String folder,long count,long bytes,String size,long limit,String limitSize,long remaining,String remainingSize,long over,String overSize,boolean exceeded,boolean ok,long time,String error){}
      public void klasorEsigiAsildi(String folder,long count,long bytes,String size,long limit,String limitSize,long over,String overSize,long time){}
      public void klasorEsigiNormaleDondu(String folder,long count,long bytes,String size,long limit,String limitSize,long remaining,String remainingSize,long time){}
    });
    return true;
  }
  @Override public boolean onStopJob(JobParameters params){return GeciciDepolamaIzleme.prefs(getApplicationContext()).getBoolean("enabled",false);}
}