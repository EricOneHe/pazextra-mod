# Plants & Zombies Extra: Random Gifts

[English](../README.md) | **简体中文** | [日本語](README.ja.md)

[Plants & Zombies](https://modrinth.com/mod/plants-and-zombies) 的 Fabric 扩展模组。

每位玩家进入世界时会获得一个**随机阳光礼盒**。使用礼盒消耗阳光（`plantz:sun`），随机抽取 Plants & Zombies 模组或 Minecraft 原版的物品作为奖励。

## 概要

Plants & Zombies Extra: Random Gifts 是 Plants & Zombies 的一个轻量 Fabric 扩展模组。玩家进入世界时会自动获得一个随机阳光礼盒（`pazextra:random_gift`）；右键使用会消耗 10 个阳光（`plantz:sun`，可通过游戏规则 `pazextra:gift_sun_cost` 调整，`0` 为免费），并从 144 种物品中随机获得一件：Plants & Zombies 物品 107 种 + 原版物品 37 种。奖励放进物品栏，背包满时掉落在脚边。礼盒也可以用 8 个阳光围住一个箱子合成。礼盒使用自定义 3D 模型（`gift.glb`）渲染，并配有 128x128 的模组图标。源码分为两个独立的 Gradle 工程：一个对应整个 26.1.x 系列（26.1、26.1.1、26.1.2 共用一个 JAR），一个对应 26.3。模组依赖 Fabric API、Plants & Zombies 与 Java 25，内置英文与简体中文。

## 功能

- **开局发放**：玩家加入世界时，若物品栏里没有礼盒，就自动获得一个随机阳光礼盒（`pazextra:random_gift`）；背包满了会掉落在脚边。
- **随机奖励**：手持礼盒右键使用，消耗阳光并随机获得一件物品。
  - 阳光消耗默认 **10** 个 `plantz:sun`，可通过游戏规则 `pazextra:gift_sun_cost` 调整（例如 `/gamerule pazextra:gift_sun_cost 20`，设为 `0` 则免费）；创建世界界面里也能修改。
  - 奖励池共 **144** 种物品：Plants & Zombies 物品 107 种 + 原版物品 37 种。当前安装的 Plants & Zombies 版本里不存在的条目会在运行时被自动跳过。
  - 奖励放进玩家物品栏；背包已满时掉落在玩家旁边。
- **合成配方**：8 个阳光（`plantz:sun`）围住 1 个箱子（`minecraft:chest`）可合成 1 个随机阳光礼盒；拿到箱子后配方会在配方书中解锁。
- **3D 物品模型**：礼盒外观来自 Blockbench 模型 `Gift.glb`（31 个网格、186 个四边形），由客户端在资源重载时解析并烘焙；GUI、手持与掉落物显示使用标准立体物品的变换。
- **语言**：内置英文（`en_us`）与简体中文（`zh_cn`）。

## 环境要求

| 组件 | 版本 |
|---|---|
| Minecraft | 26.1、26.1.1、26.1.2 或 26.3（26.1 至 26.1.2 共用一个 JAR） |
| Fabric Loader | >= 0.18.4 |
| Java | 25 |
| Fabric API | 对应 Minecraft 版本的任意版本 |
| Plants & Zombies（`plantz`） | 26.1.x 需要 >= 1.5.1，26.3 需要 >= 1.5.2 |

## 安装

1. 为你的 Minecraft 版本安装 Fabric Loader。
2. 把 Fabric API、Plants & Zombies 以及 [Releases 页面](https://github.com/EricOneHe/pazextra-mod/releases/latest)里对应版本的 JAR 放进 `mods` 文件夹。
3. 按游戏版本选择文件：
   - `pazextra-random-gifts-1.1-mc26.1.x.jar` — Minecraft 26.1、26.1.1 或 26.1.2
   - `pazextra-random-gifts-1.1-mc26.3.jar` — Minecraft 26.3

## 游戏规则

| 游戏规则 | 默认值 | 说明 |
|---|---|---|
| `pazextra:gift_sun_cost` | `10` | 每次使用礼盒消耗的 `plantz:sun` 数量；`0` 表示免费。 |

## 从源码构建

需要 **JDK 25** 和 **Gradle 9.8+**（项目使用 Fabric Loom 1.19）。

每个 Minecraft 版本系列都是一个独立的 Gradle 工程：

```bash
cd 26.1.x/1.1      # 或 26.3/1.1
gradle build
```

如果默认 Java 不是 JDK 25，请先把 `JAVA_HOME` 指向 JDK 25。构建产物为 `build/libs/pazextra-random-gifts-1.1.jar`。Windows 下：

```bat
set JAVA_HOME=D:\path\to\jdk-25
gradle.bat build
```

## 仓库结构

```text
26.1.x/1.1/     Minecraft 26.1、26.1.1、26.1.2 的 Gradle 工程（三者共用同一个 JAR）
26.3/1.1/       Minecraft 26.3 的 Gradle 工程
26.1.x/1.0/     上一版本 1.0 的源码
26.3/1.0/       上一版本 1.0 的源码
tools/render_icon.py   从 gift.glb 离线渲染 128x128 模组图标的脚本
READMEs/        其他语言说明（简体中文、日文）
```

每个工程包含：

- `src/main/java/com/ericonhe/pazextra/` — 公共逻辑（`PazExtraMain`、`RandomGiftItem`、`DropHelper`）与客户端渲染（`client/`：`PazExtraClient`、`GiftModel`、`GiftGeometry`、`GiftGlbLoader`、`GiftMaterialHelper`）
- `src/main/resources/assets/pazextra/` — `gltf/gift.glb`、`textures/item/random_gift.png`、`icon.png`、模型与物品定义 JSON、语言文件
- `gradle.properties`、`build.gradle`、`settings.gradle`

## 实现说明

- `PazExtraMain` 注册物品 `pazextra:random_gift` 与游戏规则 `pazextra:gift_sun_cost`，并在玩家加入时发放礼盒。
- `RandomGiftItem` 从玩家物品栏扣除指定数量的 `plantz:sun`，从奖励池随机抽取物品，放入物品栏（或掉落），并发送聊天提示。
- 客户端 `PazExtraClient` 注册 Fabric 的 `ModelLoadingPlugin`：对模型 `pazextra:item/random_gift` 把 JSON 几何替换为 `GiftGlbLoader`（一个精简的 glTF 2.0 二进制读取器）从 `gift.glb` 烘焙出的四边形；显示变换、光照类型、贴图等仍沿用 `minecraft:block/block`。

## 工具

`tools/render_icon.py` 是纯 Python 3 脚本（仅用标准库），可用 `gift.glb` 重新渲染模组图标：

```bash
python tools/render_icon.py
```

它使用与 Minecraft 相同的 GUI 物品变换与光照，覆盖每个版本资源目录下的 `icon.png`。

## 致谢

- 作者：EricOneHe
- Plants & Zombies 作者：joshxviii

## 许可证

MIT
