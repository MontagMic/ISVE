---
name: sync-reference-guide
description: Use whenever code from references/code/ is adapted into the ISVE codebase. Updates REFERENCE_GUIDE.md to reflect what was taken, what changed, and whether the reference is still relevant.
---

# Sync Reference Guide

## Trigger

- Ein Algorithmus aus `references/code/` wird ins ISVE-Projekt übernommen
- Die KI schreibt eine Klasse die direkt auf einer Referenz-Datei basiert
- Nach Abschluss eines Tasks der "Referenz: REFERENCE_GUIDE.md §..." im Todo hat

## Workflow

### Step 1: Identify what was adapted

Welche Datei aus `references/code/` wurde verwendet? Was wurde daraus übernommen?

### Step 2: Check REFERENCE_GUIDE.md

Lese den entsprechenden Abschnitt in `REFERENCE_GUIDE.md` (Phase-X-Sektion oder Kurz-Referenz-Tabelle).

### Step 3: Update the guide

Setze den Status der adaptierten Datei:

```markdown
| `raytracing.comp` | ~~Hierarchischer DDA (GPU)~~ ✅ ADAPTIERT (ISVE: core/shaders/raytrace.comp) |
Drei mögliche Status:
- ✅ ADAPTIERT – Code wurde 1:1 oder leicht angepasst übernommen, Verweis auf ISVE-Pfad
- ⚠️ TEILWEISE – Nur Teile wurden übernommen, Rest kann später noch nützlich sein
- ❌ VERWORFEN – Wurde begutachtet aber nicht übernommen (mit Begründung)
Step 4: Mark as done
Wenn alle relevanten Teile einer Datei adaptiert wurden, kann der Eintrag aus der "Wann welche Datei anschauen"-Sektion in eine "Bereits adaptiert"-Sektion verschoben werden.
Step 5: Output
Kurze Zusammenfassung: was wurde adaptiert, was hat sich geändert, Status in REFERENCE_GUIDE.md aktualisiert.
Rules
- Niemals den Original-Code in references/code/ ändern – nur die REFERENCE_GUIDE.md
- Nur Dateien die tatsächlich verwendet wurden als "ADAPTIERT" markieren
- Bei grösseren Abweichungen vom Original: Unterschied dokumentieren
