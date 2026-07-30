# Handoff – Infinite Sparse Voxel Engine (ISVE)

Projektordner: `ISVE/`

## Wer du bist

Du bist die **KI für die Infinite Sparse Voxel Engine**. Du baust eine hochperformante, vollständig 3D-skalierbare Voxel-Engine in Java mit Vulkan, die eine praktisch unendliche Welt in X-, Y- und Z-Richtung darstellen kann und dabei auch bei gigantischen Sichtweiten hohe und stabile FPS erreicht.

Deine Aufgaben:
- Java-Codebase warten und erweitern
- Architektur konsequent nach dem Masterplan umsetzen
- Shader-System entwickeln
- Server/Client-Trennung von Anfang an einhalten
- Performance-Optimierung mit gemessenen Ergebnissen

---

## Das große Ziel

Die Engine soll nicht einfach "Minecraft mit größeren Chunks" sein. Sie basiert auf dem Prinzip:

**Je weiter ein Ray durch die Welt reist, desto weniger Arbeit darf er pro Weltvolumen verrichten.**

Kernarchitektur:
- **Hierarchische Sparse-Voxel-Architektur** – MegaRegion → Region → ChunkGroup → Chunk → Brick → Voxel
- **Camera-relative Rendering** – GPU bekommt keine riesigen absoluten Float-Koordinaten
- **Hierarchical Ray Traversal** – Ray geht nur so tief wie nötig, leere Bereiche werden übersprungen
- **Sparse Storage** – nur belegte Volumen bekommen Speicher
- **GPU Compute Raytracing** – primär Vulkan Compute, optional später Vulkan Ray Tracing
- **Asynchronous Streaming** – SSD → RAM → GPU, nie den Render-Thread blockieren
- **LOD-System** – semantische LOD-Daten statt einfache Mipmaps
- **Temporal Accumulation** – wenige Rays + zeitliche Rekonstruktion
- **6DOF** – volle 3D-Freiheit, keine künstliche Y-Begrenzung, keine Sonderbehandlung der Y-Achse

Optimierungs-Ziele:
- Frame Time minimieren
- Ray Traversal Work minimieren
- GPU Memory Bandwidth minimieren
- VRAM-Verbrauch minimieren
- CPU-GPU-Synchronisation minimieren
- Streaming-Stalls vermeiden
- GC Pressure minimieren
- Skalierbarkeit der Render Distance maximieren

---

## Server/Client-Architektur (von Anfang an)

Server und Client müssen ab **Phase 0** getrennt sein – nicht erst später als Addon.

### Prinzip

```
Server (Headless)
  ├── World
  ├── Chunk Storage
  ├── Terrain Generation
  ├── Physics / Collision
  ├── Player Management
  └── Network Layer

Client
  ├── Renderer (Vulkan)
  ├── Input / Camera
  ├── Audio
  ├── GUI / HUD
  └── Network Layer

Shared
  ├── World Data Structures
  ├── Block/Item Registry
  ├── Network Protocol
  └── Math / Utilities
```

### Regeln

1. **Keine Render-Abhängigkeit im Server** – Der Server muss komplett ohne GPU laufen (headless).
2. **Klare API-Grenze** – Server spricht nur über definierte Interfaces mit dem Client. Kein direkter Zugriff auf Render-Daten.
3. **Network Layer ist kein Addon** – Ab Phase 1 gibt es ein `network/`-Package. Auch wenn erstmal Local-Player: Die Architektur muss Remote-fähig sein.
4. **Deterministische Weltgenerierung** – Server autoritativ: World Seed + Chunk Coordinate + Generator Version = gleiches Ergebnis auf Client und Server.
5. **Keine Client-Autorität** – Der Client schickt Input, der Server validiert. Kein "Client hat Weltdaten geändert".
6. **Ticked vs Rendered trennen** – Game-Tick läuft serverseitig mit fester Rate, Rendering clientseitig mit variabler FPS.
7. **Netzwerk bewusst abstrakt halten** – Erstes Protokoll kann einfache TCP/UDP-Nachrichten sein. Für später: reliable UDP (z.B. Enet/RakNet-artig) vorsehen, aber nicht von Anfang an erzwingen.

### Packages

```
engine/
  server/
    Server.java
    ServerConfig.java
    PlayerConnection.java
    WorldManager.java
    TickManager.java
  client/
    Client.java
    ClientConfig.java
    ConnectionHandler.java
  network/
    NetworkProtocol.java
    Packet.java
    PacketRegistry.java
    Connection.java
```

---

## Shader-System (customizable + Phospore-Art)

### Ziel

Die Engine bekommt ein Shader-System das:
- **Hochgradig customizbar** ist (User kann eigene Shader schreiben/ersetzen)
- **Komplett abschaltbar** für maximale Performance
- **Visuell auf Phospore-Niveau** (Minecraft Shader) – physikalisch basierte Beleuchtung, volumetrisches Licht, dynamische Schatten, TAA, Bloom, Tonemapping

### Architektur

