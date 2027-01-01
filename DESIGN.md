---
version: alpha
name: Shima Sanpo
description: Language practice for a walk, with generous type, a single next action and a boat that marks the current line.
colors:
  light:
    bg: "#F2FBF7"
    surface1: "#FFFFFF"
    surface2: "#EFFAF8"
    surface3: "#DFF0EF"
    borderSubtle: "#CBDFDD"
    borderStrong: "#607D7C"
    textPrimary: "#102D35"
    textSecondary: "#315057"
    primary: "#00624D"
    onPrimary: "#FFFFFF"
    primaryContainer: "#B1F3D9"
    onPrimaryContainer: "#06392E"
    info: "#1854AB"
    warning: "#7A4A00"
    danger: "#A12A2A"
    onDanger: "#FFFFFF"
    reading: "#194E96"
    green: "#00624D"
    greenContainer: "#C4F5D8"
    blue: "#1854AB"
    blueContainer: "#DCEBFF"
    violet: "#6840AE"
    violetContainer: "#EDE3FF"
    amber: "#8A4200"
    amberContainer: "#FFE5AA"
    pink: "#A7255B"
    pinkContainer: "#FFDEEB"
  dark:
    bg: "#071B1C"
    surface1: "#112E2F"
    surface2: "#1A3737"
    surface3: "#254443"
    borderSubtle: "#496867"
    borderStrong: "#88ABA5"
    textPrimary: "#F3FAF7"
    textSecondary: "#C3DCD6"
    primary: "#64E8B6"
    onPrimary: "#06291E"
    primaryContainer: "#0D4A39"
    onPrimaryContainer: "#D7FFF1"
    info: "#96C9FF"
    warning: "#FFBF75"
    danger: "#FF9DA0"
    onDanger: "#3A0A0C"
    reading: "#B2D8FF"
    green: "#64E8B6"
    greenContainer: "#0B4339"
    blue: "#96C9FF"
    blueContainer: "#1B3049"
    violet: "#D0B3FF"
    violetContainer: "#34274B"
    amber: "#FFBF75"
    amberContainer: "#45311B"
    pink: "#FFA1C7"
    pinkContainer: "#472131"
typography:
  displaySmall: {fontFamily: system-ui, fontSize: 32px, fontWeight: 500, lineHeight: 40px, letterSpacing: -0.5px}
  headlineMedium: {fontFamily: system-ui, fontSize: 24px, fontWeight: 600, lineHeight: 32px}
  headlineSmall: {fontFamily: system-ui, fontSize: 20px, fontWeight: 600, lineHeight: 28px}
  titleLarge: {fontFamily: system-ui, fontSize: 18px, fontWeight: 600, lineHeight: 26px}
  titleMedium: {fontFamily: system-ui, fontSize: 16px, fontWeight: 600, lineHeight: 24px}
  titleSmall: {fontFamily: system-ui, fontSize: 16px, fontWeight: 600, lineHeight: 24px}
  bodyLarge: {fontFamily: system-ui, fontSize: 16px, fontWeight: 400, lineHeight: 24px}
  bodyMedium: {fontFamily: system-ui, fontSize: 14px, fontWeight: 400, lineHeight: 20px}
  bodySmall: {fontFamily: system-ui, fontSize: 14px, fontWeight: 400, lineHeight: 20px}
  labelLarge: {fontFamily: system-ui, fontSize: 16px, fontWeight: 600, lineHeight: 22px}
  labelMedium: {fontFamily: system-ui, fontSize: 13px, fontWeight: 500, lineHeight: 18px, letterSpacing: 0.2px}
  labelSmall: {fontFamily: system-ui, fontSize: 13px, fontWeight: 600, lineHeight: 18px, letterSpacing: 0.2px}
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 24px
  xxl: 32px
  xxxl: 48px
rounded:
  sm: 8px
  md: 12px
  lg: 16px
