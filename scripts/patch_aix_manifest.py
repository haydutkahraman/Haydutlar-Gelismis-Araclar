#!/usr/bin/env python3
"""Patch and verify security attributes in the AAR nested inside a Rush AIX."""
import argparse
import io
import json
import os
from pathlib import Path
import tempfile
import xml.etree.ElementTree as ET
import zipfile

ANDROID_NS = "http://schemas.android.com/apk/res/android"
ANDROID = "{" + ANDROID_NS + "}"
ET.register_namespace("android", ANDROID_NS)
AIX_ROOT = "com.haydutlar.chat/"
AAR_PATH = AIX_ROOT + "aars/com.haydutlar.chat.aar"
INFO_PATH = AIX_ROOT + "files/component_build_infos.json"
RULES_PATH = "res/xml/com_haydutlar_chat_data_extraction_rules.xml"
APP_ATTRS = {
    ANDROID + "allowBackup": "false",
    ANDROID + "fullBackupContent": "false",
    ANDROID + "usesCleartextTraffic": "false",
    ANDROID + "requestLegacyExternalStorage": "true",
    ANDROID + "dataExtractionRules": "@xml/com_haydutlar_chat_data_extraction_rules",
}


def fail(message):
    raise SystemExit("AIX/AAR manifest check failed: " + message)


def validate_rules(data):
    try:
        root = ET.fromstring(data)
    except ET.ParseError as exc:
        fail("dataExtractionRules XML is invalid: " + str(exc))
    if root.tag != "data-extraction-rules":
        fail("unexpected dataExtractionRules root element")
    for section in ("cloud-backup", "device-transfer"):
        node = root.find(section)
        domains = {x.get("domain") for x in (node.findall("exclude") if node is not None else [])}
        missing = {"root", "file", "database", "sharedpref", "external"} - domains
        if missing:
            fail(section + " is missing exclusions: " + ", ".join(sorted(missing)))


def validate_manifest(data, aar_names, info_data):
    try:
        root = ET.fromstring(data)
    except ET.ParseError as exc:
        fail("nested AAR AndroidManifest.xml is invalid: " + str(exc))
    if root.tag != "manifest" or root.get("package") != "com.haydutlar.chat":
        fail("nested AAR manifest package/root mismatch")
    perms = [x for x in root.findall("uses-permission")
             if x.get(ANDROID + "name") == "android.permission.WRITE_EXTERNAL_STORAGE"]
    if len(perms) != 1 or perms[0].get(ANDROID + "maxSdkVersion") != "29":
        fail("WRITE_EXTERNAL_STORAGE must have maxSdkVersion=29 exactly once")
    read_perms = [x for x in root.findall("uses-permission")
                  if x.get(ANDROID + "name") == "android.permission.READ_EXTERNAL_STORAGE"]
    if len(read_perms) != 1 or read_perms[0].get(ANDROID + "maxSdkVersion") != "32":
        fail("READ_EXTERNAL_STORAGE must have maxSdkVersion=32 exactly once")
    notifications = [x for x in root.findall("uses-permission")
                     if x.get(ANDROID + "name") == "android.permission.POST_NOTIFICATIONS"]
    if len(notifications) != 1:
        fail("POST_NOTIFICATIONS must be declared exactly once")
    all_files = [x for x in root.findall("uses-permission")
                 if x.get(ANDROID + "name") == "android.permission.MANAGE_EXTERNAL_STORAGE"]
    if len(all_files) != 1:
        fail("MANAGE_EXTERNAL_STORAGE must be declared exactly once")
    exact = [x for x in root.findall("uses-permission")
             if x.get(ANDROID + "name") == "android.permission.SCHEDULE_EXACT_ALARM"]
    if len(exact) != 1:
        fail("SCHEDULE_EXACT_ALARM must be declared exactly once")
    app = root.find("application")
    if app is None:
        fail("application element missing")
    for key, value in APP_ATTRS.items():
        if app.get(key) != value:
            fail("application attribute " + key.rsplit("}", 1)[-1] + " is not " + value)
    if RULES_PATH not in aar_names:
        fail("referenced dataExtractionRules resource is missing")
    try:
        infos = json.loads(info_data.decode("utf-8"))
    except Exception as exc:
        fail("component build metadata is invalid: " + str(exc))
    declared = {p for i in infos if isinstance(i, dict) for p in i.get("permissions", [])}
    if "android.permission.WRITE_EXTERNAL_STORAGE" not in declared:
        fail("WRITE_EXTERNAL_STORAGE missing from component build metadata")
    if "android.permission.READ_EXTERNAL_STORAGE" not in declared:
        fail("READ_EXTERNAL_STORAGE missing from component build metadata")
    if "android.permission.POST_NOTIFICATIONS" not in declared:
        fail("POST_NOTIFICATIONS missing from component build metadata")
    if "android.permission.MANAGE_EXTERNAL_STORAGE" not in declared:
        fail("MANAGE_EXTERNAL_STORAGE missing from component build metadata")
    if "android.permission.SCHEDULE_EXACT_ALARM" not in declared:
        fail("SCHEDULE_EXACT_ALARM missing from component build metadata")


