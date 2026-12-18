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

## Days 4-7: PLANNED
Day 4 has a detailed cycle plan: `DAY4_PLAN.md`.
4 countdown/cancel/SMS | 5 sent-status check + 30 s retry | 6 `SosPacket` + tests + polish | 7 (stretch) Nearby Connections. Details in the approved plan. Later ideas: `FUTURE_DESIGN.md`.
