# Ultimate Economy

An all-in-one economy plugin for DSMP servers, built step by step for **Paper 1.21.11 – 26.4**.

Current milestone: the feature manager at `/ue features`, the configurable **Scoreboard** and **Tablist**, and the first currency, **Money** (`/bal`, `/sell`). The production jar registers three real features and contains **no placeholder features**.

Normal feature commands are unprefixed (for example `/bal` and `/sell`). Administrative commands use `/ue`.

## Features

- **Scoreboard** (passive, enabled by default): an old DonutSMP-style sidebar for every player. It has a money-green gradient title and `Money`, `Shards`, `Kills`, `Deaths`, `Playtime` and `Team`. The Money line is live through `%ue_money%`; the other stat values are sample text until those features exist.
- **Tablist** (passive, enabled by default): an economy SMP player list. The header has a green title and a welcome line with the player's name and live balance. The footer shows the live online count, player limit, ping and the server tagline. Player rows show `Name • $Money`, sorted A–Z by default. Header, footer, row format and sorting are configurable in `plugins/UltimateEconomy/tablist/config.yml`, and values refresh live.
- **Money** (enabled by default): the first currency.
  - `/bal` sends only you a private chat message with your balance. `/bal <player>` shows another player's balance.
  - `/sell` opens a double chest menu with a lime glass pane in the bottom-right corner. Its lore shows how much you will get for the items inside. Clicking it sells all items and keeps the menu open. Closing the menu with E or ESC sells everything that is still inside.
  - Sell prices are configurable in `sell.yml`; balances and account links are saved in `balances.yml` with an automatic backup.
  - Works on online-mode, offline-mode and mixed (premium + cracked) servers without extra setup.
- Fully configurable in `plugins/UltimateEconomy/scoreboard.yml` (title text, gradient colours, update speed, lines) and `plugins/UltimateEconomy/tablist/config.yml` (header, footer, player row format, sorting, update speed).
- Optional **PlaceholderAPI** support: `%placeholders%` are resolved on every refresh for the Scoreboard and Tablist, so values update live.
- All player-facing text (commands, menus, states, sell menu, maintenance message) is configurable in `plugins/UltimateEconomy/messages.yml`.

## Screenshots

> These images are rendered previews built from data captured from a real Paper 1.21.11 server. They are not raw in-game client screenshots. Images that show `Test Feature` use a local test harness; that feature is **not** included in `complete.jar`. The Scoreboard sidebar image is rendered from the live objective and team packets of the production jar with the default `scoreboard.yml` and a sample balance of `2,349,999` to show `%ue_money%` formatting. The Tablist preview uses the production jar with the default `tablist/config.yml`; its header, footer and player rows come from live tablist packets, with sample balances to show money formatting. Its overlay layout is stylized for readability.

### Default `/ue features` menu (production jar)

![Features menu showing Scoreboard, Tablist and Money with the Tablist tooltip](docs/screenshots/features-menu.png)

### Default Scoreboard sidebar (production jar, default `scoreboard.yml`)

![Rendered sidebar preview with green gradient title, live money and five sample stat lines](docs/screenshots/scoreboard-preview.png)

### Default Tablist (production jar, default `tablist/config.yml`)

![Rendered tablist preview with green title, welcome line, three player rows and online/ping footer](docs/screenshots/tablist-preview.png)

### Scoreboard detail menu (production jar)

![Scoreboard detail menu with Status Enabled and its tooltip](docs/screenshots/feature-scoreboard-detail.png)

### Feature detail controls (test-harness feature; Scoreboard, Tablist and Money have the same detail controls)

![Detail menu with Maintenance active and its tooltip](docs/screenshots/feature-detail-maintenance.png)

![Detail menu with Disable active and its tooltip](docs/screenshots/feature-detail-disabled.png)

## Configuration

On first start the plugin creates `plugins/UltimateEconomy/` with:

