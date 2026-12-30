package com.haydutlar.chat;
import android.content.Context;import android.database.Cursor;import android.net.Uri;
import android.provider.DocumentsContract;import android.provider.OpenableColumns;
import java.io.*;import java.security.MessageDigest;import java.util.List;import java.util.UUID;
/** Android 10 otomatik yedekleri için ayrı SAF deposu; manuel yedekleme akışını kullanmaz. */
final class OtomatikYedeklemeSafDeposu {
 static final String AUTO_BACKUP_SAF_TREE_URI="autoBackupTreeUri";
 private static final String PREFS="haydutlar_auto_backup",DIR=DocumentsContract.Document.MIME_TYPE_DIR,FILE="application/octet-stream";
 private OtomatikYedeklemeSafDeposu(){}
 private static String mimeTuru(String dosyaAdi){
  String n=dosyaAdi==null?"":dosyaAdi.toLowerCase(java.util.Locale.US);
  if(n.endsWith(".txt")||n.endsWith(".hkey"))return "text/plain";
  if(n.endsWith(".json"))return "application/json";
  return FILE;
 }
 static Uri kayitliAgac(Context c){try{String s=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(AUTO_BACKUP_SAF_TREE_URI,"");
  if(s.length()==0)return null;Uri u=Uri.parse(s);return DocumentsContract.isTreeUri(u)?u:null;}catch(Exception e){return null;}}
 static boolean izinVar(Context c){
  Uri tree=kayitliAgac(c);if(tree==null)return false;
  try{boolean r=false,w=false;List<android.content.UriPermission> gs=c.getContentResolver().getPersistedUriPermissions();
   for(android.content.UriPermission g:gs)if(tree.equals(g.getUri())){r=g.isReadPermission();w=g.isWritePermission();if(r&&w)break;}
   if(!r||!w)return false;Uri root=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
   Cursor q=null;try{q=c.getContentResolver().query(root,new String[]{DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
    return q!=null&&q.moveToFirst()&&DIR.equals(q.getString(0));}finally{if(q!=null)q.close();}
  }catch(Exception e){return false;}
 }
 static Uri yedekDizini(Context c)throws Exception{
  Uri tree=kayitliAgac(c);if(tree==null||!izinVar(c))throw new SecurityException("SAF_TREE_PERMISSION_REQUIRED");
  Uri root=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
  Cursor q=null;String name,mime;try{q=c.getContentResolver().query(root,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
   if(q==null||!q.moveToFirst())throw new IOException("SAF klasörü okunamadı");name=q.getString(0);mime=q.getString(1);}finally{if(q!=null)q.close();}
  if(!DIR.equals(mime))throw new IOException("Seçilen SAF hedefi klasör değil");
  Uri d="Haydutlar Chat".equalsIgnoreCase(name)?root:klasor(c,tree,root,"Haydutlar Chat");
  d=klasor(c,tree,d,"Haydutlar Yedekleme");return klasor(c,tree,d,"Otomatik Yedekler");
 }
 private static Uri klasor(Context c,Uri tree,Uri parent,String name)throws Exception{
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(parent));Cursor q=null;
  try{q=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
   if(q==null)throw new IOException("SAF klasör listesi okunamadı");
   while(q.moveToNext())if(name.equals(q.getString(1))&&DIR.equals(q.getString(2)))return DocumentsContract.buildDocumentUriUsingTree(tree,q.getString(0));
  }finally{if(q!=null)q.close();}
  Uri made=DocumentsContract.createDocument(c.getContentResolver(),parent,DIR,name);if(made==null)throw new IOException("SAF klasörü oluşturulamadı: "+name);return made;
 }
 private static String benzersizAd(Context c,Uri tree,Uri folder,String requested)throws Exception{
  if(requested==null||requested.length()==0||requested.length()>180||requested.contains("/")||requested.contains("\\")||requested.indexOf('\0')>=0)
   throw new IOException("SAF dosya adı geçersiz");
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getDocumentId(folder));Cursor q=null;java.util.HashSet<String> names=new java.util.HashSet<String>();
  try{q=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null);
   if(q==null)throw new IOException("SAF hedef klasörü listelenemedi");while(q.moveToNext())names.add(q.getString(0));}finally{if(q!=null)q.close();}
  if(!names.contains(requested))return requested;int dot=requested.lastIndexOf('.');String stem=dot>0?requested.substring(0,dot):requested,ext=dot>0?requested.substring(dot):"";
  for(int i=1;i<10000;i++){String n=stem+"_"+i+ext;if(!names.contains(n))return n;}throw new IOException("SAF benzersiz dosya adı üretilemedi");
 }
 static String dosyaYaz(Context c,String name,byte[] data,long max)throws Exception{
  if(data==null||data.length==0||data.length>max)throw new IOException("SAF çıktı boyutu geçersiz");
  File temp=File.createTempFile("hca_saf_"," .tmp".trim(),c.getCacheDir());
  try{FileOutputStream o=new FileOutputStream(temp);try{o.write(data);o.flush();o.getFD().sync();}finally{o.close();}return dosyaYaz(c,name,temp,max);}
  finally{if(temp.exists())temp.delete();}
 }
 static String dosyaYaz(Context c,String name,File source,long max)throws Exception{
  if(source==null||!source.isFile()||source.length()<=0||source.length()>max)throw new IOException("SAF kaynak dosyası geçersiz");
  Uri tree=kayitliAgac(c),folder=yedekDizini(c);
  String uniqueName=benzersizAd(c,tree,folder,name);
  Uri target=DocumentsContract.createDocument(c.getContentResolver(),folder,mimeTuru(uniqueName),uniqueName);
  if(target==null)throw new IOException("SAF hedef dosyası oluşturulamadı");boolean ok=false;byte[] b=new byte[32768];
  try{MessageDigest a=MessageDigest.getInstance("SHA-256");long written=0;InputStream in=new FileInputStream(source);OutputStream out=null;
   try{out=c.getContentResolver().openOutputStream(target,"wt");if(out==null)throw new IOException("SAF dosyası yazmaya açılamadı");
    int n;while((n=in.read(b))!=-1){written+=n;if(written>max)throw new IOException("SAF boyut sınırı aşıldı");out.write(b,0,n);a.update(b,0,n);}out.flush();}
   finally{try{in.close();}finally{if(out!=null)out.close();}}
   if(written!=source.length())throw new IOException("SAF aktarımı eksik");
   MessageDigest z=MessageDigest.getInstance("SHA-256");long read=0;InputStream check=c.getContentResolver().openInputStream(target);
   if(check==null)throw new IOException("SAF dosyası geri okunamadı");
   try{int n;while((n=check.read(b))!=-1){read+=n;if(read>max)throw new IOException("SAF doğrulama boyutu aşıldı");z.update(b,0,n);}}finally{check.close();}
   if(read!=written||!MessageDigest.isEqual(a.digest(),z.digest()))throw new IOException("SAF SHA-256 yazma doğrulaması başarısız");
   long size=boyut(c,target.toString());if(size>=0&&size!=written)throw new IOException("SAF dosya boyutu uyuşmuyor");ok=true;return target.toString();
  }finally{java.util.Arrays.fill(b,(byte)0);if(!ok)try{DocumentsContract.deleteDocument(c.getContentResolver(),target);}catch(Exception ignored){}}
 }
 static void erisimDogrula(Context c)throws Exception{
  if(!izinVar(c))throw new SecurityException("SAF_TREE_PERMISSION_REQUIRED");
  byte[] test=("HAYDUTLAR-SAF-TEST-"+UUID.randomUUID().toString()).getBytes("UTF-8");String path=null;
  try{path=dosyaYaz(c,"saf_erisim_test_"+UUID.randomUUID().toString()+".tmp",test,4096L);
   InputStream in=c.getContentResolver().openInputStream(Uri.parse(path));if(in==null)throw new IOException("SAF geri okuma başarısız");
   ByteArrayOutputStream out=new ByteArrayOutputStream();try{byte[] b=new byte[256];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}finally{in.close();}
   if(!MessageDigest.isEqual(test,out.toByteArray()))throw new IOException("SAF test verisi uyuşmuyor");
  }finally{java.util.Arrays.fill(test,(byte)0);if(path!=null&&!dosyaSil(c,path))throw new IOException("SAF test dosyası silinemedi");}
 }
 static boolean dosyaVar(Context c,String path){
  if(path==null||!path.startsWith("content://"))return false;Cursor q=null;
  try{Uri u=Uri.parse(path);q=c.getContentResolver().query(u,new String[]{DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null);
   if(q==null||!q.moveToFirst()||DIR.equals(q.getString(0)))return false;InputStream in=c.getContentResolver().openInputStream(u);if(in==null)return false;in.close();return true;
  }catch(Exception e){return false;}finally{if(q!=null)q.close();}
 }
 static long boyut(Context c,String path){
  if(path==null||!path.startsWith("content://"))return -1;Cursor q=null;
  try{q=c.getContentResolver().query(Uri.parse(path),new String[]{DocumentsContract.Document.COLUMN_SIZE,OpenableColumns.SIZE},null,null,null);
   if(q!=null&&q.moveToFirst()){int i=q.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);if(i<0)i=q.getColumnIndex(OpenableColumns.SIZE);if(i>=0&&!q.isNull(i))return q.getLong(i);}
  }catch(Exception ignored){}finally{if(q!=null)q.close();}return -1;
 }
 static String dosyaAdi(Context c,String path){
  if(path==null)return "";if(!path.startsWith("content://"))return new File(path).getName();Cursor q=null;
  try{q=c.getContentResolver().query(Uri.parse(path),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null);if(q!=null&&q.moveToFirst())return q.getString(0);}
  catch(Exception ignored){}finally{if(q!=null)q.close();}String n=Uri.parse(path).getLastPathSegment();return n==null?"":n;
 }
 static boolean dosyaSil(Context c,String path){if(path==null||!path.startsWith("content://"))return false;try{return DocumentsContract.deleteDocument(c.getContentResolver(),Uri.parse(path));}catch(Exception e){return false;}}
 static String sha256(Context c,String path,long max)throws Exception{
  InputStream in=null;byte[] b=new byte[32768];
  try{in=c.getContentResolver().openInputStream(Uri.parse(path));if(in==null)throw new IOException("SAF dosyası açılamadı");
   MessageDigest d=MessageDigest.getInstance("SHA-256");long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>max)throw new IOException("SAF boyut sınırı aşıldı");d.update(b,0,n);}
   if(total<=0)throw new IOException("SAF dosyası boş");byte[] hash=d.digest();char[] h="0123456789abcdef".toCharArray(),out=new char[hash.length*2];
   for(int i=0;i<hash.length;i++){int v=hash[i]&255;out[i*2]=h[v>>>4];out[i*2+1]=h[v&15];}return new String(out);
  }finally{if(in!=null)in.close();java.util.Arrays.fill(b,(byte)0);}
 }
}
