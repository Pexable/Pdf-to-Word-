# PDF to Word Converter (Android)

A Kotlin + Jetpack Compose Android app that extracts selectable text from a PDF and writes a valid `.docx` OOXML document.

## Build on GitHub

1. Create a GitHub repository.
2. Upload the complete contents of this project to the repository root.
3. Push to `main` or `master`, or run **Actions → Android APK Build → Run workflow**.
4. Open the completed workflow run and download the `pdf-to-word-debug-apk` artifact.
5. Extract the downloaded ZIP to get `app-debug.apk`.

The workflow uses JDK 17 and Gradle 8.9. A Gradle wrapper is not required because the workflow installs Gradle directly.

## Build locally

Install Android Studio / Android SDK and JDK 17, then run:

```bash
gradle assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Features and limitations

- PDF selection through Android Storage Access Framework (`OpenDocument`).
- DOCX output saved through `CreateDocument`; no broad storage permission is requested.
- Text extraction via PDFBox-Android.
- DOCX generated as a minimal OOXML ZIP package; Apache POI is not used.
- Scanned/image-only PDFs are detected but OCR is not included.
- Complex layout, images, tables, columns, annotations and exact typography are not reproduced.
- Password-protected PDFs are reported as unsupported.

## Release signing

This starter workflow builds a debug APK. For a production release, configure an upload keystore and signing secrets, then add a `signingConfigs` block and a release build step. Never commit keystore files or passwords to the repository.
