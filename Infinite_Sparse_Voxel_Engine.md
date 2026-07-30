MASTERPLAN – Infinite Sparse Voxel Engine
0. Primäres Ziel der Engine

Entwicklung einer hochperformanten, vollständig 3D-skalierbaren Voxel-Engine in Java, die eine praktisch unendliche Welt in X-, Y- und Z-Richtung darstellen kann und dabei auch bei gigantischen Sichtweiten hohe und stabile FPS erreicht.

Die Engine soll nicht einfach „Minecraft mit größeren Chunks“ sein.

Sie soll auf dem Prinzip basieren:

Je weiter ein Ray durch die Welt reist, desto weniger Arbeit darf er pro Weltvolumen verrichten.

Die Engine soll deshalb eine hierarchische Sparse-Voxel-Architektur (Sparse Voxel Architecture) verwenden.

1. Was maximiert wird

Die Engine soll nicht einfach „möglichst viele FPS“ haben.

Wir optimieren gleichzeitig mehrere Größen.

Primärziele
Frame Time minimieren
Ray Traversal Work minimieren
GPU Memory Bandwidth minimieren
VRAM-Verbrauch minimieren
CPU-GPU-Synchronisation minimieren
Streaming-Stalls vermeiden
GC Pressure minimieren
Skalierbarkeit der Render Distance maximieren
Zielbild

Die Engine soll theoretisch mit:

        X
        │
        │
        │
        ●──────────── Z
       /
      /
     Y

arbeiten können.

Es soll keine künstliche Minecraft-artige Weltgrenze geben.

Nicht:

X = -30.000 ... +30.000
Z = -30.000 ... +30.000
Y = 0 ... 320

sondern konzeptionell:

X = sehr groß / praktisch unbegrenzt
Y = sehr groß / praktisch unbegrenzt
Z = sehr groß / praktisch unbegrenzt

Natürlich ist jeder konkrete Datentyp endlich. Deshalb wird die Weltarchitektur so gebaut, dass die Engine nicht von einer einzelnen großen float-Koordinate abhängt.

2. Technologische Basis

Da Java die einzige feste Vorgabe ist, würde ich die restlichen Technologien nicht an deiner bisherigen Engine ausrichten.

Programmiersprache

Java 21+

Die Engine sollte möglichst:

primitive Datenstrukturen verwenden
wenige temporäre Objekte erzeugen
keine per-frame Object Allocation verwenden
große Datenmengen über ByteBuffer / native memory verwalten
3. Graphics API: Vulkan statt OpenGL

Hier würde ich tatsächlich einen Bruch mit deiner bisherigen Engine machen.

Deine aktuelle Engine verwendet OpenGL Compute Shader.

Für die neue Engine würde ich Vulkan als primäre Graphics API wählen.

LWJGL bietet direkten Zugriff auf Vulkan und GLFW; Vulkan ist eine Low-Level-API mit expliziter Kontrolle über GPU-Ressourcen, Queues, Synchronisation und Compute. Die aktuelle Vulkan-Spezifikation ist Vulkan 1.4.

Das passt sehr gut zu deinem Ziel.

Stack
Java
 │
 ├── LWJGL
 │    ├── Vulkan
 │    ├── GLFW
 │    └── optional OpenAL
 │
 ├── JOML
 │
 ├── FastUtil
 │
 └── Zstandard

LWJGL stellt die nativen Vulkan- und GLFW-APIs direkt aus Java bereit.

Für Persistenz/Chunk-Kompression würde ich Zstandard verwenden; Zstd ist speziell auf hohe Dekompressionsgeschwindigkeit und gute Kompression ausgelegt und unterstützt auch Dictionaries für kleine, ähnliche Datenblöcke.
4. Wichtige Architekturentscheidung

Die Engine darf nicht so aussehen:

World
 └── byte[] giantWorld

und auch nicht:

World
 └── HashMap<ChunkPosition, Chunk>

als zentrale GPU-Architektur.

Stattdessen:

                    WORLD
                      │
          ┌───────────┴───────────┐
          │                       │
       CPU World              GPU World
          │                       │
          ▼                       ▼
   Sparse World DB          Sparse GPU Cache
          │                       │
          ▼                       ▼
      Streaming            Hierarchical Lookup
                                  │
                                  ▼
                           Ray Traversal
5. Weltkoordinatensystem

Das ist eine der wichtigsten Entscheidungen überhaupt.

Niemals:
float worldX;
float worldY;
float worldZ;

als globale Position.

Stattdessen:

record ChunkCoord(long x, long y, long z) {}