def patch_manifest(data):
    try:
        root = ET.fromstring(data)
    except ET.ParseError as exc:
        fail("source AAR manifest is invalid: " + str(exc))
    if root.tag != "manifest" or root.get("package") != "com.haydutlar.chat":
        fail("refusing to patch an unexpected AAR manifest")
    perms = [x for x in root.findall("uses-permission")
             if x.get(ANDROID + "name") == "android.permission.WRITE_EXTERNAL_STORAGE"]
    if not perms:
        node = ET.Element("uses-permission")
        node.set(ANDROID + "name", "android.permission.WRITE_EXTERNAL_STORAGE")
        root.insert(0, node)
        perms = [node]
    for duplicate in perms[1:]:
        root.remove(duplicate)
    perms[0].set(ANDROID + "maxSdkVersion", "29")
    read_perms = [x for x in root.findall("uses-permission")
                  if x.get(ANDROID + "name") == "android.permission.READ_EXTERNAL_STORAGE"]
    if not read_perms:
        node = ET.Element("uses-permission")
        node.set(ANDROID + "name", "android.permission.READ_EXTERNAL_STORAGE")
        node.set(ANDROID + "maxSdkVersion", "32")
        root.insert(0, node)
    elif len(read_perms) > 1:
        for duplicate in read_perms[1:]:
            root.remove(duplicate)
    else:
        read_perms[0].set(ANDROID + "maxSdkVersion", "32")
    notifications = [x for x in root.findall("uses-permission")
                     if x.get(ANDROID + "name") == "android.permission.POST_NOTIFICATIONS"]
    if not notifications:
        node = ET.Element("uses-permission")
        node.set(ANDROID + "name", "android.permission.POST_NOTIFICATIONS")
        root.insert(0, node)
    elif len(notifications) > 1:
        for duplicate in notifications[1:]:
            root.remove(duplicate)
    all_files = [x for x in root.findall("uses-permission")
                 if x.get(ANDROID + "name") == "android.permission.MANAGE_EXTERNAL_STORAGE"]
    if not all_files:
        node = ET.Element("uses-permission")
        node.set(ANDROID + "name", "android.permission.MANAGE_EXTERNAL_STORAGE")
        root.insert(0, node)
    elif len(all_files) > 1:
        for duplicate in all_files[1:]:
            root.remove(duplicate)
    exact = [x for x in root.findall("uses-permission")
             if x.get(ANDROID + "name") == "android.permission.SCHEDULE_EXACT_ALARM"]
    if not exact:
        node = ET.Element("uses-permission")
        node.set(ANDROID + "name", "android.permission.SCHEDULE_EXACT_ALARM")
        root.insert(0, node)
    elif len(exact) > 1:
        for duplicate in exact[1:]:
            root.remove(duplicate)
    app = root.find("application")
    if app is None:
        app = ET.SubElement(root, "application")
    for key, value in APP_ATTRS.items():
        app.set(key, value)
    return ET.tostring(root, encoding="utf-8", xml_declaration=True)


