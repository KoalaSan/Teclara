# Stable update channel

- Android package: `es.koalasan.teclara`; debug builds use `es.koalasan.teclara.debug`.
- Repository: `KoalaSan/Teclara`. Keep release downloads publicly accessible; do not embed a token.
- The first installation comes from a signed release APK. Later installations are requested from **Ajustes → Actualizaciones**, checked against the installed package, version, certificate and APK digest. Android asks for permission.
- Configure an owner-authorized release key before running the tag workflow: secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`, repository variable `RELEASE_SIGNER_SHA256` with that certificate's SHA-256. Do not commit credentials.
- Before a release, increment versionCode and versionName in app/build.gradle.kts, run unit tests, lint, assemble, inspect the real APK and physically test Teclara. Create `v<versionName>` only after review, then explicitly dispatch the signed release workflow with that existing tag. Tags alone never publish. The workflow refuses a missing or mismatched key, incorrect package/tag, or invalid APK. Only successful signed builds create a stable release.
- The stable release offers one APK and `update.json` containing packageName, versionCode, versionName, apkName, sha256. Date or semantic version alone is not used to determine an upgrade: a monotonically increasing versionCode is required.
- Debug artifacts are not published as stable releases. Existing hcboard installations are untouched and cannot be replaced by Teclara. Manual encrypted backups keep the upstream wire format for compatibility.
