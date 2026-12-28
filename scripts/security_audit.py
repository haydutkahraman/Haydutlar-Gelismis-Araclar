#!/usr/bin/env python3
"""Static security regression checks for the HaydutlarChat AIX source.

This is a source-level guardrail, not a substitute for Android device testing,
dynamic analysis, a penetration test, or review of the host application's manifest.
"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
SRC_PATH = ROOT / "src/com/haydutlar/chat/HaydutlarChat.java"
MIRROR_PATH = ROOT / "HaydutlarChat.java"
HELPER_PATH = ROOT / "HaydutlarGelismisAraclar.java"
WORKFLOW_PATH = ROOT / ".github/workflows/aix.yml"
BUILD_WORKFLOW_PATH = ROOT / ".github/workflows/build-aix.yml"

errors = []

def require(condition, message):
    if not condition:
        errors.append(message)

source = SRC_PATH.read_text(encoding="utf-8")
mirror = MIRROR_PATH.read_text(encoding="utf-8")
helper = HELPER_PATH.read_text(encoding="utf-8")
workflow = WORKFLOW_PATH.read_text(encoding="utf-8")
build_workflow = BUILD_WORKFLOW_PATH.read_text(encoding="utf-8")
combined = source + "\n" + helper

# The AIX source and the repository's root mirror must never drift.
require(source == mirror, "Root HaydutlarChat.java mirror differs from the compiled src source.")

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

print("SECURITY AUDIT PASSED (static source checks only; Android runtime tests remain separate).")
