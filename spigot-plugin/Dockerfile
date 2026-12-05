# Minecraft Empires server image: Spigot with the Minecraft Empires, Citizens and Sentinel plugins.
#
# Most users don't build this by hand: docker-compose.yml in the repository root builds it
# straight from GitHub (see README.md). Nothing has to be built or downloaded on the host first:
# Spigot is built from source with BuildTools inside the build, Citizens/Sentinel are downloaded
# and checked against pinned SHA-256 hashes, and the Minecraft Empires plugin is downloaded from
# the GitHub Release for PLUGIN_VERSION. The first build takes several minutes; later builds are
# cached.
#
# Build by hand from the repository root:
#
#   docker build -f spigot-plugin/Dockerfile -t minecraft-empires-spigot .
#
# Optional build arguments:
#
#   --build-arg PLUGIN_SOURCE=local      use the plugin jar from "mvn package" (run it first)
#                                        instead of a GitHub Release, to test unreleased changes
#   --build-arg RUN_UID=<uid> --build-arg RUN_GID=<gid>
#                                        run the server as this host user/group, so files written
#                                        to bind mounts are owned by it (see "Bind mounts" below)
#   --build-context server=<dir>         seed the image from an existing server directory
#                                        (server.properties and other configs). Its contents are
#                                        copied to /home/minecraft/, so <dir> must contain
#                                        latest-survival-spigot/. Leave out any server or plugin
#                                        jars: the image always uses the versions pinned below.
#                                        Config files (server.properties, ops.json, ...) are
#                                        moved into config/ (see below); they only reach a
#                                        config volume that is still empty.
#
# Run (the server needs a TTY/stdin, or it stops when the console hits EOF). Setting
# com.mojang.eula.agree=true means you accept the Minecraft EULA (https://www.minecraft.net/eula):
#
#   docker run -dit --name minecraft-empires -p 25565:25565 \
#       -e JDK_JAVA_OPTIONS="-Xms1G -Xmx4G -Dcom.mojang.eula.agree=true" \
#       -v mc-world:/home/minecraft/latest-survival-spigot/world \
#       -v mc-world-nether:/home/minecraft/latest-survival-spigot/world_nether \
#       -v mc-world-the-end:/home/minecraft/latest-survival-spigot/world_the_end \
#       -v mc-config:/home/minecraft/latest-survival-spigot/config \
#       -v mc-empires:/home/minecraft/latest-survival-spigot/plugins/Empires \
#       -v mc-citizens:/home/minecraft/latest-survival-spigot/plugins/Citizens \
#       -v mc-sentinel:/home/minecraft/latest-survival-spigot/plugins/Sentinel \
#       -v mc-logs:/home/minecraft/latest-survival-spigot/logs \
#       -v mc-crash-reports:/home/minecraft/latest-survival-spigot/crash-reports \
#       minecraft-empires-spigot
#
# The console output is also available with "docker logs -f minecraft-empires".
#
# Remote debugging is off by default. To attach a debugger during development, add the JDWP
# agent to JDK_JAVA_OPTIONS and publish its port on localhost only:
#
#   -e JDK_JAVA_OPTIONS="... -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005" \
#   -p 127.0.0.1:5005:5005
#
# Never publish the debug port on an interface others can reach: anyone who can connect to it can
# run code on the server.
#
# Server settings are kept in the config volume (latest-survival-spigot/config/), not in the
# server folder: server.properties, bukkit.yml, spigot.yml, commands.yml, the operator, whitelist
# and ban lists (ops.json, whitelist.json, banned-players.json, banned-ips.json), usercache.json,
# permissions.yml and help.yml. Edit them there and restart the container to apply the changes.
# A new, empty config volume gets fresh defaults on first start.
#
# Bind mounts: to keep the data in host directories, or to migrate an existing game, replace the
# named volumes with host paths, e.g. -v /path/to/server-data/world:/home/minecraft/latest-survival-spigot/world.
# Copy the existing world folders and the plugins/Empires, plugins/Citizens and plugins/Sentinel
# data folders into the matching host directories before the first run. The host directories
# must be writable by RUN_UID:RUN_GID. One way is a dedicated, non-login host user that owns the
# data; members of its group (e.g. your own account) can then read logs and make backups:
#
#   sudo useradd --system --no-create-home --shell /usr/sbin/nologin minecraft
#   sudo chown -R minecraft:minecraft /path/to/server-data
#   sudo chmod -R g+rX /path/to/server-data
#   sudo usermod -aG minecraft "$USER"
#
# and build with --build-arg RUN_UID=$(id -u minecraft) --build-arg RUN_GID=$(id -g minecraft).
#
# ubuntu/jre is a chiselled image: no shell and no package manager, so everything is done with
# COPY --chown and the server is started with java directly. RUN_UID and RUN_GID default to the
# image's own non-login "_daemon_" user (584792), so a build without them never runs as a real
# host account.

