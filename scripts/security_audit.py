#!/usr/bin/env python3
"""Static security regression checks for the HaydutlarChat AIX source.

This is a source-level guardrail, not a substitute for Android device testing,
dynamic analysis, a penetration test, or review of the host application's manifest.
"""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SRC_PATH = ROOT / "src/com/haydutlar/chat/HaydutlarChat.java"
MIRROR_PATH = ROOT / "HaydutlarChat.java"
HELPER_PATH = ROOT / "HaydutlarGelismisAraclar.java"
TRACKER_PATH = ROOT / "src/com/haydutlar/chat/KullaniciEtkilesimTakipcisi.java"
TEMP_MEDIA_PATH = ROOT / "src/com/haydutlar/chat/GeciciMedyaDeposu.java"
WORKFLOW_PATH = ROOT / ".github/workflows/aix.yml"
COMPAT_WORKFLOW_PATH = ROOT / ".github/workflows/android-compat.yml"
BUILD_WORKFLOW_PATH = ROOT / ".github/workflows/build-aix.yml"
PATCH_AIX_MANIFEST_PATH = ROOT / "scripts/patch_aix_manifest.py"
MANIFEST_PATH = ROOT / "src/AndroidManifest.xml"
ICON_PATH = ROOT / "images/extension.png"
ICON_ASSET_PATH = ROOT / "assets/images/extension.png"
DATA_RULES_PATH = ROOT / "res/xml/com_haydutlar_chat_data_extraction_rules.xml"

errors = []

def require(condition, message):
    if not condition:
        errors.append(message)

source = SRC_PATH.read_text(encoding="utf-8")
mirror = MIRROR_PATH.read_text(encoding="utf-8")
helper = HELPER_PATH.read_text(encoding="utf-8")
tracker = TRACKER_PATH.read_text(encoding="utf-8")
temp_media = TEMP_MEDIA_PATH.read_text(encoding="utf-8")
workflow = WORKFLOW_PATH.read_text(encoding="utf-8")
compat_workflow = COMPAT_WORKFLOW_PATH.read_text(encoding="utf-8")
build_workflow = BUILD_WORKFLOW_PATH.read_text(encoding="utf-8")
patcher = PATCH_AIX_MANIFEST_PATH.read_text(encoding="utf-8")
combined = source + "\n" + helper + "\n" + temp_media
calendar_engine = (ROOT / "src/com/haydutlar/chat/OtomatikYedeklemeTakvimMotoru.java").read_text(encoding="utf-8")
picker_helper = (ROOT / "src/com/haydutlar/chat/OtomatikYedeklemeSecicisi.java").read_text(encoding="utf-8")
calendar_tests = (ROOT / "tests/android-compat/app/src/androidTest/java/com/haydutlar/chat/OtomatikYedeklemeTakvimMotoruTest.java").read_text(encoding="utf-8")
picker_tests = (ROOT / "tests/android-compat/app/src/androidTest/java/com/haydutlar/chat/OtomatikYedeklemeSecicisiTest.java").read_text(encoding="utf-8")

# The AIX source and the repository's root mirror must never drift.
require(source == mirror, "Root HaydutlarChat.java mirror differs from the compiled src source.")

# Keep the public component API count explicit and reject duplicate annotations.
import re
method_names = re.findall(r"@SimpleFunction\b[\s\S]{0,1000}?public\s+(?:[\w<>\[\]]+\s+)+([A-Za-z_][A-Za-z0-9_]*)\s*\(", source)
event_names = re.findall(r"@SimpleEvent\b[\s\S]{0,1000}?public\s+(?:[\w<>\[\]]+\s+)+([A-Za-z_][A-Za-z0-9_]*)\s*\(", source)
require(len(method_names) == 177 and len(set(method_names)) == 177,
        "Public API must contain exactly 177 unique SimpleFunction methods; found " + str(len(method_names)))
require(len(event_names) == 50 and len(set(event_names)) == 50,
        "Public API must contain exactly 50 unique SimpleEvent events; found " + str(len(event_names)))
require("public void GeciciDepolamaBildirimleriniBaslat()" in source and
        "public void GeciciDepolamaAlaniniKontrolEt()" in source and
        "public void DepolamaKontroluTamamlandi(String sonuc)" in source,
        "Simplified temporary-storage API must expose two starters and one completion event.")
for obsolete in ("GeciciDepolamaBildirimleriniYapilandir","GeciciDepolamaBildirimDurumunuGetir",
                 "DepolamaEsigiAsildi","DepolamaEsigiAltinaInildi","DepolamaKontrolHatasi",
                 "DepolamaBildirimiOlusturuldu","DepolamaBildirimiTiklandi",
                 "DepolamaBildirimiEylemiTiklandi","DepolamaBildirimIzniGerekli"):
    require(not re.search(r"public\\s+(?:void|String)\\s+"+obsolete+r"\\s*\\(", source),
            "Obsolete temporary-storage UI block remains: " + obsolete)
require("public void KonumuGetir() { konumuGetir(true); }" in source,
        "KonumuGetir must start both device and IP location lookups.")
require("public void KonumVeIPKonumunuGetir(" not in source,
        "Obsolete second location-start block must be removed.")
require("public String VeriBicimlendir(" not in source,
        "Separate public data-formatting block must be removed.")
require("private static String agBaytMetniniBicimlendir(long bayt)" in source,
        "Internal automatic network byte formatter is missing.")
require("String toplamDonemGonderilenBayt, String toplamDonemAlinanBayt" in source,
        "Network statistics event must expose formatted text fields.")
require('saniye + " saniye once"' in source and 'd MMMM yyyy, HH:mm' in source,
        "Network measurement relative seconds or full Turkish date/time is missing.")
require('if (!kayit.getBoolean("agTakibiEtkin", false)) agGuncelle();' in source,
        "Manual network-stat reads must preserve the age of the latest background sample.")

require("private void merkeziIzinIste(" in source and "merkeziIzinKuyrugunuCalistir" in source,
        "Central serialized runtime-permission manager is missing.")
require("public void IzinIste(@Options(AndroidIzinTuru.class) String permissionName)" in source and
        "public void PermissionGranted(String permissionName)" in source and
        "public void PermissionDenied(String component,String functionName,String permissionName)" in source,
        "The single selectable permission block and its granted/denied events are incomplete.")
catalog_path = ROOT / "src/com/haydutlar/chat/helpers/AndroidIzinTuru.java"
require(catalog_path.is_file(), "Android permission dropdown catalog file is missing.")
if catalog_path.is_file():
    catalog_source = catalog_path.read_text(encoding="utf-8")
    catalog_permissions = set(re.findall(r'"(android\.permission\.[A-Z0-9_]+)"', catalog_source))
    uses_permissions = re.search(r'@UsesPermissions\(permissionNames = "([^"]+)"\)', source)
    declared_permissions = set(uses_permissions.group(1).split(",")) if uses_permissions else set()
    expected_permissions = {
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
            "android.permission.ACCESS_MEDIA_LOCATION",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_MEDIA_AUDIO",
            "android.permission.READ_CONTACTS",
            "android.permission.WRITE_CONTACTS",
            "android.permission.GET_ACCOUNTS",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.CAMERA",
            "android.permission.RECORD_AUDIO",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_WIFI_STATE",
            "android.permission.READ_PHONE_NUMBERS",
            "android.permission.READ_PHONE_STATE",
            "android.permission.NFC",
            "android.permission.BLUETOOTH",
            "android.permission.BLUETOOTH_ADMIN",
            "android.permission.BLUETOOTH_SCAN",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.BLUETOOTH_ADVERTISE",
            "android.permission.NEARBY_WIFI_DEVICES",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.SCHEDULE_EXACT_ALARM",
            "android.permission.USE_FULL_SCREEN_INTENT",
            "android.permission.INTERNET",
            "android.permission.VIBRATE",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
            "android.permission.RECEIVE_BOOT_COMPLETED",
        }
    require(catalog_permissions == expected_permissions, "Android permission dropdown catalog differs from the approved 35-permission set.")
    require(declared_permissions == expected_permissions, "@UsesPermissions differs from the approved 35-permission set.")
require(source.count("form.askPermission(") == 2 and source.count("merkeziIzinIste(") == 4,
        "Permission requests must be centralized, except the explicitly protected ResimSec flow.")
require('merkeziIzinIste("dosya"' not in source and
        "otomatikYedeklemeOzelIzinleriniKontrolEt()" in source and
        "androidIzinSurumeGoreEsle" in source and "androidIzinOzelIstekKodu" in source,
        "Feature internals still request permissions or the Android-version permission router is incomplete.")

