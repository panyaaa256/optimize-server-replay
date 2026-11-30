An addon for [Server Replay](https://modrinth.com/mod/server-replay) that reduces the load in various situations, by leaving the packets you choose out of its chunk recordings.

## Features

- Leave packets about entities out of chunk recordings, keeping the entities you choose
- Leave block actions, such as a piston extending or a chest opening, out of chunk recordings
- Record block changes together once every given number of ticks
- Pause a recording when nothing changes in its area for a while
- Save and zip recordings faster, and zip them while they are recorded
- Fix memory leaks of Server Replay that grow with every recording
- Recover recordings after a crash

The filters only apply to chunk recordings in the Flashback format. See the [README](https://github.com/panyaaa256/optimize-server-replay#readme) for every setting.

## Requirements

- [Server Replay](https://modrinth.com/mod/server-replay), with the [Fabric API](https://modrinth.com/mod/fabric-api) and [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) that it needs

Install the mod on the server, together with Server Replay. Clients do not need it.
