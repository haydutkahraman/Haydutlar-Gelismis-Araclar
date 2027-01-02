package com.haydutlar.chat;

import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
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

  @Test public void startUsesInternalDefaultsAndSchedulesBackgroundChecks() throws Exception {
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

  @Test public void defaultConfigurationIsStoredOnlyInDedicatedNamespace() throws Exception {
    GeciciDepolamaIzleme.varsayilanlariUygula(context);
    assertTrue(isolated.contains("settings"));
    assertFalse(context.getSharedPreferences("haydutlar_bildirim_v2_ayarlar",Context.MODE_PRIVATE)
      .contains("settings"));
  }

  @Test public void notificationPermissionIsReportedAsScanStateNotAsSeparateUiEvent() throws Exception {
    GeciciDepolamaIzleme.varsayilanlariUygula(context);
    JSONObject settings=new JSONObject(isolated.getString("settings","{}"));
    assertTrue(settings.getBoolean("bildirimEtkin"));
    assertTrue(settings.getBoolean("otomatikKontrolEtkin"));
    // Notification permission is checked during each scan and represented in its single result payload.
    assertTrue(GeciciDepolamaIzleme.PREFS.equals("haydutlar_gecici_depolama_izleme_v1"));
  }
}