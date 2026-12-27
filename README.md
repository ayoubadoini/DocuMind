# DocuMind

An on-device-first document assistant for scanning, understanding, and organizing documents.

![Android](https://img.shields.io/badge/Android-min%20SDK%2024-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-11-orange?logo=openjdk&logoColor=white)
![ML Kit](https://img.shields.io/badge/ML%20Kit-document%20tools-4285F4?logo=google&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-optional%20sign--in%20%26%20backup-FFCA28?logo=firebase&logoColor=black)

> The requested `drawable-nodpi/logo_documind.png` is not present in this checkout, so this README does not embed a copied logo.

## Overview

DocuMind is a Java and XML Android application. It scans or imports pages, runs Latin-script text recognition, identifies the text language, translates between Arabic, French, and English with on-device translation models, extracts common entities, and creates extractive summaries. Documents can be categorized, searched, marked as favorites, and viewed in a local library.

The app also includes PDF and CSV export, SQLite-backed statistics, local date reminders, optional PIN and biometric app locking, English/French/Arabic UI resources with RTL support, and light/dark/system appearance settings. Google sign-in and text-only Firestore backup are optional. Local mode and each Google account use separate on-device databases.

## Download

Download **DocuMind 1.0.0** from the [latest GitHub Release](https://github.com/ayoubadoini/DocuMind/releases/latest/download/DocuMind-v1.0.0.apk).

- APK: `DocuMind-v1.0.0.apk`
- SHA-256: `60307FE54C1FA9DE691C2E55B235D6A6F5D5DA3C035B55F81F2356FCD54787F3`
- Minimum Android version: Android 7.0 (API 24)
- Requirements: Google Play services; internet access is needed to download ML Kit models on first use.

To install, download the APK on your Android phone, allow **Install unknown apps** for the browser or file manager that opened it (Android 8+), then open the APK and confirm installation. Android may show a Play Protect warning because this APK is distributed outside Google Play.

See [`docs/INSTALL.md`](docs/INSTALL.md) for installation instructions in English and French. The APK is signed with the DocuMind release certificate; verify the checksum before installation.

## Screenshots

Screenshots are intentionally not fabricated. Capture the running app with non-sensitive sample data and add the files under [`docs/screenshots/`](docs/screenshots/README.md).

| Screen | Screenshot |
|---|---|
| Welcome carousel | ![Welcome screenshot placeholder](docs/screenshots/01_welcome.png) |
| Home dashboard | ![Home screenshot placeholder](docs/screenshots/02_home.png) |
| Scan flow | ![Scan screenshot placeholder](docs/screenshots/03_scan.png) |
| Library and filters | ![Library screenshot placeholder](docs/screenshots/04_library.png) |
| Document detail | ![Document detail screenshot placeholder](docs/screenshots/05_document_detail.png) |
| Translation | ![Translation screenshot placeholder](docs/screenshots/06_translate.png) |
| Statistics | ![Statistics screenshot placeholder](docs/screenshots/07_statistics.png) |
| Settings | ![Settings screenshot placeholder](docs/screenshots/08_settings.png) |

Capture the welcome carousel, dashboard, scan preview, library (empty and populated if possible), document detail, translation, statistics, and settings. Do not include real IDs, personal documents, or private account data.

## Technology

| Component | Version in this project |
|---|---:|
| Android Gradle Plugin | 9.3.3 |
| Gradle wrapper | 9.5.0 |
| Android SDK | compile 37 / min 24 / target 37 |
| Java source/target | 11 |
| ML Kit Document Scanner | 16.0.0 |
| ML Kit Code Scanner | 16.1.0 |
| ML Kit Text Recognition (Latin) | 16.0.1 |
| ML Kit Language ID | 17.0.6 |
| ML Kit Translation | 17.0.3 |
| ML Kit Entity Extraction | 16.0.0-beta5 |
| ML Kit Face Detection | 16.1.7 |
| Firebase Authentication / Firestore | Firebase BoM 32.6.0 |
| Google Credential Manager / Google ID | 1.3.0 / 1.1.1 |
| Glide | 5.0.10 |
| PhotoView | 2.3.0 |
| Lottie | 6.7.1 |
| MPAndroidChart | 4.0.1 |
| WorkManager | 2.12.0 |
| AndroidX Biometric | 1.4.0 |
| Lifecycle LiveData / ViewModel | 2.10.0 |
| Facebook Shimmer | 0.5.0 |
| Material Components | 1.14.0 |
| RecyclerView | 1.3.2 |

Other dependencies are declared in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) and `app/build.gradle.kts`. Gradle selects JDK 25 for its daemon; app Java source and target compatibility are Java 11. The project does not pin an Android Studio IDE version.

## Architecture and storage

The app uses regular Java activities and XML layouts:

- `ui/` — welcome, home, scan, result, detail, library, translation, categories, settings, statistics, and lock screens.
- `adapter/` — RecyclerView document and page adapters.
- `model/` — serializable document, page, category, extracted-info, and reminder models.
- `data/` — `DocuMindDb` (`SQLiteOpenHelper`), repositories, statistics, backup, and reminder work.
- `ml/` — OCR, language identification, translation, entity extraction, face detection, summaries, and category suggestions.
- `util/` — preferences, locale, PIN, private-file, image, and export helpers.

Documents, pages, categories, extracted information, and reminders are persisted in SQLite. Scans are stored in app-private files. SharedPreferences stores app preferences and security settings. A separate local database is used for local mode, and a distinct database is selected for each signed-in Google UID. Firestore backup is opt-in and contains text and metadata only, never page images.

## Getting started

### Requirements

- Android Studio with support for Android Gradle Plugin 9.3.3 and Gradle 9.5.
- JDK 25 for the configured Gradle daemon (the app is compiled with Java 11 compatibility).
- Android SDK 37 and a device or emulator running API 24 or newer.
- Google Play services and an internet connection when downloading or using ML Kit models, Google sign-in, or Firestore backup.

### Clone and open

```bash
git clone https://github.com/ayoubadoini/DocuMind.git
cd DocuMind
```

Open the cloned folder in Android Studio and allow Gradle sync. The app applies the Google Services Gradle plugin, so configure Firebase before building:

1. Create a Firebase project and register the Android app with package name `com.ayoubadoini.documind`.
2. Enable Google as a Firebase Authentication provider.
3. Add the SHA-1 and SHA-256 signing certificate fingerprints. On Windows run `.\gradlew.bat signingReport`; on macOS/Linux run `./gradlew signingReport`.
4. Download the real `google-services.json` into `app/`. The tracked `app/google-services.json.example` is only a placeholder template. Never commit the real configuration file.
5. Create the Firestore database and publish these user-scoped rules:

```text
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

The matching rules are also in [`docs/firestore.rules`](docs/firestore.rules). Cloud backup is disabled by default and requires the user to sign in and enable it.

## Known limitations

- ML Kit OCR is configured for Latin script; it does not recognize Arabic script.
- Summaries are extractive, not generated.
- ML Kit language/translation models may need to download on first use and require Google Play services.
- Firestore backup stores document text and metadata only; scanned images remain local.
- No device/emulator test results are recorded in this repository.

## Privacy

Documents and scans stay on the device by default, stored in the app's private SQLite database and files directory. Cloud backup is optional, requires a signed-in account and explicit activation, and uploads text and metadata only. Never use real personal documents as repository test fixtures or screenshots.

## Course concepts in the code

| Concept studied | Example location |
|---|---|
| Activities and explicit Intents | `ui/` screens and their activity navigation |
| Activity Result APIs | `ui/ScanActivity.java`, `ui/ParametresActivity.java` |
| SQLite, `SQLiteOpenHelper`, `ContentValues`, and `Cursor` | `data/DocuMindDb.java` |
| SharedPreferences | `util/PrefsManager.java` |
| RecyclerView and adapters | `adapter/DocumentAdapter.java`, `adapter/PageAdapter.java` |
| Background work | `data/` repositories and WorkManager workers |
| ML Kit | `ml/` helpers |
| Firebase Authentication and Firestore | `util/AuthManager.java`, `data/BackupRepository.java` |
| Export and file sharing | `util/CsvExporter.java`, `util/PdfExporter.java` |

## Credits and third-party notices

Included photo assets are credited to photographers from Unsplash: Ion Sipilov, mdreza jalali, Aaron Burden, William Warby, Kelly Sikkema, Alex Beauchamp, Diane Alkier, FIN, Jaredd Craig, Windows, and Ling App; and from Pexels: Jakub Zerdzicki.

Lottie animation author names: **TODO: add author names**.

DocuMind uses ML Kit and Firebase/Google Play services SDKs. Those components remain subject to their respective third-party terms and notices. Their inclusion does not imply endorsement.

## License and author

This project is distributed under the [MIT License](LICENSE).

**Author:** Ayoub Adoini — ISET Sfax.

## Résumé en français

DocuMind aide à numériser, lire et organiser des documents sur Android.
L’application utilise l’OCR Latin de ML Kit, détecte la langue et traduit AR/FR/EN.
Elle extrait des informations, produit des résumés extractifs et classe les documents.
La bibliothèque permet la recherche, les favoris et les exports PDF/CSV.
Les données restent privées sur l’appareil par défaut.
La connexion Google et la sauvegarde Firestore du texte sont facultatives.
L’application comprend aussi des statistiques, des rappels et un verrouillage.
L’OCR ne reconnaît pas l’écriture arabe; les modèles peuvent nécessiter Internet.
