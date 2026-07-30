---
name: post-code-change-check
description: Use ALWAYS after any code change, addition, or removal. Checks if Handoff.md, TODOS.md, or skills need updates.
---

# Post-Code-Change Check

## Trigger

- A Java/Kotlin file is created, modified, or deleted
- Code is added or removed from existing files
- Files are moved or renamed

## Workflow

### Step 1: Identify what changed

Determine scope: which files were affected, were new files added, do architectural decisions change?

### Step 2: Check Handoff.md

- **Design-Entscheidungen (Warum-Tabelle)** – Gibt es eine neue Entscheidung die dokumentiert werden sollte?
- **Architectural Rules** – Betrifft die Änderung eine Regel? Neue Regel nötig?
- **Project Structure** – Neue Packages/Module hinzugekommen?
- **Development Phases** – Wurde eine Phase abgeschlossen oder ein neuer Schritt nötig?
- **RenderDoc-Abschnitt** – Capture-Tabelle aktuell?

### Step 3: Check TODOS.md

- Ist der `Aktiver Task` noch korrekt?
- Wurde ein Task abgeschlossen? (Dann löschen)
- Neuer BLOCKER aufgetreten?
- Referenzen in den Tasks noch gültig?

### Step 4: Check Skills

- **post-code-change-check (self)** – Referenzen auf Handoff.md-Zeilen noch korrekt?
- **todos-check** – Prüf-Pfade noch gültig?
- **renderdoc-capture-update** – Python-Code kompatibel? Capture-Pfad noch korrekt?

### Step 5: Apply updates

If outdated: 1. Update Handoff.md, 2. Update affected skills, 3. Note what changed

### Step 6: Output

Only if something was updated – what was changed and why.

## Rules

- Build must pass after changes: `./gradlew build`