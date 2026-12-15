# Ultimate Economy

An all-in-one economy plugin for DSMP servers, built step by step for **Paper 1.21.11 – 26.4**.

Current milestone: the feature manager at `/ue features`, the configurable **Scoreboard** and **Tablist**, the **Permission Manager**, and the first currency, **Money** (`/bal`, `/sell`). The production jar registers four real features and contains **no placeholder features**.

Normal feature commands are unprefixed (for example `/bal` and `/sell`). Administrative commands use `/ue`.

## Features

- **Scoreboard** (passive, enabled by default): an old DonutSMP-style sidebar for every player. It has a money-green gradient title and `Money`, `Shards`, `Kills`, `Deaths`, `Playtime` and `Team`. The Money line is live through `%ue_money%`; the other stat values are sample text until those features exist.
- **Tablist** (passive, enabled by default): an economy SMP player list. The header has a green title and a welcome line with the player's name and live balance. The footer shows the live online count, player limit, ping and the server tagline. Player rows show `Name • $Money`, sorted A–Z by default. Header, footer, row format and sorting are configurable in `plugins/UltimateEconomy/tablist/config.yml`, and values refresh live.
- **Permission Manager** (enabled by default): LuckPerms-style ranks and permissions, edited in a native Paper dialog.
  - `/ue perms` opens a dashboard with every rank and the Player, Moderator and Admin presets. Click a rank to edit it; the dialog title changes to the rank name.
  - The rank view lists **every permission known to the server**. Green means on, red means off. Click a row to toggle it for that rank. The search box filters the list, and a node with a dot or wildcard can be added even when it is not in the catalog yet.
  - Presets apply a ready-made permission set to their rank after a confirmation. Applying a preset replaces that rank's current permissions.
  - `/ue perms <player|rank> <permission> <true|false>` sets one permission. `/ue perms <player> rank <rankname|none>` assigns or clears a player's rank.
  - Ranks, presets and player assignments are saved in `permissions.yml`. Player permissions are layered: default rank, then assigned rank, then direct player permissions. Wildcards such as `*` and `prefix.*` work, and an explicit `false` overrides a wildcard grant.
- **Money** (enabled by default): the first currency.
  - `/bal` sends only you a private chat message with your balance. `/bal <player>` shows another player's balance.
  - `/sell` opens a double chest menu with a lime glass pane in the bottom-right corner. Its lore shows how much you will get for the items inside. Clicking it sells all items and keeps the menu open. Closing the menu with E or ESC sells everything that is still inside.
  - Sell prices are configurable in `sell.yml`; balances and account links are saved in `balances.yml` with an automatic backup.
  - Works on online-mode, offline-mode and mixed (premium + cracked) servers without extra setup.
- Fully configurable in `plugins/UltimateEconomy/scoreboard.yml` (title text, gradient colours, update speed, lines), `plugins/UltimateEconomy/tablist/config.yml` (header, footer, player row format, sorting, update speed) and `plugins/UltimateEconomy/permissions.yml` (ranks, presets, player assignments).
- Optional **PlaceholderAPI** support: `%placeholders%` are resolved on every refresh for the Scoreboard and Tablist, so values update live.
- All player-facing text (commands, menus, states, sell menu, maintenance message) is configurable in `plugins/UltimateEconomy/messages.yml`.

## Screenshots

> These images are rendered previews built from data captured from a real Paper 1.21.11 server. They are not raw in-game client screenshots. Images that show `Test Feature` use a local test harness; that feature is **not** included in `complete.jar`. The Scoreboard sidebar image is rendered from the live objective and team packets of the production jar with the default `scoreboard.yml` and a sample balance of `2,349,999` to show `%ue_money%` formatting. The Tablist preview uses the production jar with the default `tablist/config.yml`; its header, footer and player rows come from live tablist packets, with sample balances to show money formatting. Its overlay layout is stylized for readability. The Permission Manager previews are rendered from the real dialog packets of the production jar, including the rank list, search results and preset confirmation.

### Default `/ue features` menu (production jar)

![Features menu showing Scoreboard, Tablist, Permission Manager and Money with the Permission Manager tooltip](docs/screenshots/features-menu.png)

### Default Scoreboard sidebar (production jar, default `scoreboard.yml`)

![Rendered sidebar preview with green gradient title, live money and five sample stat lines](docs/screenshots/scoreboard-preview.png)

### Default Tablist (production jar, default `tablist/config.yml`)

![Rendered tablist preview with green title, welcome line, three player rows and online/ping footer](docs/screenshots/tablist-preview.png)

