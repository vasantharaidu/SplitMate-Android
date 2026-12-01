# SplitMate Android starter

A Kotlin + Jetpack Compose Android app for friend-group expense sharing.

## Included in this starter
- Multiple groups
- Cloud storage with Firebase Firestore
- Anonymous device sign-in (no password required in this prototype)
- Invite code sharing and joining
- Equal split and custom per-person shares
- Net balances per group
- Settlement summary sharing through Android share sheet (choose WhatsApp)
- CSV export through Android share sheet; Excel can open the CSV

## Important setup before running
1. Create a Firebase project at https://console.firebase.google.com/
2. Add an Android app with package name `com.splitmate.app`.
3. Download `google-services.json` and place it in the `app/` folder.
4. In Firebase Authentication, enable **Anonymous** sign-in.
5. Create a Cloud Firestore database.
6. Review and deploy `firestore.rules`. The included rules are starter rules, not production-hardened.
7. Open this folder in Android Studio (Ladybug or newer), allow Gradle sync, then Run on a device.

## Build APK
In Android Studio choose Build > Build Bundle(s) / APK(s) > Build APK(s).
The debug APK is normally at `app/build/outputs/apk/debug/app-debug.apk`.

## Important limitations of this first MVP
- Anonymous authentication identifies each installation; reinstalling the app can create a new identity.
- Invite-code joining is prototype-grade. For a public release, move joining to a trusted Firebase Cloud Function and harden Firestore rules.
- Custom split amounts are entered in the displayed group-member order.
- CSV export is Excel-compatible; native `.xlsx` formatting and a dedicated monthly report screen are planned next.
- Settlement is currently calculated as net balances; recording a payment/settlement transaction is a next implementation step.
- No Firebase credentials are included. The project cannot connect to your cloud database until you add your own `google-services.json`.
