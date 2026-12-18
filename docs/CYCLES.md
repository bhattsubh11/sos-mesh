# Cycles log

Work is split into 7 daily milestones; each day is split into small cycles. After every cycle the app must compile
and run, then the user confirms before the next one. Update this file with the `update-docs` skill.

## Day 1: Skeleton: DONE 2026-12-15 (commit 6fde52c)
- **Built:** hand-written Gradle project, `MainActivity`, Material 3 theme, big red SOS circle that only toggles a text. `.gitignore`, README, Apache-2.0 LICENSE, SECURITY.md.
- **Concepts learned:** Gradle + version catalog; Activity and Manifest; Compose state (`remember { mutableStateOf() }`, UI = function of state).
- **How to verify:** run on emulator/phone, tap the circle, the text under it changes.
- **Gotchas / errors hit:**
  - Newest androidx libs need AGP 9.1+/compileSdk 37; pinned an older stable set that works with Android Studio 2025.2.2.
  - Two emulators started at once; the stuck one (`offline`) blocked "Waiting for all target devices to come online". Close the stuck one.
  - Android Studio's Run config can go stale after a Gradle sync ("SOS-mesh" entry, greyed Run). Fix: Edit Configurations -> + Android App -> module `sos-mesh.app`; or install with `gradlew installDebug`.

## Day 2: Trusted contacts (MVVM): BUILT 2026-12-16 (commit 0be0a1a)
Tests pass (20) and the app installs on the phone. The full on-phone checklist has not been reported back yet.

### Storage, ViewModel, screen (3 cycles)
- **Built:** `Contact`, `ContactsJson`, `ContactsRepository`, `ContactValidator`, `ContactsViewModel` + `ContactsUiState`, `ContactsScreen`, navigation to and from the home screen.
- **Concepts learned:** `suspend` and `Flow`; `StateFlow` (state goes down, actions go up); state hoisting; `LazyColumn`; `rememberSaveable` and `BackHandler`.

### Import from phone contacts (3 cycles)
- **Built:** `PhoneContactReader`, `PickPhoneNumberContract`, import button. Manual add form removed afterwards, so a picked contact saves directly.
- **Concepts learned:** Activity Result API; `ContentResolver`, `Uri`, `Cursor`; a picker gives a temporary grant, so no permission is needed.

### UI design applied (home + contacts)
- **Built:** theme colours and shapes, bundled Overpass / Source Sans 3 fonts, vector icons, restyled screens from `UI design/`.
- **Concepts learned:** Material theme slots; variable fonts; edge-to-edge and safe-area padding.

### How to verify
`gradlew testDebugUnitTest` (20 pass). On the phone: import a contact; import it again (error); press Back in the picker (no change); remove all (warning + empty state); force-close and reopen (contacts stay).

### Gotchas / errors hit
- File-based DataStore fails in Windows unit tests (file lock, misleading "multiple instances" message): use `FakeDataStore`.
- Test library download failed once (network); version also had to match the app's coroutines 1.9.0.
- Wi-Fi pairing failed; the Windows network profile was Public (likely cause). USB debugging worked.
- `installDebug` says "No connected devices" when the phone drops off adb.

## Day 3: Location (MVVM, 3 cycles): BUILT 2026-12-16 (commit e3b3c99)
31 tests pass and the app installs. The on-phone location checks have not been reported back yet.
- **Built:** `MapsLink`, `LocationProvider` / `FusedLocationProvider`, `LocationViewModel`, `PermissionScreen`, location chip on home, temporary "Show my location in Maps". Home matched to the design.
- **Concepts learned:** runtime permissions and the "denied" path; sealed types for every state; interfaces so tests can fake the GPS; `LifecycleResumeEffect`.
- **How to verify:** allow location (chip turns "GPS ready", Maps shows the right spot); turn phone location off; revoke permission and use "Continue without location".
- **Gotchas / errors hit:** Studio showed "unsupported binary format" and false red errors because the project used a newer Kotlin than Studio's bundled 2.1.21; set Kotlin to 2.1.21.

## Day 4: Countdown, cancel, send SMS (MVVM, 3 cycles + hardening): DONE 2026-12-18 (commit e7b708d)
49 tests pass, lint passes, and the user confirmed the whole checklist on the real phone (Motorola Edge 60 Pro, Android 17). Plan: `DAY4_PLAN.md`.

