# Privacy Policy for Teclara

**Effective Date:** January 1, 2027
**Repository:** [github.com/KoalaSan/Teclara](https://github.com/KoalaSan/Teclara)
**Upstream:** [github.com/matasarei/hcboard](https://github.com/matasarei/hcboard)
**Licence:** Apache-2.0

Teclara is an open-source on-screen keyboard (Input Method Editor) for Android designed with a strict, verifiable commitment to user privacy: **it does not log keystrokes or transmit the text typed or translated.**

---

## 1. GitHub updates and optional local translation

Teclara is an independently branded fork of hcboard. Unlike the original keyboard, it declares `INTERNET` and `REQUEST_INSTALL_PACKAGES` for the release updater. The updater is invoked only from the foreground Settings activity, not the input method service. It fetches release information and, after user confirmation, downloads the selected APK using HTTPS. The operating system must confirm installation. GitHub receives the normal HTTP and connection information, including IP address.

Keystrokes, custom words, clipboard contents, macros, credentials, application identifiers from diagnostics and user data are never passed to the updater. No ads or first-party analytics are included. Optional translation (available from the clipboard panel) uses Google ML Kit, which can download models and send technical performance and usage metrics to Google. Text input and translations are processed on-device and are not sent to Google; see [ML Kit Terms & Privacy](https://developers.google.com/ml-kit/terms). A translation only starts on explicit user action. A separate voluntary report feature, available only from Settings → About → Report a problem, captures bounded technical summaries locally (exception class and code frames, never messages, Logcat or typed content) after Settings has been opened. Crash details are optional, off by default in a report, and deletable. The user sees the exact draft before opening GitHub or explicitly sharing text; reports may be public and are never uploaded automatically. Network permission is app-wide on Android; the implementation's separation is an auditable design constraint, not an operating-system isolation guarantee.

---

## 2. Keystrokes & Input Data

* **Zero Keystroke Logging:** Nothing you type is ever recorded, logged, or saved to storage automatically. The app stores explicit custom words and macros. The optional clipboard history also saves copied plain text locally after opt-in, up to 30 entries for 24 hours, with AES-GCM encryption in Android Keystore and no backup. Android-marked sensitive clips and password/private editor fields are excluded; history can be disabled or cleared.
* **No Cloud Processing:** All keyboard operations (typing, modifier chording, glide typing, suggestion generation) occur 100% locally on your device.
* **Transient Memory:** Text input is processed in real-time and handed directly to the active application via Android's standard `InputConnection` interface.

---

## 3. Word Suggestions & Dictionaries

* **Local Bundled Dictionaries:** All vocabulary and language word lists ship directly inside the app package (`assets/dictionaries/`). Typing dictionaries are bundled; optional translation models are downloaded separately from Google over Wi-Fi when the user requests translation.
* **Candidate Calculation:** Autocorrect and completion suggestions inspect only the word immediately preceding the text cursor.
* **Custom Words:** Words you explicitly add or block in Settings → Suggestions → Custom words are stored locally per language in Android Jetpack DataStore.
* **Sensitive Field Opt-Out:** In compliance with Android IME guidelines, suggestions and autocorrect are automatically and completely disabled in password fields, PIN/number fields, e-mail fields, URI fields, and terminal emulators. An app that asks for no suggestions gets none unless you explicitly allow that app with "Suggest in this app" in the gear sheet; that override never applies to password, PIN/number, e-mail, URI, or terminal fields.

---

## 4. Passwords & Autofill Security

* **Inline Suggestions:** Autofill suggestion chips shown in the toolbar are rendered directly by your device's chosen Password Manager via AndroidX Autofill. Teclara merely hosts the container view and cannot read or inspect the credentials inside those views.
* **"Fill a Login" Screen (`FillActivity`):** When filling credentials into terminal emulators or apps that do not support inline suggestions:
  * The screen is locked with `WindowManager.LayoutParams.FLAG_SECURE` to prevent screenshots, screen recording, and exposure in recent-app previews.
  * The username and password provided by your password manager are stored only in transient memory for a maximum of 30 seconds for a single, one-time injection into the requesting application. Started from a username field, the username is typed there and the password into the next password field of the same application, within 10 seconds; started from a password field or a terminal, only the password is typed. Switching to another application discards them.
  * Once committed, the memory reference is immediately wiped. Credentials are never written to disk, never logged, and never included in Android Intents or Bundles.

---

## 5. Local Data, Macros, Backups & Diagnostics

* **Local Preferences & Custom Words:** User preferences (such as keyboard height, selected theme, haptic feedback, and enabled languages) and custom words are stored on your device using Android Jetpack DataStore.
* **Macros & Secret Texts:** Macros are saved locally in their own DataStore. Text blocks marked **Secret** are masked on screen and encrypted at rest using AES-GCM with a key kept in the Android Keystore that never leaves the device. A **Copy field** block puts the active field's text on the clipboard only when you run the macro, does nothing in password fields, and marks the clipboard entry sensitive when the macro also includes a secret or random keys.
* **Android Auto Backup:** Your preferences, custom words, and macros (`datastore/`) are included in Android's own cloud backup and device transfer when you have Android backup turned on. Secret macro texts carry only their Keystore-encrypted form and cannot be decrypted on another device.
* **Manual Backup Export & Import:** Exporting writes a JSON file only where you save it through Android's system file picker; Teclara does not send backups over the network. Secret macro texts in the export are encrypted with a passphrase you choose (PBKDF2-SHA256 and AES-GCM) that is never stored anywhere.
* **Diagnostics:** The diagnostics section in Settings is hidden until you tap "Show diagnostics". It displays only the app version and the commit it was built from, window insets, input types, target package names, and the keyboard window's last moves held in transient memory to help diagnose layout issues. "Copy diagnostics" puts that same text on the clipboard, only when you tap it. It never displays or records typed content.

---

## 6. Children's Privacy

Teclara does not log or transmit keyboard input. Optional ML Kit translation may involve technical metrics governed by the linked Google terms; Teclara does not maintain user profiles.

---

## 7. Open Source Verification

Because privacy claims should be independently verifiable, Teclara is fully open source under the Apache License 2.0. The complete source code, build scripts, and resource definitions are publicly available at:

[https://github.com/KoalaSan/Teclara](https://github.com/KoalaSan/Teclara)

---

## 8. Contact

If you have any questions or feedback regarding this Privacy Policy or Teclara's security architecture, you may open an issue on GitHub:

* **GitHub Issues:** [https://github.com/KoalaSan/Teclara/issues](https://github.com/KoalaSan/Teclara/issues)