- `scoreboard.yml` — sidebar title, gradient, update interval and lines.
- `tablist/config.yml` — tablist header, footer, player row format, sorting and update interval.
- `messages.yml` — every message and menu text sent to players.
- `sell.yml` — item sell prices for `/sell`.
- `balances.yml` — saved player balances, last known names and account links. A backup is kept in `balances.yml.bak`. Edit it only while the server is stopped.
- `features.yml` — saved feature states.

Restart the server after editing a file.

### `scoreboard.yml`

Default file:

```yaml
update-interval: 20

title:
  text: "Ultimate Economy"
  gradient:
    enabled: true
    from: "#58E078"
    to: "#1F8C54"

lines:
  - ""
  - "&#00FC00&l$ &fMoney:&#00FC00 $%ue_money%"
  - "&#A303F9★ &fShards:&#A303F9 2,450"
  - "&#FC0000⚔ &fKills:&#FC0000 18"
  - "&#F97603☠ &fDeaths:&#F97603 3"
  - "&#FCE300⌚ &fPlaytime:&#FCE300 2h 14m"
  - "&#00A4FC⚑ &fTeam:&#00A4FC Crimson"
```

| Key | Purpose |
| --- | --- |
| `update-interval` | Refresh time in ticks. `20` ticks = 1 second. Values below `1` fall back to `20`. |
| `title.text` | Sidebar title. |
| `title.gradient.enabled` | `true` to blend the title from `from` to `to`; `false` for one solid colour. |
| `title.gradient.from` / `to` | Hex colours (`#RRGGBB`) for the title gradient. Invalid values fall back to the defaults. |
| `lines` | Lines shown in the sidebar, top to bottom. Add, remove or reorder them freely. Up to **15** lines are shown; extra lines are ignored with a console warning. |

Formatting:

- `&` colour codes: `&a`, `&c`, `&l` (bold), `&r` (reset), and so on.
- Hex colours: `&#RRGGBB`, for example `&#00FC00`.
- `""` gives an empty spacer line.
- Built-in placeholder `%ue_money%` (alias `%ultimateeconomy_money%`) shows that player's money, formatted for the sidebar: `1K`, `2.3M`, `4.3B`, `1.5T`. It works even when PlaceholderAPI is not installed.
- Any other `%placeholder%` is resolved through **PlaceholderAPI** on every refresh if PlaceholderAPI is installed. Examples: `%player_name%`, `%server_online%`. Without PlaceholderAPI, unknown placeholders stay as plain text. A placeholder with multiple lines adds one sidebar line per line, up to the 15-line limit.

The sidebar refreshes every `update-interval` ticks. Joins, quits and feature-state changes update immediately.

`scoreboard.yml` is optional to edit: if a key is missing or invalid, the plugin logs a warning and uses the bundled default.

If an older build already created `scoreboard.yml`, the plugin does not overwrite it. Change the Money line to `- "&#00FC00&l$ &fMoney:&#00FC00 $%ue_money%"` to replace the old sample amount with live money.

### `tablist/config.yml`

The tablist file lives at `plugins/UltimateEconomy/tablist/config.yml`. Default file:

```yaml
update-interval: 20

header:
  - "&#58E078&lUltimate Economy"
  - "&7Welcome, &f%player% &8• &7Balance: &#00FC00$%ue_money%"
  - ""

footer:
  - ""
  - "&7Online: &#00FC00%online% &8/ &f%max_online% &8• &7Ping: &#00FC00%ping%ms"
  - "&#1F8C54Ultimate Economy &8• &7Economy SMP"

player-list:
  format: "&f%player% &8• &#00FC00$%ue_money%"
  sort: "name"
```

| Key | Purpose |
| --- | --- |
| `update-interval` | Refresh time in ticks. `20` ticks = 1 second. Values below `1` fall back to `20`. |
| `header` | Lines above the player list, top to bottom. Each list item is one line; `""` gives an empty spacer line. |
| `footer` | Lines below the player list, top to bottom. |
| `player-list.format` | Format for each player's row. Set to `""` to keep normal names. |
| `player-list.sort` | `name` (A–Z), `money` (richest first) or `none` (vanilla order). A missing value uses `none`; an unknown value logs a warning and uses `none`. |