# ---------------------------------------------------------------------------------------------
# Pinned server and plugin versions. The plugin code is written against these exact versions;
# change them together with spigot-plugin/pom.xml, and update the hashes when you do.
# ---------------------------------------------------------------------------------------------
ARG SPIGOT_VERSION=26.3
ARG BUILDTOOLS_BUILD=201
ARG CITIZENS_JAR=Citizens-2.0.44-b4278.jar
ARG CITIZENS_URL=https://ci.citizensnpcs.co/job/Citizens2/4278/artifact/dist/target/Citizens-2.0.44-b4278.jar
ARG CITIZENS_SHA256=158af2ce8b8a41c2a5d46a6703762e33a3190ea663c6139ef73e0997446c8715
ARG SENTINEL_JAR=Sentinel-2.9.4-SNAPSHOT-b534.jar
ARG SENTINEL_URL=https://ci.citizensnpcs.co/job/Sentinel/534/artifact/target/Sentinel-2.9.4-SNAPSHOT-b534.jar
ARG SENTINEL_SHA256=512d746417c1ba8ca43602c0637818ac85643531f1de8c480fbb5293b82a3db3

# The Minecraft Empires plugin itself. PLUGIN_SOURCE=release (default) downloads the jar for
# PLUGIN_VERSION from this repository's GitHub Releases (published by .github/workflows/release.yml)
# and checks it against the release's .sha256 file. PLUGIN_SOURCE=local uses the jar built by
# "mvn package" instead, for testing changes before they are released.
ARG PLUGIN_VERSION=0.9.1
ARG PLUGIN_SOURCE=release
ARG PLUGIN_REPO=rb19035/minecraft-empires-plugin

# Empty default for the optional "server" build context; --build-context server=<dir> replaces it.
FROM scratch AS server