und:

Vector3f localPosition;

Beispiel:

Chunk:
    X = 1,245,382
    Y = -93
    Z = 8,731,291

Local:
    X = 4.32
    Y = 12.71
    Z = 8.91
6. Camera-relative Rendering

Die GPU bekommt keine riesigen absoluten Floating-Point-Werte.

Stattdessen:

World position
      │
      ▼
World integer coordinates
      │
      ▼
Camera-relative coordinates
      │
      ▼
GPU float

Die Kamera befindet sich für den Renderer praktisch immer bei:

(0,0,0)

und die Welt wird relativ zu ihr dargestellt.

Das verhindert Float-Präzisionsprobleme bei gigantischen Distanzen.

7. Die grundlegende Weltstruktur

Die Welt bekommt mehrere Ebenen.

Eine mögliche Startkonfiguration:

LEVEL 0
Voxel
1³

LEVEL 1
Brick
4³

LEVEL 2
Chunk
16³

LEVEL 3
ChunkGroup
64³

LEVEL 4
Region
256³

LEVEL 5
MegaRegion
1024³

Diese Größen sind Konfigurationswerte, keine unumstößlichen Regeln.

Die Architektur darf nicht davon abhängen, dass ein Chunk exakt 16³ groß ist.

8. Das wichtigste Prinzip: Sparse Storage

Die Welt darf keine leeren Bereiche speichern.

Beispiel:

        1024³ Region

┌────────────────────────────┐
│                            │
│                            │
│          EMPTY             │
│                            │
│                     ██     │
│                    ████    │
│                   █████    │
│                            │
└────────────────────────────┘

Ein leerer Bereich bekommt:

kein Voxel Array
keinen Chunk
keinen GPU Speicher

sondern lediglich:

EMPTY

Das ist entscheidend.

9. Hierarchische Occupancy

Jede Ebene bekommt eine Belegungsinformation.

Zum Beispiel:

MegaRegion
    ↓
Region
    ↓
ChunkGroup
    ↓
Chunk
    ↓
Brick
    ↓
Voxel

Wenn eine gesamte Region leer ist:

Region = EMPTY

Der Ray kann sie komplett überspringen.

10. Der zentrale Renderer

Der Renderer basiert auf einem hierarchical ray traversal.

Nicht:

Ray
 ↓
Voxel
 ↓
Voxel
 ↓
Voxel
 ↓
Voxel

sondern:

Ray
 ↓
MegaRegion
 ↓
Region
 ↓
ChunkGroup
 ↓
Chunk
 ↓
Brick
 ↓
Voxel

Der Ray geht immer nur so tief wie nötig.

11. Beispiel

Ein Ray fliegt:

100 km

durch eine fast komplett leere Welt.

Ein schlechter Renderer macht:

100.000.000 Voxel-Tests

Unser Renderer soll ungefähr machen:

MegaRegion Test
     ↓
EMPTY
     ↓
riesiger Sprung

MegaRegion Test
     ↓
EMPTY
     ↓
riesiger Sprung

...

Region Test
     ↓
MIXED
     ↓
weiter hinein

ChunkGroup Test
     ↓
EMPTY
     ↓
Sprung

Chunk
     ↓
Brick
     ↓
Voxel

Das ist der Kern der gesamten Engine.

12. GPU-Datenstruktur

Ich würde eine flache GPU-Repräsentation verwenden.

Zum Beispiel:

struct Node {
    ivec3 origin;
    uint childMask;
    uint childBase;
    uint data;
};

Die genaue Struktur wird später anhand von GPU-Memory-Alignment und Profiling optimiert.

Wichtig ist:

Node
 ├── occupancy
 ├── child information
 └── data pointer/index
13. Keine lineare Chunk-Suche

Nicht:

for (int i = 0; i < chunkCount; i++)

Stattdessen:

Chunk coordinate
       │
       ▼
     hash
       │
       ▼
GPU hash table
       │
       ▼
Chunk ID

Das ermöglicht einen nahezu konstanten Lookup.

14. GPU Hash Table

Eine mögliche Struktur:

struct ChunkSlot {
    ivec3 coord;
    uint dataIndex;
    uint flags;
};

Der Hash:

(x,y,z)
   ↓
64-bit hash
   ↓
table index

Collision Handling:

open addressing

Die konkrete Hash-Funktion wird später benchmarken.

15. Warum nicht einfach ein gigantisches SSBO?

Weil du sonst irgendwann:

Millionen Chunks

hast.

Die GPU sollte nur wissen:

„Welche Chunks sind momentan relevant und welche Hierarchieknoten existieren?“

