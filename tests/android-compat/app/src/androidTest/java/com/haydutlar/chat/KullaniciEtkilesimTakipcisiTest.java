package com.haydutlar.chat;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Window;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.haydutlar.chat.compat.CompatHostActivity;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class KullaniciEtkilesimTakipcisiTest {
  private Context target;
  private SharedPreferences prefs;
  private android.app.Instrumentation instrumentation;
  private CompatHostActivity activity;

  @Before public void setUp() {
    instrumentation = InstrumentationRegistry.getInstrumentation();
    target = instrumentation.getTargetContext();
    prefs = target.getSharedPreferences("haydutlar_auto_backup", Context.MODE_PRIVATE);
    prefs.edit().clear().commit();
    KullaniciEtkilesimTakipcisi.testYazmaSinirlayicisiniSifirla();
    Application application = (Application) target.getApplicationContext();
    KullaniciEtkilesimTakipcisi.baslat(application, null);
    Intent intent = new Intent(target, CompatHostActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    activity = (CompatHostActivity) instrumentation.startActivitySync(intent);
    instrumentation.waitForIdleSync();
    assertNotNull(activity);
    assertTrue("Lifecycle callbacks must wrap the resumed Activity window",
      KullaniciEtkilesimTakipcisi.takipciMi(activity.getWindow().getCallback()));
  }

  @After public void tearDown() {
    if (activity != null) {
      instrumentation.runOnMainSync(new Runnable() {
        @Override public void run() { activity.finish(); }
      });
      instrumentation.waitForIdleSync();
    }
  }

  @Test public void touchDownIsRecordedWithoutCapturingContent() {
    final Window.Callback callback = activity.getWindow().getCallback();
    instrumentation.runOnMainSync(new Runnable() {
      @Override public void run() {
        MotionEvent event = MotionEvent.obtain(System.currentTimeMillis(),
          System.currentTimeMillis(), MotionEvent.ACTION_DOWN, 24.0f, 36.0f, 0);
        try { callback.dispatchTouchEvent(event); } finally { event.recycle(); }
      }
    });
    long last = KullaniciEtkilesimTakipcisi.sonEtkilesimZamani(target);
    assertTrue(last > 0L);
    assertEquals("dokunma", prefs.getString("lastUserInteractionType", ""));
    assertTrue(KullaniciEtkilesimTakipcisi.yakinEtkilesimVarMi(
      target, System.currentTimeMillis(), KullaniciEtkilesimTakipcisi.AKTIFLIK_ESIGI_MS));
    assertEquals(2, prefs.getAll().size());
    assertFalse(prefs.contains("typedText"));
    assertFalse(prefs.contains("touchCoordinates"));
  }

  @Test public void keyboardInputCountsButVolumeKeysDoNot() {
    final Window.Callback callback = activity.getWindow().getCallback();
    instrumentation.runOnMainSync(new Runnable() {
      @Override public void run() {
        callback.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
      }
    });
    assertTrue(KullaniciEtkilesimTakipcisi.sonEtkilesimZamani(target) > 0L);
    assertEquals("klavye", prefs.getString("lastUserInteractionType", ""));
    prefs.edit().clear().commit();
    KullaniciEtkilesimTakipcisi.testYazmaSinirlayicisiniSifirla();
    instrumentation.runOnMainSync(new Runnable() {
      @Override public void run() {
        callback.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP));
      }
    });
    assertEquals(0L, KullaniciEtkilesimTakipcisi.sonEtkilesimZamani(target));
  }

  @Test public void activityAloneDoesNotCountAsActiveUse() {
    assertFalse(KullaniciEtkilesimTakipcisi.yakinEtkilesimVarMi(
      target, System.currentTimeMillis(), KullaniciEtkilesimTakipcisi.AKTIFLIK_ESIGI_MS));
  }

  @Test public void recentInputExpiresAfterTwoMinutes() {
    final Window.Callback callback = activity.getWindow().getCallback();
    instrumentation.runOnMainSync(new Runnable() {
      @Override public void run() {
        MotionEvent event = MotionEvent.obtain(System.currentTimeMillis(),
          System.currentTimeMillis(), MotionEvent.ACTION_DOWN, 10.0f, 10.0f, 0);
        try { callback.dispatchTouchEvent(event); } finally { event.recycle(); }
      }
    });
    long last = KullaniciEtkilesimTakipcisi.sonEtkilesimZamani(target);
    assertTrue(KullaniciEtkilesimTakipcisi.yakinEtkilesimVarMi(target, last + 120000L, 120000L));
    assertFalse(KullaniciEtkilesimTakipcisi.yakinEtkilesimVarMi(target, last + 120001L, 120000L));
  }
}
