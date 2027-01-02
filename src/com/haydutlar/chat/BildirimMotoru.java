package com.haydutlar.chat;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.util.Calendar;
import java.util.Locale;
import java.util.UUID;

public final class BildirimMotoru {
  public interface Dinleyici {
    void gonderildi(String id);
    void gonderilemedi(String id,String kod,String aciklama);
    void tiklandi(String id);
    void cevapAlindi(String id,String yanit,boolean hizli);
    void eylemSecildi(String id,String eylem);
    void onemDurumuDegisti(String id,boolean onemli);
    void sessizeAlindi(String id,String hesap,String sohbet);
    void kapatildi(String id);
    void islemSonucu(String id,String islem,boolean basarili);
  }

  private static volatile BildirimMotoru etkinMotor;
  private static final Object KUYRUK_KILIDI=new Object();
  private static final Object PROFIL_KIMLIK_ESLESTIRME_KILIDI=new Object();
  private static final String PROFIL_KIMLIK_DESEN="HCN-[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}";
  private static final String ACTION_TAP="com.haydutlar.chat.HCN_TAP";
  private static final String ACTION_REPLY="com.haydutlar.chat.HCN_REPLY";
  private static final String ACTION_QUICK_REPLY="com.haydutlar.chat.HCN_QUICK_REPLY";
  private static final String ACTION_READ="com.haydutlar.chat.HCN_READ";
  private static final String ACTION_MUTE="com.haydutlar.chat.HCN_MUTE";
  private static final String ACTION_PROFILE="com.haydutlar.chat.HCN_PROFILE";
  private static final String ACTION_IMPORTANT="com.haydutlar.chat.HCN_IMPORTANT";
  private static final String ACTION_DISMISS="com.haydutlar.chat.HCN_DISMISS";
  private static final String EXTRA_ID="hcn_id";
  private static final String EXTRA_TAG="hcn_tag";
  private static final String EXTRA_REPLY="hcn_reply";
  private static final String REPLY_KEY="hcn_reply_text";

  private final Context context;
  private final Dinleyici dinleyici;
  private final DB db;
  private final android.content.SharedPreferences ayarlar;
  private final android.content.SharedPreferences sablonlar;
  private final android.content.SharedPreferences susturmalar;
  private final android.content.SharedPreferences durum;
  private final android.content.SharedPreferences sohbetKimlikleri;
  private final android.content.SharedPreferences sohbetBildirimKimlikleri;
  private final android.content.SharedPreferences ozelProfilKimlikleri;
  private final android.content.SharedPreferences grupProfilKimlikleri;
  private final android.content.SharedPreferences hizliYanitlar;

  private static final class DB extends SQLiteOpenHelper {
    DB(Context c){super(c,"haydutlar_bildirim_v2.db",null,1);}
    public void onCreate(SQLiteDatabase d){
      d.execSQL("CREATE TABLE bildirimler (id TEXT PRIMARY KEY,baslik TEXT,icerik TEXT,oncelik INTEGER,tarih TEXT,saat TEXT,zaman INTEGER,sablon TEXT,veri TEXT,etiket TEXT,bildirim_id INTEGER,aktif INTEGER,olusturma INTEGER,kapatma INTEGER)");
      d.execSQL("CREATE INDEX bildirimler_aktif_idx ON bildirimler(aktif,olusturma)");
      d.execSQL("CREATE INDEX bildirimler_etiket_idx ON bildirimler(etiket,aktif)");
    }
    public void onUpgrade(SQLiteDatabase d,int oldVersion,int newVersion){}
  }

  public BildirimMotoru(Context c,Dinleyici callback){
    context=c.getApplicationContext();
    dinleyici=callback;
    db=new DB(context);
    ayarlar=context.getSharedPreferences("haydutlar_bildirim_v2_ayarlar",Context.MODE_PRIVATE);
    sablonlar=context.getSharedPreferences("haydutlar_bildirim_v2_sablonlar",Context.MODE_PRIVATE);
    susturmalar=context.getSharedPreferences("haydutlar_bildirim_v2_susturmalar",Context.MODE_PRIVATE);
    durum=context.getSharedPreferences("haydutlar_bildirim_v2_durum",Context.MODE_PRIVATE);
    sohbetKimlikleri=context.getSharedPreferences("haydutlar_bildirim_v2_sohbetler",Context.MODE_PRIVATE);
    sohbetBildirimKimlikleri=context.getSharedPreferences("haydutlar_bildirim_v2_sohbet_bildirim_kimlikleri",Context.MODE_PRIVATE);
    ozelProfilKimlikleri=context.getSharedPreferences("haydutlar_bildirim_v2_ozel_profil_kimlikleri",Context.MODE_PRIVATE);
    grupProfilKimlikleri=context.getSharedPreferences("haydutlar_bildirim_v2_grup_profil_kimlikleri",Context.MODE_PRIVATE);
    hizliYanitlar=context.getSharedPreferences("haydutlar_bildirim_v2_hizli_yanitlar",Context.MODE_PRIVATE);
    if(callback!=null)etkinMotor=this;
  }

  public void etkinlestir(){ayarlar.edit().putBoolean("Etkin",true).apply();kanallariHazirla();}
  public boolean etkinMi(){return ayarlar.getBoolean("Etkin",true);}
  public String yeniKimlik(){
    for(int deneme=0;deneme<8;deneme++){
      String id="HCN-"+UUID.randomUUID().toString();
      try{
        android.content.ContentValues v=new android.content.ContentValues();
        v.put("id",id);v.put("baslik","");v.put("icerik","");v.put("oncelik",5);
        v.put("tarih","");v.put("saat","");v.put("zaman",System.currentTimeMillis());
        v.put("sablon","");v.put("veri","{}");v.put("etiket","");v.put("bildirim_id",1);
        v.put("aktif",0);v.put("olusturma",System.currentTimeMillis());v.put("kapatma",0);
        long row=db.getWritableDatabase().insertWithOnConflict("bildirimler",null,v,SQLiteDatabase.CONFLICT_IGNORE);
        if(row!=-1L)return id;
      }catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim kimligi yerel kayda yazilamadi",e);return "";}
    }
    return "";
  }

  public boolean goster(String id,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapId,String sohbetId,String kisiAdi){
    JSONObject packet=new JSONObject();
    try{
      packet.put("HesapID",hesapId==null?"":hesapId);
      packet.put("SohbetID",sohbetId==null?"":sohbetId);
      packet.put("KisiAdi",kisiAdi==null?"":kisiAdi);
    }catch(Exception e){hata(id,"DATA_PACKAGE_FAILED","Bildirim veri paketi olusturulamadi.");return false;}
    return goster(id,baslik,icerik,oncelik,tarih,saat,sablonAdi,packet);
  }

  public String sohbetBildirimKimliginiGetir(String hesap,String sohbet,boolean grup){
    if(hesap==null||hesap.trim().isEmpty()||sohbet==null||sohbet.trim().isEmpty())return "";
    String tur=grup?"grup":"ozel";
    String key=tur+"|"+hesap.length()+":"+hesap+"|"+sohbet.length()+":"+sohbet;
    synchronized(sohbetBildirimKimlikleri){
      String id=sohbetBildirimKimlikleri.getString(key,"");
      if(!id.isEmpty()&&kayitGetir(id)!=null)return id;
      id=yeniKimlik();
      if(!id.isEmpty())sohbetBildirimKimlikleri.edit().putString(key,id).commit();
      return id;
    }
  }

  private static String profilAlaniniNormalizeEt(String value){return value==null?"":value.trim();}

  private static void profilAnahtarinaAlanEkle(StringBuilder key,String value){
    key.append(value.length()).append(':').append(value).append('|');
  }

  private boolean profilKimligiDepodaVarMi(android.content.SharedPreferences depo,String id,String izinliAnahtar){
    if(id==null||id.isEmpty())return false;
    java.util.Map<String,?> all=depo.getAll();
    for(java.util.Map.Entry<String,?> entry:all.entrySet()){
      if(izinliAnahtar!=null&&izinliAnahtar.equals(entry.getKey()))continue;
      Object value=entry.getValue();
      if(value instanceof String&&id.equals(value))return true;
    }
    return false;
  }

  private boolean profilKimligiBaskaKayittaVarMi(String id,android.content.SharedPreferences aktifDepo,String aktifAnahtar){
    if(profilKimligiDepodaVarMi(ozelProfilKimlikleri,id,aktifDepo==ozelProfilKimlikleri?aktifAnahtar:null))return true;
    if(profilKimligiDepodaVarMi(grupProfilKimlikleri,id,aktifDepo==grupProfilKimlikleri?aktifAnahtar:null))return true;
    if(profilKimligiDepodaVarMi(sohbetBildirimKimlikleri,id,null))return true;
    return kayitGetir(id)!=null;
  }

