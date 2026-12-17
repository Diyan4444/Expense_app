<p align="center">
  <img src="docs/app-icon.png" alt="Family Expenses app icon" width="128" height="128">
</p>

<h1 align="center">Family Expenses</h1>

<p align="center">
  An open-source Android app for tracking a family's spending.<br>
  UPI, card and bank payments log themselves from bank SMS, and cash takes a few seconds to add.
</p>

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
| **Edit or delete** | Tap any entry. Only the person who added it can change or delete it. Deleted entries stay in **Settings › Recently deleted** for 30 days. |
| **Search** | Tap the magnifier on Home (or **See all**). Search by word (`swiggy`, `petrol`, a person), by tag (`#goatrip`), by amount (`>500`, `<200`) or by month (`march`), and combine them. Filter money in or out, or pick a day. The total of what you found is shown on top. 20 entries per page. |
| **Hide amounts** | Tap the eye on Home to hide the money figures while showing the app to someone. |

### Planning
| Feature | How to use it |
|---|---|
| **Budgets** | **Settings › Budgets**: a monthly total plus limits per category. Progress shows on Home and in the monthly report. |
| **Bills, EMIs, insurance, recurring income** | **Pending › Bills & income** › add one and choose how often it repeats. Tap **Mark paid** (or **Mark received** for income). If the bank SMS already came in, it is linked instead of logged twice. |
| **Subscriptions** | When adding a bill, switch on **Subscription** (Netflix, Spotify, apps). Every 2 weeks one reminder lists what's still running, so you can cancel what you don't use. |
| **Reminders** | At 3 pm and 9 pm: add today's cash spends and see bills due. Turn off in **Settings › Daily reminders**. |

### Reports
| Feature | How to use it |
|---|---|
| **Insights** | The **Insights** tab: spending by category, by family member and by payment method, the last 6 months, and income vs spending. The charts are interactive: tap a donut slice or a category to see its amount, drag along the 6-month line, tap a month's bars. |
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

---

## Install, build and run

You build your own copy of the app. The first time takes about 30 to 45 minutes.

