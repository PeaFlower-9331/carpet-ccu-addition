# Carpet CCU Addition

> [!WARNING]
> **本模组仍处于开发状态。** 部分功能会修改存档内容（如载具、区块加载票、方块复原、假人配置等），
> 使用前请务必**备份存档**，并先在测试世界中验证。

[![License](https://img.shields.io/github/license/PeaFlower-9331/carpet-ccu-addition)](https://github.com/PeaFlower-9331/carpet-ccu-addition/blob/main/LICENSE)
[![GitHub](https://img.shields.io/github/stars/PeaFlower-9331/carpet-ccu-addition?logo=github&label=GitHub)](https://github.com/PeaFlower-9331/carpet-ccu-addition)
[![MC Versions](https://img.shields.io/badge/Minecraft-1.21.10%20%7C%201.21.11-00AF5C)](https://github.com/PeaFlower-9331/carpet-ccu-addition)

**中文** | [English](README_en.md)

一个 [Carpet Mod](https://github.com/gnembon/fabric-carpet) 的附属，围绕**假人**与**区块加载**提供几项服务端功能。

默认配置下不会改变任何原版行为，所有功能都由规则开关控制。

## 依赖

| 名称 | 类型 | 链接 |
| --- | --- | --- |
| Carpet Mod | 必需 | https://github.com/gnembon/fabric-carpet |
| Fabric Loader | 必需 | https://fabricmc.net/ |
| Carpet Org Addition | 可选（`batch action` 需要） | https://github.com/fcsailboat/Carpet-Org-Addition |
| Carpet TIS Addition | 可选（`rejoin` 命令与保留载具需要） | https://github.com/Fallen-Breath/fabric-carpet-tis-addition |
| GugleCarpetAddition | 可选（假人驻留 `fakePlayerResident` 配合保留载具） | https://github.com/Gu-ZT/gugle-carpet-addition |

## 支持版本

| Minecraft | 状态 |
| --- | --- |
| 1.21.11 | 主目标版本 |
| 1.21.10 | 同步构建 |

## 版本号

版本号遵循 `X.Y.Z`，同一版本内按三档推进：

| 渠道 | 版本格式 | 示例 | Git tag | GitHub Release |
| --- | --- | --- | --- | --- |
| 测试版 | `X.Y.Z-beta.N` | `0.1.0-beta14` | `v0.1.0-beta14` | 发布仓库（Pre-release） |
| 预览版 | `X.Y.Z-rc.N` | `0.1.0-rc.1` | `v0.1.0-rc.1` | 发布仓库（Pre-release） |
| 正式版 | `X.Y.Z` | `0.1.0` | `v0.1.0` | 主仓库 + 发布仓库（Latest） |

- 同一 `X.Y.Z` 依次经过测试版 → 预览版 → 正式版；正式版发布后再有改动升 `Z`
  （新增功能可升 `Y`），测试版从 `-beta.1` 重新计数。
- 测试版与预览版都可能改行为；正式版之间只修 bug、做兼容，不改规则名与含义。
- `*-rc.N` 即 release candidate（预览版），与测试版一样在发布仓库标为 Pre-release。

## 下载

- **正式版**：[主仓库 Releases](https://github.com/PeaFlower-9331/carpet-ccu-addition/releases)
- **全部版本**（测试版 / 预览版 / 正式版）：[carpet-ccu-addition-releases](https://github.com/PeaFlower-9331/carpet-ccu-addition-releases/releases)

主仓库的 Releases 只保留正式版；测试版与预览版只在主仓库打 tag，安装包统一发在发布仓库，正式版也会同步一份过去。

## 规则

规则全部挂在 Carpet 主设置管理器下，用 `/carpet <规则名> <值>` 读写；分类为 `CCU`，子分类为 `假人`（`CCU_fake_player`）与 `矿车`（`CCU_minecart`）。

```bash
/carpet list CCU                 # 本模组全部规则
/carpet list CCU_fake_player     # 假人相关
/carpet list CCU_minecart        # 矿车加载器
```

| 规则 | 类型 | 默认值 | 分类 | 说明 |
| --- | --- | --- | --- | --- |
| `fakePlayerSpawnPreload` | boolean | `true` | CCU / 假人 | `/player <名字> spawn` 时先异步预加载档案再召唤，速度慢时在快捷栏上方显示进度 |
| `fakePlayerRejoinKeepRiding` | boolean | `true` | CCU / 假人 | 假人重新上线（TIS `rejoin` / GCA 假人驻留）后回到原来乘坐的载具 |
| `commandBatchPlayerAction` | string | `"ops"` | CCU / 假人 / command | 批量假人动作命令的可用级别，取值同 `commandPlayer` |
| `commandPlayerLoadRange` | string | `"ops"` | CCU / 假人 / command | 加载范围命令的可用级别，取值同 `commandPlayer` |
| `minecartChunkLoader` | boolean | `false` | CCU / 矿车 | 矿车加载器总开关 |
| `minecartLoaderTypes` | 预设 | `minecart` | CCU / 矿车 | 触发加载的矿车种类（单选，原版七种之一） |
| `minecartLoaderRails` | 预设 | `detector_rail` | CCU / 矿车 | 触发加载的铁轨种类（单选，原版四种之一） |
| `minecartLoaderRange` | int | `3` | CCU / 矿车 | 矿车周围保持加载的区块半径（1–32） |
| `minecartScanInterval` | int | `100` | CCU / 矿车 | 扫描间隔（刻）：判定铁轨、续票、发现新车都在这一轮 |
| `namedItemChunkLoader` | boolean | `false` | CCU | 名字为「区块加载器」的掉落物充当加载器（3×3 实体刻，5 分钟后消失） |
| `namedItemChunkLoaderName` | string | `"区块加载器"` | CCU | 掉落物要重命名成什么名字才算加载器 |
| `betaTransparentNightmarishBlock` | 预设 | `false` | CCU | 透明试炼方块（beta）：宝库/刷怪笼/紫水晶母岩变幽灵方块 |
| `debugLog` | boolean | `false` | CCU | 输出详细生命周期日志，便于排查 |

## 命令

命令都并入 Carpet / Carpet Org Addition 原有的命令树，本模组不注册独立命令。

### 批量假人动作

需要 Carpet Org Addition。`/player` 的每个动作都挂成它自带 `spawn` / `kill` / `drop` 的兄弟子命令：

```
/playerManager batch <前缀> <起始> <结束> <动作> [动作参数...]
```

```bash
/playerManager batch bot 1 45 use continuous      # 批量连续右键
/playerManager batch bot 1 45 attack interval 5  # 每 5 刻攻击一次
/playerManager batch bot 1 45 look north          # 批量转向
/playerManager batch all 1 1 stop                 # 全部停下
```

动作名与参数都有 Tab 补全，节点直接从 `/player` 命令树复制，Carpet 新增动作会自动出现。
目标写法与 Carpet Org 一致：`batch bot 1 45` 对应 `bot_1` … `bot_45`。
一次最多 10000 个编号，区间写得过大时命令会直接拒绝，避免把主线程卡住。

### 假人上线后保留载具

`rejoin` 命令由 Carpet TIS Addition 提供，假人驻留由 GugleCarpetAddition 的 `fakePlayerResident` 提供；
本模组只补规则：假人在这些情况下重新上线时**回到原来乘坐的载具**。

```
/player bot1 rejoin
```

对照：

| 命令 | 位置 | 骑乘 |
| --- | --- | --- |
| `/player bot1 spawn` | 命令执行点（Carpet 原版） | 下车 |
| `/player bot1 rejoin` | 存档位置（TIS 提供） | 保留（本模组 `fakePlayerRejoinKeepRiding`） |
| 服务器重启（GCA `fakePlayerResident`） | 存档位置 | 保留（本模组 `fakePlayerRejoinKeepRiding`） |

实现方式：从 playerdata 的 `RootVehicle` 读出载具 UUID，等它的区块加载出来后让假人重新上座；
只上座、不生成载具（不会出现重复矿车），载具必须在 8 格内且最多等 15 秒，
所以 `/player <名字> spawn` 到别处时不会把人拽回老位置。

两个前置 mod 都没装时规则不生效，也不会报错。

### 假人加载范围

```
/player <假人名> load [半径|default]
```

```bash
/player bot1 load            # 查看当前设置
/player bot1 load 10         # 调到 10 区块（只能调大，无法小于服务器视距）
/player bot1 load default    # 恢复默认
```

每 20 刻按假人所在区块强制补票、从不撤票，所以多个假人半径重叠时不会互相把票删掉；
假人移动或下线后，旧位置的票最多 15 秒自动过期。

## 活塞监测器

用 `/pistonmonitor` 命令管理（需要权限等级 2 / OP）：

| 命令 | 作用 |
| --- | --- |
| `/pistonmonitor on` / `off` | 开关监测 |
| `/pistonmonitor status` | 查看开关与选区数量 |
| `/pistonmonitor area add <名字> <x1 y1 z1> <x2 y2 z2> <ew\|ns>` | 添加矩形选区 |
| `/pistonmonitor area remove <名字>` | 删除选区 |
| `/pistonmonitor area list` | 列出所有选区 |
| `/pistonmonitor area direction <名字> <ew\|ns>` | 修改选区的方向轴 |
| `/pistonmonitor threshold <次数>` | 1 刻内推出失败超过该数量时跳过上报（0 = 关闭，默认 0） |
| `/pistonmonitor skipActivePiston <true\|false>` | 屏蔽由已激活活塞 / 活塞头造成的失败（含推动结构里带激活活塞的情况，默认 false） |
| `/pistonmonitor skipNearIronBars <true\|false>` | 失败方块周围 5×5×5 内有铁栏杆时跳过（默认 false） |

监测内容（都只在选区内生效）：

- **粘性活塞**，朝向为选区配置的轴（`ew` = 东/西，`ns` = 南/北），**推出或拉回失败**时上报
- **向下的粘性活塞**，**推出失败**且下方方块是含水方块（`waterlogged=true`）时上报

失败消息会发给在线 OP 并写入控制台，同一个活塞 10 刻内只报一次；
1 刻内推出失败超过阈值（默认 0，即不限制）时整批跳过上报，避免机器被拆时刷屏；开关与选区保存在
`config/carpet-ccu-addition/piston-monitor.json`，重启后保留。

```bash
/pistonmonitor on
/pistonmonitor area add farm 100 -60 100 140 -40 140 ew
/pistonmonitor area list
```

## 透明试炼方块（beta）

把宝库、不祥宝库、试炼刷怪笼、紫水晶母岩变成幽灵方块：抗爆、不可破坏、不导电、非玩家实体可穿过，
活塞推过后会按原状态复原。

```bash
/carpet betaTransparentNightmarishBlock trial    # 宝库 + 不祥宝库 + 试炼刷怪笼
/carpet betaTransparentNightmarishBlock amethyst # 紫水晶母岩
/carpet betaTransparentNightmarishBlock both     # 全部
```

- 玩家（含假人）仍然有碰撞，只有非玩家实体能穿过
- 规则只要不是 `false`，紫水晶芽就停止生长
- 复原最多等 15 分钟，超时落盘，下次开服继续

## 掉落物区块加载器

丢一个重命名成「区块加载器」的掉落物就能当加载器：每 5 秒给周围 3×3 区块挂强加载票（实体刻），
掉落物 5 分钟（6000 刻）后自然消失即停止。

```bash
/carpet namedItemChunkLoader true
```

- 只认名字正好是「区块加载器」的掉落物（可用 `namedItemChunkLoaderName` 改），农场产物不会触发
- 3×3 全部实体刻；紧挨的一圈（5×5 以内）是方块刻，再外一圈（7×7 以内）只加载不刻
- 同时最多 256 个，重启后不保留

## 构建

需要 JDK 21。

```bash
./gradlew buildAndGather     # 构建 settings.json 里登记的所有版本，产物汇总到 build/libs
./gradlew :1.21.11:build     # 只构建单个版本
```

`*-dev.jar` 是开发用（未重映射），**不要**发到服务器。

当前按 `1.21.11-1.4.193` / `1.21.10-1.4.188` 两个 Carpet 版本验证。
部分 mixin 的目标是 Carpet 内部的 lambda 方法名（`lambda$createFake$1/2`），升级 Carpet 后请先跑一次
开发服确认能正常加载假人；不兼容时会在加载 `EntityPlayerMPFake` 时直接报错，而不是悄悄失效。

## 目录结构

```
carpet-ccu-addition/
├── settings.json                    # 登记要构建的 MC 版本
├── settings.gradle                  # 每个版本一个子项目，共用 common.gradle
├── common.gradle                    # Loom / Carpet 依赖 / 打包
├── versions/<mcver>/gradle.properties
└── src/main/
    ├── java/com/ccu/addition/
    │   ├── CcuMod.java              # ModInitializer 入口
    │   ├── CcuServer.java           # CarpetExtension 生命周期
    │   ├── CcuRules.java            # 全部规则字段
    │   ├── CcuRuleRegistrar.java    # 规则注册进 /carpet
    │   ├── command/                 # 并入原生命令树的子命令
    │   ├── feature/                 # 档案预加载 / 加载范围 / 载具恢复 / 矿车加载器
    │   └── mixin/                   # 按目标类分包：entity / command / level / block
    └── resources/assets/carpet-ccu-addition/lang/
```

## 许可证

MIT，见 [LICENSE](LICENSE)。