Formatting:

- `&` colour codes (`&a`, `&l`, `&r`, and so on) and hex colours (`&#RRGGBB`) work the same as in `scoreboard.yml`.
- Built-in placeholders update live on every refresh:
  - `%player%` — the viewer's name in header/footer; the row player's name in `player-list.format`.
  - `%online%` — number of online players.
  - `%max_online%` — server player limit.
  - `%ping%` — ping in milliseconds (viewer in header/footer, row player in `player-list.format`).
  - `%ue_money%` (alias `%ultimateeconomy_money%`) — money in short form: `1K`, `2.3M`, `4.3B`, `1.5T`. It works even when PlaceholderAPI is not installed.
- Any other `%placeholder%` is resolved through **PlaceholderAPI** on every refresh if PlaceholderAPI is installed. In header/footer it resolves for the viewer; in `player-list.format` it resolves for that listed player, so per-player placeholders (for example `%luckperms_prefix%` or `%player_name%`) differ per row. Without PlaceholderAPI, unknown placeholders stay as plain text.
- Player rows cannot contain line breaks; a formatted row name that is blank after removing colours falls back to the plain player name.
- Joins, quits and feature-state changes refresh the tablist immediately. Other changes (money, PlaceholderAPI values) appear on the next refresh.

The default design:

- **Header:** bold `#58E078` title `Ultimate Economy`, a welcome line with the player's name and `#00FC00` balance, then a spacer.
- **Player list:** white player name, gray dot and `#00FC00` money, sorted A–Z.
- **Footer:** spacer, online count and ping with `#00FC00` values, then `#1F8C54` `Ultimate Economy` with an `Economy SMP` tagline.

The sorting order is shared: every player sees the rows in the same order, and each row is formatted for the player it belongs to.

Feature states:

- **Enabled:** every player sees the custom header, footer, player rows and sorting.
- **Maintenance:** normal players see the vanilla tablist (no custom header/footer). Bypass staff still see the custom header/footer, but player rows and sorting reset to vanilla for everyone.
- **Disabled:** the vanilla tablist is restored for everyone. Enabling it again restores the custom tablist.

`tablist/config.yml` is optional to edit: if a key is missing or invalid, the plugin logs a warning and uses a safe fallback. Restart the server after editing it.

### Money formatting

| Where | Decimals | Example for `4349999999` |
| --- | --- | --- |
| Scoreboard and Tablist `%ue_money%` | At most 1 decimal, truncated | `4.3B` (not `4.34B`) |
| `/bal`, sell lore and sell messages | At most 2 decimals, truncated | `4.34B` |

- Suffixes are `K` (thousand), `M` (million), `B` (billion) and `T` (trillion). Larger amounts continue with `T`, for example `1200T`.
- Amounts are cut off, never rounded up, so `2,349,999` shows as `2.3M` on the scoreboard and tablist and `2.34M` in `/bal`.
- Trailing zero decimals are removed: `1000` shows as `1K`, and `4340000000` shows as `4.34B` in `/bal`.
- Amounts below `1000` are shown as whole numbers, for example `$600`.

### Online, offline and mixed-mode servers

The Money feature works without extra setup on all three server types:

- **Online mode (`online-mode=true`):** balances follow the player's Mojang UUID. A name change keeps the balance, and the old name no longer points to the account.
- **Offline mode (`online-mode=false`):** balances follow the offline UUID. Name matching ignores capital letters, so `Steve` and `steve` share one balance.
- **Mixed mode (premium and cracked players together, for example with FastLogin or two proxies):** one player can have both an online UUID and an offline UUID. The plugin links both UUIDs by player name, so both see the same balance. If the same name already has balances on both UUIDs (for example after switching server mode with an older build), the balances are added together once and the link is saved.

