# combat-log-view Specification

## Purpose
Let the user browse a Dota replay's combat log and relate it to the current playback position.
## Requirements
### Requirement: Complete combat log
For Dota replays the Combat Log tab SHALL list all combat log entries of the replay in time order, independent of the current playback position and of seeks. Each row SHALL show the game time, the entry type and a readable description of the entry. While the replay file is still being indexed, the list SHALL grow as entries become available.

#### Scenario: Open a replay
- **WHEN** the user opens a Dota replay and switches to the Combat Log tab
- **THEN** entries after the current playback position are listed as well

#### Scenario: Seek does not change the list
- **WHEN** the user seeks forward or backward
- **THEN** the list contains the same entries as before the seek

### Requirement: Current tick marker
The tab SHALL mark the position of the current tick in the list: entries of ticks after the current tick SHALL be shown greyed out, and the boundary between earlier and later entries SHALL be visible. With "follow current tick" enabled the list SHALL keep the boundary in view during playback and after seeks.

#### Scenario: Follow during playback
- **WHEN** "follow current tick" is enabled and playback runs
- **THEN** the boundary stays in view and newly reached entries turn from grey to normal

### Requirement: Filtering
The tab SHALL filter entries by entry type (selectable types) and by a text that matches attacker, target, inflictor or damage source names. The current tick marker SHALL stay correct for the filtered list.

#### Scenario: Only deaths
- **WHEN** the user selects only the DEATH type
- **THEN** only death entries are listed and the marker is between the last death up to the current tick and the next one

### Requirement: Seek to an entry
Double-clicking an entry SHALL seek playback to that entry's tick.

#### Scenario: Jump to a kill
- **WHEN** the user double-clicks a death entry
- **THEN** playback seeks to its tick, and the Entities tab shows the state at that tick