### Cycle 1: Model
- **Built:** `SosMessage` (the 3 message texts, all 160 characters or fewer), `SmsSender` interface, `AndroidSmsSender` (wraps `SmsManager`), SMS permissions in the manifest and `Permissions`.
- **Concepts learned:** hide a system API behind an interface so tests can fake it; long texts must be split with `divideMessage`; the phone reports "sent to the network" through a `PendingIntent` broadcast, which is not the same as "delivered".

### Cycle 2: ViewModel
- **Built:** `SosViewModel` with the `SosState` state machine (Idle, Countdown, Locating, NoLocation, Sending, Done, Blocked). 5 s countdown while GPS is found in the background; no fix gives a 10 s screen, then an automatic send without location; no contacts or no SMS permission means no countdown.
- **Concepts learned:** a coroutine `Job` that can be cancelled is the countdown, and Cancel just cancels the Job; `async` + `awaitAll` send to all contacts at the same time; `StandardTestDispatcher` with `advanceTimeBy` lets a test "wait" 5 seconds instantly.

### Cycle 3: View
- **Built:** `CountdownScreen`, `NoLocationScreen`, `SosResultScreen` (Sending, "SOS sent" / "SOS was not sent", Blocked), shared `SosLayout`; `PermissionScreen` now asks for location and SMS; `MainActivity` switches screens by `SosState`. Back during the countdown cancels, and the screen stays on during an SOS.
- **Concepts learned:** `BackHandler`; `DisposableEffect` to switch `keepScreenOn` on and off; `RequestMultiplePermissions`.

### Hardening (after the first phone test failed)
- **Built:** `AndroidSmsSender` now waits (30 s limit) for Android's sent result for every message part, so "sent" is only shown when the phone said so. Contacts that failed get a "Message <name>" button that opens the Messages app with the SOS text ready.
- **Concepts learned:** `BroadcastReceiver` plus `Channel` to wait for results; `withTimeoutOrNull`; an error you catch and ignore hides the real cause, so always log it.

### How to verify
`gradlew testDebugUnitTest` (49 pass). On the phone, use only your own second number as the contact:
1. SOS, then Cancel at 3: nothing arrives.
2. SOS and wait: the text arrives, the link opens the right place, the app says "SOS sent".
3. Phone location off: "Location not available", then an automatic send after 10 s.
4. No contacts: no countdown, "No trusted contacts".
5. SMS permission removed: "Nothing can be sent until you allow SMS messages", no crash.

