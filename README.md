# Lost & Found App, Firebase, pictures and Room (A4)

Assignment 4 of Mobile Application Development (681180), Colman College. The next version of the A3 app.

A lost and found board in Jetpack Compose and Material 3. You sign up or log in with your email and a
password, report items you lost or found with the date, the time and a **picture**, see your items in a
list that loads page by page, open an item's details, edit every field (the picture too) or delete it.
The items are kept in a **Room** database on the phone and synced with **Firestore** and **Firebase
Storage** in the background.

See [SPEC.md](SPEC.md) for the behaviour, the data layer and the acceptance checks, [CLAUDE.md](CLAUDE.md)
for the agent's rules and [REVIEW_LOG.md](REVIEW_LOG.md) for what was caught in review.

## Screen recording
▶ **Screen recording:** [1–3 minute demo](ADD-LINK-HERE) <!-- Students: replace ADD-LINK-HERE with the link to your recording (not the video file). -->

## What's new in A4
| Brief | In the app |
|---|---|
| Firebase Authentication, email and password: login, sign up, sign out | `ui/login`, `ui/signup`, sign out in the list's top bar; `data/firebase/FirebaseAuthRepository.kt` behind the `AuthRepository` interface |
| Item screens only after login | `LostFoundNavHost(signedIn)`: the start destination is `ItemList` when a user is signed in, `Login` otherwise; login, sign up and sign out clear the back stack |
| Progress indicator while loading; network work async, off the main thread | Login/Sign up buttons, picture import, Save, first page and appended pages of the list, a thin sync bar. Room `suspend`/`Flow` queries, files on `Dispatchers.IO`, Firebase with `await()`, sync in a background scope on `Dispatchers.IO` |
| A picture per item, added or changed on new and edit with the photo picker | `ActivityResultContracts.PickVisualMedia` (no permission) in `NewItemRoute` and `EditItemRoute`; the picture is copied into app storage (`data/local/FilePictureStore.kt`) |
| Picture stored online (Storage) and locally, shown on list, details and edit | `data/firebase/FirebasePictureRemoteStore.kt` (`users/{uid}/items/{id}.jpg`) + the local file; `ui/common/Common.kt` `ItemPicture` (Coil `AsyncImage`, placeholder and error images) |
| Incremental list loading, asynchronous pictures | Paging 3: `ItemDao.pagingSource()` → `Pager` → `collectAsLazyPagingItems()`; Coil loads every picture asynchronously |
| Room as local database and cache; Firestore on top of it | `data/local/` (`AppDatabase`, `ItemEntity`, `ItemDao`); `data/OfflineFirstItemRepository.kt` writes to Room first and syncs with Firestore (`data/firebase/FirestoreItemRemoteSource.kt`) |

Everything from A2 and A3 still holds: one Activity, a `NavHost` with type-safe routes that carry only the
item's key, a ViewModel per screen, "+" in the list's top bar, "Edit" in the details top bar, an AlertDialog
after every save, date and time pickers, the same design for every field, list rows with picture, title, id
and returned checkbox, edit with update and delete, every field editable (the id too). English and Hebrew,
light and dark.

## Requirements
- Android Studio (current stable). Gradle 8.11.1 needs JDK 17 to 23. Newer Android Studio versions bundle JDK 25, and
  the first sync then fails with "Incompatible Gradle JVM version". Choose JDK 21 (17 works too) in **Settings ›
  Build, Execution, Deployment › Build Tools › Gradle › Gradle JDK** and sync again.
- An emulator or phone on **Android 8.0 (API 26) or newer**. The photo picker needs Android 11+ or Google
  Play services (an emulator image "with Google APIs" or "Google Play" has it).

## Run it without Firebase (offline mode)
The repo has no Firebase configuration, so a fresh clone runs in **offline mode**:
1. Clone the repo and open the folder in Android Studio (**File › Open**).
2. Let Gradle sync, pick an emulator or a phone, and press **Run ▶**.

The Login, Sign up and list screens show "Offline mode: Firebase is not set up". Accounts are kept in memory
(after the app restarts, sign up again with the same email: you get the same user back, and your items, which
Room kept, are still there). Items and pictures are stored in Room and in the app's storage; the sync code runs
against in-memory stand-ins for Firestore and Storage.