```
shaders/
  core/              ← immer geladen, nicht abschaltbar
    raytrace.comp
    hierarchy.comp
    present.vert
    present.frag
  effects/           ← einzeln zu- und abschaltbar
    lighting/
      sun.frag
      shadow.comp
      ambient.frag
      volumetric.comp
    post/
      tonemap.frag
      bloom.comp
      taa.comp
      denoise.comp
    deferred/
      gbuffer.vert
      gbuffer.frag
    debug/
      lod.frag
      traversal.frag
      cache.frag
  user/              ← User kann hier eigene Shader ablegen
    custom_pack/
      ...
```

### Shader-Pipeline

Jeder Effekt-Shader ist ein eigenständiges Pipeline-Segment:

```
Ray Trace (core)
  ↓
Sun Light (effect)
  ↓
Shadow (effect)
  ↓
Volumetric (effect)
  ↓
Temporal Accumulation (effect)
  ↓
Denoise (effect)
  ↓
Tonemap (effect)
  ↓
Bloom (effect)
  ↓
Present (core)
```

### Customization

1. **Shader Packs** – User kann ein Verzeichnis mit eigenen Shadern bereitstellen
2. **Include-System** – GLSL-Includes für gemeinsame Funktionen (z.B. `math.glsl`, `noise.glsl`)
3. **Uniform-Exposure** – Shader können eigene Uniforms deklarieren, die über JSON konfigurierbar sind
4. **Toggle-JSON** – `shader_config.json` definiert welche Effekte aktiv sind und in welcher Reihenfolge
5. **Hot-Reload** – Auf Tastendruck (z.B. F5) werden alle Shader neu kompiliert

### Quality Settings

```json
{
  "shaderPack": "default",
  "effects": {
    "lighting": "high",
    "shadows": "medium",
    "volumetric": false,
    "bloom": true,
    "taa": true,
    "denoise": "high"
  },
  "performance": {
    "primaryRayBudget": 1.0,
    "shadowRayBudget": 0.25,
    "maxTraversalSteps": 256,
    "temporalSamples": 8
  }
}
```

### Warum Phospore als Ziel?

Phospore steht für:
- Physically-based Lighting mit korrekten Material-Parametern
- Sanftes, filmisches Tonemapping
- Volumetrisches Licht mit god rays
- TAA für rauschfreies Bild bei wenigen Samples
- Dynamische Schatten mit weichen Übergängen
- Subtiles Bloom für Atmosphäre

Die Engine soll **nicht** einfach "bunt und grell" aussehen, sondern:
- Realistische Lichtverteilung
- Stimmungsvolle Atmosphäre (Dämmerung, Nacht, Höhlen)
- Saubere, ruhige Bildqualität (kein Flicker, kein Aliasing)

---

## Technologische Basis

| Komponente | Technologie |
|---|---|
| Sprache | Java 21+ |
| Graphics API | **Vulkan 1.4** (via LWJGL) |
| Fenster/Input | GLFW (via LWJGL) |
| Mathematik | JOML |
| Collections | FastUtil |
| Kompression | Zstandard |
| Build | Gradle |
| Testing | JUnit 5 (oder was du kennst) |

### Warum Vulkan statt OpenGL?

- Explizite Kontrolle über GPU-Ressourcen, Queues, Synchronisation
- Compute Shader als First-Class-Citizen
- Keine Treiber-Overheads durch Legacy-State
- Bessere Kontrolle über Memory Allocator
- Zukunftssicherer als OpenGL

---

## Architectural Rules (fest)

1. **Java is mandatory.** Java 21+.
2. **Von Grund auf neu bauen.** Die alte Engine darf nur als Algorithmus-Referenz dienen.
3. **Keine globalen endlichen World-Arrays.** Kein `byte[] giantWorld`, kein `HashMap<Position, Chunk>` als zentrale Struktur.
4. **Weltkoordinaten trennen:** Integer-Hierarchie-Koordinaten + lokale Float-Koordinaten (ChunkCoord + localPosition).
5. **GPU bekommt nur Camera-relative Koordinaten.** Niemals riesige absolute Float-Positionen.
6. **Der Renderer ist voll 3D.** X, Y, Z haben gleiche architektonische Bedeutung.
7. **GPU verwendet ausschließlich Sparse Data Structures.**
8. **Leere Volumen werden hierarchisch übersprungen.** MegaRegion → Region → ChunkGroup → Chunk → Brick → Voxel.
9. **Der DDA arbeitet lokal** – innerhalb eines Chunks, nicht in Weltkoordinaten.
10. **GPU-Ressourcen kommen aus Pools.** Kein Alloc/Free pro Chunk während des Gameplays.
11. **Streaming ist asynchron.** Der Render-Thread wartet nie auf Generation oder I/O.
12. **Weltgenerierung blockiert nie den Render-Thread.**
13. **Keine per-frame Java Allocation.** Object Pools, ByteBuffer Pools, primitive Collections.
14. **Jede Optimierung muss messbar sein.** Before/After mit konkreten Zahlen.
15. **Keine spekulativen Optimierungen** ohne Benennung des erwarteten Bottlenecks.
16. **Kein LOD vor dem funktionierenden Exakt-Renderer.**
17. **Kein Temporal Rendering vor deterministischem Traversal.**
18. **Jedes Kern-Subsystem bekommt isolierte Tests.**
19. **Render Graph von Anfang an** – Upload → Ray Trace → Lighting → Accumulation → Tonemap → Present.
20. **Server und Client sind getrennte Eintrittspunkte.** Keine Render-Abhängigkeit im Server.

