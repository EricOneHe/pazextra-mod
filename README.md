# Plants & Zombies Extra: Random Gifts

**English** | [简体中文](READMEs/README.zh-CN.md) | [日本語](READMEs/README.ja.md)

A Fabric add-on mod for [Plants & Zombies](https://modrinth.com/mod/plants-and-zombies).

Every player receives a **Random Sun Gift Box** on join. Use the box to spend sun (`plantz:sun`) and roll a random prize from the Plants & Zombies mod or vanilla Minecraft.

## Summary

Plants & Zombies Extra: Random Gifts is a small Fabric add-on for Plants & Zombies. On joining a world, every player gets a Random Sun Gift Box (`pazextra:random_gift`). Using the box spends 10 sun (`plantz:sun`, adjustable via the gamerule `pazextra:gift_sun_cost`, `0` = free) and grants one random item from a pool of 144: 107 items from Plants & Zombies and 37 vanilla items. Rewards go to the inventory, or drop at the player's feet when it is full. The box can also be crafted from 8 sun around a chest. The gift box is drawn with a custom 3D model (`gift.glb`) and has a matching 128x128 mod icon. The source is split into two self-contained Gradle projects: one for the whole 26.1.x series (26.1, 26.1.1 and 26.1.2, which share one JAR) and one for 26.3. The mod requires Fabric API, Plants & Zombies and Java 25, and includes English and Simplified Chinese translations.

## Features

- **Gift on join**: when a player joins the world and has no gift box in their inventory, one Random Sun Gift Box (`pazextra:random_gift`) is added; if the inventory is full it is dropped at the player's feet.
- **Random reward**: right-click while holding the gift box to spend sun and receive a random item.
  - The sun cost defaults to **10** `plantz:sun` items. Change it with the gamerule `pazextra:gift_sun_cost` (for example `/gamerule pazextra:gift_sun_cost 20`; `0` makes it free). It can also be edited in the world creation screen.
  - Rewards come from a pool of **144 items**: 107 Plants & Zombies items plus 37 vanilla items. Entries that do not exist in the installed Plants & Zombies version are skipped at runtime.
  - Rewards are placed in the player's inventory; if the inventory is full the reward is dropped next to the player.
- **Crafting recipe**: 8 sun (`plantz:sun`) around a chest (`minecraft:chest`) craft one Random Sun Gift Box; the recipe unlocks in the recipe book once you have a chest.
- **3D item model**: the gift box is drawn from the Blockbench model `Gift.glb` (31 meshes, 186 quads), parsed and baked at resource reload time by the client code. GUI, held and dropped-item views use the standard block-item display transforms.
- **Languages**: English (`en_us`) and Simplified Chinese (`zh_cn`) are included.

## Requirements

| Component | Version |
|---|---|
| Minecraft | 26.1, 26.1.1, 26.1.2 or 26.3 (26.1 to 26.1.2 share one JAR) |
| Fabric Loader | >= 0.18.4 |
| Java | 25 |
| Fabric API | any version for the matching Minecraft version |
| Plants & Zombies (`plantz`) | >= 1.5.1 for Minecraft 26.1.x, >= 1.5.2 for Minecraft 26.3 |

## Installation

1. Install Fabric Loader for your Minecraft version.
2. Put Fabric API, Plants & Zombies and the matching JAR from the [Releases page](https://github.com/EricOneHe/pazextra-mod/releases/latest) into your `mods` folder.
3. Choose the file for your Minecraft version:
   - `pazextra-random-gifts-1.1-mc26.1.x.jar` — Minecraft 26.1, 26.1.1 or 26.1.2
   - `pazextra-random-gifts-1.1-mc26.3.jar` — Minecraft 26.3

## Gamerules

| Gamerule | Default | Description |
|---|---|---|
| `pazextra:gift_sun_cost` | `10` | Number of `plantz:sun` items spent per use. `0` = free. |

## Building from source

Requirements: **JDK 25** and **Gradle 9.8+** (the project uses Fabric Loom 1.19).

Each Minecraft version family is a self-contained Gradle project:

```bash
cd 26.1.x/1.1      # or 26.3/1.1
gradle build
```

Set `JAVA_HOME` to a JDK 25 installation if it is not the default. The JAR is written to `build/libs/pazextra-random-gifts-1.1.jar`. On Windows:

```bat
set JAVA_HOME=D:\path\to\jdk-25
gradle.bat build
```

## Repository layout

```text
26.1.x/1.1/     Gradle project for Minecraft 26.1, 26.1.1 and 26.1.2 (one JAR for all three)
26.3/1.1/       Gradle project for Minecraft 26.3
26.1.x/1.0/     Source of the previous version 1.0
26.3/1.0/       Source of the previous version 1.0
tools/render_icon.py   Offline renderer that draws the 128x128 mod icon from gift.glb
READMEs/        Translations (Simplified Chinese, Japanese)
```

Each project contains:

- `src/main/java/com/ericonhe/pazextra/` — common code (`PazExtraMain`, `RandomGiftItem`, `DropHelper`) and client rendering (`client/`: `PazExtraClient`, `GiftModel`, `GiftGeometry`, `GiftGlbLoader`, `GiftMaterialHelper`)
- `src/main/resources/assets/pazextra/` — `gltf/gift.glb`, `textures/item/random_gift.png`, `icon.png`, model and item definition JSON, language files
- `gradle.properties`, `build.gradle`, `settings.gradle`

## How it works

- `PazExtraMain` registers the item `pazextra:random_gift` and the gamerule `pazextra:gift_sun_cost`, and gives a gift box to joining players who do not have one.
- `RandomGiftItem` removes the configured number of `plantz:sun` from the player's inventory, rolls a reward from the pool, adds it to the inventory (or drops it) and shows a chat message.
- On the client, `PazExtraClient` registers a Fabric `ModelLoadingPlugin`; for the model `pazextra:item/random_gift` it swaps the JSON geometry for quads built from `gift.glb` by `GiftGlbLoader` (a small glTF 2.0 binary reader). Everything else (display transforms, lighting type, textures) is kept from `minecraft:block/block`.

## Tools

`tools/render_icon.py` is a plain Python 3 script (standard library only) that re-renders the mod icon from `gift.glb`:

```bash
python tools/render_icon.py
```

It applies the same GUI item transform and lighting as Minecraft, and overwrites `icon.png` in each version's resources.

## Credits

- Author: EricOneHe
- Plants & Zombies by joshxviii

## License

MIT
