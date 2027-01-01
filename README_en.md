# Carpet CCU Addition

**[中文](README.md) · [English](README_en.md)** | [Latest release](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases/latest) · [Betas and older builds](https://github.com/PeaFlower-9331/carpet-ccu-addition-releases) · [Report an issue](https://github.com/PeaFlower-9331/carpet-ccu-addition/issues)

A Fabric Carpet extension for server operators. Run fake players in batches, keep machines loaded and reduce frog AI work in froglight farms. Manage everything through `/carpet`.

## Install 0.2.4

| Minecraft | Server download | Carpet build | Rules |
| --- | --- | --- | --- |
| 1.21.11 | [1.21.11 JAR](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases/download/v0.2.4/carpet-ccu-addition-0.2.4-mc1.21.11.jar) | 1.4.193+v251211 | All 19 |
| 1.21.10 | [1.21.10 JAR](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases/download/v0.2.4/carpet-ccu-addition-0.2.4-mc1.21.10.jar) | 1.4.188+v251016 | 18, excluding frog optimization |

1. Stop the server and back up the world and `config/carpet-ccu-addition/`. **Coming from 0.2.3 or earlier? Read [Upgrade and rollback](#upgrade-and-rollback) first.**
2. Use Java 21, [Fabric Loader](https://fabricmc.net/) and [Carpet](https://github.com/gnembon/fabric-carpet) for your Minecraft version. Replace the previous CCU JAR in the server's `mods/` folder with exactly one download from the table.
3. Start the server and run `/carpet list CCU` as an operator. Profile preloading and ride restoration are enabled by default. Farm optimization, loaders, transparent blocks and OneBot start disabled.

## Quick start

| Goal | Command | Prerequisite |
| --- | --- | --- |
| Keep crowded frogs hunting in place | `/carpet frogFarmOptimization ai` | 1.21.11 and the conditions below |
| Give bot1 a 16-chunk loading radius | `/player bot1 load 16` | bot1 online |
| Have bot_1 through bot_45 attack every 5 ticks | `/playerManager batch bot 1 45 attack interval 5` | [Carpet Org Addition](https://github.com/fcsailboat/Carpet-Org-Addition) |
| Load chunks with a regular minecart on a detector rail | `/carpet minecartChunkLoader true` | Default cart and rail types |
| Keep a 3×3 area ticking temporarily | `/carpet namedItemChunkLoader true` | Drop an item renamed to `区块加载器` |

Rule changes last for the current session. Use `/carpet setDefault <rule> <value>` to save a setting for the world and `/carpet removeDefault <rule>` to remove the saved setting.

## Froglight farms (1.21.11 only)

**The first meal uses vanilla behavior.** Each frog must meet both conditions independently.

- It has eaten a size-one magma cube in the last 6000 game ticks, about five minutes at 20 TPS. Misses, slimes and other frogs' meals do not count.
- At least five other living frogs are within an 8-block sphere, for six frogs including itself. Frogs with `NoAI` count toward density but never hunt.

| `frogFarmOptimization` | Use for | Behavior |
| --- | --- | --- |
| `off` (default) | Normal play, breeding and troubleshooting | Vanilla behavior. Successful meals still update the timestamp |
| `ai` | Farms that use currents, collisions or gravity | Skip normal AI while retaining physics and environmental damage |
| `freeze` | Fixed positions | Also skip normal entity ticks. Stationary feeding, direct hits and death still work |

Both modes disable pathfinding, chasing, panic, slime hunting and breeding behavior. Deliver small magma cubes **less than 1.75 blocks away** with a clear line of sight. Frogs share prey scans every eight ticks. Fast targets can slip through. Pulling, damage and froglight drops use the vanilla tongue attack.

Each meal resets the timer. Expiry restores vanilla behavior. Density is checked every 20 ticks. The timestamp is saved with each frog. World time continues while the chunk is unloaded and pauses while the server is stopped. Frogs without a saved timestamp must eat once.

> [!CAUTION]
> A frozen frog can hang in the air when its floor is removed. Gravity, currents, fire and status effects stop advancing normally. Run `/carpet frogFarmOptimization off` before rebuilding a farm.

## Fake players

Use `/carpet list CCU_fake_player` to see the rules. Command permissions accept `ops`, `true`, `false` and levels `0` through `4`.

| Rule | Default | Effect |
| --- | --- | --- |
| `fakePlayerSpawnPreload` | `true` | Resolve UUIDs and skins asynchronously, show progress on slow requests and deduplicate pending names |
| `fakePlayerRejoinKeepRiding` | `true` | Wait up to 15 seconds for the original vehicle within eight blocks |
| `commandBatchPlayerAction` | `ops` | Add Carpet actions and tab completion to Carpet Org batches |
| `commandPlayerLoadRange` | `ops` | Add a radius of 1–32 chunks per fake player. This cannot reduce existing server coverage |

**Ride restoration** works with [Carpet TIS Addition](https://github.com/Fallen-Breath/fabric-carpet-tis-addition) and its `/player bot1 rejoin` command, or with [GugleCarpetAddition](https://github.com/Gu-ZT/gugle-carpet-addition) and `fakePlayerResident`. CCU only remounts an existing vehicle. A normal `/player bot1 spawn` still places the bot at the command location, dismounted.

**Batch actions** select a prefix and a range of up to 10,000 numbers. Use `all` or `*` for all fake players. These examples start continuous use, face north and stop the same group.

```mcfunction
/playerManager batch bot 1 45 use continuous
/playerManager batch bot 1 45 look north
/playerManager batch bot 1 45 stop
```

**Loading radius** can be checked with `/player bot1 load` and reset with `/player bot1 load default`. Settings are stored in `config/carpet-ccu-addition/load-range.json`. Old tickets expire within 300 ticks after a bot moves or leaves.

## Chunk loaders

### Minecarts

Run `/carpet list CCU_minecart`. Choose a cart, rail and radius before enabling the loader. The default radius of three keeps a 7×7 area entity-ticking.

| Rule | Default | Effect |
| --- | --- | --- |
| `minecartChunkLoader` | `false` | Enable minecart loading |
| `minecartLoaderTypes` | `minecart` | One vanilla cart type, such as `hopper_minecart` |
| `minecartLoaderRails` | `detector_rail` | One detector, regular, powered or activator rail type |
| `minecartLoaderRange` | `3` | Radius of 1–32 chunks. Area grows quadratically |
| `minecartScanInterval` | `100` | Full scan every 1–1200 ticks. Long intervals can miss brief stops |

Known carts are checked separately every 100 ticks. CCU tracks registered carts during piston movement and tries to restore coverage after a restart. Off-rail grace lasts up to 100 ticks. Removing the cart stops renewals and existing tickets expire.

### Dropped items

Enable `namedItemChunkLoader` (default `false`). A dropped item's custom name must exactly match `namedItemChunkLoaderName`, which defaults to `区块加载器` and is case-sensitive. CCU scans every 100 ticks and supports up to 256 loaders per server. It does not load their chunks on startup.

The central 3×3 chunks receive entity ticks. After pickup or despawn, tickets expire within 300 ticks. Other loaders may keep those chunks active.

## Transparent trial blocks (experimental)

Set `betaTransparentNightmarishBlock` to `false` (default), `trial` (vaults, ominous vaults and trial spawners), `amethyst` (budding amethyst) or `both`.

Affected blocks resist explosions, cannot be mined and do not conduct redstone. Non-player entities pass through. Players and fake players still collide. Pistons temporarily displace the blocks. CCU restores their state once the position is clear and stable, keeping failed records for retry. **All enabled modes pause amethyst bud growth.** Test machines on a world copy first.

## OneBot v11

The reverse WebSocket server exposes a group messaging API for clients such as NapCat. It does not automatically relay Minecraft chat.

1. Set the server's `CCU_ONEBOT_TOKEN` environment variable or put the token in a server-only file at `config/carpet-ccu-addition/onebot-token.txt`. The environment variable takes precedence. Without a token the listener stays off.
2. Connect the client to `ws://<server-address>:8765/` using the same Bearer token. The listener binds to all interfaces. Restrict access to trusted sources.
3. Run `/carpet oneBotWsEnabled true`. Run `/reload` after changing the token file or restart after changing the environment variable.

| Rule | Default | Effect |
| --- | --- | --- |
| `oneBotWsEnabled` | `false` | Enable the listener |
| `oneBotWsPort` | `8765` | Listening port |
| `oneBotTestGroup` | `0` | A group ID enables a test message when the client connects. Zero disables it |
| `oneBotTestMessage` | `【Carpet CCU】OneBot WebSocket 服务端已连接 ✔` | Test message |
| `oneBotTestTodo` | `false` | Mark the message as a group to-do if the client supports `set_group_todo` |

## Upgrade and rollback

From 0.2.4-beta.1 or beta.2, replace the matching JAR and keep your world and configuration. Skip any migration already completed.

From 0.2.3, its frog test builds or earlier releases, stop the server and take a backup before checking the following.

1. **World records.** The old `config/carpet-ccu-addition/` folder can contain `minecart-anchors.json` and `nightmarish-blocks.json` with coordinates from different worlds. Confirm ownership before copying records to `<world>/data/carpet-ccu-addition/`. Review existing files before merging. CCU does not import these records automatically.
2. **OneBot token.** If you used `oneBotWsToken`, revoke the old token and remove its line from the world's `carpet.conf`. Configure a new token as described above and update your client.

Roll back the JAR, world and configuration together. For diagnostics, temporarily enable `/carpet debugLog true` (default `false`). Redact tokens, group IDs and private information before sharing logs.

## Build and test

Use JDK 21. On Windows replace `./gradlew` with `.\gradlew.bat`. The standard build runs unit tests and gathers the release JARs in `build/libs/`.

```sh
./gradlew buildAndGather
./gradlew -I versions/1.21.11/gametest.gradle :1.21.11:runServer
```

The second command runs the 1.21.11 froglight GameTest. Its dependencies apply only to that invocation. See the [development conventions](docs/reference-notes.md) and [rule notes](docs/rules.md) in Chinese.

[MIT license](LICENSE)
