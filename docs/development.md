# RandomImage developer guide

## Build and run

Open `RandomImageIdea/` in Android Studio or use it as the Gradle working directory. The root-level `RandomImage/`, `RandomImageLib/`, and `RandomImagePro/` directories contain legacy Eclipse project metadata.

- Use a full JDK 21 and Gradle 9.6.0, the versions verified in the cloud environment. The Java sources target Java 11. Use the installed Gradle executable because the checkout lacks the wrapper JAR and properties.
- Install Android SDK Platform 37 (`platforms;android-37.0`) and Build Tools 36.0.0. Android Gradle Plugin 9.5.3 selects Build Tools 36.0.0 because the version declared by the modules is below its minimum. Both apps support API 23 and newer and target API 37.
- Set `ANDROID_HOME` to the installed SDK. On a local machine, Android Studio can also set `sdk.dir` in `RandomImageIdea/local.properties`. The checked-in value points to a Windows SDK location. Keep machine-specific changes out of commits.
- Dependency resolution uses Google Maven and Maven Central. The three JARs under `randomImageLib/libs/` are checked in.

Run the debug build from the repository root.

```sh
cd RandomImageIdea
gradle :randomImage:assembleDebug :randomImagePro:assembleDebug
```

In the prepared Codex cloud environment, use `/workspace/randomimage-toolchain/gradle` in place of `gradle`. The helper configures the JDK, SDK, cache, and HTTPS proxy.

Copy either debug APK to a test device with `adb install -r <apk>`, then open the installed app from the launcher. Android Studio can also build and run either app module on a connected device.

| Module | Application ID | Debug APK relative to `RandomImageIdea/` |
| --- | --- | --- |
| `randomImage` | `de.jeisfeld.randomimage` | `randomImage/build/outputs/apk/debug/randomImage-debug.apk` |
| `randomImagePro` | `de.jeisfeld.randomimagepro` | `randomImagePro/build/outputs/apk/debug/randomImagePro-debug.apk` |
| `randomImageLib` | Shared Android library | Built into both APKs |

The app modules supply the version, branding, and `has_premium` resource. Most Java code, resources, permissions, and Android component declarations live in the shared library. [Shared Android manifest](../RandomImageIdea/randomImageLib/src/main/AndroidManifest.xml)

### Optimized release builds

Both app modules use R8 for code shrinking, optimization, and obfuscation. Release builds also shrink resources. Debug builds and the local test suite use unminified code.

Run the release build from `RandomImageIdea/`.

```sh
gradle :randomImage:assembleRelease :randomImagePro:assembleRelease
```

Find the APKs under each app module's `build/outputs/apk/release/` directory. The checkout builds unsigned release APKs. Sign a copy for device testing, then run the device smoke tests below against that copy. Keep each release's `build/outputs/mapping/release/mapping.txt` with its APK so stack traces can be retraced.

The shared library supplies keep rules for serialized widget and notification enums that Android can retain in pending intents across app upgrades. It also preserves the names and public no-argument constructors of the four configuration fragments that Android's `PreferenceActivity` loads from settings headers. On a signed release build, open an entry from **Notification settings** and each widget type's entry from **Widget settings** to exercise that path. [Consumer rules](../RandomImageIdea/randomImageLib/consumer-rules.pro)

### Native debug symbols for Google Play

Both release bundles include native debug symbols in `BUNDLE-METADATA/com.android.tools.build.debugsymbols/`. Gradle checks the GIF decoder binaries against the recorded SHA-256 hashes before packaging the symbols. Upload the release AAB as usual. The symbol source files are shared by both editions. [Symbol archive and checksums](../RandomImageIdea/randomImageLib/native-debug-symbols/)

The published GIF AAR contains stripped binaries. The generator rebuilds the pinned GIF source and requires a byte-for-byte match after stripping before it exports symbols. If the GIF dependency changes, update the source and toolchain pins as needed, regenerate the archive and checksums from the upstream AAR, and update the symbol filenames in `RandomImageIdea/build.gradle`.

On Linux, install Android NDK 29.0.14206865 and SDK CMake 4.1.2 with Ninja. Run the following from the repository root with Python 3 and Git available.

```sh
python3 scripts/native_debug_symbols.py path/to/android-gif-drawable-1.2.32.aar \
  RandomImageIdea/randomImageLib/native-debug-symbols/android-gif-drawable-1.2.32.zip \
  --record-checksums \
  --ndk "$ANDROID_HOME/ndk/29.0.14206865" \
  --cmake "$ANDROID_HOME/cmake/4.1.2"
```

For an older release that needs a separate ZIP, use the exact uploaded AAB as input and omit `--record-checksums`. Attach the ZIP to that version in Play Console's **App bundle explorer**. [Android native debug symbols guide](https://developer.android.com/build/include-native-symbols)

## Architecture

