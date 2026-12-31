package com.haydutlar.chat;

import com.google.appinventor.components.common.OptionList;

/**
 * Kodular Designer'da tek İzin İste bloğunun açılır listesinde gösterilen
 * Android izin kataloğu. Görünen seçenekler Türkçedir; alttaki değerler
 * Android'in gerçek permission adlarıdır.
 *
 * Bu katalog, onaylanan 35 izinle sınırlıdır.
 */
public enum AndroidIzinTuru implements OptionList<String> {
  YaklasikKonum("android.permission.ACCESS_COARSE_LOCATION"),
  HassasKonum("android.permission.ACCESS_FINE_LOCATION"),
  ArkaPlanKonumu("android.permission.ACCESS_BACKGROUND_LOCATION"),
  Kamera("android.permission.CAMERA"),
  Mikrofon("android.permission.RECORD_AUDIO"),
  RehberOkuma("android.permission.READ_CONTACTS"),
  RehberYazma("android.permission.WRITE_CONTACTS"),
  HesaplariGoruntule("android.permission.GET_ACCOUNTS"),
  BildirimGonderme("android.permission.POST_NOTIFICATIONS"),
  ResimlereErisim("android.permission.READ_MEDIA_IMAGES"),
  VideolaraErisim("android.permission.READ_MEDIA_VIDEO"),
  SesDosyalarinaErisim("android.permission.READ_MEDIA_AUDIO"),
  SecilenMedyaErisimi("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
  MedyaKonumBilgisi("android.permission.ACCESS_MEDIA_LOCATION"),
  DosyaOkuma("android.permission.READ_EXTERNAL_STORAGE"),
  DosyaYazma("android.permission.WRITE_EXTERNAL_STORAGE"),
  TumDosyalaraErisim("android.permission.MANAGE_EXTERNAL_STORAGE"),
  NFC("android.permission.NFC"),
  BluetoothTarama("android.permission.BLUETOOTH_SCAN"),
  BluetoothBaglanti("android.permission.BLUETOOTH_CONNECT"),
  BluetoothYayin("android.permission.BLUETOOTH_ADVERTISE"),
  BluetoothEski("android.permission.BLUETOOTH"),
  BluetoothYonetimiEski("android.permission.BLUETOOTH_ADMIN"),
  YakindakiWiFiCihazlari("android.permission.NEARBY_WIFI_DEVICES"),
  TelefonDurumu("android.permission.READ_PHONE_STATE"),
  TelefonNumaralari("android.permission.READ_PHONE_NUMBERS"),
  KesinAlarm("android.permission.SCHEDULE_EXACT_ALARM"),
  TamEkranBildirim("android.permission.USE_FULL_SCREEN_INTENT"),
  Internet("android.permission.INTERNET"),
  AgDurumu("android.permission.ACCESS_NETWORK_STATE"),
  WiFiDurumu("android.permission.ACCESS_WIFI_STATE"),
  Titresim("android.permission.VIBRATE"),
  CihazBaslangicindaCalisma("android.permission.RECEIVE_BOOT_COMPLETED"),
  OnPlanHizmeti("android.permission.FOREGROUND_SERVICE"),
  OnPlanOzelHizmeti("android.permission.FOREGROUND_SERVICE_SPECIAL_USE");

  private final String androidPermission;

  AndroidIzinTuru(String permission) {
    this.androidPermission = permission;
  }

  @Override
  public String toUnderlyingValue() {
    return androidPermission;
  }
}
