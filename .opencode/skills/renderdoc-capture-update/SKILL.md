---
name: renderdoc-capture-update
description: Use when user mentions a new RenderDoc capture or says "neues Capture". Updates the capture field in Handoff.md and runs Python analysis.
---

# RenderDoc Capture Update

## Trigger

- User sagt "neues Capture" oder erwähnt einen neuen RenderDoc-Capture
- User startet das Spiel mit `./run-debug.sh` und macht einen Capture

## Workflow

### Step 1: Neuesten Capture finden

```bash
ls -lt /tmp/RenderDoc/*.rdc 2>/dev/null | head -1
Extrahiere aus dem Dateinamen:
- Datum/Uhrzeit: isve_YYYY.MM.DD_HH.MM_frameNNNNN.rdc
- Frame-Nummer: NNNNN
Step 2: Python-Analyse durchführen
PYTHONPATH=~/.local/renderdoc-build/renderdoc/build/lib python3 << 'PYEOF'
import renderdoc as rd
import struct
import os
import glob

rdc_files = sorted(glob.glob('/tmp/RenderDoc/*.rdc'), key=os.path.getmtime, reverse=True)
if not rdc_files:
    print("ERROR: Keine .rdc Dateien gefunden")
    exit(1)

rdc_path = rdc_files[0]
print(f"Capture: {os.path.basename(rdc_path)}")

cap = rd.OpenCaptureFile()
status = cap.OpenFile(rdc_path, '', None)
if status != rd.ResultCode.Succeeded:
    print(f"ERROR: Konnte Capture nicht öffnen: {status}")
    exit(1)

status, controller = cap.OpenCapture(rd.ReplayOptions(), None)
if status != rd.ResultCode.Succeeded:
    print(f"ERROR: Konnte Replay nicht starten: {status}")
    exit(1)

# Texturen
textures = controller.GetTextures()
print(f"\nTexturen: {len(textures)}")
for t in textures:
    print(f"  {t.resourceId}: {t.width}x{t.height} {t.format.Name()}")

# Draw-Call-/Dispatch-Analyse
actions = controller.GetRootActions()
total_calls = 0
def count_calls(a_list):
    global total_calls
    for a in a_list:
        if a.flags & (rd.ActionFlags.Drawcall | rd.ActionFlags.Dispatch):
            total_calls += 1
        count_calls(a.children)
for ra in actions:
    count_calls(ra.children)
print(f"\nGPU Calls (Draw + Dispatch): {total_calls}")

# Compute-Shader spezifisch
compute_count = 0
def count_compute(a_list):
    global compute_count
    for a in a_list:
        if a.flags & rd.ActionFlags.Dispatch:
            compute_count += 1
        count_compute(a.children)
for ra in actions:
    count_compute(ra.children)
print(f"  davon Compute Dispatches: {compute_count}")

# Pipeline-State am ersten Draw/Dispatch
first_event = None
def find_first(a_list):
    global first_event
    for a in a_list:
        if (a.flags & (rd.ActionFlags.Drawcall | rd.ActionFlags.Dispatch)) and first_event is None:
            first_event = a.eventId
        find_first(a.children)
for ra in actions:
    find_first(ra.children)

if first_event:
    controller.SetFrameEvent(first_event, True)
    pipe = controller.GetPipelineState()
    print(f"\nErstes Event (Event #{first_event}):")
    # Shader-Info
    for stage in [rd.ShaderStage.Vertex, rd.ShaderStage.Pixel, rd.ShaderStage.Compute]:
        shader = pipe.GetShader(stage)
        if shader and shader.descriptor:
            entry = shader.entryPoint or "main"
            print(f"  {stage.Name}: {entry}")

controller.Shutdown()
cap.Shutdown()
PYEOF
Step 3: Capture-Feld in Handoff.md aktualisieren
Finde in Handoff.md den Abschnitt "### Aktuelles Capture" und ersetze die Werte für Datei, Datum, Frame.
Step 4: Output
Kurze Zusammenfassung: welcher Capture aktualisiert wurde, Python-Ergebnisse (GPU Calls, Compute Dispatches, Shader).
Wichtig
- Nur das Capture-Feld aktualisieren, nicht andere Sektionen bearbeiten
- Wenn die Python-Analyse fehlschlägt, trotzdem Dateiname/Datum/Frame eintragen
- Capture-Prefix ist isve_ (nicht java_)