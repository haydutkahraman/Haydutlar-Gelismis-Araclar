package com.haydutlar.chat;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Calendar;
import java.util.Locale;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class OtomatikYedeklemeTakvimMotoruTest {
  private Context context;
  private SharedPreferences prefs;

  @Before public void setUp() {
    context=InstrumentationRegistry.getInstrumentation().getTargetContext();
    prefs=context.getSharedPreferences("haydutlar_auto_backup",Context.MODE_PRIVATE);
    prefs.edit().clear().commit();
  }

  private long at(int year,int month,int day,int hour,int minute) {
    Calendar c=Calendar.getInstance();
    c.clear();
    c.set(year,month-1,day,hour,minute,0);
    c.set(Calendar.MILLISECOND,0);
    return c.getTimeInMillis();
  }

  private void config(String type,int minute,String start,String end,int monthDay,int... weekdays) throws Exception {
    JSONObject json=new JSONObject();
    json.put("tur",type);
    json.put("baslangicTarihi",start==null?"":start);
    json.put("bitisTarihi",end==null?"":end);
    if(monthDay>0)json.put("ayinGunu",monthDay);
    if(weekdays!=null&&weekdays.length>0){
      JSONArray days=new JSONArray();for(int d:weekdays)days.put(d);
      json.put("haftaninGunleri",days);
    }
    prefs.edit().putString("calendarConfig",json.toString())
      .putString("scheduleType",type).putInt("backupMinuteOfDay",minute).commit();
  }

  @Test public void weeklyUsesIsoMondayToSundayAndSelectedDaysOnly() throws Exception {
    config("haftalik",123,"2027-01-01","2027-01-31",0,1,5);
    long next=OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(context,at(2027,1,5,3,0));
    assertEquals(at(2027,1,8,2,3),next);
    Calendar friday=Calendar.getInstance();friday.setTimeInMillis(next);
    assertEquals(5,OtomatikYedeklemeTakvimMotoru.isoHaftaGunu(friday));
  }

  @Test public void monthlyDay31ClampsToFebruaryEndInCommonYear() throws Exception {
    config("aylik",123,"2027-01-01","2027-12-31",31);
    long next=OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(context,at(2027,1,31,3,0));
    assertEquals(at(2027,2,28,2,3),next);
  }

  @Test public void monthlyDay31UsesFebruary29InLeapYear() throws Exception {
    config("aylik",123,"2028-01-01","2028-12-31",31);
    long next=OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(context,at(2028,1,31,3,0));
    assertEquals(at(2028,2,29,2,3),next);
  }

  @Test public void historicalMonthlyCalculationAdvancesToNextMonthAfterSelectedDay() throws Exception {
    config("aylik",123,"2027-01-01","2027-12-31",15);
    long next=OtomatikYedeklemeTakvimMotoru.tarihselSonrakiCalisma(context,at(2027,1,25,3,0));
    assertEquals(at(2027,2,15,2,3),next);
  }

  @Test public void startDateIsInclusiveAndNoRunOccursAfterEndDate() throws Exception {
    config("gunluk",945,"2027-01-10","2027-01-10",0);
    assertEquals(at(2027,1,10,15,45),
      OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(context,at(2027,1,9,16,0)));
    assertEquals(0L,OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(context,at(2027,1,10,15,45)));
  }

  @Test public void dailyScheduleDoesNotRunBeforeConfiguredStartDate() throws Exception {
    config("gunluk",120,"2027-01-03","2027-01-05",0);
    assertEquals(at(2027,1,3,2,0),
      OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(context,at(2027,1,1,23,0)));
  }

  @Test public void sameBootAndroidDelayIsDetectedWithoutReboot() {
    long planned=at(2027,1,1,2,3);
    assertFalse(OtomatikYedeklemeTakvimMotoru.gecikmisZamanlamaMi(
      planned,planned+OtomatikYedeklemeTakvimMotoru.GECIKME_TOLERANSI_MS-1L));
    assertTrue(OtomatikYedeklemeTakvimMotoru.gecikmisZamanlamaMi(
      planned,planned+OtomatikYedeklemeTakvimMotoru.GECIKME_TOLERANSI_MS+1L));
  }

  @Test public void bootSessionIdentityIsAvailableOnLegacyAndModernAndroid() {
    String bootId=OtomatikYedeklemeTakvimMotoru.bootOturumKimliginiGetir(context);
    assertNotNull(bootId);
    assertTrue(bootId.startsWith("boot-count:")||bootId.startsWith("boot-epoch:"));
    assertTrue(bootId.length()>10);
  }

  @Test public void deferredThreeAMRetryIsNotMissedWhenAndroidDeliversItLateInSameBoot() {
    long original=at(2027,5,10,2,3);
    long retry=at(2027,5,10,3,0);
    long now=retry+8L*60L*1000L;
    long bootTime=at(2027,5,9,23,0);
    boolean valid=OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
      retry,retry,original,"boot-A","boot-A",bootTime,now);
    assertTrue(valid);
    assertFalse(OtomatikYedeklemeTakvimMotoru.kacirilanZamanlamaMi(original,now,bootTime,valid));
  }

  @Test public void deferredThreeAMRetrySurvivesRebootBeforeRetryTime() {
    long original=at(2027,5,10,2,3);
    long retry=at(2027,5,10,3,0);
    long bootTime=at(2027,5,10,2,50);
    long now=retry+7L*60L*1000L;
    boolean valid=OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
      retry,retry,original,"boot-before","boot-after",bootTime,now);
    assertTrue(valid);
    assertFalse(OtomatikYedeklemeTakvimMotoru.kacirilanZamanlamaMi(original,now,bootTime,valid));
  }

  @Test public void deferredThreeAMRetryBecomesMissedAfterRebootPastRetryAndGrace() {
    long original=at(2027,5,10,2,3);
    long retry=at(2027,5,10,3,0);
    long bootTime=retry+1L*60L*1000L;
    long now=retry+8L*60L*1000L;
    boolean valid=OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
      retry,retry,original,"boot-before","boot-after",bootTime,now);
    assertFalse(valid);
    assertTrue(OtomatikYedeklemeTakvimMotoru.kacirilanZamanlamaMi(original,now,bootTime,valid));
  }

  @Test public void deferredThreeAMRetryAllowsShortPostRebootDeliveryGrace() {
    long original=at(2027,5,10,2,3);
    long retry=at(2027,5,10,3,0);
    long bootTime=retry+1L*60L*1000L;
    long now=retry+4L*60L*1000L;
    assertTrue(OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
      retry,retry,original,"boot-before","boot-after",bootTime,now));
  }

  @Test public void mismatchedOrNextDayDeferredMarkerCannotHideMissedSchedule() {
    long original=at(2027,5,10,2,3);
    long retry=at(2027,5,10,3,0);
    long now=at(2027,5,11,3,8);
    long bootTime=at(2027,5,9,23,0);
    assertFalse(OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
      retry+60000L,retry,original,"boot-A","boot-A",bootTime,now));
    assertFalse(OtomatikYedeklemeTakvimMotoru.ertelenmisYenidenDenemeGecerliMi(
      retry,retry,original,"boot-A","boot-A",bootTime,now));
    assertTrue(OtomatikYedeklemeTakvimMotoru.kacirilanZamanlamaMi(original,now,bootTime,false));
  }

  @Test public void twoAMThreeMinuteRunDefersOnlyForRecentForegroundUseAndNeverDefersAtThreeAM() {
    Calendar now=Calendar.getInstance();
    now.set(Calendar.HOUR_OF_DAY,2);now.set(Calendar.MINUTE,3);
    assertTrue(OtomatikYedeklemeTakvimMotoru.ertelemeGerekliMi(123,now,true,true));
    assertFalse(OtomatikYedeklemeTakvimMotoru.ertelemeGerekliMi(123,now,true,false));
    assertFalse(OtomatikYedeklemeTakvimMotoru.ertelemeGerekliMi(123,now,false,true));
    now.set(Calendar.HOUR_OF_DAY,3);now.set(Calendar.MINUTE,0);
    assertFalse(OtomatikYedeklemeTakvimMotoru.ertelemeGerekliMi(123,now,true,true));
  }

  @Test public void malformedDatesAreRejectedStrictly() {
    assertEquals(0L,OtomatikYedeklemeTakvimMotoru.tarihiCoz("2027-02-30",false));
    assertEquals(0L,OtomatikYedeklemeTakvimMotoru.tarihiCoz("2027-02-01junk",false));
    assertTrue(OtomatikYedeklemeTakvimMotoru.tarihiCoz("2027-02-28",true)>
      OtomatikYedeklemeTakvimMotoru.tarihiCoz("2027-02-28",false));
  }
}
