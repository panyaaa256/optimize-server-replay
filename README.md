# Optimize Server Replay

[日本語](README.ja.md)

An addon for [Server Replay](https://github.com/senseiwells/ServerReplay) that reduces the load in various situations, by leaving the packets you choose out of its chunk recordings.

## Packets that can be left out

- Packets about entities (you can choose which entities to keep)
- Block actions, such as a piston extending or a chest opening
- Block change packets, by recording them together once every given number of ticks (the interval is adjustable)

A recording can also be paused when nothing changes in its area for a while.

Every feature is off by default. Turn on the ones you want in the [config](#configuration).

The mod only applies to **chunk recordings in the Flashback format**. It does not work for chunk recordings in the ReplayMod format, or for player recordings (`/replay start players`). The exceptions are the [memory leak fixes](#memory-leak-fixes), which apply to every recording and have no setting, and the crash recovery.

## Requirements

- Minecraft 1.21.11, 26.1 to 26.1.2, 26.2 or 26.3, with the jar of the mod for that version
- [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer
- Java 21 or newer (Java 25 or newer for 26.1 and later)
- [Server Replay](https://modrinth.com/mod/server-replay) for the same Minecraft version, at least the version below
- [Fabric API](https://modrinth.com/mod/fabric-api) and [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin), which Server Replay needs

| Minecraft | Server Replay |
|---|---|
| 1.21.11 | 3.3.1 |
| 26.1 to 26.1.2 | 3.4.3 |
| 26.2 | 3.5.2 |
| 26.3 | 3.6.0 |

Optimize Server Replay is meant to be installed on the server, together with Server Replay. Clients do not need it.

## Configuration

The config file is `config/optimize-server-replay/config.json`. If it does not exist, it is created with the defaults when the server starts.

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

| Key | Type | Default | Description |
|---|---|---|---|
| `ignore_entities` | true / false | `false` | Do not record the packets of entities |
| `entity_whitelist` | array of entity ids | the five above | The entity types that are still recorded while `ignore_entities` is `true`. Leave it empty to record no entities at all. Not used while `ignore_entities` is `false` |
| `ignore_block_action` | true / false | `false` | Do not record any block actions |
| `block_update_interval_ticks` | whole number from 0 to 6000 | `0` | Record block changes together once every this many ticks. `0` records them as they happen |
| `optimize_saving` | true / false | `true` | Save recordings faster. The content of the recording stays the same (see [Faster saving](#faster-saving)) |
| `zip_while_recording` | true / false | `false` | Zip a recording while it records (see [Zipping while recording](#zipping-while-recording)) |
| `zip_compression_level` | whole number from 0 to 9 | `1` | The zip compression level a recording is saved with. A higher level makes the file smaller and the save slower. `0` stores the files without compressing them. `1` is what Server Replay uses |
| `pause_when_idle_seconds` | whole number from 0 to 86400 | `0` | Pause a recording when its area has had no block action and no arm swing of a player for this many seconds. `0` never pauses it (see [Pausing when nothing changes](#pausing-when-nothing-changes)) |
| `stream_replay_chunks` | true / false | `true` | Write the 5 minute replay chunk to disk as it is recorded, instead of keeping all of it in memory. The content of the recording stays the same (see [Writing replay chunks as they are recorded](#writing-replay-chunks-as-they-are-recorded)) |
| `optimize_entity_tracking` | true / false | `true` | Find the entities of a chunk without going through every entity of the world, which shortens the time the server stops when a recording starts, for the snapshot taken every 5 minutes, and when a chunk of a recording is loaded. Also stop checking every recording for every entity whenever a player moves. The same entities are recorded (see [Lighter entity tracking](#lighter-entity-tracking)) |

- `/replay reload` reads the config again. The new settings are used by the recordings that start after that. A recording that is already running keeps the settings it started with.
- When a value has the wrong type, a key is missing, or the file is not valid JSON, the mod logs a warning and uses the default. It never rewrites your config file.

For the packets that each setting affects, see [docs/packets.md](docs/packets.md).

### Recording block changes together

With `block_update_interval_ticks` at 1 or more, a block that changed several times in that interval is recorded once, with its last state. A larger value makes the file smaller and the movement of blocks coarser.

- The block actions of pistons are no longer recorded, even when `ignore_block_action` is `false`. A piston's block action also moves the blocks during playback, which would disagree with the block states that were recorded together. Other block actions, such as a chest opening or a note block playing, are still recorded.
- A block that a piston is pushing is recorded once it has stopped moving. A piston and the blocks around it can therefore look out of step for a moment.
- Light updates are not recorded together. If `ignore_light_packets` is `false` in Server Replay, the light can change before the blocks do.

### Players

- Players are entities too, so `ignore_entities` applies to them. The default `entity_whitelist` includes `minecraft:player`, so players are recorded unless you remove it. Without it, players are no longer recorded in the world.
- The tab list is not filtered and is always recorded. A player you removed from the whitelist still shows up there.
- The cracks on a block that is being mined are not filtered either, and are always recorded.

### Recommended Server Replay settings

These settings in `config/server-replay/config.json` work well together with this mod.

- `"default_encoding": "flashback"`: the mod only applies to the Flashback format.
- `"ignore_sound_packets": true`: leaves out sounds, such as those of pistons.
- `"optimize_entity_packets": false`: recommended with `ignore_entities`. The entities are left out anyway, so Server Replay no longer needs to optimize their packets.

### Faster saving

With `optimize_saving` at `true`, recordings are saved differently. Apart from the missing `metadata.json.old`, the unzipped files are the same as with Server Replay alone.

- The zip of a recording is written in larger pieces.
- Each chunk of terrain that is cached no longer waits until it is on the disk, just like the other files of the recording.
- The terrain cache file is kept open while chunks are added to it, instead of being opened and closed for every chunk. It is closed every 5 minutes and when the recording stops.
- `metadata.json.old`, which is only needed while recording, is left out of the zip.

### Zipping while recording

With `zip_while_recording` at `true`, the files of a recording go into its zip while it records, as soon as they are written, and are deleted from the recording folder. These are the 5 minute replay chunks and the terrain caches that are full.

- Few files are left when the recording stops, so saving is over quickly.
- While recording, the recording takes about as much disk space as its zip, rather than the unzipped recording and the zip together.
- The zip that is being written is `osr-partial.zip` in the recording folder. Saving moves it to `<recording name>.zip`.
- When the server goes down during a recording, the folder holds the unfinished zip and the remaining files. With this mod installed, it is [recovered](#recovering-recordings-after-a-crash) on the next start, but zipping the folder by hand does not make a replay that opens.
- If the files can no longer go into the zip (for example when the disk is full), the rest stay in the folder, and saving puts them together with the unfinished zip.

### Memory leak fixes

The following no longer stay in memory. These are fixes that change nothing that is recorded, so they have no setting. They applied to every recording, so they also work for player recordings and the ReplayMod format.

- **Every snapshot, and every stopped recording.** Fabric API keeps each packet listener (the connection of a player) until it disconnects. Server Replay makes listeners that never connect: one for the invisible player of each chunk recording, and a new player with its own listeners for the start of every recording and for every snapshot (every 5 minutes, and on every resume). None of them was ever let go of, so memory grew for as long as the server ran, and every recording stayed in memory after it stopped, with everything it had recorded about the world. Their Fabric API sessions are now ended once they are no longer used, without telling anyone that a player left.
- **The last chunk recording that started.** The invisible player of a chunk recording is registered like a real player, and the server kept its advancements, which point back at the recording, after it stopped.
- **A recording whose save failed** (for example when the disk is full). Server Replay only lets go of a recording once it is saved, so it stayed in memory with the data of its last replay chunk, and with `zip_while_recording`, a thread. The recording folder is left as it is.
- **Recordings that saw a hidden boss bar**, such as the one of the dragon fight after the dragon is dead. The boss bar lives as long as the world, and kept the recording.
- **Entities that left while a recording was paused**, which `ignore_entities` kept track of until the recording stopped.

### Writing replay chunks as they are recorded

Server Replay keeps the replay chunk that is being recorded (up to 5 minutes) in memory, and copies it once more when it ends. With many entities or block changes, that can be hundreds of megabytes for each recording, and the memory is kept for as long as the recording runs.

With `stream_replay_chunks` at `true`, the replay chunk is written to its file (`c<number>.flashback` in the recording folder) every 4 MiB, and only the rest is in memory. The file is the same as when it is written at the end.

- A replay chunk that is not complete yet is not listed in `metadata.json`, so after a crash it is left out, as before. [Recovery](#recovering-recordings-after-a-crash) is the same.
- The raw size of a recording (`/replay status`, `max_file_size`) counts what was written early.

### Lighter entity tracking

The Flashback format records the current state (a snapshot) when a recording starts and every 5 minutes. For each chunk it sends, Server Replay goes through every entity of the world to find the ones in that chunk, so the more chunks and entities there are, the longer the server stops. It does the same for a chunk that is loaded into a recording, for example when a player comes near it.

With `optimize_entity_tracking` at `true`:

- For a snapshot and the start of a recording, the entities are sorted into their chunks once, before the chunks are sent. The packets that are recorded, and their order, stay the same. On Minecraft 26.2 and later, Server Replay already goes through the entities only once for a snapshot, so this is not needed there.
- For a chunk that is sent on its own, only the entities near the chunk are looked at. The same entities are recorded, but the ones in a chunk may come in another order, which makes no difference in the replay.
- Every time a player moves to another 16×16×16 section, the server updates every entity it tracks, and Server Replay goes through every chunk recording for each of them. That answer only changes when the entity moves to another chunk or a chunk recording starts or stops, so it is kept until then.

In a test on Minecraft 1.21.11 that recorded 31×31 chunks with 20,000 entities, the server stopped for:

- the snapshot every 5 minutes: about 0.07 seconds instead of about 1.35 seconds
- the start of the recording: about 0.15 seconds instead of about 2.7 seconds

### Pausing when nothing changes

> [!WARNING]
> Only block actions and the arm swings of players keep a recording going and resume a paused one. While nothing but the following happens, the recording is paused. They do not resume it when they happen while it is paused either, so what happens in the meantime is not in the replay.
>
> - machines without pistons, such as hopper sorters, redstone clocks, lamps, dispensers and crafters
> - explosions of TNT and creepers, fire spreading, flowing water and lava
> - what runs on entities alone, such as mob farms and villagers farming
> - what happens on its own, such as sheep eating grass, crops and trees growing and bats flying
> - what players do without swinging their arm, such as moving around, clicking in a menu, eating, shooting a bow, chatting and running commands
>
> See [docs/packets.md](docs/packets.md#pause_when_idle_seconds) for the packets that count and the ones that do not.

With `pause_when_idle_seconds` at 1 or more, a recording is paused when its area has had no block action and no arm swing of a player for that many seconds. As soon as either happens, it resumes on the next tick. The time it was paused for is skipped in the replay.

Even with `chunk_recording_strategy` at `chunk_contains_non_spectator_player` in Server Replay, a recording keeps going while a player in survival mode is left idle in its area. With this setting, such stretches where nothing happens are left out of the recording.

- Block actions are sent by pistons moving, note blocks, chests, ender chests and shulker boxes opening and closing, bells and decorated pots. While a machine with pistons is running in the area, the recording keeps going even if the player is idle. The block actions of spawners and end gateways do not count, because they come again and again on their own.
- Players swing their arm when they place or mine a block, hit something or use an item. Walking, sprinting and looking around do not, so a player who only moves around lets the recording pause. Players in spectator mode never count.
- Block actions that `ignore_block_action` or `block_update_interval_ticks` leave out of the recording count, and so do the arm swings of players that `ignore_entities` leaves out.
- A carpet bot kept on `/player ... attack` or `/player ... use` swings its arm all the time, so the recording does not pause.
- When a recording resumes, the Flashback format takes a new snapshot. Each resume therefore stops the server for as long as [the snapshot every 5 minutes](#lighter-entity-tracking) does, and adds to the terrain caches. A minute or two is recommended, so that the recording does not pause and resume again between the moves of a machine.
- The block action or arm swing that resumes a recording is not recorded itself. Of what happens while it is paused, only the result is in the snapshot that is taken when it resumes. For example, water draining away after the pistons stop is missing from the point the recording paused.
- The time of day and the weather jump ahead, by the time the recording was paused for, where it resumes.
- While Server Replay keeps a recording paused for a reason of its own (no players in the area, no chunks loaded, an empty server), that reason wins. The time still counts towards this setting meanwhile, and once `pause_when_idle_seconds` has passed, the recording does not resume when Server Replay resumes it, until a block action or an arm swing happens. For example, if you turn to spectator mode in the air and back to survival a while later, the recording stays paused, without a new snapshot, as long as you do nothing. In the same way, while this setting keeps a recording paused, it does not resume even when the conditions of Server Replay are met.
- The pauses and resumes of this setting are logged on the server. With `pause_notify_players` at `true` in Server Replay, everyone is also sent `Paused recording for <name>` and `Resumed recording for <name>`, as when Server Replay pauses and resumes a recording itself. These messages are not recorded.

## Recovering recordings after a crash

When the server goes down during a recording, Server Replay recovers it on the next start, but before Minecraft 26.2 only in the ReplayMod format, and from 26.2 it zips the folder of a Flashback recording as it is. With this mod, recordings in the Flashback format (both chunk and player recordings) are recovered as below instead.

- The recording folder is packed into `<recording name>.zip`, as a normal save would, and the folder is deleted. If a zip with that name already exists, the recording is saved under another name, such as `<recording name> (recovered 1).zip`.
- For a recording made with `zip_while_recording`, the files that were written to the end of the unfinished zip and the files left in the folder are put together into one zip.
- The recording is kept up to the last replay chunk that was complete. The Flashback format writes to disk in 5 minute chunks, so up to the last 5 minutes before the crash are lost.
- A recording without a complete chunk (one that crashed within 5 minutes of starting), or one that could not be recovered, is left as a folder.
- Nothing is recovered when `"recover_unsaved_replays"` is `false` in Server Replay.

## Troubleshooting

When a recording starts, the log may show this warning:

```
Optimize Server Replay is disabled: the installed Server Replay / Arcade versions do not match, ...
```

It means that the installed Server Replay is a version this mod does not support. Every feature is then turned off, and recordings are made just as they would be with Server Replay alone.

## Building from source

You need JDK 25 to run the build.

```sh
./gradlew build
```

On Windows, use `gradlew.bat build` instead of `./gradlew build`.

The mod is built for every supported Minecraft version, to `versions/<minecraft version>/build/libs/optimize-server-replay-<version>+<minecraft version>.jar`. `./gradlew buildAndCollect` also copies the jars to `build/libs/<version>/`.

The versions share one source tree through [Stonecutter](https://stonecutter.kikugie.dev/). The source in the repository is written for 26.3; the names that differ in older versions are replaced in `stonecutter.gradle.kts`, and code that only some versions have is kept in `//?` comments. To edit the code of another version, switch to it with `./gradlew "Set active project to <version>"`, and switch back with `./gradlew "Reset active project"` before committing.

To try the mod, put Server Replay, Fabric API and Fabric Language Kotlin for that Minecraft version in `run/mods/`, then run `./gradlew :<minecraft version>:runServer`.

## Default config

The config that is created when there is no config file (`config/optimize-server-replay/config.json`).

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

## License

[MIT](LICENSE)
