# Future design (not built)

Ideas agreed for later. Nothing here is in the app yet.

## Live location during an SOS (requested 2026-12-16)
**Why:** during an attack the person may have to run, so one location is not enough.
**Goal:** helpers see where the person is now, on an in-app map. Without internet, the location is re-sent by SMS.

| Part | Design | Constraint |
|---|---|---|
| Updates, no internet | SMS with a new Maps link until the user taps "I'm safe", then one "I'm safe" message | Needs mobile signal |
| Running, screen off | Foreground service with a visible "SOS active" notification | Not part of the first week; needed for reliable tracking |
| Helper's map | Helper's copy of the app reads the SOS SMS and moves a pin | Needs `RECEIVE_SMS`; Google Play restricts SMS permissions |
| Map without internet | Offline map tiles, or distance and direction only | Online maps need internet unless the area is cached |
| Smooth live tracking with internet | Server such as Firebase | Stores people's locations: needs real security first |

**Send rate:** Android by default asks the user to confirm after about 30 SMS in 30 minutes (may differ by maker).
With 3 contacts, send about every 3 minutes and skip updates if the person has not moved.

**Order:** 1) first SOS SMS + retry (Days 4-5) -> 2) SMS updates from a foreground service + "I'm safe"
-> 3) helper alert screen and map -> 4) internet tracking with a server.

**Keeps working without the app:** every SMS carries a normal Maps link.

**Do not block it now:** keep SMS sending behind `SmsSender`, keep location behind `LocationProvider`
(add a stream of fixes later), and keep the SOS state outside the screen.

**Open questions**
1. Must helpers install the app, or should it work with any phone?
2. Is a server acceptable later, or must the app stay server-free?