### Permission Manager dashboard (production jar, default `permissions.yml`)

![Permission Manager dashboard with four ranks and three presets, and the Default rank tooltip](docs/screenshots/permission-manager-dashboard.png)

### Permission Manager rank view (production jar)

![Default rank view with every permission red and a permission tooltip](docs/screenshots/permission-manager-rank-default.png)

![Admin rank view with every permission green through the wildcard](docs/screenshots/permission-manager-rank-admin.png)

### Permission Manager search (production jar)

![Moderator rank filtered to ultimateeconomy permissions with mixed green and red rows](docs/screenshots/permission-manager-search.png)

### Permission Manager preset confirmation (production jar)

![Preset Admin confirmation with Apply Preset and Cancel buttons](docs/screenshots/permission-manager-preset.png)

### Scoreboard detail menu (production jar)

![Scoreboard detail menu with Status Enabled and its tooltip](docs/screenshots/feature-scoreboard-detail.png)

### Feature detail controls (test-harness feature; Scoreboard, Tablist, Permission Manager and Money have the same detail controls)

![Detail menu with Maintenance active and its tooltip](docs/screenshots/feature-detail-maintenance.png)

![Detail menu with Disable active and its tooltip](docs/screenshots/feature-detail-disabled.png)

## Configuration

On first start the plugin creates `plugins/UltimateEconomy/` with:

- `scoreboard.yml` — sidebar title, gradient, update interval and lines.
- `tablist/config.yml` — tablist header, footer, player row format, sorting and update interval.
- `permissions.yml` — ranks, presets and player permission assignments for the Permission Manager.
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

### `permissions.yml`

The Permission Manager saves ranks, presets and player assignments to `plugins/UltimateEconomy/permissions.yml`. Default file (abridged):

```yaml
default-rank: default

ranks:
  default:
    name: Default
    color: "#AAAAAA"
    permissions: []
  vip:
    name: VIP
    color: "#55FFFF"
    permissions: []
  moderator:
    name: Moderator
    color: "#FFAA00"
    permissions:
    - ultimateeconomy.features.manage: true
    - ultimateeconomy.permissions.manage: true
    - ultimateeconomy.maintenance.bypass: true
  admin:
    name: Admin
    color: "#FF5555"
    permissions:
    - '*': true

presets:
  player:
    name: Preset Player
    rank: default
    color: "#AAAAAA"
    permissions: []
  moderator:
    name: Preset Moderator
    rank: moderator
    color: "#FFAA00"
    permissions:
    - ultimateeconomy.features.manage: true
    - ultimateeconomy.permissions.manage: true
    - ultimateeconomy.maintenance.bypass: true
  admin:
    name: Preset Admin
    rank: admin
    color: "#FF5555"
    permissions:
    - '*': true

players: {}
```

| Key | Purpose |
| --- | --- |
| `default-rank` | Rank used for players without an assigned rank. It must exist in `ranks`; otherwise the plugin falls back to `default`. |
| `ranks.<id>.name` | Display name in the dashboard and rank title. |
| `ranks.<id>.color` | Hex colour (`#RRGGBB`) for the rank name. |
| `ranks.<id>.permissions` | Permission entries for the rank. |
| `presets.<id>.name` | Display name on the dashboard preset button. |
| `presets.<id>.rank` | Rank that receives the preset when applied. |
| `presets.<id>.color` | Hex colour for the preset button. |
| `presets.<id>.permissions` | Permission entries copied to the target rank. Applying a preset **replaces** that rank's current permissions after confirmation. |
| `players.<name>.name` | Last known display name. |
| `players.<name>.rank` | Optional assigned rank. Omit it for no rank. |
| `players.<name>.permissions` | Direct player permissions. They override the default and assigned rank layers. |

Permission entries:

- Saved entries use one single-entry map per line, for example `- 'minecraft.command.gamemode': true`. This keeps dotted permission nodes intact.
- The loader also accepts a normal map (`permissions: { 'node': true }`) and strings such as `- "node: true"`.
- `true` grants the node; `false` denies it. An explicit `false` overrides a wildcard grant.
- Wildcards work: `*` grants everything, and `prefix.*` grants every node under that prefix.
- Rank IDs and preset IDs use letters, numbers, `_` or `-`, up to 32 characters. Player names are matched without case sensitivity.
- Invalid entries are skipped with a console warning. A missing file is regenerated from the bundled defaults. Saves are atomic, and a damaged file is kept for inspection.
- Edit the file only while the server is stopped, then restart. In-game changes save immediately.