  private String profilKimligiOlustur(String tur,String hesap,String sohbetVeyaGrupId,String ad,String gonderen){
    String h=profilAlaniniNormalizeEt(hesap);
    String hedef=profilAlaniniNormalizeEt(sohbetVeyaGrupId);
    String adNorm=profilAlaniniNormalizeEt(ad);
    String gonderenNorm=profilAlaniniNormalizeEt(gonderen);
    if(h.isEmpty()||hedef.isEmpty()||adNorm.isEmpty()||gonderenNorm.isEmpty())return "";
    StringBuilder keyBuilder=new StringBuilder("profil_v1|").append(tur).append('|');
    profilAnahtarinaAlanEkle(keyBuilder,h);
    profilAnahtarinaAlanEkle(keyBuilder,hedef);
    profilAnahtarinaAlanEkle(keyBuilder,adNorm);
    profilAnahtarinaAlanEkle(keyBuilder,gonderenNorm);
    String key=keyBuilder.toString();
    android.content.SharedPreferences depo="grup".equals(tur)?grupProfilKimlikleri:ozelProfilKimlikleri;
    synchronized(PROFIL_KIMLIK_ESLESTIRME_KILIDI){
      String existing=depo.getString(key,"");
      if(existing.matches(PROFIL_KIMLIK_DESEN)&&!profilKimligiBaskaKayittaVarMi(existing,depo,key))return existing;
      for(int deneme=0;deneme<8;deneme++){
        String id="HCN-"+java.util.UUID.randomUUID().toString();
        if(!id.matches(PROFIL_KIMLIK_DESEN)||profilKimligiBaskaKayittaVarMi(id,depo,null))continue;
        if(!depo.edit().putString(key,id).commit())return "";
        return id;
      }
      return "";
    }
  }

  public String ozelSohbetBildirimProfilKimligiOlustur(String hesap,String sohbetId,String sohbetAdi,String gonderenKisiAdi){
    return profilKimligiOlustur("ozel",hesap,sohbetId,sohbetAdi,gonderenKisiAdi);
  }

  public String grupSohbetBildirimProfilKimligiOlustur(String hesap,String grupId,String grupAdi,String gonderenKisiAdi){
    return profilKimligiOlustur("grup",hesap,grupId,grupAdi,gonderenKisiAdi);
  }

  public String benzersizGrupBildirimKimligiOlustur(String hesap,String grupAdi,String grupId,String profilKimligi,String resimUri){
    if(hesap==null||hesap.trim().isEmpty()||grupId==null||grupId.trim().isEmpty())return "";
    String h=hesap,ad=grupAdi==null?"":grupAdi,g=grupId,p=profilKimligi==null?"":profilKimligi,r=resimUri==null?"":resimUri;
    String key="grup_detay|"+ad.length()+":"+ad+"|"+g.length()+":"+g+"|"+p.length()+":"+p+"|"+r.length()+":"+r+"|"+h.length()+":"+h;
    synchronized(sohbetBildirimKimlikleri){
      String id=sohbetBildirimKimlikleri.getString(key,"");
      if(id.matches("HCN-[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")&&kayitGetir(id)!=null)return id;
      id=yeniKimlik();
      if(!id.isEmpty()&&!sohbetBildirimKimlikleri.edit().putString(key,id).commit())return "";
      return id;
    }
  }

