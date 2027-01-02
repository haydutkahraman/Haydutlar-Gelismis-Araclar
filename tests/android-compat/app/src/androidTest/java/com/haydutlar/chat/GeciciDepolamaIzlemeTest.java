package com.haydutlar.chat;

import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class GeciciDepolamaIzlemeTest {
  private Context context;
  private SharedPreferences isolated;

  @Before public void setUp() {
    context=InstrumentationRegistry.getInstrumentation().getTargetContext();
    isolated=context.getSharedPreferences(GeciciDepolamaIzleme.PREFS,Context.MODE_PRIVATE);
    isolated.edit().clear().commit();
    GeciciDepolamaTaramaServisi.durdur(context);
  }

  @Test public void configurationIsStoredSeparatelyAndCanDisableBackgroundWork() throws Exception {
    JSONObject settings=new JSONObject();
    settings.put("bildirimEtkin",false);
    settings.put("otomatikKontrolEtkin",false);
    settings.put("gorunum","Inbox");
    JSONObject actions=new JSONObject(); actions.put("Dosya","Dosyaları yönet");
    settings.put("butonMetinleri",actions);
    GeciciDepolamaIzleme.yapilandir(context,settings.toString());
    JSONObject status=new JSONObject(GeciciDepolamaIzleme.durumGetir(context));
    assertFalse(status.getBoolean("bildirimEtkin"));
    assertFalse(status.getBoolean("otomatikKontrolEtkin"));
    assertEquals(15,status.getInt("kontrolAraligiDakika"));
    assertFalse(context.getSharedPreferences("haydutlar_chat",Context.MODE_PRIVATE)
      .contains("alarm_Dosya"));
    if(Build.VERSION.SDK_INT>=21) {
      JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      boolean found=false;
      for(android.app.job.JobInfo job:jobs.getAllPendingJobs())
        if(job.getId()==GeciciDepolamaTaramaServisi.JOB_ID) found=true;
      assertFalse(found);
    }
  }

  @Test public void invalidNotificationStyleIsRejectedWithoutChangingSettings() throws Exception {
    GeciciDepolamaIzleme.yapilandir(context,"{\\"gorunum\\":\\"Big Text\\"}");
    String before=isolated.getString("settings","");
    try {
      GeciciDepolamaIzleme.yapilandir(context,"{\\"gorunum\\":\\"Unknown\\"}");
      fail("Unknown style must be rejected");
    } catch(IllegalArgumentException expected) {}
    assertEquals(before,isolated.getString("settings",""));
  }

  @Test public void alarmStateAndNotificationPreferencesUseDedicatedNamespace() throws Exception {
    isolated.edit().putBoolean("alarm_Dosya",true).putBoolean("dismissed_Dosya",true).commit();
    JSONObject status=new JSONObject(GeciciDepolamaIzleme.durumGetir(context));
    JSONObject first=status.getJSONArray("alarmlar").getJSONObject(0);
    assertEquals("Dosya",first.getString("klasor"));
    assertTrue(first.getBoolean("alarmEtkin"));
    assertTrue(first.getBoolean("bildirimKapatildi"));
    assertFalse(context.getSharedPreferences("haydutlar_bildirim_v2_ayarlar",Context.MODE_PRIVATE)
      .contains("alarm_Dosya"));
  }

  @Test public void internalStartDefaultsEnableNotificationsAndPeriodicChecks() throws Exception {
    GeciciDepolamaIzleme.varsayilanlariUygula(context);
    JSONObject settings=new JSONObject(isolated.getString("settings","{}"));
    assertTrue(settings.getBoolean("bildirimEtkin"));
    assertTrue(settings.getBoolean("otomatikKontrolEtkin"));
    assertEquals("Big Text",settings.getString("gorunum"));
    assertEquals(0,settings.getInt("kilitEkraniGizliligi"));
    JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    boolean found=false;
    for(android.app.job.JobInfo job:jobs.getAllPendingJobs())
      if(job.getId()==GeciciDepolamaTaramaServisi.JOB_ID) found=true;
    assertTrue(found);
  }

  @Test public void storageAccessCheckMatchesAndroidRuntimePermissionState() {
    boolean expected=android.os.Environment.MEDIA_MOUNTED.equals(android.os.Environment.getExternalStorageState());
    if(expected && Build.VERSION.SDK_INT>=30)
      expected=android.os.Environment.isExternalStorageManager() || android.os.Environment.isExternalStorageLegacy();
    else if(expected && Build.VERSION.SDK_INT==29)
      expected=context.getApplicationInfo().targetSdkVersion<=29 && android.os.Environment.isExternalStorageLegacy();
    else if(expected && Build.VERSION.SDK_INT>=23)
      expected=context.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")==android.content.pm.PackageManager.PERMISSION_GRANTED;
    assertEquals(expected,GeciciDepolamaIzleme.depolamaErisimiVar(context));
  }

  @Test public void notificationPermissionCheckMatchesAndroidRuntimeStateWithoutRequestingIt() {
    boolean expected=true;
    if(Build.VERSION.SDK_INT>=33)
      expected=context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED;
    if(Build.VERSION.SDK_INT>=24) {
      android.app.NotificationManager manager=(android.app.NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      expected=expected && manager!=null && manager.areNotificationsEnabled();
    }
    assertEquals(expected,GeciciDepolamaIzleme.bildirimIzniVar(context));
  }
}
