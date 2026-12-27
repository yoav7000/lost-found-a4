# AI declaration: A4 Lost & Found App, Firebase, pictures and Room

> **Draft. To be completed by the students before submission.** The "What the AI did" section below was
> written by the AI and states what it did. Everything marked with `_…_` or `____` is for the students to
> write; the declaration and signatures are yours alone.

**Course:** Mobile Application Development (681180), Colman College
**Assignment:** A4, Lost & Found App with Firebase, pictures and Room
**Students (pair):** _name, ID_ · _name, ID_

## Tools used
- Claude Code (Anthropic), model Claude Opus 5.5
- _Android Studio version, emulator or phone you tested on_
- _anything else_

## What the AI did
- Wrote `SPEC.md` (what changes from A3, the auth flow and routes, the Room entities and DAO, the Firestore
  document and Storage paths, the sync rules, paging, pictures, offline mode, acceptance checks) and
  `CLAUDE.md` (conventions, commands, the rule that Firebase stays optional), committed before any code. The
  AI did not open the A4 brief page itself; it worked from a summary of the brief it was given and from the
  A3 app.
- Copied the finished A3 app in as the starting point, in its own commit.
- Wrote all of the A4 changes: Login and Sign up with their ViewModels, validation and progress indicators;
  sign out and the auth-gated navigation; the Room database, DAO and `PagingSource`; the offline-first
  repository that syncs Room with Firestore and Storage in the background; the Firebase implementations and
  the in-memory stand-ins for offline mode; the photo picker, the picture copy into app storage and the Coil
  pictures on the list, details and edit screens; the paged list with its loading indicators; English and
  Hebrew strings; the placeholder and error pictures; `firestore.rules`, `storage.rules` and `firebase.json`.
- Wrote the unit tests, the Paparazzi screenshot tests and the instrumented UI tests, and adapted the two
  GitHub Actions workflows.
- The AI had no Android SDK, emulator, phone or Firebase project in its environment and did not create one.
  It checked the build and all tests only through GitHub Actions (the UI tests on a CI emulator) and the
  layout through the Paparazzi screenshots that CI rendered. The Firebase code was checked with the in-memory
  stand-ins and, in CI, against the Firebase Local Emulator Suite (a demo project that needs no account); it
  was never run against a real Firebase project.
- Wrote `README.md` (including the Firebase setup steps), `REVIEW_LOG.md` (its own mistakes during the build)
  and this draft.

## What we did
_Fill in: what each of you reviewed, changed, tested on the emulator or a phone, and decided._

## What we verified ourselves, and how
_Fill in: e.g. created the Firebase project and followed the README's setup and "check that it works"
steps, picked real photos, used two emulators with the same account, tried airplane mode and "Sync now",
rotated the phone on the forms, tried "Don't keep activities", Hebrew and dark mode, read every file._

## What we changed after review
_See REVIEW_LOG.md; add your own findings._

## Prompts or sessions we can show
_Where the session history is, if asked._

## Declaration
_Your own statement, in the course's wording, that you can explain every line without the agent._

Signed: __________________  Date: __________

Signed: __________________  Date: __________