### What you need
- A Windows, Mac or Linux computer
- [Android Studio](https://developer.android.com/studio) (latest stable version)
- A Google account (for Firebase; free)
- An Android phone (8.1 or newer), plus a USB cable or any way to copy a file to the phone

### Step 1: Get the code
1. On GitHub, click **Fork** to make your own copy (optional, but it lets you keep your changes).
2. Clone it:
   ```bash
   git clone https://github.com/<your-username>/Expense_app.git
   ```
   Or use **Code › Download ZIP** and unzip it.
3. Open Android Studio › **Open** › select the `Expense_app` folder. Wait for the first Gradle sync to
   finish; it downloads several hundred MB the first time.

> **If the sync fails with `jlink ... does not exist`:** go to **File › Settings › Build, Execution,
> Deployment › Build Tools › Gradle**, set **Gradle JDK** to **jbr-21** (Android Studio's built-in Java),
> click OK and sync again.

### Step 2: Create your Firebase project
1. Open the [Firebase console](https://console.firebase.google.com/) › **Create a project**. Any name
   works; Google Analytics isn't needed.
2. Click the **Android** icon to add an app:
   - **Package name:** `app.project.expenseapp` (or your own; see *Changing the package name* below)
   - **Debug signing certificate SHA-1** (needed for Google sign-in): in Android Studio open the
     **Terminal** tab at the bottom and run
     ```bash
     ./gradlew signingReport        # Mac / Linux
     gradlew signingReport          # Windows
     ```
     and copy the `SHA1` value under `Variant: debug`.
3. Click **Download google-services.json** and put the file in the **`app/`** folder of the project,
   next to `app/build.gradle.kts`. This file is in `.gitignore`, so it is never uploaded to GitHub.
4. Skip the remaining "Add Firebase SDK" steps; the project is already set up.

### Step 3: Turn on sign-in
1. Firebase console › **Build › Authentication › Get started**.
2. **Sign-in method** › **Email/Password** › Enable › Save.
3. Optional, for "Continue with Google": **Google** › Enable › pick a support email › Save. Then download
   `google-services.json` again (Project settings › Your apps) and replace the one in `app/`.
   Without Google enabled, the app simply hides the Google button.

### Step 4: Create the database and its security rules
1. Firebase console › **Build › Firestore Database › Create database**.
2. If asked for an edition, choose **Standard**. Pick a location near you (for India: `asia-south1`,
   Mumbai). It can't be changed later.
3. Start in **production mode**.
4. Open the **Rules** tab, delete everything there, paste the full contents of
   [`firestore.rules`](firestore.rules) from this repository and click **Publish**.
   Without these rules the family features won't work, and test-mode rules would let anyone read your data.

### Step 4b: Turn on invite links (optional, free)
Invite links like `https://your-project-id.web.app/join/K7P2QX` need a tiny web page on Firebase
Hosting (free plan). Without it, people can still join by typing the code.
1. Install Node.js, then the Firebase tools: `npm install -g firebase-tools`.
2. In the project folder run `firebase login`, then
   `firebase deploy --only hosting --project your-project-id`
   (your project id is in `app/google-services.json` as `project_id`).
3. In `hosting/public/join.html`, set `APK_URL` to the page where you publish your APK
   (your GitHub repository's Releases page).
4. To make links open the app directly (instead of the web page with an **Open in the app** button),
   put your signing key's SHA-256 fingerprint in `hosting/public/.well-known/assetlinks.json` and deploy
   again. Get it in Android Studio: **Gradle › app › Tasks › android › signingReport** (or
   `./gradlew signingReport`); use the fingerprint of the key you build the APK with (debug or release).

### Step 5: Try it on your phone
1. On the phone, open **Settings › About phone** and tap **Build number** 7 times to unlock Developer
   options. Then turn on **USB debugging** in Developer options.
   On Xiaomi/Redmi/POCO: tap **OS version** (MIUI/HyperOS) 7 times instead, and also turn on
   **Install via USB**.
2. Connect the phone, accept the prompt on it, pick the phone in the device list at the top of
   Android Studio and press **Run ▶**.

### Step 6: Build an APK to share
**Debug APK** (quickest, fine for your own family)
1. **Build › Generate App Bundles or APKs › Generate APKs**
   (older Android Studio: **Build › Build Bundle(s) / APK(s) › Build APK(s)**).
2. Click **locate** in the popup when it finishes. The file is
   `app/build/outputs/apk/debug/app-debug.apk`.

**Signed release APK** (smaller and faster; recommended)
1. **Build › Generate Signed App Bundle or APK** › **APK** › Next.
2. **Create new...** key store. Save the `.jks` file somewhere safe **outside** the project folder and
   keep the passwords. Every future update must be signed with the same key, or phones will refuse it.
3. Choose **release** › Create. The file is `app/release/app-release.apk`.
4. For Google sign-in on release builds, add the release SHA-1 in Firebase
   (**Project settings › Your apps › Add fingerprint**). Get it with:
   ```bash
   keytool -list -v -keystore path/to/your-key.jks
   ```

### Step 7: Install the APK on each phone
1. Send the APK to the phone (WhatsApp to yourself, Google Drive, USB, Bluetooth...).
2. Tap it. Android asks you to allow installs from that app (Files, Chrome, WhatsApp...). Allow it, then
   tap **Install**.
3. Open **Family Expenses**, create an account and allow notifications.
4. **Allow SMS (Android 13 and newer):** Android blocks SMS access for apps installed outside the Play
   Store. Go to **Settings › Apps › Family Expenses › ⋮ (top right) › Allow restricted settings**, then
   turn on **Read bank SMS** in the app's Settings. The app shows these steps too.
5. **Xiaomi, Redmi, POCO, Vivo, Oppo, Realme:** these phones stop background apps aggressively. For
   SMS logging and reminders to work on time, open **Settings › Apps › Family Expenses** and set
   **Autostart: on** and **Battery saver: No restrictions**.

### Updating
Get the latest code (`git pull`), build a new APK the same way and install it over the old one. Your
data stays. A release APK must be signed with the same key as before. If `firestore.rules` changed, paste
it into the Firebase console and **Publish** again.

To let everyone's app tell them about an update, publish the APK as a GitHub Release whose tag is the
new `versionName` (for example `v0.2.0`). Forks: set `REPO` in
`app/src/main/java/app/project/expenseapp/util/UpdateCheck.kt` to your own repository.

### Changing the package name (optional)
To make your own variant, change `applicationId` in `app/build.gradle.kts`, register that package name in
Firebase (Step 2) and download a new `google-services.json`. Also change `package_name` in
`hosting/public/.well-known/assetlinks.json` and `PACKAGE` in `hosting/public/join.html`.

---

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
4. Don't use the name "Family Expenses", the author's name or the app icon to suggest your version is
   the original or endorsed by the author (the licence does not grant trademark rights).

The software comes with **no warranty**: the authors are not liable for wrong totals, missed SMS, lost
data or any other damage from using it. Always keep your own backups (**Settings › Back up to a file**).
This summary is for convenience only; the [`LICENSE`](LICENSE) text is what applies.

### Contributing
Pull requests are welcome. Under section 5 of the licence, anything you submit to this project is
licensed under the Apache License 2.0 as well, unless you clearly say otherwise. Please add the same
licence header to any new source file.

### Privacy note for people who build and share their own copy
Whoever creates the Firebase project controls the database and accounts for everyone using that copy.
Only share your APK with people you trust, and tell them their entries (except "Only me" ones) are
stored in your Firebase project. Firebase use is subject to the
[Firebase terms](https://firebase.google.com/terms).
