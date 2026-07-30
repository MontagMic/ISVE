# Reference Guide – Altes Projekt (OpenGL Minecraft Clone)

> **Ziel dieses Dokuments:** Einer KI, die nichts über das alte Projekt weiß, zu erklären, in welchen Situationen sie sich die alten Quellen ansehen soll – und was sie daraus übernehmen darf, ohne vom Masterplan (`Infinite_Sparse_Voxel_Engine.md`) abzuweichen.

---

## 1. Was war das alte Projekt?

Ein **Minecraft-artiger Voxel-Renderer** in **Java 21 + LWJGL (OpenGL 4.3)** mit:

- Deferred Rendering (GBuffer → Lighting Pass)
- GPU-driven Rendering (Compute Shader für Frustum Culling + Indirect Draw)
- Experimentellem GPU-Raytracing (Compute Shader mit hierarchischem DDA)
- Chunk-basierter Welt (16×64×16), Perlin-Noise-Terrain, Mesh-basierte Blöcke
- Chat-System, F3-Debug-Overlay, Glyph-Text-Rendering

**Das alte Projekt wird NICHT kopiert. Es dient nur als Algorithmen-Referenz.**

---

## 2. references/code/ – Was liegt wo?

Im Ordner `references/code/` liegen **alle Java- + Shader-Dateien flach** (ohne Package-Ordner). Hier die wichtigsten:

| Datei | Enthält |
|---|---|
| `raytracing.comp` | **Hierarchischer DDA (GPU)** – L0/L1/L2 Occupancy-Skipping, Block-Hit, Normalen, Beleuchtung |
| `BrickMap.java` | **CPU-seitiger Occupancy-Aufbau** – Aus Chunk-Daten Brick-Masks + L1/L2-Hierarchie berechnen |
| `BlockPalette.java` | **Bitpacking-Palette** – Block-IDs dynamisch auf 1-32 Bit komprimieren |
| `Camera.java` | **6DOF-Kamera** – Yaw/Pitch, WASD, Freecam, View-Matrix |
| `Matrix4.java` | **Eigene Matrix-Bibliothek** – lookAt, perspective (reverse-Z), invert |
| `Noise.java` | **Perlin-Noise 2D** – Deterministische Terrain-Generierung |
| `Constants.java` | **Block-ID-Konstanten** – AIR=0, GRASS=1, DIRT=2, STONE=3, Farben |
| `Frustum.java` | **6-Ebenen-Frustum Culling** – containsAABB(), Debug-Visualisierung |
| `World.java` | **Alte Welt-Struktur** – ConcurrentHashMap + generateChunksAround (NICHT ÜBERNEHMEN) |
| `Chunk.java` | **Alter Chunk** – 16×64×16, Y-hardcodiert (NICHT ÜBERNEHMEN) |
| `App.java` | **Alte Renderloop** – deferred shading Pipeline (NICHT ÜBERNEHMEN) |
| `Section.java` | **Mesh-Generierung** – Block → Dreiecke (NICHT ÜBERNEHMEN) |
| `RaytraceRenderer.java` | **CPU-Seite Raytracing** – Lädt BrickMap in SSBOs, dispatched Compute Shader |
| `Settings.java` | Render Distance, FOV, Sensitivity |
| `GLCalls.java` | Pattern für API-Call-Wrapping + automatische Metrics |
| `run-debug.sh` | **RenderDoc-Startskript** – NVIDIA + LD_PRELOAD, als Vorlage für ISVE-eigenes run-debug.sh |

---

## 3. Wann welche Datei anschauen

### Phase 0-1: Vulkan-Projekt aufsetzen (Fenster + Compute)

Hier gibt es **nichts aus dem alten Projekt zu übernehmen**. Das alte nutzt OpenGL, das neue baut mit Vulkan. Nur die Projektstruktur (`settings.gradle`, `build.gradle`) kann als Orientierung dienen.

**Einzige Ausnahme:** `run-debug.sh` – das RenderDoc-Startskript. Es dient als Vorlage für ein Vulkan-kompatibles `run-debug.sh` im ISVE-Projekt (Anpassung: Classpath, Main-Klasse, ggf. Vulkan-Layer).

### Phase 2: 6DOF-Kamera

→ **`Camera.java`** lesen.

