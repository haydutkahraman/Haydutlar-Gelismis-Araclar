package com.haydutlar.chat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Isolated receiver for temporary-storage notifications only. */
public final class GeciciDepolamaBildirimAlicisi extends BroadcastReceiver {
  @Override public void onReceive(Context context,Intent intent) {
    if(intent==null)return;
    String action=intent.getAction();
    if(!GeciciDepolamaIzleme.ACTION_OPEN.equals(action)&&
       !GeciciDepolamaIzleme.ACTION_ACTION.equals(action))return;
    String folder=intent.getStringExtra("folder");
    String screen=intent.getStringExtra("screen");
    GeciciDepolamaIzleme.bildirimOlayi(context,action,folder,screen);
  }
}