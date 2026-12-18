# UCUCraft Natural Resources agent guide

Paper plugin (Paper 26.4, Java 25) that enforces region-native plant growth. The map repo owns terrain, climate and the source resource table (`tools/overview/ResourceMap.java`, `LIVING`). This repo owns enforcement and `config.yml`, which mirrors the handoff tables. Change the three together.

- `tools/BakeRaster.java` and `tools/bake.sh` turn a worldgen jar into `src/main/resources/sundered-sea/<preset>.raster`. Rebake when the deployed world is regenerated with a worldgen version that moves regions or climate. The committed raster is 0.9.6, third_mega.
- `Rules` holds the verdict logic. It is keyed by block name so tests run without a Paper server. `GrowthListener` maps Paper events onto it.
- `api/ClimateMap` is a public service read by UCUCraft Weather. Keep its signature stable, or change both plugins together.
- Build and test with `sh gradlew build`. Gradle 9.6.1 runs on JDK 25. The Minecraft launcher's `java-runtime-epsilon` is a full JDK 25 if no other is installed.
- The README lists the event behaviors that are still unverified in game. Test on a scratch Paper server with its own port and a fresh world, never on the running servers.

[Living resources handoff](https://github.com/ucucraft/ucucraft-map/blob/main/LIVING_RESOURCES_HANDOFF.md) · [Plugin conventions](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md) · [Workspace map](https://github.com/ucucraft/ucucraft-map/blob/main/WORKSPACE_MAP.md)

- Known bugs and what is still to test live in [TESTING.md](TESTING.md), one GitHub issue per entry. Add an entry when you find a bug or leave something untested, then run `scripts/sync_issues.py` from ucucraft/.github to open its issue.
