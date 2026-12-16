---
name: update-docs
description: Update docs/ARCHITECTURE.md and docs/CYCLES.md after finishing a cycle or milestone of the sos-mesh app, and refresh the README status checklist. Use when the user says "update docs", "log this cycle", "save progress", or a cycle has just been confirmed working.
---

# update-docs

Keeps the project's written record in step with the code. Run it at the END of every cycle, after
the user has confirmed it works (tests green and/or seen on their phone). Do not run it for half-finished work.

## Steps
1. **Read the current state first**: `docs/CYCLES.md`, `docs/ARCHITECTURE.md`, README "Status" section,
   `git log --oneline -10`, and `git status --short`. Never rewrite from memory.
2. **Find what changed**: list files under `app/src/main` and `app/src/test` and compare with the file
   table in ARCHITECTURE.md. Add new files, remove deleted ones. Each file gets ONE line saying its job.
3. **Update `docs/ARCHITECTURE.md`**:
   - The layer diagram (View -> ViewModel -> Repository -> DataStore/system APIs) only if layers changed.
   - The file table: path | MVVM layer | one-line job | status (built / planned).
   - "Key decisions" list: append new decisions with a short WHY (e.g. why a fake DataStore in tests).
4. **Update `docs/CYCLES.md`**: mark the finished cycle `DONE` with the date and append, in this shape:
   - **Built:** files and behaviour, 1-3 lines
   - **Concepts learned:** the Android/Kotlin ideas, 2-4 simple sentences
   - **How to verify:** exact command or phone steps
   - **Gotchas / errors hit:** what failed, the plain-language cause, the fix
   Leave future cycles as `PLANNED` with their goals.
5. **Update README "Status"** checkboxes to match (tick only what the user confirmed works).
6. **Sync memory**: if there is a durable fact not obvious from code (a new environment quirk, a user
   preference, a decision), write or update ONE memory file and its line in MEMORY.md. Do not duplicate
   what the docs already say.
7. **Report in <= 5 lines** what changed. Do NOT commit unless the user asks.

## Rules
- Dates absolute (YYYY-MM-DD).
- Beginner-friendly wording; the user is learning Android/Kotlin.
- Never add secrets, keys, phone numbers, or the user's personal details to docs.
- Keep each doc scannable: tables and short bullets, no long prose.
