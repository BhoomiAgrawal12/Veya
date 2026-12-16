<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: AGPL-3.0-or-later
-->

# Play Console

Everything the Console asks for Veya 1.0.0 (`org.prauga.assistant`, versionCode 10000).

## Steps (yours)

1. `./gradlew :app:bundleStandardRelease`, sign with your upload key, turn on Play App Signing.
2. Store listing: texts and images are in `fastlane/metadata/android/en-US/` (title, short and
   full description, `images/icon.png`, `images/featureGraphic.png`, `images/phoneScreenshots/`).
3. App category: Tools. Contact email and website as you like.
4. App content: privacy policy URL, ads (none), app access (no login), content rating
   (questionnaire: no user-generated content shared, no violence etc. → Everyone), target audience
   (18+ is the simplest; Veya isn't for children), data safety (below).
5. Production track, release notes from `fastlane/metadata/android/en-US/changelogs/10000.txt`.

Apps using the Veya SDK pin Veya's signing certificate. After Play App Signing, give them the
SHA-256 of the **app signing key** from the Console, not your upload key.

Veya's release APK requests only: `READ_CONTACTS`, `READ_CALENDAR`, `RECORD_AUDIO`, `SET_ALARM`,
`POST_NOTIFICATIONS` (reminder calls the user sets, and quiet notes and suggestions from connected
apps, off until the user turns them on per app), `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`
and `RECEIVE_BOOT_COMPLETED` (reminder calls), its own
signature permission `org.prauga.assistant.permission.BIND_CONTEXT_PROVIDER`, and the AndroidX
`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. It does **not** request `INTERNET`,
`QUERY_ALL_PACKAGES`, SMS, call log, location or storage permissions. Every build writes its list to
`app/build/permissions/<variant>.txt` and fails if `INTERNET` appears.

None of these permissions is on Play's restricted list that needs the Permissions Declaration Form
(SMS, Call Log, All files access, `QUERY_ALL_PACKAGES`, background location, and so on). Two need a
declaration of their own under App content: `USE_FULL_SCREEN_INTENT` (the full-screen intent
declaration) and, should the Console ask, `SCHEDULE_EXACT_ALARM` (texts below). Veya does not use
`USE_EXACT_ALARM`. Contacts and calendar are still runtime ("dangerous") permissions that reviewers
check against the listing and the Data safety form, so the texts below are for the app content
questions, the review notes and any policy follow-up.

## READ_CONTACTS

**Core functionality:** Calling and texting people by name.

**Declaration text:**

> Veya is an on-device assistant. When the user types a request such as "call Sam" or "text mom
> saying hi", Veya looks up that one name in the phone's contacts to find the number, then opens
> the user's own dialer or messaging app with the number filled in for the user to confirm. The
> permission is requested only the first time the user makes such a request. The lookup happens on
> the device; Veya has no internet permission, does not copy or share contacts, and never places a
> call or sends a message itself. Its on-screen answer (the name and number found) is kept only in
> the conversation history on the phone, which the user can delete. Without the permission, every other feature keeps
> working and calling or texting a number still works. If the user has already granted the
> permission, a phone search the user types ("search my phone for Sam") also lists the contact
> names that match the search; a search never requests the permission.

**User-initiated:** yes, only in response to a request the user typed.

## READ_CALENDAR

**Core functionality:** Answering questions about the user's own schedule.

**Declaration text:**

> Veya is an on-device assistant. When the user asks "what's my next meeting", "what's on my
> calendar tomorrow" or "am I free on Friday", Veya reads the events in that time range from the
> phone's calendars and answers on screen. The permission is requested only the first time the user
> asks such a question. The events are read on the device and are not copied or shared; the
> on-screen answer is kept only in the conversation history on the phone, which the user can
> delete. Veya has no internet permission. Veya cannot change calendars: new events are created by opening
> the user's calendar app with the details filled in. Without the permission, every other feature
> keeps working. If the user has already granted the permission, a phone search the user types
> ("search my phone for dentist") also lists events in the next 30 days whose titles match the
> search; a search never requests the permission.

**User-initiated:** yes, only in response to a question the user typed.

## RECORD_AUDIO

**Core functionality:** Speaking requests instead of typing them.

**Declaration text:**

> Veya listens only while its orb shows it is listening: after the user taps the microphone, or
> opens Veya with the assist gesture (holding the power button) once Veya is the phone's digital
> assistant. Speech is turned into text by the phone's own on-device speech recognizer; Veya never
> records or stores audio, has no internet permission, and keeps only the text the user said, in the
> conversation history on the phone, which the user can delete. Without the permission, typing
> works as before.

**User-initiated:** yes.

## SCHEDULE_EXACT_ALARM

**Core functionality:** Reminder calls: the user asks Veya to call them at a time ("call me at 6 to
remind me about the dentist") and the phone rings at that minute.

**Declaration text (draft):**

> Veya is an assistant whose reminder calls are user-set: the user asks Veya to call them at a time
> they name, and the phone rings like an incoming call at that minute so they can hear the reminder.
> A call that comes minutes late defeats its purpose (leaving for an appointment, taking food out of
> the oven), so Veya schedules one exact alarm per reminder with `setAlarmClock`, which also shows
> the user the upcoming alarm. Veya asks for the special access only through Android's own settings
> page, offered once in the conversation after the user sets a reminder, and keeps working without
> it: the reminder then rings within Android's inexact window and Veya tells the user so. Veya sets
> no exact alarms for anything the user did not ask for. It does not request `USE_EXACT_ALARM`.

**User-initiated:** yes.

## USE_FULL_SCREEN_INTENT

**Core functionality:** Reminder calls ring like an incoming call, over the lock screen, at the time
the user asked for.

**Declaration text (draft):**

> Veya's reminder calls are alarms the user sets by asking ("ring me in 20 minutes about the oven").
> When one is due, Veya shows an incoming-call style notification with Answer and Decline, with the
> ringtone, and uses a full-screen intent so the call shows over the lock screen like an alarm or a
> call, which is how the user expects to be reached at that moment. Answering shows the reminder
> and offers only snooze and done; nothing else in the app is reachable from it while the phone is
> locked. The full-screen intent is used for no other notification. Where Android does not allow
> it, the same call shows as a heads-up notification instead, and Veya offers once to open the
> settings page that allows it.

**User-initiated:** yes, every call is one the user set.

## RECEIVE_BOOT_COMPLETED

**Core functionality:** Reminder calls survive a restart.

**Justification text:**

> Android clears alarms when the phone restarts. Veya listens for the restart (and for clock, time
> zone and exact-alarm permission changes) only to set the alarms for reminder calls the user
> already set; it starts no service and does nothing else.

## Digital assistant role

Veya offers to become the phone's digital assistant (`VoiceInteractionService`, assist gesture).
No form is needed. When the user invokes it over another app, Android hands Veya that screen's text
(never password fields); Veya uses it for that one request, on the device, and the user can turn it
off in Voice and lock screen.

## Package visibility (`<queries>`)

**Justification text:**

> Veya is an assistant that carries out requests with the apps already on the phone. It declares
> package visibility only for standard Android intents: launcher apps (to open an app by name),
> maps (`geo:`), web pages, web and system search, media search and playback, viewers for photos,
> audio, video, PDFs and office documents (`content:` URIs), camera and sound recording,
> alarms and timers, calendar inserts, contact inserts, the dialer (`tel:`), messaging (`smsto:`),
> email (`mailto:`), plain-text sharing, and apps that offer Veya's own provider service. The list of
> matching apps is used on the device to show the user which apps can do each task, to let the user
> pick a preferred app, and to open that app. It is never stored as an inventory, logged or sent
> anywhere; Veya has no internet permission.

The launcher `<queries>` entry (`MAIN` + `LAUNCHER`) makes every app with a launcher icon visible.
Intent `<queries>` entries, the launcher one included, are not covered by the `QUERY_ALL_PACKAGES`
declaration, so there is no form to fill in. "open <app>" is a core Veya command; keep the entry and
give the justification above if a reviewer asks.

## Data safety form

- **Does the app collect or share user data?** No. Contacts, calendar events, what the user says,
  reminders and the text on screen are processed and kept only on the device and never transmitted
  (Play does not count on-device processing as collection). Android backup copies only Veya's settings; conversations,
  personal data, habits and anything apps shared are excluded.
- **Is data encrypted in transit?** Not applicable: the app makes no network connections.
- **Can users request deletion?** Yes: "What Veya knows" deletes each kind of stored data, and
  clearing storage or uninstalling removes everything.
- **Ads:** none. **Target audience:** general; not designed for children.

## Privacy policy URL

<https://github.com/PVOT-OSS/Veya/blob/main/PrivacyPolicy.md> works once pushed; a page on
pvot-oss.github.io reads better.
