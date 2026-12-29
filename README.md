# Bounty List
Tasks, home screen board, marks and money for Android. Offline; no server, no ads, no tracking.

- `app/src/main/java/.../core`: rules for marks, dates and money, without Android code
- `Store.kt` data file and backup, `Reminders.kt` alarms, `BoardWidget.kt` home screen board, `Screens*.kt` the screens
- `art/koi.py` draws the koi and water artwork
- `.github/workflows/build.yml` builds an unsigned APK and tries it on an Android 13 emulator

The signing key and your own data are never stored here.
