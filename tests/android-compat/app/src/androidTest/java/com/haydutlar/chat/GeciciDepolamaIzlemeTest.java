package com.haydutlar.chat;

import android.app.job.JobScheduler;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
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

  @Test public void targetScreenNameValidationRejectsMalformedNames() throws Exception {
    Method method=GeciciDepolamaIzleme.class.getDeclaredMethod("ekranAdiDogrula",String.class);
    method.setAccessible(true);
    assertEquals("Screen1",method.invoke(null,"Screen1"));
    try {
      method.invoke(null,"../bad");
      fail("Invalid screen names must be rejected");
    } catch(java.lang.reflect.InvocationTargetException expected) {
      assertTrue(expected.getCause() instanceof IllegalArgumentException);
    }
  }

  @Test public void periodicIntervalIsAtLeastFifteenMinutesAndCanBeCancelled() {
    isolated.edit().putBoolean("enabled",true).commit();
    GeciciDepolamaIzleme.zamanlamaAyarla(context,30,null);
    assertEquals(30,isolated.getInt("intervalMinutes",0));
    JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
    boolean found=false;
    for(android.app.job.JobInfo job:jobs.getAllPendingJobs())
      if(job.getId()==GeciciDepolamaTaramaServisi.JOB_ID) {
        found=true;
        if(Build.VERSION.SDK_INT>=24)assertTrue(job.getIntervalMillis()>=30L*60L*1000L);
      }
    assertTrue(found);
    GeciciDepolamaIzleme.durdur(context,null);
    assertFalse(isolated.getBoolean("enabled",true));
    for(android.app.job.JobInfo job:jobs.getAllPendingJobs())
      assertNotEquals(GeciciDepolamaTaramaServisi.JOB_ID,job.getId());
  }

  @Test public void thresholdReportContainsIndependentFolderMetrics() throws Exception {
    JSONObject report=new JSONObject();
    JSONArray folders=new JSONArray();
    String[] names={"Dosya","Ses","Muzik","Video"};
    long[] limits={400L*1024L*1024L,500L*1024L*1024L,5L*1024L*1024L*1024L,10L*1024L*1024L*1024L};
    for(int i=0;i<names.length;i++) {
      JSONObject folder=new JSONObject();
      folder.put("klasor",names[i]);folder.put("basarili",true);
      folder.put("dosyaSayisi",i+1);folder.put("kullanilanBayt",limits[i]-1024L);
      folder.put("kullanilanBoyut",GeciciDepolamaIzleme.boyut(limits[i]-1024L));
      folder.put("esikBayt",limits[i]);folder.put("esikBoyut",GeciciDepolamaIzleme.boyut(limits[i]));
      folder.put("kontrolZamani",123456789L);folders.put(folder);
    }
    report.put("tamTarama",true);report.put("klasorler",folders);
    Method method=GeciciDepolamaIzleme.class.getDeclaredMethod("esikRaporu",JSONObject.class);
    method.setAccessible(true);
    JSONObject result=(JSONObject)method.invoke(null,report);
    JSONArray items=result.getJSONArray("klasorler");
    assertEquals(4,items.length());
    for(int i=0;i<items.length();i++) {
      JSONObject item=items.getJSONObject(i);
      assertEquals(names[i],item.getString("klasor"));
      assertEquals(i+1,item.getLong("dosyaSayisi"));
      assertEquals(1024L,item.getLong("esigeKalanBayt"));
      assertEquals(0L,item.getLong("asimBayt"));
      assertFalse(item.getBoolean("esikAsildi"));
    }
  }

  @Test public void unreadableSubfolderProducesPartialScanStatus() throws Exception {
    java.io.File root=new java.io.File(context.getCacheDir(),"partial-scan-test");
    assertTrue(root.mkdirs()||root.isDirectory());
    java.io.File hidden=new java.io.File(root,"unreadable");
    assertTrue(hidden.mkdir()||hidden.isDirectory());
    assertTrue("Test requires removing read permission",hidden.setReadable(false,false));
    Method method=GeciciDepolamaIzleme.class.getDeclaredMethod("taraDizinKismi",
      java.io.File.class,String.class,Class.forName("com.haydutlar.chat.GeciciDepolamaIzleme$Sayim"),java.util.Set.class);
    method.setAccessible(true);
    Object stats=Class.forName("com.haydutlar.chat.GeciciDepolamaIzleme$Sayim").newInstance();
    java.util.Set<String> visited=new java.util.HashSet<String>();
    method.invoke(null,root,root.getCanonicalPath(),stats,visited);
    java.lang.reflect.Field complete=stats.getClass().getDeclaredField("tam");
    complete.setAccessible(true);
    assertFalse("Unreadable nested folder must mark the scan incomplete",complete.getBoolean(stats));
    java.lang.reflect.Field errors=stats.getClass().getDeclaredField("hatalar");
    errors.setAccessible(true);
    assertTrue(((StringBuilder)errors.get(stats)).length()>0);
    hidden.setReadable(true,false);
    deleteTree(root);
  }

  private static void deleteTree(java.io.File file) {
    java.io.File[] children=file.listFiles();
    if(children!=null)for(java.io.File child:children)deleteTree(child);
    file.delete();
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