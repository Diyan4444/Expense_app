# Family Expenses (Android)

An open-source expense tracker for one family. Cash spends are typed in; UPI, card and bank payments are
logged automatically from bank SMS, then the app notifies you to add tags and details.

**Status:** milestone 1, single user. Family groups, roles and sync come next.

## What works now

- Sign in with email + password (with email verification) or Google; one account per email.
- Bank / UPI / card SMS are read on the phone and logged as "details pending" under the signed-in person.
  The SMS text itself is never saved or uploaded.
- Notification after each auto-logged payment; tapping it opens that payment to add tags.
- Manual entry for cash, with quick tags.
- Reminders at 3 pm and 9 pm.
- This month's spent / received summary.

## Set it up yourself

1. Clone the repo and open it in Android Studio.
2. Create your own project in the [Firebase console](https://console.firebase.google.com/) (free Spark plan).
3. Add an Android app with package name `app.project.expenseapp` (or change `applicationId` in
   `app/build.gradle.kts` to your own).
4. Authentication > Sign-in method: enable **Email/Password**. Optionally enable **Google** and add your
   debug SHA-1 (`./gradlew signingReport`).
5. Download `google-services.json` into `app/`. It is git-ignored, so your keys never reach GitHub.
6. Run the app. Without Google enabled, the Google button is simply hidden.

## Why it is not on Google Play

Google Play only lets default SMS, phone or assistant apps read SMS, so this app is released as an APK.
On Android 13 and later, Android blocks SMS access for apps installed this way until you open
**App info > ⋮ > Allow restricted settings**. The app's Settings screen walks you through it.

## Tests

`app/src/test/java/app/project/expenseapp/SmsParserTest.kt` checks the SMS reader against sample bank
messages. If a real bank SMS is missed or read wrongly, add it as a test case and fix `SmsParser.kt`.
