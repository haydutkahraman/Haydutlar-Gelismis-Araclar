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
WORKFLOW_PATH = ROOT / ".github/workflows/aix.yml"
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
workflow = WORKFLOW_PATH.read_text(encoding="utf-8")
build_workflow = BUILD_WORKFLOW_PATH.read_text(encoding="utf-8")
patcher = PATCH_AIX_MANIFEST_PATH.read_text(encoding="utf-8")
combined = source + "\n" + helper

# The AIX source and the repository's root mirror must never drift.
require(source == mirror, "Root HaydutlarChat.java mirror differs from the compiled src source.")

# Keep the public component API count explicit and reject duplicate annotations.
import re
method_names = re.findall(r"@SimpleFunction\b[\s\S]{0,1000}?public\s+(?:[\w<>\[\]]+\s+)+([A-Za-z_][A-Za-z0-9_]*)\s*\(", source)
event_names = re.findall(r"@SimpleEvent\b[\s\S]{0,1000}?public\s+(?:[\w<>\[\]]+\s+)+([A-Za-z_][A-Za-z0-9_]*)\s*\(", source)
require(len(method_names) == 114 and len(set(method_names)) == 114,
        "Public API must contain exactly 114 unique SimpleFunction methods; found " + str(len(method_names)))
require(len(event_names) == 24 and len(set(event_names)) == 24,
        "Public API must contain exactly 24 unique SimpleEvent events; found " + str(len(event_names)))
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

# Automatic backups must use the exact user-approved shared folder, never app-private storage.
require('Haydutlar Chat/Haydutlar Yedekleme/Otomatik Yedekler' in source,
        "Fixed shared automatic-backup path is missing.")
require("Environment.isExternalStorageManager()" in source and
        "ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION" in source,
        "Android 11+ all-files access gate/settings handoff is missing.")
require("canScheduleExactAlarms()" in source and "ACTION_REQUEST_SCHEDULE_EXACT_ALARM" in source and
        "setExactAndAllowWhileIdle" in source and "class OtomatikYedekAlarmAlicisi" in source,
        "Exact-alarm permission gate or alarm-to-job receiver is missing.")
require("otomatikTarihselSnapshotKaydet" in source and "HAYDUTLAR-AUTO-SNAPSHOT-TASK-1" in source and
        "nextScheduledAt" in source,
        "Scheduled historical snapshot capture is missing.")
require("HAYDUTLAR-TXT-BACKUP-2" in source and "KEY_ID=" in source and
        "HAYDUTLAR-TXT-BACKUP-1" in source and "otomatikYedekAnahtariGetir(c,keyId,false)" in source,
        "TXT v2 password/HKEY dual recovery or legacy TXT v1 read compatibility is missing.")
require("path=otomatikArtimliYedekOlustur(c,plain,65536,etkinBilesen,true)" in source and
        "path=txtYedekOlustur(c,plain,password,true)" in source,
        "Scheduled backup does not select incremental mode after the first full backup.")
require("Tam yedekleme sifreleme parca kontrol noktasinda durduruldu" in source and
        "Tam yedekleme sifreleme parcasindan sonra durduruldu" in source and
        "USER_STOPPED:" in source and "stopRequested" in source,
        "Scheduled full backup is missing chunk-level safe-stop checkpoints.")
require("name.equals(meta.optString(\"taskID\",\"\")+\".txt\")" in source and
        'endsWith(".meta.json")' in source,
        "Historical snapshot selector does not match its persisted task metadata.")
require('final String fBackupType=fPath.endsWith(".hca")?"artimli":"tam";' in source and
        'pending.put("yedeklemeTuru",fBackupType)' in source,
        "Backup completion event does not report the actual full/incremental backup type.")

require("otomatikVeriGuncellemesiniArkaPlanaAl" in source and
        "Haydutlar-Otomatik-Veri-Guncelle" in source,
        "Automatic backup data updates are not dispatched to a background worker.")
require("long requiredBytes=compressed.length" in source and "getUsableSpace()" in source,
        "TXT backup storage preflight check is missing.")
require("scheduledMinute>=120&&scheduledMinute<180" in source,
        "02:xx foreground deferral must cover all minute settings in the 02:00 hour.")

require("android.permission.MANAGE_EXTERNAL_STORAGE" in source and
        "android.permission.MANAGE_EXTERNAL_STORAGE" in (ROOT / "src/AndroidManifest.xml").read_text(encoding="utf-8"),
        "MANAGE_EXTERNAL_STORAGE declaration is missing.")