Nicht:

„Hier ist die komplette Welt.“

16. GPU Resident Cache

Die Welt ist größer als VRAM.

Deshalb:

                    INFINITE WORLD
                         │
                         ▼
                     SSD/Disk
                         │
                         ▼
                      RAM
                         │
                         ▼
                    GPU Cache
                         │
                         ▼
                     Renderer

Nur ein Teil der Welt ist GPU-resident.

17. Drei Speicherstufen
Storage

Extrem große Welt:

SSD
CPU Cache

Aktuell relevante Umgebung:

RAM
GPU Cache

Aktuell benötigte Renderdaten:

VRAM
18. Streaming-System

Streaming muss vollständig asynchron sein.

Main Thread
    │
    ▼
Visibility / Priority
    │
    ▼
Job Queue
    │
    ├──────────────┐
    ▼              ▼
Worker 1        Worker 2
    │              │
    ▼              ▼
Generation      Generation
    │              │
    └──────┬───────┘
           ▼
       Upload Queue
           │
           ▼
         GPU
19. Worker Threads

Die Worker sollen:

Terrain generieren
Chunks laden
Chunks speichern
LOD-Daten erzeugen
Occupancy erzeugen
Kompression/Dekompression durchführen

Der Render Thread darf niemals auf diese Operationen warten.

20. Garbage Collector vermeiden

Die Engine sollte nicht ständig:

new Chunk(...)
new Vector3f(...)
new byte[]
new Job(...)

machen.

Stattdessen:

Object Pools
ByteBuffer Pools
Job Pools
Chunk Metadata Pools

und primitive Collections.

Für Maps/Sets:

FastUtil
21. Chunk-Daten

Ein Chunk könnte intern beispielsweise:

16 × 16 × 16

haben.

Bei einem einfachen byte-Voxel:

4096 bytes

Das ist schön klein.

Aber später:

palette
bit packing
compression
material metadata

optimieren.

22. Palette-System

Statt:

voxel = int

könnte ein Chunk:

palette:
    0 = AIR
    1 = GRASS
    2 = DIRT
    3 = STONE
    4 = SAND

und die Voxel speichern nur:

palette index

Damit können beispielsweise 4 Bit pro Voxel reichen, wenn ein Chunk nur wenige Blocktypen enthält.

23. Occupancy-System

Für jedes 4³ Brick:

64 Voxel

brauchen wir nicht 64 Block-Lookups, um festzustellen:

„Ist hier überhaupt etwas?“

Stattdessen:

occupancy mask

zum Beispiel:

64-bit

oder eine kompaktere hierarchische Darstellung.

24. Der lokale DDA

Der bestehende DDA aus deiner alten Engine wird nicht weggeworfen.

Er wird übernommen und neu implementiert.

Aber:

global DDA

wird zu:

local DDA

innerhalb eines Chunks.

Das hat einen großen Vorteil:

Chunk
┌────────────────┐
│                │
│   DDA          │
│                │
│       Ray →    │
│                │
└────────────────┘

Der DDA muss niemals gigantische Weltkoordinaten traversieren.

25. Brick Traversal

Innerhalb des Chunks:

Chunk
 ↓
4³ Brick
 ↓
Occupancy

Ist das Brick leer:

SKIP

Ist es nicht leer:

Voxel DDA
26. Rendering Pipeline

Ich würde langfristig eine GPU-zentrierte Pipeline bauen:

Frame
 │
 ├── Camera Update
 │
 ├── Streaming Decisions
 │
 ├── GPU Uploads
 │
 ├── Ray Generation
 │
 ├── Hierarchical Traversal
 │
 ├── Lighting
 │
 ├── Temporal Accumulation
 │
 ├── Denoising
 │
 └── Presentation
27. Compute Shader statt klassische Voxel-Meshes

Da dein Ziel ein Raytracing-basierter Voxel Renderer ist:

Voxel → Triangle Mesh

soll nicht der primäre Weg sein.

Stattdessen:

Pixel
 ↓
Ray
 ↓
Voxel hierarchy
 ↓
Hit

Das ermöglicht echte 6DOF-Darstellung ohne eine riesige Mesh-Generierung.

28. Hardware Ray Tracing?

Ich würde nicht voraussetzen, dass dein Voxel Renderer auf Vulkan Ray Tracing basiert.

Warum?

Dein Problem ist nicht:

„Wie schieße ich einen Ray?“

Das kann ein Compute Shader hervorragend.

Dein Problem ist:

„Wie traversiere ich eine riesige sparse Voxelwelt effizient?“

