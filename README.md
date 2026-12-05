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
- Manual entry for cash, with categories, "paid by" (any family member) and "only me" privacy.
- **Quick add** from a home-screen widget or a notification-shade tile: type "200 petrol" or
  "50 chai cash" and it's saved with amount, category and method filled in (cash unless you write upi,
  card or bank).
- **Merchant memory**: when the same Wi-Fi provider, OTT app, insurer, lender or landlord got the same
  category the last two times, the next bank SMS from them is filled in automatically instead of waiting
  in Pending. Shops like Swiggy or Amazon are never auto-filled.
- **Yearly payments** (insurance, annual fees): switch on "Yearly payment" and the amount is counted as
  1/12 in every month, January to December of that year. The entry still shows the date it was paid.
- **All transactions** screen: everything, newest first, 20 per page, with search and a day filter.
- Refunds reduce spending (and the original category if linked) instead of counting as income.
- Delete goes to **Recently deleted** for 30 days, with Undo.
- Edit history on every entry: who changed what, and when.

**Planning**
- Monthly budgets (overall and per category). No pop-up alerts: how each budget did is shown on Home,
  on the Budgets screen and in the monthly report.
- Bills, EMIs, insurance and recurring income (salary, rent received). Marking one paid logs it once,
  even on a double tap, and reuses a matching SMS entry if one already arrived.
- Reminders at 3 pm and 9 pm.
- **Subscriptions**: mark a bill as a subscription (Netflix, Spotify, apps). Every 2 weeks one
  notification lists what's still running and what it costs a month, so nothing renews unnoticed.
- Insights: by category, by family member, month comparison.
- **Monthly report** on the 1st, as swipeable cards: total and change vs last month, who spent the
  most, top categories, biggest spend and busiest day, budgets, running subscriptions.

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
- `NewFeaturesTest`: yearly spreading, quick add, merchant memory, the monthly report and paging.
- `FamilyAndBackupTest`: role permissions (these mirror `firestore.rules`), backup validation, edit history.

Device test (needs a phone or emulator, `app/src/androidTest`):
- `MigrationTest`: builds a database from the first version of the app and checks it upgrades with no
  data lost.
