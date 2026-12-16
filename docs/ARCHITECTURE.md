# Architecture (MVVM)

Last updated: 2026-12-16 (after Day 2, Cycle 1)

## Layers: each layer only talks to the one below it
```
View (Compose screens)  ->  ViewModel (UI state + actions)  ->  Repository (data rules)  ->  DataStore / Android APIs
```
- **View**: draws state, sends user actions up. No business logic.
- **ViewModel**: holds screen state, survives rotation, calls the repository.
- **Repository**: the only code that knows HOW data is stored/fetched. Swappable.
- **System APIs** (DataStore, SmsManager, FusedLocation, Nearby): wrapped by small classes so the UI never touches them directly.

## Files
| Path (under `app/src/main/java/com/sosmesh/app/`) | Layer | Job | Status |
|---|---|---|---|
| `MainActivity.kt` | View host | Single Activity; sets Compose content (currently the Day 1 demo screen) | built |
| `ui/theme/Theme.kt` | View | Material 3 theme, fixed red/light colours | built |
| `data/Contact.kt` | Model | Data class: name, phone, unique id | built |
| `data/ContactsJson.kt` | Model | List<Contact> <-> JSON string; corrupted data gives empty list | built |
| `data/ContactsRepository.kt` | Repository | DataStore storage: `contacts` Flow, `add`, `remove`, `getAll` | built |
| `ui/ContactsViewModel.kt` | ViewModel | Contacts UI state, add/remove, validation | planned (Cycle 2) |
| `ui/ContactsScreen.kt` | View | Add/remove contacts UI | planned (Cycle 3) |
| `ui/SosScreen.kt`, `ui/SosViewModel.kt` | View/ViewModel | SOS button, countdown, cancel, send state machine | planned (Day 4) |
| `location/LocationProvider.kt` | System wrapper | FusedLocationProviderClient | planned (Day 3) |
| `sms/SmsSender.kt`, `sms/SmsRetryPolicy.kt` | System wrapper / logic | SmsManager + 30 s retry | planned (Day 4-5) |
| `util/MapsLink.kt` | Util | Builds the Google Maps link | planned (Day 3) |
| `packet/SosPacket.kt` | Model | 22-byte binary packet, future sealed payload slot | planned (Day 6) |
| `nearby/NearbySos.kt` | System wrapper | Nearby Connections (stretch) | planned (Day 7) |

Tests (`app/src/test/...`): `ContactsRepositoryTest.kt` (6 tests, uses an in-memory fake DataStore).

## Key decisions (with why)
- **Package `com.sosmesh.app`, minSdk 26, compile/target SDK 36.**
- **AGP 8.13.2 + Gradle 8.13 + Kotlin 2.4.21; Compose BOM 2026.02.01, activity 1.12.4, lifecycle 2.10.0, core-ktx 1.17.0, DataStore 1.2.1.** Newer androidx releases (Compose 1.13, core 1.19) need AGP 9.1+, which needs a newer Android Studio than the installed 2025.2.2.
- **Repository takes a `DataStore` in its constructor.** Lets tests pass a fake; real app uses `Context.contactsDataStore`.
- **Contacts stored as one JSON string** (org.json) in Preferences DataStore: simple, no database, no extra plugin.
- **Fake DataStore in unit tests**: real file DataStore fails its temp-file rename on Windows (looks like "multiple instances" but is a file-lock quirk). Real persistence is verified on a device.
- **Fixed light colour scheme**, no dynamic colour: predictable high contrast in an emergency.
- **Builds use Android Studio's bundled JDK** (`JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`), not the JDK 25 on PATH.
- **SMS stays behind one `SmsSender` class**: Google Play restricts SEND_SMS, so it may need swapping for a Play release.

## Out of scope (do not block later)
Background/foreground service, Firebase/server, multi-hop mesh, carrier mode, encryption/signing, iPhone, silent triggers, "who's nearest".

## UI design reference
Stitch screens live in `UI design/`. Open the matching HTML before building a screen; rebuild it in Compose.
- Done: theme (`ui/theme/`), home (ready / not ready), trusted contacts (list / empty / error).
- Later: permissions setup and location not available (Day 3); countdown, sending, sent (Days 4-5); nearby alert (Day 7).
- Fonts Overpass and Source Sans 3 are bundled in `res/font` (SIL OFL, licences in `assets/licenses`).
