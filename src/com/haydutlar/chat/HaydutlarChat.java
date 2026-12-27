package com.haydutlar.chat;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.location.Location;
import android.location.LocationManager;
import android.Manifest;
import android.content.pm.PackageManager;
import com.google.appinventor.components.annotations.*;
import com.google.appinventor.components.annotations.Extension;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

@Extension(description = "Haydutlar Chat Sohbet Asil Surum - resim secme ve kamera", icon = "images/extension.png")
@DesignerComponent(version = 1, description = "Haydutlar Chat Sohbet Asil Surum - resim secme ve kamera", category = ComponentCategory.EXTENSION, nonVisible = true, iconName = "images/extension.png")
@SimpleObject(external = true)
@UsesPermissions(permissionNames = "android.permission.WRITE_EXTERNAL_STORAGE, android.permission.ACCESS_COARSE_LOCATION, android.permission.ACCESS_FINE_LOCATION")
// Android 5.0 (API 21) ve sonrasi icin ortak secici/kamera bileseni.
// Manifest dosyasi, Rush derlemesinin zorunlu girdisidir.
public class HaydutlarChat extends AndroidNonvisibleComponent implements ActivityResultListener {
  private final Context context;
  private final int SECIM_KODU;
  private final int KAMERA_KODU;
  private Uri bekleyenKameraUri;
  private final ArrayList<JSONObject> kameraListesi = new ArrayList<JSONObject>();

  public HaydutlarChat(ComponentContainer container) {
    super(container.$form());
    context = container.$context();
    SECIM_KODU = form.registerForActivityResult(this);
    KAMERA_KODU = form.registerForActivityResult(this);
  }

  @SimpleFunction(description = "Telefonun galeri veya dosya secicisini acar. Tekli ve coklu secimi secilen resim sayisina gore otomatik belirler.")
  public void ResimSec() {
    try {
      Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("image/*");
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
      form.startActivityForResult(i, SECIM_KODU);
    } catch (Exception e) {
      ResimIslemHatasi("Resim secici acilamadi: " + hata(e));
    }
  }

