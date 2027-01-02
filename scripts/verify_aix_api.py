#!/usr/bin/env python3
"""Verify that AIX Designer metadata matches source annotations and packaged bytecode."""
from __future__ import annotations

import io
import json
import re
import subprocess
import sys
import tempfile
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

EXPECTED_FUNCTIONS = 183
EXPECTED_EVENTS = 67
NS = "{http://schemas.android.com/apk/res/android}"
SOURCE = Path("src/com/haydutlar/chat/HaydutlarChat.java")
TYPE_MAP = {
    "text": {"java.lang.String"},
    "number": {"byte", "short", "int", "long", "float", "double"},
    "boolean": {"boolean"},
    "list": {"com.google.appinventor.components.runtime.util.YailList"},
    "dictionary": {"com.google.appinventor.components.runtime.util.YailDictionary"},
}


def fail(message: str) -> None:
    raise SystemExit("AIX API VERIFICATION FAILED: " + message)


def parse_public_methods(javap_text: str):
    methods = {}
    for line in javap_text.splitlines():
        match = re.match(r"\s+public\s+(.+?)\s+(\w+)\((.*)\);$", line)
        if not match:
            continue
        return_type, name, raw_args = match.groups()
        return_type = re.sub(r"^(?:synchronized|final|native|strictfp)\s+", "", return_type)
        args = [] if not raw_args.strip() else [part.strip() for part in raw_args.split(",")]
        methods.setdefault(name, []).append((return_type, args))
    return methods


if len(sys.argv) != 2:
    fail("usage: verify_aix_api.py path/to/extension.aix")
aix_path = Path(sys.argv[1])
if not aix_path.is_file():
    fail("AIX file not found: " + str(aix_path))

# The source audit checks that these annotations and the source mirror are consistent.
if not SOURCE.is_file():
    fail("compiled Java source is missing")
