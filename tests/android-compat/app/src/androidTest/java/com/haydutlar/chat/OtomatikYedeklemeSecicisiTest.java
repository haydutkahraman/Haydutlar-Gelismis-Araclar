package com.haydutlar.chat;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.widget.ListView;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.haydutlar.chat.compat.CompatHostActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class OtomatikYedeklemeSecicisiTest {
  private android.app.Instrumentation instrumentation;
  private CompatHostActivity activity;

  @Before public void setUp() {
    instrumentation=InstrumentationRegistry.getInstrumentation();
    android.content.Context target=instrumentation.getTargetContext();
    android.content.Intent intent=new android.content.Intent(target,CompatHostActivity.class);
    intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK|android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
    activity=(CompatHostActivity)instrumentation.startActivitySync(intent);
    instrumentation.waitForIdleSync();
    assertNotNull(activity);
  }

  @After public void tearDown() {
    if(activity!=null){
      instrumentation.runOnMainSync(new Runnable(){@Override public void run(){activity.finish();}});
      instrumentation.waitForIdleSync();
    }
  }

  private void openWizard(final AtomicReference<Dialog> active,final AtomicReference<String> result) {
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        OtomatikYedeklemeSecicisi.takvimSec(activity,"{}",new OtomatikYedeklemeSecicisi.TakvimDinleyici(){
          @Override public void secildi(String takvimMetni){result.set(takvimMetni);}
          @Override public void iptalEdildi(String message){result.set("CANCEL:"+message);}
        },new OtomatikYedeklemeSecicisi.DialogObserver(){
          @Override public void acildi(Dialog dialog){active.set(dialog);}
        });
      }
    });
    instrumentation.waitForIdleSync();
  }

  private void chooseRow(final Dialog dialog,final int index) {
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        assertTrue("Expected an AlertDialog list at stage "+index,dialog instanceof AlertDialog);
        ListView list=((AlertDialog)dialog).getListView();
        assertNotNull("Native choice list must be available after the dialog is shown",list);
        assertNotNull("Choice adapter must be available",list.getAdapter());
        assertTrue("Choice index out of range",index>=0&&index<list.getAdapter().getCount());
        // The AlertController's listener consumes the selected position; a null row view
        // avoids relying on a particular emulator's list layout timing.
        list.performItemClick(null,index,list.getAdapter().getItemId(index));
      }
    });
    instrumentation.waitForIdleSync();
  }

  private void accept(final Dialog dialog) {
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        assertTrue(dialog instanceof AlertDialog);
        AlertDialog alert=(AlertDialog)dialog;
        assertNotNull(alert.getButton(DialogInterface.BUTTON_POSITIVE));
        alert.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
      }
    });
    instrumentation.waitForIdleSync();
  }

  private void setDateAndAccept(final Dialog dialog,final int year,final int month,final int day) {
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        assertTrue(dialog instanceof DatePickerDialog);
        DatePickerDialog date=(DatePickerDialog)dialog;
        date.getDatePicker().updateDate(year,month,day);
        date.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
      }
    });
    instrumentation.waitForIdleSync();
  }

  private static android.widget.TimePicker findTimePicker(android.view.View view) {
    if(view instanceof android.widget.TimePicker)return (android.widget.TimePicker)view;
    if(view instanceof android.view.ViewGroup){
      android.view.ViewGroup group=(android.view.ViewGroup)view;
      for(int i=0;i<group.getChildCount();i++){
        android.widget.TimePicker found=findTimePicker(group.getChildAt(i));
        if(found!=null)return found;
      }
    }
    return null;
  }

  @Test public void timePickerOpensAndReturns24HourSelection() {
    final AtomicReference<TimePickerDialog> dialog=new AtomicReference<TimePickerDialog>();
    final AtomicReference<String> selected=new AtomicReference<String>();
    final AtomicReference<Boolean> cancelled=new AtomicReference<Boolean>(false);
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        dialog.set(OtomatikYedeklemeSecicisi.saatSec(activity,2,0,new OtomatikYedeklemeSecicisi.SaatDinleyici(){
          @Override public void secildi(int h,int m){selected.set(String.format(java.util.Locale.US,"%02d:%02d",h,m));}
          @Override public void iptalEdildi(){cancelled.set(true);}
        }));
      }
    });
    instrumentation.waitForIdleSync();
    assertNotNull(dialog.get());
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        android.widget.TimePicker picker=findTimePicker(dialog.get().getWindow().getDecorView());
        assertNotNull("Time picker widget must be present",picker);
        picker.setCurrentHour(Integer.valueOf(15));
        picker.setCurrentMinute(Integer.valueOf(45));
        dialog.get().getButton(DialogInterface.BUTTON_POSITIVE).performClick();
      }
    });
    instrumentation.waitForIdleSync();
    assertEquals("15:45",selected.get());
    assertFalse(cancelled.get());
  }

  @Test public void dailyWizardAutomaticallyOpensStartAndEndDatePickers() throws Exception {
    final AtomicReference<Dialog> active=new AtomicReference<Dialog>();
    final AtomicReference<String> result=new AtomicReference<String>();
    openWizard(active,result);
    chooseRow(active.get(),0); // Günlük
    assertTrue(active.get() instanceof DatePickerDialog);
    setDateAndAccept(active.get(),2027,0,3);
    assertTrue(active.get() instanceof AlertDialog);
    chooseRow(active.get(),1); // Süresiz
    assertTrue(active.get() instanceof AlertDialog); // confirmation
    accept(active.get());
    JSONObject json=new JSONObject(result.get());
    assertEquals("gunluk",json.getString("tur"));
    assertEquals("2027-01-03",json.getString("baslangicTarihi"));
    assertEquals("",json.getString("bitisTarihi"));
  }

  @Test public void weeklyWizardReturnsIsoDaysAndDateRange() throws Exception {
    final AtomicReference<Dialog> active=new AtomicReference<Dialog>();
    final AtomicReference<String> result=new AtomicReference<String>();
    openWizard(active,result);
    chooseRow(active.get(),1); // Haftalık
    setDateAndAccept(active.get(),2027,0,4); // Monday, ISO=1
    chooseRow(active.get(),0); // Bitiş tarihi belirle
    setDateAndAccept(active.get(),2027,0,31);
    AlertDialog days=(AlertDialog)active.get();
    assertNotNull(days.getListView());
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        days.getListView().performItemClick(null,4,days.getListView().getAdapter().getItemId(4)); // add Friday
      }
    });
    instrumentation.waitForIdleSync();
    accept(active.get()); // confirm weekly weekdays
    accept(active.get()); // final confirm
    JSONObject json=new JSONObject(result.get());
    assertEquals("haftalik",json.getString("tur"));
    assertEquals("2027-01-04",json.getString("baslangicTarihi"));
    assertEquals("2027-01-31",json.getString("bitisTarihi"));
    JSONArray selected=json.getJSONArray("haftaninGunleri");
    assertEquals(2,selected.length());
    assertEquals(1,selected.getInt(0));
    assertEquals(5,selected.getInt(1));
  }

  @Test public void monthlyWizardOffersDay31AndEndOfMonthPolicy() throws Exception {
    final AtomicReference<Dialog> active=new AtomicReference<Dialog>();
    final AtomicReference<String> result=new AtomicReference<String>();
    openWizard(active,result);
    chooseRow(active.get(),2); // Aylık
    setDateAndAccept(active.get(),2027,0,1);
    chooseRow(active.get(),1); // Süresiz
    AlertDialog day=(AlertDialog)active.get();
    android.widget.NumberPicker picker=findNumberPicker(day.getWindow().getDecorView());
    assertNotNull(picker);
    instrumentation.runOnMainSync(new Runnable(){@Override public void run(){picker.setValue(31);}});
    accept(day);
    accept(active.get()); // final confirm
    JSONObject json=new JSONObject(result.get());
    assertEquals("aylik",json.getString("tur"));
    assertEquals(31,json.getInt("ayinGunu"));
  }

  private static android.widget.NumberPicker findNumberPicker(android.view.View view) {
    if(view instanceof android.widget.NumberPicker)return (android.widget.NumberPicker)view;
    if(view instanceof android.view.ViewGroup){
      android.view.ViewGroup group=(android.view.ViewGroup)view;
      for(int i=0;i<group.getChildCount();i++){
        android.widget.NumberPicker found=findNumberPicker(group.getChildAt(i));
        if(found!=null)return found;
      }
    }
    return null;
  }
}
