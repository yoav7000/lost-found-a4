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

_Students: add your own entries here._