| Area | Main classes | Responsibility |
| --- | --- | --- |
| App startup | `Application`, `MigrationUtil`, `SettingsActivity` | Initialize application context, run version migrations, set preference defaults, register receivers, and initialize notifications and image discovery. |
| List management | `MainConfigurationActivity`, `ConfigureImageListActivity`, `AddSentImagesActivity`, `ImageRegistry` | Create, select, and edit lists. Handle shared images, and back up and restore list definitions. |
| List loading and selection | `ImageList`, `StandardImageList`, `AsyncLoader` | Parse persisted entries, expand folders and nested lists, deduplicate resolved paths, and select images using list weights. |
| Full-screen viewer | `DisplayRandomImageActivity`, `CachedRandomFileProvider`, `PinchImageView` | Choose and display images, apply navigation modes, and preserve the current image and bounded history in Android instance state. The viewer also accepts image `ACTION_VIEW` intents. |
| Storage and media | `ImageUtil`, `MediaStoreUtil`, `FileUtil`, `SystemUtil`, `SdMountReceiver` | Resolve media and paths, discover images via MediaStore or the file system, and react to storage availability. |
| Scheduled display | `NotificationAlarmReceiver`, `NotificationBroadcastReceiver`, `NotificationUtil`, `WidgetAlarmReceiver` | Schedule notifications and widget refreshes. The external notification trigger is handled by `NotificationExternalTriggerReceiver`. |
| Home-screen widgets | `MiniWidget`, `ImageWidget`, `StackedImageWidget`, `StackedImageWidgetService` | The Mini Widget opens the viewer for a selected list. Random Image Frame displays one image and can refresh it on a schedule. Random Image Deck browses images as a deck or scrollable list using a `RemoteViewsService`. |

### First run

1. The viewer or setup launcher opens an activity derived from `StartActivity`, which requests the image access the app needs. Android 13 and later use `READ_MEDIA_IMAGES`. Older versions use storage permissions, and the app also requests `ACCESS_MEDIA_LOCATION` on Android 11 and later. The media permissions required to continue depend on the Android version.
2. With no existing lists, `ImageRegistry` creates an initial list. After image discovery, `DialogUtil.displaySearchForImageFoldersIfRequired` and `ImageList.addAllSdRoots` populate the list with recursive entries for the primary storage root and available external SD-card roots. With full image access, the list is intended to show all discoverable images on the device. Discovery uses MediaStore on Android 10 and later and filesystem scanning on older versions.
3. Use the setup launcher, or long-press a photo in the viewer and choose **Display image list**, to reach list configuration. A list can reference individual images, whole folders, parent folders with subfolders, and other lists. A folder or nested list can have a custom selection weight.
4. First Steps and screen-specific hints guide the user on a new installation. **Do not show again** persists a preference for the current hint. The app settings provide **Do not display info messages** to suppress all guidance hints and **Display all info messages** to re-enable them. [Permission flow](../RandomImageIdea/randomImageLib/src/main/java/de/jeisfeld/randomimage/StartActivity.java) · [First-use and hint dialogs](../RandomImageIdea/randomImageLib/src/main/java/de/jeisfeld/randomimage/util/DialogUtil.java)

### Image-list lifecycle

1. `ImageRegistry` resolves a list name to its backing file and opens a `StandardImageList`. The current list name is stored in shared preferences.
2. `ImageList` parses the definition. `StandardImageList` runs parsing and folder expansion on the `AsyncLoader` worker thread and computes the resolved paths and selection weights. Requests that arrive during an active load are coalesced into a follow-up pass.
3. Display and widget callers use the provider's readiness API before consuming a freshly loaded list. UI callers can use `executeWhenReady` to defer work. `waitUntilReady` can block and is intended for worker threads.
4. The viewer wraps the provider in `CachedRandomFileProvider` to navigate through history or an ordered or shuffled cycle. The parcel format keeps at most 100 cached paths around the current position when saving a large history.

### Persistence and Android access

Active list definitions reside in the app's external files directory. They are text files typically named `imageList <name>.txt`. The parser recognizes comments beginning with `#`, a `listName` property, absolute file paths, and indexed folder and nested-list entries. The following example defines a list with a weighted folder, a nested list, and a standalone file.

```text
# Properties
listName=Holiday
# Folder names
folder[0]=/storage/emulated/0/Pictures/Holiday/*
folder.weight[0]=0.5
# Nested List names
nestedList[0]=Favorites
# File names
/storage/emulated/0/Pictures/cover.jpg
```

A folder path ending in `/*` includes subfolders. Each indexed property belongs to the entry with the same type and index. The app can read legacy unprefixed folder paths and derives the list name from the filename if the property is missing. Backups preserve the list definitions and their image references. For backup destinations chosen through the Storage Access Framework, the app retains the directory URI permission and uses `DocumentFile`. A legacy backup path uses a shared `RandomImage` directory. [List parser](../RandomImageIdea/randomImageLib/src/main/java/de/jeisfeld/randomimage/util/ImageList.java) · [Registry and backups](../RandomImageIdea/randomImageLib/src/main/java/de/jeisfeld/randomimage/util/ImageRegistry.java)

