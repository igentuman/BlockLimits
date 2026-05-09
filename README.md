# Block Limits

A Minecraft Forge server QoL mod (MC **1.20.1**, Forge **47.4.10**) that enforces configurable placement limits on blocks — per chunk, per FTB Chunks claim, and via adjacency rules.

- **Mod ID:** `block_limits`
- **Version:** 1.0.0
- **License:** MIT
- **Author:** igentuman

---

## Features

- **Per-chunk limits** — cap how many of a given block can exist in one chunk.
- **Per-claim limits** — cap how many of a given block can exist inside an FTB Chunks claim (optional, requires [FTB Chunks](https://www.curseforge.com/minecraft/mc-mods/ftb-chunks-forge)).
- **Adjacency rules** — prevent a block from being placed directly next to forbidden neighbors.
- **Piston awareness** — all three rule types are enforced when pistons push tracked blocks across chunk/claim boundaries.
- **Passive mode** — violations are reported to nearby players without cancelling placement.
- **Item tooltips** — limits are shown in the item tooltip on the client side.

---

## Requirements

| Dependency | Version |
|---|---|
| Minecraft | 1.20.1 |
| Forge | 47.4.10+ |
| Java | 17+ |
| FTB Chunks *(optional)* | any compatible build |

---

## Installation

1. Download the jar from the releases page.
2. Drop it into your server's (or client's) `mods/` folder.
3. Start the server once to generate `config/block_limits-common.toml`.
4. Edit the config and restart.

---

## Configuration

Config file: `config/block_limits-common.toml`

### `chunk_limits`

List of `"modid:blockname=count"` strings.  
Maximum number of the given block allowed **per chunk**.

```toml
chunk_limits = [
    "minecraft:beacon=1",
    "minecraft:conduit=2"
]
```

### `claim_limits`

List of `"modid:blockname=count"` strings.  
Maximum number of the given block allowed **per FTB Chunks claim** (ignored when FTB Chunks is absent).

```toml
claim_limits = [
    "minecraft:beacon=3"
]
```

### `adjacency_rules`

List of `"modid:blockname=modid:forbidden1,modid:forbidden2"` strings.  
The listed block cannot be placed **directly adjacent** to any of the forbidden blocks (checked in all 6 directions).

```toml
adjacency_rules = [
    "minecraft:tnt=minecraft:lava,minecraft:fire"
]
```

### `cache_ttl_ticks`

How many server ticks an idle chunk cache entry is kept before eviction.  
`6000` ticks = 5 minutes at 20 TPS.

```toml
cache_ttl_ticks = 6000
```

### `notify_radius`

Radius in blocks within which **nearby players** receive a denial message when a placement is blocked.  
`0` notifies only the player who attempted the placement.

```toml
notify_radius = 32
```

### `passive_mode`

When `true`, violations are **reported** to nearby players but block placements are **not cancelled**.

```toml
passive_mode = false
```

---

## Building from Source

```bash
git clone <repo-url>
cd "Block Limits"
./gradlew build
```

The reobfuscated jar is written to `build/libs/`.

### Other Gradle tasks

| Command | Description |
|---|---|
| `./gradlew runClient` | Launch Minecraft client dev environment |
| `./gradlew runServer` | Launch dedicated server (headless) |
| `./gradlew runGameTestServer` | Run all registered game tests then exit |
| `./gradlew runData` | Run data generators |

---

## How It Works

1. On first access to a chunk, **`BlockLimitCache`** scans the chunk and records positions of all tracked blocks in an in-memory map.
2. On every block placement event, the cache is consulted to determine whether any limit would be exceeded.
3. If a violation is found and passive mode is off, the event is cancelled and the item is dropped back to the player.
4. Violation messages are broadcast to all players within `notify_radius` blocks.
5. Cache entries expire after `cache_ttl_ticks` ticks of inactivity to free memory.
