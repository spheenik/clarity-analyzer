# modifier-view Specification

## Purpose
Show the active modifiers of replay entities in the analyzer, so that the user can see which buffs, debuffs and passives an entity has at the current tick and how they change.
## Requirements
### Requirement: Modifier panel for the selected entity
For replays of an engine with modifiers (Dota S1, Dota S2, Deadlock), the main window SHALL show a modifier panel below the property table. The panel SHALL list exactly the modifiers that are active at the current tick and whose parent is the selected entity. Each row SHALL show the slot, the name, the stack count, the duration, the last applied time, the caster and the ability. The panel title SHALL name the selected entity and the number of its active modifiers.

#### Scenario: Hero selected
- **WHEN** the user selects a hero entity that has ten active modifiers at the current tick
- **THEN** the modifier panel lists those ten modifiers and no others, and its title shows the entity and "10 active"

#### Scenario: No entity selected
- **WHEN** no entity is selected
- **THEN** the modifier panel is empty

#### Scenario: Entity in a reused slot
- **WHEN** the selected entity's index previously belonged to another entity that had modifiers
- **THEN** only modifiers whose parent handle is the selected entity's handle are listed

### Requirement: Modifier value display
The name column SHALL show the modifier's name, or its type id in hexadecimal when the replay provides no name. A duration of -1 SHALL be shown as ∞. Times SHALL be shown in seconds with one decimal. The last applied time and the field list of the modifiers of the selected entity SHALL be current at every tick, including renewals (reported by the parser as renewal events, not as changes).

#### Scenario: Deadlock modifier
- **WHEN** a Deadlock entity with modifiers is selected
- **THEN** the name column shows each modifier's type id in hexadecimal

#### Scenario: Renewed modifier
- **WHEN** a modifier of the selected entity is renewed and only its last applied time changes
- **THEN** its last applied time cell shows the new value without the row being highlighted

#### Scenario: Permanent modifier
- **WHEN** a modifier has duration -1
- **THEN** its duration cell shows ∞

### Requirement: Caster and ability navigation
The caster and ability cells SHALL show the referenced entity as a link when the handle refers to an entity. Activating the link SHALL select that entity and record the step in the back/forward navigation history, the same way handle links in the property table do. An empty handle SHALL show an empty cell.

#### Scenario: Navigate to the caster
- **WHEN** the user clicks the caster link of an aura modifier applied by another hero
- **THEN** that hero becomes the selected entity, and navigating back selects the previous entity again

### Requirement: Change highlighting
When an active modifier of the selected entity changes in a way the parser reports as a change, its row SHALL be highlighted briefly, consistent with the highlighting of changed property values. A renewal SHALL NOT highlight the row.

#### Scenario: Stack count increases
- **WHEN** the stack count of a listed modifier increases during playback
- **THEN** the row shows the new count and is highlighted briefly

### Requirement: Modifier entry fields
When a modifier is selected in the modifier panel, a field list next to the modifier table SHALL show every field set in the modifier's decoded entry with its value. When no modifier is selected the field list SHALL be empty. The field list SHALL follow changes of the selected modifier and SHALL become empty when it is removed.

#### Scenario: Inspect a Deadlock modifier
- **WHEN** the user selects a Deadlock modifier that uses generic value slots
- **THEN** the field list shows those slots with their values

### Requirement: Modifier count in the entity list
For replays of an engine with modifiers, the entity table SHALL have a `mods` column showing the number of active modifiers whose parent is the entity, empty when it has none.

#### Scenario: Count follows playback
- **WHEN** a modifier is added to or removed from an entity during playback
- **THEN** the entity's `mods` value changes accordingly in the same tick update

### Requirement: Engines without modifiers
For replays of an engine without modifiers (CS:GO, CS2), the analyzer SHALL open and play the replay as before, the modifier panel and the `mods` column SHALL NOT be shown, and modifiers SHALL NOT be processed.

#### Scenario: Open a CS2 replay
- **WHEN** the user opens a CS2 replay
- **THEN** the replay loads without an error and the window shows no modifier panel and no `mods` column

#### Scenario: Switch engines
- **WHEN** the user opens a Dota replay after a CS2 replay
- **THEN** the modifier panel and the `mods` column are shown

### Requirement: Correctness across seeks and playback
After any seek, forward or backward, and after every tick during playback, the modifiers shown (panel and `mods` column) SHALL equal the parser's active modifiers at the current tick, including when playback is paused after the seek.

#### Scenario: Backward seek while paused
- **WHEN** playback is paused and the user drags the slider back to an earlier tick
- **THEN** the panel and the counts show the modifiers active at that tick without further playback

