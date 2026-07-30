---
name: todos-check
description: Use when "Update Todos" is requested. Verifies TODOS.md format, active task status, and consistency with Handoff.md. Runs in BUILD MODE - only TODOS.md is affected, no code changes.
---

# Todos Check

**Modus: BUILD MODE** – Nur TODOS.md wird geändert, kein Code betroffen.

## Workflow

### Step 1: Read TODOS.md

Lese den Header (`Aktiver Task`, `Stand`, `Nächster Schritt`) und alle Phasen.

### Step 2: Verify structure

- Header vorhanden mit `Aktiver Task`, `Stand`, `Nächster Schritt`?
- Jede Phase hat mindestens `Wartend` oder `Aktiv` Sektion?
- `Aktiver Task` im Header matcht ein Todo in einer `Aktiv`-Sektion?
- Referenzen in Tasks verweisen auf gültige Handoff.md-§ oder REFERENCE_GUIDE.md-§?

### Step 3: Check active task

- Ist der `Aktiver Task` noch sinnvoll?
- Wurde er bereits erledigt (Code existiert)? → Task löschen, `Aktiver Task` leeren
- Gibt es einen `[BLOCKER]`? → Status beibehalten, User informieren

### Step 4: Apply corrections

- Nicht-formatierten Einträge korrigieren
- Veraltete Referenzen aktualisieren
- `Aktiver Task` aktualisieren wenn nötig (nur wenn User zustimmt)

### Step 5: Summary

Kurze Zusammenfassung der Änderungen.