  @SimpleFunction(description = "Kamerayi acar. Her cekimden sonra ayni blogu yeniden cagirarak baska fotograf ekleyebilirsin. Cekimler onaylanana kadar liste halinde tutulur.")
  public void KamerayiBaslat() {
    if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 29 &&
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
      form.askPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, new PermissionResultHandler() {
        @Override public void HandlePermissionResponse(String permission, boolean granted) {
          if (granted) kamerayiIzinSonrasiBaslat();
          else ResimIslemHatasi("Fotografi ortak klasore kaydetmek icin depolama izni verilmedi.");
        }
      });
      return;
    }
    kamerayiIzinSonrasiBaslat();
  }

  private void kamerayiIzinSonrasiBaslat() {
    try {
      Intent kamera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
      if (kamera.resolveActivity(context.getPackageManager()) == null) {
        ResimIslemHatasi("Cihazda kullanilabilir kamera uygulamasi bulunamadi.");
        return;
      }
      bekleyenKameraUri = yeniKameraDosyasi();
      if (bekleyenKameraUri == null) {
        ResimIslemHatasi("Kamera icin kayit dosyasi olusturulamadi.");
        return;
      }
      kamera.putExtra(MediaStore.EXTRA_OUTPUT, bekleyenKameraUri);
      kamera.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
      form.startActivityForResult(kamera, KAMERA_KODU);
    } catch (Exception e) {
      ResimIslemHatasi("Kamera baslatilamadi: " + hata(e));
    }
  }

  @SimpleFunction(description = "Onizlemesi hazirlanan cekimleri onaylar ve tum fotograf bilgilerini tek olayda verir.")
  public void KameraCekimleriniOnayla() {
    try {
      JSONArray liste = new JSONArray();
      for (JSONObject j : kameraListesi) liste.put(j);
      KameraIslemiTamamlandi(kameraListesi.size(), liste.toString());
      kameraListesi.clear();
    } catch (Exception e) {
      ResimIslemHatasi("Kamera cekimleri onaylanamadi: " + hata(e));
    }
  }

  @SimpleFunction(description = "Onaylanmamis kamera cekimlerini iptal eder ve olusturulan fotograf dosyalarini siler.")
  public void KameraCekimleriniIptalEt() {
    for (JSONObject j : kameraListesi) {
      try { String u=j.optString("uri",""); if(!u.isEmpty()) context.getContentResolver().delete(Uri.parse(u), null, null); } catch(Exception ignored) {}
    }
    if (bekleyenKameraUri != null) {
      try { context.getContentResolver().delete(bekleyenKameraUri, null, null); } catch(Exception ignored) {}
    }
    kameraListesi.clear();
    bekleyenKameraUri = null;
    KameraIslemiTamamlandi(0, "[]");
  }

  @Override
  public void resultReturned(int requestCode, int resultCode, Intent data) {
    if (requestCode == SECIM_KODU) {
      if (resultCode != Activity.RESULT_OK || data == null) {
        ResimIslemHatasi("Resim secimi kullanici tarafindan iptal edildi.");
        return;
      }
      try {
        ArrayList<Uri> secilen = new ArrayList<Uri>();
        if (data.getClipData() != null) {
          for (int n=0; n<data.getClipData().getItemCount(); n++) secilen.add(data.getClipData().getItemAt(n).getUri());
        } else if (data.getData() != null) secilen.add(data.getData());
        JSONArray liste = new JSONArray();
        for (Uri u : secilen) liste.put(resimBilgisi(u, "Secilen resim"));
        String tur = secilen.size() == 1 ? "Tekli" : "Coklu";
        ResimSecimiTamamlandi(tur, secilen.size(), liste.toString());
      } catch (Exception e) {
        ResimIslemHatasi("Secilen resim bilgileri okunamadi: " + hata(e));
      }
    } else if (requestCode == KAMERA_KODU) {
      if (resultCode != Activity.RESULT_OK || bekleyenKameraUri == null) {
        if (bekleyenKameraUri != null) try { context.getContentResolver().delete(bekleyenKameraUri,null,null); } catch(Exception ignored) {}
        bekleyenKameraUri = null;
        ResimIslemHatasi("Fotograf cekimi iptal edildi veya tamamlanamadi.");
        return;
      }
      try {
        if (Build.VERSION.SDK_INT >= 29) { ContentValues tamam = new ContentValues(); tamam.put(MediaStore.Images.Media.IS_PENDING, 0); context.getContentResolver().update(bekleyenKameraUri, tamam, null, null); }
        JSONObject bilgi = resimBilgisi(bekleyenKameraUri, "Kamera cekim zamani");
        kameraListesi.add(bilgi);
        KameraOnizlemeHazir(bekleyenKameraUri.toString(), bilgi.optString("dosyaAdi",""), kameraListesi.size(), bilgi.toString());
        bekleyenKameraUri = null;
      } catch (Exception e) {
        ResimIslemHatasi("Cekilen fotograf okunamadi: " + hata(e));
      }
    }
  }

  private Uri yeniKameraDosyasi() throws Exception {
    String ad = "Haydutlar_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg";
    ContentValues v = new ContentValues();
    v.put(MediaStore.Images.Media.DISPLAY_NAME, ad);
    v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
    if (Build.VERSION.SDK_INT >= 29) {
      v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar");
      v.put(MediaStore.Images.Media.IS_PENDING, 1);
    } else {
      java.io.File dir = new java.io.File(Environment.getExternalStorageDirectory(), "Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar");
      if (!dir.exists() && !dir.mkdirs()) throw new IOException("Fotograf klasoru olusturulamadi");
      v.put(MediaStore.Images.Media.DATA, new java.io.File(dir, ad).getAbsolutePath());
    }
    Uri u = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
    if (u == null) throw new IOException("Medya kaydi olusturulamadi");
    return u;
  }

  private JSONObject resimBilgisi(Uri uri, String tarihKaynakNotu) throws Exception {
    JSONObject j = new JSONObject();
    String ad = "Resim";
    String mime = context.getContentResolver().getType(uri);
    long boyut = -1;
    long tarih = 0;
    String yol = "";
    Cursor c = context.getContentResolver().query(uri, null, null, null, null);
    if (c != null) {
      try {
        if (c.moveToFirst()) {
          int ni=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
          int si=c.getColumnIndex(OpenableColumns.SIZE);
          if(ni>=0) ad=c.getString(ni);
          if(si>=0 && !c.isNull(si)) boyut=c.getLong(si);
          int di=c.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN);
          if(di>=0 && !c.isNull(di)) tarih=c.getLong(di);
          int data=c.getColumnIndex(MediaStore.Images.Media.DATA);
          if(data>=0 && !c.isNull(data)) yol=c.getString(data);
        }
      } finally { c.close(); }
    }
    if (mime == null) mime = "image/*";
    boolean tarihSaglayicidan = tarih > 0;
    if (tarih <= 0) tarih = System.currentTimeMillis();
    j.put("uri", uri.toString());
    j.put("dosyaYolu", yol);
    j.put("dosyaAdi", ad);
    j.put("mimeTuru", mime);
    j.put("boyutBayt", boyut);
    j.put("boyutKB", boyut >= 0 ? boyut / 1024.0 : -1);
    j.put("boyutMB", boyut >= 0 ? boyut / 1048576.0 : -1);
    j.put("tarihSaat", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date(tarih)));
    j.put("tarihKaynak", tarihSaglayicidan ? "Medya saglayicisi" : tarihKaynakNotu);
    j.put("gpsEnlem", JSONObject.NULL);
    j.put("gpsBoylam", JSONObject.NULL);
    j.put("konumHaritaURL", "");
    j.put("konumKaynak", "GPS bilgisi bu surumde okunmadi");
    return j;
  }

  private String hata(Exception e) {
    String m=e.getMessage();
    return m == null || m.trim().isEmpty() ? e.getClass().getSimpleName() : m;
  }

  @SimpleEvent(description = "Galeri veya dosya secimi tamamlandiginda calisir. Resim listesi her resim icin URI, dosya yolu, ad, tur, boyut ve tarih alanlarini JSON dizisi olarak icerir.")
  public void ResimSecimiTamamlandi(String secimTuru, int resimSayisi, String resimListesiJSON) {
    EventDispatcher.dispatchEvent(this, "ResimSecimiTamamlandi", secimTuru, resimSayisi, resimListesiJSON);
  }

  @SimpleEvent(description = "Her kamera cekiminden sonra onizleme hazir oldugunda calisir. OnizlemeURI resim bileseninde kullanilabilir; yeni cekim icin KamerayiBaslat blogunu tekrar cagir.")
  public void KameraOnizlemeHazir(String onizlemeURI, String dosyaAdi, int toplamCekim, String fotografBilgisiJSON) {
    EventDispatcher.dispatchEvent(this, "KameraOnizlemeHazir", onizlemeURI, dosyaAdi, toplamCekim, fotografBilgisiJSON);
  }

  @SimpleEvent(description = "Kamera cekimleri onaylandiginda veya iptal edildiginde calisir. Fotograf listesi JSON dizisidir.")
  public void KameraIslemiTamamlandi(int fotografSayisi, String fotografListesiJSON) {
    EventDispatcher.dispatchEvent(this, "KameraIslemiTamamlandi", fotografSayisi, fotografListesiJSON);
  }

  @SimpleEvent(description = "Resim secme, kamera veya dosya bilgisi islemi basarisiz oldugunda hata aciklamasiyla calisir.")
  public void ResimIslemHatasi(String hataAciklamasi) {
    EventDispatcher.dispatchEvent(this, "ResimIslemHatasi", hataAciklamasi);
  }
}
