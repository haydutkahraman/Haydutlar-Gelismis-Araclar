package com.haydutlar.chat;

import com.google.appinventor.components.annotations.DesignerComponent;
import com.google.appinventor.components.annotations.Extension;
import com.google.appinventor.components.annotations.SimpleObject;
import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.AndroidNonvisibleComponent;
import com.google.appinventor.components.runtime.ComponentContainer;

@Extension(description = "Haydutlar Sohbet icin yeniden tasarlanacak bos arac iskeleti")
@DesignerComponent(
    version = 7,
    description = "Haydutlar Sohbet icin yeniden tasarlanacak bos arac iskeleti",
    category = ComponentCategory.EXTENSION,
    nonVisible = true,
    iconName = "images/extension.png"
)
@SimpleObject(external = true)
public class HaydutlarChat extends AndroidNonvisibleComponent {

  public HaydutlarChat(ComponentContainer container) {
    super(container.$form());
  }
}
