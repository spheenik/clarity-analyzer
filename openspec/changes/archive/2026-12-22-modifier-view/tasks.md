## 1. Model

- [x] 1.1 Add `ObservableModifier` (stable row: serial, `ObjectProperty<Modifier>`) and `ObservableModifiers` processor in `replay/`: `@OnModifierAdded/Changed/Removed` queue actions into the entity list's `PendingActionList`; FX side keeps `all`, a by-serial map and count-by-parent-handle properties
- [x] 1.2 `ReplayController.load`: create and register `ObservableModifiers` only for DOTA_S1, DOTA_S2, DEADLOCK; expose it as an observable property (null otherwise)

- [x] 1.3 `ObservableEntityList.@OnTickEnd`: single flush point of the shared batch, independent of listener order
- [x] 1.4 Renewals: `@OnModifierRenewed` handler in `ObservableModifiers` queues a silent `modifierProperty` update (no change count, no flash); no polling, no watched parent; `ObservableModifier.changeCountProperty()` for real changes only

## 2. UI

- [x] 2.1 `main.fxml`: right pane becomes a vertical split with the property panel on top and the modifier panel (title label, modifier table, field table) below
- [x] 2.2 `MainView`: modifier table bound to a `FilteredList` by selected entity handle; columns slot, name/hex id, stacks, duration (∞), applied, caster, ability; title with entity and count
- [x] 2.3 Caster/ability link cells navigating via `navigationController`; row flash on `changeCountProperty` (not on renewals) reusing the property value transition
- [x] 2.7 Last applied column and field table follow `modifierProperty`
- [x] 2.4 Field table for the selected modifier from the decoded message, following changes, cleared on removal
- [x] 2.5 `mods` column in the entity table bound to the count by handle
- [x] 2.6 Hide the modifier half of the split and the `mods` column when no `ObservableModifiers` is present; restore on the next replay with modifiers

## 3. Verification

- [x] 3.1 Build compiles against the local clarity checkout (`./gradlew build`)
- [x] 3.2 Headless model test: drive `ObservableModifiers` with a runner over a Dota S2 and a Deadlock replay (incl. seeks back and forth, pausing after the seek) and compare `all`/counts with clarity's `Modifiers` state at each checked tick, with every row identical (==) to `Modifiers` (incl. last applied time) and change counts equal to the Changed events
- [x] 3.3 CS2 replay: model not registered, replay loads without error
- [x] 3.4 Manual UI check by the user (Dota and Deadlock checked)
