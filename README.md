<div align="center">

<img src=".github/assets/me_logo.png" alt="MoveEarth Logo" width="160" />

# MoveEarth-Addtional

**国を興し、工場で作った物資を運び、仲間と領土を守る。**

Lunarの物理移動体とTaCZの戦闘を、<br>国家運営・攻城戦・工業・物流に組み込んだMOD

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?logo=minecraft&logoColor=white)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1.238-E6A756)
![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Version](https://img.shields.io/badge/Version-3.3.0-informational)
[![Discord](https://img.shields.io/badge/Community-Discord-5865F2?logo=discord&logoColor=white)](https://discord.gg/QNquTTTdZh)

</div>

---

> [!NOTE]
> 既存の環境やセーブデータとの互換性を保つため、プロジェクト名とMOD IDには意図的に `Addtional` という綴りを使っています。

MoveEarth-Addtional は Minecraft 1.21.1 (NeoForge) 向けの大規模マルチプレイ用MODです。国を作ったら、仲間と役割を決めて工業や交易を進めます。車両や貨物は独自の物理エンジンLunarで動きます。攻城戦ではTaCZを使って戦えます。

`v4.0` ブランチは開発中です。最新の変更は [変更履歴](changelog.md) を参照してください。

**目次**

[主なシステム](#主なシステム) ・ [動作環境](#動作環境) ・ [配布物と導入方法](#配布物と導入方法)

[主な設定ファイル](#主な設定ファイル) ・ [開発環境](#開発環境) ・ [ドキュメントポータル](#ドキュメントポータル)

[コントリビューション・ライセンス](#コントリビューションライセンス)

---

## 主なシステム

```mermaid
graph TD
    subgraph Core ["MoveEarth-Addtional (Core Engine)"]
        S2["国家・領土・維持費 (S2 Territory)"]
        Siege["補強・攻城戦・捕虜 (Siege & Sabotage)"]
        Econ["市場ステーション・TC通貨 (Market & Jobs)"]
        Vehicles["車両コア・移動体保護 (Vehicle Cores)"]
        Discord["JDA Discord Bot (防衛アラート・通知)"]
    end

    subgraph Industry ["工業・兵器連携"]
        TaCZ["TaCZ (戦術銃撃戦・弾薬)"]
    end

    subgraph Mobility ["移動体・物理演算"]
        Lunar["Lunar (物理挙動・移動体)"]
    end

    subgraph Survival ["過酷環境・戦闘"]
        Cold["Cold Sweat (体温・極地適応)"]
        Revive["PlayerRevive (ダウン・護送)"]
        Jade["Jade / EMI (HUD・レシピ情報)"]
    end

    Industry --> Core
    Mobility --> Vehicles
    Survival --> Core
    Core --> Discord
```

### 🏛️ 国家・領土システム (Nation & Territory)
- **建国と組織運営**: 国を作り、役職の階層と権限を設定できます。国民の招待や加入申請も管理できます。
- **領土コアと密閉保護 (Enclosure Seal)**: 領土ごとにコアを設置します。防壁ブロックなどでコアを完全に囲んでいる間は「密閉保護（無敵）」が続きます。
- **24時間領土維持費**: 領土の規模に応じて国庫から維持費が自動で引かれます。残高が足りないと、領土の保護を失ったり、領土を放棄することになったりするおそれがあります。
- **外交と戦争**: 宣戦布告、停戦条約の締結、無条件降伏、賠償金の交渉などを行えます。
- **2ペインGUI**: `N` キーまたは `/nation` で国家のダッシュボードを開けます。画面はMoveEarthUiのデザインで統一しています。

### ⚔️ 攻城戦・防壁補強・捕虜 (Siege, Reinforcement & Prisoner)
- **溶接機による段階的補強**: 専用の溶接機（Welding Tool）を使い、ブロックを木材から鉄、耐爆複合装甲へと段階的に強化。段階ごとに異なるHPと耐爆特性が付与されます。
- **リアルタイム攻城戦**: 領土攻撃の告知、補強防壁、攻城時間と陥落を管理します。
- **コア破壊工作 (Sabotage) と陥落**: 防壁を破り敵コアへ侵入して工作を完了させることで、領土を制圧・陥落。
- **ダウン・捕虜護送・収監**: 戦闘でダウンした敵兵を拘束・護送して牢獄に収監。味方による護送中の救出や、講和での捕虜返還をめぐる駆け引きが発生。
- **主権復興クエスト (Recovery Dispatch)**: 敗北国が主権を取り戻すための復興ミッション群を実装。
- **交戦タイマー (Combat Tag)**: 交戦の残り時間をBossbarに表示します。時間内にログアウトするとその場で即死し、所持品をドロップします。

### 🚢 移動体・車両コア・兵器連携 (Vehicles & Weaponry)
- **車両コア**　造船所で建造したLunar船体に国家の車両コアを登録し、所有権や補強を管理します。
- **移動体と物流**　バニラのレッドストーンで履帯を駆動し、リードで採掘貨物を車両につないで運べます。

### 📈 リアル物流経済・市場ステーション・職業 (Market & Trade Credit)
- **独自台帳通貨 Trade Credit (TC)**: ゲーム内の取引には独自の台帳で管理する通貨を使います。外部の通貨MODは不要です。
- **物理市場ステーション (Market Station)**: 各国に市場ステーションを設置します。離れた場所からでも注文できます。商品の納品、代金の預託、現物の受け取りには自国のステーションまで行く必要があります。
- **職業システム (Jobs)**: 採掘・農業・軍事などの職業活動によって経験値と TC を獲得し、国家経済へ還元。職業収入と収穫祭・資源発見の報酬は、国家に所属し放置していないプレイヤーだけが対象です。

### ❄️ 過酷環境・レイド・PvPアリーナ (Cold Sweat, Raids & PvP)
- **Cold Sweat 極地サバイバル**: 極寒・極熱環境の温度HUDと、防寒対策を案内するバニラ進捗。
- **物資集積所 (Warehouse) レイド**: 各地に点在するNPC守備隊の拠点を攻略し、高価値な工業資材を強奪するPvEコンテンツ。
- **飛行船レイド (Airship Raid)**: 突如上空に来襲する敵飛行船部隊との迎撃戦闘。
- **専用PvPアリーナ**: 領土戦とは独立した競技用アリーナ（`/pvp`）。ロードアウト選択とマップ投票に対応。

### 🤖 Discord Bot・サーバー運用統合 (Discord & Operations)
- **JDA内蔵Bot**: 開戦、コア被弾、陥落などを国家チャンネルに通知します。外部プラグインなしで緊急メンション、アカウント連携、スラッシュコマンド（`/moveearth setup` 等）を使えます。
- **サーバー開放時間**: 毎日 19:00〜23:00（日本時間）だけ開放。時間外はログインできず、23:00 になると全員が切断されます。Siege・停戦・捕虜などのタイマーは開放時間中だけ進みます。
- **近接チャット**: 同じディメンションの100ブロック以内にだけ届く、所属国家表示付きのチャット。国家チャットはなく、個別の相手には `/msg` を使います。
- **Web Analytics & Anti-ESP**: プレイヤー行動分析と負荷・不正対策。

---

## 動作環境

| 項目 | バージョン |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.238（依存定義: 21以上） |
| Java | 21 |
| MoveEarth-Addtional | 4.0.0-dev.56-assembler |

### 必須MOD

Lunarはサーバー用・クライアント用の配布JARに同梱されています。この開発版は新規ワールド向けです。

クライアントおよび専用サーバーの両方に、同一バージョンの MoveEarth-Addtional と以下の必須MODを導入してください。

| MOD | 推奨バージョン | 役割 |
|---|---|---|
| **TaCZ** | 本家1.2.0 beta（1.21.1 NeoForge）以上 | 銃火器・弾薬・戦術戦闘 |

> [!TIP]
> - **通貨**: 国庫、維持費、取引所には MoveEarth 独自の **Trade Credit (TC)** 台帳を使用します。Lightman's Currency への依存は完全に撤去されており、不要です。
> - **チャット**: MoveEarth が近距離（既定100ブロック）・国家表示付きの独自チャットを内包しているため、Localized Chat などの別MODは導入不要です。

### 任意連携MOD

| MOD | 追加される連携機能 |
|---|---|
| **Mekanism・Mekanism Generators** | 導入時にレシピ、放射線、MekaSuitを調整 |
| **PlayerRevive** | 戦闘不能時のダウン、救助、敵兵の護送・捕虜収監連携 |
| **Cold Sweat** (2.4以上) | 極寒・極熱環境アラートHUD、防寒対策のバニラ進捗 |
| **Jade** (15.1.0以上) | 補強ブロックの段階・現在HP・密閉状態のHUD表示 |
| **EMI** (1.1.24以上) | 倉庫報酬・工業レシピの閲覧とレシピツリー |
| **Farmer's Delight** (1.3.3以上) | 農業・調理行動のJobs経験値連携 |
| **Curios** (9.5.1以上) | 特殊装備スロットの連携 |

TaCZの一人称腕描画中は、Mekaスーツによる腕モデルの置換・ポーズ初期化を抑止します。
銃を構えている間の腕はプレイヤースキン表示となり、Mekaスーツの腕装甲は表示しません。
通常の手持ちアイテム・素手・三人称のMekaスーツ描画と、装備性能は変更しません。
描画コンテキストの単体テストとビルドは実施済みですが、ゲーム内の見た目は未検証です。

### 併用できないMOD

PvPの公平性のため、地図・ミニマップはmodpackに含まれる **Map Atlases** だけを使います。
次のMODと同時に導入するとゲームが起動しません（`neoforge.mods.toml` の `incompatible` 宣言）。

Xaero's Minimap（Fair-Play版を含む）、Xaero's World Map、JourneyMap、VoxelMap、FTB Chunks、
Antique Atlas、Immersive Minimaps、Oaks Minimap、Project Minimap HUD

クライアント側の宣言なので、jarを改変されると防げません。うっかり導入の防止と意思表示のためのものです。

---

## 配布物と導入方法

### 配布JARの選び方

ビルドによって生成される2種類の成果物を使い分けてください。

| 成果物名 | 導入先 | 内容 |
|---|---|---|
| `moveearth_addtional-<version>-player.jar` | **プレイヤーの `mods/`** | クライアント用JAR。Discord Bot本体やサーバー専用地形データを除外した軽量構成。 |
| `moveearth_addtional-<version>-server.jar` | **専用サーバーの `mods/`** | サーバー用JAR。内蔵 Discord Bot ランタイム（JDA）や地形生成データを含む完全版。 |

- **同時更新**: クライアントとサーバーで必ず同一バージョンの JAR を使用してください。
- どちらの配布 JAR にも Lunar を同梱しています。NeoForge の MOD 一覧には Lunar（`moveearth_physics_probe`）が表示されます。以前の単体版 Lunar が入っている場合は、同梱版への更新時に単体 JAR を外してください。
- Discord RPC（クライアント側）および JDA（サーバー側）は MOD 内部に組み込まれているため、外部ライブラリを追加導入する必要はありません。

### 専用サーバーのセットアップ手順

1. Java 21 対応の Minecraft 1.21.1 / NeoForge 専用サーバー環境を構築します。
2. `moveearth_addtional-<version>-server.jar` および必須MODを `mods/` へ配置します。
3. サーバーを一度起動して設定ファイルを自動生成させ、必要に応じて編集後に再起動します。

> [!IMPORTANT]
> 新規ワールドでは標準プリセットで空島が生成されます。外部の地形タイルや Python の事前処理は不要です。旧大陸の `map_field` を参照するワールドやデータパックは読み込めません。

---

## 主な設定ファイル

設定ファイルは、誰が持つものかでフォルダを分けています。modpack では **`config/moveearth/` を配布しない** のが原則です。既定値はコードに入っています。

| 置き場所 | 持ち主 | modpack での扱い |
|---|---|---|
| `config/moveearth/client/` | 各プレイヤーの個人設定（MOD一覧の「設定」画面で変更） | 配布しない |
| `config/moveearth/server/` | 専用サーバーの運用設定。秘密情報を含む | 配布しない |
| `<ワールド>/serverconfig/moveearth/` | ゲームのルールとバランス。サーバーから全員に同期される | 既定値を変える場合だけ `defaultconfigs/moveearth/` に置く |

旧版のファイル名（`moveearth_addtional-*.toml`、`moveearth_analytics.properties`）が残っている場合は、起動時に上の場所へ自動で移動します。新しい場所に同名のファイルがある場合は移動せず、旧ファイルをそのまま残します。

**個人設定**（`config/moveearth/client/`）

| ファイル | 内容 |
|---|---|
| `startup.toml` | 初回セットアップの完了状態、動きを減らす |
| `display.toml` | HUDの表示、重撃シールドのフラッシュ、死亡画面、実況・通知の音量 |
| `scope-pip.toml` | PiPスコープの有効化、レンズ解像度・補間・更新頻度、最低倍率 |
| `upscale.toml` | アンチエイリアス（SMAA）とアップスケーリング（FSR 1.0）のモード・品質・エッジ検出・シャープネス |

**専用サーバーの運用**（`config/moveearth/server/`）

| ファイル | 内容 |
|---|---|
| `discord.toml` | Discord Bot のトークン、チャンネルID連携、通知設定 |
| `analytics.properties` | 分析システムの設定と Web API の認証 |

**ルールとバランス**（`serverconfig/moveearth/`）

| ファイル | 内容 |
|---|---|
| `s2-territory.toml` | 国家設立コスト、領土サイズ、防壁補強HP、維持費周期、Siegeルール |
| `recovery-dispatch.toml` | 敗北国家の主権復興・派遣ミッション |
| `market.toml` | 市場取引の緊急停止 |
| `economy-guard.toml` | 放置中の職業収入の停止秒数、新規アカウント扱いの活動時間（`newAccountActiveHours`）と1日の送金上限 |
| `chat.toml` | 近接チャットの配信半径（既定値: 100） |
| `schedule.toml` | 開放時間外（専用サーバーのみ）に昼夜・天候サイクルを止めるか（既定値: true）。Ecliptic Seasons の季節も開放中にしか進まなくなる |
| `nether-gate.toml` | レッドストーンで動くゲート生成器とブレイズロッド精製装置、ネザーゲート戦の設定 |
| `tips.toml` | 定期Tipsの配信間隔、Wiki案内TIPが開くURL（`wikiUrl`、既定は [MoveEarth ガイド](https://rusklabo.github.io/moveearth-web/guide/start/)。空にするとWiki案内は出さない） |
| `regions.toml` | 地域ごとの排他素材・共通素材と採掘の応力 |
| `oxygen.toml` | 酸素欠乏・有害ガスが始まる高度とフィルター消費 |
| `mekanism.toml` | 放射線の領土ルール、MekaSuit の吸収率と重撃シールド |
| `lunar-density.toml` | 船体の密集上限と、車両コアのない船体の整理設定 |
| `dcc.toml` | Delayed Chunk Cache（離れたチャンクをクライアントに保持して再送信を減らす） |

> Discord Bot のトークンは必ずサーバー側設定に記入し、Git コミットや公開 Issue に含めないでください。運用の詳細は [Discord Bot 運用ガイド](DISCORD_BOT_OPERATIONS.md) を参照してください。

---

## 開発環境

必要な環境はJava 21、Git、初回の依存取得が可能なGradle環境です。

```shell
git clone https://github.com/RuskServer/MoveEarth-Addtional.git
cd MoveEarth-Addtional
```

### 依存MOD・ライブラリ

依存MODとライブラリはすべてGradleがMavenリポジトリから取得します。手作業で`lib/`へJARを置く
必要はありません（旧手順の`lib/`はビルドから参照されなくなりました）。

| 取得元 | 対象 |
| --- | --- |
| Modrinth Maven | TaCZ、PlayerRevive、Farmer’s Delight、Jade |
| FirstDark Maven | `discord-rpc` |
| その他 | EMI、Cold Sweat、Curios、JDA、SQLite JDBC |

各バージョンは`build.gradle`で固定しています。`discord-rpc`はクライアント機能のためにMod本体へ
クラスを統合するライブラリであり、単体の導入MODではありません。依存JARをコミットしたり
Pull Requestへ添付したりしないでください。

### ビルドとテスト

標準的なビルドには同梱の Gradle Wrapper（Linux/macOS: `./gradlew`、Windows: `gradlew.bat`）を使用します。

```shell
# 単体テストの実行
./gradlew test

# 全体アセンブル
./gradlew assemble
```

個別の成果物だけを作る場合は次を使用します。

```shell
./gradlew buildPlayerJar
./gradlew buildServerJar
```

Lunar のソースは `lunar/` サブプロジェクトにあります。本体からは `com.ruskserver.lunar.api` を利用します。

成果物は `build/libs/` 配下に生成されます。自動テストには国家・領土、補強、Jade、UI、地形生成、サーバー機能などの単体テストが含まれます。

> [!TIP]
> リポジトリローカルの JDK / Gradle キャッシュ（`.local-tools/`）が構成されている開発環境では、オフライン実行に対応した `tools/gradle-local.sh`（例: `tools/gradle-local.sh assemble --offline`）も利用できます。

> [!NOTE]
> code-server が `127.0.0.1:8080` を使用している環境では、`AnalyticsWebServerTest` がテスト用HTTPサーバーを開始できず、環境由来で失敗する場合があります。既存サービスを停止せず、ポート占有を確認したうえで、対象テストと `assemble` を別途検証してください。

---

## ドキュメントポータル

- [Discord Bot 運用・設定ガイド](DISCORD_BOT_OPERATIONS.md)
- [攻城戦・防壁補強プレイガイド](siege_gameplay_guide.md)
- [変更履歴](changelog.md)

---

## コントリビューション・ライセンス

### 貢献方針
1. このリポジトリを Fork して作業ブランチを作成します。
2. 変更範囲に対応するテストと `./gradlew assemble`（ローカルツール環境の場合は `tools/gradle-local.sh assemble --offline`）を通過させます。
3. `git diff --check` を確認し、不要な一時ファイルや秘密情報が含まれていないことを確認します。
4. ゲーム進行や権限判定は必ずサーバーオーソリテーティブ（Server-Authoritative）で実装してください。
5. プレイヤー向けUI・チャット表示を追加する場合は、日本語と英語の両方のリソースを用意してください。

### ライセンス

MoveEarth-Addtional のオリジナルコードおよび素材は [GNU General Public License version 3 only (GPL-3.0-only)](LICENSE) の下で提供されています。

Lunar サブプロジェクトは [MIT License](lunar/LICENSE) の下で提供されています。

一部のコンポーネント、ライブラリ、音声、画像素材には個別のライセンスが適用されます。詳細は [第三者ライセンスと帰属表示](THIRD_PARTY_NOTICES.md) および [LICENSES/](LICENSES/) を参照してください。