The console logs `Merged money accounts for <name>: <old UUID> -> <kept UUID>.` when two existing accounts with the same name are joined.

Things to know:

- A premium player who changes their Minecraft name and then joins through an offline UUID with the new name cannot be matched automatically. Login or proxy plugins that forward the Mojang UUID (such as FastLogin) avoid this.
- Accounts are matched by name, so two different people cannot share a name and keep separate balances. On cracked servers, use a login plugin (for example AuthMe) to protect player names, as usual.
- Java and Bedrock players (Geyser/Floodgate) are linked when they join with the same player name. Accounts with different names or a username prefix are not linked automatically.

### `balances.yml`

The plugin saves balances, last known names and account links to `plugins/UltimateEconomy/balances.yml` on every change, when a player quits, and when the server stops:

```yaml
balances:
  11111111-2222-4333-8444-555555555555: 1234
names:
  11111111-2222-4333-8444-555555555555: PlayerBot
aliases:
  70b213e1-578f-3d1a-9e8f-ee8a048a47fe: 11111111-2222-4333-8444-555555555555
```

- `balances`: main account UUID to money amount.
- `names`: main account UUID to last known player name. `/bal <player>` uses this name when the player is offline.
- `aliases`: other UUIDs of the same player to the main account UUID (links online and offline UUIDs).
- Every save is written to a temporary file first and then swapped in, so a crash cannot leave a half-written file. A copy of the latest save is kept in `balances.yml.bak`.
- If a save fails (for example, the disk is full), the plugin keeps balances in memory, retries every 30 seconds, and saves again when a player quits and when the server stops.
- If `balances.yml` is damaged or missing, the plugin restores it from `balances.yml.bak`. A damaged file is kept as `balances.yml.corrupt` so you can inspect it.
- Items in an open `/sell` menu are sold and the money is saved when the player quits or the server stops, so items and earnings are not lost on logout or restart.
- Missing sections are fine: an older file with only `balances` and `names` loads normally and gets the new sections on the next save.
- Edit the file only while the server is stopped.

### `/bal`

- `/bal` — shows your own balance in a chat message that only you receive.
- `/bal <player>` — shows the balance of that player. Names are matched without case sensitivity. The player does not need to be online if the plugin has seen them join before.
- The console can use `/bal <player>`; `/bal` without a name is player-only.
- Tab completion lists online player names.
- `/bal` uses the detailed format with up to two decimals, for example `$4.34B`.

### `/sell` and `sell.yml`

`/sell` opens a 54-slot chest menu:

- The bottom-right corner slot holds a **lime stained glass pane** named `Click Too sell`. Its lore shows `Sell value: $...` for all items currently in the menu and updates as items move in or out.
- Place items from your inventory into any other slot. Shift-click, drag and normal clicks all work.
- Clicking the lime pane sells every sellable item in the menu, adds the money and keeps the menu open. You get a chat message with the amount.
- Pressing E or ESC closes the menu and sells everything still inside. Quitting or shutting down with items in the menu also sells them and saves the money before the player leaves.
- Items without a price in `sell.yml` are rejected with a message and stay in your inventory.
- The lime pane slot is protected: you cannot move, drop or replace it.

Prices live in `plugins/UltimateEconomy/sell.yml`:

```yaml
prices:
  COBBLESTONE: 1
  DIAMOND: 150
  IRON_BLOCK: 225
  NETHERITE_BLOCK: 16200
```

- Keys are Paper `Material` names (for example `DIAMOND`, `COBBLESTONE`, `OAK_LOG`).
- Values are the money you get for **one** item. Use whole numbers above `0`.
- Items that are not listed cannot be placed in the `/sell` menu.
- Invalid entries are skipped with a console warning. Missing or invalid prices never crash the menu.
- Restart the server after editing `sell.yml`.

### `messages.yml`

`messages.yml` controls every message and menu text the plugin shows to players:

