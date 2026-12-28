# Testing Vərəq

Run `./gradlew testDebugUnitTest lintDebug assembleDebug` from the repository root. For instrumentation use `./gradlew connectedDebugAndroidTest` on a disposable emulator. Avoid running instrumentation on your personal library because the test runner may uninstall the app.

Generate synthetic PDFs with Python 3, ReportLab and Pillow.

```sh
python -m pip install reportlab==4.4.9 Pillow
python tools/fixtures.py --long 2000
```

Pass `--font` with the path to a local TrueType font supporting Azerbaijani if the default is missing. Optional `--stress 500` and `--stress 1024` create large files independently of the page count. Keep generated PDFs out of Git.

1. Import the mixed-orientation PDF as an offline copy. Open the cover, turn a page, then cancel a slow turn.
2. Rotate the device. Check the corner labels, page order and orientation.
3. Fold a corner, add handwriting and a typed note. Force-stop the app and reopen it in airplane mode.
4. Check your last page, fold and annotations. Try the same sequence with reduced motion.
