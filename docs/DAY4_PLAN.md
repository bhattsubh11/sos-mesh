# Day 4 plan: countdown, cancel, send SMS

Status: PLANNED (written 2026-12-16). Implement one cycle at a time: build, test, explain, then **stop and wait**
for the user to confirm. Beginner user: comments say WHY. Commit only when asked.

## Goal
Tap SOS -> 5 s countdown with Cancel -> SMS with location to every trusted contact.

## Behaviour
- Messages (plain ASCII, so each fits one SMS):
  - `I need help! My location: <link>`
  - `I need help! My last known location: <link>` (when `LocationFix.isLastKnown`)
  - `I need help! My location is not available.`
- Start the GPS fix when SOS is pressed, so it runs during the countdown.
- No fix: "Location not available" screen with **Try again** and **Send without location**; sends without location by itself after 10 s.
- No contacts: no countdown; say so and link to Contacts. No SMS permission: say nothing can be sent.
- A second tap while running is ignored. Back button during countdown = Cancel.
- Result wording is "Sending started", **never "Sent"**: real status and 30 s retry are Day 5.

## Reuse (already built)
`ContactsRepository.getAll()`, `LocationProvider` / `FusedLocationProvider.currentFix()`, `MapsLink.build()`,
`Permissions`, theme + icons, design files `UI design/countdown.html` and `location_not_available.html`.

## Cycle 1: Model
| File (under `app/src/main/java/com/sosmesh/app/`) | Job |
|---|---|
| `util/SosMessage.kt` | `build(fix: LocationFix?): String` |
| `sms/SmsSender.kt` | interface `suspend fun send(phone, message): Boolean` (true = handed to Android) |
| `sms/AndroidSmsSender.kt` | `SmsManager` (`getSystemService` on API 31+, `getDefault` below), `divideMessage` + multipart, catch failures |
| `AndroidManifest.xml` | `SEND_SMS`; `uses-feature android.hardware.telephony required="false"` |
| `util/Permissions.kt` | add `hasSms()` |

Tests: `SosMessageTest` (three texts, length <= 160).
Concepts: SmsManager, long-message splitting, interfaces.

## Cycle 2: ViewModel
`ui/SosViewModel.kt` with sealed `SosState`: `Idle`, `Countdown(secondsLeft, contactCount)`, `Locating`,
`NoLocation(autoSendIn)`, `Sending`, `Done(total, failed)`, `Blocked(NoContacts | NoSmsPermission)`.
Actions: `start(hasSmsPermission)`, `cancel()`, `retryLocation()`, `sendWithoutLocation()`, `dismiss()`.
One coroutine `Job`; `cancel()` cancels it (nothing more is sent). Dependencies injected; add a `Factory`.

Tests with `StandardTestDispatcher` + `advanceTimeBy` (no real waiting): counts 5 to 1; cancel sends nothing;
sends to all contacts; no contacts; no permission; no fix auto-sends after 10 s; double start ignored;
one failing send does not stop the others. Move the private `FakeLocationProvider` in
`LocationViewModelTest` to a shared test file.
Concepts: state machine, coroutine cancellation, virtual time.

## Cycle 3: View
- `ui/CountdownScreen.kt` (big number, "Sending your location to N contacts", large CANCEL).
- `ui/NoLocationScreen.kt`, `ui/SosResultScreen.kt` (Sending started / failed count / Done).
- `SosScreen.kt`: SOS button calls `start`; remove the demo text state and the temporary Maps button.
- `PermissionScreen.kt`: add the SMS row; show the screen when location or SMS is missing.
- `MainActivity.kt`: show screens from `SosState`; keep the screen on while not `Idle`.

Concepts: UI driven by state, runtime permission again, `keepScreenOn`.

## Testing on the phone
**Real texts are sent and cost money.** First remove real contacts; add only your own second number or a warned friend.
1. SOS then Cancel at 3: nothing arrives. 2. SOS and wait: SMS arrives, link opens the right place.
3. Phone location off: no-location screen, auto-send after 10 s. 4. No contacts: no countdown.
5. SMS permission revoked: clear message, no crash. 6. `gradlew testDebugUnitTest` all pass.

## Gotchas
Dual SIM may use the wrong SIM or ask which; some makers show a "send SMS?" popup; Google Play restricts
`SEND_SMS` (fine for this sideloaded demo); "handed to Android" is not "delivered"; if the app is killed,
sending stops (foreground service is future work, see `FUTURE_DESIGN.md`).

## After the user confirms
Run the `update-docs` skill and ask about committing.
