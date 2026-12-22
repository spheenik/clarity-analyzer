## Context

The analyzer runs one `ControllableRunner` (`PropertySupportRunner`, `LiveSource`, snapshot seeks) with `ReplayController`, `ObservableEntityList` and, on Dota/Deadlock, `ObservableModifiers`. `ObservableEntityList` owns the `PendingActionList` that hands runner-thread changes to the FX thread once per tick at `@OnTickEnd` (raised after seeks as well, for the target tick). `MainView` (one FXML, one controller) holds the whole UI.

Seek semantics per data kind (clarity `ControllableRunner` Javadoc, measured): string tables are state — after a seek clarity raises `OnStringTableTruncated` for shrunk tables and `OnStringTableEntry` for every entry of the restored tables (about 3.4k entries per seek in Dota/Deadlock, a few ms). Combat log entries of replayed ticks are dropped during a seek; game events and user messages of replayed ticks are re-delivered. Combat log only exists for Dota (Deadlock and CS2 run the processor and get 0 entries).

## Goals / Non-Goals

**Goals:**
- A tab shell that new views plug into without touching each other.
- String tables mirrored from events, correct after seeks.
- A combat log view independent of seek behaviour.

**Non-Goals:**
- Decoding string table values (protobuf, player info) — hex only.
- Chat, replay info, schema browser, player info, resources tabs (later changes).
- Combat log for engines other than Dota.

## Decisions

**1. Refactor first, without behaviour change.** `main.fxml` becomes a shell (menu, `TabPane`, play bar); the Entities tab gets `entities.fxml` and its own controller holding everything `MainView` does today for entities, map, properties and modifiers. `MainView` keeps the menu, the play bar and tab visibility. Verified on its own (existing tests, manual check) before any tab is added.

**2. Shared per-tick UI batch.** A processor `UiBatch` owns the `PendingActionList` and flushes it at `@OnTickEnd`, wrapped in a begin/end hook list so models can bracket their changes (the entity list's `beginChange`/`endChange`). `ObservableEntityList`, `ObservableModifiers` and the new models add actions to it. Alternative: each model flushes itself — rejected, models of one tick would reach the FX thread in separate pulses.

**3. String tables: event mirror.** `ObservableStringTables` listens to `@OnStringTableCreated`, `@OnStringTableEntry("*")`, `@OnStringTableTruncated("*")` and `@OnStringTableClear`. FX side: an `ObservableList` of tables (name, entry count property) and per table an `ObservableList` of entries (index, key, `ByteString` value — immutable, passed as is). Entry events at an existing index replace the row; truncation removes rows from the end; clear removes all. Snapshot restore raises no Created, but tables persist in the mirror, and seeks never go before sign-on. Requesting "*" decodes all tables; measured +10–20% on a linear parse (9–45 ms per replay). Alternative: reading `StringTables` state directly from the FX thread — rejected, runner-owned state.

**4. Combat log: a separate index pass.** Because clarity drops combat log entries during seeks, the view does not use the main runner. On opening a Dota replay, `CombatLogIndex` starts a second runner on its own thread over its own `LiveSource` of the same file with only `@OnCombatLogEntry`. It follows the file like the main runner (also for replays still being written) and appends entries (tick + entry) to an FX list in batches (the runner thread collects rows under a lock and schedules one FX drain at a time; the drain appends everything collected since, so there is one list change per FX pulse). It is stopped when another replay is loaded. Measured: about 0.3 s and 12 MB (37k entries) for a Dota replay. Alternative: a live log cleared on every seek — rejected, it shows only what happened since the last seek.

**5. Combat log view.** A `FilteredList` (type set + text on names) over the index list. The current-tick boundary is the first filtered index with tick > current tick (binary search, entries are in tick order), recomputed on tick change and on filter change; a row factory greys rows past it and draws the boundary line. "Follow current tick" scrolls to the boundary. Double-click calls the existing seek (`ReplayController.setDemandedTick`). The description text is formatted like the clarity-examples `combatlog` example, per entry type.

**6. Tabs per engine.** `MainView` adds the Combat Log tab only for DOTA_S1/DOTA_S2 and the Game Events tab for every engine with game events, bound to the replay's engine like the modifier panel.

## Risks / Trade-offs

- [Second parse of the file] → only for Dota, without entities; cheap (measured). It uses its own file handle/source.
- [Memory of retained entries] → ~314 bytes per entry; acceptable. Rows keep the clarity `CombatLogEntry`, names come from the index runner's `CombatLogNames` table.
- [String table seek cost while dragging the slider] → about 3.4k row updates per seek in the FX batch; measured cheap on the runner side; check FX side with Deadlock (`AnimAssetData` values up to 22 KB are passed by reference, the hex dump is built only for the selected entry).

**7. Shared tick log.** The combat log index and view are not specific to the combat log. `TickLogRow` (tick, time text, category, description text, `matches(lowerCaseText)`) is what a view row provides. `TickLogIndex` owns the background runner over its own `LiveSource`, the batched hand-over to an injectable FX executor, `stop()`, the `rows` list and `firstAfter`. It is parametrised by a `Kind` (tab title, filter prompt, category column title, predicate for the categories selected by default) and a factory that creates the collector processor from a row sink. `TickLogView` (one `ticklog.fxml`) shows any `TickLogIndex`: text filter, category chips created as categories appear, follow checkbox, time/category/text columns, boundary styling, follow scrolling, double-click seek. The combat log is `CombatLogIndex.create()` (collector on `@OnCombatLogEntry`, `CombatLogRow`, `CombatLogFormatter`, chip defaults); game events are a second instance (collector on `@OnGameEvent`, row with event name as category and formatted keys/values as text and search text, all chips selected). `MainView` adds a tab per log index property of `ReplayController`, present iff the property is non-null. Alternative: a copy of the combat log classes for game events — rejected, two parallel implementations of the same behaviour.

**8. Game events tab.** All engines with game events get the tab (Dota S1/S2, Deadlock, CS2, CS:GO). Game events of ticks replayed by a seek are re-delivered, which is irrelevant here because the index runs its own linear pass. Dota S1 delivers the combat log as the game event `dota_combatlog` (clarity `CombatLog.GAME_EVENT_NAME`, handled by `@OnGameEvent("dota_combatlog")`); the game event collector skips it, since the Combat Log tab shows those entries decoded.