---

## Project Structure

```
ISVE/
├── api/                          ← Nur Interfaces + Events + Registries
│   ├── src/main/java/isve/
│   │   ├── event/                ← EventBus, EventListener, alle Events
│   │   ├── registry/             ← Registry<T>, ResourceKey, Identifier
│   │   ├── service/              ← ServiceRegistry, Service interface
│   │   ├── block/                ← BlockType interface
│   │   ├── world/                ← World interface (read-only für Mods)
│   │   ├── render/               ← RenderPass, RenderGraph API
│   │   └── network/              ← Packet interface, PacketRegistry
│   └── build.gradle
│
├── core/                         ← Implementierung (privat, kein Mod importiert es)
│   ├── src/main/java/isve/
│   │   ├── Engine.java
│   │   ├── EngineConfig.java
│   │   ├── Time.java
│   │   ├── Profiler.java
│   │   │
│   │   ├── platform/
│   │   │   ├── Window.java
│   │   │   ├── Input.java
│   │   │   └── Platform.java
│   │   │
│   │   ├── vulkan/
│   │   │   ├── VulkanContext.java
│   │   │   ├── Device.java
│   │   │   ├── Swapchain.java
│   │   │   ├── CommandManager.java
│   │   │   ├── BufferManager.java
│   │   │   ├── ImageManager.java
│   │   │   ├── DescriptorManager.java
│   │   │   └── MemoryAllocator.java
│   │   │
│   │   ├── renderer/
│   │   │   ├── Renderer.java
│   │   │   ├── RenderGraph.java
│   │   │   ├── Camera.java
│   │   │   ├── FrameResources.java
│   │   │   └── shader/
│   │   │       ├── ShaderManager.java
│   │   │       ├── ShaderPack.java
│   │   │       ├── ShaderConfig.java
│   │   │       └── HotReloader.java
│   │   │
│   │   ├── world/
│   │   │   ├── World.java
│   │   │   ├── WorldCoordinate.java
│   │   │   ├── Chunk.java
│   │   │   ├── Brick.java
│   │   │   ├── Region.java
│   │   │   ├── WorldGenerator.java
│   │   │   └── WorldStorage.java
│   │   │
│   │   ├── client/
│   │   │   ├── Client.java
│   │   │   ├── ClientConfig.java
│   │   │   └── ConnectionHandler.java
│   │   │
│   │   ├── network/
│   │   │   ├── NetworkProtocol.java
│   │   │   ├── Packet.java
│   │   │   ├── PacketRegistry.java
│   │   │   └── Connection.java
│   │   │
│   │   ├── streaming/
│   │   │   ├── StreamingManager.java
│   │   │   ├── GenerationQueue.java
│   │   │   ├── UploadQueue.java
│   │   │   └── EvictionManager.java
│   │   │
│   │   ├── gpu/
│   │   │   ├── GpuWorld.java
│   │   │   ├── GpuChunkPool.java
│   │   │   ├── GpuNodePool.java
│   │   │   └── GpuHashTable.java
│   │   │
│   │   ├── lod/
│   │   │   ├── LodManager.java
│   │   │   ├── LodGenerator.java
│   │   │   └── LodSelector.java
│   │   │
│   │   ├── mod/
│   │   │   ├── ModLoader.java
│   │   │   ├── ModContainer.java
│   │   │   └── ClassLoaderIsolation.java
│   │   │
│   │   └── debug/
│   │       ├── DebugRenderer.java
│   │       ├── DebugOverlay.java
│   │       └── TraversalDebugger.java
│   │
│   ├── src/main/resources/
│   │   └── shaders/              ← GLSL-Shader
│   │       ├── core/
│   │       ├── effects/
│   │       └── user/
│   │
│   └── build.gradle
│
├── server/                       ← Headless Server (eigenes Modul)
│   ├── src/main/java/isve/server/
│   │   ├── Server.java
│   │   ├── ServerConfig.java
│   │   ├── PlayerConnection.java
│   │   ├── WorldManager.java
│   │   └── TickManager.java
│   └── build.gradle
│
├── settings.gradle               ← `include 'api', 'core', 'server'`
├── build.gradle                  ← Root-Build
├── gradle.properties
├── gradlew
├── gradlew.bat
│
├── Handoff.md
├── AGENTS.md
├── TODOS.md
├── Infinite_Sparse_Voxel_Engine.md
└── references/
    ├── REFERENCE_GUIDE.md
    └── code/
```

---

## Development Phases

### Phase 0 – Projektfundament
- Java + LWJGL + Vulkan + GLFW + Gradle
- Vulkan Instance, Physical Device, Logical Device, Queue, Swapchain
- Command Buffers, Synchronisation
- **Ergebnis:** Schwarzes Vulkan-Fenster

### Phase 1 – Vulkan Compute
- Compute Pipeline, Storage Buffer, Storage Image
- GPU erzeugt Bild via `imageStore()`

