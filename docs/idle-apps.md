# Idle apps

The following categories of apps do not count as screen time: maps,
finance, transport, utilities, work, authentication, government and
e-readers. Not all apps are supported.

While you’re using a supported app, its time reduces the screen-time
counters, and reminders stay hidden until you leave the app.
Keeping an app open in the background does not make other apps idle.
The exemption covers the entire app, including nonessential screens.

## Editing the list

`app/src/main/java/com/vimutti/IdleApps.kt` contains the eight category sets
and their combined `IDLE_APP_PACKAGES` set. The list is curated, not exhaustive.

Government coverage prioritizes Brazilian services, including gov.br and
digital driving documents, alongside selected services in other countries.

Use exact Android package IDs, never labels, substrings or prefixes.
Check IDs against official download links, Google Play's `id` URL parameter,
or F-Droid's `/packages/` URL. Store and paid variants may need separate IDs.
Some older IDs remain for apps that are still installed but no longer listed.
Brazilian government apps can also be checked against the
[official app directory](https://www.gov.br/pt-br/apps).

## Permissions and privacy

Detection uses the existing Usage Access permission and activity lifecycle
metadata, not screen contents, notifications, routes or location. No new
permissions are needed. No app-usage history is saved or transmitted.

Detection is best effort and follows Android's foreground activity events.
It does not detect ongoing calls or navigation in the background, or exempt
an app solely because it is visible in picture-in-picture.
