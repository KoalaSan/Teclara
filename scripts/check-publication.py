#!/usr/bin/env python3
"""Fail closed unless a release matches the reviewed tag, artifact and stable channel."""

import hashlib
import json
import os
from pathlib import Path
import re
import sys
import urllib.error
import urllib.request

PACKAGE = "es.koalasan.teclara"
REPO = "KoalaSan/Teclara"
API = f"https://api.github.com/repos/{REPO}"
TAG_RE = re.compile(r"v\d+(?:\.\d+){1,3}")
COMMIT_RE = re.compile(r"[a-f0-9]{40}")
CERT_RE = re.compile(r"[a-f0-9]{64}")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def verify_local(apk, tag, reviewed_commit, signer, signature_file, badging_file):
    apk = Path(apk)
    manifest = json.loads((apk.parent / "update.json").read_text())
    require(TAG_RE.fullmatch(tag), "Invalid stable tag")
    require(COMMIT_RE.fullmatch(reviewed_commit), "Invalid reviewed commit")
    require((apk.parent / "source-commit.txt").read_text().strip() == reviewed_commit, "Source mismatch")
    require(manifest["packageName"] == PACKAGE, "Invalid package")
    require(type(manifest["versionCode"]) is int and manifest["versionCode"] > 0, "Invalid versionCode")
    require(f"v{manifest['versionName']}" == tag and manifest["apkName"] == apk.name, "Tag or APK name mismatch")
    require(hashlib.sha256(apk.read_bytes()).hexdigest() == manifest["sha256"], "APK digest mismatch")
    expected = signer.lower().replace(":", "")
    require(CERT_RE.fullmatch(expected), "No authorized certificate")
    certs = re.findall(r"certificate SHA-256 digest: ([0-9a-fA-F]+)", Path(signature_file).read_text())
    require([c.lower() for c in certs] == [expected], "Signer mismatch")
    badging = Path(badging_file).read_text().splitlines()[0]
    m = re.search(r"name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", badging)
    require(m and m.groups() == (PACKAGE, str(manifest["versionCode"]), manifest["versionName"]), "Package metadata mismatch")
    return manifest


def verify_remote(manifest, tag, reviewed_commit, get_api, public_json):
    # Dereference annotated tags safely and reject changes between build and publish.
    ref = get_api(f"/git/ref/tags/{tag}")["object"]
    for _ in range(4):
        if ref["type"] != "tag":
            break
        require(COMMIT_RE.fullmatch(ref["sha"]), "Invalid annotated tag ID")
        ref = get_api(f"/git/tags/{ref['sha']}")["object"]
    require(ref["type"] == "commit" and ref["sha"] == reviewed_commit, "Tag changed after build")
    require(get_api(f"/releases/tags/{tag}", missing=True) is None, "Refusing to overwrite an existing release")

    previous = get_api("/releases/latest", missing=True)
    if previous:
        oldtag = previous["tag_name"]
        require(TAG_RE.fullmatch(oldtag), "Invalid prior tag")
        asset = next((a for a in previous["assets"] if a["name"] == "update.json" and a["state"] == "uploaded"), None)
        require(asset, "Previous stable release lacks update metadata; owner review required")
        old_url = f"https://github.com/{REPO}/releases/download/{oldtag}/update.json"
        require(asset["browser_download_url"] == old_url, "Invalid prior asset URL")
        old = public_json(old_url)
        require(old["packageName"] == PACKAGE and type(old["versionCode"]) is int, "Invalid prior metadata")
        require(manifest["versionCode"] > old["versionCode"], "Stable versionCode must increase")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def main():
    apk, tag, reviewed_commit, signer, signature_file, badging_file = sys.argv[1:]
    require(os.environ.get("GITHUB_REPOSITORY", "").lower() == REPO.lower(), "Wrong repository")
    token = os.environ.get("GH_TOKEN")
    require(token, "Missing GitHub workflow token")
    manifest = verify_local(apk, tag, reviewed_commit, signer, signature_file, badging_file)

    # The token is sent only to a fixed API host; authenticated redirect requests are denied.
    opener = urllib.request.build_opener(NoRedirect())

    def get_api(path, missing=False):
        request = urllib.request.Request(
            API + path,
            headers={"Authorization": f"Bearer {token}", "Accept": "application/vnd.github+json",
                     "User-Agent": "Teclara-release-verification"},
        )
        try:
            with opener.open(request, timeout=30) as response:
                return json.loads(response.read(1_048_576))
        except urllib.error.HTTPError as error:
            if missing and error.code == 404:
                return None
            raise

    def public_json(url):
        # Never forward a GitHub access token to public asset/CDN redirects.
        with urllib.request.urlopen(url, timeout=30) as response:
            return json.loads(response.read(65_536))

    verify_remote(manifest, tag, reviewed_commit, get_api, public_json)
    print("Verified signed artifact, reviewed tag, and monotonically increasing stable version")


if __name__ == "__main__":
    main()
