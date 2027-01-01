# Briefs and working notes

These starting points are plain text. Use them in an assistant or a design review. Replace the example task with the one that matters. With the skill installed, use `$shima-design` in Codex or `/shima-design` in Claude Code. You can also copy the prompts directly.

## Continue Shima Sanpo

> Read DESIGN.md and android/docs/DESIGN-MEMORY.md. Inspect the current code and the last evidence for the screen before using an old assumption. I want to improve the first five-minute walk. Compare a clock alone with a labelled time action on the same screen. Preserve immediate listening, large type, TalkBack, the ability to back out and the existing audio bookmark. Tell me what each version costs a returning learner. Show both versions and an unprompted task that could decide between them. Keep this round to a proposal.

## Review another product

> A returning user wants to edit one photo without losing their crop. Review the first action, an interruption and the return. Follow the controls into the code. Find repeated choices and state that the screen makes the user remember. Rank findings by consequence and frequency. Suggest the smallest effective change and describe a counterexample. Use the existing visual identity. Keep hypotheses separate from observed failures.

## Implement a bounded improvement

> Improve the route from a paused recipe step to an ingredient substitution and back. Keep the step and running timer intact. Start from the existing code and component library. Choose controls by the precision and commitment they need. Keep advanced tools reachable. Try the route with large text, reduced motion and an alternative to dragging. Compare the same starting state before and after. Record the change, costs, evidence and untested risks.

## Research a fresh set of examples

> Compare how relevant products let someone continue after an interruption. Define the platform, region and dates behind “leading” and include a specialist product. For each source, describe the visible evidence, a plausible reason, one thing that would fail in our context and a test. Distinguish hands-on use, first-party explanations, store marketing and rankings. Link the originals. Make an original design that fits our audience.

## Draft a DESIGN.md for another product

Use this as a writing prompt. Replace each bracketed phrase with a specific example. If a value is unknown, name the person or test that can settle it. A tool that expects structured tokens will also need the host app’s actual theme values in its supported format.

```markdown
# [Product]

## Overview
[Person] needs to [outcome] in [circumstance]. They recognise success by [visible or audible result].

## First action and return
The first useful action is [verb and object]. On return, restore [state].
When [dependency] fails, keep [work] available and offer [recovery].
Clear [temporary or private data] when [event] ends.

## Visual language
Use [named roles from the app] for text, actions, surfaces, outlines and states.
Keep [content] legible at [supported scales and widths]. Show [one real example].
Use [spacing, type and shapes] from [implementation]. Give [one distinctive feature] a job.

## Interaction
[Component] previews [value]. It commits on [event]. Cancel restores [state].
Offer [alternative to a drag or gesture]. Reveal [advanced action] at [point of use].
[Feedback] marks [change]. With motion off or colour unavailable, [same information].

## Voice
Use [real label] for [specific state]. If [error], say [message and next action].

## Evidence
See [current screen, component and test]. Revisit [decision] if [observable condition].
```

## Capture a decision

Copy the fields that help a future maintainer. Record one decision at a time.

| Field | Example from this session |
|---|---|
| Date, version, owner | 29 December 2026, Shima Sanpo Android, [change #42](https://github.com/elgansayer/shima-sanpo/pull/42) |
| Person and moment | Someone opening Study before starting a course |
| Observed problem | “Continue N5” implied a previous visit on a clean install. |
| Alternatives | “Open course” stays true but hides the destination. A line range exposes what will open. |
| Choice and why | Use the course’s own section formatter so the card and lesson agree. |
| Cost | A range can be unfamiliar before the learner knows the course structure. |
| What must survive | The chosen part can change independently of the listening position. |
| What was tested | First use showed Lines 1–2. Moving a stop, leaving and reopening showed Lines 3–4 and Ken’s question. |
| What would change the choice | People repeatedly choose the wrong conversation or misread the line range as progress. |
| Status and next check | Implemented. Ask a newcomer what they expect to see before tapping. |

## Map the state behind one action

| Starting state | Action | What can change | What stays | Cancel or failure | Proof |
|---|---|---|---|---|---|
| Line 8 paused, all islands | Open a search hit | The visible reading position | Audio line, route, pause state | Back returns to the result | Return to the player and resume line 8 |
| Walk in progress | Drag the duration to 10 minutes | The sheet’s draft | Audio and previously applied limit until confirmation | Dismiss to discard | Reopen and check the active timer |
| Wrong answer visible | Turn the phone | Arrangement of buttons | Question, selected answer, correction and retry | Continue deliberately | No double scoring or lost feedback |

## Run a first-use check

Give a participant a goal without the button name. Let them say what they expect before acting. For two first-use variants, show each person one version initially. With the same person on both versions, record the order and treat the second attempt as learned use. A screen recording or quote needs the participant’s agreement.

| Record | Notes to capture |
|---|---|
| Conditions | Variant, device, window size, text and motion settings, installed voices or equivalent dependency, starting data |
| Prompt | Exact words, free of hints |
| First action | Where they went, what they expected and what happened |
| Path | Detours, missed targets, help, recovery and any surprising change of state |
| Outcome | Finished unaided, with help or stopped. Record the actual destination or saved value. |
| Confidence | Ask what would happen if they tried again. Separate their words from the observer’s theory. |
| Decision | Keep, revise or investigate. Include evidence that would reverse the call. |

Use a clock only for a clearly defined start and finish. Keep first-tap success separate from full completion. A person can tap the right place and still receive the wrong result. Keep personal observations private. Share only what is appropriate and agreed.

## Leave the next session a reliable starting point

Write the current rules in `DESIGN.md`. Keep dated reasoning, failed experiments and comparison sources in a decision record. Link the actual component and the smallest test that can disprove the claim. If behaviour changes, add a dated correction or a superseding decision and keep older results tied to their revision.

A short handoff should answer five questions. What can I try now? What changed and why? What got harder? Which version was actually tested? What should I observe next?
