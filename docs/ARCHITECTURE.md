# Architecture

Family Expenses is a single-module Android app (`app/`) written in Kotlin with Jetpack Compose.
Everything is stored on the phone first (Room); family entries are mirrored to the family's own
Cloud Firestore project. There is no server code: Firestore security rules are the only backend logic.

## Layers

```mermaid
flowchart TD
    subgraph Phone
        SMS[Bank SMS] --> SmsReceiver[sms/SmsReceiver + SmsParser]
        Widget[Quick add widget / tile] --> QuickAdd[quickadd/]
        SmsReceiver --> Repo
        QuickAdd --> Repo
        UI[ui/ Compose screens] <--> VM[ui/MainViewModel]
        VM --> Repo[data/TransactionRepository]
        VM --> FamilyRepo[family/FamilyRepository]
        Repo <--> Room[(Room database<br/>expenses.db)]
        Repo --> Sync[family/FamilySync]
        Alarms[notify/ReminderReceiver] --> Repo
        Alarms --> Notif[notify/Notifications]
    end
    Sync <--> FS[(Cloud Firestore<br/>family's own project)]
    FamilyRepo <--> FS
    Auth[auth/AuthRepository<br/>Google sign-in] --> FirebaseAuth[(Firebase Auth)]
    VM --> Auth
```

| Package | What it does |
|---|---|
| `ui/` | Every screen (Compose), the `MainViewModel`, navigation (`AppRoot`), motion, theme and accessibility helpers |
| `data/` | Room entities and DAOs, `TransactionRepository`, money maths (`Totals`, `Spread`, `BudgetMath`, `Settle`, `WeeklySummary`), search, backups, PDF report, receipt photo storage |
| `family/` | Family groups, roles and permissions, invite links, Firestore sync |
| `sms/` | Receives bank SMS and parses amount, method, merchant and reference |
| `notify/` | Notification channels, daily reminders, monthly report and weekly summary, boot rescheduling |
| `quickadd/` | Home-screen widget, quick-settings tile and the quick-add pop-up |
| `security/` | Biometric / PIN app lock |
| `auth/` | Google sign-in through Credential Manager and Firebase Auth |

## How a payment flows

```mermaid
sequenceDiagram
    participant Bank as Bank SMS
    participant R as SmsReceiver
    participant P as SmsParser
    participant Repo as TransactionRepository
    participant DB as Room
    participant N as Notifications
    participant S as FamilySync
    Bank->>R: SMS_RECEIVED
    R->>P: parse(text)
    P-->>R: amount, debit/credit, method, merchant, reference
    R->>Repo: logFromSms(parsed)
    Repo->>DB: skip duplicates (dedupe key / UPI reference), match a due bill, insert
    Repo->>N: "₹230 to Swiggy, tap to choose a category"
    Repo->>S: push if shared with the family
    S->>S: Firestore write (retried, failures shown on Home)
```

The SMS text itself is never stored; only the parsed fields are.

## On-phone database (Room, version 6)

**`transactions`**: one row per expense or money in.

| Column | Type | Notes |
|---|---|---|
| `id` | Long | primary key (local) |
| `uuid` | String | stable id shared across phones and Firestore |
| `userId`, `createdBy`, `updatedBy`, `paidBy` | String | who owns, added, last changed and paid |
| `amountPaise` | Long | amounts are stored in paise, never as floating point |
| `type` | String | `DEBIT` or `CREDIT` |
| `method` | String | cash, UPI, card, bank |
| `timestamp` | Long | when it happened (millis) |
| `category`, `tags`, `note` | String | tags also come from `#hashtags` in the note |
| `counterparty`, `accountLast4`, `reference`, `dedupeKey` | String? | from SMS; the last three never leave the phone |
| `source`, `status` | String | SMS / manual; complete, needs details, ignored |
| `familyId`, `visibility` | String | `FAMILY` entries sync, `PRIVATE` ones never do |
| `updatedAt`, `deletedAt` | Long | newest change wins; soft delete for 30 days |
| `refundOf`, `commitmentUuid` | String? | links money back to an expense, a payment to a bill |
| `history` | String | JSON list of edits |
| `spread` | String | yearly payments counted as 1/12 per month |
| `owedBy`, `owedPaise` | String?, Long | "Paid for someone" |
| `receiptPath` | String? | file name of a receipt photo in private storage (v6, never synced) |

**`budgets`**: `id`, `userId`, `category` (empty = whole month), `limitPaise`.

**`commitments`** (bills, EMIs, subscriptions, expected income): `id`, `uuid`, `userId`, `title`,
`category`, `amountPaise`, `method`, `frequency`, `nextDue`, `remainingCount`, `lender`, `active`,
`lastPaidAt`, `type`, `updatedAt`, `subscription`.

Each schema change adds a `Migration` in `AppDatabase.kt` and a check in
`app/src/androidTest/.../MigrationTest.kt`.

## Firestore layout

```
users/{uid}                       which family a person belongs to
invites/{code}                    family code → family (active, autoApprove)
families/{fid}                    name, owner, inviteCode, memberCount, autoApprove
  members/{uid}                   displayName, role (OWNER/ADMIN/MEMBER/VIEWER), status, label
  transactions/{uuid}             shared entries (no SMS text, no account digits)
  budgets/{id}
  commitments/{uuid}
```

[`firestore.rules`](../firestore.rules) only let active members read their family, check roles on
every write (for example only the person who added an entry can change it, viewers can't add), cap
families at 15 members and keep invite codes consistent with their family.

## Sync rules
- Writes go to Room first, then to Firestore; the UI never waits for the network.
- Each entry has a `uuid` and `updatedAt`; when two phones edit the same entry, the newer one wins.
- Phone-only fields (receipt photo, SMS reference, account digits, dedupe key) are kept when a
  newer copy arrives from another phone.
- Writes that Firestore refuses are tracked and shown on Home with a Retry button.

## Tests
- `app/src/test`: JVM unit tests for SMS parsing, totals, money in/out, budgets, search and tags,
  settle up, weekly summary, invite links, colour contrast and screen scaling (65 tests).
- `app/src/androidTest`: Room migration test from version 1 to 6.
- GitHub Actions runs the unit tests and builds a debug APK on every push and pull request.
