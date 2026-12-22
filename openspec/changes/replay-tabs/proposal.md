## Why

The analyzer shows only entities (and their modifiers). A replay carries more data that is useful when inspecting it — the string tables as state at the current tick, and for Dota the combat log — and there is no way to see it.

## What Changes

- The main window gets tabs. The play button, slider and tick labels stay outside the tabs and control all of them. The first tab, **Entities**, is today's window content unchanged (entity list, map, properties, modifiers).
- New tab **String Tables**: the list of string tables with their entry count at the current tick; the entries of the selected table (index, key, value size, start of the value); a hex dump of the selected entry's value.
- New tab **Combat Log** (Dota S1 and S2 only): the replay's complete combat log in time order, with the position of the current tick marked, later entries greyed out, filters by text and by entry type, an option to follow the current tick, and double-click to seek to an entry.
- New tab **Game Events** (all engines with game events): the replay's complete game event list in time order, same behaviour as the Combat Log tab (current tick marker, follow, filter by event name and text, double-click seek). It shares its index and view with the Combat Log tab.
- The per-tick hand-over of parser events to the FX thread, currently owned by the entity list, becomes a shared component that every view model uses.

## Capabilities

### New Capabilities
- `replay-tabs`: the tabbed main window and which tabs are shown per engine.
- `string-table-view`: inspecting the string tables at the current tick.
- `combat-log-view`: browsing a Dota replay's combat log relative to the current tick.
- `game-event-view`: browsing a replay's game events relative to the current tick.

### Modified Capabilities

## Impact

- `fx/main.fxml`, `main/MainView`: split into a shell (menu, play bar, tab pane) and per-tab views; the entity/modifier UI moves into its own view and controller without behaviour change.
- `replay/`: a shared per-tick UI batch processor; new string-table model, a generic tick log index shared by the combat log and game event models.
- A second, background parse of the replay file for each tick log index (combat log: Dota only; game events: all engines; about 0.3 s and 12 MB for a typical Dota replay).
