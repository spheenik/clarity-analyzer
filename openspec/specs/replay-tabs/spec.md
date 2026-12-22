# replay-tabs Specification

## Purpose
Organise the analyzer's views of a replay as tabs that share one playback position.
## Requirements
### Requirement: Tabbed main window
The main window SHALL show the replay views as tabs. The play button, the tick slider and the tick labels SHALL be outside the tabs, visible on every tab, and SHALL control the playback position shared by all tabs. The first tab SHALL be **Entities** and SHALL show the entity list, the map, the property table and the modifier panel exactly as before this change.

#### Scenario: Seek from another tab
- **WHEN** the String Tables tab is open and the user drags the slider to another tick
- **THEN** the String Tables tab shows the state at the new tick, and switching to the Entities tab shows the entities at the same tick

#### Scenario: Entities tab unchanged
- **WHEN** a replay is opened
- **THEN** the Entities tab is selected and behaves as the window did before this change

### Requirement: Tabs per engine
The Entities and String Tables tabs SHALL be shown for every engine. The Combat Log tab SHALL be shown only for Dota S1 and Dota S2 replays. The Game Events tab SHALL be shown for every engine that has game events (Dota S1, Dota S2, Deadlock, CS2, CS:GO).

#### Scenario: CS2 replay
- **WHEN** a CS2 replay is opened
- **THEN** the tabs Entities, String Tables and Game Events are shown and no Combat Log tab

#### Scenario: Switching replays
- **WHEN** a Dota replay is opened after a CS2 replay
- **THEN** the Combat Log tab is shown again

