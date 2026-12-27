package com.haydutlar.chat.asilsurum;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.Manifest;
import android.content.pm.PackageManager;
import com.google.appinventor.components.annotations.*;
import com.google.appinventor.components.annotations.Extension;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.*;
import com.google.appinventor.components.runtime.util.YailList;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

@Extension(description = "Haydutlar Chat Sohbet Asil Surum - resim secme ve kamera")
@DesignerComponent(version = 1, description = "Haydutlar Chat Sohbet Asil Surum - resim secme ve kamera", category = ComponentCategory.EXTENSION, nonVisible = true)
@SimpleObject(external = true)
@UsesPermissions(permissionNames = "android.permission.WRITE_EXTERNAL_STORAGE")
// Android 5.0 (API 21) ve sonrasi icin ortak secici/kamera bileseni.
// Manifest dosyasi, Rush derlemesinin zorunlu girdisidir.
public class HaydutlarChatAsilSurum extends AndroidNonvisibleComponent implements ActivityResultListener {
  private final Context context;
  private final int SECIM_KODU;
  private final int KAMERA_KODU;
  private Uri bekleyenKameraUri;
  private final ArrayList<Uri> kameraListesi = new ArrayList<Uri>();

  public HaydutlarChatAsilSurum(ComponentContainer container) {
    super(container.$form());
    context = container.$context();
    SECIM_KODU = form.registerForActivityResult(this);
    KAMERA_KODU = form.registerForActivityResult(this);
  }