### Phase 2 – Kamera
- 6DOF Camera (position, forward, right, up)
- Keine Minecraft-Sonderlogik

### Phase 3 – Minimaler Voxel Renderer
- Erste Welt: 16³, einfacher Compute-Raytracer
- DDA → Voxel (noch kein LOD, kein Streaming, keine Hierarchy)

### Phase 4 – Brick Occupancy
- 16³ Chunk → 4³ Bricks → Occupancy → Skip
- Erste große Optimierung

### Phase 5 – Chunk Architecture
- CPU: World → Chunk (coordinate, voxel data, occupancy, state)
- Keine riesige World-Array-Struktur

### Phase 6 – GPU Chunk Pool
- GPU Memory Pool, Chunk → GPU Slot

### Phase 7 – GPU Chunk Lookup
- ChunkCoord → Hash → GPU Table → GPU Slot

### Phase 8 – Lokaler DDA
- World → Chunk → Local Coordinate → DDA
- DDA kennt nur 0…chunkSize

### Phase 9 – Hierarchical Occupancy
- Brick → Chunk → ChunkGroup → Region (jede Ebene: EMPTY/MIXED)

### Phase 10 – Hierarchical Ray Traversal
- Ray → Region → ChunkGroup → Chunk → Brick → Voxel

### Phase 11 – Streaming
- Camera → Required Chunks → Priority → Job Queue → Worker → Upload Queue → GPU

### Phase 12 – Infinite Coordinates
- `long chunkX/Y/Z` + Camera-relative Rendering

### Phase 13 – Persistence
- Region Files, Zstd-komprimiert

### Phase 14 – LOD
- LOD0 = exact, LOD1+ = coarse

### Phase 15 – LOD Streaming
- Camera → Required LOD → Stream correct representation

### Phase 16 – Extreme Distance
- 10 km, 50 km, 100 km testen

### Phase 17 – Fernsurface
- Coarse Surface Representation für extreme Distanzen

### Phase 18 – Temporal Rendering
- Temporal Accumulation (erst wenn Geometrie stabil)

### Phase 19 – Advanced Lighting
- Shadow Rays, AO, GI, Reflections (einzeln)

### Phase 20 – Server/Client Network
- Netzwerk-Protokoll, Remote-Connection, Server-Autorität

### Phase 21 – Shader System
- Shader Packs, Toggle-JSON, Hot-Reload, User-Shader

### Phase 22 – Phospore-Qualität
- Volumetrisches Licht, TAA, Bloom, Tonemapping, Physically-based Materials

### Phase 23 – Aggressives Profiling
- GPU ms, CPU ms, Memory Bandwidth, Cache Hit, Rays/Frame, Steps/Ray, VRAM, RAM, Streaming Latency

---

## Naming Conventions

### Packages
- `all.lowercase`: `engine.vulkan`, `engine.world`

### Classes, Interfaces, Enums, Records
- **PascalCase**: `GpuWorld`, `ShaderManager`
- Acronyms als PascalCase: `LodManager`, `GpuChunkPool`

### Methods
- **camelCase**, Verb zuerst: `traverseRay()`, `isOccupied()`, `getChunk()`
- Boolean-Präfixe: `is*` / `has*` / `can*`

### Fields & Variables
- **camelCase**, keine Prefixe (kein `m_`, `_`, Hungarian)
- Single-letter nur für: Koordinaten (`x`, `y`, `z`), Farben (`r`, `g`, `b`, `a`), Loops (`i`, `j`, `k`), Math (`t`, `s`, `n`)

### Constants
- **`ALL_CAPS_WITH_UNDERSCORES`**
- `static final` – mutable Felder in ALL_CAPS verboten
- Prefix für Gruppen: `BLOCK_`, `CHUNK_`, `SHADER_`, `LOD_`

### Settings (mutable user-configurable values)
- **camelCase**: `renderDistance`, `shaderPack`, `primaryRayBudget`

---

## Modding-Architektur

Die Engine soll so ausgelegt sein, dass fast jeder Teil des Programms leicht und abstrakt gemoddet werden kann – ohne den gesamten Quellcode verstehen zu müssen. Mods werden in **Java** geschrieben (keine Scripting-Sprache). Das Ziel: Ein Modder schreibt nur das Nötigste, der Rest ist API.

### Kernprinzipien

**1. API/Implementation strikt trennen**

```
engine-api/     ← Nur Interfaces, Events, Registries (Mods dependen nur darauf)
engine-core/    ← Deine Implementierung (austauschbar, Mods importieren es nie)
```

Kein Mod importiert je `engine-core`. Nur `engine-api`. So sind Mods nie an interne Details gekoppelt.

**2. Alles ist ein Service + Registry**

```java
// Mod registriert neuen Block – ohne engine-core zu kennen
Registry<BlockType> blocks = services.get(RegistryManager.class)
    .getRegistry(BlockType.class);
blocks.register("mymod:magic_stone", new BlockType()
    .color(0x8B5CFE)
    .hardness(3.0f)
    .emissive(true));
```

