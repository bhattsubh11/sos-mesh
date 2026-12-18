# sos-mesh

A women's-safety SOS Android app that keeps working without internet. Press a big red button and your
trusted contacts get an SMS with your GPS location. Later versions will alert nearby phones directly
(Google Nearby Connections), with no network at all.

Built with Kotlin, Jetpack Compose (Material 3), a single Activity, minSdk 26.

## Status (demo, 7-day plan)
- [x] Day 1 - project skeleton, red SOS button (no behaviour yet)
- [ ] Day 2 - trusted contacts, imported from the phone (built, on-phone check pending)
- [ ] Day 3 - location permission + GPS + Maps link (built, on-phone check pending)
- [x] Day 4 - 5s countdown, cancel, send SMS (confirmed on the phone, 2026-12-18)
- [x] Day 5 - automatic retry every 30s, up to 5 attempts, with a Stop button (confirmed on the phone, 2026-12-19)
- [x] Day 6 - SosPacket: an SOS as exactly 22 bytes, built and kept, not sent yet (confirmed on the phone, 2026-12-19)
- [ ] Day 7 - (stretch) Nearby Connections offline alert

Planned later: live location updates and a helper map - see [docs/FUTURE_DESIGN.md](docs/FUTURE_DESIGN.md).

## How to build
Requirements: Android Studio (2025.2+), Android SDK platform 36, a phone with USB debugging on.

1. Open this folder in Android Studio and let Gradle sync, **or** use the command line.
2. Command line (Windows, using Android Studio's bundled JDK):
   ```
   set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr
   gradlew.bat assembleDebug
   gradlew.bat installDebug      (phone connected)
   ```
3. Create `local.properties` with `sdk.dir=<your Android SDK path>` if Android Studio did not.

## License
Apache 2.0 - see [LICENSE](LICENSE). Security notes: [SECURITY.md](SECURITY.md).
