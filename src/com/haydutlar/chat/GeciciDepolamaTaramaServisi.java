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
  static void zamanla(Context context) {
    JobScheduler scheduler=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    if(scheduler==null)return;
    JobInfo job=new JobInfo.Builder(JOB_ID,new ComponentName(context,GeciciDepolamaTaramaServisi.class))
      .setPersisted(true).setPeriodic(15L*60L*1000L).build();
    scheduler.schedule(job);
  }
  static void durdur(Context context) {
    JobScheduler scheduler=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    if(scheduler!=null)scheduler.cancel(JOB_ID);
  }
  @Override public boolean onStartJob(final JobParameters params) {
    GeciciDepolamaIzleme.kontrolEt(getApplicationContext(),new GeciciDepolamaIzleme.Dinleyici(){
      private void finish(){jobFinished(params,false);}
      public void kontrolTamamlandi(String sonuc){finish();}
      public void esikAsildi(String klasor,String sonuc){}
      public void esikAltinaInildi(String klasor){}
      public void kontrolHatasi(String kod,String aciklama){finish();}
      public void bildirimTiklandi(String klasor){}
      public void bildirimEylemiTiklandi(String klasor,String eylem){}
      public void bildirimOlusturuldu(String klasor,String bildirimId){}
      public void bildirimIzniGerekli(){}
    });
    return true;
  }
  @Override public boolean onStopJob(JobParameters params){return true;}
}