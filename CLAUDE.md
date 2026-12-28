# CLAUDE.md: Lost & Found App (A4)

Rules for the coding agent in this repo. Read SPEC.md first; it is the source of truth for behaviour.

## Stack
- Kotlin, Jetpack Compose, Material 3. Icons from `material-icons-core` only (anything else as a drawable).
- **One Activity** (`MainActivity`) with a Navigation Compose `NavHost`. No other Activities, no Fragments,
  no XML layouts. Type-safe `@Serializable` routes in `ui/navigation/Routes.kt`; a route holds only the
  item's key (`Long`), never the item.
- ViewModels from `lifecycle-viewmodel-compose`; state collected with `collectAsStateWithLifecycle()`;
  paged lists with `collectAsLazyPagingItems()`.
- Room 2.6.1 (KSP) for the local database, Paging 3.3.5, Coil 3.0.4, Firebase BoM 33.7.0 (Auth, Firestore,
  Storage), `kotlinx-coroutines-play-services` for `await()`.
- Package `com.example.lostfound`. minSdk 26, compileSdk/targetSdk 35, Java 17.
- Every version lives in `gradle/libs.versions.toml`. Don't add libraries outside it without asking.

## Firebase is optional (keep it that way)
- Never commit `app/google-services.json`, API keys, keystores or `local.properties`. `.gitignore` covers them.
- The google-services plugin is applied only when `app/google-services.json` exists;
  `BuildConfig.FIREBASE_CONFIGURED` says which.
- Firebase classes are used only in `data/firebase/` and in `AppContainer`. Everything else talks to the
  interfaces `AuthRepository`, `ItemRemoteSource`, `PictureRemoteStore`.
- Without Firebase the app must still build, start and work fully with the in-memory stand-ins in
  `data/offline/`, and show the offline notice. Check this on every change: CI builds without Firebase.

## Structure
- `data/`: models (`LostItem`, `ItemFields`, `User`), validation, the repository interfaces and
  `OfflineFirstItemRepository`. `data/local/`: Room (`AppDatabase`, `ItemEntity`, `ItemDao`, mappers) and
  `FilePictureStore`. `data/firebase/`: Firebase implementations. `data/offline/`: in-memory stand-ins.
- `LostFoundApplication` holds `AppContainer`, which builds the database, the stores and the repositories,
  with Firebase or with the stand-ins.
- `ui/navigation/`: routes and `LostFoundNavHost`. `ui/<screen>/`: `login`, `signup`, `list`, `details`,
  `newitem`, `edit`, each with `XxxViewModel`, `XxxUiState`/`XxxEvent`, `XxxRoute` and `XxxScreen`.
- `ui/form/`: the shared item form; `ui/common/`: shared composables (top bar, `ItemPicture`, the one field
  design, dialogs, notices, date/time text).

## Data rules
- The UI reads only from Room (through the repository). Every write goes to Room first; Firestore and
  Storage are updated by the repository's background sync, never by a ViewModel.
- Database, file and network work runs off the main thread: Room `suspend`/`Flow` DAO calls,
  `withContext(Dispatchers.IO)` for files and sync, `await()` for Firebase tasks. Never block with `runBlocking`
  in app code.
- Sync errors are state (`ItemRepository.syncStatus`), shown by the list; never a crash, never a toast.
- Every query filters by the signed-in user's uid; an item found by key is checked against it too.
- A sync pulls before it pushes. `updatedAt` (phone time) says which change is newer; `syncedAt` (server time)
  says what was not pulled yet. Never use one for the other.
- A schema change needs a new database version, a migration and an updated `app/schemas` JSON.

## ViewModel rules (lecture 7, "code as taught")
- Private `MutableStateFlow`; expose one read-only `uiState: StateFlow<XxxUiState>` and one
  `fun onEvent(event: XxxEvent)`. Events are a `sealed interface`. The list also exposes
  `pagedItems: Flow<PagingData<LostItem>>`, `cachedIn(viewModelScope)`.
- Sealed states where cases exclude each other (`Loading` / `NotFound` / `Content`, `AuthStatus`, `FormStep`).
- Get the route with `savedStateHandle.toRoute<ItemDetails>()`. Keep form input in `SavedStateHandle`
  (never a password).
- Messages (field errors, auth errors, sync errors, the "saved" dialog, the delete confirmation) are part
  of the state. No `SharedFlow`/`Channel` one-off events.
- Ask with an event, leave because of the state: the screen sends `Save`, `Submit` or `SignOut`; it
  navigates only when the state says so (`FormStep.Done`, `Deleted`, `AuthStatus.SignedIn`, `SignedOut`).
- Constructor injection from a companion `Factory = viewModelFactory { initializer { ... } }` that reads the
  container from `APPLICATION_KEY`. No `Context` in a ViewModel. Navigation stays in the Route/NavHost.

## UI rules
- Colours and type from `MaterialTheme` only; raw colours only in `ui/theme/Color.kt`.
- Every string in `res/values/strings.xml` and `res/values-iw/strings.xml` (`iw` is the
  code Android looks Hebrew up by; not `values-he`).
- All form fields use `LabeledField` (OutlinedTextField + label + leading icon); date and time use
  `PickerField`. Touch targets at least 48 dp. `start`/`end` only.
- Pictures only through `ItemPicture` (Coil `AsyncImage` with placeholder and error images).
- The photo picker launcher lives in the Route (the stateless Screen gets `onPickPicture`), so screens
  render in previews and Paparazzi.
- Lazy lists keyed by the item's key.

## Tests
- `app/src/test`: ViewModel tests with fakes (`FakeItemRepository`, `InMemoryAuthRepository`) and
  `kotlinx-coroutines-test`; `OfflineFirstItemRepository` sync tests with a fake DAO and the in-memory
  remote stores; validation tests; Paparazzi tests of every stateless screen (light and dark).
- `app/src/androidTest`: flows on the real `LostFoundNavHost` with a test `AppContainer` (in-memory auth and
  remote, a separate Room file), the photo picker stubbed with Espresso-Intents, Room DAO tests, paging and
  restart tests. `FirebaseEmulatorTest` runs the Firebase classes against the Firebase Local Emulator Suite
  (project `demo-lostfound`); it is skipped unless `firebaseEmulator=true` is passed (see README.md).

## Commands
```
./gradlew assembleDebug                 # build the APK (with or without app/google-services.json)
./gradlew testDebugUnitTest             # unit tests and Paparazzi checks
./gradlew :app:recordPaparazziDebug     # write screenshots to app/src/test/snapshots/images
./gradlew connectedDebugAndroidTest     # UI tests on a running emulator or phone
```

## Don't
- Don't commit secrets, `google-services.json`, `local.properties`, keystores or build output.
- Don't put a real person's email address anywhere; tests use made-up addresses like `test@example.com`.
- Don't change SPEC.md acceptance criteria to make code pass.

## Before you say done
`assembleDebug`, `testDebugUnitTest` and `connectedDebugAndroidTest` pass on the same commit, the app works
without Firebase, and you list what still needs a check with a real Firebase project and on a real device.
