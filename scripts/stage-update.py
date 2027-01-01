#!/usr/bin/env python3
"""Stage updater metadata only from the actually verified release APK."""

import hashlib
import json
from pathlib import Path
import re
import sys

apk, badging, signature, expected_signer, tag = sys.argv[1:]
apk = Path(apk)
package_line = Path(badging).read_text().splitlines()[0]
match = re.search(r"name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", package_line)
if not match:
    raise SystemExit("Package badging unavailable")
package, version_code, version_name = match.groups()
if package != "es.koalasan.teclara" or int(version_code) <= 0 or f"v{version_name}" != tag:
    raise SystemExit("Wrong package/version/tag; release refused")
signers = re.findall(r"certificate SHA-256 digest: ([0-9a-fA-F]+)", Path(signature).read_text())
expected = expected_signer.lower().replace(":", "")
if not re.fullmatch(r"[a-f0-9]{64}", expected) or [s.lower() for s in signers] != [expected]:
    raise SystemExit("APK does not match the authorized certificate")
sha = hashlib.sha256(apk.read_bytes()).hexdigest()
update = {
    "packageName": package,
    "versionCode": int(version_code),
    "versionName": version_name,
    "apkName": apk.name,
    "sha256": sha,
}
(apk.parent / "update.json").write_text(json.dumps(update, indent=2) + "\n")
(apk.parent / "SHA256SUMS.txt").write_text(f"{sha}  {apk.name}\n")
print("Staged verified update metadata for", package, version_name)
