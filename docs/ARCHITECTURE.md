# Architecture

SMS Guard uses Clean Architecture with MVVM in a multi-module Gradle (Kotlin DSL) build.
Convention plugins in `build-logic` configure every module the same way (compileSdk/targetSdk 36,
minSdk 26, Java 17 bytecode, Compose and Hilt for feature modules).

```
features/*  ──►  domain  ◄──  data  ──►  core/database, core/datastore
    │              ▲                         
    ▼              │                         
core/designsystem  detection (pure Kotlin)   notification ──► domain
core/localization                            app ──► everything (DI graph, navigation)
```

## Layers

* **detection** is a plain JVM module with no Android dependency. It contains the normaliser, the
  rule definitions, the protection engine, sender reputation and the scoring engine. It is fully
  unit tested and deterministic.
* **domain** holds models, repository interfaces and use cases such as
  `ProcessIncomingMessageUseCase`, `AnalyzeLabMessageUseCase`, `SubmitFeedbackUseCase`,
  `ManageSenderListsUseCase`, `ApplyRetentionPolicyUseCase` and `ExportReportUseCase`.
* **data** implements the repositories on top of Room (`core/database`) and DataStore
  (`core/datastore`), and provides the Hilt modules.
* **notification** contains `SmsNotificationListener`. It reads notifications from the selected
  packages only, extracts the newest messages (`SmsNotificationExtractor`), skips messages it has
  already seen (`NewMessageTracker` and a SHA-256 fingerprint with a unique database index) and
  calls the use case. A notification is cancelled only in Active mode and only when every new
  message in it is promotional.
* **features** are one module per screen. Each has a `@HiltViewModel` exposing a `StateFlow` and
  a stateless composable screen, so screens can be tested and previewed with plain state.
* **app** wires navigation (Navigation Compose, bottom bar with five destinations) and the theme.

## Data

Room database `smsguard.db` (version 1, schema exported to `core/database/schemas`). Tables hold
detection records, matched rules per record, sender statistics, allowed/blocked senders, custom
rules, built-in rule overrides and daily statistics. Migrations live in `DatabaseMigrations`; there
is no destructive fallback, so a missing migration fails loudly in development instead of wiping
user data.

Settings are a single DataStore preferences file, with a corruption handler that falls back to
defaults.

## Threading

The listener service posts notifications into a channel and processes them in order on an IO
dispatcher. The use case is guarded by a `Mutex`, so two callbacks for the same notification can't
create duplicate records. The detection engine is thread-safe, and compiled custom rules are cached.
