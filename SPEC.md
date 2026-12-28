# SPEC: Lost & Found App, Firebase, pictures and Room (A4)

**Course:** Mobile Application Development (681180), Colman College. Assignment 4, the next version of the
A3 app (`lost-found-a3`).

## What it is
The same lost and found board as A3: people report items they lost or found, with the date and time, see
their items in a list, open an item's details, edit or delete it and mark it as returned. A4 adds accounts,
a picture for every item, a local database and an online copy of the data.

## What changes from A3
| A3 | A4 |
|---|---|
| Anyone who opens the app sees the list | **Firebase Authentication with email and password**: Login and Sign up screens. The item screens open only after login. Sign out is in the list's top bar. |
| `InMemoryItemRepository`: data gone when the process ends | **Room** is the local database and the cache. The screens read only from Room. |
| No network | **Firestore** keeps an online copy of each user's items, **Firebase Storage** keeps the pictures. The repository syncs Room with them in the background; Firestore is added on top of Room, not instead of it. |
| One static picture for every item | **Each item can have its own picture**, added or changed on New item and Edit item with the system **photo picker**. The picture is copied into the app's own storage and uploaded to Storage. List, details and edit show it with **Coil** (`AsyncImage`, with placeholder and error images). |
| The whole list at once | The list loads **incrementally with Paging 3** (a `PagingSource` from the Room DAO). A progress indicator shows while the first page loads and while more items load at the end. |
| Instant saves | Every slow operation shows a **progress indicator** (login, sign up, picture import, save, first page, appending pages, background sync). All database, file and network work runs off the main thread. |
| Items in the order they were added | **Newest report first**, so a new item shows at the top without scrolling through every page. |

Everything A2 and A3 required still holds: one Activity; a `NavHost` with type-safe `@Serializable` routes
that carry only the item's key; a ViewModel per screen; "+" in the list's top bar; "Edit" in the details
top bar; an AlertDialog after every save; date and time fields with Material 3 pickers; every input field in
the same design as the date field; list rows with picture, title, id and a returned checkbox; edit with
update and delete; every field editable, the id too.

## Firebase is optional at build time
The repo never contains `google-services.json`, API keys or keystores. As in `recipe-swap`:
- `app/build.gradle.kts` applies the `com.google.gms.google-services` plugin only when
  `app/google-services.json` exists, and sets `BuildConfig.FIREBASE_CONFIGURED`.
- Auth, the remote item store and the picture store are behind interfaces (`AuthRepository`,
  `ItemRemoteSource`, `PictureRemoteStore`) with a Firebase implementation and an in-memory stand-in.
