package com.haydutlar.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/** Private, persistent storage engine for the four non-image temporary-media flows. */
final class GeciciMedyaDeposu {
  private static final Object KILIT = new Object();
  private static final String PREFS = "haydutlar_gecici_medya_v1";
  private static final String KAYITLAR = "records";
  private static final String[] TURLER = {"Dosya","Ses","Muzik","Video"};

  private GeciciMedyaDeposu() {}

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  static String boyutMetni(long bayt) {
    if (bayt < 0L) bayt = 0L;
    if (bayt < 1024L) return bayt + " B";
    double n = bayt;
    String[] units = {"KB","MB","GB","TB"};
    int i = -1;
    do { n /= 1024.0; i++; } while (n >= 1024.0 && i < units.length - 1);
    return String.format(Locale.ROOT, "%.2f %s", n, units[i]);
  }

  private static String tarihMetni(long zaman) {
    return new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.ROOT).format(new Date(zaman));
  }

  private static boolean turGecerli(String tur) {
    for (String t : TURLER) if (t.equals(tur)) return true;
    return false;
  }

  private static File kokDizini(Context c) throws IOException {
    if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))
      throw new IOException("Ortak depolama bağlı değil veya yazılabilir durumda değil.");
    if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager() && !Environment.isExternalStorageLegacy())
      throw new IOException("ALL_FILES_ACCESS_REQUIRED");
    if (Build.VERSION.SDK_INT == 29 &&
        (c.getApplicationInfo().targetSdkVersion > 29 || !Environment.isExternalStorageLegacy()))
      throw new IOException("ANDROID10_LEGACY_STORAGE_UNAVAILABLE");
    if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 29 &&
        c.checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != android.content.pm.PackageManager.PERMISSION_GRANTED)
      throw new IOException("WRITE_EXTERNAL_STORAGE_REQUIRED");

    File base = Environment.getExternalStorageDirectory();
    File root = new File(base, "HaydutlarChat/GeciciMedya");
    String basePath = base.getCanonicalPath();
    String rootPath = root.getCanonicalPath();
    if (!rootPath.startsWith(basePath + File.separator))
      throw new SecurityException("Geçici medya klasörü ortak depolama kökünün dışına çıkıyor.");
    if (!root.isDirectory() && !root.mkdirs())
      throw new IOException("Geçici medya ana klasörü oluşturulamadı.");
    if (!root.isDirectory() || !root.canRead() || !root.canWrite())
      throw new IOException("Geçici medya ana klasörüne erişilemiyor.");
    return root;
  }

  private static File medyaDizini(Context c, String tur) throws IOException {
    if (!turGecerli(tur)) throw new IOException("Geçersiz geçici medya türü.");
    File root = kokDizini(c);
    File dir = new File(root, tur);
    String rootPath = root.getCanonicalPath();
    String dirPath = dir.getCanonicalPath();
    if (!dirPath.startsWith(rootPath + File.separator))
      throw new SecurityException("Geçici medya hedefi izin verilen klasörün dışına çıkıyor.");
    if (!dir.isDirectory() && !dir.mkdirs())
      throw new IOException("Geçici medya alt klasörü oluşturulamadı: " + tur);
    if (!dir.isDirectory() || !dir.canRead() || !dir.canWrite())
      throw new IOException("Geçici medya alt klasörüne erişilemiyor: " + tur);
    return dir;
  }

  private static String guvenliDosyaAdi(String ad) {
    String value = ad == null ? "" : ad.trim();
    StringBuilder safe = new StringBuilder();
    for (int i=0;i<value.length();i++) {
      char ch=value.charAt(i);
      if (ch=='/' || ch=='\\' || ch==':' || ch=='*' || ch=='?' || ch=='"' ||
          ch=='<' || ch=='>' || ch=='|' || ch<32) safe.append('_');
      else safe.append(ch);
    }
    value=safe.toString();
    while (value.startsWith(".")) value=value.substring(1);
    if (value.length()==0) value="secilen_dosya";
    if (value.length()>140) value=value.substring(value.length()-140);
    return value;
  }

  // Kodular VideoPlayer/Android VideoView paths are more reliable when the
  // stored video filename contains no whitespace. Keep the user's original
  // display name in event metadata; normalize only the temporary copy name.
  private static String videoOynaticiUyumluDosyaAdi(String ad) {
    String value = guvenliDosyaAdi(ad);
    StringBuilder safe = new StringBuilder(value.length());
    for (int i=0;i<value.length();i++) {
      char ch=value.charAt(i);
      if (Character.isWhitespace(ch) || Character.isSpaceChar(ch)) safe.append('_');
      else safe.append(ch);
    }
    return safe.toString();
  }

  // Keep the original video basename (spaces normalized), without the UUID
  // prefix. Add a numeric suffix only when another temp copy already owns it.
  private static String benzersizVideoDosyaAdi(File dir, String ad) {
    String value = videoOynaticiUyumluDosyaAdi(ad);
    int nokta = value.lastIndexOf('.');
    String govde = nokta > 0 ? value.substring(0, nokta) : value;
    String uzanti = nokta > 0 ? value.substring(nokta) : "";
    String aday = value;
    int sira = 2;
    while (new File(dir, aday).exists()) {
      aday = govde + "_" + sira + uzanti;
      sira++;
    }
    return aday;
  }

  private static JSONArray oku(SharedPreferences p) {
    try { return new JSONArray(p.getString(KAYITLAR, "[]")); }
    catch (Exception e) { android.util.Log.e("HaydutlarChat","Geçici medya kayıt kataloğu bozuk.",e); return new JSONArray(); }
  }

  static JSONObject secilenMedyayiKopyala(Context c, Uri kaynak, String tur,
      String dosyaAdi, String mimeTuru, String kaynakUri) throws Exception {
    if (kaynak == null) throw new IOException("Seçilen medya URI boş.");
    synchronized (KILIT) {
      File dir = medyaDizini(c, tur);
      String id = UUID.randomUUID().toString();
      String originalName=guvenliDosyaAdi(dosyaAdi);
      String storedName="Video".equals(tur)?benzersizVideoDosyaAdi(dir,originalName):id + "_" + originalName;
      File hedef = new File(dir, storedName);
      String dirPath = dir.getCanonicalPath();
      if (!hedef.getCanonicalPath().startsWith(dirPath + File.separator))
        throw new SecurityException("Geçici medya dosya yolu hedef klasörün dışına çıkıyor.");

      InputStream in = null;
      FileOutputStream out = null;
      long toplam = 0L;
      boolean tamam = false;
      try {
        in = c.getContentResolver().openInputStream(kaynak);
        if (in == null) throw new IOException("Seçilen kaynak dosya okunamadı.");
        out = new FileOutputStream(hedef, false);
        byte[] buffer = new byte[65536];
        int n;
        while ((n = in.read(buffer)) != -1) {
          if (n == 0) continue;
          if (Long.MAX_VALUE - toplam < n) throw new IOException("Dosya boyutu sayısal sınırı aştı.");
          out.write(buffer, 0, n);
          toplam += n;
        }
        out.flush();
        out.getFD().sync();
        out.close(); out = null;
        if (!hedef.isFile() || hedef.length() != toplam)
          throw new IOException("Geçici medya kopyası boyut doğrulamasından geçemedi.");
        long now = System.currentTimeMillis();
        JSONObject record = new JSONObject();
        record.put("id", id);
        record.put("mediaType", tur);
        record.put("fileName", originalName);
        record.put("storedFileName", hedef.getName());
        record.put("filePath", hedef.getCanonicalPath());
        record.put("sourceUri", kaynakUri == null ? kaynak.toString() : kaynakUri);
        record.put("mimeType", mimeTuru == null ? "application/octet-stream" : mimeTuru);
        record.put("sizeBytes", toplam);
        record.put("createdAt", now);
        record.put("createdAtText", tarihMetni(now));
        record.put("status", "Kullanımda");
        SharedPreferences p = prefs(c);
        JSONArray records = oku(p);
        records.put(record);
        if (!p.edit().putString(KAYITLAR, records.toString()).commit())
          throw new IOException("Geçici medya kaydı kalıcı olarak saklanamadı.");
        tamam = true;
        return new JSONObject(record.toString());
      } finally {
        if (in != null) try { in.close(); } catch (Exception ignored) {}
        if (out != null) try { out.close(); } catch (Exception ignored) {}
        if (!tamam && hedef.exists() && !hedef.delete())
          android.util.Log.w("HaydutlarChat","Başarısız geçici medya kopyası silinemedi: "+hedef.getName());
      }
    }
  }

  static JSONArray kayitlariGetir(Context c) {
    synchronized (KILIT) { return oku(prefs(c)); }
  }

  static boolean durumAyarla(Context c, String id, String durum) {
    if (id == null || id.trim().length() == 0) return false;
    if (!("Kullanımda".equals(durum) || "Yüklendi".equals(durum) ||
          "Tamamlandı".equals(durum) || "Hata".equals(durum))) return false;
    synchronized (KILIT) {
      SharedPreferences p = prefs(c);
      JSONArray old = oku(p), next = new JSONArray();
      boolean found = false;
      try {
        for (int i=0;i<old.length();i++) {
          JSONObject item = old.getJSONObject(i);
          if (id.equals(item.optString("id",""))) { item.put("status", durum); found = true; }
          next.put(item);
        }
        return found && p.edit().putString(KAYITLAR,next.toString()).commit();
      } catch (Exception e) {
        android.util.Log.e("HaydutlarChat","Geçici medya durumu güncellenemedi.",e);
        return false;
      }
    }
  }

  static void secimKopyalariniGeriAl(Context c, java.util.ArrayList<String> ids) {
    if (ids == null || ids.isEmpty()) return;
    synchronized (KILIT) {
      try {
        File root = kokDizini(c);
        SharedPreferences p = prefs(c);
        JSONArray old = oku(p), next = new JSONArray();
        for (int i=0;i<old.length();i++) {
          JSONObject item = old.getJSONObject(i);
          String id = item.optString("id","");
          if (ids.contains(id)) {
            File f = new File(item.optString("filePath",""));
            String path = f.getCanonicalPath();
            if (path.startsWith(root.getCanonicalPath()+File.separator) && f.isFile()) f.delete();
          } else next.put(item);
        }
        if (!p.edit().putString(KAYITLAR,next.toString()).commit())
          android.util.Log.e("HaydutlarChat","Başarısız seçim kayıtları geri alınamadı.");
      } catch (Exception e) { android.util.Log.e("HaydutlarChat","Seçim kopyaları geri alınamadı.",e); }
    }
  }

  private static boolean izinliAltKlasor(File root, File dir) throws IOException {
    String r=root.getCanonicalPath(),d=dir.getCanonicalPath();
    return d.startsWith(r+File.separator);
  }

  private static long[] klasorIstatistigi(File root) {
    long count=0L,bytes=0L;
    for (String tur:TURLER) {
      File[] files=new File(root,tur).listFiles();
      if (files==null) continue;
      for (File f:files) if (f.isFile()) { count++;bytes+=Math.max(0L,f.length()); }
    }
    return new long[]{count,bytes};
  }

  static JSONObject temizle(Context c) {
    synchronized (KILIT) {
      SharedPreferences p=prefs(c);
      long cleanedCount=0L,cleanedBytes=0L,failedCount=0L,failedBytes=0L,remainingCount=0L,remainingBytes=0L;
      boolean success=true;
      String error="";
      long now=System.currentTimeMillis();
      try {
        File root=kokDizini(c);
        for (String tur:TURLER) {
          File dir=new File(root,tur);
          if (!dir.isDirectory()&&!dir.mkdirs()) throw new IOException("Geçici medya klasörü oluşturulamadı: "+tur);
          if (!izinliAltKlasor(root,dir)) throw new SecurityException("Temizlik hedefi izin verilen kökün dışında.");
          File[] files=dir.listFiles();
          if (files==null) throw new IOException("Geçici medya klasörü okunamadı: "+tur);
          for (File f:files) {
            if (!f.isFile()) continue;
            String path=f.getCanonicalPath();
            if (!path.startsWith(dir.getCanonicalPath()+File.separator)) { failedCount++;failedBytes+=Math.max(0L,f.length());continue; }
            long size=Math.max(0L,f.length());
            if (f.delete()) { cleanedCount++;cleanedBytes+=size; }
            else { failedCount++;failedBytes+=size; }
          }
        }
        JSONArray old=oku(p),next=new JSONArray();
        for (int i=0;i<old.length();i++) {
          JSONObject item=old.getJSONObject(i);
          String path=item.optString("filePath","");
          File f=new File(path);
          boolean inside=false;
          for (String tur:TURLER) {
            String dirPath=new File(root,tur).getCanonicalPath();
            if (path.startsWith(dirPath+File.separator)) { inside=true;break; }
          }
          if (!inside||f.exists()) next.put(item);
        }
        if (!p.edit().putString(KAYITLAR,next.toString()).commit())
          throw new IOException("Temizlik sonrası kayıt kataloğu kalıcı olarak güncellenemedi.");
      } catch (Exception e) {
        success=false;error=e.getMessage()==null?"bilinmeyen hata":e.getMessage();
        android.util.Log.e("HaydutlarChat","Geçici medya temizliği tamamlanamadı.",e);
      }
      if (failedCount>0) success=false;
      try {
        File root=kokDizini(c);
        long[] remain=klasorIstatistigi(root);
        remainingCount=remain[0];remainingBytes=remain[1];
      } catch(Exception ignored) {}
      long cumulativeCount=p.getLong("cumulativeCleanedCount",0L)+cleanedCount;
      long cumulativeBytes=p.getLong("cumulativeCleanedBytes",0L)+cleanedBytes;
      long totalOps=p.getLong("totalCleanupOperations",0L)+1L;
      boolean saved=p.edit().putLong("cumulativeCleanedCount",cumulativeCount)
          .putLong("cumulativeCleanedBytes",cumulativeBytes).putLong("totalCleanupOperations",totalOps).commit();
      if (!saved) success=false;
      JSONObject result=new JSONObject();
      try {
        result.put("success",success);result.put("cleanedCount",cleanedCount);result.put("cleanedBytes",cleanedBytes);
        result.put("failedCount",failedCount);result.put("failedBytes",failedBytes);
        result.put("remainingCount",remainingCount);result.put("remainingBytes",remainingBytes);
        result.put("operationDate",tarihMetni(now));result.put("cumulativeCleanedCount",cumulativeCount);
        result.put("cumulativeCleanedBytes",cumulativeBytes);result.put("totalCleanupOperations",totalOps);result.put("error",error);
      } catch(Exception ignored) {}
      return result;
    }
  }
}
