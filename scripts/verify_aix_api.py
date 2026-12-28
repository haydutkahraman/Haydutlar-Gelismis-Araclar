#!/usr/bin/env python3
"""Verify AIX block metadata against the compiled AndroidRuntime class signatures."""
from pathlib import Path
import io
import json
import re
import subprocess
import sys
import tempfile
import zipfile

aix_path = Path(sys.argv[1]) if len(sys.argv) > 1 else next(Path("out").glob("*.aix"))
root = "com.haydutlar.chat/"
with zipfile.ZipFile(aix_path) as aix:
    if aix.testzip():
        raise SystemExit("AIX ZIP integrity check failed")
    component_data = json.loads(aix.read(root + "components.json"))
    component = next((x for x in component_data if x.get("type") == "com.haydutlar.chat.HaydutlarChat"), None)
    if component is None:
        raise SystemExit("HaydutlarChat component metadata is missing")
    runtime_bytes = aix.read(root + "files/AndroidRuntime.jar")
    dex_bytes = aix.read(root + "classes.jar")

with zipfile.ZipFile(io.BytesIO(runtime_bytes)) as runtime:
    class_name = "com/haydutlar/chat/HaydutlarChat.class"
    if class_name not in runtime.namelist():
        raise SystemExit("AndroidRuntime.jar does not contain the main extension class")
with zipfile.ZipFile(io.BytesIO(dex_bytes)) as dex:
    if "classes.dex" not in dex.namelist():
        raise SystemExit("classes.jar does not contain the compiled DEX payload")

with tempfile.NamedTemporaryFile(suffix=".jar") as jar:
    jar.write(runtime_bytes)
    jar.flush()
    result = subprocess.run(
        ["javap", "-classpath", jar.name, "-public", "com.haydutlar.chat.HaydutlarChat"],
        check=True, capture_output=True, text=True
    )

compiled = {}
for line in result.stdout.splitlines():
    match = re.match(r"\\s*public\\s+(?:synchronized\\s+)?(.+?)\\s+([A-Za-z_$][\\w$]*)\\((.*)\\);$", line)
    if not match:
        continue
    return_type, name, raw_params = match.groups()
    params = [] if not raw_params.strip() else [x.strip() for x in raw_params.split(",")]
    compiled[(name, len(params))] = (return_type.strip(), params)

def compatible(meta_type, java_type):
    if meta_type == "text":
        return java_type == "java.lang.String"
    if meta_type == "boolean":
        return java_type == "boolean"
    if meta_type == "number":
        return java_type in {"int", "long", "float", "double"}
    if meta_type == "list":
        return java_type.endswith("YailList")
    return True

errors = []
for group in ("methods", "events"):
    entries = component.get(group, [])
    names = [x.get("name") for x in entries]
    if len(names) != len(set(names)):
        errors.append("Duplicate names in components.json " + group)
    for item in entries:
        name = item.get("name", "")
        params = item.get("params", [])
        signature = compiled.get((name, len(params)))
        if signature is None:
            errors.append(f"{group}: compiled method missing or parameter count mismatch: {name}")
            continue
        return_type, java_params = signature
        for index, (meta_param, java_type) in enumerate(zip(params, java_params)):
            if not compatible(meta_param.get("type", ""), java_type):
                errors.append(f"{group}: {name} parameter {index + 1}: metadata={meta_param.get('type')} compiled={java_type}")
        if group == "methods":
            expected = item.get("returnType", "void")
            if expected == "void" and return_type != "void":
                errors.append(f"{name}: metadata return void but compiled {return_type}")
            elif expected == "text" and return_type != "java.lang.String":
                errors.append(f"{name}: metadata return text but compiled {return_type}")
            elif expected == "boolean" and return_type != "boolean":
                errors.append(f"{name}: metadata return boolean but compiled {return_type}")
            elif expected == "number" and return_type not in {"int", "long", "float", "double"}:
                errors.append(f"{name}: metadata return number but compiled {return_type}")
            elif expected == "list" and not return_type.endswith("YailList"):
                errors.append(f"{name}: metadata return list but compiled {return_type}")

if errors:
    print("AIX API SIGNATURE CHECK FAILED")
    for error in errors:
        print(" - " + error)
    raise SystemExit(1)

print(f"AIX API SIGNATURE CHECK PASSED: {len(component.get('methods', []))} methods, {len(component.get('events', []))} events; DEX and AndroidRuntime payloads present.")
