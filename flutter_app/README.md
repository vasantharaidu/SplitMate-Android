# Pangu Flutter application

This is the new cross-platform Flutter client. The existing Kotlin Android app remains untouched during migration.

## Requirements

- Flutter stable (Dart SDK constraint is in `pubspec.yaml`)
- Firebase projects and provider credentials are intentionally not committed.

## Bootstrap platform folders

From this directory, run:

```bash
bash tool/bootstrap_platforms.sh
flutter pub get
flutter analyze
flutter test
flutter build web
flutter build apk
```

The bootstrap script uses Flutter's official project generator for Android, iOS and Web platform scaffolding. It sets the Android/iOS bundle identifier to `com.splitmate.app` to retain the existing Android application ID during migration. Store signing and production Firebase configuration are separate release prerequisites.

## Current phase

Phase 0 foundation only. Firebase integration, authentication, domain logic and production features are intentionally not implemented yet.