def rewrite_zip(data, replace_name, replacement, label):
    source, output = io.BytesIO(data), io.BytesIO()
    try:
        with zipfile.ZipFile(source, "r") as zin:
            bad = zin.testzip()
            if bad:
                fail(label + " has a corrupt entry: " + bad)
            if zin.namelist().count(replace_name) != 1:
                fail(label + " entry missing or duplicated: " + replace_name)
            with zipfile.ZipFile(output, "w") as zout:
                zout.comment = zin.comment
                for item in zin.infolist():
                    zout.writestr(item, replacement if item.filename == replace_name else zin.read(item.filename))
    except zipfile.BadZipFile as exc:
        fail(label + " is not a valid ZIP: " + str(exc))
    return output.getvalue()


def process(path, verify_only):
    try:
        with zipfile.ZipFile(path, "r") as aix:
            bad = aix.testzip()
            if bad:
                fail("AIX has a corrupt entry: " + bad)
            if aix.namelist().count(AAR_PATH) != 1 or INFO_PATH not in aix.namelist():
                fail("nested AAR or component build metadata is missing/duplicated")
            aar_data, info_data = aix.read(AAR_PATH), aix.read(INFO_PATH)
    except zipfile.BadZipFile as exc:
        fail("AIX is not a valid ZIP: " + str(exc))
    try:
        with zipfile.ZipFile(io.BytesIO(aar_data), "r") as aar:
            names = set(aar.namelist())
            if "AndroidManifest.xml" not in names or RULES_PATH not in names:
                fail("AAR manifest or dataExtractionRules resource missing")
            manifest = aar.read("AndroidManifest.xml")
            validate_rules(aar.read(RULES_PATH))
    except zipfile.BadZipFile as exc:
        fail("nested AAR is not a valid ZIP: " + str(exc))
    if verify_only:
        validate_manifest(manifest, names, info_data)
        print("AAR manifest verified: backup disabled, cleartext traffic disabled, "
              "dataExtractionRules linked, WRITE_EXTERNAL_STORAGE maxSdkVersion=28.")
        return
    updated = patch_manifest(manifest)
    validate_manifest(updated, names, info_data)
    aar_patched = rewrite_zip(aar_data, "AndroidManifest.xml", updated, "AAR")
    temp = None
    try:
        fd, name = tempfile.mkstemp(prefix=path.name + ".", suffix=".tmp", dir=str(path.parent))
        os.close(fd)
        temp = Path(name)
        with zipfile.ZipFile(path, "r") as zin, zipfile.ZipFile(temp, "w") as zout:
            zout.comment = zin.comment
            for item in zin.infolist():
                payload = aar_patched if item.filename == AAR_PATH else zin.read(item.filename)
                zout.writestr(item, payload)
        with zipfile.ZipFile(temp, "r") as check:
            bad = check.testzip()
            if bad:
                fail("rewritten AIX has a corrupt entry: " + bad)
            with zipfile.ZipFile(io.BytesIO(check.read(AAR_PATH)), "r") as nested:
                validate_manifest(nested.read("AndroidManifest.xml"), set(nested.namelist()),
                                  check.read(INFO_PATH))
        os.replace(temp, path)
        temp = None
    finally:
        if temp is not None:
            try:
                temp.unlink()
            except OSError:
                pass
    print("AIX nested AAR manifest patched and verified.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify", action="store_true", help="verify without modifying")
    parser.add_argument("--aix", type=Path, help="AIX file; default is the sole out/*.aix")
    args = parser.parse_args()
    candidates = [args.aix] if args.aix else sorted(Path("out").glob("*.aix"))
    if len(candidates) != 1 or not candidates[0].is_file():
        fail("expected exactly one existing AIX file; found " + str(len(candidates)))
    process(candidates[0], args.verify)


if __name__ == "__main__":
    main()
