# Security policy

Family Expenses handles people's money records, so security reports are taken seriously.

## Supported versions

| Version | Supported |
|---|---|
| 0.3.x (latest) | Yes |
| Older | No: please update from [Releases](https://github.com/Diyan4444/Expense_app/releases) |

## Reporting a vulnerability
**Please don't open a public issue.** Report it privately instead:

1. Go to [Report a vulnerability](https://github.com/Diyan4444/Expense_app/security/advisories/new)
   (the **Security** tab › **Report a vulnerability**).
2. Describe the problem, the version, how to reproduce it and what an attacker could do.
3. Leave out real personal data; use made-up amounts, names and SMS.

You can expect a reply within 7 days. Once the problem is confirmed, a fix is prepared and released,
and you are credited in the release notes unless you'd rather not be.

## What counts
Examples: reading or changing another family's data, bypassing the Firestore rules or family roles,
leaking SMS text, bypassing the app lock, or exposing data through backups, logs or exported files.

Out of scope: problems that need a rooted or already compromised phone, and issues in a fork that
uses its own modified rules or Firebase settings.

## How the app protects data
- The SMS text is read on the phone and never saved or uploaded; only amount, date, method and
  merchant are kept.
- "Only me" entries never leave the phone. Family entries go to the family's own Firebase project,
  guarded by the rules in [`firestore.rules`](firestore.rules) (members only, by role).
- The database, preferences and receipt photos are excluded from Android cloud backup and
  phone-to-phone transfer.
- No keys or secrets are stored in the repository; each fork uses its own `google-services.json`.
- Optional biometric or PIN app lock.