require("otomatikArtimliYedekOlustur(c,plain,65536,etkinBilesen,true)" in source and
        "private static String otomatikArtimliYedekOlustur" in source and
        "USER_STOPPED: Kullanıcı isteği parçalı kontrol noktasında uygulandı." in source,
        "Scheduled incremental engine or per-chunk stop checkpoints are missing.")
require("OtomatikYedeklemeBildirimIzni" in source and
        "OtomatikYedeklemeDepolamaIzni" in source and
        "android.Manifest.permission.POST_NOTIFICATIONS" in source and
        "android.Manifest.permission.READ_EXTERNAL_STORAGE" in source,
        "Runtime notification or legacy storage permission flow is missing.")
require("android.permission.READ_EXTERNAL_STORAGE" in (ROOT / "src/AndroidManifest.xml").read_text(encoding="utf-8") and
        "android.permission.POST_NOTIFICATIONS" in (ROOT / "src/AndroidManifest.xml").read_text(encoding="utf-8") and
        "requestLegacyExternalStorage" in (ROOT / "src/AndroidManifest.xml").read_text(encoding="utf-8"),
        "Legacy shared storage or notification manifest declarations are missing.")

require(source.count('new File(c.getFilesDir(),"haydutlar_auto_backups")') == 1 and
        source.count('new File(c.getFilesDir(),"haydutlar_auto_chunks")') == 1 and
        source.count('new File(c.getFilesDir(),"haydutlar_auto_snapshots")') == 1 and
        "otomatikEskiDiziniKopyala" in source,
        "Legacy private paths must appear only in the one-time preservation migration.")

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
require("public void OtomatikYedeklemeVeriGuncellemeSonucu(" in source and
        'EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeVeriGuncellemeSonucu"' in source,
        "Automatic backup data-update result event is missing.")
require("public void OtomatikYedeklemeIcerigiHazir(" in source and
        'EventDispatcher.dispatchEvent(this,"OtomatikYedeklemeIcerigiHazir"' in source,
        "General automatic backup content event is missing.")
require("ConcurrentLinkedQueue<OtomatikVeriGuncellemeIstek>" in source and
        "otomatikVeriGuncellemeIsleyicisiniBaslat" in source,
        "Concurrent automatic data updates must be queued instead of rejected.")
require("otomatikYedekVerisiKategorileriniDogrula" in source,
        "Automatic data updates must validate all six required backup categories.")
require("HAYDUTLAR-TXT-BACKUP-2" in source and 'txtYedekCoz(context,dosyaYolu,"")' in source,
        "TXT v2 must support HKEY-restored key-ring recovery when the old password is unavailable.")
require("geri_donus_noktalari.json" in source and 'new File(backupRoot,".rollback")' in source,
        "Restore rollback snapshots must be stored separately from normal automatic backups.")
require("otomatikGeriDonusNoktasiOlustur(context)" in source and
        "Geri yukleme oncesi geri donus noktasi olusturulamadi" in source,
        "Restore content must create a verified rollback point before returning data.")
require("OtomatikYedekBaslatmaAlicisi" in source and
        "Intent.ACTION_MY_PACKAGE_REPLACED" in source and
        "exactAlarmPermissionMissing" in source,
        "Automatic backup schedule must be restored after boot/update and fall back without exact-alarm access.")
status_start=source.find("public void OtomatikYedeklemeDurumunuGetir(){")
status_end=source.find("@SimpleEvent",status_start)
status_body=source[status_start:status_end] if status_start>=0 and status_end>status_start else ""
require(status_start>=0 and "otomatikKesintiOlayiniGonder" not in status_body and
        "otomatikGecmisGorevOlaylariniGonder" not in status_body and
        "otomatikYedeklemeKlasoru(context)" not in status_body,
        "Automatic backup status query must not dispatch queued events or mutate/create storage paths.")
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

