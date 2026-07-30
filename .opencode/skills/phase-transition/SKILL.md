---
name: phase-transition
description: Use when a development phase is completed (e.g. "Phase 2 fertig" or "nächste Phase"). Cleans up TODOS.md, updates Handoff.md, prepares for next phase. Runs in BUILD MODE.
---

# Phase Transition

**Modus: BUILD MODE** – Nur TODOS.md und Handoff.md werden geändert, kein Code betroffen.

## Trigger

- User sagt "Phase X ist fertig" oder "nächste Phase"
- Der letzte Task der aktuellen Phase wurde abgeschlossen
- Die KI stellt fest dass alle Todos einer Phase erledigt sind

## Workflow

### Step 1: Verify phase completion

Lese TODOS.md und prüfe:
- Sind alle Tasks der aktuellen Phase abgeschlossen? (alle gelöscht bis auf den aktiven?)
- Ist der `Aktiver Task` wirklich fertig?
- Gibt es offene `[BLOCKER]` in dieser Phase?

### Step 2: Clean up TODOS.md

- Letzten aktiven Task löschen (falls erledigt)
- `Aktiver Task` auf `–` setzen
- Phase im Header als abgeschlossen notieren: `Stand: 2026-07-30, Phase 2 abgeschlossen`
- Phase aus der Liste entfernen oder als `✅ Phase X – fertig` an den Anfang verschieben

### Step 3: Update Handoff.md

Prüfe ob neue Design-Entscheidungen aus dieser Phase in die "Warum"-Tabelle müssen.
Prüfe ob neue Architectural Rules nötig sind.
Prüfe ob der RenderDoc-Capture-Tabelle aktualisiert werden muss.

### Step 4: Prepare next phase

- Lies die nächste Phase aus den Development Phases in Handoff.md
- Erstelle die Todos für die nächste Phase in TODOS.md (Wartend-Sektion)
- Jeder Todo bekommt eine Referenz (Handoff.md §... oder REFERENCE_GUIDE.md §...)
- **Aktiver Task NICHT setzen** – User muss explizit den ersten Task nennen

### Step 5: Summary

```markdown
Phase 2 abgeschlossen ✅

Erledigt: Kamera, Camera-relative Rendering
Nächste Phase: Phase 3 – Minimaler Voxel Renderer
Todos erstellt: 3 Tasks warten

Was muss vor Phase 3 entschieden werden?
- [BLOCKER] Compute Pipeline: Workgroup-Grösse?
Rules
- Niemals selbstständig die nächste Phase starten – nur vorbereiten, User entscheidet wann
- BLOCKER aus vorheriger Phase explizit erwähnen
- Design-Entscheidungen nicht vergessen – wenn etwas während der Phase geklärt wurde, in die Warum-Tabelle
