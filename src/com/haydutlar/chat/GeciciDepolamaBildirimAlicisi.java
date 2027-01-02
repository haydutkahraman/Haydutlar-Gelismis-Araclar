package com.haydutlar.chat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Isolated receiver for temporary-storage notifications only. */
public final class GeciciDepolamaBildirimAlicisi extends BroadcastReceiver {
  @Override public void onReceive(Context context, Intent intent) {
    if(intent==null)return;
    String action=intent.getAction();
    if(!GeciciDepolamaIzleme.ACTION_OPEN.equals(action) &&
       !GeciciDepolamaIzleme.ACTION_ACTION.equals(action) &&
       !GeciciDepolamaIzleme.ACTION_DISMISS.equals(action))return;
    GeciciDepolamaIzleme.bildirimOlayi(context,action,
      intent.getStringExtra("folder"),intent.getStringExtra("action"));
    if(GeciciDepolamaIzleme.ACTION_OPEN.equals(action) || GeciciDepolamaIzleme.ACTION_ACTION.equals(action)) {
      Intent launch=context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
      if(launch!=null){launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);context.startActivity(launch);}
    }
  }
}