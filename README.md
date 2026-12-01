# Minecraft Empires

**Minecraft meets Age of Empires, run by an AI.**

Minecraft Empires is a Spigot server plugin that turns Minecraft into a real-time strategy game. Empires recruit and command NPC units such as knights, foot soldiers, archers, bodyguards and villagers. The long-term goal is for an AI, such as Claude or Google Gemini, to play the game and run an empire on its own. The game sends events to the AI ("your farmers were attacked", "a new player entered your territory"). The AI answers with commands: train an army, assign farmers, defend a border.

> **Status: work in progress.** The empire, NPC and item mechanics are under active development. The AI integration is being rebuilt: the old message-queue link between the game and the AI service has been removed, and a REST link is planned.

## Features

- **Empires**: each player can found one empire and rename it. Empires have territory, a wallet, allies and enemies.
- **NPC units**: recruit Armored Knights, Foot Soldiers, Bodyguards, Archers and Villagers from an in-game menu. Units are [Citizens](https://citizensnpcs.co/) NPCs with [Sentinel](https://github.com/mcmonkeyprojects/Sentinel) combat behaviour, and are equipped according to their type.
- **Bells of Teleportation**: paired magic bells; ringing one teleports you to its partner.
- **Persistence**: empires and their NPCs are stored in a SQLite database.

### In-game commands

| Command | Description |
| --- | --- |
| `/empire-cmd create <name>` | Found your empire |
| `/empire-cmd rename <name>` | Rename your empire |
| `/npc-gui` | Open the NPC recruitment menu |
| `/magic-gui` | Open the magic items menu |

## Project layout

This is a Maven multi-module project (Java 21):

| Module | Description |
| --- | --- |
| `spigot-plugin` | The Spigot server plugin |
| `minecraft-ai` | Spring Boot service that will connect the game to an AI provider (currently Google GenAI via Spring AI) |
| `minecraft-empires-dto` | Shared data types for game ↔ AI messages |

## Requirements

- JDK 21+ and Maven, to build the plugin
- Docker with BuildKit (Docker 23+), to run the server image

The plugin is built and tested against these exact versions:

| Component | Version |
| --- | --- |
| Spigot | 26.3 |
| Citizens | 2.0.44 (build 4278) |
| Sentinel | 2.9.4-SNAPSHOT (build 534) |

## Building

```bash
mvn -B package
```

The deployable plugin jar is written to `spigot-plugin/target/minecraft-empires-spigot-plugin-0.9-jar-with-dependencies.jar`.

## Running the server with Docker

The Docker image contains a complete Spigot server with Minecraft Empires, Citizens and Sentinel already installed. You don't need Maven, a JDK or any server jars: everything is fetched or built inside the image build.
- Spigot is compiled from source with [BuildTools](https://www.spigotmc.org/wiki/buildtools/), because Spigot's license does not allow sharing the compiled jar. For the same reason there is no pre-built image to pull: the image is always built on your machine.
- Citizens and Sentinel are downloaded and checked against pinned SHA-256 hashes.
- The Minecraft Empires plugin is downloaded from this project's [GitHub Releases](https://github.com/rb19035/minecraft-empires-plugin/releases) and checked against the release's `.sha256` file.

The first build takes several minutes while BuildTools compiles Spigot. Later builds are cached.

### Quick start with Docker Compose

Download [`docker-compose.yml`](docker-compose.yml) on its own (no clone needed), then run this from the folder that contains it:

```bash
EULA=true docker compose up -d --build
```

`EULA=true` means you accept the [Minecraft EULA](https://www.minecraft.net/eula). Read it first. You can also put `EULA=true` in a `.env` file next to the compose file. Without it, the server stops at the first start.

Compose builds the image straight from this GitHub repository. To pin your server to a release, change `#main` in the `build.context` URL to a release tag, for example `#v0.9`. Edit the compose file to change the port, memory or volumes.

- Console: `docker attach minecraft-empires` (detach with `Ctrl-P Ctrl-Q`)
- Logs: `docker compose logs -f`
- Upgrade: `docker compose up -d --build` again

### Building and running without Compose

From a clone of the repository:

```bash
docker build -f spigot-plugin/Dockerfile -t minecraft-empires-spigot .
```

These build arguments change what goes into the image:
- **`PLUGIN_VERSION`**: which plugin release to install. The default is set in the Dockerfile.
- **`PLUGIN_SOURCE=local`**: use your own plugin build instead of a release. Run `mvn package` first.

Then run it:

```bash
docker run -dit --name minecraft-empires \
    -p 25565:25565 \
    -e JDK_JAVA_OPTIONS="-Xms1G -Xmx4G -Dcom.mojang.eula.agree=true" \
    -v mc-world:/home/minecraft/latest-survival-spigot/world \
    -v mc-world-nether:/home/minecraft/latest-survival-spigot/world_nether \
    -v mc-world-the-end:/home/minecraft/latest-survival-spigot/world_the_end \
    -v mc-config:/home/minecraft/latest-survival-spigot/config \
    -v mc-empires:/home/minecraft/latest-survival-spigot/plugins/Empires \
    -v mc-citizens:/home/minecraft/latest-survival-spigot/plugins/Citizens \
    -v mc-sentinel:/home/minecraft/latest-survival-spigot/plugins/Sentinel \
    -v mc-logs:/home/minecraft/latest-survival-spigot/logs \
    minecraft-empires-spigot
```

- **EULA**: `-Dcom.mojang.eula.agree=true` means you accept the [Minecraft EULA](https://www.minecraft.net/eula). Read it first. Without this flag, a new server stops at the first start.
- **TTY**: the server needs `-it`. Without it, the server stops when its console reaches end of input.
- **Port**: map the `server-port` from `server.properties`. A newly generated server uses Minecraft's default, 25565.
- **Heap**: set the memory with `-Xms`/`-Xmx` in `JDK_JAVA_OPTIONS`.
- **Console**: run `docker attach minecraft-empires` to reach the console (detach with `Ctrl-P Ctrl-Q`), or `docker logs -f minecraft-empires` to watch the output.

#### Remote debugging (development)

The Java remote-debugging agent is off by default. To attach a debugger, add the agent to `JDK_JAVA_OPTIONS`, and publish its port on localhost only:

```bash
-e JDK_JAVA_OPTIONS="-Xms1G -Xmx4G -Dcom.mojang.eula.agree=true -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005" \
-p 127.0.0.1:5005:5005
```

**Never publish the debug port where others can reach it.** Anyone who can connect to it can run code on the server.

### Volumes

Game state is kept in volumes, so it survives image rebuilds and upgrades:

| Path in container (under `/home/minecraft/latest-survival-spigot/`) | Contents |
| --- | --- |
| `world`, `world_nether`, `world_the_end` | The worlds |
| `config` | Server settings (`server.properties`, `bukkit.yml`, `spigot.yml`, `commands.yml`), the operator, whitelist and ban lists, `usercache.json`, `permissions.yml` and `help.yml` |
| `plugins/Empires` | Minecraft Empires data, including the `empires.db` database |
| `plugins/Citizens` | Citizens data, including the NPC saves |
| `plugins/Sentinel` | Sentinel configuration |
| `logs`, `crash-reports` | Server logs |

The plugin jars themselves are part of the image and cannot be swapped out. The plugin is written against the exact versions listed above.

### Changing server settings

The server's configuration lives in the `config` volume, not in the server folder:

- `server.properties`, `bukkit.yml`, `spigot.yml`, `commands.yml`
- `ops.json`, `whitelist.json`, `banned-players.json`, `banned-ips.json`
- `usercache.json`, `permissions.yml`, `help.yml`

Edit them there, then restart the container (`docker compose restart`) to apply the changes. Changes made in-game, such as `/op`, `/whitelist add` and `/ban`, are saved there too, so they survive upgrades. On first start, the server writes defaults for any that are missing.

To edit them easily from the host, bind-mount the folder instead of using a named volume:

```yaml
      - ./server-data/config:/home/minecraft/latest-survival-spigot/config
```

Create the folder first, and make it writable by the server user (see **Permissions** below). If you have existing settings, copy any of the files above into it before the first start.

### Migrating an existing server

To bring an existing world and its NPCs into the image, use bind mounts instead of named volumes. Copy your existing data into matching host directories before the first run:

```
/path/to/server-data/
├── world/
├── world_nether/
├── world_the_end/
├── config/
└── plugins/
    ├── Empires/
    ├── Citizens/
    └── Sentinel/
```

Then mount each one, for example `-v /path/to/server-data/world:/home/minecraft/latest-survival-spigot/world`.

- **Permissions**: the server runs as a non-root user (UID/GID `584792` by default), so the host directories must be writable by that user. To use the IDs of an account on your host instead, build with `--build-arg RUN_UID=$(id -u <user>) --build-arg RUN_GID=$(id -g <user>)`.
- **Server configuration**: copy your existing `server.properties`, `bukkit.yml`, `spigot.yml`, `ops.json`, `whitelist.json` and other config files into a `config/` folder next to the others and mount it (see [Changing server settings](#changing-server-settings)). Other settings can still be baked into the image by passing your server folder to the build with `--build-context server=/path/to/server-root`. That directory must contain a `latest-survival-spigot/` folder. Don't include any server or plugin jars in it.

See the comments at the top of [`spigot-plugin/Dockerfile`](spigot-plugin/Dockerfile) for more detail.

## Releasing (maintainers)

1. Set the version in `spigot-plugin/pom.xml`, and `PLUGIN_VERSION` in `spigot-plugin/Dockerfile`, to the new version (for example `1.0`).
2. Commit, then push a matching tag:

   ```bash
   git tag v1.0 && git push origin v1.0
   ```

The [release workflow](.github/workflows/release.yml) checks that the tag matches the pom version, builds the plugin, and publishes a GitHub Release with the jar and its `.sha256` file. Docker builds of that tag (or of `main`, once the Dockerfile points to that version) install it from the release.

## License

[MIT](LICENSE)
