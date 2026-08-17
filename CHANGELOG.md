# Changelog

All notable changes to Parley will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.0.1] — 2026-08-17

### Fixed
- Latin-script languages are no longer skipped by the pre-filter, so Spanish, French, German, and similar messages translate correctly.
- The local player's own echoed messages are ignored.
- Duplicate incoming messages share one request instead of flooding a provider or creating duplicate translation lines.
- The translation cache now uses the full message and separates entries by provider and target language.
- Cache capacity now follows the configured value.
- DeepL target-language codes are normalized and unsupported targets receive a clear local warning.
- `/parley lang` rejects unsupported codes, and `/parley translate` sends Unicode-safe, server-length-safe chat.

### Changed
- Removed display modes that could not reliably alter chat already received by Fabric. Parley always preserves the original message and adds a marked translation line.
- The Google API key now uses the official Google Cloud Translate endpoint; leaving it blank keeps compatibility mode.
- Server allow/deny entries now match a host (with or without its port) exactly instead of unexpectedly matching unrelated server names.
- Added automated regression tests for message cleaning and cache behavior.

### Added
- `/parley system` to toggle all server/system messages, including `/tellraw`.
- Configurable outgoing translation prefix (default `>`): type `> message` and Parley sends only the translated result.
- Sender-labelled translation lines and `/parley server on|off` controls for the current multiplayer server.
- Separate outgoing language control, so players can read one language and send another through the prefix.
- Explicit `on`, `off`, and `status` forms for player and system-message translation controls.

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
[1.0.1]: https://modrinth.com/mod/parley