  public boolean goster(String id,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,JSONObject veri){
    if(id==null||!id.matches("HCN-[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")){
      hata(id,"INVALID_ID","Bildirim kimligi HCN- UUID biçiminde olmalidir.");return false;
    }
    if(oncelik<1||oncelik>9){hata(id,"INVALID_PRIORITY","Oncelik 1 ile 9 arasinda olmalidir.");return false;}
    if(!etkinMi()){hata(id,"MOTOR_DISABLED","Bildirim motoru etkin degil.");return false;}
    if(!izinVarMi()){hata(id,"PERMISSION_DENIED","Android bildirim izni kapali.");return false;}
    JSONObject onceki=kayitGetir(id);
    if(onceki!=null&&(!onceki.optString("etiket","").isEmpty()||!onceki.optString("baslik","").isEmpty()||!onceki.optString("icerik","").isEmpty())){
      if(veri!=null&&bildirimiEngelle(veri)){bildirimiIptalEt(id);return false;}
      if(veri!=null&&bildirimiEngelle(veri)){bildirimiIptalEt(id);return false;}
      String account=veri==null?"":veri.optString("HesapID",""),chat=veri==null?"":veri.optString("SohbetID","");
      if(!account.isEmpty()&&!chat.isEmpty()){String k="Okunmamis|"+account.length()+":"+account+"|"+chat.length()+":"+chat;durum.edit().putInt(k,Math.max(0,durum.getInt(k,0)+1)).apply();}
      JSONObject updatePacket=new JSONObject();try{if(veri!=null){java.util.Iterator<String> keys=veri.keys();while(keys.hasNext()){String k=keys.next();updatePacket.put(k,veri.opt(k));}}updatePacket.put("YeniMesajGuncellemesi",true);}catch(Exception ignored){}
      return guncelle(id,baslik,icerik,oncelik,updatePacket);
    }
    JSONObject packet=veri==null?new JSONObject():veri;
    try{
      packet.put("BildirimKimligi",id);
      packet.put("Baslik",baslik==null?"":baslik);
      packet.put("Mesaj",icerik==null?"":icerik);
      if(!packet.has("HesapID"))packet.put("HesapID","");
      if(!packet.has("SohbetID"))packet.put("SohbetID","");
      if(!packet.has("KisiAdi"))packet.put("KisiAdi","");
      if(!packet.has("Mesajlar")){JSONArray messages=new JSONArray();JSONObject first=new JSONObject();first.put("Gonderen",packet.optString("KisiAdi",""));first.put("Icerik",icerik==null?"":icerik);first.put("Zaman",System.currentTimeMillis());messages.put(first);packet.put("Mesajlar",messages);}
    }catch(Exception e){hata(id,"DATA_PACKAGE_FAILED","Bildirim veri paketi hazirlanamadi.");return false;}
    if(duzMetinMesajiMi(packet,sablonAdi))return false;
    if(bildirimiEngelle(packet))return false;
    String kullanilanSablon=(sablonAdi==null||sablonAdi.trim().isEmpty())?otomatikSablonAdi(packet):sablonAdi;
    long zaman=tarihSaatCoz(tarih,saat);
    java.util.Date tarihNesnesi=new java.util.Date(zaman);
    String kayitTarihi=new java.text.SimpleDateFormat("dd-MM-yyyy",Locale.US).format(tarihNesnesi);
    String kayitSaati=new java.text.SimpleDateFormat("HH:mm:ss",Locale.US).format(tarihNesnesi);
    if(oncelikliSohbetMi(packet))oncelik=Math.max(oncelik,7);
    baslik=oncelikEtiketliBaslik(baslik,oncelik);
    try{
      packet.put("BildirimKimligi",id);
      packet.put("Baslik",baslik==null?"":baslik);
      packet.put("Mesaj",icerik==null?"":icerik);
      packet.put("Oncelik",oncelik);
      packet.put("Tarih",kayitTarihi);
      packet.put("Saat",kayitSaati);
      packet.put("SablonAdi",kullanilanSablon==null?"":kullanilanSablon);
    }catch(Exception e){hata(id,"DATA_PACKAGE_FAILED","Bildirim veri paketi kaydedilemedi.");return false;}
    String[] metin=sablonuUygula(baslik,icerik,kullanilanSablon,packet);
    metin[0]=oncelikEtiketliBaslik(metin[0],oncelik);try{packet.put("Baslik",metin[0]);}catch(Exception ignored){}
    String etiket=bildirimEtiketi(id,packet);
    String hesap=packet.optString("HesapID",""),sohbet=packet.optString("SohbetID","");
    int unread=1;
    if(!hesap.isEmpty()&&!sohbet.isEmpty()){
      String unreadKey="Okunmamis|"+hesap.length()+":"+hesap+"|"+sohbet.length()+":"+sohbet;
      unread=packet.has("OkunmamisSayisi")?Math.max(0,packet.optInt("OkunmamisSayisi",0)):Math.max(0,durum.getInt(unreadKey,0)+1);
      durum.edit().putInt(unreadKey,unread).apply();
    }
    boolean quiet=sessizSaatMi()||sohbetSessizMi(packet);
    String kanal=kanalOlustur(oncelik,quiet);
    Notification.Builder b=bildirimOlustur(id,etiket,kanal,metin[0],metin[1],oncelik,zaman,packet,Math.max(1,unread),false);
    if(b==null){hata(id,"BUILD_FAILED","Android bildirimi olusturulamadi.");return false;}
    try{
      kaydet(id,metin[0],metin[1],oncelik,kayitTarihi,kayitSaati,zaman,kullanilanSablon,packet,etiket,true);
      NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm==null)throw new IllegalStateException("NotificationManager bulunamadi");
      nm.notify(etiket,1,b.build());
      if(dinleyici!=null)dinleyici.gonderildi(id);
      return true;
    }catch(Exception e){
      aktifDurum(id,false);
      hata(id,"NOTIFY_FAILED",e.getMessage()==null?"Bildirim gonderilemedi":e.getMessage());
      return false;
    }
  }

  public boolean guncelle(String id,String baslik,String icerik,int oncelik,JSONObject veri){
    if(id==null||id.trim().length()==0){hata(id,"INVALID_ID","Bildirim kimligi bos.");return false;}
    if(oncelik<1||oncelik>9){hata(id,"INVALID_PRIORITY","Oncelik 1 ile 9 arasinda olmalidir.");return false;}
    if(!etkinMi()){hata(id,"MOTOR_DISABLED","Bildirim motoru etkin degil.");return false;}
    if(!izinVarMi()){hata(id,"PERMISSION_DENIED","Android bildirim izni kapali.");return false;}
    JSONObject old=kayitGetir(id);
    if(old==null){hata(id,"NOT_FOUND","Guncellenecek bildirim kaydi bulunamadi.");return false;}
    JSONObject oldPacket=old.optJSONObject("veri");
    JSONObject packet=new JSONObject();
    try{if(oldPacket!=null){java.util.Iterator<String> oldKeys=oldPacket.keys();while(oldKeys.hasNext()){String k=oldKeys.next();packet.put(k,oldPacket.opt(k));}}}catch(Exception ignored){}
    if(veri!=null){try{java.util.Iterator<String> newKeys=veri.keys();while(newKeys.hasNext()){String k=newKeys.next();packet.put(k,veri.opt(k));}}catch(Exception ignored){}}
    try{
      packet.put("BildirimKimligi",id);
      packet.put("HesapID",oldPacket==null?"":oldPacket.optString("HesapID",""));
      packet.put("SohbetID",oldPacket==null?"":oldPacket.optString("SohbetID",""));
      if(veri==null||!veri.has("KisiAdi"))packet.put("KisiAdi",oldPacket==null?"":oldPacket.optString("KisiAdi",""));
      packet.put("Baslik",baslik==null?"":baslik);
      packet.put("Mesaj",icerik==null?"":icerik);
      packet.put("Oncelik",oncelik);
      packet.put("Tarih",old.optString("tarih",""));
      packet.put("Saat",old.optString("saat",""));
      packet.put("SablonAdi",old.optString("sablon",""));
      if(veri!=null&&veri.optBoolean("YeniMesajGuncellemesi",false)){
        JSONArray messages=new JSONArray();JSONArray oldMessages=oldPacket==null?null:oldPacket.optJSONArray("Mesajlar");
        if(oldMessages!=null){try{messages=new JSONArray(oldMessages.toString());}catch(Exception ignored){}}
        if(messages.length()==0){JSONObject previous=new JSONObject();previous.put("Gonderen",oldPacket==null?"":oldPacket.optString("KisiAdi",""));previous.put("Icerik",old.optString("icerik",""));previous.put("Zaman",old.optLong("zaman",System.currentTimeMillis()));messages.put(previous);}
        JSONObject latest=new JSONObject();latest.put("Gonderen",packet.optString("KisiAdi",""));latest.put("Icerik",icerik==null?"":icerik);latest.put("Zaman",System.currentTimeMillis());messages.put(latest);packet.put("Mesajlar",messages);packet.remove("YeniMesajGuncellemesi");
      }
    }catch(Exception e){hata(id,"DATA_PACKAGE_FAILED","Guncel bildirim veri paketi hazirlanamadi.");return false;}
    String kullanilanSablon=old.optString("sablon","");
    if(kullanilanSablon.isEmpty())kullanilanSablon=otomatikSablonAdi(packet);
    if(oncelikliSohbetMi(packet))oncelik=Math.max(oncelik,7);
    baslik=oncelikEtiketliBaslik(baslik,oncelik);
    try{packet.put("Baslik",baslik);packet.put("Oncelik",oncelik);}catch(Exception ignored){}
    if(bildirimiEngelle(packet)){bildirimiIptalEt(id);return false;}
    String[] metin=sablonuUygula(baslik,icerik,kullanilanSablon,packet);
    metin[0]=oncelikEtiketliBaslik(metin[0],oncelik);try{packet.put("Baslik",metin[0]);}catch(Exception ignored){}
    String tag=old.optString("etiket","");
    if(tag.isEmpty())tag="HCN-ID-"+id;
    String kanal=kanalOlustur(oncelik,sessizSaatMi()||sohbetSessizMi(packet));
    String hesap=packet.optString("HesapID",""),sohbet=packet.optString("SohbetID","");
    int unread=(!hesap.isEmpty()&&!sohbet.isEmpty())?Math.max(1,durum.getInt("Okunmamis|"+hesap.length()+":"+hesap+"|"+sohbet.length()+":"+sohbet,1)):Math.max(1,okunmamisSayisi(tag));
    Notification.Builder b=bildirimOlustur(id,tag,kanal,metin[0],metin[1],oncelik,old.optLong("zaman",System.currentTimeMillis()),packet,unread,true);
    if(b==null){hata(id,"BUILD_FAILED","Bildirim guncellenemedi.");return false;}
    try{
      kaydet(id,metin[0],metin[1],oncelik,old.optString("tarih",""),old.optString("saat",""),old.optLong("zaman",System.currentTimeMillis()),kullanilanSablon,packet,tag,true);
      NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm==null)throw new IllegalStateException("NotificationManager bulunamadi");
      nm.notify(tag,1,b.build());
      if(dinleyici!=null)dinleyici.gonderildi(id);
      return true;
    }catch(Exception e){hata(id,"UPDATE_FAILED",e.getMessage()==null?"Bildirim guncellenemedi":e.getMessage());return false;}
  }

  private Notification.Builder bildirimOlustur(String id,String tag,String channel,String title,String body,int priority,long when,JSONObject packet,int unread,boolean update){
    try{
      Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,channel):new Notification.Builder(context);
      int icon=bildirimIkonu(packet);if(icon==0)icon=context.getApplicationInfo().icon;if(icon==0)icon=android.R.drawable.stat_notify_chat;
      b.setSmallIcon(icon).setContentTitle(title).setContentText(body)
        .setStyle(new Notification.BigTextStyle().bigText(body))
        .setAutoCancel(true).setWhen(when).setShowWhen(true).setNumber(Math.max(1,unread))
        .setOnlyAlertOnce(update).setVisibility(Notification.VISIBILITY_PUBLIC)
        .setPriority(builderPriority(priority));
      Bitmap avatar=bitmapGetir(packet.optString("ProfilIkonuURI",""));
      if(avatar!=null)b.setLargeIcon(avatar);
      Bitmap picture=bitmapGetir(packet.optString("MedyaURI",""));
      JSONArray messages=packet.optJSONArray("Mesajlar");
      if(picture!=null&&resimTuru(packet))b.setStyle(new Notification.BigPictureStyle().bigPicture(picture).setBigContentTitle(title).setSummaryText(body));
      else if(messages!=null&&messages.length()>1){Notification.InboxStyle inbox=new Notification.InboxStyle().setBigContentTitle(title).setSummaryText(body);int start=Math.max(0,messages.length()-5);for(int n=start;n<messages.length();n++){JSONObject line=messages.optJSONObject(n);if(line!=null){String sender=line.optString("Gonderen","");String content=line.optString("Icerik","");inbox.addLine((sender.isEmpty()?"":sender+": ")+content);}}b.setStyle(inbox);}
      Intent tap=new Intent(context,ActionReceiver.class);tap.setAction(ACTION_TAP);tap.putExtra(EXTRA_ID,id);
      int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);
      b.setContentIntent(PendingIntent.getBroadcast(context,istekKodu(id,ACTION_TAP),tap,flags));
      Intent dismiss=new Intent(context,DismissReceiver.class);dismiss.setAction(ACTION_DISMISS);dismiss.putExtra(EXTRA_ID,id);dismiss.putExtra(EXTRA_TAG,tag);
      b.setDeleteIntent(PendingIntent.getBroadcast(context,istekKodu(id,ACTION_DISMISS),dismiss,flags));
      if(!packet.optString("HesapID","").isEmpty()&&!packet.optString("SohbetID","").isEmpty()){
        eylemEkle(b,id,ACTION_REPLY,"Cevapla",true);
        eylemEkle(b,id,ACTION_QUICK_REPLY,"Hızlı Yanıt",true);
        eylemEkle(b,id,ACTION_READ,"Okundu",false);
        eylemEkle(b,id,ACTION_MUTE,"2 saat sessize al",false);
        eylemEkle(b,id,ACTION_IMPORTANT,onemliSohbetMi(packet)?"Önemini kaldır":"Önemli",false);
      }
      if(!packet.optString("HesapID","").isEmpty()&&!packet.optString("ProfilID","").isEmpty())eylemEkle(b,id,ACTION_PROFILE,packet.optString("SohbetTuru","").equalsIgnoreCase("grup")?"Grubu aç":"Kişiyi aç",false);
      if(Build.VERSION.SDK_INT<26){
        boolean quiet=sessizSaatMi();
        int defaults=0;
        if(ayarlar.getBoolean("SesEtkin",true)&&!quiet)defaults|=Notification.DEFAULT_SOUND;
        if(ayarlar.getBoolean("TitreSimEtkin",true)&&!quiet)defaults|=Notification.DEFAULT_VIBRATE;
        b.setDefaults(defaults);
      }
      return b;
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim gorunumu olusturulamadi",e);return null;}
  }

  private void eylemEkle(Notification.Builder b,String id,String action,String title,boolean reply){
    try{
      Intent i=new Intent(context,ActionReceiver.class);i.setAction(action);i.putExtra(EXTRA_ID,id);
      int flags=PendingIntent.FLAG_UPDATE_CURRENT;
      if(Build.VERSION.SDK_INT>=31)flags|=reply?PendingIntent.FLAG_MUTABLE:PendingIntent.FLAG_IMMUTABLE;
      else if(Build.VERSION.SDK_INT>=23&&!reply)flags|=PendingIntent.FLAG_IMMUTABLE;
      PendingIntent pi=PendingIntent.getBroadcast(context,istekKodu(id,action),i,flags);
      Notification.Action.Builder a=new Notification.Action.Builder(
        reply?android.R.drawable.ic_menu_send:action.equals(ACTION_READ)?android.R.drawable.ic_menu_view:android.R.drawable.ic_lock_silent_mode,
        title,pi);
      if(reply&&Build.VERSION.SDK_INT>=24){
        android.app.RemoteInput.Builder rb=new android.app.RemoteInput.Builder(REPLY_KEY).setLabel("Mesaj yaz...");
        if(Build.VERSION.SDK_INT>=24&&ACTION_QUICK_REPLY.equals(action)){String[] choices=hizliYanitDizisi();if(choices.length>0)rb.setChoices(choices);}
        android.app.RemoteInput ri=rb.build();
        a.addRemoteInput(ri);if(Build.VERSION.SDK_INT>=24)a.setAllowGeneratedReplies(true);
      }
      b.addAction(a.build());
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Bildirim eylemi eklenemedi: "+action,e);}
  }

  private String kanalOlustur(int priority,boolean quiet){
    boolean sound=ayarlar.getBoolean("SesEtkin",true)&&!quiet;
    boolean vibrate=ayarlar.getBoolean("TitreSimEtkin",true)&&!quiet;
    String id="hcn_p"+priority+"_s"+(sound?1:0)+"_v"+(vibrate?1:0);
    if(Build.VERSION.SDK_INT>=26){
      NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm!=null&&nm.getNotificationChannel(id)==null){
        NotificationChannel c=new NotificationChannel(id,"Haydutlar Chat – Oncelik "+priority,importance(priority));
        c.setDescription("Haydutlar Chat yerel bildirimleri");
        c.setShowBadge(ayarlar.getBoolean("RozetEtkin",true));
        c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        c.enableVibration(vibrate);
        c.setSound(sound?Settings.System.DEFAULT_NOTIFICATION_URI:null,
          sound?new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build():null);
        nm.createNotificationChannel(c);
      }
    }
    return id;
  }

  private void kanallariHazirla(){for(int p=1;p<=9;p++)kanalOlustur(p,false);}
  private String oncelikEtiketi(int p){if(p<=2)return "Çok düşük";if(p<=4)return "Normal";if(p<=6)return "Önemli";if(p<=8)return "Kritik";return "Acil";}
  private String oncelikEtiketliBaslik(String title,int p){String t=title==null?"":title;String suffix=" ("+oncelikEtiketi(p)+")";if(t.endsWith(suffix))return t;return t+suffix;}
  private int importance(int p){if(p<=2)return NotificationManager.IMPORTANCE_MIN;if(p<=4)return NotificationManager.IMPORTANCE_LOW;if(p==5)return NotificationManager.IMPORTANCE_DEFAULT;if(p<=7)return NotificationManager.IMPORTANCE_HIGH;return NotificationManager.IMPORTANCE_MAX;}
  private int builderPriority(int p){if(p<=2)return Notification.PRIORITY_MIN;if(p<=4)return Notification.PRIORITY_LOW;if(p==5)return Notification.PRIORITY_DEFAULT;if(p<=7)return Notification.PRIORITY_HIGH;return Notification.PRIORITY_MAX;}
  private boolean izinVarMi(){
    if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)return false;
    if(Build.VERSION.SDK_INT>=24){NotificationManager n=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);return n!=null&&n.areNotificationsEnabled();}
    return true;
  }

  private java.util.Date kesinTarihCoz(String pattern,String value){
    if(value==null||value.trim().isEmpty())return null;
    try{
      java.text.SimpleDateFormat f=new java.text.SimpleDateFormat(pattern,Locale.US);
      f.setLenient(false);
      java.text.ParsePosition pos=new java.text.ParsePosition(0);
      java.util.Date d=f.parse(value.trim(),pos);
      return d!=null&&pos.getIndex()==value.trim().length()?d:null;
    }catch(Exception e){return null;}
  }
  private long tarihSaatCoz(String date,String time){
    Calendar now=Calendar.getInstance(),out=(Calendar)now.clone();
    java.util.Date d=kesinTarihCoz("dd-MM-yyyy",date);
    if(d==null)d=kesinTarihCoz("yyyy-MM-dd",date);
    java.util.Date t=kesinTarihCoz(time!=null&&time.trim().length()==5?"HH:mm":"HH:mm:ss",time);
    if(d!=null){Calendar x=Calendar.getInstance();x.setTime(d);out.set(Calendar.YEAR,x.get(Calendar.YEAR));out.set(Calendar.MONTH,x.get(Calendar.MONTH));out.set(Calendar.DAY_OF_MONTH,x.get(Calendar.DAY_OF_MONTH));}
    if(t!=null){Calendar x=Calendar.getInstance();x.setTime(t);out.set(Calendar.HOUR_OF_DAY,x.get(Calendar.HOUR_OF_DAY));out.set(Calendar.MINUTE,x.get(Calendar.MINUTE));out.set(Calendar.SECOND,x.get(Calendar.SECOND));out.set(Calendar.MILLISECOND,0);}
    if(d==null&&t==null)return now.getTimeInMillis();
    return out.getTimeInMillis();
  }

  private String[] sablonuUygula(String title,String body,String name,JSONObject packet){
    String t=title==null?"":title,b=body==null?"":body;
    String[] template=sablonGetir(name);
    if(template==null)template=sablonGetir("GenelVarsayilan");
    if(template!=null){t=template[0];b=template[1];}
    String[] keys={"KisiAdi","Mesaj","GrupAdi","Saat","Tarih","DosyaAdi"};
    for(String key:keys){String value=packet.optString(key,"");t=t.replace("{"+key+"}",value);b=b.replace("{"+key+"}",value);}
    return new String[]{t,b};
  }
  private String[] sablonGetir(String name){
    if(name==null||name.trim().isEmpty())return null;
    try{
      JSONObject all=new JSONObject(sablonlar.getString("Sablonlar","{}"));
      java.util.Iterator<String> it=all.keys();
      while(it.hasNext()){String k=it.next();if(k.equalsIgnoreCase(name.trim())){JSONObject x=all.optJSONObject(k);if(x!=null)return new String[]{x.optString("baslik",""),x.optString("icerik","")};}}
    }catch(Exception ignored){}
    String k=name.trim().toLowerCase(Locale.ROOT);
    if(k.equals("resim"))return new String[]{"{KisiAdi}","📷 {DosyaAdi}"};
    if(k.equals("video"))return new String[]{"{KisiAdi}","🎬 {DosyaAdi}"};
    if(k.equals("ses"))return new String[]{"{KisiAdi}","🎤 Ses mesajı"};
    if(k.equals("muzik"))return new String[]{"{KisiAdi}","🎵 {DosyaAdi}"};
    if(k.equals("dosya"))return new String[]{"{KisiAdi}","📎 {DosyaAdi}"};
    if(k.equals("grup")||k.equals("grupmesaji"))return new String[]{"{GrupAdi}","{KisiAdi} yeni mesaj gönderdi"};
    if(k.equals("ozelmesaj"))return new String[]{"{KisiAdi}","Yeni mesaj"};
    if(k.equals("sistem"))return new String[]{"Haydutlar Chat","{Mesaj}"};
    return null;
  }
  public void sablonKaydet(String name,String title,String body){
    if(name==null||name.trim().isEmpty())return;
    try{JSONObject all=new JSONObject(sablonlar.getString("Sablonlar","{}"));String old=null;java.util.Iterator<String> it=all.keys();while(it.hasNext()){String k=it.next();if(k.equalsIgnoreCase(name.trim())){old=k;break;}}if(old!=null)all.remove(old);JSONObject v=new JSONObject();v.put("baslik",title==null?"":title);v.put("icerik",body==null?"":body);all.put(name.trim(),v);sablonlar.edit().putString("Sablonlar",all.toString()).apply();}catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim sablonu kaydedilemedi",e);}
  }
  public void sablonSil(String name){
    if(name==null)return;
    try{JSONObject all=new JSONObject(sablonlar.getString("Sablonlar","{}"));String old=null;java.util.Iterator<String> it=all.keys();while(it.hasNext()){String k=it.next();if(k.equalsIgnoreCase(name.trim())){old=k;break;}}if(old!=null){all.remove(old);sablonlar.edit().putString("Sablonlar",all.toString()).apply();}}catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim sablonu silinemedi",e);}
  }

  private String otomatikSablonAdi(JSONObject p){
    String media=p.optString("MedyaTuru","").toLowerCase(Locale.ROOT);
    if(media.equals("resim")||media.equals("image"))return "Resim";
    if(media.equals("video"))return "Video";
    if(media.equals("ses")||media.equals("audio"))return "Ses";
    if(media.equals("muzik")||media.equals("music"))return "Muzik";
    if(media.equals("dosya")||media.equals("file"))return "Dosya";
    String sohbet=p.optString("SohbetTuru","").toLowerCase(Locale.ROOT);
    if(sohbet.equals("grup"))return "Grup";
    String type=p.optString("BildirimTuru","").toLowerCase(Locale.ROOT);
    if(type.equals("sistem")||type.equals("system"))return "Sistem";
    return "";
  }
  private int bildirimIkonu(JSONObject p){
    String media=p.optString("MedyaTuru",p.optString("MesajTuru","")).toLowerCase(Locale.ROOT);
    if(media.equals("resim")||media.equals("image"))return android.R.drawable.ic_menu_gallery;
    if(media.equals("video"))return android.R.drawable.ic_media_play;
    if(media.equals("ses")||media.equals("audio"))return android.R.drawable.ic_btn_speak_now;
    if(media.equals("muzik")||media.equals("music"))return android.R.drawable.ic_media_play;
    if(media.equals("dosya")||media.equals("file"))return android.R.drawable.stat_sys_download_done;
    if(p.optString("SohbetTuru","").equalsIgnoreCase("grup"))return android.R.drawable.ic_menu_myplaces;
    return context.getApplicationInfo().icon;
  }
  private boolean duzMetinMesajiMi(JSONObject p,String template){
    String media=p.optString("MedyaTuru","").toLowerCase(Locale.ROOT);
    if(!media.isEmpty()&&!media.equals("metin")&&!media.equals("text"))return false;
    String type=p.optString("MesajTuru",p.optString("BildirimTuru","")).toLowerCase(Locale.ROOT);
    return type.equals("metin")||type.equals("text")||type.equals("text_message")||type.equals("metin_mesaji")||
      (template!=null&&(template.equalsIgnoreCase("Metin")||template.equalsIgnoreCase("MetinMesaji")));
  }
  private boolean oncelikliSohbetMi(JSONObject p){
    String account=p.optString("HesapID",""),chat=p.optString("SohbetID","");
    return !account.isEmpty()&&!chat.isEmpty()&&ayarlar.getBoolean("Oncelikli|"+account.length()+":"+account+"|"+chat.length()+":"+chat,false);
  }
  private String onemliAnahtari(String account,String chat,String type){String t=type!=null&&type.equalsIgnoreCase("grup")?"grup":"ozel";return "Onemli|"+t+"|"+account.length()+":"+account+"|"+chat.length()+":"+chat;}
  public void sohbetOneminiAyarla(String account,String chat,String type,boolean important){if(account==null||account.isEmpty()||chat==null||chat.isEmpty())return;ayarlar.edit().putBoolean(onemliAnahtari(account,chat,type),important).apply();}
  private boolean onemliSohbetMi(JSONObject p){String account=p.optString("HesapID",""),chat=p.optString("SohbetID",""),type=p.optString("SohbetTuru","ozel");return !account.isEmpty()&&!chat.isEmpty()&&ayarlar.getBoolean(onemliAnahtari(account,chat,type),false);}
  private boolean sohbetSessizMi(JSONObject p){
    String account=p.optString("HesapID",""),chat=p.optString("SohbetID",""),person=p.optString("KisiID","");
    boolean group=p.optString("SohbetTuru","").equalsIgnoreCase("grup");
    if(account.isEmpty())return false;
    if(!chat.isEmpty()&&susturulmusMu(account,group?"grup":"sohbet",group?p.optString("GrupID",chat):chat))return true;
    return !person.isEmpty()&&susturulmusMu(account,"kisi",person);
  }
  private boolean bildirimiEngelle(JSONObject p){
    String account=p.optString("HesapID",""),chat=p.optString("SohbetID","");
    String type=p.optString("SohbetTuru","ozel");
    if(!account.isEmpty()&&!chat.isEmpty()&&durum.getBoolean("Cevrimici",false)&&
       (account+"|"+chat).equals(durum.getString("AktifSohbet","")))return true;
    String category=p.optString("Kategori","Genel");
    if(!ayarlar.getBoolean("Kategori_"+category,true))return true;
    if(!account.isEmpty()&&!chat.isEmpty()&&susturulmusMu(account,"sohbet",chat))return false;
    String person=p.optString("KisiID","");
    if(!account.isEmpty()&&!person.isEmpty()&&susturulmusMu(account,"kisi",person))return false;
    String group=p.optString("GrupID","");
    if(group.isEmpty()&&"grup".equalsIgnoreCase(p.optString("SohbetTuru","")))group=chat;
    if(!account.isEmpty()&&!group.isEmpty()&&susturulmusMu(account,"grup",group))return false;
    return false;
  }
  private String bildirimEtiketi(String id,JSONObject p){
    String account=p.optString("HesapID",""),chat=p.optString("SohbetID","");
    if(account.isEmpty()||chat.isEmpty())return "HCN-ID-"+id;
    String type=p.optString("SohbetTuru","ozel").equalsIgnoreCase("grup")?"grup":"ozel";
    String key="SohbetEtiketi|"+type+"|"+account.length()+":"+account+"|"+chat.length()+":"+chat;
    String tag=sohbetKimlikleri.getString(key,"");
    if(tag.isEmpty()){tag="HCN-CHAT-"+UUID.randomUUID().toString();sohbetKimlikleri.edit().putString(key,tag).apply();}
    return tag;
  }
  private int istekKodu(String id,String action){return (id+"|"+action).hashCode()&0x7fffffff;}
  private boolean resimTuru(JSONObject p){String t=p.optString("MedyaTuru",p.optString("MesajTuru",""));return t.equalsIgnoreCase("resim")||t.equalsIgnoreCase("image");}
  private InputStream bitmapAkisiAc(String value)throws Exception{
    Uri u=Uri.parse(value);
    if("content".equalsIgnoreCase(u.getScheme())||"file".equalsIgnoreCase(u.getScheme()))return context.getContentResolver().openInputStream(u);
    if(u.getScheme()==null)return new java.io.FileInputStream(value);
    return null;
  }
  private Bitmap bitmapGetir(String value){
    if(value==null||value.trim().isEmpty()||value.startsWith("http://")||value.startsWith("https://"))return null;
    InputStream boundsStream=null,decodeStream=null;
    try{
      BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
      boundsStream=bitmapAkisiAc(value);if(boundsStream==null)return null;
      BitmapFactory.decodeStream(boundsStream,null,bounds);boundsStream.close();boundsStream=null;
      if(bounds.outWidth<=0||bounds.outHeight<=0)return null;
      int sample=1;while(Math.max(bounds.outWidth/sample,bounds.outHeight/sample)>1024)sample*=2;
      BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=sample;
      decodeStream=bitmapAkisiAc(value);if(decodeStream==null)return null;
      return BitmapFactory.decodeStream(decodeStream,null,options);
    }catch(Exception e){return null;}
    finally{
      if(boundsStream!=null)try{boundsStream.close();}catch(Exception ignored){}
      if(decodeStream!=null)try{decodeStream.close();}catch(Exception ignored){}
    }
  }

  private void kaydet(String id,String title,String body,int priority,String date,String time,long when,String template,JSONObject packet,String tag,boolean active){
    SQLiteDatabase database=db.getWritableDatabase();
    database.execSQL("UPDATE bildirimler SET aktif=0 WHERE etiket=? AND aktif=1 AND id<>?",new Object[]{tag,id});
    android.content.ContentValues v=new android.content.ContentValues();
    v.put("id",id);v.put("baslik",title);v.put("icerik",body);v.put("oncelik",priority);
    v.put("tarih",date==null?"":date);v.put("saat",time==null?"":time);v.put("zaman",when);
    v.put("sablon",template==null?"":template);v.put("veri",packet==null?"{}":packet.toString());
    v.put("etiket",tag);v.put("bildirim_id",1);v.put("aktif",active?1:0);
    v.put("olusturma",System.currentTimeMillis());v.put("kapatma",0);
    database.insertWithOnConflict("bildirimler",null,v,SQLiteDatabase.CONFLICT_REPLACE);
  }
  private JSONObject kayitGetir(String id){
    Cursor c=null;try{c=db.getReadableDatabase().rawQuery("SELECT id,baslik,icerik,oncelik,tarih,saat,zaman,sablon,veri,etiket,aktif,olusturma,kapatma FROM bildirimler WHERE id=?",new String[]{id});if(!c.moveToFirst())return null;JSONObject o=new JSONObject();o.put("id",c.getString(0));o.put("baslik",c.getString(1));o.put("icerik",c.getString(2));o.put("oncelik",c.getInt(3));o.put("tarih",c.getString(4));o.put("saat",c.getString(5));o.put("zaman",c.getLong(6));o.put("sablon",c.getString(7));o.put("veri",new JSONObject(c.getString(8)));o.put("etiket",c.getString(9));o.put("aktif",c.getInt(10));o.put("olusturma",c.getLong(11));o.put("kapatma",c.getLong(12));return o;}catch(Exception e){return null;}finally{if(c!=null)c.close();}
  }
  public String sohbetTurunuGetir(String id){JSONObject row=kayitGetir(id);if(row==null)return "";JSONObject p=row.optJSONObject("veri");return p==null?"":p.optString("SohbetTuru","ozel");}
  public String profilKimliginiGetir(String id){JSONObject row=kayitGetir(id);if(row==null)return "";JSONObject p=row.optJSONObject("veri");return p==null?"":p.optString("ProfilID","");}

  public String veriyiMetinOlarakGetir(String id){
    if(id==null||id.trim().isEmpty())return "";
    JSONObject row=kayitGetir(id.trim());
    if(row==null)return "";
    JSONObject packet=row.optJSONObject("veri");
    if(packet==null)packet=new JSONObject();
    StringBuilder out=new StringBuilder();
    out.append("Bildirim Kimliği: ").append(packet.optString("BildirimKimligi",row.optString("id",""))).append("\n");
    out.append("Hesap ID: ").append(packet.optString("HesapID","")).append("\n");
    out.append("Sohbet ID: ").append(packet.optString("SohbetID","")).append("\n");
    out.append("Kişi Adı: ").append(packet.optString("KisiAdi","")).append("\n");
    out.append("Başlık: ").append(packet.optString("Baslik",row.optString("baslik",""))).append("\n");
    out.append("Mesaj: ").append(packet.optString("Mesaj",row.optString("icerik",""))).append("\n");
    out.append("Öncelik: ").append(packet.has("Oncelik")?packet.optInt("Oncelik",row.optInt("oncelik",5)):row.optInt("oncelik",5)).append("\n");
    out.append("Tarih: ").append(packet.optString("Tarih",row.optString("tarih",""))).append("\n");
    out.append("Saat: ").append(packet.optString("Saat",row.optString("saat",""))).append("\n");
    out.append("Şablon Adı: ").append(packet.optString("SablonAdi",row.optString("sablon","")));
    return out.toString();
  }

  private void aktifDurum(String id,boolean active){db.getWritableDatabase().execSQL("UPDATE bildirimler SET aktif=?,kapatma=? WHERE id=?",new Object[]{active?1:0,active?0:System.currentTimeMillis(),id});}
  private int okunmamisSayisi(String tag){Cursor c=null;try{c=db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM bildirimler WHERE etiket=? AND aktif=1",new String[]{tag});return c.moveToFirst()?c.getInt(0):0;}catch(Exception e){return 0;}finally{if(c!=null)c.close();}}
  public String gecmisGetir(){return sorguJson("SELECT id,baslik,icerik,oncelik,tarih,saat,zaman,sablon,veri,aktif,olusturma,kapatma FROM bildirimler WHERE baslik<>'' OR icerik<>'' ORDER BY olusturma DESC");}
  public String aktifGetir(){
    if(Build.VERSION.SDK_INT>=23){
      try{
        NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null){
          java.util.HashSet<String> tags=new java.util.HashSet<String>();
          for(android.service.notification.StatusBarNotification n:nm.getActiveNotifications()){
            String tag=n.getTag();if(tag!=null&&tag.startsWith("HCN-"))tags.add(tag);
          }
          Cursor c=db.getReadableDatabase().rawQuery("SELECT DISTINCT etiket FROM bildirimler WHERE aktif=1",null);
          try{while(c.moveToNext()){String tag=c.getString(0);if(!tags.contains(tag))db.getWritableDatabase().execSQL("UPDATE bildirimler SET aktif=0,kapatma=? WHERE etiket=?",new Object[]{System.currentTimeMillis(),tag});}}finally{c.close();}
        }
      }catch(Exception e){android.util.Log.w("HaydutlarChat","Android aktif bildirim listesi okunamadi",e);}
    }
    return sorguJson("SELECT id,baslik,icerik,oncelik,tarih,saat,zaman,sablon,veri,aktif,olusturma,kapatma FROM bildirimler WHERE aktif=1 ORDER BY olusturma DESC");
  }
  private String sorguJson(String sql){JSONArray a=new JSONArray();Cursor c=null;try{c=db.getReadableDatabase().rawQuery(sql,null);while(c.moveToNext()){JSONObject o=new JSONObject();o.put("BildirimKimligi",c.getString(0));o.put("Baslik",c.getString(1));o.put("Icerik",c.getString(2));o.put("Oncelik",c.getInt(3));o.put("Tarih",c.getString(4));o.put("Saat",c.getString(5));o.put("SablonAdi",c.getString(7));o.put("VeriPaketi",new JSONObject(c.getString(8)));o.put("Aktif",c.getInt(9)==1);a.put(o);}}catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim listesi okunamadi",e);}finally{if(c!=null)c.close();}return a.toString();}
  public void gecmisTemizle(){db.getWritableDatabase().delete("bildirimler","aktif=0",null);}
  public int aktifSayisi(){
    if(Build.VERSION.SDK_INT>=23){
      try{
        NotificationManager n=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(n!=null){int count=0;for(android.service.notification.StatusBarNotification item:n.getActiveNotifications()){String tag=item.getTag();if(tag!=null&&tag.startsWith("HCN-"))count++;}return count;}
      }catch(Exception ignored){}
    }
    Cursor c=null;try{c=db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM bildirimler WHERE aktif=1",null);return c.moveToFirst()?c.getInt(0):0;}catch(Exception e){return 0;}finally{if(c!=null)c.close();}
  }
  public String tanilama(){
    JSONObject o=new JSONObject();try{o.put("Etkin",etkinMi());o.put("IzinVar",izinVarMi());o.put("AndroidSurumu",Build.VERSION.SDK_INT);o.put("AktifBildirimSayisi",aktifSayisi());o.put("GecmisKayitSayisi",kayitSayisi());o.put("Veritabani","SQLite / uygulama-ozel");o.put("FCM",false);}catch(Exception ignored){}return o.toString();
  }
  private int kayitSayisi(){Cursor c=null;try{c=db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM bildirimler",null);return c.moveToFirst()?c.getInt(0):0;}catch(Exception e){return 0;}finally{if(c!=null)c.close();}}
  public void ayarKaydet(JSONObject values){if(values==null)return;java.util.Iterator<String> it=values.keys();android.content.SharedPreferences.Editor e=ayarlar.edit();while(it.hasNext()){String k=it.next();Object v=values.opt(k);if(v instanceof Boolean)e.putBoolean(k,((Boolean)v).booleanValue());else if(v instanceof Integer)e.putInt(k,((Integer)v).intValue());else if(v instanceof Long)e.putLong(k,((Long)v).longValue());else if(v!=null)e.putString(k,String.valueOf(v));}e.apply();}
  public JSONObject ayarGetir(){JSONObject o=new JSONObject();try{java.util.Map<String,?> all=ayarlar.getAll();for(String k:all.keySet())o.put(k,all.get(k));}catch(Exception ignored){}return o;}
  public void ayarSifirla(){ayarlar.edit().clear().putBoolean("Etkin",true).putBoolean("SesEtkin",true).putBoolean("TitreSimEtkin",true).putBoolean("RozetEtkin",true).apply();susturmalar.edit().clear().apply();durum.edit().clear().apply();}
  public void sesAyarla(boolean enabled){ayarlar.edit().putBoolean("SesEtkin",enabled).apply();}
  public void titresimAyarla(boolean enabled){ayarlar.edit().putBoolean("TitreSimEtkin",enabled).apply();}
  public void sessizSaatAyarla(boolean enabled,String start,String end){ayarlar.edit().putBoolean("SessizSaatEtkin",enabled).putString("SessizBaslangic",start==null?"22:00":start).putString("SessizBitis",end==null?"08:00":end).apply();}
  private boolean sessizSaatMi(){
    if(!ayarlar.getBoolean("SessizSaatEtkin",false))return false;
    int now=dakika(Calendar.getInstance().get(Calendar.HOUR_OF_DAY),Calendar.getInstance().get(Calendar.MINUTE));
    int start=saatDakika(ayarlar.getString("SessizBaslangic","22:00")),end=saatDakika(ayarlar.getString("SessizBitis","08:00"));
    if(start<0||end<0||start==end)return false;
    return start<end?(now>=start&&now<end):(now>=start||now<end);
  }
  private int dakika(int h,int m){return h*60+m;}
  private int saatDakika(String value){try{String[] p=value.split(":");int h=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]);if(h<0||h>23||m<0||m>59)return -1;return h*60+m;}catch(Exception e){return -1;}}
  public void kategoriAyarla(String category,boolean enabled){if(category!=null)ayarlar.edit().putBoolean("Kategori_"+category,enabled).apply();}
  public void hizliYanitEkle(String value){
    if(value==null)return;String v=value.trim();if(v.isEmpty()||v.length()>500)return;
    JSONArray a=hizliYanitlariOku();for(int i=0;i<a.length();i++)if(v.equalsIgnoreCase(a.optString(i,"")))return;
    if(a.length()>=20)return;a.put(v);hizliYanitlar.edit().putString("Liste",a.toString()).apply();
  }
  public void hizliYanitSil(String value){if(value==null)return;JSONArray old=hizliYanitlariOku(),next=new JSONArray();for(int i=0;i<old.length();i++){String v=old.optString(i,"");if(!v.equalsIgnoreCase(value.trim()))next.put(v);}hizliYanitlar.edit().putString("Liste",next.toString()).apply();}
  public void hizliYanitlariTemizle(){hizliYanitlar.edit().remove("Liste").apply();}
  public String hizliYanitlariMetinOlarakGetir(){JSONArray a=hizliYanitlariOku();StringBuilder b=new StringBuilder();for(int i=0;i<a.length();i++){if(i>0)b.append("\n");b.append(a.optString(i,""));}return b.toString();}
  private JSONArray hizliYanitlariOku(){try{return new JSONArray(hizliYanitlar.getString("Liste","[]"));}catch(Exception e){return new JSONArray();}}
  private String[] hizliYanitDizisi(){JSONArray a=hizliYanitlariOku();String[] out=new String[a.length()];for(int i=0;i<a.length();i++)out[i]=a.optString(i,"");return out;}

  public void islemSonucunuBildir(String id,String action,boolean success){if(dinleyici!=null)dinleyici.islemSonucu(id,action,success);}
  public void aktifSohbetAyarla(String account,String chat,boolean active){durum.edit().putString("AktifSohbet",active?(account+"|"+chat):"").apply();}
  public void cevrimiciAyarla(boolean online){durum.edit().putBoolean("Cevrimici",online).apply();}
  public void oncelikliSohbetAyarla(String account,String chat,boolean priority){String key="Oncelikli|"+account.length()+":"+account+"|"+chat.length()+":"+chat;ayarlar.edit().putBoolean(key,priority).apply();}
  public void okunmamisSayisiniGuncelle(String account,String chat,int count){
    if(account==null||chat==null||account.isEmpty()||chat.isEmpty())return;
    int safe=Math.max(0,count);
    durum.edit().putInt("Okunmamis|"+account.length()+":"+account+"|"+chat.length()+":"+chat,safe).apply();
    if(safe==0){
      JSONObject packet=new JSONObject();try{packet.put("HesapID",account);packet.put("SohbetID",chat);}catch(Exception ignored){}
      String tag=bildirimEtiketi("",packet);
      NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm!=null)nm.cancel(tag,1);
      db.getWritableDatabase().execSQL("UPDATE bildirimler SET aktif=0,kapatma=? WHERE etiket=?",new Object[]{System.currentTimeMillis(),tag});
    }
  }
  public void sustur(String account,String type,String target,long minutes){
    if(account==null||account.isEmpty()||target==null||target.isEmpty())return;
    String key=account+"|"+type+"|"+target;long until=minutes<=0?0:System.currentTimeMillis()+minutes*60000L;
    JSONObject entry=new JSONObject();try{entry.put("until",until);entry.put("previous",susturmalar.getString(key,""));}catch(Exception ignored){}
    susturmalar.edit().putString(key,entry.toString()).apply();
  }
  private String hedefTuruNormalize(String type){String t=type==null?"":type.toLowerCase(Locale.ROOT);if(t.equals("kisi")||t.equals("kişi")||t.equals("person"))return "kisi";if(t.equals("grup")||t.equals("group"))return "grup";return "sohbet";}
  public void susturmayiKaldir(String account,String type,String target){if(account!=null&&type!=null&&target!=null)susturmalar.edit().remove(account+"|"+hedefTuruNormalize(type)+"|"+target).apply();}
  private boolean susturulmusMu(String account,String type,String target){
    String key=account+"|"+type+"|"+target,value=susturmalar.getString(key,"");if(value.isEmpty())return false;
    try{JSONObject o=new JSONObject(value);long until=o.optLong("until",0);if(until==0||until>System.currentTimeMillis())return true;String previous=o.optString("previous","");if(previous.isEmpty())susturmalar.edit().remove(key).apply();else susturmalar.edit().putString(key,previous).apply();return susturulmusMu(account,type,target);}catch(Exception e){susturmalar.edit().remove(key).apply();return false;}
  }

  private void kayitDismiss(String id,String tag){
    db.getWritableDatabase().execSQL("UPDATE bildirimler SET aktif=0,kapatma=? WHERE etiket=? AND aktif=1",new Object[]{System.currentTimeMillis(),tag});
    if(dinleyici!=null)dinleyici.kapatildi(id);
  }
  private void eylemiIsle(Context c,Intent i){eylemiIsle(c,i,true);}
  private void eylemiIsle(Context c,Intent i,boolean launchApp){
    String id=i.getStringExtra(EXTRA_ID);if(id==null||id.isEmpty())return;
    String action=i.getAction();JSONObject row=kayitGetir(id);if(row==null)return;
    JSONObject packet=row.optJSONObject("veri");if(packet==null)packet=new JSONObject();
    String name=actionAdi(action);
    try{packet.put("EylemAdi",name);packet.put("BildirimKimligi",id);}
    catch(Exception ignored){}
    if(ACTION_REPLY.equals(action)||ACTION_QUICK_REPLY.equals(action)){
      Bundle results=Build.VERSION.SDK_INT>=20?android.app.RemoteInput.getResultsFromIntent(i):null;
      CharSequence reply=results==null?null:results.getCharSequence(REPLY_KEY);
      String value=reply==null?"":reply.toString().trim();
      if(value.isEmpty()){
        if(dinleyici!=null){dinleyici.eylemSecildi(id,ACTION_QUICK_REPLY.equals(action)?"HizliYanit":"Cevapla");dinleyici.islemSonucu(id,ACTION_QUICK_REPLY.equals(action)?"HizliYanit":"Cevapla",false);}
        if(launchApp)uygulamayiAc(c);return;
      }
      boolean quick=ACTION_QUICK_REPLY.equals(action);JSONArray saved=hizliYanitlariOku();for(int n=0;n<saved.length();n++)if(value.equals(saved.optString(n,""))){quick=true;break;}
      if(dinleyici!=null)dinleyici.cevapAlindi(id,value,quick);
      return;
    }
    if(ACTION_IMPORTANT.equals(action)){
      String account=packet.optString("HesapID",""),chat=packet.optString("SohbetID",""),type=packet.optString("SohbetTuru","ozel");
      boolean important=!onemliSohbetMi(packet);sohbetOneminiAyarla(account,chat,type,important);
      guncelle(id,row.optString("baslik",""),row.optString("icerik",""),row.optInt("oncelik",5),packet);
      if(dinleyici!=null){dinleyici.onemDurumuDegisti(id,important);dinleyici.islemSonucu(id,"Onem",true);}
      return;
    }
    if(ACTION_MUTE.equals(action)){
      String account=packet.optString("HesapID",""),chat=packet.optString("SohbetID","");
      String type=packet.optString("SohbetTuru","ozel").equalsIgnoreCase("grup")?"grup":"sohbet";
      long minutes=packet.optLong("SusturmaDakikasi",120);
      if(!account.isEmpty()&&!chat.isEmpty()){sustur(account,type,chat,minutes);if(dinleyici!=null){dinleyici.eylemSecildi(id,"SessizeAl");dinleyici.sessizeAlindi(id,account,chat);dinleyici.islemSonucu(id,"Sustur",true);}}
      else if(dinleyici!=null)dinleyici.islemSonucu(id,"Sustur",false);
      return;
    }
    if(ACTION_TAP.equals(action)){if(dinleyici!=null)dinleyici.tiklandi(id);if(launchApp)uygulamayiAc(c);return;}
    if(dinleyici!=null)dinleyici.eylemSecildi(id,name);
    if(ACTION_READ.equals(action)){
      String account=packet.optString("HesapID",""),chat=packet.optString("SohbetID","");
      if(!account.isEmpty()&&!chat.isEmpty())okunmamisSayisiniGuncelle(account,chat,0);
      if(dinleyici!=null)dinleyici.islemSonucu(id,"Okundu",true);
      if(launchApp)uygulamayiAc(c);return;
    }
    if((ACTION_REPLY.equals(action)||ACTION_QUICK_REPLY.equals(action)||ACTION_PROFILE.equals(action))&&launchApp)uygulamayiAc(c);
  }
  private String actionAdi(String action){if(ACTION_IMPORTANT.equals(action))return "Onem";if(ACTION_QUICK_REPLY.equals(action))return "HizliYanit";if(ACTION_REPLY.equals(action))return "Cevapla";if(ACTION_READ.equals(action))return "Okundu";if(ACTION_MUTE.equals(action))return "Sustur";if(ACTION_PROFILE.equals(action))return "Profil";return "Ac";}
  private void uygulamayiAc(Context c){
    try{Intent launch=c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());if(launch!=null){launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);c.startActivity(launch);}}catch(Exception e){android.util.Log.e("HaydutlarChat","Bildirim eylemi icin uygulama acilamadi",e);}
  }
  private void pendingEkle(Context c,Intent i,boolean dismiss){
    synchronized(KUYRUK_KILIDI){try{
      android.content.SharedPreferences p=c.getSharedPreferences("haydutlar_bildirim_v2_bekleyen",Context.MODE_PRIVATE);
      JSONArray a=new JSONArray(p.getString("Kuyruk","[]"));JSONObject x=new JSONObject();
      x.put("id",i.getStringExtra(EXTRA_ID));x.put("tag",i.getStringExtra(EXTRA_TAG));x.put("action",i.getAction());x.put("dismiss",dismiss);
      Bundle r=android.app.RemoteInput.getResultsFromIntent(i);if(r!=null){CharSequence q=r.getCharSequence(REPLY_KEY);if(q!=null)x.put("reply",q.toString());}
      a.put(x);p.edit().putString("Kuyruk",a.toString()).apply();
    }catch(Exception e){android.util.Log.e("HaydutlarChat","Bekleyen bildirim eylemi saklanamadi",e);}}
  }
  public void bekleyenleriIsle(){
    android.content.SharedPreferences p=context.getSharedPreferences("haydutlar_bildirim_v2_bekleyen",Context.MODE_PRIVATE);
    String raw=p.getString("Kuyruk","[]");p.edit().remove("Kuyruk").apply();
    try{JSONArray a=new JSONArray(raw);for(int n=0;n<a.length();n++){JSONObject x=a.optJSONObject(n);if(x==null)continue;String id=x.optString("id","");if(x.optBoolean("dismiss",false)){kayitDismiss(id,x.optString("tag",""));continue;}Intent i=new Intent(context,ActionReceiver.class);i.setAction(x.optString("action",""));i.putExtra(EXTRA_ID,id);if(x.has("reply")){Bundle b=new Bundle();b.putCharSequence(REPLY_KEY,x.optString("reply",""));android.app.RemoteInput.addResultsToIntent(new android.app.RemoteInput[]{new android.app.RemoteInput.Builder(REPLY_KEY).build()},i,b);}eylemiIsle(context,i,false);}}catch(Exception e){android.util.Log.e("HaydutlarChat","Bekleyen bildirim eylemleri okunamadi",e);}
  }

  private void bildirimiIptalEt(String id){
    JSONObject row=kayitGetir(id);if(row==null)return;
    String tag=row.optString("etiket","");
    NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
    if(nm!=null&&!tag.isEmpty())nm.cancel(tag,1);
    aktifDurum(id,false);
  }

  public static void otomatikYedeklemeBildirimi(Context c,int legacyId,String title,String message){
    try{
      BildirimMotoru motor=etkinMotor;
      if(motor==null)motor=new BildirimMotoru(c,null);
      android.content.SharedPreferences state=c.getSharedPreferences("haydutlar_bildirim_v2_backup",Context.MODE_PRIVATE);
      String current=state.getString("OtomatikYedeklemeBildirimKimligi","");
      boolean yeniIslem=(legacyId==74111||current.isEmpty());
      if(yeniIslem){
        if(legacyId==74111&&!current.isEmpty())motor.bildirimiIptalEt(current);
        current=motor.yeniKimlik();
        if(current.isEmpty())return;
        state.edit().putString("OtomatikYedeklemeBildirimKimligi",current).apply();
      }
      JSONObject packet=new JSONObject();
      packet.put("Kategori","Yedekleme");
      packet.put("Kaynak","OtomatikYedekleme");
      packet.put("SistemIslemID",legacyId);
      if(yeniIslem)motor.goster(current,title,message,5,"","", "",packet);
      else{
        JSONObject row=motor.kayitGetir(current);
        if(row==null||row.optString("baslik","").isEmpty())motor.goster(current,title,message,5,"","", "",packet);
        else motor.guncelle(current,title,message,5,packet);
      }
      NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
      if(nm!=null){nm.cancel(74111);nm.cancel(74112);nm.cancel(74113);}
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Yeni motorla otomatik yedek bildirimi gosterilemedi",e);}
  }

  private void hata(String id,String code,String description){if(dinleyici!=null)dinleyici.gonderilemedi(id,code,description==null?"Bilinmeyen hata":description);}
  public static final class ActionReceiver extends BroadcastReceiver {
    public void onReceive(Context c,Intent i){BildirimMotoru m=etkinMotor;if(m!=null&&m.dinleyici!=null){m.eylemiIsle(c,i);return;}BildirimMotoru temp=new BildirimMotoru(c,null);temp.pendingEkle(c,i,false);String a=i.getAction();if(!ACTION_MUTE.equals(a))temp.uygulamayiAc(c);}
  }
  public static final class DismissReceiver extends BroadcastReceiver {
    public void onReceive(Context c,Intent i){BildirimMotoru m=etkinMotor;if(m!=null&&m.dinleyici!=null){m.kayitDismiss(i.getStringExtra(EXTRA_ID),i.getStringExtra(EXTRA_TAG));return;}BildirimMotoru temp=new BildirimMotoru(c,null);temp.pendingEkle(c,i,true);}
  }
}
