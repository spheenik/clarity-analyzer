# string-table-view Specification

## Purpose
Show the replay's string tables as they are at the current tick, so the user can inspect their keys and raw values.
## Requirements
### Requirement: Table list
The String Tables tab SHALL list every string table of the replay with its number of entries at the current tick, and SHALL offer a text filter on the table name.

#### Scenario: Entry count follows playback
- **WHEN** entries are added to a table during playback
- **THEN** its entry count in the list increases in the same tick update

### Requirement: Entries of the selected table
For the selected table the tab SHALL list its entries at the current tick with index, key, value size in bytes and the start of the value in hexadecimal, and SHALL offer a text filter on the key. Entries without a value SHALL show an empty size and value. The title SHALL name the table and its entry count.

#### Scenario: Key-only table
- **WHEN** the user selects a table whose entries have no values
- **THEN** the entries are listed with index and key, and size and value are empty

### Requirement: Value hex dump
For the selected entry the tab SHALL show its complete value as a hex dump with offsets and printable characters, scrollable for large values.

#### Scenario: Large value
- **WHEN** the user selects an entry with a value of 20 KB
- **THEN** the hex dump shows the whole value and can be scrolled

### Requirement: Correctness across seeks
After any seek, forward or backward, and after every tick during playback, the table list and the entries SHALL equal the parser's string tables at the current tick, including when playback is paused after the seek. Entries removed by a backward seek SHALL disappear.

#### Scenario: Backward seek while paused
- **WHEN** playback is paused and the user drags the slider back to a tick where a table had fewer entries
- **THEN** the table's entry count and entry list show the state at that tick

