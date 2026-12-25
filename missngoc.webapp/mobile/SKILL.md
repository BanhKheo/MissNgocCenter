---
name: msngoc-mobile-design
description: Use when building or reviewing UI for the Ms Ngoc Android app (Jetpack Compose). Covers brand, color, type, components, screens, Vietnamese wording and accessibility.
user-invocable: true
---

# Ms Ngoc mobile design

Read before writing UI code:

1. [UI-STYLE.md](UI-STYLE.md): tokens, brand motifs, wording, icons, motion, accessibility, open decisions
2. [UI-COMPONENTS.md](UI-COMPONENTS.md): shared composables and their states
3. [UI-SCREENS.md](UI-SCREENS.md): every screen, portrait and landscape, server rules
4. [WEB-PARITY.md](WEB-PARITY.md): web functions, permissions, rules to port, build order
5. [README.md](README.md): architecture, data, course requirements

Non-negotiable:

- Same functions, words, steps and permissions as the web. Read the linked web page before building a screen. Differences only as listed in WEB-PARITY.md.
- Course rules: Compose, Material 3, portrait and landscape, MVVM with ViewModel, StateFlow and LiveData, one package per feature, Room and Retrofit with coroutines, DataStore, Jetpack Navigation.
- Bottom bar with a raised Chụp bài button; no drawer, side bar or rail.
- Blue ink on grid paper, bulb yellow as the accent, light only. No gradients, card shadows, emoji or dynamic color.
- Values come from the theme; hex colors, font sizes and radii exist only in `core/designsystem/theme/`.
- Use the listed components. Add a missing one to UI-COMPONENTS.md first.
- Vietnamese text in `strings.xml`, with the web's words. Server messages unchanged.
- On Capture, the student's name is the largest text.
- Never redraw the logo. Copy icons from `@ant-design/icons-svg`.
- Change only `missngoc.webapp/mobile`; the web and backend are read-only sources.

If the web source and these documents differ, report it instead of choosing silently.

If invoked without a task, ask which screen or component to work on.