- **Offline mode** (no `google-services.json`): the app builds, starts and works fully with the stand-ins:
  accounts are kept in memory (signing up again after a restart with the same email gives the same user and
  brings back that user's items), items and pictures stay in Room and in app storage. The Login, Sign up and
  list screens show a small notice: "Offline mode: Firebase is not set up".
- With `google-services.json` the same code uses Firebase Auth, Firestore and Storage.

## Accounts and routes
```kotlin
@Serializable data object Login
@Serializable data object SignUp
@Serializable data object ItemList
@Serializable data object NewItem
@Serializable data class ItemDetails(val key: Long)
@Serializable data class EditItem(val key: Long)
```
- The start destination comes from the auth state when the Activity starts: `ItemList` if a user is
  signed in (Firebase keeps the session across restarts), otherwise `Login`.
- Login → "Create an account" → SignUp. SignUp's back arrow or "I already have an account" returns to Login.
- A successful login or sign up goes to `ItemList` and clears the back stack (back from the list exits).
- Sign out (list top bar) signs out and goes to `Login`, clearing the back stack.

```
Login ──"Create an account"──► SignUp
  │ login ok                     │ sign up ok
  └────────────► ItemList ◄──────┘   (back stack cleared)
                  │  "+" ► NewItem ──save, dialog OK──► (pop) ItemList
                  │  row ► ItemDetails(key) ──"Edit"──► EditItem(key) ──save, dialog OK──► (pop) ItemDetails
                  │                                        └──delete, confirm──► (pop up to) ItemList
                  └  sign out ► Login (back stack cleared)
```

### Validation on Login and Sign up
- Email is required and must look like an email (`name@domain.tld`).
- Login: password required. Sign up: password at least 6 characters (Firebase's minimum) and the
  confirmation must match.
- Field errors show under the fields after Submit. Errors from Firebase (wrong email or password, email
  already used, weak password, no network) show as a message under the button, as part of the state.
- While the request runs, the fields and buttons are disabled and the button shows a progress indicator.

## Data layer
```
UI (Route/Screen) ◄── ViewModel ◄── ItemRepository (Flow, PagingData) ◄── Room (ItemDao)   ← single source of truth
                                         │ background sync on Dispatchers.IO
                                         ├──► ItemRemoteSource  (Firestore, or in-memory)
                                         └──► PictureRemoteStore (Storage, or in-memory)
                                    PictureStore: copies picked pictures into app storage (filesDir/pictures)
```

### Room
Database `lost-found.db`, version 1, schema exported to `app/schemas`.

`items` (`ItemEntity`):
| Column | Type | Notes |
|---|---|---|
| itemKey | Long, primary key, auto | The item's identity on this phone. Routes carry it. |
| remoteId | String, unique | A UUID made when the item is created; the Firestore document id. |
| ownerUid | String | The signed-in user's uid. Every query filters by it. |
| visibleId, title, phone, location | String | As in A3. |
| reportDate, reportTime | String | ISO `2026-12-10`, `09:15`. |
| isReturned | Boolean | |
| pictureLocalPath | String? | The copy in app storage. |
| pictureUrl | String? | The Storage download URL, once uploaded. |
| createdAt, updatedAt | Long (ms) | `updatedAt` grows with every change. |
| needsSync | Boolean | A local change not yet in Firestore. |
| pictureNeedsUpload | Boolean | A new picture not yet in Storage. |
| isDeleted | Boolean | Deleted here, waiting to be deleted online; hidden from every screen. |

`sync_marks` (`SyncMarkEntity`): `ownerUid` (key), `lastPulledAt` (the newest `syncedAt` pulled so far).

`ItemDao`: a `PagingSource<Int, ItemEntity>` for the list (owner's items, not deleted, newest first), a
`Flow` of all the owner's items (for id validation), a `Flow` of one item by key, the items waiting for sync,
insert, update, mark synced (only if `updatedAt` has not changed meanwhile), delete, and the sync mark.

### Firestore
`users/{uid}/items/{remoteId}`:
```
id: "LF-1001", title: "Black umbrella", phone: "050-123-4567", location: "Library, 2nd floor",
date: "2026-12-10", time: "09:15", isReturned: false,
pictureUrl: "https://firebasestorage.googleapis.com/..." or "",
createdAt: 1766000000000, updatedAt: 1766000000000, isDeleted: false,
syncedAt: <the server's time of this write>
```
A delete writes `isDeleted: true` (a tombstone) so other phones of the same user learn about it.

### Storage
`users/{uid}/items/{remoteId}.jpg`: the picture as JPEG, scaled so its longest side is at most 1280 px.

### Security rules (committed as `firestore.rules` and `storage.rules`)
Each signed-in user reads and writes only their own items and pictures (`request.auth.uid == uid`).
A user sees only their own reports. Storage also limits uploads to images under 5 MB.

### Sync rules
1. Every change (add, edit, returned, delete) is written to Room first, with `needsSync = true`, so the
   screens update at once, even without a network.
2. After each change, after login and on "Sync now", the repository syncs in an application-wide coroutine
   scope on `Dispatchers.IO`, one sync at a time (a `Mutex`):
   - **Pull** first: Firestore documents with `syncedAt > lastPulledAt`, asked from the server. `syncedAt` is
     the server's time when it stored the document, so a change made offline and sent late is not missed. New
     or changed documents are written into Room and their pictures downloaded into app storage; a tombstone
     deletes the local row. A local change that is still waiting and is newer (`updatedAt`) wins.
   - **Push**: each item still waiting: upload its picture if `pictureNeedsUpload`, write the Firestore
     document, then clear the flags (only if the item has not changed meanwhile). A deleted item writes a
     tombstone, deletes its picture from Storage, and its row is removed. An item that the server refuses does
     not stop the others.
3. While a sync runs the list shows a thin progress bar. A failure (no network, permission denied, no answer
   within 30 s for the query or for one item) keeps the local data and shows a message on the list with Retry
   and Dismiss; the waiting changes are sent on the next sync.

### Pictures
- New item and Edit item show the picture (or the placeholder) with "Add picture" / "Change picture",
  which opens the photo picker (`ActivityResultContracts.PickVisualMedia`, images only, no permission).
- The picked picture is copied at once into app storage (scaled, rotated by its EXIF data, JPEG) by the
  repository, off the main thread, with a progress indicator; the form keeps the local path (in
  `SavedStateHandle`, so it survives process death).
- Coil `AsyncImage` shows the local file, or the Storage URL if there is no local copy, with a placeholder
  while it loads and an error image if it fails. A picture is optional; without one the app's own
  placeholder picture shows.

### Paging
`Pager(PagingConfig(pageSize = 20, enablePlaceholders = false)) { dao.pagingSource(uid) }`, mapped to
`LostItem`, `cachedIn(viewModelScope)`. Room invalidates the `PagingSource` after each change, so the list
updates by itself. The list shows a centred progress indicator while the first page loads, and a progress
row at the end while the next page loads.

## Screens, ViewModels, state and events
Each screen: a stateful `XxxRoute(viewModel, navigation lambdas)` and a stateless `XxxScreen(state, onEvent)`.
Each ViewModel: private mutable state, one read-only `uiState: StateFlow`, one `onEvent`. The list's items
are `PagingData`, a stream rather than a value, so `ItemListViewModel` also exposes
`pagedItems: Flow<PagingData<LostItem>>`.

- **Login** (`LoginViewModel`): `LoginUiState(email, password, emailError, passwordError, status, offlineMode)`,
  `status` is `sealed interface AuthStatus { Idle; Working; Failed(error); SignedIn }`. Events: `EmailChanged`,
  `PasswordChanged`, `Submit`. Leaves when `status` is `SignedIn`. The password is never written to
  `SavedStateHandle`; the email is.
- **Sign up** (`SignUpViewModel`): the same with `confirmPassword`.
- **List** (`ItemListViewModel`): `sealed interface ItemListUiState { Content(email, offlineMode, isSyncing,
  syncError); SignedOut }`. Events: `ReturnedChanged(key, isReturned)`, `Refresh`, `SyncErrorDismissed`,
  `SignOut`. Leaves for Login when the state is `SignedOut`.
- **Details** (`ItemDetailsViewModel`): as in A3 (`Loading`, `NotFound`, `Content`), with the picture.
- **New item** (`NewItemViewModel`) and **Edit item** (`EditItemViewModel`): as in A3, plus the event
  `PicturePicked(uri)`, the form state's `pictureLoading` and `pictureError`, and the step
  `FormStep.Saving` while the save runs: `Editing → Saving → Saved (dialog) → Done (leave)`.

No `Context` in a ViewModel: the picture copy, Room and Firebase are behind the repositories, which the
`AppContainer` builds and the `viewModelFactory` initializers pass in.

## Acceptance
1. With no user signed in the app opens on Login; the item screens are reachable only after login.
2. Sign up with a new email and a 6+ character password opens the (empty) list. A used email, a short
   password, a wrong confirmation or a malformed email show an error and stay on Sign up.
3. Login with a wrong password shows an error; with the right one it opens the list.
4. Sign out returns to Login; back does not return to the list.
5. A progress indicator shows during login, sign up, picture import, saving, the first page, appending
   pages and sync.
6. "+" opens New item with title, id, phone, location, date, time and a picture from the photo picker.
   Saving shows the AlertDialog; OK returns to the list, which shows the item with its picture first.
7. Details shows the picture and every field. Edit changes every field, the id, date, time, returned and the
   picture; saving shows the AlertDialog; details and the list show the new values.
8. Delete asks for confirmation, removes the item and returns to the list.
9. The returned checkbox in the list flips the status at once.
10. Items are stored in Room and are still there after the app restarts.
11. The list loads in pages: with many items, scrolling to the end loads more.
12. With Firebase set up, items appear in Firestore under `users/{uid}/items`, pictures in Storage under
    `users/{uid}/items/`, and a second phone signed in as the same user gets them.
13. Without `google-services.json` the app builds and works fully in offline mode and shows the notice.
14. `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` pass on a clean clone, and the instrumented
    tests (`connectedDebugAndroidTest`) pass on an emulator.

## Out of scope
The camera (optional in the brief), sharing items between users, password reset, removing a picture without
replacing it, real-time listeners (sync runs after changes, at login and on "Sync now").
