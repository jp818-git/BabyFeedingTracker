# Baby Feeding Tracker (Android)

Kotlin + Jetpack Compose + Room + DataStore. Min SDK 26, target SDK 35.

## Open in Android Studio
1. Unzip, then File > Open > select the `BabyFeedingTracker` folder.
2. Let Gradle sync (Android Studio may offer to create the Gradle wrapper and update plugin versions; accept).
3. Run on a device or emulator (API 26+). For alarms, an emulator image with Google Play works well.

## Structure
- `data/` Room entity + DAO, DataStore settings, `FeedingRepository` (all schedule rules)
- `alarm/` `AlarmScheduler` (next-feed + day-rollover alarms), `AlarmReceiver`, `Notifier`, `SystemEventReceiver`
- `ui/` Home, Settings, Onboarding screens, ViewModels

## Quick test
1. Finish onboarding, then set the interval to 1 h and mark a feed done on the Home screen.
2. To test an alarm fast, change the phone clock to a minute before the next feed, or use Settings > start time to place a slot 2 min ahead.
3. Toggle "Schedule from last feed", mark a feed done late, and watch the upcoming times shift (labelled "adjusted").