Deshalb:

Primär
Vulkan Compute
Optional später
Vulkan Ray Tracing

für:

Sekundärstrahlen
Schatten
Reflexionen
spezielle Effekte

Das hält die Kernarchitektur flexibel.

29. LOD-System

Jetzt kommt die nächste große Säule.

Die Welt wird nicht überall mit voller Auflösung dargestellt.

Beispiel:

0–128 m
LOD 0

128–512 m
LOD 1

512–2 km
LOD 2

2–8 km
LOD 3

8–32 km
LOD 4

32 km+
Ultra-low LOD

Die Werte sind später dynamisch.

30. LOD anhand Screen-Space

Noch besser:

Nicht nur Entfernung.

Berechne:

projected size

Ein Objekt, das nur 2 Pixel groß wäre, braucht keine hochauflösenden Voxel.

Also:

distance
+
screen size
+
view direction
+
importance

bestimmen die Auflösung.

31. Voxel-LOD

Normale GPU-Mipmaps reichen nicht.

Stattdessen generiert die Engine semantische LOD-Daten.

Beispielsweise:

LOD 0
16³ Voxel

LOD 1
8³ cells

LOD 2
4³ cells

LOD 3
2³ cells

LOD 4
1³ summary

Eine LOD-Zelle kann enthalten:

occupancy
dominant material
density
surface information
32. Fernbereich

Ab einer bestimmten Distanz soll die Engine nicht mehr versuchen, einzelne Blöcke darzustellen.

Stattdessen:

Voxel Terrain
       ↓
Coarse Surface

Beispiel:

Nah:

████████████
████████████
████████████

Fern:

       /\
     /    \
____/      \____

Der Spieler erkennt die Landschaft weiterhin, aber die GPU muss keine einzelnen Voxel untersuchen.

33. Terrain Surface Representation

Für sehr große Distanzen würde ich eine zusätzliche Repräsentation entwickeln.

Mögliche Informationen:

height
density
material
normal
surface confidence

Je nach Spielwelt kann das eine:

Heightfield-Repräsentation
3D-Density-Repräsentation
Coarse voxel surface
Distance field

sein.

Für eine vollständig frei begehbare 3D-Welt darf der Fernbereich nicht ausschließlich Heightfields verwenden.

34. Deshalb Hybrid

Die finale Engine:

Near
    exact voxels

Medium
    coarse voxels

Far
    volumetric/surface LOD

Extreme Far
    extremely coarse world representation
35. Sky und Untergrund

Da dein Ziel 6DOF ist:

keine Sonderbehandlung der Y-Achse im Weltmodell.

Der Spieler kann:

↑
↓
→
←

und die Hierarchie funktioniert identisch.

36. Unendlicher Untergrund

Die Welt kann beispielsweise:

Y = -1.000.000

enthalten.

Das System darf nicht davon ausgehen:

Y >= 0
37. Streaming Priorität

Nicht jeder Chunk ist gleich wichtig.

Priorität:

1. direkt vor Kamera
2. innerhalb aktueller Sichtstrahlen
3. nahe Kamera
4. mittlere Entfernung
5. Fern-LOD
6. Hintergrund

Dadurch bekommt die GPU zuerst die Daten, die wirklich sichtbar werden.

38. Prefetching

Die Engine soll die Kamerabewegung berücksichtigen.

Wenn der Spieler:

→→→

fliegt, lädt das System Chunks vor ihm.

Nicht nur:

Sphere around camera

sondern:

camera position
+
velocity
+
view direction

bestimmen die Streaming-Region.

39. GPU Cache Eviction

Wenn VRAM voll ist:

LRU

oder besser:

priority-based eviction

Beispiel:

Chunk A:
10 m entfernt → KEEP

Chunk B:
100 m entfernt → KEEP

Chunk C:
50 km entfernt → EVICT
40. Keine GPU Allocation pro Chunk

Ganz wichtig.

Nicht:

create GPU resource
chunk appears
destroy GPU resource
chunk disappears

Stattdessen:

GPU Pool
├── slot 0
├── slot 1
├── slot 2
├── ...
└── slot N

Chunk bekommt:

slot ID

und beim Entfernen:

slot → free
41. GPU Memory Allocator

Die Engine sollte einen eigenen GPU Memory Manager besitzen.

Er verwaltet:

Voxel Pool
LOD Pool
Node Pool
Upload Buffers
Readback Buffers

Die Renderpipeline soll nicht überall selbst Speicher allozieren.

42. Vulkan Memory

