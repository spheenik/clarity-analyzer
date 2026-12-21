## Why

clarity 5.2 keeps the active modifiers (buffs, debuffs, item and ability passives) of Dota and Deadlock entities as state with Added/Changed/Removed events. The analyzer shows entities and their properties but not their modifiers, which are a large part of what is happening to a hero at any tick.

## What Changes

- The right side of the main window is split vertically: the property table on top, a new modifier panel below.
- The modifier panel lists the active modifiers of the selected entity: slot, name (hex type id where the replay has no names), stacks, duration (∞ for permanent), last applied time, caster and ability. Caster and ability are links that navigate to that entity through the existing back/forward history.
- A modifier row flashes when the modifier changes, like changed property values do.
- Next to the modifier table, a field list shows every field of the selected modifier's decoded entry.
- The entity table gets a `mods` column with the number of active modifiers per entity.
- The modifier panel and the `mods` column exist only for replays whose engine has modifiers (Dota S1, Dota S2, Deadlock); for CS:GO and CS2 they are hidden and modifiers are not processed.
- The view stays correct across seeks in both directions.
- The analyzer depends on clarity 5.2.

## Capabilities

### New Capabilities
- `modifier-view`: showing the active modifiers of entities in the analyzer, per entity and as a count in the entity list.

### Modified Capabilities

## Impact

- `replay/`: a new processor that mirrors modifier events into an FX-side model; `ReplayController.load` registers it depending on the engine.
- `main/MainView` and `fx/main.fxml`: the new panel, the field list and the `mods` column.
- Dependency: clarity 5.2 (`Modifiers`, `OnModifierAdded/Changed/Removed`). Until 5.2 is released the composite build against the sibling clarity checkout provides it.
