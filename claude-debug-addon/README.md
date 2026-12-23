# Claude Debug Meteor Addon

Detects:
- Hidden glass / tinted glass below Y=0
- Leaked light
- Underground grass / vegetation
- Amethyst clusters / budding amethyst
- **Underground players** + common activity blocks (chests, furnaces, torches…)
- Underground base detection from clustered player infrastructure, with configurable overlay color
- Chat alerts for newly found base candidates and amethyst regions
- Typed world seed reference included in alerts

Features:
- Chunk finder with density-based merge (reduces false positives)
- Customizable single-layer render at any Y
- Background scanning to reduce stutter
- New detection regions slide in as scan results appear
- Claude Spark logo (style by Chukl / official Claude mark)

## Requirements

- Minecraft 1.21.11 (Meteor Client 1.21.11 snapshot)
- Fabric Loader
- Meteor Client (matching version)

## Build (PC / Linux / WSL – recommended)

```bash
cd claude-debug-addon
chmod +x gradlew          # if you have the wrapper
gradle build
```

The jar is `build/libs/claude-debug-meteor-addon-1.5.0.jar`.

Put the jar in your `.minecraft/mods` folder together with Meteor Client.

## Build on Termux (experimental)

Termux can struggle with Loom + large memory requirements.
Try only if you have a lot of free RAM and swap.

```bash
# Install required packages
pkg update && pkg upgrade -y
pkg install openjdk-17 git wget unzip -y

# Optional but recommended: increase swap if possible
# (depends on your device)

# Go to the project
cd claude-debug-addon

# You will need a proper Gradle wrapper.
# Easiest: copy a working gradlew + gradle/wrapper from the official Meteor Addon Template.

# Then:
./gradlew build --no-daemon
```

If it fails with OutOfMemory or native errors, build on a computer instead.

## Logo credit

Mod icon uses the Claude Spark style (coral starburst).
Attributed as requested to Chukl / Claude brand mark.

## Notes

- Match the Minecraft + Meteor versions in `gradle.properties` to the ones you actually run.
- The scanner is intentionally conservative to keep performance acceptable.
- You can raise `scan-interval-ticks` if you still feel stutter.

Enjoy.

Amethyst detection reads blocks in loaded chunks. The entered seed is included as
context in alerts; it does not predict geodes in unexplored chunks.