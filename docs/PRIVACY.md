# Privacy

SMS Guard is built to work entirely on the device.

## What the app never does

* It has no `INTERNET` permission, so it cannot send anything off the device.
* It contains no analytics, advertising, crash-reporting or telemetry SDK, and no cloud sync or
  external AI service.
* It never deletes, edits, moves or replies to an SMS and never opens links.
* It doesn't request SMS, contacts or accessibility permissions. Its only special access is
  notification access, which you grant and can revoke at any time.
* It ignores notifications from apps that are not in its list of messaging apps.
* Debug logs never contain message text, senders or matched text.

## What is stored

Everything is in the app's private storage:

* A record for each analysed message: sender, time, classification, score, matched rule ids,
  dismissal status and your feedback.
* The message body, so you can review why a message was flagged. You can turn this off in Settings.
  The text of one-time passwords, banking, payment, security and emergency messages is **not**
  stored unless you turn on a separate option, and matched text is not kept for messages whose
  body is not stored.
* Sender statistics, allowed and blocked senders, custom rules and daily totals.

Records are deleted automatically according to the retention period (7, 30, 90 or 365 days, or kept until
you delete them; 90 days by default). You can clear the history or reset everything from Settings.

## Backups and exports

`allowBackup` is off, and the data-extraction rules exclude the database and settings from cloud
backup and device-to-device transfer.

Reports (CSV or JSON) contain statistics and rule information. Message text is included only if you
turn on that option when you export, and the file is saved where you choose with the system file
picker. CSV values are escaped against spreadsheet formula injection.
