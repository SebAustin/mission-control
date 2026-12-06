# Mission Control

A spatial AI workspace for the PICO Platform: the user asks a question and an AI model answers by arranging a room of panels around them.

## Language

**Mission Control**:
The app itself.
_Avoid_: Workspace, the app

**Question**:
What the user asks Mission Control to brief them on.
_Avoid_: Prompt, query, request

**Briefing**:
The full set of Panels produced for one Question, including Panels added later by Expand. It's the unit that gets saved and reopened from history.
_Avoid_: Session, workspace, result

**Question Bar**:
The window where the user types a Question; it stays open during a Briefing, holds History, and is the anchor every Slot is placed from.
_Avoid_: Console, home, main window

**Panel**:
One floating window inside a Briefing, showing a single kind of content.
_Avoid_: Window, card, widget

**Panel Type**:
The kind of content a Panel shows: Summary, Sources, Chart or Timeline.
_Avoid_: Panel kind, template

**Slot**:
A named position around the Question Bar (such as center, left, below) where the model asks for a Panel to be placed; reopening a Briefing puts Panels back in their Slots.
_Avoid_: Position, coordinates, anchor

**Expand**:
Asking a follow-up scoped to one Panel, which adds child Panels stacked beneath that parent within the same Briefing. Closing a Panel also closes its children.
_Avoid_: Drill down, zoom, follow-up

**System Panel**:
A Panel that Mission Control shows by itself rather than one the model chose, such as the Welcome Panel on first launch or an Error Panel when a Briefing fails.
_Avoid_: Dialog, toast, modal

**Sample Briefing**:
A ready-made Briefing shipped with the app that opens without a network connection and is labelled as a sample.
_Avoid_: Demo, fixture, canned answer

**History**:
The saved Briefings on the device, each reopened with its content and Panel arrangement.
_Avoid_: Recents, library
