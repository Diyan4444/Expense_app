<p align="center">
  <img src="docs/app-icon.png" alt="Family Expenses app icon" width="128" height="128">
</p>

<h1 align="center">Family Expenses</h1>

<p align="center">
  An open-source Android app for tracking a family's spending.<br>
  UPI, card and bank payments log themselves from bank SMS, and cash takes a few seconds to add.
</p>

<p align="center">
  <a href="https://github.com/Diyan4444/Expense_app/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Diyan4444/Expense_app?label=download&color=ff8a3d"></a>
  <a href="https://github.com/Diyan4444/Expense_app/actions/workflows/android.yml"><img alt="Build and tests" src="https://github.com/Diyan4444/Expense_app/actions/workflows/android.yml/badge.svg"></a>
  <a href="LICENSE"><img alt="License: Apache 2.0" src="https://img.shields.io/badge/license-Apache%202.0-3dd6a3"></a>
  <img alt="Android 8.1+" src="https://img.shields.io/badge/Android-8.1%2B-3dd6a3">
</p>

<p align="center">
  <img src="docs/screenshots/01-home.jpg" width="23%" alt="Home: this month's spending, notices and shortcuts">
  <img src="docs/screenshots/03-insights.jpg" width="23%" alt="Insights: spending by category">
  <img src="docs/screenshots/05-pending.jpg" width="23%" alt="Pending: payments logged from SMS waiting for a category">
  <img src="docs/screenshots/06-new-entry.jpg" width="23%" alt="Adding an entry">
</p>