# The existing public API is immutable. The baseline is the exact source revision
# from which this isolated feature branch was created. Any deletion or replacement
# in the main extension source is rejected; only additive source changes are allowed.
API_IMMUTABLE_BASELINE = "1a4afaf828a8a2906d088d0fd210638849f433d7"
try:
    subprocess.run(["git", "cat-file", "-e", API_IMMUTABLE_BASELINE + ":" + str(SOURCE)],
                   check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    source_diff = subprocess.check_output(
        ["git", "diff", "--unified=0", API_IMMUTABLE_BASELINE, "--", str(SOURCE)],
        text=True,
    )
except (subprocess.CalledProcessError, FileNotFoundError) as exc:
    fail("immutable 175-function/49-event baseline is unavailable: " + str(exc))
if any(line.startswith("-") and not line.startswith("---") for line in source_diff.splitlines()):
    fail("existing extension source contains a deletion/replacement; only additive changes are allowed")
source = SOURCE.read_text(encoding="utf-8")
# Automatic backups use one fixed shared-storage path. Android 10 is supported
# only when the host app is actually running the legacy storage model; Android 11+
# uses the all-files special access flow and Android 9 and lower use WRITE permission.
for marker in (
    'private static final String AUTO_BACKUP_SHARED_FOLDER = "Haydutlar Chat/Haydutlar Yedekleme/Otomatik Yedekler";',
    'Build.VERSION.SDK_INT == 29 && (c.getApplicationInfo().targetSdkVersion > 29 || !Environment.isExternalStorageLegacy())',
    'Build.VERSION.SDK_INT >= 23 &&\n          (Build.VERSION.SDK_INT <= 29 || (context.getApplicationInfo().targetSdkVersion <= 29 && Environment.isExternalStorageLegacy()))',
    'public void IzinIste(@Options(AndroidIzinTuru.class) String permissionName)',
    'form.askPermission(istek.izin',
    'dosyayiAtomikYaz(target,outputBytes)',
    'Environment.isExternalStorageManager()',
):
    if marker not in source:
        fail("Fixed-path Android storage compatibility guard is missing: " + marker)
for marker in (
    'if(paketMetni.startsWith("content://")||paketMetni.startsWith("file://")||new File(paketMetni).isFile())',
    'dosyaYolundanMetinOku(context,paketMetni,2L*1024L*1024L)',
    'txtDogrulamaBaglamindanIcerikGetir(context,dosyaYolu)',
    'String restoredPath=temp.getAbsolutePath();',
    'The verified plaintext stays in app-private cache',
):
    if marker not in source:
        fail("HKEY path import / private restore-output safety guard is missing: " + marker)

for marker in (
    'private static String txtYedekAnahtarKimliginiGetir(Context c,String dosyaYolu)',
    'return "TXT-PBKDF2-SHA256-"+digest.substring(0,32);',
    'String keyIdentity=txtYedekAnahtarKimliginiGetir(c,fPath);',
    'task.put("anahtarKimligi",success?txtYedekAnahtarKimliginiGetir(c,path):"");',
):
    if marker not in source:
        fail("O2 must report the actual TXT per-file key derivation identifier: " + marker)

for marker in (
    'pending.put("dosyaYolu",fPath.startsWith("content://")?"":fPath);',
    'task.put("dosyaYolu",success?(path!=null&&path.startsWith("content://")?"":path):"");',
):
    if marker not in source:
        fail("O2 must keep SAF content URI separate from filesystem path: " + marker)

source_functions = re.findall(
    r"@SimpleFunction\b[\s\S]{0,1000}?public\s+(?:[\w<>\[\].]+\s+)+([A-Za-z_][A-Za-z0-9_]*)\s*\(",
    source,
)
source_events = re.findall(
    r"@SimpleEvent\b[\s\S]{0,1000}?public\s+(?:[\w<>\[\].]+\s+)+([A-Za-z_][A-Za-z0-9_]*)\s*\(",
    source,
)
if len(source_functions) != EXPECTED_FUNCTIONS or len(set(source_functions)) != EXPECTED_FUNCTIONS:
    fail(f"source function count/uniqueness mismatch: {len(source_functions)}")
if len(source_events) != EXPECTED_EVENTS or len(set(source_events)) != EXPECTED_EVENTS:
    fail(f"source event count/uniqueness mismatch: {len(source_events)}")

# The old three-block/eight-event monitor interface is replaced by the approved
# independent eight-method/twelve-event API. The original 175/49 API remains immutable.
for required in (
    "GeciciDepolamaSisteminiBaslat",
    "GeciciDepolamaTaramasiniBaslat",
    "GeciciDepolamaBilgileriniGetir",
    "DepolamaEsikleriniKontrolEt",
    "DepolamaUyarisiOlustur",
    "BildirimEkraniniBelirle",
    "GeciciDepolamaZamanlamasiniAyarla",
    "GeciciDepolamaSisteminiDurdur",
):
    if required not in source_functions:
        fail("temporary-storage monitor function is missing: " + required)
for required in (
    "GeciciDepolamaSistemiBaslatildi",
    "GeciciDepolamaTaramasiTamamlandi",
    "GeciciDepolamaBilgileriHazir",
    "DepolamaEsigiKontrolEdildi",
    "DepolamaEsigiAsildi",
    "DepolamaEsigiNormaleDondu",
    "DepolamaUyarisiOlusturuldu",
    "BildirimEkraniBelirlendi",
    "BildirimEkraniAcildi",
    "GeciciDepolamaZamanlamasiAyarlandi",
    "GeciciDepolamaSistemiDurduruldu",
    "GeciciDepolamaHatasi",
):
    if required not in source_events:
        fail("temporary-storage monitor event is missing: " + required)
monitor = Path("src/com/haydutlar/chat/GeciciDepolamaIzleme.java").read_text(encoding="utf-8")
for marker in (
    'new File(base,"HaydutlarChat/GeciciMedya")',
    'String[] FOLDERS = {"Dosya","Ses","Muzik","Video"}',
    'bytes>LIMITS[i]',
    'NotificationManager.IMPORTANCE_LOW',
    'Notification.PRIORITY_LOW',
    'routes.optString(folder,"Screen1")',
    'setContentIntent(openPi)',
    'b.addAction(0,"Geçici Dosyaları Yönet",actionPi)',
    'private static void taraDizin(',
    'report.put("toplamKullanilanBayt",totalBytes)',
):
    if marker not in monitor:
        fail("temporary-storage monitor implementation requirement is missing: " + marker)
if "BildirimMotoru" in monitor or "GeciciMedyaDeposu" in monitor:
    fail("temporary-storage monitor must remain isolated from the main notification and media-storage engines")
scheduler_source = Path("src/com/haydutlar/chat/GeciciDepolamaTaramaServisi.java").read_text(encoding="utf-8")
if 'setPeriodic(interval*60L*1000L)' not in scheduler_source:
    fail("temporary-storage monitor must use a configurable OS-managed periodic schedule")

for marker in (
    'public String OzelSohbetBildirimProfilKimligiOlustur(String hesapID,String sohbetID,String sohbetAdi,String gonderenKisiAdi)',
    'public String GrupSohbetBildirimProfilKimligiOlustur(String hesapID,String grupID,String grupAdi,String gonderenKisiAdi)',
    'if(h.isEmpty()||hedef.isEmpty()||adNorm.isEmpty()||gonderenNorm.isEmpty())return "";',
    'synchronized(PROFIL_KIMLIK_ESLESTIRME_KILIDI)',
    'java.util.UUID.randomUUID().toString()',
    'profilKimligiBaskaKayittaVarMi(id,depo,null)',
    'depo.edit().putString(key,id).commit()',
    'profilAnahtarinaAlanEkle(keyBuilder,h)',
    'profilAnahtarinaAlanEkle(keyBuilder,hedef)',
    'profilAnahtarinaAlanEkle(keyBuilder,adNorm)',
    'profilAnahtarinaAlanEkle(keyBuilder,gonderenNorm)',
):
    if marker not in source and marker not in Path("src/com/haydutlar/chat/BildirimMotoru.java").read_text(encoding="utf-8"):
        fail("Persistent private/group notification profile identity guard is missing: " + marker)

for required in (
    "OtomatikYedeklemeTXTiceriginiArkaPlandaGetir",
    "OtomatikYedeklemeIceriginiArkaPlandaGetir",
    "OtomatikYedekVerisiniAcArkaPlandaGetir",
    "OtomatikYedeklemeOkumaIceriginiGetir",
    "OtomatikYedeklemeOkumaIsleminiDurdur",
    "OtomatikYedeklemeOkumasiniSurdur",
    "OzelSohbetBildirimProfilKimligiOlustur",
    "GrupSohbetBildirimProfilKimligiOlustur",
):
    if required not in source_functions:
        fail("asynchronous backup reader function is missing: " + required)
for required in (
    "OtomatikYedeklemeTXTParolaDogrulamaSonucu",
    "OtomatikYedeklemeOkumaIlerlemesi",
    "OtomatikYedeklemeTXTicerigiHazir",
    "OtomatikYedeklemeIcerigiHazir",
    "OtomatikYedekVerisiAcSonucu",
):
    if required not in source_events:
        fail("asynchronous backup reader event is missing: " + required)
for marker in (
    "txtYedekDosyasiniAkislaCoz(Context c,String path,String password,File output,String operationId)",
    "android.util.Base64InputStream",
    "txtDogrulamaBaglamindanParolaGetir(context,source,password)",
    "otomatikOkumaBekleyenSonuclariniGonder()",
    'latest.put("sonucOlayiGonderildi",true)',
    "otoSikistirmaDosyasiniAc(String kaynakYolu,String operationId)",
    "otomatikOkumaIptaliIsteniyor(operationId)",
    "decompressionCheckpointChunks",
    "decompressionSourceSha256",
    "otoSikistirmaCheckpointDogrula(checkpointDir,chunks,candidate)",
    "otoSikistirmaKaynakAtla(in,storedLength)",
    "dosyayiAtomikYaz(otoSikistirmaOkumaCheckpointDosyasi(checkpointDir,i),checkpointBytes)",
    "txtYerelSifrele(context,encoded)",
    "otomatikOkumaCheckpointTemizle(c,expiredId)",
):
    if marker not in source:
        fail("asynchronous backup reader validation/cancellation/checkpoint marker is missing: " + marker)

if "public void IzinIste(@Options(AndroidIzinTuru.class) String permissionName)" not in source:
    fail("single Android permission dropdown block is missing")
if "public void PermissionGranted(String permissionName)" not in source or "public void PermissionDenied(String component,String functionName,String permissionName)" not in source:
    fail("permission granted/denied event blocks are missing")
if source.count("form.askPermission(") != 2 or source.count("merkeziIzinIste(") != 4:
    fail("permission requests are not centralized (protected ResimSec flow is the only exception)")
catalog_source = Path("src/com/haydutlar/chat/helpers/AndroidIzinTuru.java").read_text(encoding="utf-8")
catalog_permissions = set(re.findall(r'\("(android\.permission\.[A-Z0-9_]+)"\)', catalog_source))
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
if catalog_permissions != expected_permissions:
    fail("Android permission dropdown catalog differs from the approved 35-permission set")
uses_permissions = re.search(r'@UsesPermissions\(permissionNames = "([^"]+)"\)', source)
declared_permissions = set(uses_permissions.group(1).split(",")) if uses_permissions else set()
if declared_permissions != expected_permissions:
    fail("@UsesPermissions differs from the approved 35-permission set")
for marker in ("androidIzinSurumeGoreEsle", "READ_MEDIA_VISUAL_USER_SELECTED",
               "ACCESS_BACKGROUND_LOCATION", "BLUETOOTH_SCAN", "NEARBY_WIFI_DEVICES",
               "POST_NOTIFICATIONS", "ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION",
               "ACTION_REQUEST_SCHEDULE_EXACT_ALARM"):
    if marker not in source:
        fail("Android 5-16 permission compatibility mapping is missing: " + marker)
for obsolete_permission_block in ("GerekliIzinleriIste", "AndroidBildirimIzniIste", "DosyaIzniIste", "OrtakDepolamaIzniIste", "TumDosyalaraErisimIzniIste", "KesinAlarmIzniIste", "RehberIzniIste", "KonumIzniIste", "IzinDurumunuGetir", "EksikIzinleriGetir", "IzinKatalogunuGetir", "IzinAyarlariAc", "GelenBildirimIzniIste"):
    if obsolete_permission_block in source:
        fail("obsolete dedicated permission block remains: " + obsolete_permission_block)
if "public void KonumuGetir() { konumuGetir(true); }" not in source:
    fail("KonumuGetir must start both device and IP location lookups")
for signature in (
    "public void OtomatikYedeklemeZamanla()",
    "public void OtomatikYedeklemeTakvimiAyarla()",
):
    if signature not in source:
        fail("time/calendar picker API signature missing: " + signature)
for removed_signature in (
    "public void OtomatikYedeklemeDakikasiniAyarla(",
    "public void OtomatikYedeklemeTakvimMetniniAyarla(",
):
    if removed_signature in source:
        fail("obsolete duplicate setter remains exposed: " + removed_signature)
if "private boolean OtomatikYedeklemeZamanlaSonuc(int saatDakika)" not in source:
    fail("shared time validation/persistence engine was removed")
if "private boolean OtomatikYedeklemeTakvimiAyarlaSonuc(String takvim)" not in source:
    fail("shared calendar validation/persistence engine was removed")
for removed_image_event in ("ResimBilgisi","ResimlerSecildi"):
    if removed_image_event in source_events:
        fail("duplicate image result event remains exposed: " + removed_image_event)
if "public void ResimSecildi(String dosyaYollari,String uriListesi,String dosyaAdlari,String boyutBaytlari," not in source:
    fail("unified image picker result event is missing its aligned metadata lists")
if "public String OtomatikYedeklemeGecmisiGetir(int sayfa,int sayfaBoyutu)" not in source:
    fail("backup history must expose page and page-size parameters")
for required_event in (
    "OtomatikYedeklemeVeriGuncellemeSonucu",
    "OtomatikYedeklemeDegisiklikKontrolSonucu",
    "OtomatikYedeklemeVeriOzetiHazir",
    "OtomatikYedeklemeZamanlandi",
    "OtomatikYedeklemeTakvimiHazirlandi",
    "ResimSecildi",
    "DosyaSecildi",
    "SesSecildi",
    "MuzikSecildi",
    "VideoSecildi",
    "MedyaSecimDetaylari",
):
    if required_event not in source_events:
        fail("approved automatic backup result event is missing: " + required_event)
for required_temp_function in ("GeciciMedyaKayitlariniGetir","GeciciMedyalariTemizle","GeciciMedyaDurumunuAyarla"):
    if required_temp_function not in source_functions:
        fail("temporary media function is missing: " + required_temp_function)
for required_temp_event in ("GeciciDepolamaKlasorTaramasiTamamlandi",
                           "GeciciDepolamaGenelTaramasiTamamlandi",
                           "GeciciDepolamaAltKlasorTaramasiTamamlandi",
                           "DepolamaKlasorEsigiKontrolEdildi",
                           "DepolamaKlasorEsigiAsildi",
                           "DepolamaKlasorEsigiNormaleDondu"):
    if required_temp_event not in source_events:
        fail("independent temporary-storage result event is missing: " + required_temp_event)
for required_temp_event in ("GeciciMedyaKaydi","TemizlemeBilgisi"):
    if required_temp_event not in source_events:
        fail("temporary media event is missing: " + required_temp_event)
for required_media_event in ("DosyaSecildi","SesSecildi","MuzikSecildi","VideoSecildi"):
    if required_media_event not in source_events:
        fail("independent media picker event is missing: " + required_media_event)
if "MedyaSecildi" in source_events or "medyaSeciciAc(" in source:
    fail("legacy shared media picker API remains exposed")
if "GeciciMedyaDeposu.secilenMedyayiKopyala" not in source or "GeciciMedyaDeposu.temizle(context)" not in source:
    fail("automatic temp-media copy or manual cleanup integration is missing")
if "otomatikVeriGuncellemeExecutor.execute" not in source:
    fail("automatic data update blocks must use the serial background executor")
if "otomatikJsonKarsilastir(txtYedekOnbellekGetir(context),v)" not in source:
    fail("change summary must compare previous snapshot against current input in the correct direction")
if "otomatikGecmisKayitlariniSirala(entries)" not in source:
    fail("backup history sorting is missing")
if 'out.put("mevcutSayfa",1)' in source or 'out.put("toplamSayfa",1)' in source:
    fail("backup history has hard-coded pagination values")
if "com.github.luben.zstd.ZstdOutputStream" not in source or "com.github.luben.zstd.ZstdInputStream" not in source:
    fail("Zstandard streaming encoder/decoder is missing")
if '"ZSTD".equals(algorithm)' not in source or 'algorithm="ZSTD"' not in source:
    fail("Zstandard compression and decompression path is missing")
if "public void KonumVeIPKonumunuGetir(" in source:
    fail("obsolete second location-start block is still exposed")
if "public String VeriBicimlendir(" in source:
    fail("separate public data-formatting block must remain hidden")
if "private static String agBaytMetniniBicimlendir(long bayt)" not in source:
    fail("internal automatic byte formatter is missing")
if 'String toplamDonemGonderilenBayt, String toplamDonemAlinanBayt' not in source:
    fail("network statistics event must expose preformatted text values")
if 'saniye + " saniye once"' not in source or 'd MMMM yyyy, HH:mm' not in source:
    fail("network measurement age/date-time formatting is incomplete")
if 'if (!kayit.getBoolean("agTakibiEtkin", false)) agGuncelle();' not in source:
    fail("manual reads must preserve background measurement age when tracking is enabled")

with zipfile.ZipFile(aix_path) as aix:
    if aix.testzip():
        fail("AIX ZIP integrity check failed")
    required = {
        "com.haydutlar.chat/components.json",
        "com.haydutlar.chat/files/component_build_infos.json",
        "com.haydutlar.chat/classes.jar",
        "com.haydutlar.chat/files/AndroidRuntime.jar",
        "com.haydutlar.chat/aars/com.haydutlar.chat.aar",
        "assets/com.haydutlar.chat/images/extension.png",
    }
    missing = required.difference(aix.namelist())
    if missing:
        fail("missing package entries: " + ", ".join(sorted(missing)))

    try:
        component = json.loads(aix.read("com.haydutlar.chat/components.json"))[0]
        build_info = json.loads(aix.read("com.haydutlar.chat/files/component_build_infos.json"))[0]
    except Exception as exc:
        fail("invalid component metadata: " + str(exc))

    # Keep the package filename, Rush semantic version and Designer metadata in sync.
    rush_config = Path("rush.yml").read_text(encoding="utf-8")
    version_match = re.search(r"(?m)^version:\s*[^0-9]*([0-9]+\.[0-9]+\.[0-9]+)", rush_config)
    if version_match is None:
        fail("rush.yml semantic version is missing or invalid")
    rush_version = version_match.group(1)
    version_parts = [int(part) for part in rush_version.split(".")]
    expected_numeric_version = version_parts[0] * 1000000 + version_parts[1] * 1000 + version_parts[2]
    if component.get("versionName") != rush_version:
        fail("Designer versionName differs from rush.yml: " + str(component.get("versionName")) + " != " + rush_version)
    if int(component.get("version", -1)) != expected_numeric_version:
        fail("Designer numeric version differs from rush.yml: " + str(component.get("version")) + " != " + str(expected_numeric_version))

    declared_assets = build_info.get("assets", [])
    if declared_assets:
        fail("Designer icon must not be declared as a runtime component asset: " + repr(declared_assets))

    methods = component.get("methods", [])
    events = component.get("events", [])
    method_names = [item.get("name") for item in methods]
    event_names = [item.get("name") for item in events]
    if len(methods) != EXPECTED_FUNCTIONS or len(set(method_names)) != EXPECTED_FUNCTIONS:
        fail(f"Designer function count/uniqueness mismatch: {len(methods)}")
    if len(events) != EXPECTED_EVENTS or len(set(event_names)) != EXPECTED_EVENTS:
        fail(f"Designer event count/uniqueness mismatch: {len(events)}")
    if set(method_names) != set(source_functions):
        fail("Designer function names differ from annotated Java source")
    if set(event_names) != set(source_events):
        fail("Designer event names differ from annotated Java source")
    if "HavaEfektiHTMLGetir" in method_names:
        fail("obsolete HTML/WebViewer weather block is still exposed")
    if any("Firebase" in (name or "") for name in method_names + event_names):
        fail("cloud/Firebase API unexpectedly exposed in local-only AIX")

    required_permissions = {
        "android.permission.INTERNET",
        "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.READ_CONTACTS",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.POST_NOTIFICATIONS",
        "android.permission.FOREGROUND_SERVICE",
        "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.SCHEDULE_EXACT_ALARM",
    }
    if not required_permissions.issubset(catalog_permissions):
        fail("Approved permission catalog is missing a required baseline permission")
    metadata_permissions = build_info.get("permissions", [])
    if len(metadata_permissions) != len(set(metadata_permissions)) or set(metadata_permissions) != catalog_permissions:
        missing = sorted(catalog_permissions - set(metadata_permissions))
        extra = sorted(set(metadata_permissions) - catalog_permissions)
        fail("component_build_infos.json permission list differs from the approved catalog; missing="
             + ", ".join(missing) + "; extra=" + ", ".join(extra))

    activities = "\n".join(build_info.get("activities", []))
    for service in (
        "HaydutlarChat$AgTakipServisi",
        "HaydutlarChat$AgTakipZamanlanmisIs",
        "HaydutlarChat$OtomatikYedekServisi",
        "HaydutlarChat$AgTakipBaslatmaAlicisi",
        "HaydutlarChat$OtomatikYedekAlarmAlicisi",
        "HaydutlarChat$OtomatikYedekBaslatmaAlicisi",
    ):
        if service not in activities:
            fail("component build metadata is missing service/receiver: " + service)

    runtime_bytes = aix.read("com.haydutlar.chat/files/AndroidRuntime.jar")
    dex_bytes = aix.read("com.haydutlar.chat/classes.jar")
    with zipfile.ZipFile(io.BytesIO(runtime_bytes)) as runtime:
        runtime_names = set(runtime.namelist())
        if "com/haydutlar/chat/HaydutlarChat.class" not in runtime_names:
            fail("compiled AndroidRuntime.jar does not contain the extension class")
        for inner in (
            "$AgTakipServisi.class",
            "$AgTakipZamanlanmisIs.class",
            "$AgTakipBaslatmaAlicisi.class",
            "$OtomatikYedekAlarmAlicisi.class",
            "$OtomatikYedekBaslatmaAlicisi.class",
            "$OtomatikYedekServisi.class",
        ):
            if "com/haydutlar/chat/HaydutlarChat" + inner not in runtime_names:
                fail("compiled AndroidRuntime.jar is missing service class " + inner)
    with zipfile.ZipFile(io.BytesIO(dex_bytes)) as dex_jar:
        if "classes.dex" not in dex_jar.namelist() or not dex_jar.read("classes.dex").startswith(b"dex\n"):
            fail("classes.jar does not contain a valid DEX payload")

    # javap reads the class files packaged in AndroidRuntime.jar and verifies
    # the method signatures that Kodular will invoke against compiled code.
    with tempfile.TemporaryDirectory() as temp_dir:
        runtime_path = Path(temp_dir) / "AndroidRuntime.jar"
        runtime_path.write_bytes(runtime_bytes)
        try:
            output = subprocess.run(
                ["javap", "-classpath", str(runtime_path), "-p", "com.haydutlar.chat.HaydutlarChat"],
                check=True,
                capture_output=True,
                text=True,
            ).stdout
        except (OSError, subprocess.CalledProcessError) as exc:
            fail("javap could not inspect compiled extension class: " + str(exc))
    compiled = parse_public_methods(output)

    for group_name, items in (("function", methods), ("event", events)):
        for item in items:
            name = item["name"]
            params = item.get("params", [])
            candidates = compiled.get(name, [])
            signature = next((candidate for candidate in candidates if len(candidate[1]) == len(params)), None)
            if signature is None:
                fail(f"compiled class is missing {group_name} or has a parameter-count mismatch: {name}")
            for index, (param, java_type) in enumerate(zip(params, signature[1]), start=1):
                accepted = TYPE_MAP.get(param.get("type"), {param.get("type")})
                if java_type not in accepted:
                    fail(f"{name} parameter {index} type mismatch: Designer={param.get('type')} Java={java_type}")
            if group_name == "function":
                expected_return = item.get("returnType")
                actual_return = signature[0]
                if expected_return:
                    accepted = TYPE_MAP.get(expected_return, {expected_return})
                    if actual_return not in accepted:
                        fail(f"{name} return type mismatch: Designer={expected_return} Java={actual_return}")
                elif actual_return != "void":
                    fail(f"{name} should return void in Designer metadata but compiled as {actual_return}")

    with zipfile.ZipFile(io.BytesIO(aix.read("com.haydutlar.chat/aars/com.haydutlar.chat.aar"))) as aar:
        manifest = ET.fromstring(aar.read("AndroidManifest.xml"))
        app = manifest.find("application")
        if (
            app is None
            or app.get(NS + "allowBackup") != "false"
            or app.get(NS + "fullBackupContent") != "false"
            or app.get(NS + "usesCleartextTraffic") != "false"
        ):
            fail("AAR application security defaults are missing")
        if app.get(NS + "dataExtractionRules") != "@xml/com_haydutlar_chat_data_extraction_rules":
            fail("AAR data extraction rules reference is missing")
        if app.get(NS + "requestLegacyExternalStorage") != "true":
            fail("AAR Android 10 legacy storage opt-out is missing")
        write_permission = next(
            (
                permission
                for permission in manifest.findall("uses-permission")
                if permission.get(NS + "name") == "android.permission.WRITE_EXTERNAL_STORAGE"
            ),
            None,
        )
        if write_permission is None or write_permission.get(NS + "maxSdkVersion") is not None:
            fail("AAR WRITE_EXTERNAL_STORAGE permission must remain available for legacy-target Android 11+")
        if "res/xml/com_haydutlar_chat_data_extraction_rules.xml" not in aar.namelist():
            fail("AAR data extraction rules resource is missing")
        rules = ET.fromstring(aar.read("res/xml/com_haydutlar_chat_data_extraction_rules.xml"))
        for section_name in ("cloud-backup", "device-transfer"):
            section = rules.find(section_name)
            excluded = {item.get("domain") for item in (section.findall("exclude") if section is not None else [])}
            if not {"root", "file", "database", "sharedpref", "external"}.issubset(excluded):
                fail("AAR data extraction rules do not exclude sensitive storage from " + section_name)

    history_method = next((item for item in methods if item.get("name") == "OtomatikYedeklemeGecmisiGetir"), None)
    if history_method is None or len(history_method.get("params", [])) != 2:
        fail("backup history Designer block must expose page and page-size parameters")
    if any(param.get("type") != "number" for param in history_method.get("params", [])):
        fail("backup history page parameters must be numeric")

    zstd_classes_found = False
    zstd_arm64_found = False
    for aar_name in (name for name in aix.namelist() if name.endswith(".aar")):
        try:
            with zipfile.ZipFile(io.BytesIO(aix.read(aar_name))) as library_aar:
                if "classes.jar" in library_aar.namelist():
                    with zipfile.ZipFile(io.BytesIO(library_aar.read("classes.jar"))) as library_classes:
                        class_names = set(library_classes.namelist())
                        if ("com/github/luben/zstd/ZstdInputStream.class" in class_names and
                                "com/github/luben/zstd/ZstdOutputStream.class" in class_names):
                            zstd_classes_found = True
                if any(name.startswith("jni/arm64-v8a/") and name.endswith(".so") and "zstd" in name.lower()
                       for name in library_aar.namelist()):
                    zstd_arm64_found = True
        except zipfile.BadZipFile:
            continue
    if not zstd_classes_found:
        fail("AIX does not package Zstandard Java streaming classes")
    if not zstd_arm64_found:
        fail("AIX does not package the Android arm64 Zstandard native library")

    icon = aix.read("assets/com.haydutlar.chat/images/extension.png")
    if not icon.startswith(b"\x89PNG\r\n\x1a\n"):
        fail("Designer icon is not a valid PNG")

print(
    f"AIX API VERIFIED: {EXPECTED_FUNCTIONS} functions and {EXPECTED_EVENTS} events; "
    "source annotations, Designer metadata, compiled Java signatures, DEX, services, "
    "permissions, AAR security manifest, backup rules and icon agree."
)