- `prefix` — added wherever a message contains `%prefix%`.
- `status.*` — `Enabled`, `Maintenance`, `Disabled` labels.
- `command.*` — no-permission, player-only, usage, unknown subcommand and `/ue` help lines.
- `feature.*` — feature command errors, the Maintenance message and state-toggle feedback.
- `balance.*` — `/bal` messages: your balance, another player's balance, player-not-found, usage and console/player-only text.
- `sell.*` — sell menu title, button name and lore, sold message, empty click message, unsellable item message, usage and player-only text.
- `menu.*` — menu titles, header, empty state, page arrows, feature items, detail labels, and the Maintenance/Disable/Back items.

Formatting uses the same `&` codes and `&#RRGGBB` hex colours as `scoreboard.yml`. Named tokens such as `%prefix%`, `%feature%`, `%state%`, `%status%`, `%id%`, `%count%`, `%page%`, `%pages%`, `%shown%`, `%total%`, `%line%`, `%maintenance-message%`, `%click%`, `%money%` and `%player%` are replaced by the plugin. Delete a key to fall back to its bundled default.

## Feature manager

`/ue features` opens a chest menu that lists every registered feature with its own item, name, short description, status and controls.

The production jar currently registers three features:

- **Scoreboard** (passive, no commands).
- **Tablist** (passive, no commands).
- **Money** (`/bal` and `/sell`).

Each feature can be in one of three states:

| State | Commands | Behaviour |
| --- | --- | --- |
| **Enabled** | Registered | Works normally. Scoreboard: every player sees the sidebar. Tablist: every player sees the custom header, footer, player rows and sorting. Money: `/bal` and `/sell` work. |
| **Maintenance** | Still registered | Command features answer `<Feature name> in Maintenance`; staff with a bypass permission can still use them. Scoreboard: only staff with a bypass permission see the sidebar. Tablist: only staff with a bypass permission see the custom header/footer; player rows and sorting reset to vanilla for everyone. Money: other players see `Money in Maintenance`; bypass staff can still use `/bal` and `/sell`. |
| **Disabled** | Removed | Commands are removed from the command map (including aliases and namespaced entries) until the feature is enabled again. Scoreboard: the sidebar is removed for everyone. Tablist: the vanilla tablist is restored for everyone. Money: `/bal` and `/sell` are removed; saved balances stay. |

### Controls

**Main menu** (6-row chest, 28 features per page):

- **Left-click** a feature: open its detail menu.
- **Right-click** a feature: toggle **Maintenance** in one click.
- **Shift + Right-click** a feature: toggle **Disable** in one click.
- Arrow items: change page.

**Detail menu**:

- Click **Maintenance** or **Disable** to toggle that state in place.
- Click **Back** to return to the main menu.

Only real registered features appear in the menu.

## Commands and permissions

| Command | Description | Permission |
| --- | --- | --- |
| `/bal` | Show your own balance in a private chat message. | None (works while Money is Enabled or Maintenance-bypassed) |
| `/bal <player>` | Show another player's balance. | None (works while Money is Enabled or Maintenance-bypassed) |
| `/sell` | Open the sell menu. | None (works while Money is Enabled or Maintenance-bypassed) |
| `/ue` | Show the admin help. | `ultimateeconomy.features.manage` or `ultimateeconomy.admin` |
| `/ue features` | Open the feature manager menu. | `ultimateeconomy.features.manage` or `ultimateeconomy.admin` |

| Permission | Default | Purpose |
| --- | --- | --- |
| `ultimateeconomy.admin` | OP | Full access. Grants the two nodes below. |
| `ultimateeconomy.features.manage` | No | Open `/ue features` and change states. |
| `ultimateeconomy.maintenance.bypass` | No | Bypass Maintenance for all features (including seeing the Scoreboard and Tablist and using `/bal` and `/sell`). |
| `ultimateeconomy.maintenance.bypass.<featureId>` | No | Bypass Maintenance for one feature, for example `ultimateeconomy.maintenance.bypass.scoreboard`, `ultimateeconomy.maintenance.bypass.tablist` or `ultimateeconomy.maintenance.bypass.money`. |