From a terminal:
```
./gradlew assembleDebug               # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest           # unit tests and the Paparazzi renders
./gradlew :app:recordPaparazziDebug   # optional: screenshots in app/src/test/snapshots/images
```
On Windows use `gradlew.bat` instead of `./gradlew`.

## Set up Firebase
Do this once, in your own Firebase project. Nothing from it goes into git.

1. **Create a project.** Open the [Firebase console](https://console.firebase.google.com/), **Add project**,
   give it a name (Google Analytics is not needed).
2. **Add the Android app.** In the project, **Add app › Android**. Package name: `com.example.lostfound`
   (exactly). Nickname and SHA-1 are optional. **Register app**.
3. **Download `google-services.json`** and put it in the **`app/`** folder of this repo
   (`app/google-services.json`, next to `app/build.gradle.kts`). It is listed in `.gitignore`; never commit it.
   Skip the "Add Firebase SDK" step: the build already has it.
4. **Email/Password sign-in.** **Build › Authentication › Get started › Sign-in method › Email/Password ›
   Enable** (the first switch only) › **Save**.
5. **Firestore.** **Build › Firestore Database › Create database**, pick a location near you, start in
   **production mode**. Then the **Rules** tab: replace the rules with the contents of
   [`firestore.rules`](firestore.rules) and **Publish**.
6. **Storage.** **Build › Storage › Get started**. New projects need the **Blaze** (pay-as-you-go) plan for
   a Storage bucket; it has a free monthly quota, which a course project stays far below, but Google asks for
   a billing account. Without a bucket, items without a picture still sync, but items with a new picture stay
   on the phone and the list shows "Sync failed". Pick the same location, then the **Rules** tab: replace them with
   [`storage.rules`](storage.rules) and **Publish**.
7. **Rebuild.** In Android Studio, **File › Sync Project with Gradle Files**, then **Run ▶**. The build now
   applies the google-services plugin and `BuildConfig.FIREBASE_CONFIGURED` is true; the offline notice is gone.

**The security rules** let each signed-in user read and write **only their own** items
(`users/{uid}/items/{itemId}` in Firestore) and pictures (`users/{uid}/items/{itemId}.jpg` in Storage, images
under 5 MB). We chose "own items" because every screen of the app edits and deletes items; a board shared by
all users would also need "read for everyone, write for the owner" and an owner check on Edit.

**Check that it works.**
1. Sign up in the app. **Authentication › Users** lists the new email.
2. Add an item with a picture. Within a few seconds **Firestore Database › Data** shows
   `users › <your uid> › items › <id>` with the fields, and **Storage › Files** shows
   `users/<your uid>/items/<id>.jpg`.
3. Edit it: the document's `updatedAt` and fields change. Delete it: the document gets `isDeleted: true`
   and the picture is removed.
4. Install the app on a second emulator, log in with the same email: the item and its picture appear.
5. Turn on airplane mode and add an item: it shows at once; the list says it couldn't reach the server.
   Turn the network on and tap **Sync now** (the circular arrow): the item reaches Firestore.

## How it's built
- **Room first.** The screens read only from Room through `ItemRepository`. Add, edit, returned and delete
  are written to Room at once (`needsSync = true`), so the UI never waits for the network. The repository
  then syncs in the background: it pulls the documents that reached Firestore since the last pull (other
  phones' changes, deletes as `isDeleted` tombstones; `syncedAt` is the server's time) into Room, then uploads
  new pictures and writes the waiting documents. The newer `updatedAt` wins. Sync errors are state: the list shows a message with Retry and Dismiss.
- **Pages.** `Pager(PagingConfig(pageSize = 20)) { dao.pagingSource(uid) }`; Room invalidates the source
  after every change, so the list updates by itself.
- **Pictures.** The photo picker's uri is copied right away into `filesDir/pictures` (scaled to 1280 px,
  rotated by EXIF, JPEG), so the form keeps a path that survives process death. Coil shows the local file,
  or the Storage URL if there is no local copy yet.
- **Screens (as in lecture 7).** Each screen has a stateful `XxxRoute` and a stateless `XxxScreen`; each
  ViewModel has private state, one `uiState: StateFlow` and one `onEvent`. Sealed states where cases exclude
  each other (`AuthStatus`, `FormStep`, `ItemListUiState`, details and edit states). Messages and dialogs are
  state; the screen asks with an event and leaves because of the state. The list also exposes
  `pagedItems: Flow<PagingData<LostItem>>`. ViewModels get their repositories through `viewModelFactory`
  from the `AppContainer`; no `Context` in a ViewModel.