**[Download the latest APK](https://github.com/Diyan4444/Expense_app/releases/latest)** · [More screenshots](#screenshots) · [Set it up](#step-by-step-setup) · [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

---

## Contents

1. [What it is](#what-it-is)
   - [Screenshots](#screenshots)
   - [Tech stack](#tech-stack)
2. [Quick start checklist](#quick-start-checklist)
3. [Credentials and keys you need](#credentials-and-keys-you-need)
4. [Step-by-step setup](#step-by-step-setup)
   - [Step 1: Install the tools](#step-1-install-the-tools)
   - [Step 2: Get the code](#step-2-get-the-code)
   - [Step 3: Create your Firebase project](#step-3-create-your-firebase-project)
   - [Step 4: Turn on sign-in](#step-4-turn-on-sign-in)
   - [Step 5: Create the database and publish the security rules](#step-5-create-the-database-and-publish-the-security-rules)
   - [Step 6: Run it from Android Studio](#step-6-run-it-from-android-studio)
   - [Step 7: Build the APK](#step-7-build-the-apk)
   - [Step 8: Install the APK on a phone](#step-8-install-the-apk-on-a-phone)
   - [Step 9: First use on the phone](#step-9-first-use-on-the-phone)
   - [Step 10: Invite links (optional)](#step-10-invite-links-optional)
5. [Features and how to use them](#features-and-how-to-use-them)
6. [Updating the app](#updating-the-app)
7. [Troubleshooting](#troubleshooting)
8. [Project layout](#project-layout)
9. [Roadmap and known issues](#roadmap-and-known-issues)
10. [Privacy](#privacy)
11. [Why it isn't on the Play Store](#why-it-isnt-on-the-play-store)
12. [License](#license)

---

## What it is

Family Expenses is a private expense tracker for one household. Each person installs the app on their
own phone and signs in. Payments that arrive as bank SMS (UPI, debit/credit card, NEFT/IMPS) are
logged automatically under that person's name. Cash is added by hand. Everyone in the family can see
shared spending, budgets, bills and a monthly report.

- **Works offline.** Everything is saved on the phone first and syncs when there is internet.
- **Free to run.** Uses Firebase's free Spark plan. No paid servers, no phone OTP.
- **Private.** The SMS text itself is never saved or uploaded; only the amount, date, method and
  merchant are kept. Entries marked "Only me" never leave your phone.
- **Your own copy.** Each family builds the app with **its own Firebase project**, so your data lives
  only in your project.

Requires Android 8.1 or newer.

### Screenshots

| Home | Recent entries | Insights |
|:---:|:---:|:---:|
| <img src="docs/screenshots/01-home.jpg" width="240" alt="Home"> | <img src="docs/screenshots/02-home-recent.jpg" width="240" alt="Recent entries on Home"> | <img src="docs/screenshots/03-insights.jpg" width="240" alt="Insights donut chart"> |
| **Day by day and 6-month trend** | **Pending payments** | **New entry** |
| <img src="docs/screenshots/04-calendar-trend.jpg" width="240" alt="Spending calendar and trend"> | <img src="docs/screenshots/05-pending.jpg" width="240" alt="Pending payments from SMS"> | <img src="docs/screenshots/06-new-entry.jpg" width="240" alt="New entry with categories"> |
| **Entry options** | **Settings** | **Reminders and theme** |
| <img src="docs/screenshots/07-entry-options.jpg" width="240" alt="Paid by, method, visibility, repeat"> | <img src="docs/screenshots/08-settings.jpg" width="240" alt="Settings"> | <img src="docs/screenshots/09-settings-reminders.jpg" width="240" alt="Reminders, budgets and theme"> |

### Tech stack

| Part | What it uses |
|---|---|
| Language and UI | Kotlin 2.4, Jetpack Compose (BOM 2026.12) with Material 3, Navigation Compose, shared-element transitions |
| On-phone database | Room 2.8 (SQLite), schema version 6 with tested migrations |
| Sign-in and sync | Firebase Authentication (Google sign-in through Credential Manager), Cloud Firestore for family sharing |
| Background work | AlarmManager reminders, an SMS broadcast receiver, a home-screen widget and a quick-settings tile |
| Security | Biometric app lock, Firestore security rules, nothing sensitive in backups |
| Build | Android Gradle Plugin 9.5, Gradle 9.6, Java 17, minSdk 27 (Android 8.1), targetSdk 37 |
| Tests and CI | JUnit unit tests, a Room migration test, GitHub Actions on every push and pull request |

How the parts fit together, the database tables and the Firestore layout are in
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

---

## Quick start checklist

Tick these off in order. Each one links to its detailed step.

- [ ] Android Studio installed ([Step 1](#step-1-install-the-tools))
- [ ] Code cloned and opened in Android Studio ([Step 2](#step-2-get-the-code))
- [ ] Firebase project created and `google-services.json` placed in `app/` ([Step 3](#step-3-create-your-firebase-project))
- [ ] Google sign-in turned on and your SHA-1 added ([Step 4](#step-4-turn-on-sign-in))
- [ ] Firestore database created and `firestore.rules` published ([Step 5](#step-5-create-the-database-and-publish-the-security-rules))
- [ ] App runs from Android Studio ([Step 6](#step-6-run-it-from-android-studio))
- [ ] APK built ([Step 7](#step-7-build-the-apk)) and installed on each phone ([Step 8](#step-8-install-the-apk-on-a-phone))
- [ ] SMS and notifications allowed on each phone ([Step 9](#step-9-first-use-on-the-phone))

---

## Credentials and keys you need

**There is no `.env` file.** The app has no API keys to paste and needs **no GitHub token** to build or
run. Everything it needs comes from one Firebase file, plus your own signing key if you build a
release APK.

| What | Needed? | Where you get it | Where it goes | Upload to GitHub? |
|---|---|---|---|---|
| **`google-services.json`** | **Yes** | Firebase console, [Step 3](#step-3-create-your-firebase-project) | `app/google-services.json` | **Never** (already in `.gitignore`) |
| **Firebase Authentication** (Google) | **Yes** | Firebase console, [Step 4](#step-4-turn-on-sign-in) | Turned on in Firebase, nothing to copy | Nothing to upload |
| **Firestore security rules** | **Yes** | The `firestore.rules` file in this repo | Pasted into Firebase › Firestore › Rules | The file is public; that's fine |
| **Debug SHA-1 fingerprint** | **Yes** (Google sign-in won't work without it) | `gradlew signingReport`, [Step 3](#step-3-create-your-firebase-project) | Firebase › Project settings › Your apps › Add fingerprint | Not secret, not in the repo |
| **Release keystore (`.jks`) and its passwords** | Only for a signed release APK | You create it, [Step 7](#step-7-build-the-apk) | Anywhere **outside** the project folder | **Never** (`*.jks` is in `.gitignore`) |
| **Release SHA-1 / SHA-256** | **Yes** for release APKs (SHA-1 for sign-in); SHA-256 only for direct-opening invite links | `keytool -list -v -keystore your-key.jks` | Firebase fingerprints; `hosting/public/.well-known/assetlinks.json` | Not secret |
| **Firebase CLI login** | Only for invite links | `firebase login` on your computer, [Step 10](#step-10-invite-links-optional) | Stays on your computer | Nothing to upload |
| **GitHub personal access token** | Only to **push** your own changes to GitHub over HTTPS | GitHub › Settings › Developer settings › Personal access tokens | Typed when `git push` asks for a password (or use GitHub Desktop) | **Never** put it in any file |

What `google-services.json` contains: your Firebase project id, the app id and a Firebase API key.
That API key only identifies your project; your data is protected by sign-in and by the security
rules from Step 5. Keep the file out of GitHub anyway, so nobody else builds apps against your project.

`local.properties` (the path to your Android SDK) is created by Android Studio by itself. It's also
kept out of GitHub.

---

## Step-by-step setup

### Step 1: Install the tools
- **Android Studio** (latest stable): <https://developer.android.com/studio>. It includes the Android
  SDK and the Java it needs.
- **A Google account**, for Firebase. It's free.
- **An Android phone** (8.1 or newer), plus a USB cable or any way to copy a file to the phone.
- **Git** (optional, to clone): <https://git-scm.com>. Or download the code as a ZIP instead.

### Step 2: Get the code
1. On GitHub, click **Fork** to make your own copy (optional, but it lets you keep your changes).
2. Clone it:
   ```bash
   git clone https://github.com/<your-username>/Expense_app.git
   ```
   Or use **Code › Download ZIP** and unzip it.
3. In Android Studio: **File › Open** › pick the `Expense_app` folder.
4. Wait for the first **Gradle sync** to finish (bottom-right progress bar). The first time it downloads
   several hundred MB.

> **Sync fails with `jlink ... does not exist`?** Go to **File › Settings › Build, Execution,
> Deployment › Build Tools › Gradle**, set **Gradle JDK** to **jbr-21**, click OK and sync again.
>
> **Sync fails with `File google-services.json is missing`?** That's expected until you finish Step 3.

### Step 3: Create your Firebase project
1. Open the [Firebase console](https://console.firebase.google.com/) › **Create a project**. Any name
   works. Google Analytics isn't needed.
2. Click the **Android** icon to add an app:
   - **Package name:** `app.project.expenseapp` (or your own, see [Changing the package name](#changing-the-package-name)).
   - **Debug signing certificate SHA-1** (required: the app signs in with Google only): in Android Studio
     open the **Terminal** tab at the bottom and run
     ```bash
     ./gradlew signingReport        # Mac / Linux
     gradlew signingReport          # Windows
     ```
     then copy the `SHA1` value under `Variant: debug`.
3. Click **Download google-services.json** and put the file in the **`app/`** folder, next to
   `app/build.gradle.kts`:
   ```
   Expense_app/
   └── app/
       ├── build.gradle.kts
       └── google-services.json   ← here
   ```
4. Skip the remaining "Add Firebase SDK" screens. The project is already set up.
5. Back in Android Studio, click **File › Sync Project with Gradle Files**.

### Step 4: Turn on sign-in
The app signs in with **Google only** (no email and password).
1. Firebase console › **Build › Authentication › Get started**.
2. **Sign-in method** › **Google** › Enable › pick a support email › Save.
3. Leave **Email/Password** switched **off**.
4. Make sure your SHA-1 is added (**Project settings › Your apps › Add fingerprint**): the debug one
   from Step 3, and later the release one from [Step 7](#step-7-build-the-apk).
5. Download `google-services.json` again (**Project settings › Your apps**) and replace the one in
   `app/`. The new file contains the Google sign-in client id the app needs.

### Step 5: Create the database and publish the security rules
1. Firebase console › **Build › Firestore Database › Create database**.
2. If asked for an edition, choose **Standard**. Pick a location near you (for India: `asia-south1`,
   Mumbai). It can't be changed later.
3. Start in **production mode**.
4. Open the **Rules** tab, delete everything there, paste the full contents of
   [`firestore.rules`](firestore.rules) and click **Publish**.

> Without these rules the family features won't work, and test-mode rules would let anyone read your
> data. **Publish them again every time `firestore.rules` changes** in a new version.

### Step 6: Run it from Android Studio
**On your phone (recommended):**
1. On the phone, open **Settings › About phone** and tap **Build number** 7 times to unlock Developer
   options, then turn on **USB debugging** in Developer options.
   - Samsung: **Settings › About phone › Software information › Build number**.
   - Xiaomi/Redmi/POCO: tap **OS version** (MIUI/HyperOS) 7 times instead, and also turn on
     **Install via USB** and **USB debugging (Security settings)**.
2. Connect the phone with USB and accept the "Allow USB debugging?" prompt on it.
3. In Android Studio pick the phone in the device list at the top, then press **Run ▶**.

**On an emulator:** **Tools › Device Manager › Create device**, pick a phone (for example Pixel 8a),
download a system image, then press **Run ▶**. Emulators can't receive real bank SMS, so use
**+** to add entries by hand.

### Step 7: Build the APK
**Option A: debug APK** (quickest; fine for your own family)
1. **Build › Generate App Bundles or APKs › Generate APKs**
   (older Android Studio: **Build › Build Bundle(s) / APK(s) › Build APK(s)**).
2. When it finishes, click **locate** in the popup. The file is
   `app/build/outputs/apk/debug/app-debug.apk`.

**Option B: signed release APK** (smaller and faster; recommended for sharing)
1. **Build › Generate Signed App Bundle or APK** › **APK** › Next.
2. **Create new...** key store. Save the `.jks` file somewhere safe **outside** the project folder and
   write down both passwords. Every future update must be signed with the same key, or phones will
   refuse to install it over the old version.
3. Choose **release** › Create. The file is `app/release/app-release.apk`.
4. **Required for sign-in on release builds:** add the release SHA-1 in Firebase
   (**Project settings › Your apps › Add fingerprint**). Get it with:
   ```bash
   keytool -list -v -keystore path/to/your-key.jks
   ```

### Step 8: Install the APK on a phone
1. Send the APK to the phone: WhatsApp it to yourself, upload to Google Drive, copy over USB, or attach
   it to a GitHub Release (see [Updating the app](#updating-the-app)).
2. Tap the file on the phone. Android asks to allow installs from that app (Files, Chrome, WhatsApp...).
   Allow it, go back and tap **Install**.
3. If Play Protect warns about an unknown app, tap **More details › Install anyway**. That's normal for
   apps installed outside the Play Store.

### Step 9: First use on the phone
1. Open **Family Expenses** and tap **Continue with Google**, then pick your Google account.
2. Allow **notifications** when asked.
3. **Allow SMS (Android 13 and newer).** Android blocks SMS access for apps installed outside the Play
   Store until you allow it:
   **Settings › Apps › Family Expenses › ⋮ (top right) › Allow restricted settings**, then in the app
   turn on **Settings › Read bank SMS**. The app shows these steps too.
4. **Xiaomi, Redmi, POCO, Vivo, Oppo, Realme, Samsung:** these phones stop background apps. For SMS
   logging and reminders to work on time, open **Settings › Apps › Family Expenses** and set
   **Autostart: on** (where offered) and **Battery: Unrestricted / No restrictions**.
5. **Start or join a family:** **Settings › Family group**. Create one and share the code or WhatsApp
   link, or join with someone else's code.
6. Make a test payment (or wait for your next UPI payment): it shows up on Home with a notification.

### Step 10: Invite links (optional)
Invite links like `https://your-project-id.web.app/join/K7P2QX` need a small web page on Firebase
Hosting (free plan). Without it, people can still join by typing the code.
1. Install [Node.js](https://nodejs.org), then the Firebase tools:
   ```bash
   npm install -g firebase-tools
   ```
2. In the project folder, sign in and deploy:
   ```bash
   firebase login
   firebase deploy --only hosting --project your-project-id
   ```
   Your project id is `project_id` in `app/google-services.json`.
3. In `hosting/public/join.html`, set `APK_URL` to where you publish your APK (your GitHub repository's
   Releases page), then deploy again.
4. To make links open the app directly (instead of the web page's **Open in the app** button), put your
   signing key's SHA-256 fingerprint in `hosting/public/.well-known/assetlinks.json` and deploy again.
   Get it from `gradlew signingReport` (debug) or `keytool` (release).

---

## Features and how to use them

### Logging expenses
| Feature | How to use it |
|---|---|
| **Automatic from bank SMS** | Allow SMS access when asked (or **Settings › Read bank SMS**). Each UPI, card or bank payment appears by itself with a notification. Tap the notification to pick a category. |
| **Add cash** | Tap the round **+** at the bottom, enter the amount, pick a category and save. |
| **Quick add** | Add the **Quick add** widget to your home screen, or the **Quick add** tile to the notification shade (pull down › pencil/edit › drag it in). Type `200 petrol`, `50 chai cash` or `1200 groceries upi` and save. It's cash unless you write upi, card or bank. |
| **Pending** | **Pending › Needs details** lists auto-logged payments that still need a category. |
| **Remembered merchants** | When a Wi-Fi provider, OTT app, insurer, lender or landlord gets the same category twice, the next SMS from them is filled in automatically. Shops like Swiggy or Amazon are never auto-filled. |
| **Yearly payments** | For insurance or yearly fees, turn on **Yearly payment** when adding it. A ₹12,000 premium then counts as ₹1,000 in every month from January to December of that year. |
| **Money coming in** | Choose **Income** and pick what it was. The choices come in three groups. **Money coming back** (Paid back to me, Refund, Reimbursement, Cashback, Deposit returned) lowers your spending and never counts as income; link it to the purchase it belongs to. **Income** (Salary, Stipend, Pocket money, Freelance, Interest, Gift received...) counts as income. **Not counted** (Self-transfer, Borrowed money) is neither. |
| **Paid for someone** | Paid for a friend? On that expense switch on **Paid for someone else**, type who owes you and how much. Home shows **Owed to you**; open it to send a reminder or tap **Got it back**. When their UPI payment arrives, the app recognises the name and suggests linking it. |
| **Tags** | Write hashtags in the note, like `Dinner #goatrip`. The entry is tagged `goatrip`. |
| **Edit or delete** | Tap any entry. Only the person who added it can change or delete it. Or swipe an entry left to delete it; the message at the bottom offers **Undo**. Deleted entries stay in **Settings › Recently deleted** for 30 days. Leaving an entry with unsaved changes asks before throwing them away. |
| **Receipt photos** | In an entry, tap **Take photo** or **Choose photo**. The photo is shrunk and kept in the app's private storage on this phone only (it is not uploaded or shared with the family, and not in backup files). Entries with a photo show a small receipt icon; tap the photo to see it full screen. |
| **Same shop, same category** | After you pick a category for a payment, the app offers to file the other waiting payments to the same shop or person the same way. |
| **Search** | Tap the magnifier on Home (or **See all**). Search by word (`swiggy`, `petrol`, a person), by tag (`#goatrip`), by amount (`>500`, `<200`) or by month (`march`), and combine them. Filter money in or out, or pick a day. The total of what you found is shown on top. 20 entries per page. |
| **Hide amounts** | Tap the eye on Home to hide the money figures while showing the app to someone. |

### Planning
| Feature | How to use it |
|---|---|
| **Budgets** | **Settings › Budgets**: a monthly total plus limits per category. Progress shows on Home and in the monthly report. |
| **Bills, EMIs, insurance, recurring income** | **Pending › Bills & income** › add one and choose how often it repeats. Tap **Mark paid** (or **Mark received** for income). If the bank SMS already came in, it is linked instead of logged twice. |
| **Subscriptions** | When adding a bill, switch on **Subscription** (Netflix, Spotify, apps). Every 2 weeks one reminder lists what's still running, so you can cancel what you don't use. |
| **Reminders** | At 3 pm and 9 pm: add today's cash spends and see bills due. Turn off in **Settings › Daily reminders**. |
| **Weekly summary** | Sundays at 9 pm: what the week cost, where most of it went, and the change from last week. Tap it to open Insights. Turn off in **Settings › Weekly summary**. |

### Reports
| Feature | How to use it |
|---|---|
| **Insights** | The **Insights** tab: spending by category, by family member and by payment method, the last 6 months, and income vs spending. The charts are interactive: tap a donut slice or a category to see its amount, drag along the 6-month line, tap a month's bars. **Day by day** shows the month as a calendar, darker on days you spent more; tap a day for its total. |
| **Monthly report** | A notification on the 1st of every month. The report is a set of swipeable cards: total and change from last month, who spent the most, top categories, biggest spend, budgets and subscriptions. Open it any time from Home or Insights; switch months with the arrows. Tap the PDF icon to save the month as a PDF. |
| **Mine / Family** | In a family, the toggle on Home, Insights and All transactions switches between your own entries and the whole family's. |

### Family
| Feature | How to use it |
|---|---|
| **Start a family** | **Settings › Family** › **Create family**. You become the **Owner**. |
| **Invite** | **Settings › Family** shows your family's code. It stays the same, so you can share it again and again. Tap **Send on WhatsApp** to send a link. **New code** makes a fresh one; the old code and links stop working. |
| **Join** | Tap the invite link (sign in or create an account first if asked), or type the code in **Settings › Family › Join with a code**. Choose whether to share all your earlier entries, only this month's, or none. |
| **Approval** | By default an Owner or Admin approves each person who joins. Turn on **Join without approval** to let people with the code in at once. |
| **Roles** | **Owner** (everything), **Admin** (invite, approve, manage budgets and bills), **Member** (add and share entries), **Viewer** (view only). Tap a member to change their role or remove them. |
| **Settle up** | Home › **Settle up** (in a family): this month's shared spending split equally, what each person paid, and the fewest payments that even it out. **Share with the family** sends the list. It is only a suggestion; the app never moves money. Private entries are left out. |
| **Limits** | One family per person, up to 15 members. Each entry is shared with the family or kept **Only me**. **Paid by** records a payment made by another member. |

### Your data
| Feature | How to use it |
|---|---|
| **App lock** | **Settings › App lock**: fingerprint, face or phone PIN to open the app. |
| **Theme** | **Settings › Theme**: light, dark or same as the phone. |
| **Backup and restore** | **Settings › Back up to a file** saves everything to one file. **Restore from a backup** adds it back; nothing already there is deleted or duplicated. |
| **Spreadsheet** | **Settings › Export spreadsheet** gives a CSV file for Excel or Google Sheets. |
| **Delete account** | **Settings › Delete account** removes your sign-in, your family membership and your data on the phone. |
| **Updates** | When a newer version is published on the project's GitHub Releases page, Home shows a banner with a link to it. |
| **About & licences** | **Settings › About & licences** shows the app version, its licence and the open-source libraries it uses. |
| **App tour** | Four cards on first launch explain auto-logging, money in, tags and search, and families. Replay it from **Settings › Show the app tour**. |
| **Accessibility** | The app follows the phone's font size (up to twice as big), works with TalkBack (tabs, toggles and charts are read out), and keeps text readable in both light and dark themes. |

---

## Updating the app
1. Get the latest code: `git pull` (or download the ZIP again).
2. If `firestore.rules` changed, paste it into **Firebase › Firestore › Rules** and **Publish**.
3. Build a new APK the same way ([Step 7](#step-7-build-the-apk)) and install it over the old one.
   Your data stays. A release APK must be signed with **the same key** as before.

**Let everyone's app tell them about updates:** on GitHub open **Releases › Draft a new release**,
create a tag that matches `versionName` in `app/build.gradle.kts` (for example `v0.3.0`), attach the
APK and publish. The app checks once a day and shows a banner on Home. Forks: set `REPO` in
`app/src/main/java/app/project/expenseapp/util/UpdateCheck.kt` to your own `owner/repository`.

### Changing the package name
To make your own variant, change `applicationId` in `app/build.gradle.kts`, register that package name in
Firebase ([Step 3](#step-3-create-your-firebase-project)) and download a new `google-services.json`.
Also change `package_name` in `hosting/public/.well-known/assetlinks.json` and `PACKAGE` in
`hosting/public/join.html`.

---

## Troubleshooting

| Problem | Fix |
|---|---|
| `File google-services.json is missing` | Put the file from [Step 3](#step-3-create-your-firebase-project) in `app/`, then **File › Sync Project with Gradle Files**. |
| `jlink ... does not exist` | **File › Settings › Build Tools › Gradle › Gradle JDK › jbr-21**. |
| "Continue with Google" fails or does nothing | Turn on Google in Firebase, add the SHA-1 of the key the APK was built with (debug or release), then download `google-services.json` again and rebuild: [Step 4](#step-4-turn-on-sign-in). |
| Google sign-in says no account | Add a Google account to the phone (**Settings › Accounts**). On an emulator, use a system image with Google Play. |
| Family code says "Making your code…" or "permission" errors | Publish the latest `firestore.rules`: [Step 5](#step-5-create-the-database-and-publish-the-security-rules). |
| Home shows "entries didn't reach your family" | Same cause: publish the rules, then tap **Retry**. |
| SMS payments don't appear | Allow restricted settings and **Read bank SMS** ([Step 9](#step-9-first-use-on-the-phone)); set battery to unrestricted. |
| "App not installed" when updating | The new APK was signed with a different key. Use the same keystore, or uninstall the old app first (back up first: **Settings › Back up to a file**). |
| Invite link opens a web page instead of the app | Normal until you add your SHA-256 to `assetlinks.json` ([Step 10](#step-10-invite-links-optional)). The page's **Open in the app** button still works. |

---

## Project layout

```
Expense_app/
├── app/                          the Android app
│   ├── build.gradle.kts          version, package name, dependencies
│   ├── google-services.json      your Firebase file (you add it; never committed)
│   └── src/
│       ├── main/java/app/project/expenseapp/
│       │   ├── data/             database, totals, search, backups
│       │   ├── family/           family groups, sync, invite links
│       │   ├── sms/              reading bank SMS
│       │   ├── notify/           notifications and reminders
│       │   ├── quickadd/         widget and quick-settings tile
│       │   └── ui/               all screens, animations, theme
│       ├── test/                 unit tests (right-click › Run Tests)
│       └── androidTest/          on-device tests
├── firestore.rules               security rules to paste into Firebase
├── firebase.json, hosting/       optional invite-link web page
├── docs/                         architecture notes, screenshots, icon source
├── tools/make_icons.py           rebuilds every app icon from docs/icon-source.png
├── .github/                      CI workflow, Dependabot, issue and pull request templates
├── LICENSE, NOTICE               Apache 2.0 licence and credits
├── CHANGELOG.md, CONTRIBUTING.md, CODE_OF_CONDUCT.md, SECURITY.md
└── README.md
```

To run the unit tests: right-click `app/src/test` › **Run Tests**, or run `gradlew testDebugUnitTest`.

---

## Roadmap and known issues

**Planned**
- Split the large entry screen into smaller pieces (faster to compile and easier to change).
- One shared toggle component instead of three similar ones.
- Layouts checked on more screen sizes, including foldables and 2x font size.
- Receipt photos in backup files (they stay on the phone for now).
- More banks' SMS formats (send examples with the personal details removed).

**Known issues**
- Not on the Play Store (see below), so updates are installed by hand from GitHub Releases.
- Receipt photos aren't shared with the family or included in backups.
- Very large font sizes can cut off some one-line labels with "…".

Ideas and bug reports are welcome in [Issues](https://github.com/Diyan4444/Expense_app/issues).

## Privacy
**Stays on your phone, never uploaded:** your bank SMS and everything read from them (account digits,
reference numbers), your personal ("Only me") entries, and receipt photos.

**Stored in the app's Firebase project (Google's servers):**
- Your Google account's email and name, used to sign you in. Only you can read your profile.
- If you join a family: the entries you share with it, its budgets and bills, and the members list.
  Only approved members of that family can read them. This is enforced by the database's security
  rules on Google's servers, not just by the app.

**Who else can see it:** whoever runs the Firebase project. For the APK on the Releases page that is the
author, who can see sign-in emails and shared family entries in the Firebase console. They're used only
to run the app, never sold or shared, and there are no ads or tracking.

**Deleting your data:** **Settings › Delete account** removes your sign-in, your profile and everything
the app keeps on your phone, and takes you out of your family. Entries you already shared stay with that
family; its owner can delete them. If you own the family and are its only member, the whole family is
deleted too.

## Why it isn't on the Play Store
Google Play only lets an app read SMS if it is the phone's default SMS app, so this app is shared as an
APK that each family builds for themselves.

## License

```
Copyright 2026 Diyan Shah

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this project except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

The full text is in [`LICENSE`](LICENSE). Credits for the libraries the app uses are in [`NOTICE`](NOTICE).

**In short, you may** use, copy, change and share this app (also commercially), and build and give out
APKs, as long as you:
1. Include a copy of the [`LICENSE`](LICENSE) with what you share.
2. Keep the copyright and licence notices in the source files, and pass on the [`NOTICE`](NOTICE) file
   (the app shows it under **Settings › About & licences**).
3. Clearly mark files you changed, if you share a modified version.
4. Give your version its own name and icon. The name "Family Expenses" and the app icon identify the
   original project by Diyan Shah; don't use them, or the author's name, to suggest your version is the
   original or endorsed by the author (the licence does not grant trademark rights).

The software comes with **no warranty**: the authors are not liable for wrong totals, missed SMS, lost
data or any other damage from using it. Always keep your own backups (**Settings › Back up to a file**).
This summary is for convenience only; the [`LICENSE`](LICENSE) text is what applies.

### Contributing
Pull requests are welcome; see [`CONTRIBUTING.md`](CONTRIBUTING.md) for setup, style and the review
process, and [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md). Under section 5 of the licence, anything you
submit to this project is licensed under the Apache License 2.0 as well, unless you clearly say
otherwise. Please add the same licence header to any new source file. To report a security problem,
follow [`SECURITY.md`](SECURITY.md) instead of opening a public issue.

### Privacy note for people who build and share their own copy
Whoever creates the Firebase project controls the database and accounts for everyone using that copy.
Only share your APK with people you trust, and tell them their entries (except "Only me" ones) are
stored in your Firebase project. Firebase use is subject to the
[Firebase terms](https://firebase.google.com/terms).
