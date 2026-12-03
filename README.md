# Chunk In A Globe Port 1.21.1

A port of [Chunk In A Globe](https://github.com/modmuss50/Chunk-In-A-Globe) by modmuss50 to
**Minecraft 1.21.1** on **Fabric**. It also draws on the 1.20.1 fork by cnlimiter.

A globe is a block holding a tiny world. Right-click it to step inside a 15×15×15 room. Everything
you build in there shows up in miniature inside the globe, and from inside you can see the world
around the globe, grown 16 times. Use the globe in the floor to go back.

## Crafting

```
G G G
G   G     G = Glass
B B B     B = three of the same block from #globedimension:base_blocks
```

The bottom block becomes the globe's base. The base blocks are listed in
`data/globedimension/tags/block/base_blocks.json`. Every globe variant is in the **Globes** creative tab.

## Requirements

- Minecraft 1.21.1
- Fabric Loader 0.16.9 or newer
- Fabric API
- Java 21

## Build

```sh
./gradlew build
```

The mod jar is written to `build/libs/chunk-in-a-globe-port-1.21.1-<version>.jar`.

## Compatibility with older versions

The mod id is still `globedimension`, so globes in worlds from the original mod or the 1.20.1 fork
keep their block and item ids. Their `base_block` and `globe_id` item NBT is read from
`minecraft:custom_data` and moved into this port's data components when the globe is placed.

## Changes from 1.20.1

| Area | 1.20.1 | 1.21.1 port |
| --- | --- | --- |
| Item data | `base_block` / `globe_id` NBT tags | `globedimension:base_block` and `globedimension:globe_id` data components |
| Networking | `Identifier` + `PacketByteBuf` packets | `CustomPayload` records with `PacketCodec`s |
| Teleporting | `FabricDimensions.teleport` | `ServerPlayerEntity#teleportTo(TeleportTarget)` |
| Dimension | custom void `ChunkGenerator` | data-pack dimension using vanilla `minecraft:flat` with no layers |
| Item rendering | mixin into `BuiltinModelItemRenderer` | Fabric `BuiltinItemRendererRegistry` |
| Recipe | `CraftingInventory` | `CraftingRecipeInput` |

## License

MIT. See [LICENSE](LICENSE). The original mod is © 2020 modmuss50.
