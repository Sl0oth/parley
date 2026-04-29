# Parley — Real-time Chat Translator

Parley is a client-side Fabric mod that translates incoming chat messages on the fly, so you can play with people who don't share your language. The original message stays untouched and the translation appears on a second line below it, prefixed with a small badge showing the detected source language.

```
<Player> こんにちは！みんな元気？
  [🌐 JA] Hello! Is everyone doing well?
```

- **Client-side only** — works on any server without server-side install.
- **Google Translate by default** — no API key required.
- **DeepL & LibreTranslate** also supported (optional API keys).
- **Per-player overrides** — force-translate or ignore specific players forever.
- **Smart pre-filter** — skips obviously already-Latin-script messages before any API call so it doesn't burn requests on `lol` or `gg`.
- **Full Cloth Config + ModMenu integration** with a searchable language dropdown and themed tabs.

## Requirements

| Mod | Required? |
| --- | --- |
| [Fabric API](https://modrinth.com/mod/fabric-api) | yes |
| [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) | yes |
| [Cloth Config](https://modrinth.com/mod/cloth-config) | recommended (settings GUI) |
| [Mod Menu](https://modrinth.com/mod/modmenu) | recommended (button into the GUI) |

Without Cloth Config the mod still works fully — every setting is reachable through `/parley` commands. The ModMenu button will open a vanilla fallback screen with a download link.

## Commands

All commands are client-side. They run instantly without contacting the server.

| Command | What it does |
| --- | --- |
| `/parley` | Show current status — enabled/disabled, provider, target language, cache size. |
| `/parley toggle` | Toggle translation on/off. |
| `/parley lang <code>` | Set the target language. Use a code from `/parley languages`. |
| `/parley languages [filter]` | List every supported language code with its English name. Optional filter by code or name fragment (e.g. `/parley languages span`). |
| `/parley provider <name>` | Switch translator. `google`, `deepl`, or `libre`. |
| `/parley player <name>` | Cycle override for a player: DEFAULT → ALWAYS → NEVER → DEFAULT. |
| `/parley cache clear` | Wipe the translation cache. |
| `/parley test` | Verify the configured provider is reachable by translating "Hello, world!". |
| `/parley translate <text>` | Translate `<text>` and **send the translation as a chat message** so the people you're playing with see it in their language. |

### Examples

```
/parley lang es                    → translate everything into Spanish
/parley languages chinese          → 2 results: zh, zh-TW
/parley provider deepl             → switch to DeepL
/parley translate Hey, where are you?
                                   → sends "Hola, ¿dónde estás?" to chat
/parley player Steve               → always translate Steve's messages
```

## Settings GUI

If Cloth Config is installed, ModMenu's settings button opens a four-tab screen:

- **General** — enable, target language dropdown, what to translate, length filter, heuristic skip.
- **Provider** — pick Google / DeepL / LibreTranslate, enter keys.
- **Display** — original-message style (inline / append / replace), badge style ([🌐 JA] / [JA→EN] / (JA)), confidence score, colors.
- **Advanced** — cache size, request timeout, queue size, per-server enable/disable lists.

Saving the screen automatically clears the cache so style and target-language changes take effect immediately.

## Translation providers

| Provider | API key | Notes |
| --- | --- | --- |
| **Google Translate** *(default)* | none | Uses the same free public endpoint as `translate.google.com`. Best language coverage. May rate-limit on heavy use. |
| **DeepL** | required | Highest translation quality. Free tier: 500k chars/month. Free keys end in `:fx` — Parley auto-routes to the free or paid endpoint. |
| **LibreTranslate** | optional | Open source. Use a public instance or self-host (`docker run -ti --rm -p 5000:5000 libretranslate/libretranslate`). Returns a confidence score. |

## How the per-player override works

Run `/parley player <name>` to cycle through three states for that player:

- `DEFAULT` — normal behavior; heuristic decides whether to translate.
- `ALWAYS` — always translate, even if the heuristic says it looks Latin.
- `NEVER` — never translate this player.

State is saved per-installation in `config/parley-players.json` and persists across sessions.

## Files written by Parley

- `config/parley.json` — main settings (Gson, pretty-printed).
- `config/parley-players.json` — per-player override map.

Both live next to other Fabric mod configs and can be edited by hand.

## Building from source

```sh
git clone <this repo>
cd parley
./gradlew build
# jar appears in build/libs/
```

Targets Minecraft 1.21+ (snapshot 26.1.2 in this branch), Java 25, Fabric Loader 0.18+.

## License

MIT — see [LICENSE](LICENSE).
