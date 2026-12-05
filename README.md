# Family Expenses (Android)

An open-source expense tracker for one family. Cash spends are typed in; UPI, card and bank payments are
logged automatically from bank SMS, then the app notifies you to pick a category.

Everything runs on free tiers: Firebase Auth and Firestore on the Spark plan, no Cloud Functions, no phone OTP.

## Features

**Logging**
- Sign in with email + password (with email verification) or Google; one account per email.
- Bank / UPI / card SMS are read on the phone and logged as "details pending" under the person whose phone
  received them. The SMS text itself is never saved or uploaded.
- A notification after each auto-logged payment opens that entry. It also says when the payment settled a
  bill, looks like a duplicate of something typed in by hand, or looks like a refund.
- Manual entry for cash, with categories, tags, "paid by" (any family member) and "only me" privacy.
- Refunds reduce spending (and the original category if linked) instead of counting as income.
- Delete goes to **Recently deleted** for 30 days, with Undo.
- Edit history on every entry: who changed what, and when.

**Planning**
- Monthly budgets (overall and per category) with alerts at 80% and 100%.
- Bills, EMIs, insurance and recurring income (salary, rent received). Marking one paid logs it once,
  even on a double tap, and reuses a matching SMS entry if one already arrived.
- Reminders at 3 pm and 9 pm.
- Insights: by category, by family member, month comparison.

**Family**
- One family per person, up to 15 members.
- Roles like a WhatsApp group: **Owner**, **Admin**, **Member**, **Viewer**. Admins invite and approve;
  only the owner can delete the family or hand over ownership.
- Join with a 6-character invite code (valid 48 hours); an admin approves each request.
- Shared entries, budgets and bills sync through Firestore. The phone keeps its own copy, so the app works
  offline and catches up later. "Only me" entries never leave the phone.
- Mine / Family toggle on Home and Insights.

**Data**
- Backup and restore (JSON, all-or-nothing, refuses files from a newer app version), CSV export.
- App lock with fingerprint / screen lock.
- Delete account: removes your data from the phone, your family membership and your sign-in.

## Set it up yourself

1. Clone the repo and open it in Android Studio.
2. Create your own project in the [Firebase console](https://console.firebase.google.com/) (free Spark plan).
3. Add an Android app with package name `app.project.expenseapp` (or change `applicationId` in
   `app/build.gradle.kts` to your own).
4. Authentication > Sign-in method: enable **Email/Password**. Optionally enable **Google** and add your
   debug SHA-1 (`./gradlew signingReport`).
5. **Firestore Database > Create database**: choose **Standard edition**, location `asia-south1` (Mumbai)
   or the region nearest you (it can't be changed later), and start in **production mode**.
6. Firestore > **Rules**: replace everything with the contents of `firestore.rules` from this repo and click
   **Publish**. Without these rules the family features won't work, and with test-mode rules anyone could
   read your data.
7. Download `google-services.json` into `app/`. It is git-ignored, so your keys never reach GitHub.
8. Run the app. Without Google enabled, the Google button is simply hidden.

## Why it is not on Google Play

Google Play only lets default SMS, phone or assistant apps read SMS, so this app is released as an APK.
On Android 13 and later, Android blocks SMS access for apps installed this way until you open
**App info > ⋮ > Allow restricted settings**. The app's Settings screen walks you through it.

## Tests

Unit tests (run on the computer, right-click `app/src/test` > Run tests):
- `SmsParserTest`: the SMS reader against sample bank messages. If a real bank SMS is missed or read
  wrongly, add it as a test case and fix `SmsParser.kt`.
- `MoneyLogicTest`: totals, refunds, budgets, recurring dates, bill matching and duplicate detection.
- `FamilyAndBackupTest`: role permissions (these mirror `firestore.rules`), backup validation, edit history.

Device test (needs a phone or emulator, `app/src/androidTest`):
- `MigrationTest`: builds a database from the first version of the app and checks it upgrades with no
  data lost.
