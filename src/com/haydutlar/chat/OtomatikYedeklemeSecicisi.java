package com.haydutlar.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 04 saat ve 06 takvim blokları için native Android seçici akışları. */
public final class OtomatikYedeklemeSecicisi {
  public interface SaatDinleyici {
    void secildi(int saat,int dakika);
    void iptalEdildi();
  }
  public interface TakvimDinleyici {
    void secildi(String takvimMetni);
    void iptalEdildi(String mesaj);
  }
  public interface DialogObserver { void acildi(Dialog dialog); }

  private static final String[] TEKRAR={"Günlük","Haftalık","Aylık"};
  private static final String[] HAFTA_GUNLERI={"Pazartesi","Salı","Çarşamba","Perşembe","Cuma","Cumartesi","Pazar"};
  private OtomatikYedeklemeSecicisi() {}

  public static TimePickerDialog saatSec(Activity activity,int initialHour,int initialMinute,
      final SaatDinleyici listener) {
    if(activity==null||listener==null)throw new IllegalArgumentException("Saat seçimi için etkin ekran ve sonuç dinleyicisi gerekli");
    int hour=Math.max(0,Math.min(23,initialHour));
    int minute=Math.max(0,Math.min(59,initialMinute));
    TimePickerDialog dialog=new TimePickerDialog(activity,
      new TimePickerDialog.OnTimeSetListener(){
        @Override public void onTimeSet(android.widget.TimePicker view,int h,int m){listener.secildi(h,m);}
      },hour,minute,true);
    dialog.setTitle("Otomatik yedekleme saati");
    dialog.setOnCancelListener(new DialogInterface.OnCancelListener(){
      @Override public void onCancel(DialogInterface d){listener.iptalEdildi();}
    });
    dialog.show();
    return dialog;
  }

  public static void takvimSec(Activity activity,String savedConfig,final TakvimDinleyici listener) {
    takvimSec(activity,savedConfig,listener,null);
  }

  public static void takvimSec(final Activity activity,String savedConfig,
      final TakvimDinleyici listener,final DialogObserver observer) {
    if(activity==null||listener==null)throw new IllegalArgumentException("Takvim seçimi için etkin ekran ve sonuç dinleyicisi gerekli");
    final JSONObject saved=parseJson(savedConfig);
    AlertDialog.Builder builder=new AlertDialog.Builder(activity);
    builder.setTitle("Yedekleme sıklığını seç")
      .setItems(TEKRAR,new DialogInterface.OnClickListener(){
        @Override public void onClick(DialogInterface dialog,int which){
          final String type=which==1?"haftalik":(which==2?"aylik":"gunluk");
          baslangicTarihiSec(activity,saved,type,listener,observer);
        }
      })
      .setNegativeButton("İptal",new DialogInterface.OnClickListener(){
        @Override public void onClick(DialogInterface dialog,int which){listener.iptalEdildi("Takvim seçimi iptal edildi; önceki ayar değiştirilmedi.");}
      });
    AlertDialog dialog=builder.create();
    dialog.show();
    observe(observer,dialog);
  }

  private static void baslangicTarihiSec(final Activity activity,final JSONObject saved,
      final String type,final TakvimDinleyici listener,final DialogObserver observer) {
    Calendar initial=parseCalendar(saved.optString("baslangicTarihi",""));
    if(initial==null)initial=Calendar.getInstance();
    final Calendar start=(Calendar)initial.clone();
    DatePickerDialog dialog=new DatePickerDialog(activity,
      new DatePickerDialog.OnDateSetListener(){
        @Override public void onDateSet(android.widget.DatePicker view,int year,int month,int day){
          start.set(year,month,day,0,0,0);start.set(Calendar.MILLISECOND,0);
          bitisTarihiTercihi(activity,saved,type,start,listener,observer);
        }
      },start.get(Calendar.YEAR),start.get(Calendar.MONTH),start.get(Calendar.DAY_OF_MONTH));
    dialog.setTitle("Başlangıç tarihini seç");
    dialog.setOnCancelListener(new DialogInterface.OnCancelListener(){
      @Override public void onCancel(DialogInterface d){listener.iptalEdildi("Başlangıç tarihi seçimi iptal edildi.");}
    });
    dialog.show();
    observe(observer,dialog);
  }