Übernehmen:
- `handleInput()` – Yaw/Pitch-Berechnung, WASD-Vektor-Zerlegung, Freecam-Toggle
- `getViewMatrix()` – Forward-Vektor aus Yaw/Pitch (Zeilen 92-94)
- `getProjectionMatrix()` – Perspektiv-Matrix-Aufruf (ersetzt durch JOML)

Anpassung:
- `Matrix4` → `org.joml.Matrix4f` ersetzen
- FloatBuffer → Vulkan-kompatible Upload-Struktur
- Y-Achse: Im alten Projekt ist Y-down (Processing-Kompatibilität), im neuen ist Y-up

### Phase 3-4: Minimaler Voxel-Renderer + Brick Occupancy

→ **`raytracing.comp`** lesen (die wichtigste Datei überhaupt).

Übernehmen (1:1 adaptierbar):
- **Zeilen 55-80**: `blockColor()` – Material-Farbtabelle (als Material-Property-Map)
- **Zeilen 87-109**: `floorDiv4/32/256()` – Integer-Division für negative Koordinaten (wichtig für infinite world!)
- **Zeilen 116-122**: `index3D()` – 3D→1D Index-Umrechnung
- **Zeilen 129-159**: `exitDistance()` – Brick/Node-exit-Distanz (wichtig für hierarchisches Skipping)
- **Zeilen 183-199**: **Ray-Generierung** – aus Kamera-Vektoren + UV Screen-Coords → World Ray
- **Zeilen 215-260**: **DDA-Initialisierung** – tMax/tDelta für axis-aligned Ray Marching
- **Zeilen 281-754**: **Hierarchische Ray-Schleife** – L2 → L1 → L0 → Block mit Occupancy-Skipping + DDA-Step
- **Zeilen 653-696**: **Normalen-Berechnung + Beleuchtung** – aus entryAxis → Normal → Diffuse + Ambient

Nicht übernehmen (alte Architektur):
- `worldOffset`/`worldSize` als globale Bounds → durch infinite Chunk-Coords ersetzen
- `MAX_STEPS=600` als hartes Limit → durch dynamische Distanz ersetzen
- Block-Index aus `(cell + offset)` → durch GPU-Hash-Table-Lookup ersetzen

### Phase 4: Brick Occupancy CPU-Seite

→ **`BrickMap.java`** lesen.

Übernehmen:
- **Gesamter Konstruktor (Zeilen 18-122)**: Der Algorithmus, aus Chunk-Voxeldaten eine 3-Ebenen-Occupancy zu bauen, ist direkt übertragbar
- Occupancy-Aufbau L0 (Zeilen 58-68): `4³ Brick → 1 Bit (occupied/empty)`
- Occupancy-Aufbau L1 (Zeilen 71-95): `8×8×8 Bricks → 1 Bit`
- Occupancy-Aufbau L2 (Zeilen 98-122): `8×8×8 L1-Nodes → 1 Bit`
- `toSsboBuffer()`/`toOccupancySsboBuffer()`: ByteBuffer-Konvertierung (für Vulkan auf `BufferUtils`/`ByteBuffer` anpassen)

Anpassung:
- Im alten Projekt: feste World-Größe + offset → im neuen: chunk-relative, dynamisch
- Im alten: `int` pro Occupancy-Eintrag → im neuen: `long` (Bit-Masks) oder `uint` (packed)
- Erweiterung auf 6 Ebenen (Brick → Chunk → ChunkGroup → Region → MegaRegion)

### Phase 5: Chunk-Architektur CPU

→ **`BlockPalette.java`** lesen.

Übernehmen:
- **Komplettes Bitpacking-Prinzip**: Palette + Bit-breite pro Chunk + dynamische Erweiterung
- `get(index)` (Zeilen 27-33): Aus `long[]` + Bit-Shifting den Wert extrahieren
- `set(index, blockId)` (Zeilen 35-42): Palette-Index finden, in Bit-Feld schreiben
- `findOrAdd(blockId)` (Zeilen 44-71): Palette erweitern + Daten neu packen wenn Bits benötigt werden
- `ceilLog2(x)` (Zeilen 73-78): Minimale Bit-Breite berechnen

Anpassung:
- `long[]` + `HashMap` → **`ByteBuffer`/native memory** + `Int2IntOpenHashMap` (FastUtil)
- Volumen von 16×64×16 → konfigurierbare Chunk-Größe (z.B. 16³)
- Keine Package-private + Processing-Marker → saubere API

