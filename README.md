# Sticker Batch

A private, local-first Android app that converts 3–30 images at once into a WhatsApp-compatible static sticker pack.

## What it does

- Picks multiple JPG, PNG, or WebP images with Android's system file picker.
- Adds one chosen image at a time to an existing pack and triggers WhatsApp's real pack-update flow.
- Applies the source orientation, fits each image onto a transparent 512 × 512 canvas, and writes WebP files under 100 KB.
- Creates a 96 × 96 PNG tray icon under 50 KB.
- Re-renders from pixels and then removes all non-image WebP chunks and all ancillary PNG chunks. Saved images contain no EXIF, GPS, XMP, ICC profile, comment, camera, or timestamp metadata.
- Stores created packs privately in the app's internal storage.
- Publishes packs under a unique, user-supplied name. Name matching ignores case and repeated whitespace, preventing accidental duplicate packs.
- Links an existing pack to a folder and resyncs its images in filename order while preserving the pack identifier. Folder updates are staged and rolled back if any image fails.
- Exposes the protected content-provider API WhatsApp expects and launches its add-pack flow.
- Supports both WhatsApp and WhatsApp Business when either app handles the official add-pack intent.

WhatsApp's documented third-party sticker import contract only accepts packs containing 3–30 stickers and exposes no consumer intent for sending a standalone sticker. The individual action therefore appends only the chosen image to an existing pack, bumps its data version, and asks WhatsApp to update that pack.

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

## Release signing

Release builds require these environment variables and fail closed when any are missing:

- `STICKER_BATCH_KEYSTORE_PATH`
- `STICKER_BATCH_STORE_PASSWORD`
- `STICKER_BATCH_KEY_ALIAS`
- `STICKER_BATCH_KEY_PASSWORD`

The signing keystore and credentials must remain outside Git. Build a signed release with `./gradlew assembleRelease`, then verify it with Android SDK Build Tools `apksigner verify --verbose --print-certs` before publishing.