Permission checks go through `PermissionNodes`, so a custom permission manager (planned) only needs to be wired in there.

## Saved states

Feature states are saved in `plugins/UltimateEconomy/features.yml`:

```yaml
features:
  money: enabled
  scoreboard: enabled
  tablist: enabled
```

Valid values are `enabled`, `maintenance` and `disabled`. States survive restarts, and the file is written safely the same way as `balances.yml`. Disabled features do not register their commands on startup.

## PlaceholderAPI

PlaceholderAPI is optional. The plugin declares it as a soft dependency in `plugin.yml` and hooks into it when it is present:

- With PlaceholderAPI installed: Scoreboard lines and Tablist header, footer and player rows are resolved on every refresh, so placeholder values such as `%player_name%` or per-row rank prefixes change live. Built-in placeholders (including `%ue_money%`, `%player%`, `%online%`, `%max_online%` and `%ping%`) are always resolved by Ultimate Economy itself first.
- Without PlaceholderAPI: the plugin enables normally, Scoreboard `%ue_money%` and all built-in Tablist placeholders still update live, and unknown placeholders stay as plain text.

## Adding a feature

Register each new real feature in `UltimateEconomyPlugin#registerFeatures()`:

```java
featureService.register(Feature.builder("shop", "Shop",
                "Buy and sell items with other players.", Material.EMERALD)
        .command(new FeatureCommand() {
            @Override
            public String name() {
                return "shop";
            }

            @Override
            public void execute(CommandSender sender, String label, String[] args) {
                // Command logic. /shop stays unprefixed.
            }
        })
        .build());
```

The registry rejects duplicate feature IDs and duplicate command names or aliases across features. A feature's commands are registered automatically while it is enabled or in maintenance, and removed from the command map when disabled. Each feature's icon, name and description automatically appear in `/ue features`.

## Compatibility and build

- **Server versions:** Paper 1.21.11 through 26.4. Tested in-game on Paper 1.21.11 (offline-mode server) with real bot clients: mixing online and offline UUIDs of one player, case-insensitive offline names, `/bal`, `/sell`, logout and server stop with items in the sell menu, persistence after restart, and restoring a damaged `balances.yml` from backup. Online-mode tests on Paper 1.21.11 (console and test harness, no premium client) passed for name changes, balance lookups and online/offline UUID linking. On Paper 26.4, startup, command registration, console `/bal`, UUID linking, Money feature-state toggles and loading an older `balances.yml` passed (alpha at the time of testing). Scoreboard API checks passed on Paper 26.1.2, 26.2, 26.3 and 26.4 in the Scoreboard milestone. Tablist was bot-tested in-game on Paper 1.21.11: default header/footer colours, live balance/online count/ping, A–Z and money sorting, PlaceholderAPI per-viewer and per-row placeholders, and Maintenance/Disable/Enable behaviour. On Paper 26.4, startup without PlaceholderAPI, creating `tablist/config.yml`, feature-state toggles and console commands passed.
- **Java:** plugin classes target Java 21. Paper 1.21.11 runs on Java 21; Paper 26.x needs Java 25.
- **Compile API:** `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT`.
- **PlaceholderAPI:** optional `softdepend`; compiled against `me.clip:placeholderapi:2.12.3`.
- **Gradle:** wrapper included (Gradle 9.9.4). JDK 21 or newer is required to build; CI uses Temurin 25.

Build locally:

```bash
./gradlew build
```

The jar is written to `build/libs/complete.jar`. Unit tests run as part of the build.

## GitHub Actions

`.github/workflows/build.yml` runs on every push, pull request and manual dispatch:

1. Checks out the repository and installs Java 25 (Temurin) with Gradle caching.
2. Runs `./gradlew build --no-daemon` (compiles and runs the unit tests).
3. Verifies `build/libs/complete.jar` exists and lists its contents.
4. Uploads the jar as the workflow artifact **`complete.jar`**.
