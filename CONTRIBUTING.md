# Contributing to Family Expenses

Thanks for helping. Bug reports, SMS formats from banks that aren't recognised yet, translations,
design ideas and code are all welcome.

## Before you start
- Search [existing issues](https://github.com/Diyan4444/Expense_app/issues) first.
- For anything bigger than a small fix, open an issue to talk about it before writing code, so your
  time isn't wasted.
- Security problems: don't open a public issue. Follow [SECURITY.md](SECURITY.md).
- Be kind: this project follows the [Code of Conduct](CODE_OF_CONDUCT.md).

## Set up the project
1. Install **Android Studio** (latest stable) and **JDK 17 or newer** (Android Studio includes one).
2. Fork the repository and clone your fork.
3. Create your own Firebase project and add its `google-services.json` to `app/`
   (README, [Step 3](README.md#step-3-create-your-firebase-project)). Only want to build and run the
   unit tests? Copy `app/google-services.example.json` to `app/google-services.json` instead;
   sign-in and sync won't work, but everything compiles.
4. Open the project in Android Studio and let Gradle sync.
5. Run the unit tests: `./gradlew testDebugUnitTest` (or right-click `app/src/test` › **Run Tests**).

Never commit `google-services.json`, keystores (`*.jks`, `*.keystore`), `local.properties` or any
password or token. `.gitignore` already excludes them.

## Making a change
- Branch from `main`: `git checkout -b fix/short-description`.
- Keep each commit to one change, with a message that says what it does, for example
  `Settle up: round shares to the nearest paisa`.
- Follow the existing style: Kotlin official code style, 4-space indents, Compose for all UI,
  user-facing text in plain English. `.editorconfig` sets the basics for most editors.
- Add the Apache 2.0 licence header (copy it from any `.kt` file) to new source files.
- Add or update unit tests in `app/src/test` for logic you change (totals, parsing, matching,
  settle up and so on). Database changes need a Room migration and a check in
  `app/src/androidTest/.../MigrationTest.kt`.
- Run `./gradlew testDebugUnitTest assembleDebug` before you push.
- UI changes: check light and dark themes, a small phone (360dp) and a large font size.

## Pull requests
1. Push your branch and open a pull request against `main`. The template asks what changed, how you
   tested it and for screenshots of UI changes.
2. GitHub Actions builds the app and runs the tests; a green check is needed before merging.
3. A maintainer reviews it. Small follow-up changes may be requested.
4. Once approved it is merged and listed in [CHANGELOG.md](CHANGELOG.md) for the next release.

By submitting a contribution you agree that it is licensed under the
[Apache License 2.0](LICENSE), like the rest of the project (section 5 of the licence).

## Adding a bank's SMS format
Open an issue with an example SMS **with personal details replaced** (account digits, names,
balances, reference numbers). Say which bank it is from and whether it was a debit or a credit.
The parser lives in `app/src/main/java/app/project/expenseapp/sms/SmsParser.kt` and its tests in
`app/src/test`.
