package com.haydutlar.chat;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import com.google.appinventor.components.annotations.*;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.AndroidViewComponent;
import com.google.appinventor.components.runtime.ComponentContainer;
import com.google.appinventor.components.runtime.EventDispatcher;
import java.util.Calendar;
import java.util.Random;

/** Yerel cizimlerle cevrimdisi atmosfer animasyonlari. Ag veya konum verisi kullanmaz. */
@DesignerComponent(version=1, description="Haydutlar Sohbet cevrimdisi hava efektleri ve dinamik gorunum bileseni",
 category=ComponentCategory.USERINTERFACE, nonVisible=false, iconName="images/extension.png")
@SimpleObject(external=true)
public class HavaEfektleri extends AndroidViewComponent {
  private final EfektView efekt;
  public HavaEfektleri(ComponentContainer container){super(container);efekt=new EfektView(container.$context());}
  @Override public View getView(){return efekt;}

  @SimpleFunction(description="Yerel efekti sec: kar, yagmur, sis, bulut, gunes, firtina veya temiz.")
  public void HavaKosulunuSec(String kosul){efekt.sec(kosul);}
  @SimpleFunction(description="Kar efektini bagimsiz acar veya kapatir.") public void KarEfektiniEtkinlestir(boolean b){efekt.kar=b;efekt.invalidate();}
  @SimpleFunction(description="Yagmur efektini bagimsiz acar veya kapatir.") public void YagmurEfektiniEtkinlestir(boolean b){efekt.yagmur=b;efekt.invalidate();}
  @SimpleFunction(description="Sis efektini bagimsiz acar veya kapatir.") public void SisEfektiniEtkinlestir(boolean b){efekt.sis=b;efekt.invalidate();}
  @SimpleFunction(description="Bulut efektini bagimsiz acar veya kapatir.") public void BulutEfektiniEtkinlestir(boolean b){efekt.bulut=b;efekt.invalidate();}
  @SimpleFunction(description="Gunes efektini bagimsiz acar veya kapatir.") public void GunesEfektiniEtkinlestir(boolean b){efekt.gunes=b;efekt.invalidate();}
  @SimpleFunction(description="Firtina ve simsek efektini bagimsiz acar veya kapatir.") public void FirtinaEfektiniEtkinlestir(boolean b){efekt.firtina=b;efekt.invalidate();}
  @SimpleFunction(description="Tum hava efektlerini kapatir.")
  public void TumHavaEfektleriniKapat(){efekt.kar=false;efekt.yagmur=false;efekt.sis=false;efekt.bulut=false;efekt.gunes=false;efekt.firtina=false;efekt.invalidate();}
  @SimpleFunction(description="Animasyon yogunlugunu 1-100 araliginda ayarlar.")
  public void EfektYogunluguAyarla(int n){efekt.yogunluk=Math.max(1,Math.min(100,n));efekt.invalidate();}
  @SimpleFunction(description="Gunduz/gece temasini otomatik olarak etkinlestirir veya kapatir.")
  public void DinamikTemayiEtkinlestir(boolean b){efekt.dinamikTema=b;efekt.invalidate();}
  @SimpleFunction(description="Tema modunu otomatik, gunduz veya gece olarak ayarlar.")
  public void GunduzGeceModuAyarla(String m){if(m==null)return;m=m.trim().toLowerCase(java.util.Locale.ROOT);if(m.equals("otomatik")||m.equals("gunduz")||m.equals("gece")){efekt.tema=m;efekt.invalidate();}}
  @SimpleFunction(description="Etkin yerel efektleri ve tema secimini JSON olarak verir; hava durumu verisi icermez.")
  public String EtkinEfektleriJSON(){return efekt.json();}
  @SimpleEvent(description="Yerel hava efekti secimi degistiginde tetiklenir.")
  public void HavaEfektiDegisti(String kosul){EventDispatcher.dispatchEvent(this,"HavaEfektiDegisti",kosul);}