Player permission layers, lowest to highest:

1. The `default-rank` rank.
2. The player's assigned rank, if it is different from the default rank.
3. The player's direct permissions.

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

### Permission Manager

`/ue perms` opens a native Paper dialog. The dashboard lists every rank and the Player, Moderator and Admin presets:

- Click a rank to open its permission list. The dialog title changes to the rank name.
- Green rows are on, red rows are off. Click a row to toggle that permission for the rank.
- The search box filters the list. Click **Search** to apply the text. A node with a dot or wildcard (for example `myplugin.node` or `myplugin.*`) can be added even when it is not in the catalog yet.
- The list scrolls through **every permission known to the server**: plugin permissions and children, `plugin.yml` permissions, command-map permissions, plugin namespaces, Ultimate Economy nodes, configured nodes and wildcards. The test server catalog has 161 nodes.
- Click a preset to preview it. **Apply Preset** replaces the target rank's permissions after confirmation; **Cancel** leaves the rank unchanged.

CLI:

```text
/ue perms <player|rank> <permission> <true|false>
/ue perms <player> rank <rankname|none>
```

- The first form sets one permission for a player or rank. Examples: `/ue perms vip minecraft.command.gamemode true`, `/ue perms Steve myplugin.node false`.
- The second form assigns a rank to a player, or clears it with `none`. Example: `/ue perms Steve rank vip`.
- If a name matches both a rank and a player, the rank wins. Use `rank:` or `player:` to force one, for example `/ue perms player:Admin ...`.
- Player targets are created on demand when you set a direct permission.
- Permission nodes must use letters, numbers, `_`, `-`, `.` or `*`. Values must be `true` or `false`.

How permissions are applied:

- Each online player gets a `PermissionAttachment` computed from the default rank, the assigned rank and direct player permissions, in that order.
- Wildcards (`*`, `prefix.*`) are expanded against the runtime catalog. An explicit `false` overrides a wildcard grant.
- Attachments refresh on join, on every CLI or dialog change, and when the feature state changes.
- **Enabled:** `/ue perms` works and attachments are applied.
- **Maintenance:** existing attachments stay, but `/ue perms` is limited to bypass staff.
- **Disabled:** `/ue perms` is removed and all plugin permission attachments are removed. Enabling it again restores them.

`/ue perms` needs `ultimateeconomy.permissions.manage` or `ultimateeconomy.admin`. The dialog is player-only; the CLI works from the console too.

### `messages.yml`

`messages.yml` controls every message and menu text the plugin shows to players:

- `prefix` — added wherever a message contains `%prefix%`.
- `status.*` — `Enabled`, `Maintenance`, `Disabled` labels.
- `command.*` — no-permission, player-only, usage, unknown subcommand and `/ue` help lines.
- `feature.*` — feature command errors, the Maintenance message and state-toggle feedback.
- `balance.*` — `/bal` messages: your balance, another player's balance, player-not-found, usage and console/player-only text.
- `sell.*` — sell menu title, button name and lore, sold message, empty click message, unsellable item message, usage and player-only text.
- `menu.*` — menu titles, header, empty state, page arrows, feature items, detail labels, and the Maintenance/Disable/Back items.
- `permissions.*` — Permission Manager messages, CLI errors and every dialog label, tooltip and button.

Formatting uses the same `&` codes and `&#RRGGBB` hex colours as `scoreboard.yml`. Named tokens such as `%prefix%`, `%feature%`, `%state%`, `%status%`, `%id%`, `%count%`, `%page%`, `%pages%`, `%shown%`, `%total%`, `%line%`, `%maintenance-message%`, `%click%`, `%money%`, `%player%`, `%rank%`, `%preset%`, `%permission%`, `%target%` and `%query%` are replaced by the plugin. Delete a key to fall back to its bundled default.

## Feature manager

`/ue features` opens a chest menu that lists every registered feature with its own item, name, short description, status and controls.

The production jar currently registers four features:

- **Scoreboard** (passive, no commands).
- **Tablist** (passive, no commands).
- **Permission Manager** (`/ue perms`).
- **Money** (`/bal` and `/sell`).

Each feature can be in one of three states:

| State | Commands | Behaviour |
| --- | --- | --- |
| **Enabled** | Registered | Works normally. Scoreboard: every player sees the sidebar. Tablist: every player sees the custom header, footer, player rows and sorting. Permission Manager: `/ue perms` opens the dialog and managed permissions are applied to online players. Money: `/bal` and `/sell` work. |
| **Maintenance** | Still registered | Command features answer `<Feature name> in Maintenance`; staff with a bypass permission can still use them. Scoreboard: only staff with a bypass permission see the sidebar. Tablist: only staff with a bypass permission see the custom header/footer; player rows and sorting reset to vanilla for everyone. Permission Manager: existing permission attachments stay, but `/ue perms` is limited to bypass staff. Money: other players see `Money in Maintenance`; bypass staff can still use `/bal` and `/sell`. |
| **Disabled** | Removed | Commands are removed from the command map (including aliases and namespaced entries) until the feature is enabled again. Scoreboard: the sidebar is removed for everyone. Tablist: the vanilla tablist is restored for everyone. Permission Manager: `/ue perms` is removed and all plugin permission attachments are removed; enabling it again restores them. Money: `/bal` and `/sell` are removed; saved balances stay. |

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
| `/ue` | Show the admin help. | `ultimateeconomy.features.manage`, `ultimateeconomy.permissions.manage` or `ultimateeconomy.admin` |
| `/ue features` | Open the feature manager menu. | `ultimateeconomy.features.manage` or `ultimateeconomy.admin` |
| `/ue perms` | Open the Permission Manager dashboard. | `ultimateeconomy.permissions.manage` or `ultimateeconomy.admin` |
| `/ue perms <player\|rank> <permission> <true\|false>` | Set one permission for a player or rank. | `ultimateeconomy.permissions.manage` or `ultimateeconomy.admin` |
| `/ue perms <player> rank <rankname\|none>` | Assign a rank to a player, or clear it with `none`. | `ultimateeconomy.permissions.manage` or `ultimateeconomy.admin` |

| Permission | Default | Purpose |
| --- | --- | --- |
| `ultimateeconomy.admin` | OP | Full access. Grants the three nodes below. |
| `ultimateeconomy.features.manage` | No | Open `/ue features` and change states. |
| `ultimateeconomy.permissions.manage` | No | Open `/ue perms` and use the Permission Manager CLI. |
| `ultimateeconomy.maintenance.bypass` | No | Bypass Maintenance for all features (including seeing the Scoreboard and Tablist, opening `/ue perms` and using `/bal` and `/sell`). |
| `ultimateeconomy.maintenance.bypass.<featureId>` | No | Bypass Maintenance for one feature, for example `ultimateeconomy.maintenance.bypass.scoreboard`, `ultimateeconomy.maintenance.bypass.tablist`, `ultimateeconomy.maintenance.bypass.permissions` or `ultimateeconomy.maintenance.bypass.money`. |

Permission checks go through `PermissionNodes`. The Permission Manager applies its own `PermissionAttachment` per online player, so its ranks and direct permissions work without LuckPerms or another permission plugin.

## Saved states

Feature states are saved in `plugins/UltimateEconomy/features.yml`:

```yaml
features:
  money: enabled
  permissions: enabled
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

- **Server versions:** Paper 1.21.11 through 26.4. Tested in-game on Paper 1.21.11 (offline-mode server) with real bot clients: mixing online and offline UUIDs of one player, case-insensitive offline names, `/bal`, `/sell`, logout and server stop with items in the sell menu, persistence after restart, and restoring a damaged `balances.yml` from backup. Online-mode tests on Paper 1.21.11 (console and test harness, no premium client) passed for name changes, balance lookups and online/offline UUID linking. On Paper 26.4, startup, command registration, console `/bal`, UUID linking, Money feature-state toggles and loading an older `balances.yml` passed (alpha at the time of testing). Scoreboard API checks passed on Paper 26.1.2, 26.2, 26.3 and 26.4 in the Scoreboard milestone. Tablist was bot-tested in-game on Paper 1.21.11: default header/footer colours, live balance/online count/ping, A–Z and money sorting, PlaceholderAPI per-viewer and per-row placeholders, and Maintenance/Disable/Enable behaviour. On Paper 26.4, startup without PlaceholderAPI, creating `tablist/config.yml`, feature-state toggles and console commands passed. Permission Manager was bot-tested in-game on Paper 1.21.11: dashboard, rank views, green/red labels, search, custom node add/remove, preset confirmation and apply, CLI player/rank/default inheritance, and Maintenance/Disable/Enable attachment behaviour. On Paper 26.4, startup, `permissions.yml` creation, `/ue perms` registration and console CLI passed; the dialog itself could not be opened by the test bot because its protocol library does not support 26.4.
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