  private static void bitisTarihiTercihi(final Activity activity,final JSONObject saved,
      final String type,final Calendar start,final TakvimDinleyici listener,final DialogObserver observer) {
    final String[] options={"Bitiş tarihi belirle","Süresiz devam et"};
    AlertDialog dialog=new AlertDialog.Builder(activity)
      .setTitle("Yedekleme dönemi")
      .setItems(options,new DialogInterface.OnClickListener(){
        @Override public void onClick(DialogInterface d,int which){
          if(which==0)bitisTarihiSec(activity,saved,type,start,listener,observer);
          else tekrarAyrintisiSec(activity,saved,type,start,null,listener,observer);
        }
      })
      .setNegativeButton("İptal",new DialogInterface.OnClickListener(){
        @Override public void onClick(DialogInterface d,int which){listener.iptalEdildi("Bitiş tarihi seçimi iptal edildi.");}
      }).create();
    dialog.show();
    observe(observer,dialog);
  }

  private static void bitisTarihiSec(final Activity activity,final JSONObject saved,
      final String type,final Calendar start,final TakvimDinleyici listener,final DialogObserver observer) {
    Calendar initial=parseCalendar(saved.optString("bitisTarihi",""));
    if(initial==null||initial.before(start)){initial=(Calendar)start.clone();initial.add(Calendar.MONTH,1);}
    final Calendar end=(Calendar)initial.clone();
    DatePickerDialog dialog=new DatePickerDialog(activity,
      new DatePickerDialog.OnDateSetListener(){
        @Override public void onDateSet(android.widget.DatePicker view,int year,int month,int day){
          end.set(year,month,day,0,0,0);end.set(Calendar.MILLISECOND,0);
          tekrarAyrintisiSec(activity,saved,type,start,end,listener,observer);
        }
      },end.get(Calendar.YEAR),end.get(Calendar.MONTH),end.get(Calendar.DAY_OF_MONTH));
    dialog.setTitle("Bitiş tarihini seç");
    dialog.getDatePicker().setMinDate(start.getTimeInMillis());
    dialog.setOnCancelListener(new DialogInterface.OnCancelListener(){
      @Override public void onCancel(DialogInterface d){listener.iptalEdildi("Bitiş tarihi seçimi iptal edildi.");}
    });
    dialog.show();
    observe(observer,dialog);
  }

