# Architecture (MVVM)

Last updated: 2026-12-16 (Day 3 built: location; commit e3b3c99). Later ideas: `FUTURE_DESIGN.md`.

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
| `MainActivity.kt` | View host | Single Activity; edge-to-edge, creates the ViewModel, switches between the two screens | built |
| `ui/SosScreen.kt` | View | Home: red SOS button (demo only), contact chip, no-contacts warning | built |
| `ui/ContactsScreen.kt` | View | Import button, error banner, contact cards, empty state | built |
| `ui/PickPhoneNumberContract.kt` | View (system glue) | Opens Android's picker on phone numbers, returns the chosen Uri | built |
| `ui/ContactsViewModel.kt` | ViewModel | Saves a picked contact (validate, no duplicates), remove, dismiss error | built |
| `ui/ContactsUiState.kt` | ViewModel | What the screens draw: contacts, isLoaded, importError | built |
| `ui/theme/Color.kt`, `Type.kt`, `Theme.kt` | View | Design colours, bundled fonts, shapes | built |
| `data/Contact.kt` | Model | Data class: name, phone, unique id | built |
| `data/ContactsJson.kt` | Model | List<Contact> <-> JSON string; corrupted data gives empty list | built |
| `data/ContactsRepository.kt` | Repository | DataStore storage: `contacts` Flow, `add`, `remove`, `getAll` | built |
| `data/PhoneContactReader.kt` | System wrapper | Reads name + number of the one picked contact | built |
| `util/ContactValidator.kt` | Util | Phone/name rules and number clean-up | built |
| `ui/LocationViewModel.kt` | ViewModel | Location status: permission needed, off, searching, ready, unavailable | built |
| `ui/PermissionScreen.kt` | View | First-launch location permission, denied path | built |
| `location/LocationProvider.kt` | Model / interface | `LocationFix`, what a provider must do, 5-minute age rule | built |
| `location/FusedLocationProvider.kt` | System wrapper | Google fused location, 10 s limit, recent last-known fallback | built |
| `util/MapsLink.kt` | Util | Builds the Google Maps link (always dot decimals) | built |
| `util/Permissions.kt` | Util | Location permission list and check | built |
| `ui/SosViewModel.kt` | ViewModel | Countdown, cancel, send state machine | planned (Day 4) |
| `sms/SmsSender.kt`, `sms/SmsRetryPolicy.kt` | System wrapper / logic | SmsManager + 30 s retry | planned (Day 4-5) |
| `packet/SosPacket.kt` | Model | 22-byte binary packet, future sealed payload slot | planned (Day 6) |
| `nearby/NearbySos.kt` | System wrapper | Nearby Connections (stretch) | planned (Day 7) |

Tests (`app/src/test/...`, 31 total): `ContactValidatorTest` (6), `ContactsRepositoryTest` (6), `ContactsViewModelTest` (8), `LocationViewModelTest` (6), `MapsLinkTest` (5), shared `FakeDataStore`.

## Key decisions (with why)
- **Package `com.sosmesh.app`, minSdk 26, compile/target SDK 36.**
- **AGP 8.13.2 + Gradle 8.13 + Kotlin 2.1.21 (must match the Kotlin bundled in Android Studio, else the editor shows false errors); Compose BOM 2026.02.01, activity 1.12.4, lifecycle 2.10.0, core-ktx 1.17.0, DataStore 1.2.1.** Newer androidx releases (Compose 1.13, core 1.19) need AGP 9.1+, which needs a newer Android Studio than the installed 2025.2.2.
- **Repository takes a `DataStore` in its constructor.** Lets tests pass a fake; real app uses `Context.contactsDataStore`.
- **Contacts stored as one JSON string** (org.json) in Preferences DataStore: simple, no database, no extra plugin.
- **Fake DataStore in unit tests**: real file DataStore fails its temp-file rename on Windows (looks like "multiple instances" but is a file-lock quirk). Real persistence is verified on a device.
- **Fixed light colour scheme**, no dynamic colour: predictable high contrast in an emergency.
- **Builds use Android Studio's bundled JDK** (`JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`), not the JDK 25 on PATH.
- **Contacts come only from the system picker** (manual typing removed at the user's request): no typos, no `READ_CONTACTS` permission. Cost: no renaming in the app, and a number must be in the phone's contacts first.
- **Simple enum navigation** in `MainActivity`, no navigation library: easy to follow for two screens.
- **Never show a status we have not checked**: "GPS ready" appears only with a fresh fix.
- **SMS stays behind one `SmsSender` class**: Google Play restricts SEND_SMS, so it may need swapping for a Play release.

## Out of scope (do not block later)
Background/foreground service, Firebase/server, multi-hop mesh, carrier mode, encryption/signing, iPhone, silent triggers, "who's nearest".

## UI design reference
Stitch screens live in `UI design/`. Open the matching HTML before building a screen; rebuild it in Compose.
- Done: theme (`ui/theme/`), home (ready / not ready), trusted contacts (list / empty / error).
- Done on Day 3: permissions setup (location only). Later: location not available (Day 4); countdown, sending, sent (Days 4-5); nearby alert (Day 7).
- Fonts Overpass and Source Sans 3 are bundled in `res/font` (SIL OFL, licences in `assets/licenses`).
