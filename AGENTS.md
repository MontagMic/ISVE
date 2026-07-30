# AGENTS.md – Infinite Sparse Voxel Engine

## Session-Start

1. Lies `Handoff.md` für Architektur, Regeln & Modding-System
2. Check `TODOS.md` auf `Aktiver Task`
   - **Aktiver Task vorhanden** → nur diesen bearbeiten
   - **Kein Aktiver Task** → User fragen was er tun soll, nicht eigenmächtig weitermachen

## Branch-Disziplin

Bevor du irgendeinen Code bearbeitest:
1. Prüfe auf welchem Branch du bist: `git branch --show-current`
2. Bist du auf `main`? → STOP. Sag dem User einen Branch zu erstellen.
3. Existiert der Branch für den aktuellen Task noch nicht? → Sag: `git switch -c feat/task-name`
4. Arbeitest du auf dem falschen Branch? → Sag dem User zu wechseln.
5. Du darfst NIE selbst commiten, pushen oder mergen. Nur Befehle geben.

## Workflows

- Neue Features/Tasks planen: in `TODOS.md` eintragen, sortieren, `Aktiver Task` setzen
- Nach Code-Änderungen: `Handoff.md` auf veraltete Einträge prüfen

## Build

```bash
./gradlew build
./gradlew test
```