  @SimpleFunction(description = "Telefonun galeri veya dosya secicisini acar. Tekli ve coklu secimi secilen resim sayisina gore otomatik belirler.")
  public void ResimSec() {
    if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 29 &&
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
      form.askPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, new PermissionResultHandler() {
        @Override public void HandlePermissionResponse(String permission, boolean granted) {
          if (granted) resimSeciciyiAc();
          else kayitHatasi("Secilen fotograflari Haydutlar klasorune kopyalamak icin depolama izni verilmedi.");
        }
      });
      return;
    }
    resimSeciciyiAc();
  }

  private void resimSeciciyiAc() {
    try {
      Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("image/*");
      i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
      form.startActivityForResult(i, SECIM_KODU);
    } catch (Exception e) {
      kayitHatasi("Resim secici acilamadi: " + hata(e));
    }
  }

  @SimpleFunction(description = "Kamerayi acar. Her cekimden sonra ayni blogu yeniden cagirarak baska fotograf ekleyebilirsin. Cekimler onaylanana kadar liste halinde tutulur.")
  public void KamerayiBaslat() {
    if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 29 &&
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
      form.askPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, new PermissionResultHandler() {
        @Override public void HandlePermissionResponse(String permission, boolean granted) {
          if (granted) kamerayiIzinSonrasiBaslat();
          else kayitHatasi("Fotografi ortak klasore kaydetmek icin depolama izni verilmedi.");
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
        kayitHatasi("Cihazda kullanilabilir kamera uygulamasi bulunamadi.");
        return;
      }
      bekleyenKameraUri = yeniKameraDosyasi();
      if (bekleyenKameraUri == null) {
        kayitHatasi("Kamera icin kayit dosyasi olusturulamadi.");
        return;
      }
      kamera.putExtra(MediaStore.EXTRA_OUTPUT, bekleyenKameraUri);
      kamera.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
      form.startActivityForResult(kamera, KAMERA_KODU);
    } catch (Exception e) {
      kayitHatasi("Kamera baslatilamadi: " + hata(e));
    }
  }

  @SimpleFunction(description = "Bekleyen kamera cekimlerini onaylar ve fotograf URI listesini normal Kodular listesi olarak verir.")
  public void KameraCekimleriniOnayla() {
    ArrayList<String> liste = new ArrayList<String>();
    for (Uri u : kameraListesi) {
      try {
        if (Build.VERSION.SDK_INT >= 29) {
          ContentValues values = new ContentValues();
          values.put(MediaStore.Images.Media.IS_PENDING, 0);
          context.getContentResolver().update(u, values, null, null);
        }
        liste.add(u.toString());
      } catch (Exception e) { kayitHatasi("Kamera fotografi onaylanamadi: " + hata(e)); }
    }
    KameraIslemiTamamlandi(liste.size(), YailList.makeList(liste));
    kameraListesi.clear();
  }

  @SimpleFunction(description = "Onaylanmamis kamera cekimlerini iptal eder ve olusturulan fotograf dosyalarini siler.")
  public void KameraCekimleriniIptalEt() {
    for (Uri u : kameraListesi) {
      try { context.getContentResolver().delete(u, null, null); } catch(Exception ignored) {}
    }
    if (bekleyenKameraUri != null) {
      try { context.getContentResolver().delete(bekleyenKameraUri, null, null); } catch(Exception ignored) {}
    }
    kameraListesi.clear();
    bekleyenKameraUri = null;
    KameraIslemiTamamlandi(0, YailList.makeList(new ArrayList<String>()));
  }

  @Override
  public void resultReturned(int requestCode, int resultCode, Intent data) {
    if (requestCode == SECIM_KODU) {
      if (resultCode != Activity.RESULT_OK || data == null) {
        kayitHatasi("Resim secimi kullanici tarafindan iptal edildi.");
        return;
      }
      try {
        ArrayList<String> secilen = new ArrayList<String>();
        if (data.getClipData() != null) {
          for (int n=0; n<data.getClipData().getItemCount(); n++) {
            Uri u = data.getClipData().getItemAt(n).getUri();
            try { context.getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
            secilen.add(u.toString());
          }
        } else if (data.getData() != null) {
          Uri u = data.getData();
          try { context.getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
          secilen.add(u.toString());
        }
        String tur = secilen.size() == 1 ? "Tekli" : "Coklu";
        ResimSecimiTamamlandi(tur, secilen.size(), YailList.makeList(secilen));
      } catch (Exception e) { kayitHatasi("Resim secimi tamamlanamadi: " + hata(e)); }
    } else if (requestCode == KAMERA_KODU) {
      if (resultCode != Activity.RESULT_OK || bekleyenKameraUri == null) {
        if (bekleyenKameraUri != null) try { context.getContentResolver().delete(bekleyenKameraUri,null,null); } catch(Exception ignored) {}
        bekleyenKameraUri = null;
        kayitHatasi("Fotograf cekimi iptal edildi veya tamamlanamadi.");
        return;
      }
      try {
        kameraListesi.add(bekleyenKameraUri);
        KameraOnizlemeHazir(bekleyenKameraUri.toString(), dosyaAdiniGetir(bekleyenKameraUri), kameraListesi.size());
        bekleyenKameraUri = null;
      } catch (Exception e) {
        kayitHatasi("Cekilen fotograf okunamadi: " + hata(e));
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

  private Uri kopyalaHaydutlarKlasorune(Uri kaynak) throws Exception {
    String kaynakAdi = "Fotograf.jpg";
    Cursor adCursor = context.getContentResolver().query(kaynak, null, null, null, null);
    if (adCursor != null) {
      try {
        if (adCursor.moveToFirst()) {
          int ix = adCursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
          if (ix >= 0 && adCursor.getString(ix) != null) kaynakAdi = adCursor.getString(ix);
        }
      } finally { adCursor.close(); }
    }
    String temizAd = kaynakAdi.replaceAll("[^A-Za-z0-9._-]", "_");
    if (temizAd.length() > 80) temizAd = temizAd.substring(0, 80);
    String ad = "Haydutlar_" + System.currentTimeMillis() + "_" + temizAd;
    ContentValues values = new ContentValues();
    values.put(MediaStore.Images.Media.DISPLAY_NAME, ad);
    String mime = context.getContentResolver().getType(kaynak);
    values.put(MediaStore.Images.Media.MIME_TYPE, mime == null ? "image/jpeg" : mime);
    if (Build.VERSION.SDK_INT >= 29) {
      values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar");
    } else {
      java.io.File dir = new java.io.File(Environment.getExternalStorageDirectory(), "Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar");
      if (!dir.exists() && !dir.mkdirs()) throw new IOException("Haydutlar fotograf klasoru olusturulamadi");
      values.put(MediaStore.Images.Media.DATA, new java.io.File(dir, ad).getAbsolutePath());
    }
    Uri hedef = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
    if (hedef == null) throw new IOException("Fotograf hedef kaydi olusturulamadi");
    boolean basarili = false;
    try {
      InputStream in = context.getContentResolver().openInputStream(kaynak);
      OutputStream out = context.getContentResolver().openOutputStream(hedef, "w");
      if (in == null || out == null) throw new IOException("Fotograf akisi acilamadi");
      try {
        byte[] buffer = new byte[16384];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        out.flush();
      } finally {
        try { in.close(); } catch (Exception ignored) {}
        try { out.close(); } catch (Exception ignored) {}
      }
      basarili = true;
      return hedef;
    } finally {
      if (!basarili) try { context.getContentResolver().delete(hedef, null, null); } catch (Exception ignored) {}
    }
  }

  private String dosyaAdiniGetir(Uri uri) {
    Cursor c = null;
    try {
      c = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
      if (c != null && c.moveToFirst()) {
        int ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
        if (ix >= 0 && c.getString(ix) != null) return c.getString(ix);
      }
    } catch (Exception ignored) {
    } finally { if (c != null) c.close(); }
    return "Fotograf";
  }

  @SimpleFunction(description = "Sohbet uygulamasi gonderimin basarili oldugunu bildirdikten sonra fotografi Haydutlar fotograf klasorune kaydeder.")
  public void GonderilenFotografiKaydet(String fotografURI) {
    if (fotografURI == null || fotografURI.trim().isEmpty()) return;
    Uri kaynak = Uri.parse(fotografURI);
    Uri hedef = null;
    try {
      String temizAd = dosyaAdiniGetir(kaynak).replaceAll("[^A-Za-z0-9._-]", "_");
      if (temizAd.length() > 80) temizAd = temizAd.substring(0, 80);
      String ad = "Haydutlar_Gonderilen_" + System.currentTimeMillis() + "_" + temizAd;
      ContentValues values = new ContentValues();
      values.put(MediaStore.Images.Media.DISPLAY_NAME, ad);
      String mime = context.getContentResolver().getType(kaynak);
      values.put(MediaStore.Images.Media.MIME_TYPE, mime == null ? "image/jpeg" : mime);
      if (Build.VERSION.SDK_INT >= 29) {
        values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar");
        values.put(MediaStore.Images.Media.IS_PENDING, 1);
      } else {
        java.io.File dir = new java.io.File(Environment.getExternalStorageDirectory(), "Haydutlar/Haydutlar Chat Sohbet/Cekilen Fotograflar");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Fotograf klasoru olusturulamadi");
        values.put(MediaStore.Images.Media.DATA, new java.io.File(dir, ad).getAbsolutePath());
      }
      hedef = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
      if (hedef == null) throw new IOException("Hedef fotograf kaydi olusturulamadi");
      InputStream in = context.getContentResolver().openInputStream(kaynak);
      OutputStream out = context.getContentResolver().openOutputStream(hedef, "w");
      if (in == null || out == null) throw new IOException("Fotograf akisina erisilemedi");
      try {
        byte[] buffer = new byte[16384]; int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        out.flush();
      } finally {
        try { in.close(); } catch (Exception ignored) {}
        try { out.close(); } catch (Exception ignored) {}
      }
      if (Build.VERSION.SDK_INT >= 29) {
        ContentValues done = new ContentValues();
        done.put(MediaStore.Images.Media.IS_PENDING, 0);
        context.getContentResolver().update(hedef, done, null, null);
      }
    } catch (Exception e) {
      if (hedef != null) try { context.getContentResolver().delete(hedef, null, null); } catch (Exception ignored) {}
      kayitHatasi("Gonderilen fotograf kaydedilemedi: " + hata(e));
    }
  }

  private void kayitHatasi(String mesaj) {
    android.util.Log.e("HaydutlarChatAsilSurum", mesaj == null ? "Bilinmeyen resim islemi hatasi" : mesaj);
  }

  private String hata(Exception e) {
    String m=e.getMessage();
    return m == null || m.trim().isEmpty() ? e.getClass().getSimpleName() : m;
  }

  @SimpleEvent(description = "Galeri secimi tamamlandiginda calisir. Resim URI degerleri normal Kodular listesi olarak verilir.")
  public void ResimSecimiTamamlandi(String secimTuru, int resimSayisi, YailList resimListesi) {
    EventDispatcher.dispatchEvent(this, "ResimSecimiTamamlandi", secimTuru, resimSayisi, resimListesi);
  }

  @SimpleEvent(description = "Her kamera cekiminden sonra onizleme hazir oldugunda calisir. URI, dosya adi ve cekim sayisi ayri degerlerdir.")
  public void KameraOnizlemeHazir(String onizlemeURI, String dosyaAdi, int toplamCekim) {
    EventDispatcher.dispatchEvent(this, "KameraOnizlemeHazir", onizlemeURI, dosyaAdi, toplamCekim);
  }

  @SimpleEvent(description = "Kamera cekimleri onaylandiginda veya iptal edildiginde calisir. Fotograf URI degerleri normal Kodular listeleridir.")
  public void KameraIslemiTamamlandi(int fotografSayisi, YailList fotografListesi) {
    EventDispatcher.dispatchEvent(this, "KameraIslemiTamamlandi", fotografSayisi, fotografListesi);
  }
}
