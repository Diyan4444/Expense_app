# Changelog

All notable changes to Family Expenses. Versions follow [Semantic Versioning](https://semver.org/);
`versionName` and `versionCode` live in `app/build.gradle.kts`. Download builds from
[GitHub Releases](https://github.com/Diyan4444/Expense_app/releases).

## [0.3.0] - 2026-12-22

### Added
- **Settle up**: a family's shared spending split equally, what each person paid, and the fewest
  payments that even it out, with a summary to share.
- **Spending calendar** on Insights: each day tinted by how much was spent; tap a day for its total.
- **Receipt photos** on entries (take or choose one). Kept in the app's private storage on the phone.
- **Weekly summary** notification on Sunday evenings, with a switch in Settings.
- **App tour** on first launch (auto-logging, money in, tags and search, families), replayable from Settings.
- Swipe an entry left to delete it, with Undo.
- After you categorise a payment, the app offers to file other waiting payments to the same shop
  the same way.
- Undo for deleted budgets and bills.
- Home shortcut chips for Owed, Report, Settle up, Budgets and Bills.
- New app icon (wallet with three people), including a themed (monochrome) icon.

### Changed
- The app follows the phone's font size up to 2x and never shrinks below 92%, so tap areas stay large.
- Light theme text now meets WCAG contrast (deeper money colours, burnt-orange primary).
- TalkBack reads tabs and toggles with their selected state, the amount field, hidden amounts and
  descriptions of the charts.
- Home shows at most two notices, by urgency, and they can be dismissed.
- The entry screen keeps Save pinned at the bottom, opens the keyboard on the amount for new entries,
  and asks before throwing away unsaved changes.
- Screens fade between sign-in, the tour and the app; Home shows a placeholder while loading.
- Tablets and landscape use a centred column.
- Sign-in is Google only; the old email and password code was removed.

### Fixed
- An unexpected database or network error no longer crashes the app; it shows a message.
- Backup, restore and spreadsheet export show progress and can't be started twice.
- Receipt photos are deleted when their entries are removed for good.
- `default_web_client_id` is kept in release builds, so Google sign-in works after shrinking.

## [0.2.0] - 2026-12-17

### Added
- Permanent family code, WhatsApp invite links and joining without approval.
- Three kinds of money in (money back, earnings, not counted) and "Paid for someone" with
  Owed to you.
- Hashtag tags, search with `#tag`, amounts (`>500`) and month names.
- Interactive charts, screen transitions and shared-element animations.
- PDF export of the monthly report.
- Hide amounts, sync-failure retry and an update check against GitHub Releases.

### Changed
- Layout scales with screen width so phones of different sizes look the same.

## [0.1.0] - 2026-12-05

### Added
- First version: automatic logging of UPI, card and bank payments from bank SMS, cash entries,
  categories, budgets, bills and recurring income, reminders, a monthly report, a home-screen widget
  and quick-settings tile for quick add, Google sign-in, family sharing through Firestore, backups and
  CSV export, app lock.

[0.3.0]: https://github.com/Diyan4444/Expense_app/releases/tag/v0.3.0
[0.2.0]: https://github.com/Diyan4444/Expense_app/commit/bdcb3ec
[0.1.0]: https://github.com/Diyan4444/Expense_app/commit/26c5616