Vulkan bietet die nötige explizite Kontrolle über GPU-Ressourcen; genau diese Kontrolle ist einer der Gründe, warum ich die neue Engine nicht mehr auf OpenGL aufbauen würde.

Die Engine sollte Ressourcenlebenszyklen zentral verwalten.

43. Synchronisation

Ein großes Ziel:

CPU ≠ GPU warten aufeinander

Statt:

Upload
 ↓
wait
 ↓
render

soll:

Frame N
GPU rendering

parallel

CPU preparing Frame N+1

laufen.

44. Double/Triple Buffering

Für dynamische GPU-Daten:

Frame 0 buffer
Frame 1 buffer
Frame 2 buffer

damit CPU und GPU nicht ständig dieselben Speicherbereiche blockieren.

45. Ring Buffers

Für Uploads:

Upload Ring Buffer
─────────────────────────────►
██████ free ███████

CPU schreibt hinein.

GPU verarbeitet später.

46. Keine globalen Locks

Die World- und Streaming-Systeme sollen möglichst lock-free bzw. low-lock aufgebaut werden.

Beispielsweise:

Concurrent queues
Atomic state
Immutable job descriptions

Aber:

Nicht blind überall Lock-Free einsetzen.

Ein einfacher schneller Lock kann besser sein als eine komplizierte Lock-Free-Struktur.

Benchmark entscheidet.

47. Terrain Generation

Terrain Generation muss deterministisch sein.

World Seed
+
Chunk Coordinate
+
Generator Version

ergeben:

Chunk Data

Damit kann ein Chunk jederzeit erneut generiert werden.

48. Streaming kann dadurch extrem stark werden

Wenn ein Chunk nicht gespeichert ist:

Disk miss
 ↓
Generate

statt:

Disk miss
 ↓
Fehler
49. World Generator

Ich würde die Terrain-Generierung ebenfalls hierarchisch aufbauen.

Nicht nur:

noise(x,y,z)

sondern:

World
 ↓
Continental scale
 ↓
Biome scale
 ↓
Terrain scale
 ↓
Cave scale
 ↓
Voxel details
50. Wichtig: LOD muss aus derselben Funktion entstehen

Die LOD-Daten sollten nicht völlig separat generiert werden.

Ideal:

World function
     │
     ├── LOD 4
     ├── LOD 3
     ├── LOD 2
     ├── LOD 1
     └── LOD 0

Damit vermeiden wir sichtbare Diskontinuitäten zwischen LOD-Stufen.

51. LOD Übergänge

Ein riesiges Problem bei Fernsicht:

LOD 0
████████

LOD 1
████

kann Pop-In erzeugen.

Deshalb:

LOD 0 ───────┐
             ├── transition
LOD 1 ───────┘

Später:

morphing
geometric blending
stochastic transition
temporal stabilization

testen.

52. Temporal Rendering

Für hohe Qualität bei extrem geringer Ray Count:

Frame N
   ↓
partial samples

Frame N+1
   ↓
different samples

Frame N+2
   ↓
accumulation

Dadurch kann man langfristig:

weniger Rays
+
temporale Rekonstruktion

verwenden.

53. Wichtig für FPS

Die Engine soll nicht versuchen:

1000 rays/pixel

zu schießen.

Sondern:

wenige hochwertige Primärstrahlen
+
temporal accumulation
+
spatial/temporal reconstruction
54. Beleuchtung

Zunächst:

sun
ambient

Danach:

shadow rays

Dann optional:

secondary rays
reflections
GI

Aber nicht alles gleichzeitig implementieren.

55. Rendering Quality Settings

Die Engine soll später getrennte Budgets besitzen:

Primary ray budget
Shadow ray budget
LOD quality
Temporal samples
Max traversal steps
Streaming budget
56. Performance-Philosophie

Jede Optimierung muss messbar sein.

Nicht:

„Das müsste schneller sein.“

Sondern:

Before:
6.2 ms

After:
4.8 ms
57. In-Engine Profiler

Von Anfang an einbauen.

HUD:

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

Das wird eines deiner wichtigsten Werkzeuge.

58. Debug Visualizations

Unbedingt einbauen:

F1:
normal rendering

F2:
LOD visualization

F3:
chunk boundaries

F4:
brick occupancy

F5:
hierarchy

F6:
ray traversal

F7:
GPU cache

F8:
streaming

Beispielsweise:

Rot    = LOD 0
Gelb   = LOD 1
Grün   = LOD 2
Blau   = LOD 3
59. Traversal Debugging

Ein Pixel sollte visualisieren können:

