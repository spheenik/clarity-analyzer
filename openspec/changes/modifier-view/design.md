## Context

The analyzer runs clarity's `ControllableRunner` (`PropertySupportRunner`) with snapshot seeks. Two processors exist: `ReplayController` and `ObservableEntityList`. Events arrive on the runner thread; `ObservableEntityList` copies what it needs and queues `Runnable`s in a `PendingActionList`, which it hands to the FX thread once per tick at `@OnTickEnd`, wrapped in `beginChange`/`endChange`. On a seek, clarity raises only the net difference (entities: create/delete/update diffs; modifiers: Removed, Changed, Added at the end of the reset), so a model driven purely by events stays correct without `SnapshotSupport`. clarity 5.2's `Modifiers` processor fails setup on engines without a modifier emitter (CS:GO, CS2).

`ObservableEntity` objects are replaced on entity create/delete, so per-entity data that must survive those replacements cannot live on them.

## Goals / Non-Goals

**Goals:**
- An FX-side modifier model updated in the same per-tick batch as the entity model.
- Lookups the UI needs: modifiers by parent handle, count by parent handle, live updates of a single modifier.

**Non-Goals:**
- Resolving Deadlock type ids to names.
- Showing modifiers of several entities at once, or a global modifier list.
- Per-field change highlighting inside the field list.

## Decisions

**1. `ObservableModifiers` processor, sharing the entity list's batch.** A new processor in `replay/` with `@OnModifierAdded/Changed/Removed` handlers. It holds an injected or constructor-passed reference to the `ObservableEntityList`'s `PendingActionList` and adds one action per event. `Modifier` is immutable, so it is passed to the FX thread as is, without copying. Alternative: its own `PendingActionList` and `Platform.runLater` — rejected, because modifier and entity updates of one tick would reach the UI in different pulses and the count column would briefly disagree with the entity list.

**2. Flush at `@OnTickEnd`.** `ObservableEntityList` has an `@OnTickEnd` handler that schedules the shared batch. It is the single flush point; `@OnEntityUpdatesCompleted` no longer schedules. During a seek, clarity raises no `OnTickStart`/`OnTickEnd` for the replayed ticks, but at `RESET_COMPLETE` the runner starts the target tick, and the normal loop ends it (`endTicksUntil`) before it signals the tick as reached, so `OnTickEnd` is raised once for the target after all `OnReset` COMPLETE listeners ran. The flush therefore holds the seek's modifier diff whatever the listener order, including when paused right after the seek (covered by `ObservableModifiersTest`). Alternatives rejected: `setTick` (after a seek it runs before the COMPLETE phase, in normal playback at the start of the next tick, so the last tick stays unflushed while paused); a runner subclass overriding `endTicksUntil` (unnecessary, `OnTickEnd` is raised there).

**3. FX model.** `ObservableModifiers` owns, on the FX thread:
- `ObservableList<ObservableModifier> all`, where `ObservableModifier` wraps the current `Modifier` in an `ObjectProperty` keyed by serial (a Changed event sets the property instead of replacing the row, so selection and the flash work on a stable row). The list has an extractor on that property, so a replaced `Modifier` (Changed or renewal) re-evaluates the panel's filter and sort;
- a `Map<Integer, IntegerProperty>` count per parent handle, created on demand and kept (a missing entry reads as 0).

The modifier panel is a `FilteredList` over `all` whose predicate compares the parent handle with the selected entity's handle (index + serial), re-evaluated on selection change. The `FilteredList` and `SortedList` are created once per `ObservableModifiers` (replay switch); a selection change only replaces the predicate, so the table keeps its scroll position. Matching by handle, not index, implements the reused-slot scenario. Alternative: per-entity lists on `ObservableEntity` — rejected, because those objects are replaced on create/delete.

**4. Engine gating.** `ReplayController.load` decides from `r.getEngineType()`: for DOTA_S1, DOTA_S2 and DEADLOCK it creates `ObservableModifiers` and passes it to `runWith`; otherwise it passes none. It exposes the current `ObservableModifiers` (or null) as an observable property, as it does for the entity list. `MainView` binds the panel's and the column's visibility (and the split's second item) to that property being non-null. Alternative: an engine check in clarity or an optional usage point — rejected, the application decides what it shows.

**5. Layout.** In `main.fxml` the right pane becomes a vertical `SplitPane` (properties top, modifiers bottom), mirroring the left side. The bottom half has a title label and a horizontal pair of `TableView`s: modifiers and fields. When the engine has no modifiers, the modifier half is removed from the split so the property table uses the full height.

**6. Cells.** Name: `getName()` or `String.format("0x%08x", getTypeId())`. Duration: ∞ for -1, else `%.1f`. Caster/ability: a link cell like the HANDLE cell in the property table, calling the existing `navigationController.navigateTo(handle)`; the text is `#index` and, if the entity exists, its short class name. Caster and ability use the same `EntityLink` component as the HANDLE cells of the property table (text `#index` plus short class name, navigates on click; a disabled link for the empty handle). The modifier cells show no link for the empty handle. The flash is one `RowFlash` helper used by the property value cell and the modifier row; it plays from the elapsed time since the item's last change (`lastChangedAtMillis`, set on Changed events), so it survives row re-use and list updates.

**7. Field list.** For the selected `ObservableModifier`, the rows are `getMessage().getAllFields()` (protobuf descriptor + value), updated in place when the modifier property changes (only rows whose value differs are replaced, so selection and scroll survive renewals), and cleared when the modifier is removed or no longer shown. When the selected modifier leaves the panel (removal, or a different entity selected), the modifier selection is cleared explicitly instead of relying on the table to move it to a neighbour. Enum values show their name, other values `toString()`.

**8. Renewals are events.** clarity raises `@OnModifierRenewed(previous, current)` when a modifier is rewritten with only `last_applied_time` changed (also in the seek diff at COMPLETE, order Removed, Changed, Renewed, Added); `@OnModifierChanged` excludes renewals. `ObservableModifiers` is a pure event mirror: the renewal handler queues an FX action that sets the row's `modifierProperty()` without touching `changeCountProperty()` or `getLastChangedAtMillis()` (set only by Changed events), so the UI does not flash on renewals. There is no watched parent, no per-tick polling and no runner-side bookkeeping; every row, not only the selected entity's, always holds the current `Modifier` instance, so the earlier limitation (a newly selected entity shown stale while paused) is gone. Cost: one list update per renewal because of the extractor on `modifierProperty()` (Deadlock has about 200k renewals per replay).

## Risks / Trade-offs

- [Deadlock produces about 70k modifier events per replay] → each event is O(1) on the runner thread and one list operation on FX; the panel only filters a list of a few thousand rows. Measure by playing a Deadlock replay at full speed and watching for hitches.
- [Removing an `ObservableModifier` from `all` by serial needs a lookup] → keep a `Map<Integer, ObservableModifier>` by serial on the FX side.
- [Order of seek events vs. entity diff events within one batch] → both models are independent (keyed by handle/serial), so order within the batch does not matter.

## Migration Plan

Until clarity 5.2 is released, the composite build in `settings.gradle.kts` supplies the local checkout. At release, bump `com.skadistats:clarity` to 5.2.0 in `build.gradle.kts`.
