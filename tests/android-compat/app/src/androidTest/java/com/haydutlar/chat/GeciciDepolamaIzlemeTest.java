package com.haydutlar.chat;

import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Method;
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
    GeciciDepolamaIzleme.dinleyiciAyarla(null);
  }

  @Test public void monitorUsesItsOwnPreferencesNamespace() {
    assertNotEquals("haydutlar_bildirim_v2_ayarlar",GeciciDepolamaIzleme.PREFS);
    isolated.edit().putBoolean("alarm_Dosya",true).commit();
    assertFalse(context.getSharedPreferences("haydutlar_bildirim_v2_ayarlar",Context.MODE_PRIVATE)
      .contains("alarm_Dosya"));
  }

  @Test public void targetScreenIsStoredPerFolderAndValidated() throws Exception {
    GeciciDepolamaIzleme.ekranBelirle(context,"Dosya","Screen1",null);
    JSONObject routes=new JSONObject(isolated.getString("screenRoutes","{}"));
    assertEquals("Screen1",routes.getString("Dosya"));
    try {
      GeciciDepolamaIzleme.ekranBelirle(context,"Dosya","../bad",null);
      fail("Invalid screen names must be rejected");
    } catch(RuntimeException expected) {}
    assertEquals("Screen1",new JSONObject(isolated.getString("screenRoutes","{}")).getString("Dosya"));
  }

  @Test public void periodicIntervalIsAtLeastFifteenMinutesAndCanBeCancelled() {
    isolated.edit().putBoolean("enabled",true).commit();
    GeciciDepolamaIzleme.zamanlamaAyarla(context,1,null);
    assertEquals(15,isolated.getInt("intervalMinutes",0));
    JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    boolean found=false;
    for(android.app.job.JobInfo job:jobs.getAllPendingJobs())
      if(job.getId()==GeciciDepolamaTaramaServisi.JOB_ID) {
        found=true;
        assertTrue(job.getIntervalMillis()>=15L*60L*1000L);
      }
    assertTrue(found);
    GeciciDepolamaIzleme.durdur(context,null);
    assertFalse(isolated.getBoolean("enabled",true));
    for(android.app.job.JobInfo job:jobs.getAllPendingJobs())
      assertNotEquals(GeciciDepolamaTaramaServisi.JOB_ID,job.getId());
  }

  @Test public void thresholdUsesStrictGreaterThanNotGreaterOrEqual() throws Exception {
    JSONObject report=new JSONObject();
    JSONArray folders=new JSONArray();
    JSONObject folder=new JSONObject();
    folder.put("klasor","Dosya");
    folder.put("basarili",true);
    folder.put("kullanilanBayt",400L*1024L*1024L);
    folder.put("esikBayt",400L*1024L*1024L);
    folders.put(folder);
    report.put("tamTarama",true);
    report.put("klasorler",folders);
    Method method=GeciciDepolamaIzleme.class.getDeclaredMethod("esikRaporu",JSONObject.class);
    method.setAccessible(true);
    JSONObject result=(JSONObject)method.invoke(null,report);
    assertFalse(result.getJSONArray("klasorler").getJSONObject(0).getBoolean("esikAsildi"));
  }
}