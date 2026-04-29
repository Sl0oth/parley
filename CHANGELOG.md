# Changelog

All notable changes to Parley will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.0.0] — 2026-04-28

First public release.

### Added
- Real-time, client-side translation of incoming chat with the original message preserved and the translation rendered on a second line.
- Three translation providers:
  - **Google Translate** (default, no API key required)
  - **DeepL** (free / paid tiers, auto-routes based on key suffix)
  - **LibreTranslate** (public instance or self-hosted)
- LRU translation cache with configurable size to avoid duplicate API calls.
- Heuristic Unicode-block pre-filter that skips obvious same-script messages before contacting the API.
- Per-player override memory (`/parley player <name>`) — cycle DEFAULT → ALWAYS → NEVER, persisted to disk.
- Per-server enable/disable lists with substring matching.
- Rate-limit handling with cooldown and a single non-spammy warning in chat.
- ModMenu integration with a polished four-tab Cloth Config screen (General / Provider / Display / Advanced) including a searchable language dropdown.
- Vanilla fallback screen shown when Cloth Config is missing, with a Modrinth download link.
- `/parley` command tree:
  - `/parley` — status summary
  - `/parley toggle`
  - `/parley lang <code>`
  - `/parley languages [filter]` — list 100+ supported language codes
  - `/parley provider <name>`
  - `/parley player <name>`
  - `/parley cache clear`
  - `/parley test` — verify provider connectivity
  - `/parley translate <text>` — translate and send to chat
- Three indicator styles (`[🌐 JA]`, `[JA→EN]`, `(JA)`) and three original-message display modes (inline, append, replace).
- Optional confidence-score display (LibreTranslate only).
- Two unbound keybinds: toggle and clear-cache.

[1.0.0]: https://modrinth.com/mod/parley
