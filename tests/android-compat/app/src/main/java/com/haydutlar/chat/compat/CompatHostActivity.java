package com.haydutlar.chat.compat;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
public final class CompatHostActivity extends Activity {
  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    View content = new View(this);
    content.setFocusable(true);
    content.setFocusableInTouchMode(true);
    setContentView(content);
  }
}