motion:
  slider-grip: {duration: 140ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  play-pause: {duration: 180ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  save-mark: {duration: 320ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  answer-mark: {duration: 420ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  detail-step: {duration: 216ms, delay: 0ms, timingFunction: "cubic-bezier(0.2, 0, 0.1, 1)"}
  tab-hop: {duration: 300ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  island-inset: {duration: 288ms, delay: 0ms, timingFunction: "cubic-bezier(0.28, 0, 0.12, 1)"}
  island-expand: {duration: 288ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  change-line: {duration: 600ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  welcome-boat: {duration: 850ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  earn-star: {duration: 780ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  practice-progress: {duration: 300ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
  daily-progress: {duration: 350ms, delay: 0ms, timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"}
components:
  screen: {backgroundColor: "{colors.light.bg}", textColor: "{colors.light.textPrimary}", typography: "{typography.bodyLarge}"}
  screen-dark: {backgroundColor: "{colors.dark.bg}", textColor: "{colors.dark.textPrimary}", typography: "{typography.bodyLarge}"}
  card: {backgroundColor: "{colors.light.surface1}", textColor: "{colors.light.textPrimary}", typography: "{typography.bodyLarge}", rounded: "{rounded.lg}", padding: "{spacing.lg}"}
  card-dark: {backgroundColor: "{colors.dark.surface1}", textColor: "{colors.dark.textPrimary}", typography: "{typography.bodyLarge}", rounded: "{rounded.lg}", padding: "{spacing.lg}"}
  divider: {backgroundColor: "{colors.light.borderSubtle}"}
  divider-dark: {backgroundColor: "{colors.dark.borderSubtle}"}
  control-outline: {backgroundColor: "{colors.light.borderStrong}"}
  control-outline-dark: {backgroundColor: "{colors.dark.borderStrong}"}
  button-primary: {backgroundColor: "{colors.light.primary}", textColor: "{colors.light.onPrimary}", typography: "{typography.labelLarge}", rounded: "{rounded.md}"}
  button-primary-dark: {backgroundColor: "{colors.dark.primary}", textColor: "{colors.dark.onPrimary}", typography: "{typography.labelLarge}", rounded: "{rounded.md}"}
  button-tonal: {backgroundColor: "{colors.light.primaryContainer}", textColor: "{colors.light.onPrimaryContainer}", typography: "{typography.labelLarge}", rounded: "{rounded.md}"}
  button-tonal-dark: {backgroundColor: "{colors.dark.primaryContainer}", textColor: "{colors.dark.onPrimaryContainer}", typography: "{typography.labelLarge}", rounded: "{rounded.md}"}
  material-error: {backgroundColor: "{colors.light.danger}", textColor: "{colors.light.onDanger}"}
  material-error-dark: {backgroundColor: "{colors.dark.danger}", textColor: "{colors.dark.onDanger}"}
  information: {backgroundColor: "{colors.light.surface1}", textColor: "{colors.light.info}"}
  information-dark: {backgroundColor: "{colors.dark.surface1}", textColor: "{colors.dark.info}"}
  warning: {backgroundColor: "{colors.light.surface1}", textColor: "{colors.light.warning}"}
  warning-dark: {backgroundColor: "{colors.dark.surface1}", textColor: "{colors.dark.warning}"}
  kana: {backgroundColor: "{colors.light.surface1}", textColor: "{colors.light.reading}"}
  kana-dark: {backgroundColor: "{colors.dark.surface1}", textColor: "{colors.dark.reading}"}
  choice-track: {backgroundColor: "{colors.light.surface3}", rounded: "{rounded.md}", padding: "{spacing.xs}"}
  choice-track-dark: {backgroundColor: "{colors.dark.surface3}", rounded: "{rounded.md}", padding: "{spacing.xs}"}
  tag: {backgroundColor: "{colors.light.surface2}", textColor: "{colors.light.textSecondary}", rounded: "{rounded.sm}"}
  tag-dark: {backgroundColor: "{colors.dark.surface2}", textColor: "{colors.dark.textSecondary}", rounded: "{rounded.sm}"}
  tag-n5: {backgroundColor: "{colors.light.greenContainer}", textColor: "{colors.light.green}", rounded: "{rounded.sm}"}
  tag-n5-dark: {backgroundColor: "{colors.dark.greenContainer}", textColor: "{colors.dark.green}", rounded: "{rounded.sm}"}
  tag-n4: {backgroundColor: "{colors.light.blueContainer}", textColor: "{colors.light.blue}", rounded: "{rounded.sm}"}
  tag-n4-dark: {backgroundColor: "{colors.dark.blueContainer}", textColor: "{colors.dark.blue}", rounded: "{rounded.sm}"}
  tag-n3: {backgroundColor: "{colors.light.violetContainer}", textColor: "{colors.light.violet}", rounded: "{rounded.sm}"}
  tag-n3-dark: {backgroundColor: "{colors.dark.violetContainer}", textColor: "{colors.dark.violet}", rounded: "{rounded.sm}"}
  tag-n2: {backgroundColor: "{colors.light.amberContainer}", textColor: "{colors.light.amber}", rounded: "{rounded.sm}"}
  tag-n2-dark: {backgroundColor: "{colors.dark.amberContainer}", textColor: "{colors.dark.amber}", rounded: "{rounded.sm}"}
  tag-personal: {backgroundColor: "{colors.light.pinkContainer}", textColor: "{colors.light.pink}", rounded: "{rounded.sm}"}
  tag-personal-dark: {backgroundColor: "{colors.dark.pinkContainer}", textColor: "{colors.dark.pink}", rounded: "{rounded.sm}"}
---

## Overview

Shima Sanpo is a language learning app for a walk. It opens into a multilingual library, with an extended Japanese course for listening, study and review. A learner with one hand free should recognise their conversation, start it and find their place again after an interruption. Give the next sentence the most space. Let a bright island postcard welcome them and a small otter mark their progress.

Start with [the library](android/docs/DESIGN-LIBRARY.md), [Islands](android/docs/images/walk-home.png), [the player](android/docs/images/walk-player.png) and [a completed review](android/docs/images/review-finish.png). The current web and Android interfaces share the [cross-platform component guide](docs/learning-interface.md). The [language app survey](docs/language-apps.md) records the comparisons that informed the common learning flow.

## Colors

Keep the centre quiet. In daylight use white reading surfaces on pale mint with deep teal ink. At night use mint actions on dark teal. Spend the brightest colour on the illustration, the active control and small landmarks. Keep text on solid surfaces outside the artwork.

Use `Ri.c` tokens. In the portable palette `green` means the green ink and `greenContainer` its fill. The same naming applies to each accent. N5 is green, N4 blue, N3 violet, N2 amber and personal islands pink. Pair each with its name. Reserve warning and danger for their actual meanings. Maintain at least 6:1 for body and reading text, 4.5:1 for accent ink and 3:1 for control edges. Preserve the independent high-contrast and cream palettes in [Theme.kt](android/app/src/main/java/com/elgansayer/shimasanpo/ui/theme/Theme.kt).

## Typography

The front matter uses portable px values at the base size. Read type numbers as sp and layout numbers as dp in Android. Use the theme slots and honour both app and system scaling. Body text is 16/24, supporting text 14/20 and button labels 16/22. Offer Atkinson Hyperlegible Next and BIZ UDPGothic alongside system fonts.

Use `Ri.jp` for Japanese and tag the language for screen readers. Keep Japanese, readings, romaji and English independently adjustable. Give a long line room to wrap and scroll. Keep words still during reading, playback and recall. Respect hidden English in previews as well as in lessons.

## Layout

Use 16dp outer and card padding, 8dp between neighbours, 12dp between cards and 24dp between sections. Place one filled action in each decision area. A tap starts the current walk with working voices. The title opens the lines. The clock sets a limit. Only show the mini player on Islands during active playback, once the current postcard has scrolled away. Keep Cards, Quiz and other activities free of walk controls.

On short screens or at large type sizes, keep the play buttons fixed and scroll the line slider with the reading. Give related settings their own pages. Use short switch labels and reserve subtitles for current values or consequences.

Stack actions when labels grow. Let artwork shrink, move beside the content or disappear before it pushes the first action off screen. Pin transport below the text or beside it in a short window. Switch the main tabs to a rail at 600dp wide or 480dp in landscape. Centre the reading area beside it.

## Elevation & Depth

Separate surfaces with spacing, a tonal change and a 1dp card edge. Use a strong border on sheets, menus, inputs and dialogs. Keep keyboard focus visible on both black and white. Give a passive card ordinary reading semantics.

## Shapes

Use 8dp corners for tags, 12dp for buttons and 16dp for cards and sheets. Keep transport circles and progress tracks round. Give buttons and tappable icons at least 48dp of touch space. A decorative icon tile can be smaller inside a tappable row.

## Motion & Micro-interaction

**Avoid slow page fades.** The owner welcomes visible transitions, including hero animations. Show the new page at full contrast, keep input live and let one movement explain what changed. Check a round trip at normal speed. Avoid dissolving one set of words over another or delaying a control until an animation finishes.

Give settings and library tools a 12dp step over 216ms. Reverse it on Back and mirror it for right-to-left menus. The library and its reader share a horizon. Keep the boat at the real line when an island opens. On the main tabs the mint selection folds into a bead, hops over the icons in 300ms and opens around the destination. On a rail, take the outside edge past the labels. Keep every target still.

In the Japanese course, one illustrated bay connects Welcome, Your islands and Player. Greet once. Let the postcard tuck into Player and expand on return over 288ms. Keep one boat, preserve the painting’s proportions and carry the real line position. Move the caption beside the edge of the picture and reserve the picture’s changing height above the sentence. If the picture is clipped, missing, below the sentence or from another island, skip that move.

The otter arrives once in 850ms. The lighthouse answers with a glint. Moving to a new line leaves a brief wake over 600ms. Keep the Japanese still. The reading pose gives the learner time to think. Save the 780ms star for a completed goal, walk or round.

Change the action, accessible name and written answer immediately. Let the icon finish afterwards. A slider responds under the finger without moving its stops. A saved mark lifts once. Go straight to rest on restoration or with system animations off. Haptic ticks belong to deliberate adjustments. See [motion examples and decisions](android/docs/DESIGN-MOTION.md).

## Voice & Content Strategy

Use sentence case and the learner’s next verb. A fresh installation asks for a learning language once. A returning learner sees the name of an island they can open and their saved place. Name languages in the interface language and include their own names in search. Keep learning language, meanings and app language independent. Put later changes in Settings.

In the Japanese course, start with **Start listening**. Use **Resume audio** only for a paused lesson. An unavailable voice needs **Read island** and **Audio help**. Say **N5 · Lines 3–4** when those lines will open. Prefer a specific next step to praise or a technical status.

## Components

- **Start with one pair.** Show the original and its meaning in separate fields. Keep Save visible with the keyboard up. Accept a pasted list too. Show the selected translation and download size before offering the full language list.
- **Choose a control.** Use `SliderRow` for ordered quantities and `PresetSlider` for uneven stops. Show the value and unit. Offer step buttons or Previous and Next. Keep named alternatives visible and use a switch for a binary preference.
- **Choose a commitment point.** Preview size changes live. Seek or switch sections once on release. A timer or dictionary jump needs explicit confirmation. Back discards an unconfirmed change.
- **Keep the learner’s place.** Search, favourites, vocabulary, kanji and course practice open the requested item independently of the audio bookmark. Manual line changes reveal the top of the sentence. Automatic playback respects reading scroll.
- **Finish a thought.** A review keeps its questions and answer through rotation and changes to the due list. Show the whole sentence, let the learner advance, then offer a retry of missed lines.

## Do's and Don'ts

Show the current conversation once. Avoid duplicate destinations, setup checklists above the welcome actions, gesture-only controls and looping rewards. Put occasional tools beside the item they affect. Give people a route back with their work intact.

Check the empty library and an installed course separately. Try returning, an unavailable voice, enlarged text, right-to-left menus, reduced motion, a narrow landscape window and a keyboard shortcut immediately after touch. Test legibility with people separately from label fit.

For implementation, use the [Renshuu UI guide](docs/ui/README.md) and the [Android design system](android/docs/DESIGN-SYSTEM.md). For the brief, evidence, rejected approaches and next experiments, open the [design memory](android/docs/DESIGN-MEMORY.md). When a token or interaction changes, reconcile this file with the running app and record why.
