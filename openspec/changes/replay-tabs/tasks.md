## 1. Refactor (no behaviour change)

- [x] 1.1 `UiBatch` processor owning the `PendingActionList`, flushed at `@OnTickEnd` with begin/end hooks; `ObservableEntityList` and `ObservableModifiers` use it; existing tests pass unchanged in what they assert
- [x] 1.2 Split `main.fxml`/`MainView` into the shell (menu, `TabPane`, play bar) and an Entities tab (`entities.fxml` + controller) with the current entity, map, property and modifier UI
- [x] 1.3 Verify: `./gradlew build`, manual check by the user that the Entities tab behaves as before

## 2. String Tables tab

- [x] 2.1 `ObservableStringTables` model (created/entry/truncated/clear → tables with entry counts, entries per table)
- [x] 2.2 Headless test: mirror equals clarity `StringTables` (every table, every index: key and value bytes) at checkpoints during playback and after forward/backward seeks incl. paused, on Dota S2, Deadlock and CS2
- [x] 2.3 Tab UI: table list with filter and counts; entry table (index, key, bytes, value start) with key filter and title; hex dump of the selected entry (offsets, printable chars, scrollable)

## 3. Combat Log tab

- [x] 3.1 `CombatLogIndex`: background runner on its own `LiveSource` with `@OnCombatLogEntry`, batched append to an FX list, stopped on replay switch; started only for DOTA_S1/DOTA_S2
- [x] 3.2 Headless test: the index equals a linear `SimpleRunner` pass over the same replay (count, ticks, types, order); and the boundary computation (filtered list, tick) is correct at sample ticks
- [x] 3.3 Tab UI: time/type/description columns, type chips and text filter, greyed later entries with boundary line, follow current tick, double-click seeks
- [x] 3.4 Show the tab only for Dota replays

## 4. Verification

- [x] 4.1 `./gradlew build` and `openspec validate replay-tabs --strict`
- [x] 4.2 Manual check by the user (Dota, Deadlock, CS2; seeks on the String Tables tab; combat log follow, filters, double-click seek)

## 5. Shared tick log

- [x] 5.1 Extract `TickLogRow`, `TickLogIndex` (runner, batching, `firstAfter`) and `TickLogView` (`ticklog.fxml`) from the combat log classes; the combat log becomes a collector, `CombatLogRow`, its formatter and chip defaults; `MainView` adds log tabs generically
- [x] 5.2 Verify: `CombatLogIndexTest` passes with unchanged assertions (adapted to the API), `./gradlew build`

## 6. Game Events tab

- [x] 6.1 Game event index: collector on `@OnGameEvent` (excluding `dota_combatlog`) and formatter for the keys/values
- [x] 6.2 Headless test: the index equals a linear `SimpleRunner` pass over the same replay (count, ticks, names, order) on Dota S2 1855773320, Deadlock 74696322, CS2 3dmax-vs-falcons-m1-anubis
- [x] 6.3 Tab in `MainView` for all engines with game events
- [x] 6.4 Manual check by the user (game events tab on Dota, Deadlock, CS2: filters, follow, double-click seek; no `dota_combatlog` rows on Dota S1)
