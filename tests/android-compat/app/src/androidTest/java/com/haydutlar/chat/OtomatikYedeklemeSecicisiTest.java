package com.haydutlar.chat;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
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

  private void chooseRow(AlertDialog dialog,int index) {
    dialog.getListView().performItemClick(dialog.getListView().getChildAt(index),index,
      dialog.getListView().getAdapter().getItemId(index));
  }

  private void accept(Dialog dialog) {
    assertTrue(dialog instanceof AlertDialog);
    ((AlertDialog)dialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick();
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
    assertNotNull(dialog.get());
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){dialog.get().updateTime(15,45);dialog.get().getButton(DialogInterface.BUTTON_POSITIVE).performClick();}
    });
    assertEquals("15:45",selected.get());
    assertFalse(cancelled.get());
  }

  @Test public void dailyWizardAutomaticallyOpensStartAndEndDatePickers() throws Exception {
    final AtomicReference<Dialog> active=new AtomicReference<Dialog>();
    final AtomicReference<String> result=new AtomicReference<String>();
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        OtomatikYedeklemeSecicisi.takvimSec(activity,"{}",new OtomatikYedeklemeSecicisi.TakvimDinleyici(){
          @Override public void secildi(String json){result.set(json);}
          @Override public void iptalEdildi(String message){result.set("CANCEL:"+message);}
        },new OtomatikYedeklemeSecicisi.DialogObserver(){@Override public void acildi(Dialog d){active.set(d);}});
        chooseRow((AlertDialog)active.get(),0);
        assertTrue(active.get() instanceof DatePickerDialog);
        DatePickerDialog start=(DatePickerDialog)active.get();
        start.getDatePicker().updateDate(2027,0,3);
        start.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        assertTrue(active.get() instanceof AlertDialog);
        chooseRow((AlertDialog)active.get(),1); // Süresiz devam et
        assertTrue(active.get() instanceof AlertDialog); // confirm
        accept(active.get());
      }
    });
    assertNotNull(result.get());
    JSONObject json=new JSONObject(result.get());
    assertEquals("gunluk",json.getString("tur"));
    assertEquals("2027-01-03",json.getString("baslangicTarihi"));
    assertEquals("",json.getString("bitisTarihi"));
  }

  @Test public void weeklyWizardReturnsIsoDaysAndDateRange() throws Exception {
    final AtomicReference<Dialog> active=new AtomicReference<Dialog>();
    final AtomicReference<String> result=new AtomicReference<String>();
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        OtomatikYedeklemeSecicisi.takvimSec(activity,"{}",new OtomatikYedeklemeSecicisi.TakvimDinleyici(){
          @Override public void secildi(String json){result.set(json);}
          @Override public void iptalEdildi(String message){result.set("CANCEL:"+message);}
        },new OtomatikYedeklemeSecicisi.DialogObserver(){@Override public void acildi(Dialog d){active.set(d);}});
        chooseRow((AlertDialog)active.get(),1); // Haftalık
        DatePickerDialog start=(DatePickerDialog)active.get();start.getDatePicker().updateDate(2027,0,1);
        start.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        chooseRow((AlertDialog)active.get(),0); // Bitiş tarihi belirle
        DatePickerDialog end=(DatePickerDialog)active.get();end.getDatePicker().updateDate(2027,0,31);
        end.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        AlertDialog days=(AlertDialog)active.get();
        days.getListView().performItemClick(days.getListView().getChildAt(0),0,days.getListView().getAdapter().getItemId(0));
        days.getListView().performItemClick(days.getListView().getChildAt(4),4,days.getListView().getAdapter().getItemId(4));
        accept(days);
        accept(active.get()); // confirmation
      }
    });
    JSONObject json=new JSONObject(result.get());
    assertEquals("haftalik",json.getString("tur"));
    assertEquals("2027-01-01",json.getString("baslangicTarihi"));
    assertEquals("2027-01-31",json.getString("bitisTarihi"));
    JSONArray days=json.getJSONArray("haftaninGunleri");
    assertEquals(2,days.length());
    assertEquals(1,days.getInt(0));
    assertEquals(5,days.getInt(1));
  }

  @Test public void monthlyWizardOffersDay31AndEndOfMonthPolicy() throws Exception {
    final AtomicReference<Dialog> active=new AtomicReference<Dialog>();
    final AtomicReference<String> result=new AtomicReference<String>();
    instrumentation.runOnMainSync(new Runnable(){
      @Override public void run(){
        OtomatikYedeklemeSecicisi.takvimSec(activity,"{}",new OtomatikYedeklemeSecicisi.TakvimDinleyici(){
          @Override public void secildi(String json){result.set(json);}
          @Override public void iptalEdildi(String message){result.set("CANCEL:"+message);}
        },new OtomatikYedeklemeSecicisi.DialogObserver(){@Override public void acildi(Dialog d){active.set(d);}});
        chooseRow((AlertDialog)active.get(),2); // Aylık
        DatePickerDialog start=(DatePickerDialog)active.get();start.getDatePicker().updateDate(2027,0,1);
        start.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        chooseRow((AlertDialog)active.get(),1); // Süresiz
        AlertDialog day=(AlertDialog)active.get();
        android.widget.NumberPicker picker=findNumberPicker(day.getWindow().getDecorView());
        assertNotNull(picker);picker.setValue(31);
        accept(day);
        accept(active.get()); // confirmation
      }
    });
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