### Gotchas / errors hit
- **Motorola needs `READ_PHONE_STATE` to send any SMS.** On the real phone the log showed `SecurityException: getSmsMmsDisabled` (Motorola's own check). The emulator has no such check, so it worked there. Fix: declare and request `READ_PHONE_STATE`. It stays optional in the app: only `SEND_SMS` gates the SOS (`Permissions.canTrySms`).
- **Our first `catch` hid that error**, so the screen said "Sending started" while nothing was sent. Fix: log under tag `SosSms`, and report "not sent" when the result is not OK.
- **Android can refuse silently** (no exception, only result code 1; airplane mode gives code 2). Found with `adb shell appops set --uid <package> SEND_SMS ignore` on the emulator.
- **One `smsto:a;b` intent with two numbers** opened a chat with only the second number in Google Messages. Fix: one button per contact, never join numbers.
- **Phone not listed by adb:** USB was in charging-only mode. Pull down the notification, choose File transfer, and accept "Allow USB debugging".
- Emulator: a snapshot boot hung "offline", so cold boot with `-no-snapshot`; wrap adb calls in `timeout`.
- **Still untested:** dual-SIM "ask every time", and Android's "Restricted setting" for APKs installed outside the Play Store (the screen explains how to allow it).
- Real texts cost money. Test with your own second number only.

## Day 5: Automatic retry (MVVM, 3 cycles): DONE 2026-12-19 (commit b35c17d)
78 tests pass (29 new), lint passes, and the user confirmed it works on the real phone (Motorola Edge 60 Pro, Android 17). When some texts fail, the app retries only those contacts every 30 s, up to 5 attempts in total (the first send counts), until they are sent, the attempts run out, or the user presses Stop.

### Cycle 1: Model
- **Built:** `SmsRetryPolicy` (30 s delay, 5 attempts, `shouldRetry`, `retriesLeft`, `stillUnsent`) and `SmsRetryPolicyTest` (12 tests). No Android or coroutine code in it.
- **Concepts learned:** keep the RULES (a plain class a test can call) apart from the WAITING (coroutines); constructor parameters with defaults let tests build a different policy; `require(...)` rejects settings that could never work.

### Cycle 2: ViewModel
- **Built:** `SosState.Retrying(secondsLeft, attempt, maxAttempts, total, unsent)`; `send()` now loops: first send, then wait 30 s and resend only to the unsent contacts with the same text; `stopRetrying()` ends in the result screen; 17 new `SosViewModelTest` tests with fake time.
- **Concepts learned:** a new case in a `sealed interface` makes every `when` that uses it stop compiling until it is handled (the compiler finds every place for you); one coroutine `Job` can hold the whole flow (send, wait, resend), so one `cancel()` stops it all; a mutation check (break the code on purpose, see tests fail) proves tests can fail.

### Cycle 3: View
- **Built:** `SosRetryingScreen` ("Retrying in N s...", who is still waiting, attempt number, "keep this screen open", grey "Stop retrying" button) and `QuietBigButton`; `MainActivity` draws it and Back stops retrying. After the last attempt the existing "SOS was not sent" screen with the "Message <name>" buttons appears.
- **Concepts learned:** the screen only DRAWS state (no timers in the View); `secondsLeft = 0` is a state value, not a separate screen, so Stop stays available while a try is running; checking a real screen on the emulator catches what unit tests cannot.

### How to verify
`gradlew testDebugUnitTest assembleDebug lintDebug` (78 tests pass). On the phone, use only your own second number as the contact:
1. Airplane mode on, press SOS: "Retrying in N s..." appears. Stop retrying: "SOS was not sent" with the Message button.
2. Again, but turn airplane mode off during a wait: "SOS sent" after the next try, and exactly one text arrives.
3. Again, press Back while retrying: same result screen as Stop.
4. Optional: leave airplane mode on and let all 5 attempts run out (about 2.5 minutes, up to about 4.5 if Android is slow to answer).

On the emulator (no real texts): `adb -s emulator-5554 shell appops set --uid com.sosmesh.app SEND_SMS ignore` makes every send fail with code 1. Fake contacts can be put in by writing the DataStore file `files/datastore/contacts.preferences_pb` with `run-as` (a protobuf holding the key `contacts_json`), instead of driving the contact picker.

### Gotchas / errors hit
- **Adding a state broke `MainActivity` at compile time.** Kotlin requires a `when` on a sealed type to handle every case. Cycle 2 needed a temporary placeholder screen (and Back wired to stop) so the app stayed usable; Cycle 3 replaced it.
- **An existing test had to change.** `oneFailedMessageDoesNotStopTheOthers` expected "Done" right after a failure; now a failure means `Retrying`, and the "ends in Done" case is covered by the attempts-run-out test.
- **An extra parameter on `BigButton` would have broken callers** that pass the click as the 2nd argument. Fix: a separate `QuietBigButton` and the old function untouched.
- **New tests passed on the first run, so a deliberate bug was added to prove they can fail** (retry texted everyone instead of only the unsent): 4 tests failed, then it was reverted.
- **Retrying does not stop the moment the app goes to the background.** An early note said it did; the ViewModel keeps running until Android freezes or kills the app. It is only guaranteed while the app is in front (no foreground service, out of scope).
- **With a phone AND an emulator attached, adb says "more than one device/emulator".** Always pass `-s <serial>`; this also keeps test taps off the real phone. In Git Bash, quote a Windows path that contains a space, or the shell splits it and runs the wrong thing.
- **A UI text dump (`uiautomator dump`) can come back empty while a screen animates**; a screenshot works instead.
- **Still untested:** dual-SIM "ask every time"; the "Trying again now..." spinner was not seen on screen (the emulator refuses instantly, so it flashes by; the ViewModel tests cover that state); very large font sizes.
- Real texts cost money. Test with your own second number only.

## Days 6-7: PLANNED
6 `SosPacket` + tests + polish | 7 (stretch) Nearby Connections. Later ideas: `FUTURE_DESIGN.md`.
