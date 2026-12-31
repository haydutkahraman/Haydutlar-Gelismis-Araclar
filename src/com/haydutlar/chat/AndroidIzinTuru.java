package com.haydutlar.chat;

import com.google.appinventor.components.common.OptionList;

/**
 * Kodular Designer'da tek İzin İste bloğunun açılır listesinde gösterilen
 * Android izin kataloğu. Görünen seçenekler Türkçedir; alttaki değerler
 * Android'in gerçek permission adlarıdır.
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
  TakvimOkuma("android.permission.READ_CALENDAR"),
  TakvimYazma("android.permission.WRITE_CALENDAR"),
  TelefonDurumu("android.permission.READ_PHONE_STATE"),
  TelefonNumaralari("android.permission.READ_PHONE_NUMBERS"),
  TemelTelefonDurumu("android.permission.READ_BASIC_PHONE_STATE"),
  TelefonArama("android.permission.CALL_PHONE"),
  GelenAramaYanitlama("android.permission.ANSWER_PHONE_CALLS"),
  AramaKaydiOkuma("android.permission.READ_CALL_LOG"),
  AramaKaydiYazma("android.permission.WRITE_CALL_LOG"),
  SesliMesajEkleme("android.permission.ADD_VOICEMAIL"),
  SIPKullanimi("android.permission.USE_SIP"),
  GidenAramaTakibi("android.permission.PROCESS_OUTGOING_CALLS"),
  SMSGonderme("android.permission.SEND_SMS"),
  SMSAlma("android.permission.RECEIVE_SMS"),
  SMSOkuma("android.permission.READ_SMS"),
  MMSAlma("android.permission.RECEIVE_MMS"),
  WAPPushAlma("android.permission.RECEIVE_WAP_PUSH"),
  FizikselAktivite("android.permission.ACTIVITY_RECOGNITION"),
  VucutSensorleri("android.permission.BODY_SENSORS"),
  ArkaPlanVucutSensorleri("android.permission.BODY_SENSORS_BACKGROUND"),
  UWB("android.permission.UWB_RANGING"),
  CihazlarArasiGecis("android.permission.ACCEPT_HANDOVER"),
  KesinAlarm("android.permission.SCHEDULE_EXACT_ALARM"),
  EkranUstuGosterim("android.permission.SYSTEM_ALERT_WINDOW"),
  SistemAyarlariniYazma("android.permission.WRITE_SETTINGS"),
  PilOptimizasyonuMuafiyeti("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"),
  BildirimPolitikasi("android.permission.ACCESS_NOTIFICATION_POLICY"),
  BilinmeyenKaynakKurulumu("android.permission.REQUEST_INSTALL_PACKAGES"),
  TamEkranBildirim("android.permission.USE_FULL_SCREEN_INTENT"),
  Internet("android.permission.INTERNET"),
  AgDurumu("android.permission.ACCESS_NETWORK_STATE"),
  WiFiDurumu("android.permission.ACCESS_WIFI_STATE"),
  WiFiDegistirme("android.permission.CHANGE_WIFI_STATE"),
  Titresim("android.permission.VIBRATE"),
  UykuEngelleme("android.permission.WAKE_LOCK"),
  CihazBaslangicindaCalisma("android.permission.RECEIVE_BOOT_COMPLETED"),
  OnPlanHizmeti("android.permission.FOREGROUND_SERVICE"),
  OnPlanVeriHizmeti("android.permission.FOREGROUND_SERVICE_DATA_SYNC"),
  OnPlanKonumHizmeti("android.permission.FOREGROUND_SERVICE_LOCATION"),
  OnPlanKameraHizmeti("android.permission.FOREGROUND_SERVICE_CAMERA"),
  OnPlanMikrofonHizmeti("android.permission.FOREGROUND_SERVICE_MICROPHONE"),
  OnPlanMedyaHizmeti("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"),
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