Ray
 │
 ├── Node 1
 ├── Node 2
 ├── Node 3
 ├── Chunk
 ├── Brick
 ├── Brick
 └── HIT

Das wird bei deinen bisherigen DDA-Problemen extrem wertvoll sein.

60. Testbarkeit

Jede Kernkomponente bekommt Tests.

Zum Beispiel:

World coordinate conversion
Chunk coordinate conversion
Brick coordinate conversion
Ray-AABB intersection
DDA traversal
Hash table
LOD selection
Streaming priority

Insbesondere DDA:

Ray direction:
+X
-X
+Y
-Y
+Z
-Z

Diagonal:
XYZ
XY
XZ
YZ
61. Deterministische GPU/CPU Tests

Ein wichtiger Test:

CPU traversal
vs
GPU traversal

Beide müssen bei identischem Ray denselben Voxel treffen.

Das hätte dir bei deinem bisherigen tMax-Problem viel Zeit gespart.

62. Projektstruktur

Ich würde das neue Projekt ungefähr so aufbauen:

engine/
│
├── core/
│   ├── Engine.java
│   ├── EngineConfig.java
│   ├── Time.java
│   └── Profiler.java
│
├── platform/
│   ├── Window.java
│   ├── Input.java
│   └── Platform.java
│
├── vulkan/
│   ├── VulkanContext.java
│   ├── Device.java
│   ├── Swapchain.java
│   ├── CommandManager.java
│   ├── BufferManager.java
│   ├── ImageManager.java
│   ├── DescriptorManager.java
│   └── MemoryAllocator.java
│
├── renderer/
│   ├── Renderer.java
│   ├── RayRenderer.java
│   ├── Camera.java
│   ├── FrameResources.java
│   └── RenderGraph.java
│
├── world/
│   ├── World.java
│   ├── WorldCoordinate.java
│   ├── Chunk.java
│   ├── Brick.java
│   ├── Region.java
│   ├── WorldGenerator.java
│   └── WorldStorage.java
│
├── streaming/
│   ├── StreamingManager.java
│   ├── GenerationQueue.java
│   ├── UploadQueue.java
│   └── EvictionManager.java
│
├── gpu/
│   ├── GpuWorld.java
│   ├── GpuChunkPool.java
│   ├── GpuNodePool.java
│   └── GpuHashTable.java
│
├── lod/
│   ├── LodManager.java
│   ├── LodGenerator.java
│   └── LodSelector.java
│
├── shaders/
│   ├── raytrace.comp
│   ├── hierarchy.comp
│   ├── lod.comp
│   └── ...
│
└── debug/
    ├── DebugRenderer.java
    ├── DebugOverlay.java
    └── TraversalDebugger.java
63. RenderGraph

Ich würde von Anfang an einen kleinen Render Graph einbauen.

Zum Beispiel:

Frame
 │
 ├── Upload World Data
 │
 ├── Ray Trace
 │
 ├── Lighting
 │
 ├── Temporal Accumulation
 │
 ├── Tonemap
 │
 └── Present

Dadurch werden Vulkan-Resource-Transitions später kontrollierbarer.

64. Shader-Struktur

Nicht einen riesigen:

raytracing.comp

mit 2.000 Zeilen.

Stattdessen logisch:

raygen
 ↓
hierarchy traversal
 ↓
chunk traversal
 ↓
brick traversal
 ↓
voxel traversal
 ↓
material
 ↓
lighting

GLSL kann über Includes/Build-Schritte organisiert werden.

65. Kein „magischer Optimierungs-Code“

Eine Regel für die Coding-KI:

Keine Optimierung ohne Benchmark oder klar definierte algorithmische Begründung.

Insbesondere nicht:

„Das ist schneller, weil GPU.“

Alles wird gemessen.

66. Entwicklungsphasen

Jetzt kommt der eigentliche Fahrplan.

PHASE 0 – Projektfundament

Ziel:

Java
+
LWJGL
+
Vulkan
+
GLFW
+
Gradle

Starten.

Implementieren:

Window
Vulkan instance
Physical device
Logical device
Queue
Swapchain
Command buffers
Synchronization

Am Ende:

schwarzes Vulkan-Fenster
PHASE 1 – Vulkan Compute

Implementieren:

Compute pipeline
Storage buffer
Storage image
Dispatch
GPU → image

Shader:

imageStore(...)

Am Ende:

GPU erzeugt Bild
PHASE 2 – Kamera

Implementieren:

6DOF Camera

mit:

position
forward
right
up

Keine Minecraft-Sonderlogik.

