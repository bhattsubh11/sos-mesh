# Security Policy

> Placeholder - this project is an early demo and has had no security audit.

## Reporting a vulnerability
Please do **not** open a public issue for security problems. Contact the maintainer privately
(contact method to be added before any public release).

## Known limitations (demo stage)
- SOS messages are sent as plain-text SMS; location is not encrypted.
- The 22-byte SOS packet (`SosPacket`, built since Day 6, not sent anywhere yet) is neither encrypted nor signed. Once it is sent to nearby phones (planned), anyone in range could read it, and anyone could forge one.
- The packet carries a random sender id that never changes, so a listener could recognise alerts from the same phone. It is not the phone number.
- No secrets, API keys, or signing keys belong in this repository.
