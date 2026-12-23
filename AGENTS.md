# Vimutti

This Android app provides periodic reminders.

Every `n` minutes, it displays a full-screen popup window containing a
mindful message. The window cannot be dismissed through its own
controls until `s` seconds have elapsed and should remain visible over
ordinary apps.

## Translation

When dealing with translations, keep the original tone. Do not make
simply literal translations. We want translations that resemble native
phrasing, something natural.

## Docs

- Software requirements: `docs/requirements.md` (do not modify it)
- Roadmap: `docs/roadmap.md` (do not modify it)

## Main code files

Under `app/src/main/java/com/vimutti/`:

- `MainActivity.kt`: accessibility setup and reminder status.
- `ReminderService.kt`: automatic accessibility service and overlays.
- `ReminderSession.kt`: reminder timing and dismissal rules.
- `ReminderConfig.kt`: all editable reminder defaults and messages.

Android components and permissions are declared in
`app/src/main/AndroidManifest.xml`.