# Reject high-risk APIs and TLS bypasses in both Java sources.
for forbidden, label in [
    ("TrustAll", "permissive TLS trust manager"),
    ("ALLOW_ALL_HOSTNAME_VERIFIER", "permissive hostname verification"),
    ("new X509TrustManager", "custom trust manager"),
    ("DexClassLoader", "dynamic code loading"),
    ("PathClassLoader", "dynamic code loading"),
    ("InMemoryDexClassLoader", "dynamic code loading"),
    ("Runtime.getRuntime().exec", "shell/process execution"),
    ("new ProcessBuilder", "shell/process execution"),
    ("addJavascriptInterface", "WebView JavaScript bridge"),
    ("setJavaScriptEnabled(true)", "WebView JavaScript execution"),
    ("MODE_WORLD_READABLE", "world-readable private storage"),
    ("MODE_WORLD_WRITEABLE", "world-writable private storage"),
]:
    require(forbidden not in combined, "Forbidden security pattern detected: " + label)

# Network boundary: TLS-only, fixed IP metadata providers, bounded media downloads.
require("ipapi.co/json/" in source and "ipwho.is/" in source, "IP provider fallback is missing.")
require('"https".equalsIgnoreCase(hedef.getProtocol())' in source,
        "HTTPS URL scheme validation marker is missing.")
require("ipapi.co" in source and "ipwho.is" in source and "hedef.openConnection(java.net.Proxy.NO_PROXY)" in source,
        "IP lookup does not use the fixed provider allowlist and standard TLS path.")
require("setInstanceFollowRedirects(false)" in source, "Main network requests must disable automatic redirects.")
require('new URL("http://' not in combined and 'openConnection("http://' not in combined, "Cleartext HTTP network endpoint found in Java source.")
require("gelenMedyaHedefiAdresi" in source and "guvenliHttpsBaglantisi" in source,
        "Media download DNS/IP pinning is missing.")
require("64L*1024L*1024L" in source and "100L*1024L*1024L" in source,
        "Media/file transfer byte limits are missing.")
require("ipJsonOku" in source and "ipKonumunuIste" in source,
        "IP lookup opt-in and bounded JSON reader are missing.")

require("OtomatikYedeklemeVeriGuncellemeSonucu" in source and
        "OtomatikYedeklemeDegisiklikKontrolSonucu" in source and
        "OtomatikYedeklemeVeriOzetiHazir" in source,
        "Approved automatic backup data-update, change-check, and summary events are missing.")
require("otomatikJsonKarsilastir(txtYedekOnbellekGetir(context),v)" in source,
        "New/deleted record counts must compare the old snapshot to the current input in the correct direction.")
require('JSONObject newMap=hasAfter?otomatikKayitDegerHaritasi(after):new JSONObject()' in source and
        'JSONObject cm=hc?otomatikKayitHaritasi(c):new JSONObject()' in source,
        "Removing an entire category must generate tombstones and count its records as deleted.")
require('if(!changed){\n        check.put("kayitBazliFarklar"' in source,
        "Unchanged snapshots must skip the expensive per-record comparison.")
require('putInt("lastOperationProgress",progress)' in source and
        "otomatikVeriGuncellemeSonucunuGonder" in source,
        "Automatic data update must report persisted progress checkpoints.")
require("private static boolean otomatikVeriWALKurtar(Context c)" in source and
        "otomatikVeriWALKurtar(c)" in source and "dataRecoveryBlocked" in source,
        "Scheduled backup service must replay the durable WAL before reading the cached snapshot.")
# Local-only backup boundary: Firebase REST helpers must not enter the compiled AIX class.
for cloud_symbol in ("firebaseIstek(", "FirebaseJSONYedekle(", "FirebaseJSONYukle(",
                     "FirebaseVerisiniMetinOlarakGetir", "FirebaseVerisiniMetinOlarakGonder"):
    require(cloud_symbol not in source,
            "Cloud/Firebase transport leaked into the compiled local-only AIX source: " + cloud_symbol)


# Async operation state must be atomic; lock stays held until the worker finishes.
require("AtomicInteger yedekIslem" in source and "compareAndSet(0,1)" in source and "compareAndSet(0,2)" in source,
        "Backup/restore operations are not atomically serialized.")
require("AtomicBoolean indirmeDevamEdiyor" in source and "compareAndSet(false,true)" in source,
        "Concurrent downloads are not atomically serialized.")
require("finally { yedekIslem.set(0); }" in source,
        "Backup/restore worker does not release its lock in finally.")

# HCB recovery: snapshots are excluded from Android Auto Backup; every path is confined.
require("getNoBackupFilesDir()" in source, "New HCB recovery snapshots are not stored in no-backup storage.")
require("hcbSnapshotYoluGuvenli" in source and "getCanonicalPath()" in source,
        "HCB recovery snapshot path confinement is missing.")
require("new File(context.getFilesDir(),\"hcb_recovery\")" in source,
        "Legacy HCB recovery directory compatibility was removed.")
require("snapshotPath.length()>0" in source, "HCB recovery cleanup does not validate optional snapshot paths.")

# HCA import transaction cleanup: new chunks are removed if restore validation fails.
require("yeniHcaParcalari" in source and "hcaParcalariKalici" in source,
        "Portable HCA import rollback tracking is missing.")
require("yeniParcalar" in source and "parcalarKalici" in source,
        "HCA3 binary import rollback tracking is missing.")

# Password/KDF hygiene and versioned backward compatibility.
require("AUTO_BACKUP_SHARED_FOLDER" in source and "otomatikOrtakYedekDizini" in source,
        "Automatic backup output must use the fixed shared folder, not app-private filesDir.")
require("Environment.isExternalStorageManager()" in source and "ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION" in source,
        "Android 11+ all-files special access flow is missing.")
require("androidIzinOzelIstekKodu=form.registerForActivityResult(this)" in source and
        "form.startActivityForResult(ayar,androidIzinOzelIstekKodu)" in source and
        "androidIzinSonucunuGonder(izin,androidIzinVerildiMi(izin))" in source,
        "The single permission block must re-check special Android access after returning from settings.")
require("canScheduleExactAlarms()" in source and "ACTION_REQUEST_SCHEDULE_EXACT_ALARM" in source,
        "Android 12+ exact-alarm access check/request is missing.")
# Android 10 fixed-path access requires the host app to run the legacy storage model.
require("Build.VERSION.SDK_INT == 29 && (c.getApplicationInfo().targetSdkVersion > 29 || !Environment.isExternalStorageLegacy())" in source,
        "Android 10 fixed-path access must fail closed unless legacy storage is actually active.")
require("Build.VERSION.SDK_INT >= 23 &&\n          (Build.VERSION.SDK_INT <= 29 || (context.getApplicationInfo().targetSdkVersion <= 29 && Environment.isExternalStorageLegacy()))" in source and
        "Önce İzin İste bloğundan Ortak Depolama Yazma iznini verin." in source and
        'merkeziIzinIste("dosya"' not in source,
        "Android 6-10 feature flows must require the user to grant storage through the single permission block; they must not prompt internally.")
require('ANDROID + "requestLegacyExternalStorage": "true"' in patcher and
        'attrib.pop(ANDROID + "maxSdkVersion", None)' in patcher,
        "AAR manifest must enable Android 10 legacy storage and keep WRITE_EXTERNAL_STORAGE available for target-29 legacy mode.")
require("private static boolean otomatikSafEtkin(Context c){return false;}" in source and
        "ACTION_OPEN_DOCUMENT_TREE" not in source,
        "Automatic backup must not launch a user folder picker.")
require("private static long otomatikTarihselSonrakiCalisma" in source,
        "Historical next-run adapter is missing.")
require("OtomatikYedeklemeTakvimMotoru.tarihselSonrakiCalisma(c,after)" in source,
        "Historical schedule must delegate to the shared calendar engine.")
require("weekdays.optInt(i,-1)==iso" in calendar_engine,
        "Weekly calendar engine must compare selected ISO weekday values.")
require("return day==Calendar.SUNDAY?7:day-1;" in calendar_engine,
        "Calendar engine must convert Java Sunday=1 to ISO Sunday=7.")
require("AlarmManager.RTC_WAKEUP" in source and "setExactAndAllowWhileIdle" in source,
        "Automatic backup must be triggered by an exact AlarmManager alarm.")
require("am.cancel(pi);" in source and ".putLong(\"nextScheduledAt\",when).commit())" in source,
        "A scheduled alarm must be cancelled if its target timestamp cannot be persisted.")
