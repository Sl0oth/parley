# Parley

Parley is a client-side Fabric chat translator for Minecraft 26.1.2. It lets you read a server in your own language and write replies in another one without asking the server to install anything.

Incoming translations replace the visible message with a single line instead of adding a second chat line:

```text
[🌐 ES] ⚲ [Usu] PlayerName: Do you want to be my friend?
```

The globe shows the detected source language. Parley keeps the server-provided chat decoration—such as ranks, prefixes, and player-name colours—while replacing the message text. If a translation cannot be returned quickly, the original message is shown unchanged so chat is never lost.

## What it does

- Translates incoming player chat into your selected reading language.
- Optionally translates server text too: broadcasts, `/tellraw`, death messages, and action-bar text.
- Uses one ordered replacement line per translated message, so chat does not fill with delayed duplicate translations.
- Keeps server chat formatting where the server provides it.
- Lets you translate outgoing messages by starting them with a prefix. Only the translated version is sent to the server.
- Supports Google Translate by default, plus DeepL and LibreTranslate.
- Provides per-player `ALWAYS` / `NEVER` overrides, per-server enablement, caching, sensible rate limiting, and a Mod Menu settings screen.

Parley is entirely client-side. Other players do not need the mod and the server does not need to know it is installed.

## Install

1. Install Fabric for Minecraft **26.1.2** and Java **25**.
2. Put the Parley jar in your Minecraft `mods` folder.
3. Install the required dependencies below.
4. Launch the game, then use Mod Menu → Parley or `/parley` to configure it.

| Dependency | Required |
| --- | --- |
| [Fabric API](https://modrinth.com/mod/fabric-api) | Yes |
| [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) | Yes |
| [Cloth Config](https://modrinth.com/mod/cloth-config) | Recommended for the settings screen |
| [Mod Menu](https://modrinth.com/mod/modmenu) | Recommended for easy settings access |

Without Cloth Config, every setting remains available through commands.

## Quick setup: read Spanish, write Spanish

```mcfunction
/parley lang en
/parley players on
/parley system on
/parley outgoing es
```

Now use the outgoing prefix (default `>`):

```text
> Hello everyone, can I join?
```

Parley sends only the Spanish translation. The `>` itself is never sent.

## Commands

All Parley commands are client-side; they do not get sent to the server.

| Command | Description |
| --- | --- |
| `/parley` | Show current status and core settings. |
| `/parley toggle` | Turn all translation on or off. |
| `/parley lang <code>` | Set the language you read, e.g. `en`, `es`, `ja`. |
| `/parley languages [filter]` | List language codes, optionally filtered by name. |
| `/parley players [on\|off\|status]` | Control automatic translation of other players' chat. |
| `/parley system [on\|off\|status]` | Control server/broadcast/action-bar translation. |
| `/parley prefix [value\|off]` | Show, change, or disable the outgoing prefix. Default: `>`. |
| `/parley outgoing [code\|same]` | Set the language used by the outgoing prefix. `same` follows `/parley lang`. |
| `/parley translate <text>` | Translate text and send only the result to chat. |
| `/parley provider <google\|deepl\|libre>` | Choose a translation provider. |
| `/parley test` | Check whether the selected provider is reachable. |
| `/parley player <name>` | Cycle that player through `DEFAULT`, `ALWAYS`, and `NEVER`. |
| `/parley server [on\|off]` | Enable or disable Parley for the current server only. |
| `/parley cache clear` | Clear cached translations. |

## Settings

The Mod Menu screen includes:

- Reading language, player-chat toggle, system-message toggle, and minimum message length.
- Outgoing prefix and outgoing language.
- Google, DeepL, and LibreTranslate provider settings.
- Globe/badge style, translation colour, and optional confidence display.
- Cache, timeout, queue, and per-server settings.

Settings are stored locally in `config/parley.json`. Per-player choices are stored in `config/parley-players.json`.

## Providers

| Provider | API key | Notes |
| --- | --- | --- |
| **Google Translate** | Optional | Default. Works without a key through a compatibility endpoint; use a Google Cloud key for the official API. |
| **DeepL** | Required | High-quality option with a DeepL API key. Free keys ending in `:fx` use the free endpoint automatically. |
| **LibreTranslate** | Optional | Open-source option. You can use a compatible public instance or self-host one. |

Google supports Parley's full language list. DeepL supports fewer target languages; Parley warns you before a request when a selected DeepL target is unsupported.

## Translation accuracy and limits

Translation is helpful, not perfect. Automatic language detection and machine translation can be wrong, especially for very short messages, slang, spelling mistakes, names, memes, mixed languages, or server-specific terms. Treat translations as a best-effort reading aid—not as authoritative wording for moderation, trades, rules, safety instructions, or anything important.

Parley deliberately skips obvious non-language noise such as emoji-only, number-only, punctuation-only, and link-only messages. It also waits briefly so translated messages are released in their original order. During a provider outage, rate limit, or slow connection, the original message is shown instead of being dropped.

Servers with unusual custom chat systems may control their own components differently. Parley preserves normal server-provided formatting where available, but no client mod can guarantee an exact visual match for every custom server chat implementation.

## Privacy

Incoming message text that Parley translates is sent directly from your game client to the provider you select. Parley does not run its own translation server and does not collect analytics. API keys stay in your local config; never share `parley.json` if it contains a key.

Review the privacy policy and terms of whichever translation provider you choose before using it.

## Build from source

```sh
git clone https://github.com/Sl0oth/parley.git
cd parley
./gradlew build
```

The remapped jar is created in `build/libs/`.

## License

[MIT](LICENSE)
