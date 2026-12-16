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

## Day 2: Trusted contacts (MVVM, 3 cycles)
### Cycle 1: Model layer: DONE 2026-12-16 (not yet committed)
- **Built:** `Contact`, `ContactsJson`, `ContactsRepository` (DataStore), `ContactsRepositoryTest` (6 tests pass).
- **Concepts learned:** data class; `suspend` (work that may take time without freezing the screen); `Flow` (stream that re-emits when data changes); constructor injection so tests can swap in a fake.
- **How to verify:** `gradlew testDebugUnitTest` or run the test class in Android Studio: 6 green. Nothing visible on the phone yet (no UI by design).
- **Gotchas / errors hit:** file-based DataStore test failed on Windows ("multiple instances" message is misleading, it is a rename/file-lock issue); replaced with an in-memory `FakeDataStore` in the test.
- Phone connected over Wi-Fi debugging (Motorola Edge 60 Pro); app installed and launches there.

### Cycle 2: ViewModel: PLANNED
- `ContactsViewModel` + `ContactsUiState`, `addContact` / `removeContact`, validation (non-empty name; phone digits, `+`, spaces), unit tests. Concepts: ViewModel, `StateFlow`, why state lives outside the UI.

### Cycle 3: View + navigation: PLANNED
- `ContactsScreen` (LazyColumn, add form), simple state-based navigation SOS <-> Contacts, wired in `MainActivity`. Verify on phone: add a contact, force-close, reopen, it is still there. Concepts: `LazyColumn`, state hoisting, `collectAsState`.

## Days 3-7: PLANNED
3 permissions + GPS + `MapsLink` | 4 countdown/cancel/SMS | 5 sent-status check + 30 s retry | 6 `SosPacket` + tests + polish | 7 (stretch) Nearby Connections. Details in the approved plan.
