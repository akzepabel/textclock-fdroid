# TextClock

An Android home-screen widget that shows the current time in German words, e.g. "zehn nach halb drei",
updated every minute.

- Per-widget settings with a live preview: colours, background and opacity, date on/off, and how quarter
  hours and :20/:40 are phrased.
- Resizable in both directions; readable by TalkBack as one sentence.
- Opening the app from the drawer checks the settings that keep the clock running (exact alarms, battery
  optimisation) and can pin the widget to the home screen.
- Survives reboots (the widget is re-armed by a boot receiver).

## Setup

Android SDK and a JDK; open the folder in Android Studio or use the Gradle wrapper.

```bash
./gradlew assembleDebug
./gradlew installDebug         # then add the widget from the launcher's widget list
./gradlew test
```

Kotlin; minSdk 26. The time-to-text conversion (`util/TimeToText.kt`) is plain Kotlin and unit-tested.

## Versions

Versions are `major.minor-yyyyMMdd.n` (versionCode `yyyyMMddnn`); major and minor are set by hand in
`version.properties`. A release is stamped there on its tagged commit, so every build of a tag has the same
version. A release build without a stamp stops; debug builds get `yyyyMMdd99` (name `…-dev`).

## Licence

TextClock is free software under the GNU General Public License, version 3 or later (see `LICENSE`).

The launcher icon is drawn from glyph outlines of the Cabin font by Pablo Impallari (SIL Open Font License
1.1); `icon/make_logo.py` generates it.