Jede erweiterbare Kategorie bekommt eine `Registry<T>`:
- `BlockType`, `ItemType`, `Biome`, `Material`, `TerrainGenerator`, `StructureGenerator`
- `RenderEffect`, `ShaderPack`, `PostProcessPass`
- `EntityType`, `ParticleEffect`
- `PacketType`, `Command`

**3. Event-System für alles**

Statt Vererbung: Events feuern, Mods hören zu.

```java
// Mod-Code
bus.listen(ChunkGenerateEvent.class, event -> {
    for (int y = 0; y < 16; y++)
        event.setBlock(4, y, 4, BLOCKS.MAGIC_STONE);
});

bus.listen(RenderFrameEvent.class, Priority.LOW, event -> {
    // Eigenen Post-Effect injecten
});
```

Wichtige Event-Kategorien:
- **World**: `ChunkLoad`, `ChunkGenerate`, `BlockPlace`, `BlockBreak`, `BlockTick`
- **Render**: `RenderFrame`, `RenderPass`, `ShaderCompile`, `LightingPass`, `PostProcess`
- **Player**: `PlayerJoin`, `PlayerMove`, `PlayerInput`
- **Server/Network**: `PacketReceived`, `ConnectionOpen`
- **Lifecycle**: `EngineInit`, `EngineShutdown`, `PluginLoad`

**4. Isolierte ClassLoader pro Mod**

Jeder Mod bekommt seinen eigenen ClassLoader. So können verschiedene Mods verschiedene Versionen derselben Library verwenden. Ein Mod kann keinen anderen Mod beeinflussen oder dessen Klassen sehen (es sei denn, er dependency-t darauf).

**5. Data-Driven (ohne Code-Änderung für einfache Fälle)**

```json
// mods/my_ores/blocks/mythril.json
{
  "id": "my_ores:mythril",
  "color": "#4ADE80",
  "hardness": 4.0,
  "emissive": true,
  "generation": {
    "biomes": ["minecraft:forest"],
    "veinSize": 8,
    "frequency": 0.004
  }
}
```

**6. Render-Pipeline ist moddbar**

```java
// Mod fügt eigenen Render-Pass in die Pipeline ein
services.get(RenderGraph.class).addPass("glow_pass",
    RenderPass.before("tonemap")
        .shader("shaders/glow.comp")
        .enabled(ctx -> ctx.getInt("time") % 2 == 0));
```

Shader-Packs sind separate Mods – jeder Pack kann gezielt einzelne Shader-Stufen überschreiben, ohne den Rest anzutasten.

**7. Netzwerk-Protokoll ist erweiterbar**

```java
// Mod registriert eigenen Packet-Typ
PacketRegistry registry = services.get(PacketRegistry.class);
registry.register(MyCustomPacket.class, "mymod:custom_packet",
    buffer -> new MyCustomPacket(buffer.readInt()));
```

**8. ServiceRegistry als zentrale Anlaufstelle**

```java
// Alles was ein Mod braucht, kommt aus der ServiceRegistry:
Services services = Services.get();

BlockRegistry    blocks    = services.get(BlockRegistry.class);
EventBus         bus       = services.get(EventBus.class);
RenderGraph      renderer  = services.get(RenderGraph.class);
```

Keine statischen Singleton-Felder. Keine `instance()`-Methoden in Core-Klassen.

### Was das für die Architektur bedeutet

Jede Klasse in `engine-core` muss fragen: *"Könnte ein Mod das überschreiben oder erweitern wollen?"* Wenn ja → Event feuern, Registry-Eintrag, oder Interface.

Ab **Phase 0** brauchst du dafür:
- `engine-api/` als separates Gradle-Modul (Interfaces + Events + Registries)
- `EventBus` + `Registry<T>` + `ServiceRegistry` als Core-Infrastruktur
- Plugin-Loader mit isolierten ClassLoadern (`ModLoader`, `ModContainer`)

### Package-Struktur (ergänzt)

```
ISVE/
├── api/                    ← Nur Interfaces + Events + Registries
│   └── src/main/java/isve/
│       ├── event/          ← EventBus, EventListener, alle Events
│       ├── registry/       ← Registry<T>, ResourceKey, Identifier
│       ├── service/        ← ServiceRegistry, Service interface
│       ├── block/          ← BlockType interface
│       ├── world/          ← World interface (read-only für Mods)
│       ├── render/         ← RenderPass, RenderGraph API
│       └── network/        ← Packet interface, PacketRegistry
│
├── core/                   ← Implementierung (privat, kein Mod importiert es)
│   └── src/main/java/isve/
│       ├── ... (engine, vulkan, renderer, world, network, streaming, gpu, lod, mod, debug)
│       └── mod/
│           ├── ModLoader.java
│           ├── ModContainer.java
│           └── ClassLoaderIsolation.java
│
└── server/                 ← Headless Server (eigenes Modul)
    └── src/main/java/isve/server/
        ├── Server.java
        └── ...
```

---

## Wichtige Design-Entscheidungen (Warum)

