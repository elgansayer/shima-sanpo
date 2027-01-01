---
name: shima-design
description: Revisit Shima Sanpo’s interface decisions or adapt its design method when a user asks for that approach in another product. Covers simplifying a powerful workflow, preserving the user’s place, choosing controls and testing the first action. Use the target product’s identity.
---

# Shima Sanpo design method

Start with the task the person is trying to finish. In Shima Sanpo it was hearing a useful sentence on a walk and returning to the right one after an interruption. In another app, find its equivalent from the brief, real screens and code. Keep a review, a proposal and an implementation distinct. Match the requested scope.

## Choose the context

- **Continuing Shima Sanpo.** In that repository, start with `DESIGN.md` and `android/docs/DESIGN-MEMORY.md`. Use `android/docs/DESIGN-REVIEW.md` for the dated app comparisons, `android/docs/DESIGN-MOTION.md` for transitions and `android/docs/DESIGN-SYSTEM.md` for native details. Check current code before treating a past choice as current. The [case notes](references/case-notes.md) also work away from the repository.
- **Another app.** Use [the field guide](references/field-guide.md) to translate a task, a state transition and a failure into a design. Keep the host product’s vocabulary, audience, visual language and accessibility constraints. Leave the otter, Japanese lesson structure and teal palette with Shima Sanpo unless asked to carry them over.
- **A new session or handoff.** Use [the briefs and record forms](references/templates.md) to pick up a thread, compare two ideas or record why something changed. Update persistent records when that is part of the assignment.

## Work from a real moment

Trace a first use, a return and a failure through the screens and the state behind them. Identify the immediate action, optional controls and the location or draft a detour must preserve. On shared devices distinguish what survives a detour from what must end with the person’s session. Check delayed results and the actual point of commitment. Find where two visible controls imply different outcomes but call the same code, or a caption promises history the person lacks.

Keep the most frequent action in reach. Count any extra taps paid to hide a control and say who pays them. A slider works for an ordered value when the current unit, precise tap alternative and moment of commitment are clear. Present choices by name when comparing them matters. Tie colour or finite motion to a meaningful change and describe the still, non-colour equivalent.

When evaluating, show the most consequential issue first, its reproduction, the affected person, the reason for the proposed change and what would change your mind. Distinguish observed behaviour, interpretation, implementation and experiments. Treat published screenshots as evidence of presentation only. Verify fresh external claims against current sources when relevant.

When implementing, exercise the altered path including the way back. Compare the same content, state and device before and after. Check enlarged text, recovery, reduced motion and an alternative input method relevant to that product. Report actual results, older evidence and remaining human questions separately. A clean run can coexist with an unexplained earlier failure.
