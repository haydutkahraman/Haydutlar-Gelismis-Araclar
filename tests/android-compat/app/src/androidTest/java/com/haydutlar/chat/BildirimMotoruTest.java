package com.haydutlar.chat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.service.notification.StatusBarNotification;
import android.app.RemoteInput;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.lang.reflect.Method;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class BildirimMotoruTest {
  private Context target;
  private NotificationManager notifications;
  private BildirimMotoru motor;
  private final AtomicInteger sent=new AtomicInteger();
  private final AtomicInteger failed=new AtomicInteger();
  private final AtomicInteger dismissed=new AtomicInteger();
  private final AtomicInteger actionResults=new AtomicInteger();
  private volatile String lastError="";
  private volatile String lastAction="";
  private volatile String lastReply="";
  private volatile boolean lastReplyQuick;
  private volatile boolean lastActionSuccess;

  @Before public void setUp() throws Exception {
    target=InstrumentationRegistry.getInstrumentation().getTargetContext();
    if(Build.VERSION.SDK_INT>=33){
      ParcelFileDescriptor p=InstrumentationRegistry.getInstrumentation().getUiAutomation()
        .executeShellCommand("pm grant "+target.getPackageName()+" android.permission.POST_NOTIFICATIONS");
      if(p!=null)p.close();
    }
    notifications=(NotificationManager)target.getSystemService(Context.NOTIFICATION_SERVICE);
    assertNotNull(notifications);
    notifications.cancelAll();
    target.deleteDatabase("haydutlar_bildirim_v2.db");
    clearPrefs("haydutlar_bildirim_v2_ayarlar");
    clearPrefs("haydutlar_bildirim_v2_sablonlar");
    clearPrefs("haydutlar_bildirim_v2_susturmalar");
    clearPrefs("haydutlar_bildirim_v2_durum");
    clearPrefs("haydutlar_bildirim_v2_bekleyen");
    clearPrefs("haydutlar_bildirim_v2_backup");
    clearPrefs("haydutlar_bildirim_v2_sohbetler");
    clearPrefs("haydutlar_bildirim_v2_sohbet_bildirim_kimlikleri");
    clearPrefs("haydutlar_bildirim_v2_ozel_profil_kimlikleri");
    clearPrefs("haydutlar_bildirim_v2_grup_profil_kimlikleri");
    clearPrefs("haydutlar_bildirim_v2_hizli_yanitlar");
    if(Build.VERSION.SDK_INT>=26){
      for(NotificationChannel c:notifications.getNotificationChannels())
        if(c.getId().startsWith("hcn_"))notifications.deleteNotificationChannel(c.getId());
    }
    motor=new BildirimMotoru(target,new BildirimMotoru.Dinleyici(){
      public void gonderildi(String id){sent.incrementAndGet();}
      public void gonderilemedi(String id,String code,String description){failed.incrementAndGet();lastError=code;}
      public void tiklandi(String id){lastAction=id;}
      public void cevapAlindi(String id,String reply,boolean quick){lastReply=reply;lastReplyQuick=quick;}
      public void eylemSecildi(String id,String action){lastAction=action;}
      public void onemDurumuDegisti(String id,boolean important){lastAction=important?"Onemli":"Normal";}
      public void sessizeAlindi(String id,String account,String chat){lastAction=account+"/"+chat;}
      public void kapatildi(String id){dismissed.incrementAndGet();}
      public void islemSonucu(String id,String action,boolean success){actionResults.incrementAndGet();lastAction=action;lastActionSuccess=success;}
    });
    motor.etkinlestir();
  }

  @After public void tearDown(){
    if(notifications!=null)notifications.cancelAll();
    if(target!=null){
      target.deleteDatabase("haydutlar_bildirim_v2.db");
      clearPrefs("haydutlar_bildirim_v2_ayarlar");
      clearPrefs("haydutlar_bildirim_v2_sablonlar");
      clearPrefs("haydutlar_bildirim_v2_susturmalar");
      clearPrefs("haydutlar_bildirim_v2_durum");
      clearPrefs("haydutlar_bildirim_v2_bekleyen");
    }
  }

  private void clearPrefs(String name){target.getSharedPreferences(name,Context.MODE_PRIVATE).edit().clear().commit();}
  private Object callPrivate(String name,Class<?>[] types,Object... args)throws Exception{
    Method m=BildirimMotoru.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(motor,args);
  }
  private JSONObject chatPacket(String account,String chat)throws Exception{
    JSONObject p=new JSONObject();p.put("HesapID",account);p.put("SohbetID",chat);p.put("SohbetTuru","ozel");p.put("SusturmaDakikasi",0);return p;
  }
  private String newId(){String id=motor.yeniKimlik();assertTrue(id.matches("HCN-[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"));return id;}
  private boolean bildirimKaydiVarMi(String id){
    java.io.File file=target.getDatabasePath("haydutlar_bildirim_v2.db");
    if(!file.exists())return false;
    SQLiteDatabase database=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY);
    Cursor cursor=null;
    try{cursor=database.rawQuery("SELECT 1 FROM bildirimler WHERE id=?",new String[]{id});return cursor.moveToFirst();}
    finally{if(cursor!=null)cursor.close();database.close();}
  }

  @Test public void generatedIdsAreUuidV4AndReservedLocally()throws Exception{
    String id=newId();
    assertFalse(motor.gecmisGetir().contains(id));
    assertTrue(target.getDatabasePath("haydutlar_bildirim_v2.db").exists());
  }

  @Test public void priorityScaleMapsOneToNineAndAndroidChannels()throws Exception{
    assertEquals(Notification.PRIORITY_MIN,((Integer)callPrivate("builderPriority",new Class[]{int.class},1)).intValue());
    assertEquals(Notification.PRIORITY_LOW,((Integer)callPrivate("builderPriority",new Class[]{int.class},3)).intValue());
    assertEquals(Notification.PRIORITY_DEFAULT,((Integer)callPrivate("builderPriority",new Class[]{int.class},5)).intValue());
    assertEquals(Notification.PRIORITY_HIGH,((Integer)callPrivate("builderPriority",new Class[]{int.class},7)).intValue());
    assertEquals(Notification.PRIORITY_MAX,((Integer)callPrivate("builderPriority",new Class[]{int.class},9)).intValue());
    assertFalse(motor.goster(newId(),"Geçersiz","Öncelik",0,"","","",new JSONObject()));
    assertFalse(motor.goster(newId(),"Geçersiz","Öncelik",10,"","","",new JSONObject()));
    if(Build.VERSION.SDK_INT>=26){
      assertEquals(NotificationManager.IMPORTANCE_MIN,((Integer)callPrivate("importance",new Class[]{int.class},1)).intValue());
      assertEquals(NotificationManager.IMPORTANCE_MAX,((Integer)callPrivate("importance",new Class[]{int.class},9)).intValue());
      assertNotNull(notifications.getNotificationChannel("hcn_p1_s1_v1"));
      assertNotNull(notifications.getNotificationChannel("hcn_p9_s1_v1"));
    }
  }

  @Test public void dateAndTimeAreSeparateStrictLocalInputsWithDeviceFallback()throws Exception{
    long valid=((Long)callPrivate("tarihSaatCoz",new Class[]{String.class,String.class},"15-01-2027","12:34:56")).longValue();
    Calendar c=Calendar.getInstance();c.setTimeInMillis(valid);
    assertEquals(2027,c.get(Calendar.YEAR));assertEquals(Calendar.JANUARY,c.get(Calendar.MONTH));
    assertEquals(15,c.get(Calendar.DAY_OF_MONTH));assertEquals(12,c.get(Calendar.HOUR_OF_DAY));
    assertEquals(34,c.get(Calendar.MINUTE));assertEquals(56,c.get(Calendar.SECOND));

    long now=System.currentTimeMillis();
    long invalid=((Long)callPrivate("tarihSaatCoz",new Class[]{String.class,String.class},"30-02-2027","99:99")).longValue();
    assertTrue(Math.abs(invalid-now)<3000L);

    Calendar before=Calendar.getInstance();
    long partial=((Long)callPrivate("tarihSaatCoz",new Class[]{String.class,String.class},"15-01-2027","gecersiz")).longValue();
    Calendar p=Calendar.getInstance();p.setTimeInMillis(partial);
    assertEquals(2027,p.get(Calendar.YEAR));assertEquals(Calendar.JANUARY,p.get(Calendar.MONTH));
    assertEquals(15,p.get(Calendar.DAY_OF_MONTH));
    assertEquals(before.get(Calendar.HOUR_OF_DAY),p.get(Calendar.HOUR_OF_DAY));
    assertEquals(before.get(Calendar.MINUTE),p.get(Calendar.MINUTE));

    Calendar current=Calendar.getInstance();
    long timeOnly=((Long)callPrivate("tarihSaatCoz",new Class[]{String.class,String.class},"bozuk","10:20")).longValue();
    Calendar t=Calendar.getInstance();t.setTimeInMillis(timeOnly);
    assertEquals(current.get(Calendar.YEAR),t.get(Calendar.YEAR));
    assertEquals(current.get(Calendar.DAY_OF_YEAR),t.get(Calendar.DAY_OF_YEAR));
    assertEquals(10,t.get(Calendar.HOUR_OF_DAY));assertEquals(20,t.get(Calendar.MINUTE));
  }

  @Test public void automaticPacketFieldsAreReturnedAsOrderedPlainText()throws Exception{
    String id=newId();
    assertTrue(motor.goster(id,"Baslik","Mesaj metni",6,"02-01-2027","23:14:15","OzelMesaj","account-7","chat-9","Ayse"));
    String output=motor.veriyiMetinOlarakGetir(id);
    String[] fields={"Bildirim Kimliği: "+id,"Hesap ID: account-7","Sohbet ID: chat-9","Kişi Adı: Ayse","Başlık: Baslik","Mesaj: Mesaj metni","Öncelik: 6","Tarih: 02-01-2027","Saat: 23:14:15","Şablon Adı: OzelMesaj"};
    int previous=-1;
    for(String field:fields){int at=output.indexOf(field);assertTrue("Missing or out-of-order field: "+field,at>previous);previous=at;}
    assertFalse(output.trim().startsWith("{"));
  }

  @Test public void historyStoresDateAndTimeInsteadOfPublicUnixTimestamp()throws Exception{
    String id=newId();JSONObject packet=chatPacket("account-a","chat-a");
    assertTrue(motor.goster(id,"Başlık","İçerik",5,"01-01-2027","22:45:30","",packet));
    JSONArray history=new JSONArray(motor.gecmisGetir());
    assertEquals(1,history.length());
    JSONObject row=history.getJSONObject(0);
    assertEquals("01-01-2027",row.getString("Tarih"));
    assertEquals("22:45:30",row.getString("Saat"));
    assertFalse(row.has("Zaman"));
    assertFalse(row.has("Olusturma"));
    assertFalse(row.has("Kapatma"));
  }

  @Test public void sameChatNotificationsMergeButDifferentChatsStaySeparate()throws Exception{
    JSONObject first=chatPacket("account-a","chat-a");first.put("KisiAdi","Ece");
    JSONObject latest=chatPacket("account-a","chat-a");latest.put("KisiAdi","Deniz");
    JSONObject second=chatPacket("account-a","chat-b");
    String stable=motor.sohbetBildirimKimliginiGetir("account-a","chat-a",false);
    assertTrue(motor.goster(stable,"A","ilk",5,"","","",first));
    assertTrue(motor.goster(stable,"A","ikinci",5,"","","",latest));
    assertEquals(1,new JSONArray(motor.aktifGetir()).length());
    assertEquals(1,new JSONArray(motor.gecmisGetir()).length());
    String tag=(String)callPrivate("bildirimEtiketi",new Class[]{String.class,JSONObject.class},stable,latest);
    CharSequence[] lines=null;
    for(StatusBarNotification n:notifications.getActiveNotifications())if(tag.equals(n.getTag()))lines=n.getNotification().extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
    assertNotNull(lines);assertEquals(2,lines.length);
    assertTrue(lines[0].toString().contains("Ece"));assertTrue(lines[1].toString().contains("Deniz"));
    String other=motor.sohbetBildirimKimliginiGetir("account-a","chat-b",false);
    assertTrue(motor.goster(other,"B","başka sohbet",5,"","","",second));
    assertEquals(2,new JSONArray(motor.aktifGetir()).length());
  }

  @Test public void privateProfileIdentityUsesAllFourFieldsAndPersistsAcrossMotorInstances(){
    String first=motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","Aslan","Mehmet");
    assertTrue(first.matches("HCN-[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}"));
    assertFalse("Profil kimligi bildirim gecmisine sahte kayit eklememeli",bildirimKaydiVarMi(first));
    assertEquals(first,motor.ozelSohbetBildirimProfilKimligiOlustur(" account-a ","chat-1","Aslan","Mehmet"));
    assertNotEquals(first,motor.ozelSohbetBildirimProfilKimligiOlustur("account-b","chat-1","Aslan","Mehmet"));
    assertNotEquals(first,motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-2","Aslan","Mehmet"));
    assertNotEquals(first,motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","Kaplan","Mehmet"));
    assertNotEquals(first,motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","Aslan","Ahmet"));
    assertNotEquals(first,motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","aslan","Mehmet"));
    BildirimMotoru reopened=new BildirimMotoru(target,null);
    assertEquals(first,reopened.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","Aslan","Mehmet"));
    assertEquals("",motor.ozelSohbetBildirimProfilKimligiOlustur("","chat-1","Aslan","Mehmet"));
    assertEquals("",motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","","Mehmet"));
    assertEquals("",motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","chat-1","Aslan"," "));
  }

  @Test public void groupProfileIdentityUsesAllFourFieldsAndIsIndependentFromPrivatePool(){
    String first=motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-1","Haydutlar","Mehmet");
    assertTrue(first.startsWith("HCN-"));
    assertNull("Grup profil kimligi bildirim gecmisine sahte kayit eklememeli",bildirimKaydiVarMi(first));
    assertEquals(first,motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-1","Haydutlar","Mehmet"));
    assertNotEquals(first,motor.grupSohbetBildirimProfilKimligiOlustur("account-b","group-1","Haydutlar","Mehmet"));
    assertNotEquals(first,motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-2","Haydutlar","Mehmet"));
    assertNotEquals(first,motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-1","Yeni Haydutlar","Mehmet"));
    assertNotEquals(first,motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-1","Haydutlar","Ahmet"));
    String privateId=motor.ozelSohbetBildirimProfilKimligiOlustur("account-a","group-1","Haydutlar","Mehmet");
    assertNotEquals(first,privateId);
    assertEquals(first,motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-1","Haydutlar","Mehmet"));
    assertEquals("",motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-1"," ","Mehmet"));
  }

  @Test public void simultaneousProfileIdentityCallsReturnOneStableId()throws Exception{
    final int count=12;
    final String[] ids=new String[count];
    final java.util.concurrent.CountDownLatch ready=new java.util.concurrent.CountDownLatch(count);
    final java.util.concurrent.CountDownLatch start=new java.util.concurrent.CountDownLatch(1);
    Thread[] threads=new Thread[count];
    for(int i=0;i<count;i++){
      final int index=i;
      threads[i]=new Thread(new Runnable(){public void run(){
        ready.countDown();
        try{start.await();ids[index]=motor.grupSohbetBildirimProfilKimligiOlustur("account-a","group-race","Race Group","Sender");}
        catch(InterruptedException e){Thread.currentThread().interrupt();}
      }});
      threads[i].start();
    }
    ready.await();start.countDown();
    for(Thread thread:threads)thread.join();
    for(String id:ids)assertEquals(ids[0],id);
    assertTrue(ids[0].startsWith("HCN-"));
  }

  @Test public void detailedGroupIdentityReusesOnlyWhenEveryFieldIncludingAccountMatches(){
    String first=motor.benzersizGrupBildirimKimligiOlustur("account-a","Haydutlar","group-1","profile-1","content://group/image-1");
    assertTrue(first.startsWith("HCN-"));
    assertEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Haydutlar","group-1","profile-1","content://group/image-1"));
    assertNotEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-b","Haydutlar","group-1","profile-1","content://group/image-1"));
    assertNotEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Haydutlar Yeni","group-1","profile-1","content://group/image-1"));
    assertNotEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Haydutlar","group-2","profile-1","content://group/image-1"));
    assertNotEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Haydutlar","group-1","profile-2","content://group/image-1"));
    assertNotEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Haydutlar","group-1","profile-1","content://group/image-2"));
  }

  @Test public void detailedGroupIdentityAllowsEmptyOptionalProfileAndImage(){
    String first=motor.benzersizGrupBildirimKimligiOlustur("account-a","Metin Grubu","group-empty","","");
    assertTrue(first.startsWith("HCN-"));
    assertEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Metin Grubu","group-empty","",""));
    assertNotEquals(first,motor.benzersizGrupBildirimKimligiOlustur("account-a","Metin Grubu","group-empty","profile-added",""));
  }

  @Test public void notificationUpdateReusesIdAndHistoryClearDoesNotCancelActiveNotification()throws Exception{
    String id=newId();JSONObject packet=chatPacket("account-a","chat-a");
    assertTrue(motor.goster(id,"İlk","İçerik",9,"2027-01-01","10:00:00","",packet));
    assertFalse(motor.goster(id,"Tekrar","Aynı kimlik",9,"2027-01-01","10:01:00","",packet));
    assertTrue(motor.guncelle(id,"Güncel","Yeni içerik",9,packet));
    assertEquals(1,motor.aktifSayisi());
    motor.gecmisTemizle();
    assertEquals(1,new JSONArray(motor.gecmisGetir()).length());
    assertEquals(1,new JSONArray(motor.aktifGetir()).length());
    assertTrue(sent.get()>=2);
  }

  @Test public void plainTextMessageIsSuppressedButMediaMessageIsAllowed()throws Exception{
    JSONObject plain=new JSONObject();plain.put("MesajTuru","metin");
    assertFalse(motor.goster(newId(),"Metin","Bu bildirim gösterilmemeli",5,"","","",plain));
    JSONObject image=new JSONObject();image.put("MesajTuru","metin");image.put("MedyaTuru","resim");
    assertTrue(motor.goster(newId(),"Resim","Medya bildirimi",5,"","","",image));
  }

  @Test public void customTemplatesAreCaseInsensitiveAndMissingVariablesBecomeEmpty()throws Exception{
    motor.sablonKaydet("Özel","{KisiAdi}","{Mesaj} {DosyaAdi}");
    JSONObject p=new JSONObject();p.put("KisiAdi","Ece");p.put("Mesaj","Merhaba");
    String[] result=(String[])callPrivate("sablonuUygula",new Class[]{String.class,String.class,String.class,JSONObject.class},"Ham başlık","Ham içerik","öZel",p);
    assertEquals("Ece",result[0]);assertEquals("Merhaba ",result[1]);
    motor.sablonKaydet("özel","Güncel","{Mesaj}");
    String[] updated=(String[])callPrivate("sablonuUygula",new Class[]{String.class,String.class,String.class,JSONObject.class},"Ham","Ham","ÖZEL",p);
    assertEquals("Güncel",updated[0]);
    motor.sablonSil("ÖZEL");
    String[] fallback=(String[])callPrivate("sablonuUygula",new Class[]{String.class,String.class,String.class,JSONObject.class},"Ham","Ham içerik","ÖZEL",p);
    assertEquals("Ham",fallback[0]);assertEquals("Ham içerik",fallback[1]);
  }

  @Test public void personAndGroupMuteAreIndependentAndExpireUsingWallClock()throws Exception{
    motor.sustur("account-a","kisi","person-1",0);
    motor.sustur("account-a","grup","group-1",0);
    assertTrue((Boolean)callPrivate("susturulmusMu",new Class[]{String.class,String.class,String.class},"account-a","kisi","person-1"));
    assertTrue((Boolean)callPrivate("susturulmusMu",new Class[]{String.class,String.class,String.class},"account-a","grup","group-1"));
    motor.susturmayiKaldir("account-a","Kisi","person-1");
    assertFalse((Boolean)callPrivate("susturulmusMu",new Class[]{String.class,String.class,String.class},"account-a","kisi","person-1"));
    assertTrue((Boolean)callPrivate("susturulmusMu",new Class[]{String.class,String.class,String.class},"account-a","grup","group-1"));

    JSONObject previous=new JSONObject();previous.put("until",0);previous.put("previous","");
    JSONObject expired=new JSONObject();expired.put("until",System.currentTimeMillis()-1000);expired.put("previous",previous.toString());
    target.getSharedPreferences("haydutlar_bildirim_v2_susturmalar",Context.MODE_PRIVATE).edit()
      .putString("account-a|kisi|person-2",expired.toString()).commit();
    assertTrue((Boolean)callPrivate("susturulmusMu",new Class[]{String.class,String.class,String.class},"account-a","kisi","person-2"));
  }

  @Test public void quietHoursAndActiveChatFilteringAreApplied()throws Exception{
    Calendar now=Calendar.getInstance();
    Calendar start=(Calendar)now.clone();start.add(Calendar.MINUTE,-1);
    Calendar end=(Calendar)now.clone();end.add(Calendar.MINUTE,2);
    String startText=String.format(Locale.US,"%02d:%02d",start.get(Calendar.HOUR_OF_DAY),start.get(Calendar.MINUTE));
    String endText=String.format(Locale.US,"%02d:%02d",end.get(Calendar.HOUR_OF_DAY),end.get(Calendar.MINUTE));
    motor.sessizSaatAyarla(true,startText,endText);
    assertTrue((Boolean)callPrivate("sessizSaatMi",new Class[]{}));

    motor.kategoriAyarla("Test",false);
    JSONObject p=new JSONObject();p.put("Kategori","Test");
    assertTrue((Boolean)callPrivate("bildirimiEngelle",new Class[]{JSONObject.class},p));

    motor.kategoriAyarla("Test",true);
    p=chatPacket("account-a","chat-a");
    motor.aktifSohbetAyarla("account-a","chat-a",true);
    motor.cevrimiciAyarla(true);
    assertTrue((Boolean)callPrivate("bildirimiEngelle",new Class[]{JSONObject.class},p));
    motor.cevrimiciAyarla(false);
    assertFalse((Boolean)callPrivate("bildirimiEngelle",new Class[]{JSONObject.class},p));
  }

  @Test public void notificationActionsExposeRemoteInputAndMuteIsHandledLocally()throws Exception{
    JSONObject p=chatPacket("account-a","group-1");p.put("SohbetTuru","grup");
    motor.hizliYanitEkle("Sonra konuşalım");
    String id=newId();
    assertTrue(motor.goster(id,"Grup","Mesaj",7,"","","",p));
    if(Build.VERSION.SDK_INT>=23){
      Notification targetNotification=null;
      for(StatusBarNotification n:notifications.getActiveNotifications())
        if(n.getTag()!=null&&n.getTag().startsWith("HCN-"))targetNotification=n.getNotification();
      assertNotNull(targetNotification);
      assertNotNull(targetNotification.actions);
      assertEquals(5,targetNotification.actions.length);
      assertEquals("Önemli",targetNotification.actions[4].title.toString());
      assertEquals("Cevapla",targetNotification.actions[0].title.toString());
      assertEquals("Hızlı Yanıt",targetNotification.actions[1].title.toString());
      if(Build.VERSION.SDK_INT>=24){
        assertNotNull(targetNotification.actions[0].getRemoteInputs());assertEquals(1,targetNotification.actions[0].getRemoteInputs().length);
        assertNotNull(targetNotification.actions[1].getRemoteInputs());assertArrayEquals(new CharSequence[]{"Sonra konuşalım"},targetNotification.actions[1].getRemoteInputs()[0].getChoices());
      } else {assertNull(targetNotification.actions[0].getRemoteInputs());assertNull(targetNotification.actions[1].getRemoteInputs());}
    }
    Intent mute=new Intent(target,BildirimMotoru.ActionReceiver.class);
    mute.setAction("com.haydutlar.chat.HCN_MUTE");mute.putExtra("hcn_id",id);
    new BildirimMotoru.ActionReceiver().onReceive(target,mute);
    assertTrue((Boolean)callPrivate("susturulmusMu",new Class[]{String.class,String.class,String.class},"account-a","grup","group-1"));
    assertTrue(actionResults.get()>0);assertTrue(lastActionSuccess);
  }

  @Test public void userDismissalIsRecordedWithoutClearingOtherHistory()throws Exception{
    String id=newId();
    assertTrue(motor.goster(id,"Başlık","İçerik",5,"","","",new JSONObject()));
    String tag="HCN-ID-"+id;
    notifications.cancel(tag,1);
    Intent dismiss=new Intent(target,BildirimMotoru.DismissReceiver.class);
    dismiss.setAction("com.haydutlar.chat.HCN_DISMISS");
    dismiss.putExtra("hcn_id",id);dismiss.putExtra("hcn_tag",tag);
    new BildirimMotoru.DismissReceiver().onReceive(target,dismiss);
    assertEquals(1,dismissed.get());
    assertEquals(0,new JSONArray(motor.aktifGetir()).length());
    assertEquals(1,new JSONArray(motor.gecmisGetir()).length());
  }

  @Test public void automaticBackupStartAndTerminalNoticeUpdateOneNotification()throws Exception{
    BildirimMotoru.otomatikYedeklemeBildirimi(target,74111,"Yedekleme başladı","Yedek hazırlanıyor");
    String id=target.getSharedPreferences("haydutlar_bildirim_v2_backup",Context.MODE_PRIVATE)
      .getString("OtomatikYedeklemeBildirimKimligi","");
    assertTrue(id.startsWith("HCN-"));
    assertEquals(1,new JSONArray(motor.aktifGetir()).length());
    BildirimMotoru.otomatikYedeklemeBildirimi(target,74112,"Yedekleme tamamlandı","Dosya kaydedildi");
    JSONArray history=new JSONArray(motor.gecmisGetir());
    assertEquals(1,history.length());
    assertEquals(id,history.getJSONObject(0).getString("BildirimKimligi"));
    assertEquals("Yedekleme tamamlandı",history.getJSONObject(0).getString("Baslik"));
    assertEquals(1,new JSONArray(motor.aktifGetir()).length());
  }

  @Test public void diagnosticsReportLocalEngineAndNotificationPermission()throws Exception{
    JSONObject d=new JSONObject(motor.tanilama());
    assertTrue(d.getBoolean("Etkin"));
    assertTrue(d.getBoolean("IzinVar"));
    assertFalse(d.getBoolean("FCM"));
    assertTrue(d.has("AndroidSurumu"));
  }

  @Test public void privateAndGroupConversationIdsAreStableAndIndependent()throws Exception{
    String privateA=motor.sohbetBildirimKimliginiGetir("account-a","same-chat",false);
    String privateB=motor.sohbetBildirimKimliginiGetir("account-a","same-chat",false);
    String group=motor.sohbetBildirimKimliginiGetir("account-a","same-chat",true);
    String otherAccount=motor.sohbetBildirimKimliginiGetir("account-b","same-chat",false);
    assertEquals(privateA,privateB);
    assertNotEquals(privateA,group);
    assertNotEquals(privateA,otherAccount);
    assertTrue(privateA.startsWith("HCN-")&&group.startsWith("HCN-"));
  }

  @Test public void quickReplyListIsPersistentDeduplicatedAndClearable()throws Exception{
    motor.hizliYanitEkle("Şu an müsait değilim");
    motor.hizliYanitEkle("Sonra konuşalım");
    motor.hizliYanitEkle("Şu an müsait değilim");
    assertEquals("Şu an müsait değilim\\nSonra konuşalım",motor.hizliYanitlariMetinOlarakGetir());
    motor.hizliYanitSil("Sonra konuşalım");
    assertEquals("Şu an müsait değilim",motor.hizliYanitlariMetinOlarakGetir());
    motor.hizliYanitlariTemizle();
    assertEquals("",motor.hizliYanitlariMetinOlarakGetir());
  }

  @Test public void priorityLabelsUseApprovedRanges()throws Exception{
    assertEquals("Başlık (Çok düşük)",callPrivate("oncelikEtiketliBaslik",new Class[]{String.class,int.class},"Başlık",1));
    assertEquals("Başlık (Normal)",callPrivate("oncelikEtiketliBaslik",new Class[]{String.class,int.class},"Başlık",4));
    assertEquals("Başlık (Önemli)",callPrivate("oncelikEtiketliBaslik",new Class[]{String.class,int.class},"Başlık",6));
    assertEquals("Başlık (Kritik)",callPrivate("oncelikEtiketliBaslik",new Class[]{String.class,int.class},"Başlık",8));
    assertEquals("Başlık (Acil)",callPrivate("oncelikEtiketliBaslik",new Class[]{String.class,int.class},"Başlık",9));
  }

  @Test public void mutedConversationIsDisplayedSilentlyRatherThanSuppressed()throws Exception{
    JSONObject packet=chatPacket("account-a","chat-a");
    motor.sustur("account-a","sohbet","chat-a",120);
    assertFalse((Boolean)callPrivate("bildirimiEngelle",new Class[]{JSONObject.class},packet));
    assertTrue((Boolean)callPrivate("sohbetSessizMi",new Class[]{JSONObject.class},packet));
  }
}