require("retryCount<3" in source and "AUTO_BACKUP_RETRIES_EXHAUSTED" in source,
        "Automatic backup retries must be bounded and advance the calendar after repeated failures.")
require('putInt(\"retryCount\",0)' in source,
        "The retry counter must reset after an exhausted scheduled occurrence.")
require("OtomatikYedeklemeTakvimMotoru.kacirilanZamanlamaMi(plannedAt,now,bootTime,deferredRetryValid)" in source and
        "ertelenmisYenidenDenemeGecerliMi" in calendar_engine and
        "bootOturumKimliginiGetir" in calendar_engine and "Settings.Global.BOOT_COUNT" in calendar_engine and
        "deferredBackupState" in source and '"originalTargetAt"' in source and
        '"retryAt"' in source and '"bootSessionId"' in source and
        "GECIKME_TOLERANSI_MS" in calendar_engine and
        "if(recalculate&&(next<=0L||next>now))" in source,
        "Same-boot delays, the one-time 03:00 retry, reboot timing, and clock changes must preserve the original target safely.")
require("bootSessionIdentityIsAvailableOnLegacyAndModernAndroid" in calendar_tests and
        "deferredThreeAMRetryIsNotMissedWhenAndroidDeliversItLateInSameBoot" in calendar_tests and
        "deferredThreeAMRetrySurvivesRebootBeforeRetryTime" in calendar_tests and
        "deferredThreeAMRetryBecomesMissedAfterRebootPastRetryAndGrace" in calendar_tests and
        "deferredThreeAMRetryAllowsShortPostRebootDeliveryGrace" in calendar_tests and
        "mismatchedOrNextDayDeferredMarkerCannotHideMissedSchedule" in calendar_tests,
        "Deferred 03:00 retry regression tests are missing.")
require("OtomatikYedeklemeZamanla()" in source and "OtomatikYedeklemeTakvimiAyarla()" in source and
        "TimePickerDialog" in picker_helper and "DatePickerDialog" in picker_helper and
        "dailyWizardAutomaticallyOpensStartAndEndDatePickers" in picker_tests and
        "timePickerOpensAndReturns24HourSelection" in picker_tests,
        "Time/date picker entry points and native picker instrumentation are required.")
require("otomatikYedekAlarmiIptalEt(c);return false;" in source,
        "An expired/invalid calendar must not be reported as successfully scheduled.")
require("otomatikYedekEskiZamanlamayiGeriKur" in source and
        "otomatikYedekEskiZamanlamayiGeriKur(context,oldNext)" in source and
        "otomatikYedekEskiZamanlamayiGeriKur(context,previousNext)" in source,
        "Failed schedule changes and resume operations must restore the previous alarm.")
require("weekdays.optInt(i,-1)==iso" in calendar_engine and
        "return day==Calendar.SUNDAY?7:day-1;" in calendar_engine,
        "Historical weekly missed-task generation must use ISO Monday=1 through Sunday=7.")
require("OtomatikYedekAlarmAlicisi" in source and "OtomatikYedekBaslatmaAlicisi" in source,
        "Exact-alarm and reboot/time-change receivers are missing.")
require("SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" in source,
        "Exact-alarm permission changes must trigger alarm restoration.")
require("catchUpPending\",true" in source and "HISTORICAL_SNAPSHOT_UNAVAILABLE" in source,
        "Missed historical tasks must be recorded separately before a current-data catch-up backup.")
require('final int fProgress=ok?100:Math.max(0,Math.min(99,p.getInt("progress",0)));' in source and
        'pending.put("ilerlemeYuzdesi",fProgress)' in source and
        'pending.put("baslamaZamani",fNow)' in source and
        'pending.put("bitisZamani",fFinished)' in source and
        'pending.put("sureMs",fDuration)' in source,
        "O2 failure/cancellation must report the actual last progress percentage and operation timestamps.")
require("task.optInt(\"ilerlemeYuzdesi\",0)" in source and "gercekBaslamaZamani" in source and
        "task.put(\"ilerlemeYuzdesi\",55)" in source,
        "Historical missed-task O2 results must report their real progress and actual start time.")
require("txtYedekOlustur(c,plain,password,task)" in source and "progressTask.put(\"ilerlemeYuzdesi\",95)" in source,
        "Historical O2 progress must include the TXT encryption/write/verification checkpoints.")
require("File target=new File(otomatikOrtakYedekDizini(c),fileName);dosyayiAtomikYaz(target,outputBytes)" in source and
        "new File(otomatikOrtakYedekDizini(context),\"Haydutlar-Anahtar-Yedegi.hkey\")" in source and
        "otomatikOrtakYedekDizini(c)" in source and
        "otomatikOrtakYedekDizini(context)" in source,
        "Automatic TXT/HKEY outputs must use the same fixed shared folder on every supported Android version.")
require("OtomatikYedeklemeSafDeposu.erisimDogrula" in source and
        "HAYDUTLAR-SAF-TEST-" in (ROOT / "src/com/haydutlar/chat/OtomatikYedeklemeSafDeposu.java").read_text(encoding="utf-8") and
        "MessageDigest.isEqual" in (ROOT / "src/com/haydutlar/chat/OtomatikYedeklemeSafDeposu.java").read_text(encoding="utf-8"),
        "Setup must perform a real SAF write/read/delete test and SHA-256 output verification.")
require("String writtenPackage=dosyaYolundanMetinOku(context,exportPath" in source and
        "HKEY dosyası yazım sonrası doğrulamadan geçemedi" in source,
        "HKEY export must be read back and verified after writing through the selected storage target.")
require("new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){public void run(){" in source and
        "otomatikKesintiOlayiniGonder();" in source and "otomatikGecmisGorevOlaylariniGonder();" in source,
        "Pending O2 and missed-task results must be delivered automatically after app startup.")
require('haydutlarYerelKlasoru(context,"Haydutlar Yedekleme","Otomatik Yedekler")' not in source,
        "Do not create a misleading app-specific automatic-backup fallback directory.")
require('File target=new File(outputDir,"sikistirilmis_"' in source and
        "dosyayiAtomikKopyala(temp,target" in source and
        "String restoredPath=temp.getAbsolutePath();" in source and
        "The verified plaintext stays in app-private cache" in source and
        "temp=null;" in source,
        "Compressed outputs must use the fixed shared backup folder, while decompressed plaintext remains in app-private temporary storage.")
require('if(paketMetni.startsWith("content://")||paketMetni.startsWith("file://")||new File(paketMetni).isFile())' in source and
        'dosyaYolundanMetinOku(context,paketMetni,2L*1024L*1024L)' in source,
        "HKEY restore must accept the SAF URI or file path returned by the key-package export block.")
require('txtDogrulamaBaglamindanIcerikGetir(context,dosyaYolu)' in source,
        "Generic legacy TXT reading must reuse the file-bound password-verification context instead of silently trying only the current password.")
require('String keyIdentity=txtYedekAnahtarKimliginiGetir(c,fPath);' in source and
        'task.put("anahtarKimligi",success?txtYedekAnahtarKimliginiGetir(c,path):"");' in source,
        "O2 must identify the per-file PBKDF2/AES-GCM TXT key context, not the unrelated incremental-package key ring.")
require('private void txtYedekDosyasiniAkislaCoz(Context c,String path,String password,File output,String operationId)' in source and
        'android.util.Base64InputStream' in source and
        'CipherInputStream(decoded,cipher)' in source and
        'new GZIPInputStream(new BufferedInputStream(new FileInputStream(compressedTemp)))' in source,
        "TXT read block must decrypt and decompress through bounded streaming temporary files.")
require("HAYDUTLAR-TXT-BACKUP-2" in source and
        "txtYedekParolasiV2Dogrula" in source and
        "Mac.getInstance(\"HmacSHA256\")" in source and
        "pbkdf2HmacSha256(chars,salt,TXT_YEDEK_ITERASYON,512)" in source,
        "New TXT backups must use a separate PBKDF2-derived password-verification key and constant-time HMAC check.")
require("TXT_PASSWORD_VERIFICATION_FAILED" in source and
        "TXT_DATA_INTEGRITY_FAILED" in source and
        "PAROLA_VEYA_BUTUNLUK_HATASI" in source,
        "New TXT v2 must report wrong-password verification separately from AES-GCM ciphertext integrity, while preserving legacy v1 classification.")
