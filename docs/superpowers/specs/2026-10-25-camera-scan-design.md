# Camera Document Scan — Design

## Goal
Capture a document with the camera and save it as a PDF or as JPEG images, chosen by the user.

## Approach
Google ML Kit Document Scanner (`play-services-mlkit-document-scanner`). It provides the camera UI, edge detection, crop, filters, multi-page capture and gallery import, so no `CAMERA` permission or custom UI is needed. Requires Google Play Services.

## Flow
1. Home grid gets a **Scan** card (first in the primary grid).
2. Tap opens a dialog: **Save as PDF** / **Save as Images** (asked every time, not persisted).
3. Scanner launches with the matching result format (`RESULT_FORMAT_PDF` or `RESULT_FORMAT_JPEG`).
4. `ScanDocument.save` copies the output into `cacheDir` and exposes it via the existing FileProvider, returning a `WorkResult.Success` (PDF: one file; images: `outputUris` + `pageCount`).
5. Home records a recent entry, sets `PdfWorkSession.lastResult` and navigates to the existing Result screen.

## Errors
- User cancels the scanner: no-op.
- Scanner launch failure or copy failure: existing Error screen with a message.

## Components
- `domain/ScanDocument.kt` — scanner options, file naming, result copy.
- `ui/screens/HomeScreen.kt` — Scan card, format dialog, activity result launcher.
- `navigation/NavGraph.kt` — `onScanFinished` / `onScanError` wiring.
- `data/RecentFile` — `OP_SCAN_PDF` / `OP_SCAN_IMAGE` labels (images open with an image MIME type).
- Strings added to `values` and every `values-xx` locale.

## Out of scope
Custom camera, own crop UI, OCR, remembering the format choice.

## Testing
Unit test for the output base-name format. Scanner flow verified manually on a device/emulator with Google Play Services.
