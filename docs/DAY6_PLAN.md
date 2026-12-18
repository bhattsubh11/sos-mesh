# Day 6 plan: SosPacket (binary format) + tests

Status: **DONE 2026-12-19** (all 3 cycles confirmed; the record is in `CYCLES.md` and `ARCHITECTURE.md`). One change
from this plan: the packet is its own `SosViewModel.packet` flow, not a field of `SosState.Sending/Done` (see
"Cycle 2" below and the Day 6 notes in `CYCLES.md` for why). Written 2026-12-19. Implement one cycle at a time:
build, test, explain, then **stop and wait** for the user to confirm. Beginner user: comments say WHY. Commit only when asked.

## Goal
Turn an SOS into **22 bytes** that any phone can read back exactly. Day 7 (Nearby, stretch) will send these bytes
with no internet. Day 6 changes nothing the user sees: it is pure Model code, proven by unit tests.

## Why a binary packet and not text or JSON
Nearby payloads can be tiny, a future radio link (Bluetooth LE, LoRa) allows only a few dozen bytes, and a fixed
layout is easy to check. Cost: both sides must agree on the layout exactly, so the layout is written down once and
tested hard.

## The layout (big-endian, fixed, 22 bytes)
| Bytes | Size | Field | Meaning |
|---|---|---|---|
| 0 | 1 | `type` | 1 = SOS. Unknown types are rejected on decode |
| 1-4 | 4 | `messageId` | random per SOS; lets a receiver ignore a repeat of the same alert |
| 5 | 1 | `ttl` | hops left (always 1 for now; multi-hop is out of scope but the byte is reserved) |
| 6-9 | 4 | `latE7` | latitude x 10,000,000 as a signed Int (about 1 cm). Avoids Double rounding on the wire |
| 10-13 | 4 | `lngE7` | longitude x 10,000,000, signed Int. 180 x 1e7 still fits in an Int |
| 14-17 | 4 | `timestamp` | Unix seconds, unsigned (works until 2106) |
| 18-21 | 4 | `senderId` | random id of this phone, made once and stored |

Rules: wrong length -> decode returns null (never crashes); unknown `type` -> null; lat outside -90..90 or lng outside
-180..180 -> null. A comment marks the spot where a future sealed `Payload` (e.g. battery, short text) would go.

## Behaviour decisions (recommended, say if you disagree)
- **No location -> no packet.** The packet always carries a fix; a "location not available" alert stays SMS-only.
- **ttl stays 1.** Reserved, not used.
- **Not encrypted, not signed** (already stated in `SECURITY.md`; add the packet to that note).
- **senderId is random, not the phone number**: no personal data on the air.

## Cycle 1: Model (the packet)
| File (under `app/src/main/java/com/sosmesh/app/`) | Job |
|---|---|
| `packet/SosPacket.kt` | `data class SosPacket(type, messageId, ttl, latitude, longitude, timestampSeconds, senderId)`; `encode(): ByteArray`; `companion decode(bytes): SosPacket?`; `SIZE = 22`; comment for the future payload |

Use `java.nio.ByteBuffer` (default big-endian). Lat/lng are stored as `Double` degrees in the class and converted to
E7 Ints only inside encode/decode. Concepts: bytes and endianness, signed vs unsigned (`toLong() and 0xFFFFFFFFL`
for the timestamp), why integers beat doubles on the wire.

Tests `SosPacketTest`: encoded size is exactly 22; round trip returns an equal packet; negative lat/lng (southern /
western hemisphere) survive; extreme values (+-90, +-180, max timestamp, max Int ids); first byte is 1; known bytes
for a fixed packet match a hand-written byte array (locks the layout so it cannot change by accident); too short,
too long and empty arrays -> null; unknown type -> null; out-of-range coordinates -> null; precision error <= 1e-7 deg.

## Cycle 2: Build a packet from a real SOS
| File | Job |
|---|---|
| `packet/SosPacketFactory.kt` | `fromFix(fix: LocationFix, senderId: Int, nowMillis: Long, messageId: Int): SosPacket` (pure: time and ids are passed in so tests are exact) |
| `data/DeviceIdRepository.kt` | `getOrCreate(): Int`: random id made on first use, saved in DataStore, same afterwards |
| `ui/SosViewModel.kt` (edit) | when a fix exists, build the packet once and keep it as `packet: SosPacket?` so Day 7 only has to send it. **No sending yet.** (Planned as a field of `SosState.Sending` / `Done`; built as a separate `StateFlow` instead, because ~15 tests compare whole states and `Retrying` replaces `Sending` mid-SOS.) |

Tests: factory fields correct (seconds, not millis); `DeviceIdRepositoryTest` with `FakeDataStore` (same id twice,
survives a new repository on the same store); `SosViewModelTest` additions: packet present when there is a fix, null
when there is none, SMS behaviour unchanged (existing 31 tests still pass). Concepts: injecting a clock and an id source
so randomness and time are testable.

## Cycle 3: Prove it and tidy up
- A temporary Logcat line (hex of the packet, no phone numbers) so the user can SEE the 22 bytes on a real SOS;
  remove it after the check.
- Edge check: a packet decoded from the logged hex equals the one sent (the unit tests already prove this).
- Docs via `update-docs`: ARCHITECTURE file table, CYCLES, README tick, and a line in `SECURITY.md` that packets are
  unencrypted and unsigned, so anyone nearby could forge one.
- Decide the Day 7 questions (below) before starting it.

## Not in Day 6 (on purpose)
Sending over Nearby, a receiving screen, forwarding/TTL decrement, encryption, signing, message de-duplication store
(the `messageId` is only reserved), changing any screen.

## Open questions for Day 7 (answer before starting it)
1. Both phones need the app and Nearby permissions (Bluetooth, Wi-Fi, and on Android 13+ NEARBY_WIFI_DEVICES): okay for a demo?
2. Who may receive? Anyone running the app nearby (simple), or only phones that trust each other (needs pairing; not Day 7)?
3. Two phones are needed to test. Do you have a second Android phone with the app installed?

## After the user confirms
Run the `update-docs` skill and ask about committing.
