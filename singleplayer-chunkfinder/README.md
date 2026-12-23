# Multiplayer Chunkfinder

A standalone Fabric client mod for finding underground base candidate chunks in singleplayer and multiplayer worlds. It scans terrain chunks already loaded around the player and highlights likely base locations.

## Features

- Infrastructure-cluster detection for storage, workstations, lighting, beds, doors, and signs
- Singleplayer and multiplayer scanning of currently loaded chunks; it does not load chunks for you
- In-world chunk outlines and first-detection chat alerts
- Settings screen, opened with Right Shift by default
- Adjustable scan radius and highest Y level

## Build

Requires Java 21 or newer and Gradle 9.9.1 or newer.

```sh
gradle build
```

The distributable jar is `build/libs/multiplayer-chunkfinder-1.0.0.jar`.