Shared preferences also store display settings and per-widget and per-notification configuration. Widget and notification settings select a list and can use the global viewer defaults or override settings such as scaling and swipe behavior. Check the manifest and the runtime permission and scheduling code when changing media access, notification permissions, or exact alarm access.

## Test

Run the shared local test suite from `RandomImageIdea/`.

```sh
gradle :randomImageLib:testDebugUnitTest
```

The test sources are under `randomImageLib/src/test/java/`. JUnit covers asynchronous loading and list-entry keys. Robolectric runs Android activities, preferences, gestures, widgets, and storage integration locally. The suite uses Android API 34 for the current Android flows and API 28 for filesystem discovery and legacy backups. Gradle downloads both Robolectric runtimes from Maven Central and caches them for subsequent runs. HTML results are under `randomImageLib/build/reports/tests/testDebugUnitTest/`.

| Automated coverage | Expected behavior |
| --- | --- |
| Navigation | Sorted and shuffled cycles wrap. Repetition avoidance tries another image, back and forward reuse history, and removing the final entry in a cycle selects another remaining entry. |
| Saved state | A large cycle restores the selected image from a bounded parcel, including selections at the start, middle, and end of the original cycle. |
| Loading | Multiple requests during a blocked load trigger one follow-up load. Readiness is reported after that pass finishes. |
| List-entry format | Folder and nested-list keys associate their weight with the matching index. Updating a weight preserves element identity. |
| List configuration | Reopen the editor after adding a recursive folder and a weighted nested list and removing an image. The editor shows the saved entries and the resolved list includes descendant images without duplicates. |
| Widget configuration | The Mini Widget, Random Image Frame, and Random Image Deck configuration activities accept the widget ID, assign the list, and save type-specific settings such as the label, refresh interval, or collection mode. |
| Notification configuration | The editor creates a notification for the chosen list, persists the interval and daily time window, and enables viewer overrides when global defaults are switched off. |
| Backup and restore | Restore a saved list definition over a later edit through both the legacy filesystem path and a test Storage Access Framework document provider. The referenced image files remain in place. |
| Full-screen viewer | Spreading two touch points enlarges the image. A tap advances the sorted cycle when enabled. The fitted image leaves space for the configured background color. A long press opens the current image's details menu, which links to the list editor. |
| Widget behavior | The Mini Widget opens the configured list. The frame and deck left buttons open their settings, and their right buttons request a refresh. The frame changes to an image from its list. The deck switches between stack and list and exposes collection items from its configured list. |

Run Android Lint separately with `gradle lintDebug`. The baseline has three existing findings in `randomImageLib`, one missing full-screen notification permission and two potentially negative cursor indices. The lint report is under `randomImageLib/build/reports/`.

### Device smoke tests

Use a test device or emulator with several local images in at least two folders, including a subfolder. Let Android index the files before starting. Use a fresh install for each edition's first-run checks. These steps exercise the device permission UI, document picker, launcher widget host, and notification delivery.

1. Open a freshly installed app, accept the prompt to continue, and deny image access in Android's permission dialog. Verify that the gallery viewer requires image access. Reopen the app and grant full image access.
2. After discovery finishes, open the initial list in setup. Confirm that it includes the primary storage root recursively and resolves images from both folders and the subfolder. Repeat with an SD card if one is available. Verify the edition name in the viewer and setup launcher.
3. On a guidance hint, choose **Do not show again**, then reopen the same screen and confirm that this hint stays dismissed. In settings, exercise **Do not display info messages** and **Display all info messages** and verify that the relevant hints are suppressed and then reappear.
4. Create a separate list with a single folder, then add a parent folder recursively and a nested list. Reopen the editor and verify that the entries are retained, the recursive entry includes descendant images, and the nested list still has its configured weight.
5. Select sorted cyclical navigation and swipe forward and backward across the wrap point. Fit a landscape photo on a portrait screen and verify the configured color in the surrounding area. Pinch to zoom and long-press to open image details. Rotate the device and verify that the same image is still shown.
6. Share a photo from another app to RandomImage and add it to the list. Back up the list to a chosen folder and restore it from that folder. Confirm that the restored list resolves the referenced images.
7. Place all three widget types on the home screen and assign the list. Tap the Mini Widget to launch the viewer. On both the Frame and Deck, tap the left edge to open that widget's settings, then tap the right edge to refresh. Open the frame's photo and a photo from the deck. Verify that the deck can switch to its scrollable list mode.
8. Schedule a notification using the list, grant the permissions requested on that Android version, and confirm that opening a delivered notification uses the configured list.

The user guide describes the setup and settings screens, including folder selection, gestures, widgets, and notifications. [RandomImage user guide](https://it-art.de/randomimage/)
