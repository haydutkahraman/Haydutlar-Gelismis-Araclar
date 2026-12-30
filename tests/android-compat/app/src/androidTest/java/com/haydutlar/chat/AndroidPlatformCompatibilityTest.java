package com.haydutlar.chat;

import android.app.AlarmManager;
import android.app.Application;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.security.KeyPairGeneratorSpec;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.util.Calendar;
import java.util.Date;
import javax.crypto.Cipher;
import javax.security.auth.x500.X500Principal;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class AndroidPlatformCompatibilityTest {
  private final Context target = InstrumentationRegistry.getInstrumentation().getTargetContext();

  @Test public void requiredSystemServicesAndVersionGatedApisAreAvailable() {
    assertTrue(Build.VERSION.SDK_INT >= 21);
    assertNotNull(target.getSystemService(Context.ALARM_SERVICE));
    assertNotNull(target.getSystemService(Context.POWER_SERVICE));
    assertNotNull(target.getSystemService(Context.NOTIFICATION_SERVICE));
    if (Build.VERSION.SDK_INT >= 23) {
      target.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
      PowerManager power = (PowerManager) target.getSystemService(Context.POWER_SERVICE);
      assertNotNull(power);
      power.isIgnoringBatteryOptimizations(target.getPackageName());
    }
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationManager nm = (NotificationManager) target.getSystemService(Context.NOTIFICATION_SERVICE);
      assertNull(nm.getNotificationChannel("haydutlar_test_missing_channel"));
    }
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager();
    if (Build.VERSION.SDK_INT >= 31) {
      AlarmManager alarms = (AlarmManager) target.getSystemService(Context.ALARM_SERVICE);
      assertNotNull(alarms);
      alarms.canScheduleExactAlarms();
    }
    if (Build.VERSION.SDK_INT >= 33)
      target.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS);
    assertNotNull((Application) target.getApplicationContext());
  }

  @Test public void androidKeystoreRsaWrappingRoundTripsAes256Material() throws Exception {
    String alias = "haydutlar_compat_" + System.currentTimeMillis();
    KeyStore store = KeyStore.getInstance("AndroidKeyStore");
    store.load(null);
    byte[] aesMaterial = new byte[32];
    for (int i = 0; i < aesMaterial.length; i++) aesMaterial[i] = (byte) (i * 7 + 3);
    try {
      Calendar calendar = Calendar.getInstance();
      Date start = calendar.getTime();
      calendar.add(Calendar.YEAR, 2);
      Date end = calendar.getTime();
      KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
      generator.initialize(new KeyPairGeneratorSpec.Builder(target)
        .setAlias(alias)
        .setSubject(new X500Principal("CN=Haydutlar Android Compatibility Test"))
        .setSerialNumber(BigInteger.ONE)
        .setStartDate(start)
        .setEndDate(end)
        .setKeySize(2048)
        .build());
      KeyPair pair = generator.generateKeyPair();
      Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
      cipher.init(Cipher.ENCRYPT_MODE, pair.getPublic());
      byte[] wrapped = cipher.doFinal(aesMaterial);
      PrivateKey privateKey = (PrivateKey) store.getKey(alias, null);
      assertNotNull(privateKey);
      cipher.init(Cipher.DECRYPT_MODE, privateKey);
      assertArrayEquals(aesMaterial, cipher.doFinal(wrapped));
    } finally {
      if (store.containsAlias(alias)) store.deleteEntry(alias);
    }
  }
}