PHASE 3 – Minimaler Voxel Renderer

Erste Welt:

16³

Einfacher Compute-Raytracer.

Noch keine:

LOD
Streaming
Hierarchy

Nur:

Ray
 ↓
DDA
 ↓
Voxel
PHASE 4 – Brick Occupancy

Jetzt deinen funktionierenden Ansatz übernehmen.

16³ Chunk
 ↓
4³ Bricks
 ↓
occupancy
 ↓
skip

Das ist die erste große Optimierung.

PHASE 5 – Chunk Architecture

CPU:

World
 ↓
Chunk

Chunk:

coordinate
voxel data
occupancy
state

Keine riesige World-Array-Struktur.

PHASE 6 – GPU Chunk Pool

Implementieren:

GPU memory pool

Chunk:

CPU chunk
     ↓
GPU slot
PHASE 7 – GPU Chunk Lookup

Implementieren:

ChunkCoord
 ↓
hash
 ↓
GPU table
 ↓
GPU slot

Jetzt kann die GPU einen Chunk direkt finden.

PHASE 8 – Lokaler DDA

Ray:

World
 ↓
Chunk
 ↓
Local coordinate
 ↓
DDA

Der DDA kennt nur noch:

0 ... chunkSize
PHASE 9 – Hierarchical Occupancy

Einführen:

Brick
 ↓
Chunk
 ↓
ChunkGroup
 ↓
Region

Jede Ebene kann:

EMPTY
MIXED

sein.

PHASE 10 – Hierarchical Ray Traversal

Jetzt wird der Renderer wirklich interessant.

Ray
 ↓
Region
 ↓
ChunkGroup
 ↓
Chunk
 ↓
Brick
 ↓
Voxel
PHASE 11 – Streaming

CPU:

camera
 ↓
required chunks
 ↓
priority
 ↓
job queue

Worker:

generate/load

Upload:

GPU
PHASE 12 – Infinite Coordinates

Einführen:

long chunkX;
long chunkY;
long chunkZ;

und:

camera-relative rendering
PHASE 13 – Persistence

World:

World
 ├── Region file
 ├── Region file
 └── Region file

Daten:

Zstd compressed

Zstd ist für dieses Szenario interessant, weil es schnelle Dekompression mit guter Kompression kombiniert.

PHASE 14 – LOD

Erste LOD:

LOD0 = exact
LOD1 = coarse
LOD2 = coarse
LOD3 = very coarse
PHASE 15 – LOD Streaming

Nicht nur Chunks streamen.

Sondern:

camera
 ↓
required LOD
 ↓
stream correct representation
PHASE 16 – Extreme Distance

Jetzt:

10 km
50 km
100 km

testen.

Nicht weil diese Zahlen magisch sind.

Sondern um herauszufinden:

Wie skaliert die Engine?
PHASE 17 – Fernsurface

Einführen:

coarse surface representation

für extreme Entfernungen.

PHASE 18 – Temporal Rendering

Erst wenn die Geometrie stabil ist:

temporal accumulation
PHASE 19 – Advanced Lighting

Dann:

shadow rays
ambient occlusion
GI
reflections

einzeln.

PHASE 20 – Aggressives Profiling

Jetzt erst richtig optimieren.

Messen:

GPU ms
CPU ms
memory bandwidth
cache hit
rays/frame
steps/ray
bytes/ray
VRAM
RAM
streaming latency
67. Die wichtigste Regel für die Coding-KI

Ich würde deiner Coding-KI am Anfang diesen Block geben:

ARCHITECTURE RULES

1. Java is mandatory.

2. The engine must be designed from scratch.
   Do not reproduce the architecture of the old engine.

3. The old engine may only be used as a reference
   for algorithms that are already proven to work.

4. Do not introduce global finite world arrays.

5. Do not use a traditional Minecraft-style
   "render distance = load N chunks around player"
   architecture as the core rendering model.

6. World coordinates must be separated into:
   integer hierarchical coordinates + local floating-point coordinates.

7. The renderer must be fully 3D.
   X, Y and Z have equal architectural importance.

8. The GPU must use sparse data structures.

9. Empty space must be skipped hierarchically.

10. The ray traversal architecture must be:
        hierarchy
        → chunk
        → brick
        → voxel

11. The DDA must operate locally whenever possible.

12. GPU resources must come from pools.
    Do not allocate/free GPU resources per chunk during gameplay.

13. Streaming must be asynchronous.

14. World generation must never block the render thread.

15. Avoid per-frame Java allocations.

16. Prefer primitive/native-memory data structures.

17. Every major optimization must be measurable.