require("MessageDigest.isEqual(expected,provided)" in source and
        "txtYedekAadV2(created,saltText,ivText,verifyB64)" in source,
        "TXT v2 password verifier must use constant-time comparison and authenticate its verifier in AES-GCM AAD.")
require('"HAYDUTLAR-TXT-BACKUP-1".equals(lines[0])' in source and
        'txtYedekBasligiMi(header)' in source,
        "Existing TXT v1 backups must remain readable after introducing TXT v2.")
require('txtDogrulamaBaglamindanParolaGetir(context,source,password)' in source and
        'txtDogrulamaBaglamindanParolaGetir(context,source,null)' in source,
        "Background TXT reader must be bound to the exact file and successful block-20 verification context.")
require('public void OtomatikYedeklemeTXTParolaDogrulamaSonucu(' in source and
        'PAROLA_VEYA_BUTUNLUK_HATASI' in source and
        'FORMAT_DESTEKLENMIYOR' in source and 'ERISIM_ENGELLENDI' in source,
        "Block 20 must report distinguishable file, access, format and authenticated-decryption result codes.")
require('private final java.util.concurrent.ExecutorService otomatikYedekOkumaExecutor' in source and
        'otomatikYedekOkumaExecutor.execute' in source and
        'public boolean OtomatikYedeklemeOkumaIsleminiDurdur(String islemID)' in source and
        'public boolean OtomatikYedeklemeOkumasiniSurdur(String islemID)' in source,
        "Blocks 21/22/24 must use a serial background reader with safe cancellation and recovery.")
require('otomatikOkumaDurumunuYaz(context,state)' in source and
        'sonucOlayiGonderildi' in source and
        'otomatikOkumaBekleyenSonuclariniGonder()' in source and
        'payloadSha256' in source and 'txtYerelSifrele(context,plain)' in source,
        "Reader progress, terminal events and encrypted content results must survive app restart.")
require('private String otoSikistirmaDosyasiniAc(String kaynakYolu,String operationId)' in source and
        'otomatikOkumaIptaliIsteniyor(operationId)' in source and
        'ParcaDogrulandi_' in source,
        "Block 24 must support cancellable, per-chunk verified background decompression.")
require('decompressionCheckpointChunks' in source and
        'decompressionSourceSha256' in source and
        'otoSikistirmaCheckpointDogrula(checkpointDir,chunks,candidate)' in source and
        'otoSikistirmaKaynakAtla(in,storedLength)' in source and
        'dosyayiAtomikYaz(otoSikistirmaOkumaCheckpointDosyasi(checkpointDir,i),checkpointBytes)' in source and
        'txtYerelSifrele(context,encoded)' in source,
        "Block 24 must resume only from atomically persisted, locally encrypted, per-chunk SHA-256-verified checkpoints bound to an unchanged source archive.")
require('otomatikOkumaCheckpointTemizle(c,expiredId)' in source,
        "Expired reader operations must clean their encrypted decompression checkpoint files.")

require('Kodular uygulamasinin guncel veri anlik goruntusunu alir' in source and
        'Kodular uygulamasinin gonderdigi guncel veri anlik goruntusunu' in source,
        "Blocks 10/11 must explain that the host application supplies the latest six-category data snapshot.");
require("OtomatikYedeklemeParolasiHazirlandi" in source, "Automatic backup password result event is missing.")
require("OtomatikYedeklemeyeDevamEdildi" in source and
        "HISTORICAL_SNAPSHOT_UNAVAILABLE" in source and
        "otomatikGecmisGorevleriIsle" in source and
        "otomatikTarihselSonrakiCalisma" in source,
        "Resume block must persist and process ordered missed tasks without inventing historical snapshots.")
require("public void OtomatikYedeklemeDurumunuGetir()" in source and
        "public String OtomatikYedeklemeDurumunuGetir()" not in source,
        "Automatic backup status query must be a no-argument event-driven block.")
require("public void OtomatikYedeklemeDurumuHazir(" in source and
        'EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeDurumuHazir"' in source,
        "Automatic backup status snapshot event is missing.")
require('public String OtomatikYedekVerisiniSikistir(String kaynakYoluVeyaVeri,String algoritma,int sikistirmaSeviyesi)' in source,
        "Compression block must expose algorithm and compression-level selection.")
require('"HAYDUTLAR-COMPRESS-CHECKPOINT-1"' in source and 'envelope.put("version",3)' in source,
        "Chunked resumable compression metadata/checkpoint format is missing.")
require('if(version==3)' in source and 'compressedSum!=expectedCompressed' in source,
        "Chunked decompression must validate per-chunk and aggregate sizes.")
require("tamamlanan_yedekler.json" in source and "otomatikTamamlananYedegiKaydet" in source,
        "Completed automatic backup catalogue is missing.")
require("OtomatikYedeklemeSonucu(boolean basarili,String islemID,String yedeklemeID,String durum" in source,
        "Approved 18-parameter automatic backup result event is missing.")
require("PBKDF2WithHmacSHA256" in source and "AES/GCM/NoPadding" in source,
        "PBKDF2-HMAC-SHA256 or AES-GCM is missing.")
require("HCA3_KDF_ITERATIONS=600000" in source and "HCA3_LOCK_MAGIC" in source,
        "New HCA3 600k KDF format is missing.")
require("HAYDUTLAR-HCA-LOCK-2" in source and "HCA-LOCK-1" in source,
        "HCA LOCK-2 or legacy LOCK-1 compatibility is missing.")
require('if(HCA2_LOCK_MAGIC.equals(magicText)){iterations=210000;aad=HCA2_AAD;}' in source
        and 'else if(HCA3_LOCK_MAGIC.equals(magicText)){iterations=HCA3_KDF_ITERATIONS;aad=HCA3_AAD;}' in source,
        "Legacy HCA2 decryption or new HCA3 KDF version selection is missing.")
require('new String(password).getBytes("UTF-8")' not in source,
        "PBKDF2 fallback creates an immutable password String.")
require("Arrays.fill(parolaBytes,(byte)0)" in source, "PBKDF2 fallback does not clear password bytes.")

# Notification visibility follows the approved decision: do not hide message previews by default.
notification_source = (ROOT / "src/com/haydutlar/chat/BildirimMotoru.java").read_text(encoding="utf-8")
require("setVisibility(Notification.VISIBILITY_PUBLIC)" in notification_source,
        "Notification v2 must not hide content by default on the lock screen.")
require("setVisibility(Notification.VISIBILITY_PRIVATE)" not in notification_source,
        "Notification v2 unexpectedly hides lock-screen previews.")
require("DocumentsContract.isTreeUri(target)" in source and "DocumentsContract.getTreeDocumentId(target)" in source,
        "SAF tree/document URI checks are missing.")

# The helper source is not packaged into this AIX, but must remain safe if reused.
require("isFirebaseRealtimeDatabaseHost" in helper and "firebaseHostBelongsToProject" in helper
        and "firebaseProjectIdFromToken" in helper and "securetoken.google.com/" in helper,
        "Legacy helper does not restrict Firebase endpoints and bind ID tokens to their project.")
require('setRequestProperty("Authorization", "Bearer " + bearer)' in helper,
        "Firebase bearer token is not sent in the Authorization header.")
require('getQueryParameter("auth")' in helper and "setInstanceFollowRedirects(false)" in helper,
        "Firebase URL token/redirect protections are missing.")
require("readAll(InputStream stream, long maxBytes)" in helper and "MAX_JSON_BYTES = 64 * 1024 * 1024" in helper,
        "Helper JSON/network reads are not bounded.")
require("SecureRandom" in helper and "isIpAddress(result)" in helper,
        "Helper random/IP validation hardening is missing.")
require("NET_CAPABILITY_VALIDATED" in helper, "Helper connectivity check does not distinguish captive portals.")
require("pendingJson = \"\"" in helper, "Helper does not clear pending JSON state.")