## Tests and CI
128 unit tests (27 of them Paparazzi screenshot tests) and 32 instrumented tests. The unit tests pass in CI.
28 instrumented tests passed on an API 37 emulator in Android Studio, the 4 Firebase emulator tests in CI on API 34.

- **Unit tests** (`app/src/test`): every ViewModel (Login, Sign up, list, details, new item, edit) with fakes
  and `kotlinx-coroutines-test`; `OfflineFirstItemRepository`'s sync rules (Room first, push with picture
  upload, edits, tombstones, pull from another phone with the picture download, the newer change wins, errors and
  timeouts, one user's items only, pages) on a fake DAO with the in-memory stand-ins; validation; routes; the saved form.
- **Paparazzi** (`ScreenshotTest.kt`): every stateless screen in light and dark, including Login, Sign up,
  errors, progress states, the list with pictures (Coil's placeholder stands in for the photos), the first
  page loading, loading more, the sync error and the offline notice.
- **Instrumented UI tests** (`app/src/androidTest`), against a test container (in-memory auth and remote,
  a separate Room file, the photo picker answered by Espresso-Intents with a small PNG):
  `AuthFlowTest` (sign up, bad input, email taken, wrong then right password, sign out, screens behind login),
  `LostFoundFlowTest` (list, "+" with every field, date, time and a picture, the saved dialog, the item with
  its picture in the list and uploaded, details, edit every field and change the picture, delete, the
  returned checkbox, back navigation), `PagingAndRestartTest` (items and pictures survive a restart; 100
  items load in more than one page; a new item is visible at the top), `ItemDaoTest` (Room queries),
  `MainActivityTest` (Login or list at start; Login when the session ends; the pickers in landscape), `HebrewTest` (the Hebrew texts).
- **Firebase emulator tests** (`FirebaseEmulatorTest`): the app's real Firebase classes against the
  [Firebase Local Emulator Suite](https://firebase.google.com/docs/emulator-suite) (Auth, Firestore, Storage)
  with the committed `firestore.rules` and `storage.rules`, for a demo project that needs no account: sign up,
  sign out, wrong and right password; an item with its picture written by one "phone", found in Firestore and
  Storage, pulled with its picture by a second "phone", its picture replaced, then deleted; a change sent late; and another user refused by the rules.
- **GitHub Actions:** `.github/workflows/android.yml` runs `assembleDebug` and `testDebugUnitTest` on every
  push and publishes the Paparazzi screenshots on the `screenshots` branch. CI has no `google-services.json`, so
  the app builds there in offline mode. The UI tests and the Firebase emulator tests run on your own emulator
  (see below); CI has no emulator job any more.

### Run the UI tests yourself
Use an emulator or phone (API 26+, **English**, because the date and time pickers are found by their English
labels). The tests use their own Room file and in-memory accounts, so your data in the app is not touched,
and they run the same with or without `google-services.json`.
- **Android Studio:** open a class in `app/src/androidTest/java/com/example/lostfound/`, pick the device, and
  press the green ▶ next to the class or a test.
- **Terminal:** with one device connected (`adb devices` lists it):
  ```
  ./gradlew connectedDebugAndroidTest
  ```
  The report is under `app/build/reports/androidTests/connected/`.

`FirebaseEmulatorTest` is skipped unless the Firebase emulators run. To run it on your computer (Node.js and
Java 11+ needed, no Firebase login), with an Android **emulator** (it reaches your computer at 10.0.2.2):
```
npm install -g firebase-tools@13
firebase emulators:exec --project demo-lostfound --only auth,firestore,storage \
  "./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.firebaseEmulator=true"
```
Debug builds allow plain HTTP to 10.0.2.2 and localhost only, for the emulators
(`app/src/debug/res/xml/network_security_config.xml`).

## What still needs a person with a phone and a Firebase project
- The Firebase setup above and the "check that it works" steps: CI tests the Firebase code only against the
  Firebase emulators, never against a real project (real API keys, project settings, the Blaze plan for
  Storage and the console's rules editor are untested).
- Picking a real photo in the system photo picker (the UI tests answer the picker themselves).
- The screen recording.

## Submission
Public repo, tag `a4` on the submitted commit, link on the course Moodle. See [AI_DECLARATION.md](AI_DECLARATION.md).
