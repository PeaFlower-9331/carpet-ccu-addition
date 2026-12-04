# Carpet CCU Addition

> [!WARNING]
> **This mod is still under development.** Some features modify world data (vehicles, chunk tickets,
> block restoration, fake player configs). **Back up your world** before use and test in a copy first.

[![License](https://img.shields.io/github/license/PeaFlower-9331/carpet-ccu-addition)](https://github.com/PeaFlower-9331/carpet-ccu-addition/blob/main/LICENSE)
[![GitHub](https://img.shields.io/github/stars/PeaFlower-9331/carpet-ccu-addition?logo=github&label=GitHub)](https://github.com/PeaFlower-9331/carpet-ccu-addition)
[![MC Versions](https://img.shields.io/badge/Minecraft-1.21.10%20%7C%201.21.11-00AF5C)](https://github.com/PeaFlower-9331/carpet-ccu-addition)

[中文](README.md) | **English**

A [Carpet Mod](https://github.com/gnembon/fabric-carpet) extension focused on **fake players** and **chunk loading**.

It does not change any vanilla behaviour by default; every feature is behind a rule.

## Dependencies

| Name | Type | Link |
| --- | --- | --- |
| Carpet Mod | Required | https://github.com/gnembon/fabric-carpet |
| Fabric Loader | Required | https://fabricmc.net/ |
| Carpet Org Addition | Optional (`batch action` needs it) | https://github.com/fcsailboat/Carpet-Org-Addition |
| Carpet TIS Addition | Optional (`rejoin` and keeping the vehicle need it) | https://github.com/Fallen-Breath/fabric-carpet-tis-addition |
| GugleCarpetAddition | Optional (fake player resident `fakePlayerResident`, works with vehicle restore) | https://github.com/Gu-ZT/gugle-carpet-addition |

## Supported versions

| Minecraft | Status |
| --- | --- |
| 1.21.11 | Primary target |
| 1.21.10 | Built in parallel |

## Versions

Versions follow `X.Y.Z` and move through three channels per version:

| Channel | Format | Example | Git tag | GitHub Release |
| --- | --- | --- | --- | --- |
| Beta (test) | `X.Y.Z-beta.N` | `0.1.0-beta14` | `v0.1.0-beta14` | releases repo (Pre-release) |
| Preview (rc) | `X.Y.Z-rc.N` | `0.1.0-rc.1` | `v0.1.0-rc.1` | releases repo (Pre-release) |
| Stable | `X.Y.Z` | `0.1.0` | `v0.1.0` | main + releases repo (Latest) |

- A version goes beta → rc → stable. After a stable release, bump `Z` for changes
  (or `Y` for new features) and restart at `-beta.1`.
- Beta and rc releases may change behaviour; stable releases are bug fixes and compatibility
  work only, keeping rule names and semantics stable.
- `-rc.N` means release candidate (preview); like betas it is marked as Pre-release in the releases repo.

## Download

- **Stable**: [releases in this repository](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases)
- **All versions** (beta / rc / stable): [carpet-ccu-addition-releases](https://github.com/PeaFlower-9331/carpet-ccu-addition-releases/releases)

This repository only keeps stable releases; beta and rc versions are tagged here, while their
release notes and jars live in the releases repository. Stable releases are mirrored there too.

## Rules

All rules live in Carpet's main settings manager: `/carpet <rule> <value>`. Category `CCU`, sub-categories `fake_player` (`CCU_fake_player`) and `minecart` (`CCU_minecart`).

```bash
/carpet list CCU                 # all rules of this mod
/carpet list CCU_fake_player     # fake player rules
/carpet list CCU_minecart        # minecart loader rules
```

| Rule | Type | Default | Category | Description |
| --- | --- | --- | --- | --- |
| `fakePlayerSpawnPreload` | boolean | `true` | CCU / fake_player | `/player <name> spawn` preloads the profile asynchronously; slow lookups show progress above the hotbar |
| `fakePlayerRejoinKeepRiding` | boolean | `true` | CCU / fake_player | Restores the vehicle a bot was riding when it comes back online (TIS `rejoin` / GCA fake player resident) |
| `commandBatchPlayerAction` | string | `"ops"` | CCU / fake_player / command | Permission level of the batch action command, same values as `commandPlayer` |
| `commandPlayerLoadRange` | string | `"ops"` | CCU / fake_player / command | Permission level of the load range command, same values as `commandPlayer` |
| `minecartChunkLoader` | boolean | `false` | CCU / minecart | Master switch of the minecart chunk loader |
| `minecartLoaderTypes` | preset | `minecart` | CCU / minecart | Cart type that triggers loading (one of the seven vanilla carts) |
| `minecartLoaderRails` | preset | `detector_rail` | CCU / minecart | Rail type that triggers loading (one of the four vanilla rails) |
| `minecartLoaderRange` | int | `3` | CCU / minecart | Chunk radius kept loaded around the cart (1-32) |
| `minecartScanInterval` | int | `100` | CCU / minecart | Scan interval (ticks): rail checks, ticket renewal and discovery |
| `namedItemChunkLoader` | boolean | `false` | CCU | A dropped item named "区块加载器" acts as a chunk loader (3x3 entity ticking, gone after 5 minutes) |
| `namedItemChunkLoaderName` | string | `"区块加载器"` | CCU | Required item name for the loader |
| `betaTransparentNightmarishBlock` | preset | `false` | CCU | Transparent trial blocks (beta): vaults / trial spawners / budding amethyst |
| `debugLog` | boolean | `false` | CCU | Verbose lifecycle logging |

## Commands

Both commands are merged into existing command trees; this mod registers no standalone commands.

### Batch fake player actions

Requires Carpet Org Addition. Every `/player` action is mounted next to its built-in
`spawn` / `kill` / `drop` subcommands:

```
/playerManager batch <prefix> <start> <end> <action> [arguments...]
```

```bash
/playerManager batch bot 1 45 use continuous      # continuous right click
/playerManager batch bot 1 45 attack interval 5  # attack every 5 ticks
/playerManager batch bot 1 45 look north          # look direction
/playerManager batch all 1 1 stop                 # stop everything
```

Actions and arguments are tab-completed; the nodes are copied from the `/player` command tree,
so new Carpet actions show up automatically. Targets follow Carpet Org: `batch bot 1 45` means
`bot_1` .. `bot_45`. A single batch covers at most 10000 numbers; larger ranges are rejected
instead of freezing the server thread.

### Keeping the vehicle after a fake player comes back online

The `rejoin` command comes from Carpet TIS Addition, and automatic post-restart bots come from
GugleCarpetAddition's `fakePlayerResident`. This mod only adds the rule that restores the vehicle:

```
/player bot1 rejoin
```

| Command | Position | Vehicle |
| --- | --- | --- |
| `/player bot1 spawn` | command position (vanilla Carpet) | dismounted |
| `/player bot1 rejoin` | saved position (from TIS) | kept (`fakePlayerRejoinKeepRiding`) |
| server restart (GCA `fakePlayerResident`) | saved position | kept (`fakePlayerRejoinKeepRiding`) |

How it works: the vehicle UUID is read from `RootVehicle` in playerdata, then the bot is put back on it once
that chunk is loaded. It only re-mounts and never spawns a vehicle (no duplicate carts); the vehicle must be
within 8 blocks and the mod waits at most 15 seconds, so `/player <name> spawn` elsewhere never drags the bot
back to an old vehicle. Without either mod the rule does nothing and never errors.

## Fake player load range

```
/player <bot> load [radius|default]
```

```bash
/player bot1 load            # query
/player bot1 load 10         # enlarge to 10 chunks (enlarge only)
/player bot1 load default    # reset
```

Tickets are force-added at the bot's current chunk every 20 ticks and never removed, so bots with
overlapping radii can no longer drop each other's ticket. After a bot moves or logs out, the old
spot expires within 15 seconds.

## Piston monitor

Managed with `/pistonmonitor` (requires permission level 2 / OP):

| Command | Purpose |
| --- | --- |
| `/pistonmonitor on` / `off` | enable / disable monitoring |
| `/pistonmonitor status` | show state and region count |
| `/pistonmonitor area add <name> <x1 y1 z1> <x2 y2 z2> <ew\|ns>` | add a box region |
| `/pistonmonitor area remove <name>` | remove a region |
| `/pistonmonitor area list` | list regions |
| `/pistonmonitor area direction <name> <ew\|ns>` | change a region's axis |
| `/pistonmonitor threshold <count>` | skip reports when more than this many push failures happen in one tick (0 = off, default 0) |
| `/pistonmonitor skipActivePiston <true\|false>` | skip failures caused by an active piston / piston head, including active pistons inside the pushed structure (default false) |
| `/pistonmonitor skipNearIronBars <true\|false>` | skip when iron bars exist within 5×5×5 of the failing block (default false) |

What is monitored (inside regions only):

- **Sticky pistons** facing along the configured axis (`ew` = east/west, `ns` = north/south) that **fail to push or pull**
- **Downward sticky pistons** that **fail to push** when the block below is waterlogged

Failures are sent to online OPs and written to the console; the same piston is reported at most once per 10 ticks.
When more than the configured threshold (default 0 = unlimited) of push failures happen in one tick, the whole batch is dropped to avoid spam.
The enabled flag and regions are stored in `config/carpet-ccu-addition/piston-monitor.json` and survive restarts.

```bash
/pistonmonitor on
/pistonmonitor area add farm 100 -60 100 140 -40 140 ew
/pistonmonitor area list
```

## Transparent trial blocks (beta)

Turns vaults, ominous vaults, trial spawners and budding amethyst into ghost blocks: blast resistant,
unbreakable, not a redstone conductor, and non-player entities pass through. Pistons push through them and
the block is restored with its original state.

```bash
/carpet betaTransparentNightmarishBlock trial    # vault + ominous vault + trial spawner
/carpet betaTransparentNightmarishBlock amethyst # budding amethyst
/carpet betaTransparentNightmarishBlock both     # everything
```

- Players (including fake players) still collide; only non-player entities pass through
- While the rule is not `false`, amethyst buds stop growing
- A pending restore waits at most 15 minutes, then is written to disk and retried on the next start

## Item chunk loader

Drop an item named "区块加载器" to use it as a chunk loader: every 5 seconds it grants strong loading tickets
to the surrounding 3x3 chunks (entity ticking). The item despawns after 5 minutes (6000 ticks) and loading stops.

```bash
/carpet namedItemChunkLoader true
```

- Only items named exactly "区块加载器" count (configurable via `namedItemChunkLoaderName`); farm drops never trigger it
- The 3x3 area is entity ticking; the ring right outside it (within 5x5) is block ticking, one more ring (within 7x7) is loaded only
- At most 256 loaders; nothing persists across restarts

## Building

JDK 21 required.

```bash
./gradlew buildAndGather     # build every version in settings.json, jars are gathered into build/libs
./gradlew :1.21.11:build     # single version
```

`*-dev.jar` is for development only (not remapped) - do not ship it to a server.

This build is verified against Carpet `1.21.11-1.4.193` / `1.21.10-1.4.188`.
Some mixins target Carpet's internal lambda names (`lambda$createFake$1/2`), so after upgrading Carpet
run the dev server once and spawn a fake player; on a mismatch it fails loudly while loading
`EntityPlayerMPFake` instead of silently disabling the feature.

## License

MIT, see [LICENSE](LICENSE).