  private final class EfektView extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Random r=new Random();final Handler h=new Handler(Looper.getMainLooper());
    final float[] x=new float[120],y=new float[120],v=new float[120],sz=new float[120];
    boolean kar,yagmur,sis,bulut,gunes,firtina,dinamikTema=true,attached=true;int yogunluk=45,frame=0;String tema="otomatik";
    final Runnable anim=new Runnable(){public void run(){if(attached){frame++;invalidate();h.postDelayed(this,33);}}};
    EfektView(Context c){super(c);for(int i=0;i<x.length;i++)reset(i,true);h.post(anim);}
    void reset(int i,boolean first){x[i]=r.nextFloat();y[i]=first?r.nextFloat():-.04f;v[i]=.002f+r.nextFloat()*.009f;sz[i]=1.5f+r.nextFloat()*3.5f;}
    boolean gece(){if(tema.equals("gece"))return true;if(tema.equals("gunduz"))return false;int a=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);return a<6||a>=19;}
    void sec(String raw){if(raw==null)return;String k=raw.trim().toLowerCase(java.util.Locale.ROOT);
      kar=k.equals("kar")||k.equals("snow");yagmur=k.equals("yagmur")||k.equals("yağmur")||k.equals("rain");
      sis=k.equals("sis")||k.equals("fog");bulut=k.equals("bulut")||k.equals("bulutlu")||k.equals("cloud");
      gunes=k.equals("gunes")||k.equals("güneş")||k.equals("gunesli")||k.equals("sun");
      firtina=k.equals("firtina")||k.equals("fırtına")||k.equals("simsek")||k.equals("şimşek")||k.equals("storm");
      if(k.equals("temiz")||k.equals("clear")){kar=false;yagmur=false;sis=false;bulut=false;gunes=false;firtina=false;}
      final String secim=k;invalidate();post(new Runnable(){public void run(){HavaEfektleri.this.HavaEfektiDegisti(secim);}});
    }
    String json(){return "{\"kar\":"+kar+",\"yagmur\":"+yagmur+",\"sis\":"+sis+",\"bulut\":"+bulut+",\"gunes\":"+gunes+",\"firtina\":"+firtina+",\"tema\":\""+(gece()?"gece":"gunduz")+"\"}";}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();attached=true;h.removeCallbacks(anim);h.post(anim);}
    @Override protected void onDetachedFromWindow(){attached=false;h.removeCallbacks(anim);super.onDetachedFromWindow();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),hh=getHeight();if(w<=0||hh<=0)return;
      c.drawColor(dinamikTema&&gece()?Color.rgb(8,15,35):Color.rgb(120,184,224));
      if(gunes){p.setColor(0xffffdc70);c.drawCircle(w*.78f,hh*.22f,Math.min(w,hh)*.09f,p);p.setColor(0x44fff2a0);c.drawCircle(w*.78f,hh*.22f,Math.min(w,hh)*.14f,p);}
      if(bulut){p.setColor(dinamikTema&&gece()?0xff718096:0xffedf3f7);float cx=w*.32f,cy=hh*.27f,z=Math.min(w,hh)*.08f;c.drawCircle(cx,cy,z,p);c.drawCircle(cx+z,cy-z*.3f,z*1.2f,p);c.drawCircle(cx+z*2,cy,z,p);c.drawRoundRect(cx-z*.3f,cy,cx+z*2.4f,cy+z*.8f,z,z,p);}
      int n=Math.max(2,x.length*yogunluk/100);
      if(kar||yagmur){p.setColor(kar?0xfff7fbff:0xaa9edbff);p.setStrokeWidth(kar?1.5f:2f);for(int i=0;i<n;i++){float px=x[i]*w,py=y[i]*hh;if(kar)c.drawCircle(px,py,sz[i],p);else c.drawLine(px,py,px-2,py+sz[i]*5,p);y[i]+=v[i]*(kar?.75f:2.5f);x[i]+=kar?(float)Math.sin((frame+i)*.035)*.0018f:-.001f;if(y[i]>1.05f||x[i]<-.05f)reset(i,false);}}
      if(sis){p.setColor(0x38ffffff);float shift=(float)Math.sin(frame*.012)*w*.06f;for(int i=0;i<4;i++){float yy=hh*(.48f+i*.13f);c.drawRoundRect(-w*.2f+shift,yy,w*.9f+shift,yy+hh*.045f,hh*.05f,hh*.05f,p);c.drawRoundRect(w*.25f-shift,yy+hh*.035f,w*1.2f-shift,yy+hh*.08f,hh*.05f,hh*.05f,p);}}
      if(firtina&&frame%90<5){c.drawColor(0x55ffffff);p.setColor(0xfffff2b0);Path a=new Path();a.moveTo(w*.68f,hh*.34f);a.lineTo(w*.56f,hh*.58f);a.lineTo(w*.66f,hh*.58f);a.lineTo(w*.52f,hh*.82f);a.lineTo(w*.74f,hh*.52f);a.lineTo(w*.64f,hh*.52f);a.close();c.drawPath(a,p);}
    }
  }
}
