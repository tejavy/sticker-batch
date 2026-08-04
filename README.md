# Sticker Batch

A private, local-first Android app that converts 3–30 images at once into a WhatsApp-compatible static sticker pack.

## What it does

- Picks multiple JPG, PNG, or WebP images with Android's system file picker.
- Applies the source orientation, fits each image onto a transparent 512 × 512 canvas, and writes WebP files under 100 KB.
- Creates a 96 × 96 PNG tray icon under 50 KB.
- Re-renders from pixels and then removes all non-image WebP chunks and all ancillary PNG chunks. Saved images contain no EXIF, GPS, XMP, ICC profile, comment, camera, or timestamp metadata.
- Stores created packs privately in the app's internal storage.
- Exposes the protected content-provider API WhatsApp expects and launches its add-pack flow.
- Supports both WhatsApp and WhatsApp Business when either app handles the official add-pack intent.

## Build and run

1. Open this folder in Android Studio, or build from PowerShell:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

2. Install `app/build/outputs/apk/debug/app-debug.apk` on a device running Android 7.0 or newer.
3. Open **Sticker Batch**, select 3–30 images, enter a pack name and creator, then tap **Convert images**.
4. Confirm the pack in WhatsApp.

No storage permission is needed. The system picker grants access only to the files the user selects.

## Verification

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

The metadata tests inject EXIF/XMP/ICC/text chunks into WebP and PNG containers and verify that the scrubber removes them while preserving the image chunks.
