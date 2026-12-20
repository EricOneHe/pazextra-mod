# Plants & Zombies Extra: Random Gifts

[English](../README.md) | [简体中文](README.zh-CN.md) | **日本語**

[Plants & Zombies](https://modrinth.com/mod/plants-and-zombies) 向けの Fabric アドオンモッドです。

ワールドに参加すると**ランダム・サン・ギフトボックス**を入手できます。ギフトボックスを使うとサン（`plantz:sun`）を消費し、Plants & Zombies またはバニラ Minecraft のアイテムをランダムに獲得できます。

## 機能

- **参加時にギフトを配布**：プレイヤーがワールドに参加したとき、インベントリにギフトボックスがない場合はランダム・サン・ギフトボックス（`pazextra:random_gift`）を 1 つ付与します。インベントリが満杯の場合は足元にドロップします。
- **ランダム報酬**：ギフトボックスを持って右クリックすると、サンを消費してランダムなアイテムを 1 つ獲得します。
  - 消費するサンは既定で **10** 個（`plantz:sun`）です。ゲームルール `pazextra:gift_sun_cost` で変更できます（例：`/gamerule pazextra:gift_sun_cost 20`、`0` で無料）。ワールド作成画面からも変更できます。
  - 報酬プールは **144 種類**：Plants & Zombies のアイテム 107 種類とバニラのアイテム 37 種類です。インストールされている Plants & Zombies のバージョンに存在しないアイテムは実行時に除外されます。
  - 報酬はプレイヤーのインベントリに入ります。満杯の場合はプレイヤーの近くにドロップします。
- **3D アイテムモデル**：ギフトボックスの外観は Blockbench モデル `Gift.glb`（31 メッシュ、186 クアッド）から描画されます。リソースリロード時にクライアント側で解析・ベイクし、GUI・手持ち・ドロップ時の表示には標準のブロック系アイテムの変換を使用します。
- **言語**：英語（`en_us`）と簡体字中国語（`zh_cn`）を同梱しています。

## 必要条件

| コンポーネント | バージョン |
|---|---|
| Minecraft | 26.1、26.1.1、26.1.2、26.3 のいずれか（対応するビルドを使用） |
| Fabric Loader | >= 0.18.4 |
| Java | 25 |
| Fabric API | 対応する Minecraft バージョン用のもの |
| Plants & Zombies（`plantz`） | Minecraft 26.1.x は >= 1.5.1、Minecraft 26.3 は >= 1.5.2 |

## インストール

1. お使いの Minecraft バージョンに Fabric Loader をインストールします。
2. Fabric API、Plants & Zombies、および [Releases ページ](https://github.com/EricOneHe/pazextra-mod/releases/latest) からダウンロードした対応バージョンの JAR を `mods` フォルダーに入れます。
3. Minecraft のバージョンに合わせてファイルを選びます：
   - `pazextra-random-gifts-1.0-mc26.1.jar` — Minecraft 26.1
   - `pazextra-random-gifts-1.0-mc26.1.1.jar` — Minecraft 26.1.1
   - `pazextra-random-gifts-1.0-mc26.1.2.jar` — Minecraft 26.1.2
   - `pazextra-random-gifts-1.0-mc26.3.jar` — Minecraft 26.3

## ゲームルール

| ゲームルール | 既定値 | 説明 |
|---|---|---|
| `pazextra:gift_sun_cost` | `10` | 1 回の使用で消費する `plantz:sun` の個数。`0` で無料。 |

## ソースからのビルド

**JDK 25** と **Gradle 9.8 以上**が必要です（Fabric Loom 1.19 を使用）。

Minecraft のバージョンごとに独立した Gradle プロジェクトになっています：

```bash
cd 26.1/1.0        # または 26.1.1/1.0、26.1.2/1.0、26.3/1.0
gradle build
```

既定の Java が JDK 25 でない場合は、`JAVA_HOME` を JDK 25 に向けてください。ビルド成果物は `build/libs/pazextra-random-gifts-1.0.jar` です。Windows の場合：

```bat
set JAVA_HOME=D:\path\to\jdk-25
gradle.bat build
```

## リポジトリ構成

```text
26.1/1.0/       Minecraft 26.1 用 Gradle プロジェクト
26.1.1/1.0/     Minecraft 26.1.1 用 Gradle プロジェクト
26.1.2/1.0/     Minecraft 26.1.2 用 Gradle プロジェクト
26.3/1.0/       Minecraft 26.3 用 Gradle プロジェクト
tools/render_icon.py   gift.glb から 128x128 の MOD アイコンをオフライン描画するスクリプト
READMEs/        他言語の README（簡体字中国語、日本語）
```

各プロジェクトの内容：

- `src/main/java/com/ericonhe/pazextra/` — 共通コード（`PazExtraMain`、`RandomGiftItem`、`DropHelper`）とクライアント側描画（`client/`：`PazExtraClient`、`GiftModel`、`GiftGeometry`、`GiftGlbLoader`、`GiftMaterialHelper`）
- `src/main/resources/assets/pazextra/` — `gltf/gift.glb`、`textures/item/random_gift.png`、`icon.png`、モデル・アイテム定義 JSON、言語ファイル
- `gradle.properties`、`build.gradle`、`settings.gradle`

## 仕組み

- `PazExtraMain` がアイテム `pazextra:random_gift` とゲームルール `pazextra:gift_sun_cost` を登録し、参加時にギフトボックスを持っていないプレイヤーへ配布します。
- `RandomGiftItem` がプレイヤーのインベントリから指定個数の `plantz:sun` を消費し、プールから報酬を抽選してインベントリへ追加（満杯ならドロップ）し、チャットで通知します。
- クライアント側では `PazExtraClient` が Fabric の `ModelLoadingPlugin` を登録し、モデル `pazextra:item/random_gift` の JSON ジオメトリを、`GiftGlbLoader`（軽量な glTF 2.0 バイナリリーダー）が `gift.glb` からベイクしたクアッドに差し替えます。表示変換・ライティング種別・テクスチャは `minecraft:block/block` のものをそのまま使います。

## ツール

`tools/render_icon.py` は標準ライブラリだけで動く Python 3 スクリプトで、`gift.glb` から MOD アイコンを再描画します：

```bash
python tools/render_icon.py
```

Minecraft と同じ GUI アイテム変換とライティングを適用し、各バージョンのリソースにある `icon.png` を上書きします。

## クレジット

- 作者：EricOneHe
- Plants & Zombies 作者：joshxviii

## ライセンス

MIT
