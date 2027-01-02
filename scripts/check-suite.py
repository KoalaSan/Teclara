#!/usr/bin/env python3
"""Fast, offline invariants for the Teclara adaptation, independent of AGP."""

from pathlib import Path
import xml.etree.ElementTree as ET
import re
import hashlib
import unittest
import tempfile
import subprocess
import json

root = Path(__file__).resolve().parents[1]
src = root / "app/src/main"
a = "{http://schemas.android.com/apk/res/android}"


class SuiteTests(unittest.TestCase):
    def test_components_and_network_scope(self):
        manifest = ET.parse(src / "AndroidManifest.xml").getroot()
        self.assertIn("android.permission.INTERNET", {p.attrib[a + "name"] for p in manifest.findall("uses-permission")})
        self.assertIn("android.permission.REQUEST_INSTALL_PACKAGES", {p.attrib[a + "name"] for p in manifest.findall("uses-permission")})
        app = manifest.find("application")
        self.assertEqual("false", app.attrib[a + "usesCleartextTraffic"])
        provider = next(p for p in app.findall("provider") if p.attrib[a + "authorities"] == "${applicationId}.suiteupdates")
        self.assertEqual("false", provider.attrib[a + "exported"])
        self.assertEqual("true", provider.attrib[a + "grantUriPermissions"])
        self.assertEqual("@xml/suite_update_paths", provider.find("meta-data").attrib[a + "resource"])
        paths = ET.parse(src / "res/xml/suite_update_paths.xml").getroot()
        self.assertEqual([("cache-path", "suite-updates/")], [(x.tag, x.attrib["path"]) for x in paths])
        ime = app.find("service")
        self.assertEqual("net.matasar.keyboard.ime.KeyboardService", ime.attrib[a + "name"])
        self.assertEqual("android.permission.BIND_INPUT_METHOD", ime.attrib[a + "permission"])
        method = ET.parse(src / "res/xml/method.xml").getroot()
        self.assertEqual("net.matasar.keyboard.settings.SettingsActivity", method.attrib[a + "settingsActivity"])
        calls = [f.relative_to(src).as_posix() for f in (src / "kotlin").rglob("*.kt") if f.name != "SuiteUpdates.kt" and "SuiteUpdates." in f.read_text()]
        self.assertEqual({"kotlin/net/matasar/keyboard/settings/SettingsActivity.kt", "kotlin/net/matasar/keyboard/onboarding/EnableActivity.kt"}, set(calls))
        settings_code = (src / "kotlin/net/matasar/keyboard/settings/SettingsActivity.kt").read_text()
        self.assertIn("KoalaSan/Teclara", settings_code)
        self.assertIn("Lifecycle.State.RESUMED", settings_code)

    def test_reports_are_settings_only(self):
        report = src / "kotlin/es/koalasan/suite/report/SuiteReports.kt"
        self.assertTrue(report.is_file())
        calls = [
            f.relative_to(src).as_posix()
            for f in (src / "kotlin").rglob("*.kt")
            if f != report and "SuiteReports." in f.read_text()
        ]
        self.assertEqual(["kotlin/net/matasar/keyboard/settings/SettingsActivity.kt"], calls)
        settings_code = (src / calls[0]).read_text()
        self.assertIn("SuiteReports.install(applicationContext)", settings_code)
        self.assertIn("SuiteReports.show(this@SettingsActivity, updateRepo)", settings_code)
        self.assertIn("KoalaSan/Teclara", settings_code)
        self.assertIn("R.string.settings_report_problem", settings_code)
        self.assertNotIn("java.net.", report.read_text())
        self.assertNotIn("HttpURLConnection", report.read_text())
        self.assertNotIn("error.message", report.read_text())

    def test_localization_complete_and_xml(self):
        for file in (src / "res").rglob("*.xml"):
            ET.parse(file)
        en = {x.attrib["name"]: x for x in ET.parse(src / "res/values/strings.xml").getroot() if x.attrib.get("translatable") != "false"}
        es = {x.attrib["name"]: x for x in ET.parse(src / "res/values-es/strings.xml").getroot()}
        self.assertEqual(en.keys(), es.keys())
        for key in en:
            self.assertEqual(en[key].tag, es[key].tag)
            self.assertEqual(len(en[key]), len(es[key]))
            for orig, translated in zip(en[key].iter(), es[key].iter()):
                self.assertEqual(orig.get("quantity"), translated.get("quantity"))
                self.assertEqual(sorted(re.findall(r"%\d+\$[sd]", orig.text or "")), sorted(re.findall(r"%\d+\$[sd]", translated.text or "")), key)

    def test_update_metadata(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            apk = directory / "Teclara-v1.0.0.apk"
            apk.write_bytes(b"fixture bytes")
            package = directory / "badging.txt"
            package.write_text("package: name='es.koalasan.teclara' versionCode='1' versionName='1.0.0'\n")
            cert = "a" * 64
            signature = directory / "signer.txt"
            signature.write_text(f"Signer #1 certificate SHA-256 digest: {cert}\n")
            cmd = ["python3", str(root / "scripts/stage-update.py"), str(apk), str(package), str(signature)]
            self.assertEqual(0, subprocess.run(cmd + [cert, "v1.0.0"], capture_output=True).returncode)
            self.assertEqual({"packageName": "es.koalasan.teclara", "versionCode": 1, "versionName": "1.0.0", "apkName": apk.name, "sha256": hashlib.sha256(apk.read_bytes()).hexdigest()}, json.loads((directory / "update.json").read_text()))
            self.assertNotEqual(0, subprocess.run(cmd + ["b" * 64, "v1.0.0"], capture_output=True).returncode)
            self.assertNotEqual(0, subprocess.run(cmd + [cert, "v1.0.1"], capture_output=True).returncode)
            package.write_text("package: name='es.koalasan.teclara.debug' versionCode='1' versionName='1.0.0'\n")
            self.assertNotEqual(0, subprocess.run(cmd + [cert, "v1.0.0"], capture_output=True).returncode)


class PublicationTests(unittest.TestCase):
    def test_local_publication_invariants(self):
        import importlib.util
        spec = importlib.util.spec_from_file_location("publication", root / "scripts/check-publication.py")
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            apk = directory / "Teclara-v1.2.0.apk"
            apk.write_bytes(b"fixture bytes")
            commit = "c" * 40
            cert = "d" * 64
            (directory / "source-commit.txt").write_text(commit)
            (directory / "update.json").write_text(json.dumps({
                "packageName": "es.koalasan.teclara", "versionCode": 12,
                "versionName": "1.2.0", "apkName": apk.name,
                "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
            }))
            signature = directory / "signature.txt"
            signature.write_text(f"Signer #1 certificate SHA-256 digest: {cert}\n")
            badging = directory / "badging.txt"
            badging.write_text("package: name='es.koalasan.teclara' versionCode='12' versionName='1.2.0'\n")
            manifest = mod.verify_local(apk, "v1.2.0", commit, cert, signature, badging)
            self.assertEqual(12, manifest["versionCode"])
            with self.assertRaises(ValueError):
                mod.verify_local(apk, "v1.2.0", commit, "e" * 64, signature, badging)
            with self.assertRaises(ValueError):
                mod.verify_local(apk, "v1.2.0", "e" * 40, cert, signature, badging)
            apk.write_bytes(b"changed")
            with self.assertRaises(ValueError):
                mod.verify_local(apk, "v1.2.0", commit, cert, signature, badging)

    def test_remote_publication_ref_and_monotonic_version(self):
        import importlib.util
        spec = importlib.util.spec_from_file_location("publication", root / "scripts/check-publication.py")
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        tag = "v1.2.0"
        commit = "c" * 40
        manifest = {"versionCode": 12}
        ref = {"type": "commit", "sha": commit}
        previous = {"tag_name": "v1.1.0", "assets": [{
            "name": "update.json", "state": "uploaded",
            "browser_download_url": "https://github.com/KoalaSan/Teclara/releases/download/v1.1.0/update.json",
        }]}
        def api(path, missing=False):
            if path == f"/git/ref/tags/{tag}":
                return {"object": ref}
            if path == f"/releases/tags/{tag}":
                return None
            if path == "/releases/latest":
                return previous
            self.fail(path)
        mod.verify_remote(manifest, tag, commit, api, lambda url: {"packageName": "es.koalasan.teclara", "versionCode": 11})
        with self.assertRaises(ValueError):
            mod.verify_remote(manifest, tag, commit, api, lambda url: {"packageName": "es.koalasan.teclara", "versionCode": 12})
        ref["sha"] = "e" * 40
        with self.assertRaises(ValueError):
            mod.verify_remote(manifest, tag, commit, api, lambda url: {"packageName": "es.koalasan.teclara", "versionCode": 11})


if __name__ == "__main__":
    unittest.main()