### Phase 6-7: GPU Chunk Pool + Hash Table

Keine direkte Referenz im alten Code. Der Masterplan beschreibt die GPU-Hash-Table (§13-14) und den GPU-Pool (§40).

### Phase 8: Lokaler DDA

→ **`raytracing.comp`** Zeilen 215-754 als Vorlage.

Der DDA-Algorithmus bleibt **exakt gleich**, nur dass er jetzt innerhalb eines Chunks operiert (0…chunkSize) statt auf globalen Koordinaten.

### Phase 9-10: Hierarchische Occupancy + Traversal

→ **`raytracing.comp`** Zeilen 300-627 (L2 → L1 → L0 Skipping) + **`BrickMap.java`** (CPU-Aufbau).

Das alte Projekt hat 3 Ebenen (L0=4³, L1=32³, L2=256³). Im neuen Projekt wird das auf 6 Ebenen erweitert. Der Algorithmus pro Ebene bleibt identisch.

### Phase 13: Persistenz (Zstd)

→ Keine direkte Code-Referenz (altes Projekt hat keine Persistenz). Die Idee kommt aus dem Masterplan (§13).

### Phase 16+: Weitere Phasen

Keine direkten Referenzen mehr. Die alten Shader (`gbuffer.*`, `deferred.*`) sind für Mesh-Pipeline und werden nicht übernommen.

---

## 4. Was darf man NIE aus dem alten Projekt übernehmen

| Komponente | Warum nicht |
|---|---|
| **Welt-Struktur** (`World.java`) | `ConcurrentHashMap<ChunkPosition, Chunk>` + `chunkArray` + zentrale `generateChunksAround()`-Schleife – das alte "N Chunks um Spieler laden"-Prinzip |
| **Chunk-Format** (`Chunk.java`) | 16×64×16 (Y-Hardcodiert), Heightmap-Terrain, Minecraft-Y-Bounds |
| **Mesh-Pipeline** (`Section.java`, `WorldMeshBuffer.java`, `BlockModel.java`, `BlockModelRegistry.java`) | Dreiecks-basierte Geometrie – die neue Engine ist raytracing-basiert |
| **Renderloop** (`App.java`) | OpenGL-deferred-shading + CPU-seitiges collectAndUpload für Meshes |
| **OpenGL-Ressourcen** (`FrameBuffer.java`, `UniformBuffer.java`, `TextureAtlas.java`, `ShaderProgram.java`) | OpenGL → Vulkan ist ein kompletter API-Wechsel |
| **Glyph-System** (`GlyphAtlas.java`, `GlyphBaker.java`, `GlyphStore.java`) | Wird durch Vulkan-Text-Rendering oder ImGui ersetzt |
| **ChatSystem.java**, **Hud.java** | Game-Logic, nicht Engine-Kern |
| **JsonParser.java** | Wird durch eine Bibliothek (z.B. Gson) ersetzt |
| **ResourceUtils.java** | Trivial, selbst schreiben |

---

## 5. Kurz-Referenz nach Situation

| Du sollst … | Schau in … | Übernehme … |
|---|---|---|
| Einen Ray durch Voxel schicken | `raytracing.comp` | DDA-Kern, tMax/tDelta, Hierarchical Skip, Block-Hit, Normal |
| Occupancy-Daten bauen | `BrickMap.java` | 4³-Masking, L1/L2-Aggregation, SSBO-Konvertierung |
| Block-Daten komprimieren | `BlockPalette.java` | Bitpacking, dynamische Palette, Re-Packing |
| Kamera-Bewegung | `Camera.java` | Yaw/Pitch, WASD, Forward-Vektor |
| Matrix-Mathe | `Matrix4.java` | `lookAt()`, `makePerspective()` (reverse-Z) |
| Frustum-Culling | `Frustum.java` | `containsAABB()` (6 Ebenen) |
| Terrain-Noise | `Noise.java` | Perlin-Implementierung |
| Ein Raytracing-Prototype | `RaytraceRenderer.java` + `raytracing.comp` | Wie CPU und GPU kommunizieren |
| Eine Material-Tabelle | `raytracing.comp:blockColor()` + `Constants.java` | Block-ID → Farbe |
| GPU-Call-Wrapping | `GLCalls.java` | Das Pattern (nicht den Code) |