  private static void tekrarAyrintisiSec(final Activity activity,final JSONObject saved,
      final String type,final Calendar start,final Calendar end,final TakvimDinleyici listener,
      final DialogObserver observer) {
    if("haftalik".equals(type)){
      final boolean[] selected=new boolean[7];
      JSONArray savedDays=saved.optJSONArray("haftaninGunleri");
      if(savedDays!=null&&savedDays.length()>0){
        for(int i=0;i<savedDays.length();i++){
          int iso=savedDays.optInt(i,0);
          if(iso>=1&&iso<=7)selected[iso-1]=true;
        }
      } else {
        int today=OtomatikYedeklemeTakvimMotoru.isoHaftaGunu(start);
        selected[today-1]=true;
      }
      final AlertDialog dialog=new AlertDialog.Builder(activity)
        .setTitle("Yedekleme yapılacak günleri seç")
        .setMultiChoiceItems(HAFTA_GUNLERI,selected,new DialogInterface.OnMultiChoiceClickListener(){
          @Override public void onClick(DialogInterface d,int which,boolean checked){selected[which]=checked;}
        })
        .setPositiveButton("Devam",null)
        .setNegativeButton("İptal",new DialogInterface.OnClickListener(){
          @Override public void onClick(DialogInterface d,int which){listener.iptalEdildi("Haftalık gün seçimi iptal edildi.");}
        }).create();
      dialog.setOnShowListener(new DialogInterface.OnShowListener(){
        @Override public void onShow(DialogInterface d){
          dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){
              boolean any=false;for(boolean b:selected)if(b){any=true;break;}
              if(!any){Toast.makeText(activity,"En az bir haftanın günü seçmelisiniz.",Toast.LENGTH_SHORT).show();return;}
              dialog.dismiss();
              onDetailsSelected(activity,type,start,end,selected,0,listener,observer);
            }
          });
        }
      });
      dialog.show();
      observe(observer,dialog);
    } else if("aylik".equals(type)){
      int selectedDay=saved.optInt("ayinGunu",start.get(Calendar.DAY_OF_MONTH));
      final NumberPicker picker=new NumberPicker(activity);
      picker.setMinValue(1);picker.setMaxValue(31);picker.setValue(Math.max(1,Math.min(31,selectedDay)));
      LinearLayout layout=new LinearLayout(activity);
      layout.setOrientation(LinearLayout.VERTICAL);
      int pad=(int)(activity.getResources().getDisplayMetrics().density*20);
      layout.setPadding(pad,pad,pad,pad);
      TextView label=new TextView(activity);
      label.setText("Ayın hangi gününde yedekleme yapılsın?\nSeçilen gün o ayda yoksa ayın son günü kullanılır.");
      layout.addView(label);
      layout.addView(picker);
      AlertDialog dialog=new AlertDialog.Builder(activity)
        .setTitle("Aylık yedekleme günü")
        .setView(layout)
        .setPositiveButton("Devam",new DialogInterface.OnClickListener(){
          @Override public void onClick(DialogInterface d,int which){
            onDetailsSelected(activity,type,start,end,null,picker.getValue(),listener,observer);
          }
        })
        .setNegativeButton("İptal",new DialogInterface.OnClickListener(){
          @Override public void onClick(DialogInterface d,int which){listener.iptalEdildi("Aylık gün seçimi iptal edildi.");}
        }).create();
      dialog.show();
      observe(observer,dialog);
    } else {
      onDetailsSelected(activity,type,start,end,null,0,listener,observer);
    }
  }

  private static void onDetailsSelected(final Activity activity,final String type,
      final Calendar start,final Calendar end,final boolean[] weekdays,final int monthDay,
      final TakvimDinleyici listener,final DialogObserver observer) {
    try{
      JSONObject json=new JSONObject();
      json.put("tur",type);
      json.put("baslangicTarihi",isoDate(start));
      json.put("bitisTarihi",end==null?"":isoDate(end));
      if("haftalik".equals(type)){
        JSONArray days=new JSONArray();
        for(int i=0;i<7;i++)if(weekdays!=null&&weekdays[i])days.put(i+1);
        json.put("haftaninGunleri",days);
      }
      if("aylik".equals(type))json.put("ayinGunu",Math.max(1,Math.min(31,monthDay)));
      String summary=summary(type,start,end,weekdays,monthDay);
      AlertDialog confirm=new AlertDialog.Builder(activity)
        .setTitle("Takvimi onayla")
        .setMessage(summary)
        .setPositiveButton("Kaydet",new DialogInterface.OnClickListener(){
          @Override public void onClick(DialogInterface d,int which){listener.secildi(json.toString());}
        })
        .setNegativeButton("Vazgeç",new DialogInterface.OnClickListener(){
          @Override public void onClick(DialogInterface d,int which){listener.iptalEdildi("Takvim onayı iptal edildi; önceki ayar korundu.");}
        }).create();
      confirm.show();
      observe(observer,confirm);
    }catch(Exception e){
      listener.iptalEdildi("Takvim tanımı oluşturulamadı: "+(e.getMessage()==null?"hata":e.getMessage()));
    }
  }

  private static String summary(String type,Calendar start,Calendar end,boolean[] weekdays,int monthDay){
    StringBuilder out=new StringBuilder();
    out.append("Tekrar: ").append("haftalik".equals(type)?"Haftalık":("aylik".equals(type)?"Aylık":"Günlük"));
    out.append("\nBaşlangıç: ").append(displayDate(start));
    out.append("\nBitiş: ").append(end==null?"Süresiz":displayDate(end));
    if("haftalik".equals(type)){
      out.append("\nGünler: ");
      boolean first=true;
      for(int i=0;i<7;i++)if(weekdays!=null&&weekdays[i]){
        if(!first)out.append(", ");out.append(HAFTA_GUNLERI[i]);first=false;
      }
    }
    if("aylik".equals(type))
      out.append("\nAyın günü: ").append(monthDay).append(" (o gün yoksa ayın son günü)");
    out.append("\nSaat: 04 numaralı saat ayarından alınır.");
    return out.toString();
  }

  private static void observe(DialogObserver observer,Dialog dialog){
    if(observer!=null&&dialog!=null)observer.acildi(dialog);
  }

  private static JSONObject parseJson(String text){
    try{return new JSONObject(text==null?"{}":text);}catch(Exception e){return new JSONObject();}
  }

  private static Calendar parseCalendar(String value){
    if(value==null||value.trim().length()==0)return null;
    try{
      SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setLenient(false);
      ParsePosition pos=new ParsePosition(0);Date d=f.parse(value.trim(),pos);
      if(d==null||pos.getIndex()!=value.trim().length())return null;
      Calendar c=Calendar.getInstance();c.setTime(d);
      c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
      return c;
    }catch(Exception e){return null;}
  }

  private static String isoDate(Calendar value){
    return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(value.getTime());
  }

  private static String displayDate(Calendar value){
    return new SimpleDateFormat("dd.MM.yyyy",new Locale("tr","TR")).format(value.getTime());
  }
}