18. Do not implement speculative optimizations without
    explaining the expected bottleneck.

19. Do not introduce LOD until the exact renderer works.

20. Do not introduce temporal rendering until
    geometry/traversal is deterministic and stable.

21. Every major subsystem must have an isolated test.

22. Keep the engine modular enough that individual
    storage/rendering algorithms can later be replaced.

23. Do not sacrifice correctness for micro-optimizations.

24. The final renderer must be able to operate on
    extremely large world coordinates without relying
    on large absolute floating-point positions.

25. The ultimate optimization target is:
    minimize work per visible pixel,
    not maximize the number of processed voxels.
68. Was du aus deiner alten Engine übernehmen solltest

Ja, Code übernehmen – aber selektiv.

Direkt als Referenz übernehmen:
✓ DDA-Grundalgorithmus
✓ Brick occupancy
✓ Ray generation
✓ blockColor/material logic
✓ Kamera-Mathematik
✓ getestete GLSL-Berechnungen
Nicht übernehmen:
✗ World-Datenstruktur
✗ globale Weltarrays
✗ alte Chunk/Brick-Verwaltung
✗ alte GPU-Allocation
✗ alte Render-Loop-Architektur
✗ alte Synchronisation
✗ alte World-Bounds

Dein alter Code wird damit eher zu einem Algorithmus-Archiv.

69. Die Zielarchitektur in einem Bild
                         INFINITE WORLD
                              │
                              ▼
                     ┌─────────────────┐
                     │   Disk / World  │
                     └────────┬────────┘
                              │
                         Streaming
                              │
                              ▼
                     ┌─────────────────┐
                     │    CPU Cache    │
                     └────────┬────────┘
                              │
                       GPU Upload Queue
                              │
                              ▼
                    ┌───────────────────┐
                    │    GPU Memory     │
                    │       Pools       │
                    └─────────┬─────────┘
                              │
                              ▼
                    ┌───────────────────┐
                    │ Sparse Hierarchy   │
                    │                   │
                    │ Region             │
                    │   ↓               │
                    │ ChunkGroup         │
                    │   ↓               │
                    │ Chunk              │
                    │   ↓               │
                    │ Brick              │
                    │   ↓               │
                    │ Voxel              │
                    └─────────┬─────────┘
                              │
                              ▼
                           RAY
                              │
                   ┌──────────┴──────────┐
                   │                     │
                 EMPTY                  DATA
                   │                     │
                   ▼                     ▼
                  SKIP                TRAVERSE
                                         │
                                         ▼
                                      LOD / DDA
                                         │
                                         ▼
                                        HIT
70. Was am Ende optimiert wird

Die wichtigste Kennzahl deiner Engine wird irgendwann nicht mehr sein:

FPS

sondern eher:

GPU milliseconds per frame

und insbesondere:

average traversal work per pixel

Das ideale Ergebnis wäre beispielsweise:

Resolution:       2560 × 1440

Pixels:           3.69 M

Rays:             ~3.69 M

Average hierarchy steps:
                  sehr niedrig

Average voxel steps:
                  sehr niedrig

Empty space skipped:
                  >99 %

GPU frame time:
                  z.B. < 5 ms

Die Zahlen sind natürlich Zielrichtung, keine Garantie.

71. Der eigentliche Endzustand

Wenn du diese Architektur konsequent durchziehst, soll ein Ray nicht denken:

„Ich muss diese Welt durchsuchen.“

Sondern:

„Welche Hierarchiebox schneide ich als nächstes? Ist sie leer? Wenn ja, überspringe ich sie. Wenn nein, gehe ich eine Ebene tiefer.“

Das ist der fundamentale Unterschied zwischen einem normalen Voxelrenderer und der Engine, die du bauen möchtest.

Und genau deshalb halte ich einen kompletten Neustart für sinnvoll.

Deine bisherige Engine war im Grunde dein Proof of Concept: Du hast bereits bewiesen, dass Java + LWJGL + Compute + DDA + Brick Skipping funktioniert. Jetzt kannst du diese Erkenntnisse nutzen und die neue Engine so entwerfen, dass Sparse Hierarchy, Streaming, LOD, Camera-relative Coordinates und GPU Memory Management von Anfang an zum Fundament gehören, statt später darum herumgebaut werden zu müssen.

Für die Grafikschicht würde ich dabei tatsächlich Java + LWJGL + Vulkan als Basis setzen; LWJGL stellt dafür direkte Vulkan-Bindings bereit, und Vulkan 1.4 ist aktuell die maßgebliche Spezifikation.