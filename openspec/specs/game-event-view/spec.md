# game-event-view Specification

## Purpose
Let the user browse a replay's game events and relate them to the current playback position.
## Requirements
### Requirement: Complete game event list
For every engine that has game events (Dota S1, Dota S2, Deadlock, CS2, CS:GO) the Game Events tab SHALL list all game events of the replay in time order, independent of the current playback position and of seeks. Each row SHALL show the tick, the event name and the event's keys and values formatted as text. The list SHALL be built by a background pass over the replay file, and while the file is still being indexed it SHALL grow as events become available. The Dota S1 game event `dota_combatlog` SHALL NOT be listed, because clarity delivers the Dota S1 combat log through that event and the Combat Log tab shows it.

#### Scenario: Open a replay
- **WHEN** the user opens a replay and switches to the Game Events tab
- **THEN** events after the current playback position are listed as well

#### Scenario: Seek does not change the list
- **WHEN** the user seeks forward or backward
- **THEN** the list contains the same events as before the seek, each exactly once

#### Scenario: Dota S1 combat log events
- **WHEN** a Dota S1 replay is opened
- **THEN** the Game Events tab lists no `dota_combatlog` rows and the Combat Log tab lists those entries

### Requirement: Current tick marker
The tab SHALL mark the position of the current tick in the list: events of ticks after the current tick SHALL be shown greyed out, and the boundary between earlier and later events SHALL be visible. With "follow current tick" enabled the list SHALL keep the boundary in view during playback and after seeks.

#### Scenario: Follow during playback
- **WHEN** "follow current tick" is enabled and playback runs
- **THEN** the boundary stays in view and newly reached events turn from grey to normal

### Requirement: Filtering
The tab SHALL filter events by event name (selectable chips, all selected by default) and by a text that matches the formatted keys and values of the event. The current tick marker SHALL stay correct for the filtered list.

#### Scenario: Only one event name
- **WHEN** the user deselects all event names but one
- **THEN** only events of that name are listed and the marker is between the last such event up to the current tick and the next one

#### Scenario: Text filter on values
- **WHEN** the user enters a text that occurs in the value of an event field
- **THEN** only events whose formatted keys and values contain the text are listed

### Requirement: Seek to an event
Double-clicking an event SHALL seek playback to that event's tick.

#### Scenario: Jump to an event
- **WHEN** the user double-clicks an event
- **THEN** playback seeks to its tick, and the Entities tab shows the state at that tick

