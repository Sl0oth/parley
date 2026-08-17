# Parley 1.0.1 — Modrinth release notes

## Title

Parley 1.0.1 for Minecraft 26.1.2

## Version type

Release

## Dependencies

- Fabric Loader `>=0.18.6` — required
- Fabric API — required
- Fabric Language Kotlin — required
- Cloth Config — optional
- Mod Menu — optional

## Release body

Parley 1.0.1 makes chat translation dependable under real multiplayer traffic.

- Latin-script languages now translate correctly instead of being mistaken for already-English text.
- Duplicate chat lines are coalesced, and the cache is correct across providers, languages, and long messages.
- Your own echoed chat is never translated.
- DeepL configuration and unsupported target languages now give clear local feedback.
- `/parley lang` validates codes, while `/parley translate` safely handles Unicode and Minecraft's chat-length limit.
- Enable `/parley system` to translate server broadcasts and `/tellraw`, and use `> message` for fast outgoing translation.
- Translation lines now identify the player they belong to, and `/parley server on|off` controls Parley for the current server.
- Use `/parley outgoing <code>` to choose a send language separately from the language you read.

The original chat message always stays untouched. Parley adds a marked client-side translation line once the provider responds.

## Upload

Upload `build/libs/parley-1.0.1.jar` as a Fabric, client-side-only file for Minecraft `26.1.2`.