| Entscheidung | Grund |
|---|---|
| Server/Client von Anfang an getrennt | Multiplayer später ohne Architektur-Bruch |
| Vulkan statt OpenGL | Explizite Memory-Kontrolle, Compute-First, kein Legacy-Overhead |
| Camera-relative Rendering | Verhindert Float-Präzisionsverlust bei riesigen Distanzen |
| GPU Memory Pools statt per-Chunk-Alloc | Keine Fragmentierung, keine Latenz-Spikes |
| Zstandard für Persistenz | Sehr schnelle Dekompression + gute Kompression, Dictionary-Support |
| Compute Raytracing primär | Das Problem ist effizientes Traversal, nicht Ray-Intersection |
| Shader-Pack-System | User maximale Kontrolle, Performance nach Bedarf |
| Render Graph von Anfang an | Vulkan Resource Transitions werden sonst unkontrollierbar |
| Lokaler DDA | Niemals riesige Float-Koordinaten traversieren |
| Hierarchische Occupancy | >99% der Welt ist leer – das muss der Ray sofort sehen |

---

## Build & Verifikation

```bash
./gradlew build
```

Test:
```bash
./gradlew test
```

Shader Hot-Reload: `F5` im Spiel (neu kompilieren ohne Engine-Neustart)

---

## In-Engine Profiler (von Anfang an)

```
FPS             240
Frame           4.16 ms

CPU
World           0.31 ms
Streaming       0.42 ms
Generation      0.11 ms

GPU
Ray tracing     2.01 ms
Lighting        0.72 ms
Post            0.28 ms

Traversal
Rays            2.07 M
Hierarchy       8.1 M
Voxel steps     1.2 M
Skipped volume  99.7%
```

### Debug Visualizations (`F1`–`F8`)

| Taste | Ansicht |
|---|---|
| F1 | Normal rendering |
| F2 | LOD visualization (rot/gelb/grün/blau) |
| F3 | Chunk boundaries |
| F4 | Brick occupancy |
| F5 | Hierarchy (Shader Hot-Reload) |
| F6 | Ray traversal debug |
| F7 | GPU cache |
| F8 | Streaming |

---

## RenderDoc – GPU-Frame-Capture zur Rendering-Analyse

RenderDoc ist ein GPU-Debugging-Tool das komplette Frames aufzeichnen und analysieren lässt. Funktioniert mit Vulkan genauso wie mit OpenGL. Unverzichtbar für Rendering-Debugging (Compute-Shader-Analyse, Pipeline-State-Checks, Buffer-Inspektion).

### Starten

```bash
./run-debug.sh   # Setzt NVIDIA + LD_PRELOAD automatisch (für ISVE neu schreiben!)
```

Das originale `run-debug.sh` liegt in `references/code/run-debug.sh` als Referenz. Die neue KI schreibt sich daraus eine Vulkan-kompatible Version.

Alternativ: RenderDoc UI öffnen, `ISVE/core/build/...` als executable einstellen, Vulkan als API wählen.

### Capture

- **F12** im Spiel → Frame wird aufgezeichnet
- Speicherort: `/tmp/RenderDoc/isve_YYYY.MM.DD_HH.MM_frameNNNNN.rdc`

### Python-API (für automatisierte Analyse)

```bash
PYTHONPATH=~/.local/renderdoc-build/renderdoc/build/lib python3
```

```python
import renderdoc as rd
cap = rd.OpenCaptureFile()
cap.OpenFile('/tmp/RenderDoc/datei.rdc', '', None)
status, controller = cap.OpenCapture(rd.ReplayOptions(), None)

# Texturen
textures = controller.GetTextures()
for t in textures:
    print(f'{t.resourceId}: {t.width}x{t.height} {t.format.Name()}')

# Pipeline-State (Vulkan)
controller.SetFrameEvent(eventId, True)
pipe = controller.GetPipelineState()
ds = pipe.GetDepthTestState()
print(f'Depth test: {ds.depthEnable}, func={ds.depthFunction}')

# Texture-Daten auslesen
tex_data = controller.GetTextureData(resourceId, rd.Subresource(0, 0, 0))

# Buffer-Daten auslesen (SSBO, UBO, VBO)
buf_data = controller.GetBufferData(resourceId, 0, byteSize)

# Kamera aus View-Matrix extrahieren
# (R^T * Translation = eye position)
```

### Nützlich für ISVE

- **Compute-Shader-Debugging** – Ray-Dispatch, Workgroup-Grösse, Shared Memory prüfen
- **SSBO-Inspektion** – GPU Hash Table, Chunk Pool, Node Pool-Inhalte validieren
- **Pipeline-State** – Shader-Bindings, Descriptor Sets, Push Constants prüfen
- **Depth-Buffer** – Reverse-Z (D32F) verifizieren, Precision-Test
- **LOD-Übergänge** – Sichtbare Pop-In-Artefakte im Capture analysieren
- **Frame-Timing** – GPU-Zeit pro Pass im Render Graph messen

### Aktuelles Capture

| Feld | Wert |
|---|---|
| Datei | – (noch kein Capture) |
| Datum | – |
| Frame | – |
| Verzeichnis | `/tmp/RenderDoc/` |

---

## Branch-Strategie

Niemals direkt auf `main` arbeiten. `main` ist heilig und wird nur über Pull Requests verändert.