FROM eclipse-temurin:25-jdk-noble AS tools
RUN apt-get update \
 && apt-get install -y --no-install-recommends git curl ca-certificates \
 && rm -rf /var/lib/apt/lists/*

# Prepare the server folder:
# - Create every VOLUME mount point (see the runtime stage). Docker creates a missing mount point
#   owned by root, and a new named volume copies that owner, so the non-root server could not
#   write its worlds, logs or plugin data. Created here, they get RUN_UID:RUN_GID like the rest.
#   Keep this list in step with VOLUME below.
# - The server's config files live in config/ (a volume), not in the server folder. Move any that
#   a seeded server context has in the old place, so they are used rather than ignored.
#   - CONFIG_FILES: Spigot is pointed at these with command-line options (see ENTRYPOINT).
#   - LINKED_FILES: Spigot has no option for these, so the server folder gets a symlink to each
#     one in config/. The server reads and writes them in place, so the writes land in the
#     volume; a file missing from config/ is created there on first use.
FROM tools AS server-seed
ARG CONFIG_FILES="server.properties bukkit.yml spigot.yml commands.yml"
ARG LINKED_FILES="ops.json whitelist.json banned-players.json banned-ips.json usercache.json \
                  permissions.yml help.yml"
COPY --from=server . /seed/
RUN mkdir -p /seed/latest-survival-spigot \
 && cd /seed/latest-survival-spigot \
 && mkdir -p world world_nether world_the_end config \
             plugins/Empires plugins/Citizens plugins/Sentinel logs crash-reports \
 && for f in ${CONFIG_FILES} ${LINKED_FILES}; do \
        if [ -f "$f" ] && [ ! -L "$f" ] && [ ! -e "config/$f" ]; then mv "$f" config/; fi; \
    done \
 && for f in ${LINKED_FILES}; do rm -f "$f"; ln -s "config/$f" "$f"; done

# ---------------------------------------------------------------------------------------------
# Plugin jar: from a GitHub Release, or from the local Maven build.
# ---------------------------------------------------------------------------------------------
FROM tools AS plugin-release
ARG PLUGIN_VERSION
ARG PLUGIN_REPO
WORKDIR /plugin
RUN JAR="minecraft-empires-spigot-plugin-${PLUGIN_VERSION}-jar-with-dependencies.jar" \
 && BASE="https://github.com/${PLUGIN_REPO}/releases/download/v${PLUGIN_VERSION}" \
 && curl -fsSL -o "${JAR}" "${BASE}/${JAR}" \
 && curl -fsSL -o "${JAR}.sha256" "${BASE}/${JAR}.sha256" \
 && sha256sum -c "${JAR}.sha256" \
 && rm "${JAR}.sha256"

FROM scratch AS plugin-local
ARG PLUGIN_VERSION
COPY spigot-plugin/target/minecraft-empires-spigot-plugin-${PLUGIN_VERSION}-jar-with-dependencies.jar /plugin/

FROM plugin-${PLUGIN_SOURCE} AS plugin

# ---------------------------------------------------------------------------------------------
# Builder: compile Spigot with BuildTools and fetch the plugin dependencies.
# ---------------------------------------------------------------------------------------------
FROM tools AS builder

ARG SPIGOT_VERSION
ARG BUILDTOOLS_BUILD
ARG CITIZENS_JAR
ARG CITIZENS_URL
ARG CITIZENS_SHA256
ARG SENTINEL_JAR
ARG SENTINEL_URL
ARG SENTINEL_SHA256

WORKDIR /build

RUN curl -fsSL -o BuildTools.jar \
        "https://hub.spigotmc.org/jenkins/job/BuildTools/${BUILDTOOLS_BUILD}/artifact/target/BuildTools.jar" \
 && java -jar BuildTools.jar --rev "${SPIGOT_VERSION}" --output-dir /out --final-name spigot.jar

RUN mkdir -p /out/plugins \
 && curl -fsSL -o "/out/plugins/${CITIZENS_JAR}" "${CITIZENS_URL}" \
 && curl -fsSL -o "/out/plugins/${SENTINEL_JAR}" "${SENTINEL_URL}" \
 && echo "${CITIZENS_SHA256}  /out/plugins/${CITIZENS_JAR}" | sha256sum -c - \
 && echo "${SENTINEL_SHA256}  /out/plugins/${SENTINEL_JAR}" | sha256sum -c -

# ---------------------------------------------------------------------------------------------
# Runtime
# ---------------------------------------------------------------------------------------------
FROM ubuntu/jre:25-26.04_stable
LABEL authors="Cow Goes Moo Software (CGMS)"

ARG SERVER_HOME=/home/minecraft/latest-survival-spigot
ARG RUN_UID=584792
ARG RUN_GID=584792

COPY --from=server-seed --chown=${RUN_UID}:${RUN_GID} /seed/ /home/minecraft/

COPY --from=builder --chown=${RUN_UID}:${RUN_GID} /out/spigot.jar ${SERVER_HOME}/spigot.jar
COPY --from=builder --chown=${RUN_UID}:${RUN_GID} /out/plugins/ ${SERVER_HOME}/plugins/

COPY --from=plugin --chown=${RUN_UID}:${RUN_GID} /plugin/ ${SERVER_HOME}/plugins/

# Game state lives in volumes so it survives container rebuilds and can be backed up or read from
# the host: the worlds, plus the data folders of the bundled plugins (plugins/Empires holds the
# empires.db database, plugins/Citizens holds the NPC saves). Only these data folders are
# volumes, never plugins/ itself, so the pinned plugin jars cannot be replaced or hidden.
# A named volume is seeded with the content baked into this image the first time it is used; a
# bind mount is not, so copy existing data in yourself and make the host directories writable by
# RUN_UID:RUN_GID (see the host setup at the top).
# config/ holds the server's settings and its operator, whitelist and ban lists, so they can be
# edited on the host and survive upgrades (see the server-seed stage for how each file gets
# there). The server writes any that are missing on first start.
# Every path here must also be created in the server-seed stage, or its volume is owned by root.
VOLUME ["${SERVER_HOME}/world", "${SERVER_HOME}/world_nether", "${SERVER_HOME}/world_the_end", \
        "${SERVER_HOME}/config", \
        "${SERVER_HOME}/plugins/Empires", "${SERVER_HOME}/plugins/Citizens", \
        "${SERVER_HOME}/plugins/Sentinel", \
        "${SERVER_HOME}/logs", "${SERVER_HOME}/crash-reports"]

WORKDIR ${SERVER_HOME}
USER ${RUN_UID}:${RUN_GID}

# Minecraft's default server-port. If server.properties uses another port, publish that one.
EXPOSE 25565

# JVM options (heap size, EULA agreement, remote debugging) come from JDK_JAVA_OPTIONS, which the
# java launcher reads itself (there is no shell here to expand variables in ENTRYPOINT). Override
# it at run time, e.g.
#   docker run -e JDK_JAVA_OPTIONS="-Xms2G -Xmx8G -Dcom.mojang.eula.agree=true" ...
ENV JDK_JAVA_OPTIONS="-Xms1G -Xmx4G"

ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "spigot.jar", "nogui", \
            "--config", "config/server.properties", \
            "--bukkit-settings", "config/bukkit.yml", \
            "--spigot-settings", "config/spigot.yml", \
            "--commands-settings", "config/commands.yml"]