# Notification privacy and recovery safety.
require(source.count("setVisibility(Notification.VISIBILITY_PRIVATE)") >= 2,
        "Message/general notifications do not explicitly hide previews on the lock screen.")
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
    receiver_names = {x.get(ns + "name", "") for x in app.findall("receiver")}
    require("com.haydutlar.chat.HaydutlarChat$OtomatikYedekBaslatmaAlicisi" in receiver_names,
            "Automatic backup boot/package-update rescheduler receiver is not registered.")
    for p in ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
              "android.permission.POST_NOTIFICATIONS", "android.permission.FOREGROUND_SERVICE",
              "android.permission.FOREGROUND_SERVICE_SPECIAL_USE", "android.permission.RECEIVE_BOOT_COMPLETED",
              "android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.SCHEDULE_EXACT_ALARM"):
        require(p in perms, "Manifest permission missing: " + p)
    require(perms.get("android.permission.WRITE_EXTERNAL_STORAGE") is not None and
            perms["android.permission.WRITE_EXTERNAL_STORAGE"].get(ns + "maxSdkVersion") == "29",
            "WRITE_EXTERNAL_STORAGE must be limited to API 29.")
    require(perms.get("android.permission.READ_EXTERNAL_STORAGE") is not None and
            perms["android.permission.READ_EXTERNAL_STORAGE"].get(ns + "maxSdkVersion") == "32",
            "READ_EXTERNAL_STORAGE must be limited to API 32.")
    require(app is not None and app.get(ns + "requestLegacyExternalStorage") == "true",
            "Android 10 legacy shared storage compatibility is missing.")
    require(app is not None and app.get(ns + "usesCleartextTraffic") == "false",
            "Manifest must reject cleartext traffic by default.")
    require(app is not None and app.get(ns + "allowBackup") == "false",
            "Manifest must disable Android Auto Backup.")
    require(app is not None and app.get(ns + "fullBackupContent") == "false",
            "Manifest must explicitly disable legacy full backup.")
    require(app is not None and app.get(ns + "dataExtractionRules") == "@xml/com_haydutlar_chat_data_extraction_rules",
            "Manifest must reference the restrictive data extraction rules resource.")

    permission_fragment = (ROOT / "AndroidManifest-permissions.xml").read_text(encoding="utf-8")
    require('android.permission.WRITE_EXTERNAL_STORAGE' in permission_fragment and
            'android:maxSdkVersion="29"' in permission_fragment and
            'android.permission.READ_EXTERNAL_STORAGE' in permission_fragment and
            'android:maxSdkVersion="32"' in permission_fragment,
            "Rush permission fragment must declare Android 6-10 shared storage permissions with bounded SDK levels.")

    require(PATCH_AIX_MANIFEST_PATH.is_file(), "Packaged AAR manifest patcher is missing.")
    for marker in ("android.permission.WRITE_EXTERNAL_STORAGE", "maxSdkVersion",
                   "@xml/com_haydutlar_chat_data_extraction_rules",
                   "allowBackup", "usesCleartextTraffic", "fullBackupContent", "--verify"):
        require(marker in patcher, "Packaged AAR manifest patcher is missing required guard: " + marker)


    services = app.findall("service") if app is not None else []
    names = {x.get(ns + "name", "") for x in services}
    required = {"com.haydutlar.chat.HaydutlarChat$AgTakipServisi",
                "com.haydutlar.chat.HaydutlarChat$AgTakipZamanlanmisIs",
                "com.haydutlar.chat.HaydutlarChat$OtomatikYedekServisi"}
    require(required.issubset(names), "Required Android services missing from manifest.")
    receivers = app.findall("receiver") if app is not None else []
    require(any(x.get(ns + "name") == "com.haydutlar.chat.HaydutlarChat$AgTakipBaslatmaAlicisi"
                for x in receivers), "Boot receiver missing from manifest.")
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
require('active.OtomatikYedeklemeSonucu(fOk,fOperationId,fBackupId,' in source and
        'fPath,fUri,fSize,fRecords' in source and
        'fNow,fFinished,fDuration,fIntegrity,fKeyIdentity' in source,
        "Automatic backup service does not populate the full result event.")
require('otomatikYedekBildirimGoster(c,74110' not in source and
        'otomatikYedekBildirimGoster(c,cancelled?74112' not in source,
        "Automatic backup background task must not show notifications.")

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
require('MessageDigest.getInstance("SHA-256")' in source, "SHA-256 notification digest missing.")
require("mesajBildirimEtiketi" in source and "mesajBildirimSabitNumarasi" in source,
        "Unified SHA-256 notification ID pipeline missing.")
require("mesajBildirimNumarasi" not in source and "mesajKimligi.hashCode()" not in source
        and "parmakIzi.hashCode()" not in source, "Legacy notification hash fallback remains.")
require("MesajBildiriminiKimlikleGoster(giden,UUID.randomUUID().toString()" in source,
        "Legacy message blocks do not route through unified notification flow.")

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

if errors:
    print("SECURITY AUDIT FAILED")
    for error in errors:
        print(" - " + error)
    sys.exit(1)

print("PUBLIC API VERIFIED: 114 unique methods and 24 unique events.")
print("SECURITY AUDIT PASSED (static source checks only; Android runtime tests remain separate).")