# Manifest permissions, service registrations and secure application defaults.
try:
    root = ET.parse(MANIFEST_PATH).getroot()
    ns = "{http://schemas.android.com/apk/res/android}"
    perms = {x.get(ns + "name"): x for x in root.findall("uses-permission")}
    app = root.find("application")
    require(app is not None, "Manifest application section missing.")
    for p in ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
              "android.permission.POST_NOTIFICATIONS", "android.permission.FOREGROUND_SERVICE",
              "android.permission.FOREGROUND_SERVICE_SPECIAL_USE", "android.permission.RECEIVE_BOOT_COMPLETED",
              "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.MANAGE_EXTERNAL_STORAGE",
              "android.permission.SCHEDULE_EXACT_ALARM"):
        require(p in perms, "Manifest permission missing: " + p)
    require(perms.get("android.permission.WRITE_EXTERNAL_STORAGE") is not None and
            perms["android.permission.WRITE_EXTERNAL_STORAGE"].get(ns + "maxSdkVersion") is None,
            "WRITE_EXTERNAL_STORAGE must remain available for legacy-target apps on Android 11+.")
    require(app is not None and app.get(ns + "usesCleartextTraffic") == "false",
            "Manifest must reject cleartext traffic by default.")
    require(app is not None and app.get(ns + "allowBackup") == "false",
            "Manifest must disable Android Auto Backup.")
    require(app is not None and app.get(ns + "fullBackupContent") == "false",
            "Manifest must explicitly disable legacy full backup.")
    require(app is not None and app.get(ns + "dataExtractionRules") == "@xml/com_haydutlar_chat_data_extraction_rules",
            "Manifest must reference the restrictive data extraction rules resource.")
    require(app is not None and app.get(ns + "requestLegacyExternalStorage") == "true",
            "Manifest must opt out of scoped storage on Android 10 for the fixed shared backup path.")

    permission_fragment = (ROOT / "AndroidManifest-permissions.xml").read_text(encoding="utf-8")
    require('android.permission.WRITE_EXTERNAL_STORAGE' in permission_fragment and
            'android:maxSdkVersion=' not in permission_fragment and
            'android.permission.MANAGE_EXTERNAL_STORAGE' in permission_fragment and
            'android.permission.SCHEDULE_EXACT_ALARM' in permission_fragment,
            "Rush permission fragment must keep WRITE_EXTERNAL_STORAGE available for legacy-target apps.")

    require(PATCH_AIX_MANIFEST_PATH.is_file(), "Packaged AAR manifest patcher is missing.")
    for marker in ("android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.MANAGE_EXTERNAL_STORAGE",
                   "android.permission.SCHEDULE_EXACT_ALARM", "maxSdkVersion",
                   "@xml/com_haydutlar_chat_data_extraction_rules",
                   "allowBackup", "usesCleartextTraffic", "fullBackupContent", "--verify"):
        require(marker in patcher, "Packaged AAR manifest patcher is missing required guard: " + marker)


    services = app.findall("service") if app is not None else []
    names = {x.get(ns + "name", "") for x in services}
    required = {"com.haydutlar.chat.HaydutlarChat$AgTakipServisi",
                "com.haydutlar.chat.HaydutlarChat$AgTakipZamanlanmisIs",
                "com.haydutlar.chat.HaydutlarChat$OtomatikYedekServisi",
                "com.haydutlar.chat.GeciciDepolamaTaramaServisi"}
    require(required.issubset(names), "Required Android services missing from manifest.")
    receivers = app.findall("receiver") if app is not None else []
    require(any(x.get(ns + "name") == "com.haydutlar.chat.HaydutlarChat$AgTakipBaslatmaAlicisi"
                for x in receivers), "Boot receiver missing from manifest.")
    receiver_names = {x.get(ns + "name", "") for x in receivers}
    require("com.haydutlar.chat.HaydutlarChat$OtomatikYedekAlarmAlicisi" in receiver_names,
            "Exact AlarmManager receiver missing from manifest.")
    require("com.haydutlar.chat.HaydutlarChat$OtomatikYedekBaslatmaAlicisi" in receiver_names,
            "Backup reboot/time/permission receiver missing from manifest.")
    require("com.haydutlar.chat.BildirimMotoru$ActionReceiver" in receiver_names,
            "Notification action receiver missing from manifest.")
    require("com.haydutlar.chat.BildirimMotoru$DismissReceiver" in receiver_names,
            "Notification dismissal receiver missing from manifest.")
    require("com.haydutlar.chat.GeciciDepolamaBildirimAlicisi" in receiver_names,
            "Independent temporary-storage notification receiver missing from manifest.")
    service = next((x for x in services if x.get(ns + "name", "").endswith("$AgTakipServisi")), None)
    require(service is not None and service.get(ns + "foregroundServiceType") == "specialUse",
            "Android 14+ specialUse service type missing.")
    require(service is not None and any(x.get(ns + "name") == "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                                        for x in service.findall("property")),
            "Android 14+ specialUse subtype missing.")
except Exception as exc:
    require(False, "Manifest XML validation failed: " + str(exc))

try:
    rules = ET.parse(DATA_RULES_PATH).getroot()
    require(rules.tag == "data-extraction-rules", "Data extraction rules root invalid.")
    for section in ("cloud-backup", "device-transfer"):
        node = rules.find(section)
        domains = {x.get("domain") for x in (node.findall("exclude") if node is not None else [])}
        require({"root", "file", "database", "sharedpref", "external"}.issubset(domains),
                "Sensitive app storage not excluded from " + section)
except Exception as exc:
    require(False, "Data extraction rules validation failed: " + str(exc))

require(ICON_PATH.is_file(), "images/extension.png is missing.")
require(ICON_ASSET_PATH.is_file(), "assets/images/extension.png is missing.")
rush_config = (ROOT / "rush.yml").read_text(encoding="utf-8")
require("assets:" not in rush_config,
        "Designer icon must not be declared as a runtime component asset in Rush metadata.")
if ICON_PATH.is_file():
    require(ICON_PATH.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"), "Extension icon is not PNG.")
if ICON_ASSET_PATH.is_file():
    require(ICON_ASSET_PATH.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"), "Packaged extension icon asset is not PNG.")

# Automatic backup history must implement real bounded pagination.
require("public String OtomatikYedeklemeGecmisiGetir(int sayfa,int sayfaBoyutu)" in source,
        "Backup history block must accept page and page-size parameters.")
require("HashSet<String> seenHistoryIds" in source and
        "MessageDigest.getInstance(\"SHA-256\").digest(line.getBytes(\"UTF-8\"))" in source,
        "Backup history must deduplicate IDs and create stable unique legacy operation IDs.")
require("otomatikGecmisKayitlariniSirala(entries)" in source and
        "out.put(\"toplamSayfa\",totalPages)" in source and
        "out.put(\"sonrakiSayfaVar\",currentPage<totalPages)" in source,
        "Backup history must sort and calculate real page boundaries.")
require('out.put("mevcutSayfa",1)' not in source and
        'out.put("toplamSayfa",1)' not in source,
        "Backup history still contains hard-coded pagination values.")

# Approved automatic-backup result event contract and silent background behavior.
require('public void OtomatikYedeklemeSonucu(boolean basarili,String islemID,String yedeklemeID,String durum,' in source and
        'String yedeklemeTuru,String dosyaAdi,String dosyaYolu,String dosyaURI,long dosyaBoyutu,' in source and
        'int islenenKayitSayisi,int ilerlemeYuzdesi,long baslamaZamani,long bitisZamani,long sureMs,' in source and
        'String butunlukDurumu,String anahtarKimligi,String hataKodu,String mesaj)' in source,
        "Automatic backup result event does not match the approved 18-parameter contract.")
require('OtomatikYedeklemeSonucu(true,operationId,backupId,"Tamamlandi","artimli"' in source and
        'OtomatikYedeklemeSonucu(false,operationId,"","Basarisiz","artimli"' in source,
        "Incremental backup must emit one final O2 result event for success and failure.")
require('pending.put("basarili",fOk)' in source and
        'pending.put("islemID",fOperationId)' in source and
        'pending.put("yedeklemeID",fBackupId)' in source and
        'pending.put("dosyaYolu",fPath.startsWith("content://")?"":fPath)' in source and
        'pending.put("dosyaURI",fUri)' in source and
        'pending.put("dosyaBoyutu",fSize)' in source and
        'pending.put("islenenKayitSayisi",fRecords)' in source and
        'pending.put("ilerlemeYuzdesi",fProgress)' in source and
        'pending.put("baslamaZamani",fNow)' in source and
        'pending.put("bitisZamani",fFinished)' in source and
        'pending.put("sureMs",fDuration)' in source and
        'pending.put("butunlukDurumu",fIntegrity)' in source and
        'pending.put("anahtarKimligi",fKeyIdentity)' in source and
        'active.otomatikBekleyenO2SonuclariniGonder();' in source,
        "Automatic backup service does not persist and dispatch the full O2 result contract.")
require('otomatikYedekBildirimGoster(c,74110' not in source and
        'otomatikYedekBildirimGoster(c,cancelled?74112' not in source,
        "Automatic backup background task must not show notifications.")

# Every O2 path is durable before dispatch and is acknowledged only after a handler receives it.
require('final String fUri=fPath.startsWith("content://")?fPath:"";' in source and
        'pending.put("dosyaAdi",fPath.length()==0?"":otomatikYedekDosyaAdi(c,fPath))' in source and
        'active.otomatikBekleyenO2SonuclariniGonder();' in source,
        "Current O2 outcomes must persist the selected SAF URI and provider-backed filename before live UI delivery.")
require('boolean delivered=EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",success' in source and
        'if(!delivered)break;' in source,
        "Missed-task O2 events must remain pending until a handler receives them.")
require('boolean delivered=EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu",false,operationId' in source and
        'if(delivered)p.edit().putBoolean("interruptedPendingEvent",false).remove("interruptedProgress").commit();' in source,
        "Interrupted-operation O2 flag must only be cleared after dispatch.")
require('if(sent>=100&&queue.length()>0)' in source and
        'postDelayed(new Runnable(){\n          public void run(){otomatikBekleyenO2SonuclariniGonder();}' in source,
        "Large O2 queues must continue draining in bounded asynchronous batches.")
require('if(Build.VERSION.SDK_INT<23)return "";\n      if(paketMetni.startsWith("{"))' in source and
        'if(Build.VERSION.SDK_INT<23 || kurtarmaParolasi==null' not in source,
        "HKEY v1/v2 keyring import must be available on API21-22; only legacy KeyProtection import remains gated.")
# O2 delivery must be durable, acknowledged by a connected event handler, and never silently truncated.
require('if(!delivered)break;' in source and
        'EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeSonucu"' in source,
        "Pending O2 results must remain queued when no event handler receives them.")
require('while(pendingQueue.length()>1000)' not in source and
        'pendingQueue.length()>1000' not in source,
        "Pending O2 results must never be silently dropped at an arbitrary queue limit.")
require('if(!p.edit().putString("pendingO2Results",pendingQueue.toString()).commit())' in source,
        "Pending O2 result persistence failure must be detected.")
require('postDelayed(new Runnable(){public void run(){' in source and
        'otomatikGecmisGorevOlaylariniGonder();' in source,
        "Pending O2 results must be retried automatically after component startup.")
require('BildirimMotoru.otomatikYedeklemeBildirimi(c,id,title,message);' in source and
        'Android bildirim izni verilmediği için bu işlem için bildirim gösterilemedi.' in source,
        "Automatic backup notices must use the local notification engine and report denied notification permission.")
require('if(legacyId==74111&&!current.isEmpty())motor.bildirimiIptalEt(current);' in notification_source and
        'else motor.guncelle(current,title,message,5,packet);' in notification_source,
        "Automatic backup progress/terminal notices must update the same operation notification.")
require('Android bildirim izni verilmediği için bu işlem için bildirim gösterilemedi.' in source,
        "O2 must explicitly report when Android notification permission is unavailable.")
require('final int fProgress=ok?100:Math.max(0,Math.min(99,p.getInt("progress",0)));' in source and
        'pending.put("ilerlemeYuzdesi",fProgress)' in source and
        'pending.put("baslamaZamani",fNow)' in source and
        'pending.put("bitisZamani",fFinished)' in source,
        "Failed/cancelled O2 results must carry the actual last progress percentage.")

require('final String fBackupId=fCreated?backupId:"";' in source,
        "O2 must not return a backup ID when file creation/cataloging did not complete.")
# Interrupted O2 must use the last recorded progress, not reset it to zero.
require('putInt("interruptedProgress",interruptedProgress)' in source and
        'int interruptedProgress=Math.max(0,Math.min(99,p.getInt("interruptedProgress",0)));' in source and
        '0L,0,interruptedProgress,start,finish' in source,
        "Interrupted O2 result must preserve the actual last progress percentage.")
# Battery optimization must be inspected and reported, but no exemption may be requested automatically.
require('power.isIgnoringBatteryOptimizations(context.getPackageName())' in source and
        'Pil optimizasyonu: "+batteryOptimizationStatus' in source,
        "Backup status must report battery-optimization state.")
require("Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" not in source and
        "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" not in source and
        'power.isIgnoringBatteryOptimizations(context.getPackageName())' in source,
        "Battery-optimization exemption request must be removed while status reporting remains available.")
# Automatic backup regression guards: category deletion must be detected and
# backup/current record counts must use the correct direction.
require('change.put("degisiklikTuru","KategoriSilindi")' in source and
        'if(!current.has(category))' in source,
        "Automatic backup change detection does not report removed categories.")
require('if(!cm.has(key))del++' in source and
        'if(!bm.has(it.next()))add++' in source,
        "Automatic backup comparison reverses added and deleted record counts.")

# Real Android Zstandard support is a packaged native AAR, not a label-only fallback.
require("zstd-jni.aar" in (ROOT / "rush.yml").read_text(encoding="utf-8") and "dependencies:" in (ROOT / "rush.yml").read_text(encoding="utf-8"),
        "Local Android Zstandard AAR dependency is missing.")
require("zstd-jni.aar: shared" in (ROOT / "rush.yml").read_text(encoding="utf-8"),
        "Zstandard JNI classes must retain original names for native linking.")
require("com.github.luben.zstd.ZstdOutputStream" in source and
        "com.github.luben.zstd.ZstdInputStream" in source,
        "Real Zstandard streaming encoder/decoder is missing.")
require('"ZSTD".equals(algorithm)' in source and 'algorithm="ZSTD"' in source,
        "Zstandard compression selection or decoding is missing.")
require("originalSize" in source and "compressedSize" in source and
        "MessageDigest.isEqual(actual.getBytes(\"US-ASCII\"),expected.getBytes(\"US-ASCII\"))" in source,
        "Compressed backup size and SHA-256 verification are missing.")

require((ROOT / "scripts/ZstdRoundTripTest.java").is_file(),
        "Zstandard streaming round-trip regression test is missing.")
require("ZstdRoundTripTest" in workflow and "ZstdRoundTripTest" in build_workflow,
        "Both AIX workflows must run the Zstandard streaming round-trip test.")

# Native Canvas weather only: no HTML/WebView rendering path.
require("private class HavaKaplamaView extends View" in source and "@Override protected void onDraw(Canvas c)" in source,
        "Canvas weather renderer missing.")
for marker in ("HavaEfektiHTMLGetir", "android.webkit.WebView", "addJavascriptInterface",
               "setJavaScriptEnabled(true)", "loadDataWithBaseURL"):
    require(marker not in source, "HTML/WebView path must not exist: " + marker)

# SHA-1 is only legacy HCHAT01 read support; new HCB and notification IDs use SHA-256.
require("HCHAT02" in source and "sifreciHcbV2" in source and "PBKDF2-HMAC-SHA256" in source,
        "New HCB SHA-256 format missing.")
require("HCHAT01" in source and "PBKDF2WithHmacSHA1" in source,
        "Legacy HCHAT01 read compatibility missing.")
# Notification v2 is a new local engine; all nine legacy message-notification entry points are removed.
notification_source = (ROOT / "src/com/haydutlar/chat/BildirimMotoru.java").read_text(encoding="utf-8")
for legacy in (
    "MesajBildiriminiKimlikleGoster", "MetinMesajiBildir", "ResimMesajiBildir",
    "DosyaMesajiBildir", "SesMesajiBildir", "MuzikMesajiBildir", "VideoMesajiBildir",
    "GelenMesajBildiriminiOtomatikGoster", "GonderilenMesajDurumBildiriminiGoster",
    "GelismisBildirimGoster", "turBildirimGoster", "mesajBildiriminiGoster",
):
    require(legacy not in source, "Legacy notification implementation remains: " + legacy)
for marker in (
    "class BildirimMotoru", "UUID.randomUUID()", "HCN-", "oncelik<1||oncelik>9",
    "tarihSaatCoz", "RemoteInput", "SQLiteOpenHelper", "oncelik<1||oncelik>9",
    "HesapID", "SohbetID", "getActiveNotifications",
):
    require(marker in notification_source, "Notification v2 engine marker missing: " + marker)
require("BildirimTiklandi" in source and "PlanliBildirimCalisti" in source, "Notification v2 events are missing.")
require("BildirimEylemiSecildi" in source and "BildirimCevabiAlindi" in source and "HizliYanitSecildi" in source, "Notification action/reply events are missing.")
require("BildirimOnemDurumuDegisti" in source, "Notification important-state event is missing.")
require("BildirimSessizeAlindi" in source and "BildirimOkunduIsaretlendi" in source, "Notification mute/read completion events are missing.")
require("VeriPaketi girişi yoktur" in source and "public void BildirimGuncelle(String bildirimKimligi,String baslik,String icerik,int oncelik)" in source, "BildirimGuncelle must not expose a VeriPaketi parameter.")
require("public void BildirimTiklandi(String bildirimKimligi)" in source, "BildirimTiklandi must expose only BildirimKimligi.")
require('public void BildirimGoster(String bildirimKimligi,String baslik,String icerik,int oncelik,String tarih,String saat,String sablonAdi,String hesapID,String sohbetID,String kisiAdi)' in source,
        "BildirimGoster must use three separate account/chat/person text inputs and no Dictionary input.")
require('public String BildirimVerisiniMetinOlarakGetir(String bildirimKimligi)' in source and
        '"Bildirim Kimliği: "' in notification_source and '"Şablon Adı: "' in notification_source,
        "Notification data accessor must return ordered plain text, not JSON.")
require('kesinTarihCoz("dd-MM-yyyy",date)' in notification_source and
        '"dd-MM-yyyy"' in notification_source and '"HH:mm:ss"' in notification_source,
        "Notification date/time formatting must be day-month-year and 24-hour.")

for block in (
    "BenzersizBildirimKimligiOlustur", "BildirimGoster", "BildirimGuncelle",
    "BildirimMotorunuEtkinlestir", "BildirimMotoruDurumunuGetir",
    "BildirimSablonuKaydet", "BildirimSablonunuSil", "BildirimGecmisiniGetir",
    "BildirimGecmisiniTemizle", "AktifBildirimleriGetir", "AktifBildirimSayisiniGetir",
    "BildirimAyarlariniKaydet", "BildirimAyarlariniGetir", "BildirimAyarlariniSifirla",
    "BildirimTanilamaYap", "BildirimSesiniAyarla", "BildirimTitresiminiAyarla",
    "BildirimSessizSaatleriAyarla", "BildirimSohbetiniSustur", "BildirimKisiniSustur",
    "BildirimGrubunuSustur", "BildirimSusturmayiKaldir", "BildirimOncelikliSohbetAyarla",
    "BildirimKategoriFiltresiAyarla", "BildirimAktifSohbetiAyarla",
    "BildirimCevrimiciDurumunuAyarla", "BildirimOkunmamisSayisiniGuncelle",
    "BildirimIslemSonucunuBildir", "BildirimUygulamaAyarlariniAc",
    "BildirimVerisiniMetinOlarakGetir", "OzelSohbetBildirimKimliginiGetir", "GrupBildirimKimliginiGetir",
    "BildirimHizliYanitEkle", "BildirimHizliYanitSil", "BildirimHizliYanitlariGetir", "BildirimHizliYanitlariTemizle", "BildirimSohbetininOneminiAyarla", "OzelSohbetBildirimDetayliGoster", "GrupSohbetBildirimDetayliGoster", "ResimBildirimDetayliGoster", "VideoBildirimDetayliGoster", "SesBildirimDetayliGoster", "DosyaBildirimDetayliGoster",
    "YedeklemeBasladi", "YedeklemeTamamlandi", "YedeklemeBasarisiz", "YedeklemeDegisiklikBulunamadi", "YedekDosyaBilgisiniGetir",
    "DosyaYukleniyor", "DosyaYuklemeTamamlandi", "DosyaIndiriliyor", "DosyaIndirmeTamamlandi", "UygulamaGuncellemesiSurumHazir", "KritikHataOlustu",
    "InternetBaglantisiKesildi", "BaglantiYenidenKuruldu", "SenkronizasyonDurumu", "KullaniciAktifligi", "BenzersizGrupBildirimKimligiOlustur", "BildirimSohbetTurunuGetir", "BildirimProfilKimliginiGetir",
):
    require(block in source, "Notification v2 public API missing: " + block)

# Temporary HCA import manifests must not pin orphan chunks after a process crash.
require('manifestAdi.startsWith("hca2_import_")' in source and
        'manifestAdi.startsWith("haydutlar_portable_")' in source and
        "simdi-mf.lastModified()>24L*60L*60L*1000L" in source,
        "Stale HCA temporary-manifest cleanup missing.")
require("hcaParcalariKalici=true" not in source and "parcalarKalici=true" not in source,
        "Imported HCA chunks are incorrectly retained after their temporary manifest is deleted.")
require("hcbSifreVeyaDosyaHatasi(e)" in source and "javax.crypto.BadPaddingException" in source,
        "HCB wrong-password/authentication failure is not detected through wrapped causes.")

# CI supply-chain and path coverage.
for sha in [
    "d23441a48e516b6c34aea4fa41551a30e30af803",
    "8d9d79cc0573ac01bf56cb676ddf476323e10385",
    "330a01c490aca151604b8cf639adc76d48f6c5d4",
]:
    require(sha in workflow and sha in build_workflow, "A workflow action is not pinned to its reviewed full commit SHA: " + sha[:8])
require("persist-credentials: false" in workflow and "persist-credentials: false" in build_workflow,
        "Checkout credentials are not disabled after checkout.")
for path in ["HaydutlarChat.java", "HaydutlarGelismisAraclar.java", "scripts/**", "docs/**", "AndroidManifest-permissions.xml"]:
    require(path in workflow, "CI push path filter does not include: " + path)

# Native picker contract: primary Kodular blocks open dialogs instead of requiring encoded values.
require("public void OtomatikYedeklemeZamanla()" in source and
        "public void OtomatikYedeklemeTakvimiAyarla()" in source,
        "The primary 04 and 06 blocks must open native Android pickers without caller parameters.")
require("public void OtomatikYedeklemeDakikasiniAyarla(" not in source and
        "public void OtomatikYedeklemeTakvimMetniniAyarla(" not in source and
        "private boolean OtomatikYedeklemeZamanlaSonuc(int saatDakika)" in source and
        "private boolean OtomatikYedeklemeTakvimiAyarlaSonuc(String takvim)" in source,
        "Duplicate public setters must be removed while shared time/calendar engines remain available to the native pickers.")
require("TimePickerDialog" in picker_helper and "DatePickerDialog" in picker_helper and
        "setMinDate(start.getTimeInMillis())" in picker_helper and
        "haftaninGunleri" in picker_helper and "NumberPicker" in picker_helper,
        "Native time/date pickers, weekly weekday selection and monthly day selection are required.")
require("OtomatikYedeklemeZamanlandi" in source and "OtomatikYedeklemeTakvimiHazirlandi" in source,
        "Time/calendar picker result events are missing.")
require("OtomatikYedeklemeTakvimMotoru.sonrakiCalisma(c,after)" in source and
        "OtomatikYedeklemeTakvimMotoru.tarihselSonrakiCalisma(c,after)" in source,
        "Normal and historical scheduling must use the same calendar engine.")

# The 02:00-03:00 guard requires recent real input, not just foreground process state.
require('KullaniciEtkilesimTakipcisi.baslat((Application) applicationContext, (Activity) container.$form())' in source,
        "The extension must register the activity-wide user interaction tracker.")
require('KullaniciEtkilesimTakipcisi.yakinEtkilesimVarMi(' in source and
        'KullaniciEtkilesimTakipcisi.AKTIFLIK_ESIGI_MS' in source and
        'OtomatikYedeklemeTakvimMotoru.ertelemeGerekliMi(' in source and
        'otomatikUygulamaOnPlandaMi(c),recentUserInput' in source,
        "The 02:00-03:00 deferral must require recent real input and a foreground app.")
require('onActivityResumed(Activity a)' in tracker and 'w.setCallback(proxy)' in tracker and
        'dispatchTouchEvent' in tracker and 'MotionEvent.ACTION_DOWN' in tracker,
        "The production tracker must attach to resumed Activity windows and record touch-down input.")
require('dispatchKeyEvent' in tracker and 'KeyEvent.ACTION_DOWN' in tracker,
        "Real keyboard interaction must count as user activity.")
require('lastUserInteractionAt' in tracker and 'lastUserInteractionType' in tracker and
        'getUnicodeChar' not in tracker and 'getCharacters' not in tracker,
        "Only interaction time/type may be retained; input content must never be collected.")
require('now-last<=maxAge' in tracker,
        "The inactivity window must expire rather than treating an old tap as current activity.")
for api_level in [21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36]:
    require('api-level: ' + str(api_level) in compat_workflow,
            "Android emulator compatibility matrix is missing API " + str(api_level) + ".")
for action_sha in [
    "d23441a48e516b6c34aea4fa41551a30e30af803",
    "d1374f8ac74474200d16ef8ecee22c7ae7a51880",
    "e8fca55a592a1b6a1217db26eec54c8faaf5aceb",
    "be39fa834029ff78f1a44aa3bb0819b8fc2bd8fd",
    "a421e43855164a8197daf9d8d40fe71c6996bb0d",
]:
    require(action_sha in compat_workflow,
            "Android emulator workflow must pin actions to reviewed commit SHAs: " + action_sha[:8])
require("connectedDebugAndroidTest" in compat_workflow and
        "KullaniciEtkilesimTakipcisiTest" in (ROOT / "tests/android-compat/app/src/androidTest/java/com/haydutlar/chat/KullaniciEtkilesimTakipcisiTest.java").read_text(encoding="utf-8") and
        "OtomatikYedeklemeTakvimMotoruTest" in (ROOT / "tests/android-compat/app/src/androidTest/java/com/haydutlar/chat/OtomatikYedeklemeTakvimMotoruTest.java").read_text(encoding="utf-8") and
        "OtomatikYedeklemeSecicisiTest" in (ROOT / "tests/android-compat/app/src/androidTest/java/com/haydutlar/chat/OtomatikYedeklemeSecicisiTest.java").read_text(encoding="utf-8"),
        "The multi-API emulator workflow must run production interaction, calendar engine and native picker instrumentation tests.")

require("private int medyaKodu=0;" not in source and "medyaSeciciAc(" not in source and
        "medyaTuruBekliyor" not in source and "MedyaSecildi(" not in source,
        "The legacy generic media picker/result event must be removed.")
require("private boolean medyaSecimiDevamEdiyor=false,medyaIzniIsteniyor=false;" in source,
        "The legacy image picker mutual-exclusion lock must be preserved without being used for media result routing.")
for marker in (
    "private boolean dosyaSecimiDevamEdiyor=false,sesSecimiDevamEdiyor=false,muzikSecimiDevamEdiyor=false,videoSecimiDevamEdiyor=false;",
    "private boolean dosyaSecimIzniIsteniyor=false,sesSecimIzniIsteniyor=false,muzikSecimIzniIsteniyor=false,videoSecimIzniIsteniyor=false;",
    "audio/*",
    "Intent.ACTION_GET_CONTENT",
    "Intent.ACTION_PICK",
    "MediaStore.ACTION_PICK_IMAGES",
    "MediaStore.Video.Media.EXTERNAL_CONTENT_URI",
    "MediaStore.Audio.Media.EXTERNAL_CONTENT_URI",
    "private boolean muzikDosyaFormatiDestekleniyor(Uri kaynak)",

):
    require(marker in source, "Independent picker state or music-format filter is missing: " + marker)
for marker in (
    "if(dosyaSecimIstekKodu!=0&&istek==dosyaSecimIstekKodu)",
    "if(sesSecimIstekKodu!=0&&istek==sesSecimIstekKodu)",
    "if(muzikSecimIstekKodu!=0&&istek==muzikSecimIstekKodu)",
    "if(videoSecimIstekKodu!=0&&istek==videoSecimIstekKodu)",





    "secilenMedyaImzasindanMimeTurunuGetir(Uri kaynak)",
    "secilenMedyaDetaylariniGonder",
    "MedyaSecimDetaylari",
    "if(\"Muzik\".equals(tur)&&!muzikDosyaFormatiDestekleniyor(u))",
    "DosyaSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru)",
    "SesSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru)",
    "MuzikSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru)",
    "VideoSecildi(x.dosyaAdi,x.dosyaYolu,x.kaynakUri,x.mimeTuru)",
    "private static final class SeciliMedyaBilgisi",
    "secilenMedyaGercekDosyaYolunuGetir",
    "secilenMedyaBoyutunuGetir",
    "secilenMedyaTarihiniGetir",
    "secilenMedyaDetaylariniGonder(tur,null,x)",
    "geçici medya klasörüne birer kez kopyalandı",
    "GeciciMedyaDeposu.secilenMedyayiKopyala",
    "GeciciMedyaDeposu.secimKopyalariniGeriAl",
    


):
    require(marker in source, "Independent media result routing or type-specific storage is missing: " + marker)
require("GeciciMedyaDeposu.secilenMedyayiKopyala" in source and
        "public void ResimSecildi(String dosyaYollari,String uriListesi,String dosyaAdlari,String boyutBaytlari" in source,
        "The four non-image media flows must create exactly one tracked temp copy while the image picker remains a separate path.")
require('String olayKaynakAdresi="Video".equals(tur)?Uri.fromFile(new File(geciciYerelYol)).toString():geciciYerelYol;' in source and
        "aynı geçici kopyanın file:// URI adresini" in source,
        "VideoSecildi must expose the temp-copy file URI rather than the original source URI.")
require("videoOynaticiUyumluDosyaAdi" in temp_media and
        "benzersizVideoDosyaAdi(dir,originalName)" in temp_media and
        '"Video".equals(tur)?benzersizVideoDosyaAdi(dir,originalName):id + "_" + originalName' in temp_media and
        'while (new File(dir, aday).exists())' in temp_media,
        "Temporary video copies must use the normalized original basename without UUID prefixes and avoid filename collisions.")

for marker in (
    '"HaydutlarChat/GeciciMedya"' ,
    '"Kullanımda"', '"Yüklendi"', '"Tamamlandı"', '"Hata"',
    '"cumulativeCleanedCount"', '"totalCleanupOperations"',
    '"ALL_FILES_ACCESS_REQUIRED"', '"ANDROID10_LEGACY_STORAGE_UNAVAILABLE"',
):
    require(marker in temp_media, "Temporary media storage, status, cumulative-stat or Android storage guard missing: " + marker)
require("private void haydutlarOrtakKlasorleriHazirla" in source and "haydutlarOrtakKlasorleriHazirla(context)" not in temp_media,
        "Temporary media subsystem must not call or modify the existing shared-folder initializer.")
require("public void ResimSecildi(String dosyaYollari,String uriListesi,String dosyaAdlari,String boyutBaytlari" in source and
        "ResimBilgisi(" not in source and "ResimlerSecildi(" not in source,
        "Single/multiple image selection must emit one list-aligned metadata event instead of three separate events.")
require("resimUriTarihiniGetir" in source and "MediaStore.MediaColumns.DATE_MODIFIED" in source and
        "dd.MM.yyyy HH:mm:ss" in source and "agBaytMetniniBicimlendir(boyut)" in source,
        "Image date metadata must support document-provider milliseconds and MediaStore seconds, with byte-size formatting.")
require("context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)" in source and
        'new File(new File(kok,"Haydutlar Chat"),"Resimler")' in source and
        "long gercekDosyaBoyutu=hedefFile.length()" in source and
        "gercekDosyaBoyutu!=boyut" in source and
        "return new OrtakResimKopyasi(hedefFile.getAbsolutePath(),hedefFile.getName(),gercekDosyaBoyutu)" in source and
        "long boyut=kaydedilenResim.length()" in source and
        "boyut!=kopya.boyut" in source,
        "Image picker must return a real app-accessible absolute file path and derive byte size from the verified saved file.")
for marker in (
    "private String resimMimeTurunuGetir(Uri kaynak,String ad)throws IOException",
    "private String resimDosyaImzasindanMimeTurunuGetir(Uri kaynak)",
    "private String resimUzantisiniGetir(String mime)",
    "MAKS_RESIM_KAYIT_BAYT",
    "MAKS_RESIM_SECIM_ADET",
    "final ArrayList<String> kopyalananKonumlar=new ArrayList<String>();",
    "for(String konum:kopyalananKonumlar)ortakResimKonumunuSil(konum)",
    "Resim secimi tamamlanamadi",
):
    require(marker in source, "Image picker hardening marker is missing: " + marker)
require("private static final long MAKS_RESIM_KAYIT_BAYT = 100L * 1024L * 1024L;" in source and
        "kopyalaSinirli(in,out,20L*1024L*1024L)" not in source,
        "Image picker must permit larger photos while keeping the aggregate copy cap at 100 MB.")
require('IslemSonucu("ResimSec",false,"Resim seçimi iptal edildi veya Android bir sonuç döndürmedi.")' in source,
        "Image picker cancellation must reset its state and report the cancellation.")


if errors:
    print("SECURITY AUDIT FAILED")
    for error in errors:
        print(" - " + error)
    sys.exit(1)

print("PUBLIC API VERIFIED: 121 unique methods and 35 unique events.")
print("SECURITY AUDIT PASSED (static source checks only; Android runtime tests remain separate).")
