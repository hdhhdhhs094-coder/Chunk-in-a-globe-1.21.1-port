# Pocket Builder

A small Fabric mod for Minecraft 1.21.1 that lets you shrink and build at miniature scale.

## Build

Requires Java 21. From the repository root, run:

```sh
gradle build
```

The compiled mod JAR is written to `build/libs/pocketbuilder-1.0.0.jar`.

## Features

- Craft the Pocket Shrink Device with one Ender Pearl, two Copper Ingots, and one Redstone Dust.
- Right-click the device to cycle between normal (1.0x), small (0.25x), and tiny (0.125x) scale.
- While shrunk, use full-cube block items on a block face to place miniature blocks. Place additional blocks on a Mini Grid Block to fill its 4×4×4 cells.
- Break a cell while shrunk to remove only that miniature block.

The mod uses Fabric Loader and Fabric API and has no other runtime dependencies.
