# DocuMind 1.0.0

## What's included

- Scan or import documents, recognize Latin-script text with ML Kit, detect language, and translate between Arabic, French, and English.
- Extract common document details and generate extractive summaries.
- Organize documents by category, search the library, and mark favorites.
- Export documents to PDF and the library to CSV.
- View local document statistics and create local date reminders.
- Use optional PIN/biometric app locking, English/French/Arabic interface resources, and light/dark/system appearance.
- Keep documents on-device by default. Google sign-in and text-only Firestore backup are optional; page images are not backed up.

## Installation

Download `DocuMind-v1.0.0.apk` to an Android 7.0 (API 24) or newer device, allow the browser/file manager to install unknown apps if prompted, then open the APK to install. Google Play services are required; internet is needed for first-time model downloads. Play Protect may warn because this APK is distributed outside Google Play.

## APK integrity

- SHA-256: `60307FE54C1FA9DE691C2E55B235D6A6F5D5DA3C035B55F81F2356FCD54787F3`
- Signer certificate SHA-256: `b40b30420c96f354e93f218e8b23adf757419d9fb6299cffcd623a1285c90d13`

## Limitations

- OCR is configured for Latin script and does not read Arabic script.
- Summaries are extractive, not generative.
- ML Kit models may download on first use.
- Firestore backup is optional and text/metadata only; scanned page images remain on-device.
- This release APK was built and signature-verified, but has not been installed or exercised on a device in this environment.

## Credits

Photos are credited in the project README to their Unsplash and Pexels photographers. Lottie animation author names remain to be added by the project maintainer. ML Kit and Firebase/Google Play services are third-party products subject to their respective terms.
