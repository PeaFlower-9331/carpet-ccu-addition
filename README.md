# Carpet CCU Addition

**[中文](README.md) · [English](README_en.md)**　|　[正式版下载](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases/latest) · [测试版与历史版本](https://github.com/PeaFlower-9331/carpet-ccu-addition-releases) · [反馈问题](https://github.com/PeaFlower-9331/carpet-ccu-addition/issues)

为 Fabric Carpet 服务器提供假人批量操作、区块加载和蛙明灯农场优化。所有规则都在 `/carpet` 下管理，无需另外记一套管理命令。

## 安装 0.2.4

| Minecraft | 安装包 | 对应的 Carpet 构建 | 功能 |
| --- | --- | --- | --- |
| 1.21.11 | [下载 1.21.11 JAR](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases/download/v0.2.4/carpet-ccu-addition-0.2.4-mc1.21.11.jar) | 1.4.193+v251211 | 全部 19 条规则 |
| 1.21.10 | [下载 1.21.10 JAR](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases/download/v0.2.4/carpet-ccu-addition-0.2.4-mc1.21.10.jar) | 1.4.188+v251016 | 18 条规则，不含青蛙优化 |

1. 停服，备份存档和 `config/carpet-ccu-addition/`。**从 0.2.3 或更早版本升级，先看[迁移说明](#升级与回退)。**
2. 使用 Java 21、[Fabric Loader](https://fabricmc.net/) 和匹配游戏版本的 [Carpet](https://github.com/gnembon/fabric-carpet)。把对应的一个 JAR 放进服务端 `mods/`，移走旧版 CCU。
3. 开服后用管理员账号执行 `/carpet list CCU`。假人档案预加载和重连恢复骑乘默认开启，农场优化、区块加载器、透明方块和 OneBot 默认关闭。

## 快速上手

| 想做什么 | 命令 | 前提 |
| --- | --- | --- |
| 让密集青蛙只定点捕食 | `/carpet frogFarmOptimization ai` | 仅 1.21.11，见下方触发条件 |
| 把假人 bot1 的额外加载半径设为 16 区块 | `/player bot1 load 16` | bot1 在线 |
| 让 bot_1 到 bot_45 每 5 刻攻击一次 | `/playerManager batch bot 1 45 attack interval 5` | 安装 [Carpet Org Addition](https://github.com/fcsailboat/Carpet-Org-Addition) |
| 用普通矿车和探测铁轨加载区块 | `/carpet minecartChunkLoader true` | 使用默认矿车与铁轨类型 |
| 临时加载 3×3 区块 | `/carpet namedItemChunkLoader true` | 丢出改名为「区块加载器」的物品 |

直接改规则只对本次运行生效。要为当前存档保存设置，用 `/carpet setDefault <规则名> <值>`。用 `/carpet removeDefault <规则名>` 移除已保存的设置。

## 蛙明灯农场（仅 1.21.11）

**第一只小岩浆怪由青蛙按原版方式捕食。** 每只青蛙独立判断，必须同时满足以下条件才进入优化。

- **吃过**。这只青蛙在最近 6000 个游戏刻内成功吞食过最小号岩浆怪。20 TPS 下约为 5 分钟。吃史莱姆、出舌落空、其他青蛙吃到都不算。
- **够密集**。以这只青蛙为中心，半径 8 格的球内至少有 5 只其他活青蛙，连自己共 6 只。带 `NoAI` 的青蛙只参与计数。

| `frogFarmOptimization` | 适用场景 | 行为 |
| --- | --- | --- |
| `off`（默认） | 普通生存、繁殖、调试 | 保留原版行为，仍记录成功吞食的时间 |
| `ai` | 依赖水流、碰撞或重力的农场 | 跳过普通 AI，保留物理和环境伤害 |
| `freeze` | 青蛙位置固定的农场 | 再跳过常规实体刻，仍处理定点捕食、直接受击和死亡 |

两档都不会寻路、追逐、恐慌逃跑、吃史莱姆或主动繁殖。把小岩浆怪送到距青蛙 **小于 1.75 格**、视线无遮挡的位置。每 8 刻扫描一次，快速穿过的猎物可能漏掉。拉取、伤害和蛙明灯掉落沿用原版吞食流程。

每次吞食刷新计时。到期恢复原版行为，邻蛙数量每 20 刻复查。进食时间随青蛙存档，区块卸载时世界时间继续推进，停服期间暂停。升级后没有记录的青蛙要先吃一次。

> [!CAUTION]
> `freeze` 下即使拆掉脚下方块，青蛙也可能悬空。重力、水流、火焰和状态效果不再正常推进。改造农场前先执行 `/carpet frogFarmOptimization off`。

## 假人管理

用 `/carpet list CCU_fake_player` 查看相关规则。两个命令权限默认均为 `ops`，也可设为 `true`、`false` 或权限等级 `0` 至 `4`。

| 规则 | 默认值 | 行为 |
| --- | --- | --- |
| `fakePlayerSpawnPreload` | `true` | 后台解析 UUID 和皮肤，耗时较长时显示进度，避免同名重复预加载 |
| `fakePlayerRejoinKeepRiding` | `true` | 在重连或驻留恢复时寻找原载具，最多等待 15 秒，距离上限 8 格 |
| `commandBatchPlayerAction` | `ops` | 为 Carpet Org 的批量命令补充 Carpet 动作，支持 Tab 补全 |
| `commandPlayerLoadRange` | `ops` | 单独给假人增加加载范围，半径 1–32 区块，不能缩小服务器原有加载范围 |

**骑乘恢复**支持 [Carpet TIS Addition](https://github.com/Fallen-Breath/fabric-carpet-tis-addition) 的 `/player bot1 rejoin` 和 [GugleCarpetAddition](https://github.com/Gu-ZT/gugle-carpet-addition) 的 `fakePlayerResident`。只回到已有载具，不会复制矿车。普通 `/player bot1 spawn` 仍在命令位置下车。

**批量操作**按前缀和编号选取，单次编号跨度最多 10000。`all` 或 `*` 表示全部假人。下面的三条命令依次让一组假人持续右键、朝北看、停止动作。

```mcfunction
/playerManager batch bot 1 45 use continuous
/playerManager batch bot 1 45 look north
/playerManager batch bot 1 45 stop
```

**加载半径**用 `/player bot1 load` 查询，用 `/player bot1 load default` 恢复默认。设置保存在 `config/carpet-ccu-addition/load-range.json`。移动或下线后，旧位置的加载票最多再保留 300 刻。

## 区块加载器

### 矿车

用 `/carpet list CCU_minecart` 查看配置。先选类型和范围，再开启总开关。以默认半径 3 为例，矿车所在区块和周围共 7×7 区块获得实体刻。

| 规则 | 默认值 | 用途 |
| --- | --- | --- |
| `minecartChunkLoader` | `false` | 开启矿车加载 |
| `minecartLoaderTypes` | `minecart` | 单选一种原版矿车，如 `hopper_minecart` |
| `minecartLoaderRails` | `detector_rail` | 单选探测、普通、动力或激活铁轨 |
| `minecartLoaderRange` | `3` | 半径 1–32 区块，覆盖面积随半径平方增长 |
| `minecartScanInterval` | `100` | 全量扫描间隔 1–1200 刻。间隔太长可能漏掉短暂停车 |

每 100 刻另外核实已知矿车并续票。已登记的矿车支持活塞推动期间的加载和重启后恢复。离轨宽限最多 100 刻，矿车移除后停止续票，已有票按期限失效。

### 掉落物

`namedItemChunkLoader` 默认关闭。开启后，物品的自定义名称必须与 `namedItemChunkLoaderName` 完全相同，默认为 `区块加载器`，区分大小写。每 100 刻检查一次，全服最多处理 256 个，重启后不会主动加载掉落物所在区块。

中心 3×3 区块运行实体刻。物品被捡起或自然消失后不再续票，已有票最多再保留 300 刻。其他加载来源仍可能让区块继续运行。

## 透明试炼方块（实验性）

`betaTransparentNightmarishBlock` 可选 `false`（默认）、`trial`（宝库、不祥宝库和试炼刷怪笼）、`amethyst`（紫水晶母岩）或 `both`（全部）。

生效的方块抗爆、不可破坏、不导电。非玩家实体可以穿过，玩家和假人仍有碰撞。活塞推过时方块会暂时消失，位置空出并稳定后按原状态复原。失败记录会保留重试。**任意非关闭模式都会暂停紫水晶芽生长。** 请先在存档副本上验证机器。详见[复原机制](docs/rules.md#复原细节)。

## OneBot v11

为 NapCat 等客户端提供反向 WebSocket 服务端和群消息接口。默认不会连接 QQ 群或自动转发游戏聊天。

1. 在服务端设置环境变量 `CCU_ONEBOT_TOKEN`，或把令牌写入仅服务端可读的 `config/carpet-ccu-addition/onebot-token.txt`。环境变量优先，缺少令牌时不会监听。
2. 将客户端反向 WebSocket 地址指向 `ws://<服务器地址>:8765/`，设置相同的 Bearer 令牌。服务监听所有网卡，请限制可访问该端口的来源。
3. 执行 `/carpet oneBotWsEnabled true`。修改令牌文件后执行 `/reload`，修改环境变量后重启服务端。

| 规则 | 默认值 | 用途 |
| --- | --- | --- |
| `oneBotWsEnabled` | `false` | 监听开关 |
| `oneBotWsPort` | `8765` | 监听端口 |
| `oneBotTestGroup` | `0` | 设为目标群号后，客户端连接时会向该群发送测试消息。0 表示关闭 |
| `oneBotTestMessage` | `【Carpet CCU】OneBot WebSocket 服务端已连接 ✔` | 连接测试内容 |
| `oneBotTestTodo` | `false` | 将测试消息设为群待办，需要客户端支持 `set_group_todo` |

## 升级与回退

从 0.2.4-beta.1 或 beta.2 升级，保留同一存档和配置，替换对应版本的 JAR。已完成迁移的文件无需再次复制。

从 0.2.3、基于它的 frog 测试包或更早版本升级，请在停服备份后检查两项变化。

1. **按世界保存的记录**。旧目录 `config/carpet-ccu-addition/` 中的 `minecart-anchors.json` 与 `nightmarish-blocks.json` 可能混有多个世界的坐标。确认所属世界后再复制到 `<存档>/data/carpet-ccu-addition/`。已有同名文件时先核对内容，不要直接覆盖。新版不会自动导入。
2. **OneBot 令牌**。如果使用过 `oneBotWsToken`，请作废旧令牌，并从存档的 `carpet.conf` 删除该行。按照上方步骤配置新令牌，同时更新客户端。

回退时一起恢复旧 JAR、存档和配置备份。排查问题时可临时打开 `/carpet debugLog true`，默认值为 `false`。提交日志前请移除令牌、群号和其他隐私信息。

## 构建与测试

使用 JDK 21。在 Windows 上将 `./gradlew` 换为 `.\gradlew.bat`。普通构建运行单元测试，成品位于 `build/libs/`。

```sh
./gradlew buildAndGather
./gradlew -I versions/1.21.11/gametest.gradle :1.21.11:runServer
```

第二条命令运行 1.21.11 的蛙明灯 GameTest。游戏测试依赖仅用于该次运行。开发时请参阅[项目约定](docs/reference-notes.md)和[规则说明](docs/rules.md)。

[MIT 许可证](LICENSE)
