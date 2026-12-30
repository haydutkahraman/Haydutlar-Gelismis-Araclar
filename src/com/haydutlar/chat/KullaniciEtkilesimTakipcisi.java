package com.haydutlar.chat;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Window;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** Sadece girdi zamanini ve genel turunu saklar; ekran veya tus icerigini kaydetmez. */
public final class KullaniciEtkilesimTakipcisi {
  private static final String PREFS="haydutlar_auto_backup";
  private static final String KEY_LAST="lastUserInteractionAt";
  private static final String KEY_TYPE="lastUserInteractionType";
  private static final long WRITE_THROTTLE_MS=1500L;
  public static final long AKTIFLIK_ESIGI_MS=120000L;
  private static final Object REGISTRATION_LOCK=new Object(),PERSIST_LOCK=new Object();
  private static volatile Application registeredApplication;
  private static volatile Application.ActivityLifecycleCallbacks lifecycleCallbacks;
  private static volatile long lastPersistedAt=0L;
  private KullaniciEtkilesimTakipcisi(){}

  public static void baslat(Application app,Activity current){
    if(app==null)return;
    synchronized(REGISTRATION_LOCK){
      if(registeredApplication!=app){
        if(registeredApplication!=null&&lifecycleCallbacks!=null)
          try{registeredApplication.unregisterActivityLifecycleCallbacks(lifecycleCallbacks);}catch(Exception ignored){}
        Application.ActivityLifecycleCallbacks cb=new Application.ActivityLifecycleCallbacks(){
          @Override public void onActivityCreated(Activity a,android.os.Bundle b){}
          @Override public void onActivityStarted(Activity a){}
          @Override public void onActivityResumed(Activity a){pencereyeBagla(a);}
          @Override public void onActivityPaused(Activity a){}
          @Override public void onActivityStopped(Activity a){}
          @Override public void onActivitySaveInstanceState(Activity a,android.os.Bundle b){}
          @Override public void onActivityDestroyed(Activity a){pencereyiGeriAl(a);}
        };
        app.registerActivityLifecycleCallbacks(cb);registeredApplication=app;lifecycleCallbacks=cb;
      }
    }
    pencereyeBagla(current);
  }
  private static void pencereyeBagla(Activity a){
    if(a==null||a.isFinishing())return;
    try{
      Window w=a.getWindow();if(w==null)return;
      Window.Callback old=w.getCallback();if(old==null||takipciMi(old))return;
      Window.Callback proxy=(Window.Callback)Proxy.newProxyInstance(a.getClass().getClassLoader(),
        new Class<?>[]{Window.Callback.class},new EtkilesimHandler(a.getApplicationContext(),old));
      w.setCallback(proxy);
    }catch(Exception e){android.util.Log.w("HaydutlarChat","Etkilesim takibi kurulamadi",e);}
  }
  private static void pencereyiGeriAl(Activity a){
    if(a==null)return;
    try{
      Window w=a.getWindow();if(w==null)return;Window.Callback cb=w.getCallback();
      if(takipciMi(cb)){
        InvocationHandler h=Proxy.getInvocationHandler(cb);
        if(h instanceof EtkilesimHandler)w.setCallback(((EtkilesimHandler)h).delegate);
      }
    }catch(Exception ignored){}
  }
  static boolean takipciMi(Window.Callback cb){
    if(cb==null||!Proxy.isProxyClass(cb.getClass()))return false;
    try{return Proxy.getInvocationHandler(cb) instanceof EtkilesimHandler;}catch(Exception e){return false;}
  }
  public static long sonEtkilesimZamani(Context c){
    return c==null?0L:c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getLong(KEY_LAST,0L);
  }
  public static boolean yakinEtkilesimVarMi(Context c,long now,long maxAge){
    if(c==null||now<=0L||maxAge<=0L)return false;
    long last=sonEtkilesimZamani(c);
    return last>0L&&last<=now&&now-last<=maxAge;
  }
  private static void kaydet(Context c,String type){
    if(c==null)return;long now=System.currentTimeMillis();
    synchronized(PERSIST_LOCK){
      if(lastPersistedAt>0L&&now>=lastPersistedAt&&now-lastPersistedAt<WRITE_THROTTLE_MS)return;
      c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
        .putLong(KEY_LAST,now).putString(KEY_TYPE,type).apply();
      lastPersistedAt=now;
    }
  }
  static void testYazmaSinirlayicisiniSifirla(){synchronized(PERSIST_LOCK){lastPersistedAt=0L;}}
  private static final class EtkilesimHandler implements InvocationHandler{
    final Context appContext;final Window.Callback delegate;
    EtkilesimHandler(Context c,Window.Callback d){appContext=c.getApplicationContext();delegate=d;}
    @Override public Object invoke(Object proxy,Method method,Object[] args)throws Throwable{
      String n=method.getName();
      if("dispatchTouchEvent".equals(n)&&args!=null&&args.length>0&&args[0] instanceof MotionEvent){
        if(((MotionEvent)args[0]).getActionMasked()==MotionEvent.ACTION_DOWN)kaydet(appContext,"dokunma");
      }else if("dispatchKeyEvent".equals(n)&&args!=null&&args.length>0&&args[0] instanceof KeyEvent){
        KeyEvent e=(KeyEvent)args[0];if(e.getAction()==KeyEvent.ACTION_DOWN&&kullaniciTusu(e.getKeyCode()))kaydet(appContext,"klavye");
      }else if("dispatchGenericMotionEvent".equals(n)&&args!=null&&args.length>0&&args[0] instanceof MotionEvent){
        MotionEvent e=(MotionEvent)args[0];
        if((e.getSource()&InputDevice.SOURCE_MOUSE)==InputDevice.SOURCE_MOUSE&&e.getActionMasked()==MotionEvent.ACTION_SCROLL)kaydet(appContext,"fare");
      }
      if(method.getDeclaringClass()==Object.class){
        if("toString".equals(n))return "HaydutlarUserInteractionCallback";
        if("hashCode".equals(n))return System.identityHashCode(proxy);
        if("equals".equals(n))return proxy==(args==null?null:args[0]);
      }
      try{return method.invoke(delegate,args);}catch(InvocationTargetException e){throw e.getCause();}
    }
    private static boolean kullaniciTusu(int k){
      return k!=KeyEvent.KEYCODE_VOLUME_UP&&k!=KeyEvent.KEYCODE_VOLUME_DOWN&&k!=KeyEvent.KEYCODE_VOLUME_MUTE&&
        k!=KeyEvent.KEYCODE_POWER&&k!=KeyEvent.KEYCODE_SLEEP&&k!=KeyEvent.KEYCODE_WAKEUP;
    }
  }
}
