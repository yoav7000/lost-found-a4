# REVIEW_LOG

What the agent (Claude Code) got wrong while building A4, how it was noticed and fixed, and the rule that
prevents it next time. Format from the course: Generated / Why wrong / Found by / Fix / Rule.

Only real mistakes are listed. The agent had no Android SDK, emulator, phone or Firebase project of its
own, so it checked its work through GitHub Actions: the build and unit tests (`android.yml`), the Paparazzi
screenshots that CI publishes on the `screenshots` branch, and the UI tests on a CI emulator (`emulator.yml`, since removed so the students run the UI tests on their own computer).
Entries 1 and 2 were caught by rereading the code before the first push; the others by CI.

**Students:** add what you find in your own review and on a device below, in the same format.

## 1 · A field change was lost whenever the picture changed
- **Generated:** in `OfflineFirstItemRepository.update()`,
  `val updated = if (pictureChanged) { existing.copy(...) } else { existing }.withFields(fields).copy(...)`.
- **Why wrong:** Kotlin attaches `.withFields(fields)` to the `else` block only. When the picture changed,
  the new title, id, date and every other field would have been dropped, and the item never marked for sync.
- **Found by:** rereading the repository before the first push.
- **Fix:** before the first push (commit `db6c3f1`): the `if` goes into its own value (`withPicture`), and
  `withFields(...)` is called on that.
- **Rule:** never chain a call after an `if`/`else` expression; name the result first.

## 2 · `@Synchronized` on suspend functions
- **Generated:** the in-memory stand-ins for Firestore and Storage marked their `suspend` functions
  `@Synchronized`.
- **Why wrong:** the lock only covers the code up to the first suspension, so it does not do what it says,
  and Kotlin reports it for suspend functions.
- **Found by:** rereading `data/offline/` before the first push.
- **Fix:** before the first push (commit `db6c3f1`): a private lock object and `synchronized(lock) { }`
  around the map updates, which do not suspend.
- **Rule:** in suspend code use `Mutex` or a short `synchronized` block around non-suspending work only.

## 3 · The repository tests ran the sync where the test scheduler doesn't wait for it
- **Generated:** `OfflineFirstItemRepositoryTest` gave the repository `backgroundScope` as its scope and
  called `advanceUntilIdle()` to let the background sync finish.
- **Why wrong:** `advanceUntilIdle()` runs until no *foreground* work is left; work in `backgroundScope` only
  runs when the test happens to suspend. The pulls never ran, and pushes ran at random points, so 10 of the 14
  repository tests failed (items from "another phone" never arrived, flags were already cleared or not yet).
- **Found by:** the `Android build` run on commit `db6c3f1` (`118 tests completed, 11 failed`).
- **Fix:** commit `a77b553`: each test builds a `CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))`
  for the repository and cancels it in `@After`. The first test also stopped comparing whole items after a
  suspension point, where the sync may already have filled in the picture URL.
- **Rule:** work the test must wait for goes on the test scheduler, not in `backgroundScope`; assert on
  values captured before the next suspension.

## 4 · Static pages without load states: `asSnapshot` hung, and an empty list would say "loading"
- **Generated:** `PagingData.empty()` for a signed-out user, `PagingData.from(list)` in the fake repository
  and in the screenshot helper.
- **Why wrong:** without load states a presenter never learns that loading is over: `asSnapshot()` waited
  until the one-minute test timeout (2 tests), and `LazyPagingItems.loadState.refresh` stays at its initial
  `Loading`, so the list screen would show the spinner instead of "No items yet".
- **Found by:** the same `Android build` run on `db6c3f1` (`UncompletedCoroutinesError: After waiting for 1m`).
- **Fix:** commit `a77b553`: the signed-out pages, the fake repository and the screenshot helper pass
  `sourceLoadStates` with every state `NotLoading(endOfPaginationReached = true)`.
- **Rule:** a hand-made `PagingData` always gets explicit load states.

## 5 · Screenshot tests showed a "broken picture" and a blank details picture
- **Generated:** the Paparazzi tests gave Coil a preview handler (`LocalAsyncImagePreviewHandler`) so items with
  a picture would show the placeholder.