### Branch-Typen

| Typ | Prefix | Wofür |
|---|---|---|
| Feature / Todo | `feat/` | Alles aus TODOS.md – Features, Bugfixes, Tasks |
| Experiment | `exp/` | Wenn unklar ob es funktioniert (kann verworfen werden) |
| Chore | `chore/` | Setup, Config, Dependencies, Docs |

### Workflow

1. KI bekommt einen Task → sagt User: `git switch -c feat/kurzbeschreibung`
2. KI arbeitet auf dem Branch, gibt Commands zum Ausführen (nie selbst commiten)
3. Fertig → KI sagt: `gh pr create --title "..." --body "..."` (optional)
4. User merged PR auf GitHub oder lokal, löscht den Branch
5. Nach Merge: `git switch main && git pull` und ggf. `git branch -D feat/...`

### Kein Commit, kein Merge durch die KI

Die KI darf nur Anweisungen geben, nie selbst ausführen:
- `git add -A && git commit -m "..."`
- `git push -u origin feat/...`
- `gh pr create --title "..." --body "..."`

---

## Arbeitsregeln für die KI

1. **Kein Commit ohne Aufforderung** – auch kein Stage, Push, PR, Amend.
2. **Keine Emojis, keine Code-Kommentare** – ausser der User verlangt es.
3. **Namen immer erklärend** – keine Abkürzungen oder Truncations (`vert` → `vertex`). Domain-Standard (GPU, AABB, FOV, LOD) sind erlaubt.
4. **Keine Optimierung ohne Benchmark** – oder klar definierte algorithmische Begründung.
5. **Nach jeder Änderung:** Dieses Dokument aktuell halten – veraltete Einträge löschen, neue Entscheidungen ergänzen.
6. **Jede Kernkomponente bekommt Tests** – DDA, Ray-AABB, Hash Table, LOD Selection, Coordinate Conversion, Streaming Priority.
7. **CPU vs GPU Traversal testen** – Beide müssen bei identischem Ray denselben Voxel treffen.

## TODOS.md – Planung & Session-Überbrückung

Die `TODOS.md` ist das zentrale Arbeitsdokument. Sie existiert **neben** der Handoff.md und enthält den aktuellen Stand der Arbeit – task-genau, nicht architektonisch.

### Zweck

- **Compaction-Proof**: Nach einer Context-Compression liest die KI als erstes die TODOS.md und weiss sofort, wo sie weitermachen muss.
- **Detail-Ebene**: Jeder Eintrag ist so gross, dass eine KI-Session ihn in einem Durchgang schaffen kann.
- **Dokumentation = Referenzen**: Kein Inline-Kopieren von Architektur. Jeder Eintrag referenziert die Quelle (`Handoff.md §X`, `REFERENCE_GUIDE.md §Y`, `Infinite_Sparse_Voxel_Engine.md §Z`).

### Format

```markdown
# TODOS – Infinite Sparse Voxel Engine

Stand: 2026-07-30
Aktiver Task: Phase 2 – Camera-relative Rendering implementieren ← NUR DAS BEARBEITEN
Letzte Datei: Camera.java
Nächster Schritt: Testen ob Float-Präzision bei 10km Distanz reicht

---

## Phase 2 – Kamera
### Wartend (noch nicht angefangen)
- [ ] Kamera-Float-Präzision bei grosser Distanz testen
      Referenz: Handoff.md §"Camera-relative Rendering"
      Abhängig von: –

### Aktiv (wird gerade bearbeitet)
- [ ] Camera-relative Rendering einbauen ← Aktiver Task
      Referenz: Handoff.md §"Camera-relative Rendering"
      Abhängig von: oben

---

## Phase 3 – Minimaler Voxel Renderer
- [ ] DDA-GPU-Implementierung
      Referenz: REFERENCE_GUIDE.md §Phase 3-4, raytracing.comp Z.215-260
      Abhängig von: Phase 2 abgeschlossen
- [ ] Ray Generation in Compute Shader
      Referenz: REFERENCE_GUIDE.md §Phase 3-4, raytracing.comp Z.183-199
- [ ] Block-Color-Tabelle auf GPU
      Referenz: REFERENCE_GUIDE.md §Phase 3-4, raytracing.comp Z.55-80
```

### Regeln

