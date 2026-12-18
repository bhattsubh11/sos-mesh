# Architecture (MVVM)

Last updated: 2026-12-19 (Day 6 done: the 22-byte `SosPacket`, built and kept but not sent yet; commit 0044e09). Later ideas: `FUTURE_DESIGN.md`.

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
| `MainActivity.kt` | View host | Single Activity; edge-to-edge, creates the ViewModels and permission launchers, picks the screen from the SOS state, Back cancels an SOS before it is sent and stops the retrying afterwards, screen stays on during an SOS | built |
| `ui/SosScreen.kt` | View | Home: red SOS button (starts the SOS), contact chip, no-contacts warning | built |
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
| `ui/PermissionScreen.kt` | View | First-launch location and SMS permission cards, denied path (mentions Android's "Restricted setting") | built |
| `location/LocationProvider.kt` | Model / interface | `LocationFix`, what a provider must do, 5-minute age rule | built |
| `location/FusedLocationProvider.kt` | System wrapper | Google fused location, 10 s limit, recent last-known fallback | built |
| `util/MapsLink.kt` | Util | Builds the Google Maps link (always dot decimals) | built |
| `util/Permissions.kt` | Util | Location and SMS permission lists and checks; `canTrySms` (SEND_SMS only) gates the SOS | built |
| `util/SosMessage.kt` | Util | Builds the SOS text: fresh link, last-known link, or "location not available" | built |
| `ui/SosViewModel.kt` | ViewModel | `SosState` state machine: countdown, cancel, locate, send to all contacts in parallel, then (Day 5) the `Retrying` state: wait 30 s, resend only to the unsent contacts with the same text, `stopRetrying()`. Day 6: also builds the `SosPacket` once per SOS (when there is a fix) and exposes it as `packet`; clock and message-id source are injected | built |
| `ui/SosLayout.kt` | View | Shared SOS screen layout: content on top, big buttons at the bottom | built |
| `ui/CountdownScreen.kt` | View | Red 5-second countdown with a large CANCEL button | built |
| `ui/NoLocationScreen.kt` | View | "Location not available": send without location, try again, cancel, 10 s timer | built |
| `ui/SosResultScreen.kt` | View | Sending, "Retrying in N s..." with a Stop button (who is still waiting, attempt number), "SOS sent" / "SOS was not sent" with a "Message <name>" button per unsent contact, and the blocked screen | built |
| `sms/SmsSender.kt` | Model / interface | `send(phone, message)`: true only if the phone reported the text as sent | built |
| `sms/AndroidSmsSender.kt` | System wrapper | `SmsManager` send, waits up to 30 s for the sent result of every part, logs failures under tag `SosSms` | built |
| `sms/SmsRetryPolicy.kt` | Model / rules | Retry rules only: 30 s between tries, 5 attempts (first send counts), `shouldRetry`, `retriesLeft`, `stillUnsent`. No Android or coroutine code | built |
| `packet/SosPacket.kt` | Model | 22-byte big-endian packet: `encode()`, `decode()` (returns `null` for bad bytes, never throws); the constructor refuses values that cannot be sent; a comment marks where a future payload would go | built |
| `packet/SosPacketFactory.kt` | Model | `fromFix(fix, senderId, nowMillis, messageId)`: pure, so tests get exact packets; ttl is always 1 | built |
| `data/DeviceIdRepository.kt` | Repository | `getOrCreate()`: this phone's random sender id, made once and saved in its own `device` DataStore file | built |
| `nearby/NearbySos.kt` | System wrapper | Nearby Connections (stretch) | planned (Day 7) |

Tests (`app/src/test/...`, 113 total): `ContactValidatorTest` (6), `ContactsRepositoryTest` (6), `ContactsViewModelTest` (8), `DeviceIdRepositoryTest` (5), `LocationViewModelTest` (6), `MapsLinkTest` (5), `SmsRetryPolicyTest` (12), `SosMessageTest` (4), `SosPacketFactoryTest` (7), `SosPacketTest` (15), `SosViewModelTest` (39, with its own `FakeSmsSender` that can fail one contact or everyone, and a `BrokenDataStore`), shared `FakeDataStore` and `FakeLocationProvider`.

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
- **`READ_PHONE_STATE` is requested but optional; only `SEND_SMS` gates the SOS.** Motorola phones throw `SecurityException: getSmsMmsDisabled` unless the app holds it. Other phones do not need it, so a "no" to that popup must not block the SOS.
- **"Sent" means the phone reported it passed the text to the network** (the sent result is `RESULT_OK`), not that it was delivered. Wording is "SOS sent" / "SOS was not sent". The sender waits up to 30 s for every part, because Android can refuse silently (result code 1) or be in airplane mode (code 2) without throwing.
- **All contacts are texted in parallel** (`async` + `awaitAll`), so one slow or failing number cannot hold back the others.
- **Failed contacts get one "Message <name>" button each** (an `smsto:` intent with the SOS text, no permission needed). Numbers are never joined into one intent: Google Messages kept only one of them.
- **SOS flow rules:** 5 s countdown, Back or CANCEL stops it and sends nothing; no GPS fix gives a 10 s screen, then the SOS is sent with "location not available"; no contacts means no countdown; no SMS permission means a clear "nothing can be sent" screen.
- **Screen stays on during an SOS** (`keepScreenOn`), so the countdown and result are not missed.
- **Never swallow an error silently**: the first Day 4 phone failure was hidden by a broad `catch`. Failures are logged under tag `SosSms`.
- **Retry rules live in `SmsRetryPolicy`, the waiting lives in the ViewModel.** The policy is plain Kotlin with no clock, so its rules are tested in milliseconds; the ViewModel tests use fake time. The numbers are constructor parameters, so tests (and later changes) can use other values.
- **5 attempts in total, and the first send counts** (first send + 4 retries, 30 s after an attempt finishes). So the screen's "Attempt 2 of 5" is true. Best case about 2 minutes of waiting; worst case about 4.5 minutes, because Android can take up to 30 s to answer a send that is failing.
- **Only the unsent contacts are retried, with the text built once.** Texting someone who already got the SOS again would scare them and cost money; and one message text means nobody receives two different versions.
- **The retry loop runs inside the one SOS job.** `cancel()` and the "second tap is ignored" guard already work on that job, so retrying needs no new way to stop and cannot start a second SOS.
- **`Retrying` stays on screen while a try waits for Android** (`secondsLeft = 0` means "trying now"), so the Stop button never disappears when it is most needed.
- **Stop and Back end retrying and go to the result screen** (`Done` with the "Message <name>" buttons), not back to home: the person must still see who did not get the SOS, and the buttons stay the backup. `dismiss()` ignores a tap while retrying; `cancel()` still returns to Idle.
- **Retrying is only guaranteed while the app is open and in front.** It runs in `viewModelScope`, so it may keep going for a while in the background, but Android can freeze or kill the app at any moment. A foreground service would fix that and is out of scope.
- **Known limits of retrying:** a text already handed to Android when Stop is pressed cannot be recalled (that contact shows as "not confirmed"); and if Android never answers within 30 s the send counts as failed, so a retry could text that contact a second time.
- **The packet is a fixed 22-byte, big-endian layout** (type 1, messageId 4, ttl 1, latitude 4, longitude 4, timestamp 4, senderId 4; table in `DAY6_PLAN.md`). Why: a nearby-phone link (and later Bluetooth LE or LoRa) carries only a few dozen bytes, and a fixed layout is easy to lock with a test against a hand-written byte array. A longer packet later needs a NEW type number, because an old phone rejects any length but 22.
- **Coordinates travel as whole numbers (degrees x 10,000,000, about 1 cm), the timestamp as unsigned seconds.** A `Double` is 8 bytes and could round differently on another device; 4 bytes of milliseconds would overflow in weeks; unsigned seconds last until 2106.
- **`decode()` never throws, and the constructor refuses what cannot be sent.** Bytes from the air are untrusted, so wrong length, unknown type or an impossible position gives `null`; and a packet with latitude 91 cannot be created, so a wrong location is never encoded.
- **No location, no packet.** The packet always carries a fix; a "location not available" alert stays SMS-only.
- **The packet is a `StateFlow` of its own (`SosViewModel.packet`), not part of `SosState`.** No screen draws it; about 15 tests compare whole states; and `Retrying` replaces `Sending` mid-SOS, which would make the packet vanish while Day 7 still needs it. It is built once per SOS, so retries never create a new `messageId`; a new SOS or a cancel clears it.
- **The packet is a bonus and never blocks the SMS texts.** It is built inside a `try` that returns `null` on any failure (for example a broken id store). `CancellationException` is re-thrown so cancelling the SOS still works.
- **`senderId` is random, made once, never the phone number,** and lives in its own `device` DataStore file (not the contacts file). Why: nothing personal goes on the air. Trade-off: a permanent id lets a listener recognise alerts from the same phone; accepted for the demo.
- **Time and ids are injected** (`clockMillis`, `newMessageId`, the id source of `DeviceIdRepository`), so tests can say exactly which packet must come out.
- **`ttl` is always 1 and `messageId` is only reserved:** multi-hop forwarding and "ignore a repeat of the same alert" are not built; the fields exist so the layout does not change later.
- **Known gap (older code, not fixed):** `MapsLink.build` throws for an impossible coordinate, so an impossible GPS fix would stop the SMS texts instead of falling back to "no location". Decision pending.

## Out of scope (do not block later)
Background/foreground service, Firebase/server, multi-hop mesh, carrier mode, encryption/signing, iPhone, silent triggers, "who's nearest".

## UI design reference
Stitch screens live in `UI design/`. Open the matching HTML before building a screen; rebuild it in Compose.
- Done: theme (`ui/theme/`), home (ready / not ready), trusted contacts (list / empty / error).
- Done on Day 3: permissions setup (location only). Done on Day 4: permissions now also ask for SMS; countdown, location not available, sending, SOS sent / not sent and blocked screens. Done on Day 5: the "Retrying in N s..." screen (no Stitch design exists for it; built from the sending screen and the warning style, so the look and wording are open to change). Later: nearby alert (Day 7).
- Fonts Overpass and Source Sans 3 are bundled in `res/font` (SIL OFL, licences in `assets/licenses`).