- **Why wrong:** Coil uses the preview handler only in inspection mode, which Paparazzi does not turn on. Coil
  tried to load the made-up files for real: in `01_list_light.png` the umbrella showed the error picture, and
  in `09_details_light.png` the picture area was empty. The result depended on timing.
- **Found by:** looking at the screenshots CI published for commit `a77b553`.
- **Fix:** commit `389fd81`: the screenshot theme wrapper also provides `LocalInspectionMode provides true`.
- **Rule:** check every new screenshot, not only that the tests pass.

## 6 · The sync lost or missed changes when two phones were involved
- **Generated:** the sync pushed the waiting changes first and then pulled the documents with
  `updatedAt > lastPulledAt`, where `updatedAt` is the time on the phone that made the change.
- **Why wrong:** a phone that was offline overwrote a newer edit from another phone with its older one, although
  SPEC.md says the newer one wins. And a change made offline and sent late had an `updatedAt` older than the other
  phone's mark, so that phone never pulled it.
- **Found by:** an agent's review of the finished code, then by two tests that failed on it
  (`theNewerChangeWinsEvenWhenTheOlderOneIsSentLater`, `aChangeSentLateByAnotherPhoneStillArrives`).
- **Fix:** pull first, then push; documents get a `syncedAt` server timestamp, and the pull asks by that.
- **Rule:** the phone's time decides which change is newer, the server's time decides what was not pulled yet.

## 7 · A sync and an edit could overwrite each other
- **Generated:** `merge()` read the row, downloaded the picture, and then wrote the whole row back; an open Edit
  form sent the path of a picture that a sync had already replaced.
- **Why wrong:** an edit made during the download was lost without a message. Saving the open form deleted the new
  picture and pointed the item at a deleted file, so its upload, and every sync after it, failed.
- **Found by:** the same review; tests `anEditMadeWhileAPulledPictureDownloadsIsNotLost` and
  `savingAFormKeepsThePictureThatASyncReplacedMeanwhile` failed on the old code.
- **Fix:** every read-change-write of a row goes through one `Mutex`, the pull checks that the row did not change
  during the download, and a form's picture counts as new only if its file exists.
- **Rule:** after a suspending call, check again what was read before it.

## 8 · One bad item or a slow network stopped the whole sync
- **Generated:** one 30 s timeout around the whole sync, and the first failed upload ended the push.
- **Why wrong:** in a Firebase project without a Storage bucket, one item with a picture kept every other item from
  syncing; a second phone with many pictures hit the timeout and said there was no network.
- **Found by:** the same review; tests `aPictureThatIsRefusedDoesNotStopTheOtherItems` and
  `manySlowPicturesDoNotRunIntoTheTimeout` failed on the old code.
- **Fix:** the timeout is per item, a refused item is skipped and its error shown at the end.
- **Rule:** in a loop over independent items, decide what one failure does to the rest.

## 9 · Item screens stayed open without a signed-in user
- **Generated:** only the list left for Login when nobody was signed in, and items were read by key without checking
  their owner.
- **Why wrong:** in offline mode, when Android restores New item after killing the process, the in-memory account is
  gone and Save would crash with "Nobody is signed in"; Details and Edit would still show the item.
- **Found by:** the same review; `anItemScreenGoesToLoginWhenNobodyIsSignedInAnyMore` (on a CI emulator) and
  `anotherUsersItemCannotBeOpenedOrChangedByItsKey` failed on the old code.
- **Fix:** `LostFoundNavHost` goes to Login when the user is gone, and the repository checks the item's owner.
- **Rule:** who may see an item is decided in the repository, for every way to reach it.

## 10 · The Hebrew strings were in the wrong folder
- **Generated:** the Hebrew strings in `res/values-he`.
- **Why wrong:** Android looks Hebrew up by its old code, `iw`. With the app's language set to Hebrew the layout
  turned right to left but every text stayed in English.
- **Found by:** an AI review that ran our A1 app, which had the same folder, on an emulator in Hebrew. Here
  `HebrewTest` failed with the old folder (got "Log in") on an API 34 emulator in CI.
