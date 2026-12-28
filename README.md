![Vərəq — An offline PDF reader for Android](branding/header.png)

[Azərbaycan dilində](docs/README.az.md) · [Build from source](#build-from-source) · [Report a problem](#report-a-problem)

**Vərəq** means *a sheet of paper* in Azerbaijani. Pick a PDF, pull a corner to turn the page, and fold the top corner to mark your place. The next time you open the book, your notes and folded corners are right where you left them.

The app runs on Android 8 and later. It has no account, ads, analytics, or internet permission.

## Your first book

1. Tap **EN** on the shelf to switch from Azerbaijani to English.
2. Tap **Add PDF** and choose a book. Select **Keep offline copy** if you want a private copy that stays available when the original moves.
3. Open the cover. Drag a corner slowly and let it fall back, or pull farther to finish the turn. Tap the center for controls.
4. Rotate your device for a two-page spread. Use **Fit width** for small print or **Reduce motion** for instant page changes.

## A shelf of your own

| | |
| --- | --- |
| **Collect** | Use the first page as a cover or choose your own. Search titles and organize books by reading status. |
| **Read** | Choose a single page or landscape spread, crop margins, zoom into diagrams, and switch to right-to-left order. |
| **Annotate** | Highlight an area, add a note, or write directly on the page with a pressure-sensitive pen. Search typed notes and jump to pages with handwriting. |
| **Set the mood** | Try Rainy Day, Coffee Shop, Classic Library, Midnight, Vintage, or Minimal. Adjust page sounds, ambience, and brightness separately. |

## What stays on your device

Vərəq stores reading progress and annotations locally, separately from the original PDF. Removing a book deletes its app-owned copy and notes. Keep the source file somewhere safe. Uninstalling the app clears local reading data.

A cloud storage provider may need a connection to supply the initial file. For airplane mode, finish importing a private copy before going offline.

## Build from source

Open the project in Android Studio with JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. The first Gradle build needs access to the dependency repositories.

**Windows PowerShell**

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

**macOS and Linux**

```sh
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also run **Actions → Build Android APK → Run workflow** in your own fork. Download the **Vereq-debug** artifact when the job finishes. Debug builds signed with different keys cannot update one another.

## Under the cover

Kotlin and Jetpack Compose power the library. Android PdfRenderer renders pages on demand, and OpenGL ES draws the moving page mesh. Room stores books and annotations. DataStore holds preferences. The Android package remains `az.velum` for compatibility with earlier installations.

**Current limits** · Password-protected PDFs need an unlocked copy. Stylus erasing and pen vibration depend on what Android exposes. Handwriting is stored as strokes and is not searchable as text.

## Report a problem

Open an issue with your device model, Android version, and steps to reproduce it. Please use a synthetic document instead of uploading a personal book. See [the test guide](docs/testing.md) and [credits](CREDITS.md).

If Vərəq has earned a place on your shelf, a star helps other readers find it.
