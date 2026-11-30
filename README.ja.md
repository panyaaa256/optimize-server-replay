# Optimize Server Replay

[English](README.md)

[Server Replay](https://github.com/senseiwells/ServerReplay) のチャンク録画から指定したパケットを省くことで、様々な場面での負荷を減らす Server Replay の addon  です。

## 削ることのできるパケットの種類

- エンティティに関するパケット（残すエンティティを指定可）
- Block Action（ピストンの伸縮、チェストの開閉など）
- 指定した tick の間のブロック変化パケットをひとまとめに（間隔は調整可）

また、録画範囲で何も変化しない時間が続いたときに、録画を一時停止できます。

どの機能も、初期状態では無効です。使うものを[設定](#設定)で有効にしてください。

対象は **Flashback 形式のチャンク録画だけ** です。ReplayMod 形式のチャンク録画と、プレイヤー録画（`/replay start players`）では機能しません。ただし、[メモリリークの修正](#メモリリークの修正)（設定はありません）とクラッシュ後の復旧は、すべての録画に効きます。

## 前提

- Minecraft 1.21.11、26.1〜26.1.2、26.2、26.3 のいずれか（そのバージョン用の jar を使ってください）
- [Fabric Loader](https://fabricmc.net/use/) 0.20.1 以降
- Java 21 以降（26.1 以降は Java 25 以降）
- 同じ Minecraft バージョン用の [Server Replay](https://modrinth.com/mod/server-replay)。下の表のバージョン以降
- Server Replay が必要とする [Fabric API](https://modrinth.com/mod/fabric-api) と [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin)

| Minecraft | Server Replay |
|---|---|
| 1.21.11 | 3.3.1 |
| 26.1〜26.1.2 | 3.4.3 |
| 26.2 | 3.5.2 |
| 26.3 | 3.6.0 |

Optimize Server Replay は、Server Replay と共にサーバーに導入して使う mod です。クライアント側に入れる必要はありません。

## 設定

設定ファイルは `config/optimize-server-replay/config.json` です。ファイルが存在しなければ、サーバーの起動時に初期値で生成されます。

```json
{
  "ignore_entities": false,
  "entity_whitelist": [
    "minecraft:glow_item_frame",
    "minecraft:hopper_minecart",
    "minecraft:item_frame",
    "minecraft:minecart",
    "minecraft:player"
  ],
  "ignore_block_action": false,
  "block_update_interval_ticks": 0,
  "optimize_saving": true,
  "zip_while_recording": false,
  "zip_compression_level": 1,
  "pause_when_idle_seconds": 0,
  "stream_replay_chunks": true,
  "optimize_entity_tracking": true
}
```

| キー | 型 | 初期値 | 説明 |
|---|---|---|---|
| `ignore_entities` | true / false | `false` | エンティティのパケットを記録しません |
| `entity_whitelist` | エンティティ ID の配列 | 上の 5 種類 | `ignore_entities` が `true` のときに、記録を続けるエンティティの種類です。空にすると、すべてのエンティティを記録しません。`ignore_entities` が `false` のときは使われません |
| `ignore_block_action` | true / false | `false` | Block Action をすべて記録しません |
| `block_update_interval_ticks` | 0〜6000 の整数 | `0` | ブロックの変化を、この tick 数ごとにまとめて記録します。`0` ならまとめません |
| `optimize_saving` | true / false | `true` | 録画の保存を速くします。録画の中身は変わりません（[保存の高速化](#保存の高速化)） |
| `zip_while_recording` | true / false | `false` | 録画しながら zip にまとめます（[録画しながらの zip 化](#録画しながらの-zip-化)） |
| `zip_compression_level` | 0〜9 の整数 | `1` | 録画を保存するときの zip の圧縮レベルです。大きいほどファイルは小さくなり、保存に時間がかかります。`0` なら圧縮しません。`1` は Server Replay と同じです |
| `pause_when_idle_seconds` | 0〜86400 の整数 | `0` | 録画範囲で Block Action とプレイヤーの腕振りがこの秒数なかったら、録画を一時停止します。`0` なら一時停止しません（[変化がないときの一時停止](#変化がないときの一時停止)） |
| `stream_replay_chunks` | true / false | `true` | 録画中の 5 分ごとのリプレイチャンクを、すべてメモリにためずに少しずつディスクに書き出します。録画の中身は変わりません（[リプレイチャンクの書き出し](#リプレイチャンクの書き出し)） |
| `optimize_entity_tracking` | true / false | `true` | チャンクにいるエンティティを、ワールドの全エンティティを調べずに探します。録画の開始時、5 分ごとのスナップショット、録画範囲のチャンクが読み込まれたときに、サーバーが止まる時間が短くなります。また、プレイヤーが動くたびに全エンティティ×全録画を調べ直すのをやめます。記録されるエンティティは変わりません（[エンティティの追跡の軽量化](#エンティティの追跡の軽量化)） |

- 設定は `/replay reload` で読み直せます。読み直した設定は、そのあとに開始した録画から使用されます。録画中のものは、開始したときの設定のままです。
- 値の型が違う、キーが足りない、ファイルが JSON として読めない、といった場合は、警告をログに出して初期値を使います。設定ファイルが書き換えられることはありません。

それぞれの設定で対象になるパケットの一覧は、[docs/packets.ja.md](docs/packets.ja.md) にあります。

### ブロックの変化をまとめるとき

`block_update_interval_ticks` を 1 以上にすると、その間に何度も変わったブロックは、最後の状態だけが記録されます。値を大きくするほどファイルは小さくなり、ブロックの動きは粗くなります。

- ピストンの Block Action は、`ignore_block_action` が `false` でも記録されなくなります。ピストンの Block Action は再生側でもブロックを動かすので、まとめて記録したブロックの状態と食い違うためです。チェストの開閉や音符ブロックなど、ほかの Block Action は記録されます。
- ピストンに押されている途中のブロックは、動き終わってから記録されます。そのため、ピストンとその周りのブロックの表示が、短い間ずれることがあります。
- 明るさの更新はまとめません。Server Replay の `ignore_light_packets` を `false` にしている場合、明るさだけがブロックより先に変わることがあります。

### プレイヤーの扱い

- プレイヤーもエンティティなので、`ignore_entities` の対象です。初期値の `entity_whitelist` には `minecraft:player` が入っているので、初期値のままであればプレイヤーは映ります。リストから外すと、ワールド上の姿が記録されなくなります。
- タブリストは対象外で、常に記録されます。プレイヤーをリストから外しても、タブリストには名前が残ります。
- ブロックを掘っている途中のひび割れも対象外で、常に記録されます。

### Server Replay 側の推奨設定

Server Replay の `config/server-replay/config.json` で、次の設定を合わせて使うと効果的です。

- `"default_encoding": "flashback"`：この mod の対象は Flashback 形式だけです。
- `"ignore_sound_packets": true`：ピストンの音などを記録しません。
- `"optimize_entity_packets": false`：`ignore_entities` を使う場合のおすすめです。エンティティを省くので、Server Replay 側の最適化は要らなくなります。

### 保存の高速化

`optimize_saving` が `true` のとき、保存の仕方を次のように変えます。zip を展開した中身は、`metadata.json.old` が無いことを除いて、Server Replay だけのときと同じです。

- 録画を zip にまとめるときに、書き込みをまとめて行います。
- 地形のキャッシュを書くたびに、ディスクへの書き込みの完了を待たないようにします。録画のほかのファイルと同じ扱いになります。
- 地形のキャッシュのファイルを、チャンクごとに開け閉めせず、開いたまま書き足します。5 分ごとと、録画の停止時に閉じます。
- 録画中にだけ使う `metadata.json.old` を、zip に入れません。

### 録画しながらの zip 化

`zip_while_recording` を `true` にすると、録画しながら、書き終わったファイルから順に zip に入れ、録画フォルダから削除します。対象は、5 分ごとのリプレイチャンクと、いっぱいになった地形のキャッシュです。

- 停止したときに残っているファイルが少ないので、保存がすぐに終わります。
- 録画中のディスク使用量が、展開した録画と zip の両方を合わせた分から、ほぼ zip の分だけになります。
- 書き途中の zip は、録画フォルダの中の `osr-partial.zip` です。保存すると `<録画名>.zip` に移ります。
- 録画中にサーバーが落ちると、録画フォルダには書き途中の zip と残りのファイルが残ります。この mod を入れたまま起動すれば[復旧](#クラッシュ後の録画の復旧)されますが、フォルダを手で zip にするだけでは開けるリプレイになりません。
- zip に入れられなくなったとき（ディスクがいっぱいなど）は、それ以降のファイルをフォルダに残し、保存のときに、書き途中の zip と合わせて 1 つにまとめます。

### メモリリークの修正

次のものがメモリに残らなくなります。録画の中身を変えない不具合の修正なので、設定はありません。どれもすべての録画で起きていたので、プレイヤー録画や ReplayMod 形式にも効きます。

- **スナップショットのたびと、停止した録画すべて**：Fabric API は、パケットリスナー（プレイヤーの接続）を切断されるまで持ち続けます。Server Replay は、どこにもつながらないリスナーを作ります。チャンク録画ごとの透明なプレイヤーの分と、録画の開始時とスナップショットのたび（5 分ごと、再開のたび）に作る別のプレイヤーとそのリスナーです。これらは一度も手放されず、サーバーが動いているあいだメモリが増え続け、停止した録画も、記録した内容ごとすべて残っていました。使い終わったところで Fabric API のセッションを終わらせます。プレイヤーが抜けたとはどこにも知らせません。
- **最後に開始したチャンク録画**：チャンク録画の透明なプレイヤーは本物のプレイヤーと同じように登録されるため、サーバーがその進捗（advancements）を持ち続け、それが停止後の録画を指したままでした。
- **保存に失敗した録画**（ディスクがいっぱいなど）：Server Replay は保存に成功した録画しか手放さないため、最後のリプレイチャンクのデータと、`zip_while_recording` のスレッドごと残っていました。録画フォルダはそのまま残します。
- **非表示のボスバーを見た録画**：ドラゴンを倒した後のエンドのボスバーなどです。ボスバーはワールドと同じだけ残るため、録画を持ち続けていました。
- **一時停止中にいなくなったエンティティ**：`ignore_entities` が、録画の停止まで覚え続けていました。

### リプレイチャンクの書き出し

Server Replay は、録画中のリプレイチャンク（最大 5 分）をメモリにため、終わるときにもう一度コピーしてから書き出します。エンティティやブロックの変化が多いと、録画 1 つにつき数百 MB になることがあり、そのメモリは録画が続くあいだ確保されたままです。

`stream_replay_chunks` が `true` のときは、リプレイチャンクを 4 MiB ごとにそのファイル（録画フォルダの `c<番号>.flashback`）に書き出し、残りだけをメモリに置きます。ファイルの中身は、最後にまとめて書いたときと同じです。

- 書き途中のリプレイチャンクは `metadata.json` に載っていないので、クラッシュしたときはこれまでどおり除かれます。[復旧](#クラッシュ後の録画の復旧)も同じです。
- 録画の生のサイズ（`/replay status`、`max_file_size`）は、先に書き出した分も数えます。

### エンティティの追跡の軽量化

Flashback 形式は、録画の開始時と 5 分ごとに、その時点の状態（スナップショット）を記録します。Server Replay は、送るチャンク 1 つごとに、ワールドの全エンティティを調べてそのチャンクにいるものを探すため、チャンクとエンティティが多いほど、サーバーが長く止まります。録画範囲のチャンクが読み込まれたとき（プレイヤーが近づいたときなど）も同じです。

`optimize_entity_tracking` が `true` のとき：

- スナップショットと録画の開始時は、最初に、エンティティを一度だけチャンクごとに分けておきます。記録されるパケットとその順番は同じです。Minecraft 26.2 以降の Server Replay は、スナップショットでエンティティを一度しか調べないので、この処理は行いません。
- チャンクを 1 つだけ送るときは、そのチャンクの近くのエンティティだけを調べます。記録されるエンティティは同じですが、チャンク内での順番が変わることがあります。再生には影響しません。
- プレイヤーが 16×16×16 の区画をまたぐたびに、サーバーは追跡している全エンティティを更新し、Server Replay はそのそれぞれについて全チャンク録画を調べます。その答えはエンティティが別のチャンクに移るか、チャンク録画が始まるか止まるまで変わらないので、それまで覚えておきます。

手元の Minecraft 1.21.11 で 31×31 チャンクを録画し、エンティティを 20,000 体置いたときは、サーバーが止まる時間が次のようになりました。

- 5 分ごとのスナップショット：約 1.35 秒 → 約 0.07 秒
- 録画の開始時：約 2.7 秒 → 約 0.15 秒

### 変化がないときの一時停止

> [!WARNING]
> 録画を続けさせ、一時停止中の録画を再開させるのは、Block Action とプレイヤーの腕振りだけです。次のものだけが起きているときは、録画は一時停止します。一時停止中に起きても再開しないので、その間の出来事はリプレイに残りません。
>
> - ピストンを使わない装置（ホッパーの仕分け機、レッドストーンのクロック、ランプ、ディスペンサー、クラフターなど）
> - TNT やクリーパーの爆発、火の延焼、水や溶岩の流れ
> - モブトラップや村人の畑仕事など、エンティティだけで動くもの
> - 羊が草を食べる、作物や木が育つ、コウモリが飛ぶ、といった自然に起きる変化
> - 腕を振らないプレイヤーの操作（移動、GUI の中の操作、食べる、弓を撃つ、チャット、コマンドなど）
>
> 数えるパケットと数えないパケットの一覧は [docs/packets.ja.md](docs/packets.ja.md#pause_when_idle_seconds) にあります。

`pause_when_idle_seconds` を 1 以上にすると、録画範囲で Block Action とプレイヤーの腕振りがその秒数なかったときに、録画を一時停止します。どちらかが起きると、次の tick で再開します。一時停止していた時間は、リプレイでは飛ばされます。

Server Replay の `chunk_recording_strategy` を `chunk_contains_non_spectator_player` にしていても、範囲内にサバイバルのプレイヤーが放置されていると、録画は止まりません。この設定を使うと、そうした何も起きていない時間を録画から除けます。

- Block Action は、ピストンの伸縮、音符ブロック、チェスト・エンダーチェスト・シュルカーボックスの開閉、ベル、飾り壺が出します。ピストンを使った装置が範囲内で動いているあいだは、放置していても録画が続きます。スポナーとエンドゲートウェイの Block Action は、何もしなくても繰り返し出るので数えません。
- プレイヤーの腕振りは、ブロックを置く・掘る、殴る、アイテムを使うときに出ます。歩く、走る、見回すだけでは出ないので、移動しているだけなら一時停止します。スペクテイターのプレイヤーは数えません。
- `ignore_block_action` や `block_update_interval_ticks` で録画から省いた Block Action も、`ignore_entities` で録画から省いたプレイヤーの腕振りも数えます。
- carpet のボットに `/player ... attack` や `/player ... use` を続けさせていると、ボットが腕を振り続けるので、録画は一時停止しません。
- 再開すると、Flashback 形式はスナップショットを取り直します。そのため再開のたびに、[5 分ごとのスナップショット](#エンティティの追跡の軽量化)と同じだけサーバーが止まり、地形のキャッシュも増えます。装置が動く合間に止まってはすぐ再開する、ということが起きないよう、1〜2 分程度にすることをおすすめします。
- 再開のきっかけになった Block Action や腕振りそのものは記録されません。一時停止中に起きたことは、結果だけが再開時のスナップショットに入ります。ピストンが止まった後に水が引いていく様子なども、一時停止した後の分は欠けます。
- 時刻と天気は、一時停止していた分だけ、再開したところで一度に進みます。
- Server Replay が、プレイヤーがいない、チャンクが読み込まれていない、サーバーが無人、といった理由で一時停止しているあいだは、そちらに従います。そのあいだもこの設定の時間は数えていて、`pause_when_idle_seconds` に達していれば、Server Replay が再開しようとしても、Block Action か腕振りがあるまで再開しません。たとえば、空中でスペクテイターになり、しばらくしてサバイバルに戻っても、何もしなければ録画は止まったままで、スナップショットも取り直しません。この設定で一時停止しているあいだも同じで、Server Replay の条件がそろっても再開しません。
- この設定による一時停止と再開はサーバーのログに出ます。Server Replay の `pause_notify_players` が `true` なら、Server Replay 自身が一時停止・再開したときと同じく、全プレイヤーに `Paused recording for <録画名>` と `Resumed recording for <録画名>` を送ります。この通知は録画には入りません。

## クラッシュ後の録画の復旧

Server Replay は、録画中にサーバーが落ちた録画を次の起動時に復旧します。ただし Minecraft 26.2 より前は ReplayMod 形式だけが対象で、26.2 以降も Flashback 形式の録画はフォルダをそのまま zip にするだけです。この mod を入れると、Flashback 形式の録画（チャンク録画・プレイヤー録画とも）は、代わりに次のように復旧されます。

- 録画フォルダを、通常の保存と同じ `<録画名>.zip` にまとめ、元のフォルダを削除します。同じ名前の zip がすでにあるときは、`<録画名> (recovered 1).zip` のように別の名前で保存します。
- `zip_while_recording` で録画していた場合は、書き途中の zip のうち最後まで書けているファイルと、フォルダに残っているファイルを合わせて、1 つの zip にします。
- 残るのは、最後に区切られたリプレイチャンクまでです。Flashback 形式は 5 分ごとに区切ってディスクに書くため、落ちる直前の最大 5 分は失われます。
- 区切りが 1 つもない（録画開始から 5 分以内に落ちた）録画や、復旧に失敗した録画は、フォルダをそのまま残します。
- Server Replay の `"recover_unsaved_replays"` が `false` のときは、復旧しません。

## うまく動かないとき

録画を始めたときに、ログに次の警告が出ることがあります。

```
Optimize Server Replay is disabled: the installed Server Replay / Arcade versions do not match, ...
```

導入している Server Replay が、この mod の対応していないバージョンであることを表します。この場合、すべての機能が無効になり、録画は Server Replay だけのときと同じ内容で行われます。

## ソースからのビルド

ビルドの実行には JDK 25 が必要です。

```sh
./gradlew build
```

Windows では `./gradlew build` の代わりに `gradlew.bat build` を使ってください。

mod は対応する Minecraft バージョンごとに、`versions/<Minecraft バージョン>/build/libs/optimize-server-replay-<バージョン>+<Minecraft バージョン>.jar` へビルドされます。`./gradlew buildAndCollect` を使うと、jar を `build/libs/<バージョン>/` にもまとめてコピーします。

どのバージョンも、[Stonecutter](https://stonecutter.kikugie.dev/) で 1 つのソースを共有しています。リポジトリのソースは 26.3 向けに書いてあります。古いバージョンで名前が違うものは `stonecutter.gradle.kts` で置き換え、一部のバージョンにしかないコードは `//?` のコメントに入れています。別のバージョンのコードを編集するときは、`./gradlew "Set active project to <バージョン>"` でそのバージョンに切り替えてください。コミットする前には `./gradlew "Reset active project"` で元に戻してください。

動作を試すときは、その Minecraft バージョン用の Server Replay、Fabric API、Fabric Language Kotlin を `run/mods/` に置いてから、`./gradlew :<Minecraft バージョン>:runServer` を実行します。

## 初期設定

設定ファイル（`config/optimize-server-replay/config.json`）がないときに作られる、初期設定の内容です。

```json
{
  "ignore_entities": false,
  "entity_whitelist": [
    "minecraft:glow_item_frame",
    "minecraft:hopper_minecart",
    "minecraft:item_frame",
    "minecraft:minecart",
    "minecraft:player"
  ],
  "ignore_block_action": false,
  "block_update_interval_ticks": 0,
  "optimize_saving": true,
  "zip_while_recording": false,
  "zip_compression_level": 1,
  "pause_when_idle_seconds": 0,
  "stream_replay_chunks": true,
  "optimize_entity_tracking": true
}
```

## ライセンス

[MIT](LICENSE)