- **Fix:** the folder is `res/values-iw`, and `HebrewTest` passes.
- **Rule:** open the app once in every language it claims to support.

## 11 · The UI tests could not run on a new emulator
- **Generated:** Espresso 3.6.1 in `gradle/libs.versions.toml`.
- **Why wrong:** it calls an Android method that is gone in API 37 (`InputManager.getInstance`), so tests that tap or
  type fail there before the app is checked. They had passed on API 34.
- **Found by:** an AI review that ran our A2 app's tests on an API 37 emulator; this app had the same version.
- **Fix:** Espresso 3.7.0 (core and intents), with test runner 1.7.0 and ext-junit 1.3.0.
- **Rule:** run the UI tests on the emulator you will demo on, not only on an older one.

## 12 · The README named a JDK that a new Android Studio does not have
- **Generated:** "JDK 17 (the one bundled with Android Studio is fine)".
- **Why wrong:** newer Android Studio versions bundle JDK 25, which Gradle 8.11.1 cannot run on, so the first sync fails.
- **Found by:** the same AI review, opening the A2 project in Android Studio.
- **Fix:** the README says to choose JDK 21 and where.
- **Rule:** follow the README on a clean computer before submitting.

## 13 · An empty strip above the keyboard
- **Generated:** `Modifier.padding(padding)` from the Scaffold, then `imePadding()`, on Login, Sign up, New item and Edit.
- **Why wrong:** both contain the navigation bar's height, so it was added twice while the keyboard was open.
- **Found by:** an AI review saw it on the A2 app (the strip cut off Save), then found the same code here. After the fix
  the four forms were looked at with the keyboard open on an API 37 emulator: no strip.
- **Fix:** `.consumeWindowInsets(padding)` after `.padding(padding)` on the four screens.
- **Rule:** look at every form with the keyboard open.

## 14 · TalkBack text says "Returned" on every row
- **Generated:** the "Returned" caption under the list's checkbox was an ordinary `Text` inside a clickable card.
- **Why wrong:** the card joins its texts into one spoken description, so every item is read out as "Returned".
- **Found by:** an AI review of the A2 app; the same code was here. Not tried with TalkBack.
- **Fix:** `clearAndSetSemantics {}` on the caption; `LostFoundFlowTest` checks the row's text.
- **Rule:** check what the texts in a clickable card say when they are read as one sentence.

## 15 · The time picker was crushed in landscape
- **Generated:** the Material `TimePicker` in an ordinary `AlertDialog`, and a date picker that does not scroll.
- **Why wrong:** in landscape the picker puts the dial next to the time, which needs more width than an ordinary dialog
  gets, so the dial shrank to a thin strip. The date picker is too tall there to reach the last weeks.
- **Found by:** an AI review that rotated the emulator with the A3 app's pickers open; this app had the same code.
- **Fix:** the time dialog uses `usePlatformDefaultWidth = false`, and both pickers scroll. `MainActivityTest` checks
  both in landscape.
- **Rule:** rotate the phone with every dialog open, not only with every screen open.

## 16 · Times ignored the phone's 12 or 24 hour setting
- **Generated:** `ofLocalizedTime(FormatStyle.SHORT)` for every time shown.
- **Why wrong:** it follows the language only, while the picker follows the phone's setting: an English phone set to 24
  hours picks 13:40 and then shows 1:40 PM.
- **Found by:** an AI code review of the A3 app; the same code was here.
- **Fix:** `timeText()` reads the same setting as the picker; `DateTimeTextTest` checks both formats.
- **Rule:** when two parts of a screen show the same value, they get its format from the same place.

## 17 · Leaving a form could be skipped
- **Generated:** leaving after a login, a save or a delete ran only if the screen was in front at that moment (`ifResumed`).
- **Why wrong:** the state says "done" once. If that moment is missed, for example during the screen animation, the user
  stays on a form that can do nothing more.
- **Found by:** an AI code review. Not reproduced on a device.
- **Fix:** `ifResumed` is only for taps; what comes from the state always runs.
- **Rule:** guard against double taps where the tap is, not where the state changes.

_Students: add your own entries here._