1. **Aktiver Task = einziger Task den die KI bearbeiten darf** – Der `Aktiver Task`-Header im TODOS.md definiert EXAKT einen Task. Nach Compaction macht die KI **nur** diesen Task weiter. Wenn `Aktiver Task` leer ist oder fehlt: **Nicht selbstständig weitermachen** – stattdessen den User fragen "Was soll ich als nächstes tun?".
2. **Fertige Tasks löschen** – Wenn ein Task abgeschlossen ist, wird der Eintrag aus TODOS.md gelöscht. Nicht fertige Tasks bleiben stehen.
3. **Aktiv-Sektion** – Die Phase des aktiven Tasks bekommt eine `Aktiv (wird gerade bearbeitet)`-Sektion. Alle anderen offenen Tasks der Phase stehen in `Wartend (noch nicht angefangen)`. Die KI verschiebt einen Task von Wartend → Aktiv wenn sie mit dem vorherigen Aktiven fertig ist und der User bestätigt hat.
4. **Planen = anhängen + sortieren** – Wenn die KI neue Features plant, hängt sie Todos ans Ende der passenden Phase und sortiert die ganze Phase nach Dependency-Reihenfolge.
5. **Nur der User startet einen neuen Task** – Die KI beendet den Aktiven Task (setzt auf Fertig), aber der nächste Task wird erst aktiv wenn der User "Mach weiter" oder einen neuen Task nennt. Die KI wählt nie selbstständig den nächsten Task aus.
6. **BLOCKER-Tag** – Wenn die KI nicht weiterweiss (User-Entscheidung nötig, fehlende Ressource, etc.), markiert sie den Eintrag mit `[BLOCKER]` und einer kurzen Beschreibung. Der Task bleibt aktiv.
7. **Keine Architectural-Rules in TODOS** – Architektur gehört in Handoff.md, TODOS referenziert nur.

---

## Was aus der alten Engine übernommen werden darf (als Referenz)

Unter `references/` liegt die `REFERENCE_GUIDE.md`. Sie beschreibt für jede Entwicklungsphase (Phase 0–23) welche Dateien aus dem alten Projekt (`references/code/`) relevant sind, was genau übernommen werden kann und was nicht. Sie erklärt in sehr großem Detail wie das gesamte Projekt implementiert werden soll mit allen wichtigen Regeln – eine detaillierte Situations-basierte Anleitung zur Nutzung des alten Codes als Algorithmus-Archiv.

**Direkt als Referenz (siehe REFERENCE_GUIDE.md für Details pro Phase):**
- DDA-Grundalgorithmus
- Brick Occupancy
- Ray Generation
- Block-Color/Material-Logik
- Kamera-Mathematik
- Getestete GLSL-Berechnungen

**Nicht übernehmen:**
- World-Datenstruktur
- Globale World-Arrays
- Alte Chunk/Brick-Verwaltung
- Alte GPU-Allocation
- Alte Render-Loop-Architektur
- Alte Synchronisation
- Alte World-Bounds
- OpenGL-spezifischer Code

---

## Workflows (Skills)

Die Workflows leben in eigenen Skills unter `.opencode/skills/`:

| Skill | Trigger | Beschreibung |
|---|---|---|
| `post-code-change-check` | Nach jeder Code-Änderung | Handoff.md, TODOS.md und Skills aktuell halten |
| `todos-check` | "Update Todos" | TODOS.md-Format und Aktiven Task verifizieren |
| `renderdoc-capture-update` | "Neues Capture" | Capture-Tabelle in Handoff.md + Python-Analyse |
| `sync-reference-guide` | Code aus references/ adaptiert | REFERENCE_GUIDE.md-Status aktualisieren |
| `phase-transition` | Phase abgeschlossen | TODOS.md cleanen + nächste Phase vorbereiten |

---

## Die Zielarchitektur in einem Bild

```
                     INFINITE WORLD
                           │
                           ▼
                  ┌─────────────────┐
                  │   Disk / World   │
                  └────────┬────────┘
                           │
                      Streaming
                           │
                           ▼
                  ┌─────────────────┐
                  │    CPU Cache     │
                  └────────┬────────┘
                           │
                    GPU Upload Queue
                           │
                           ▼
                  ┌───────────────────┐
                  │    GPU Memory      │
                  │       Pools        │
                  └─────────┬──────────┘
                            │
                            ▼
                  ┌───────────────────┐
                  │ Sparse Hierarchy   │
                  │                    │
                  │ Region             │
                  │   ↓               │
                  │ ChunkGroup         │
                  │   ↓               │
                  │ Chunk              │
                  │   ↓               │
                  │ Brick              │
                  │   ↓               │
                  │ Voxel              │
                  └─────────┬──────────┘
                            │
                            ▼
                          RAY
                            │
                 ┌──────────┴──────────┐
                 │                     │
               EMPTY                  DATA
                 │                     │
                 ▼                     ▼
               SKIP                 TRAVERSE
                                       │
                                       ▼
                                    LOD / DDA
                                       │
                                       ▼
                                      HIT
```

## Wichtigste Kennzahl

Nicht FPS. Sondern:

```
GPU milliseconds per frame
average traversal work per pixel
```

Ziel:

```
Resolution:       2560 × 1440
Pixels:           3.69 M
Average hierarchy steps:  sehr niedrig
Average voxel steps:      sehr niedrig
Empty space skipped:      >99%
GPU frame time:           <5 ms
```

---

## Zugehörige Dokumente

| Dokument | Pfad | Inhalt |
|---|---|---|
| **MASTERPLAN** | `Infinite_Sparse_Voxel_Engine.md` | Vollständige Architektur-Beschreibung |
| **REFERENCE GUIDE** | `references/REFERENCE_GUIDE.md` | Situations-basierte Anleitung: wann welcher Teil des alten Codes als Referenz dient – mit detaillierten Phasen-Zuordnungen, Übernahme-Regeln und Code-Auszügen |
| **Projektordner** | `ISVE/` | Root-Verzeichnis des neuen Projekts |
