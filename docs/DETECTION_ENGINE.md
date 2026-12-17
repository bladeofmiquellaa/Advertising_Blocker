# Detection engine

The engine (`detection` module, `SpamDetectionEngine`) is a deterministic, explainable rule engine.
The score from 0 to 100 is a heuristic, not a probability. No message, sender or domain from the
test samples is hardcoded.

## 1. Normalisation (`PersianNormalizer`)

Each message is turned into several representations:

* **original**: kept for display.
* **normalized**: Arabic ي/ك/ة/ۀ unified to Persian forms, Persian/Arabic digits converted to ASCII,
  diacritics, tatweel and invisible characters removed, ZWNJ unified, repeated letters collapsed,
  whitespace collapsed.
* **matching**: lower-cased, punctuation and emoji replaced with spaces, used by phrase rules.
* **compact**: no spaces or ZWNJ, so "تخفیف‌ویژه", "تخفیف ویژه" and "تخفیفویژه" all match.

Links (with or without a scheme) and emoji are extracted as separate features.

## 2. Protection layer (runs first)

`ProtectionEngine` recognises essential messages. A protected message is always **kept**, whatever
the score, sender lists or custom rules say.

| Category | Can be turned off |
| --- | --- |
| One-time password / verification code | No |
| Banking transaction | No |
| Payment confirmation | No |
| Security alert | No |
| Emergency | No |
| Delivery tracking, order status, medical appointment, government service, bill, personal message | Yes, in Settings |

Personal-message protection (for example a sender that is a normal mobile number) applies only when
the text has no strong promotional signals.

## 3. Rules and groups

There are 37 built-in rules (see `BuiltInRules.kt` for the patterns and exact weights). Each belongs
to a group, and each group's total is capped so that many weak signals of one kind can't add up to
a false positive:

| Group | Cap | Examples |
| --- | --- | --- |
| Opt-out | 80 | "لغو11", "ارسال عدد ۱۱", "لغو عضویت" |
| Discount | 50 | "۹۹٪ تخفیف", "تخفیف شگفت‌انگیز", "کد تخفیف" |
| Commercial offer | 50 | "فروش ویژه", "ارسال رایگان", "حراج", Yalda/Nowruz sales |
| Purchase invitation | 35 | "مشاهده و خرید", "همین حالا بخرید" |
| Financial incentive | 45 | "قرعه‌کشی", "جایزه", "کش‌بک", "اعتبار خرید" |
| Promotional deadline | 30 | "فقط امروز", "تا امشب", "فرصت محدود" |
| URL | 25 | shortened links, any web link |
| Formatting | 10 | three or more emoji (not counted as evidence) |
| Personalised recommendation | 40 | "کالایی که دیدی", personalised offers |
| Sender reputation | 20 | from history (not counted as evidence) |
| Custom | 100 | user rules |

Overlapping matches are suppressed (for example "تخفیف" inside "کد تخفیف" counts once).
Nine combination bonuses (discount + link, percent + deadline, offer + opt-out, ...) add up to 60
points in total, and only when the parts come from distinct evidence.

Built-in rules can be disabled or re-weighted, and custom rules (keyword, phrase, regex, sender,
domain) can be added from the Rules screen. Regular expressions are validated and run with a
character-read budget to prevent catastrophic backtracking.

## 4. Sender reputation

Sender statistics are kept per normalised sender identity. Reputation is ignored until a sender has
at least 5 messages (feedback counts immediately). Its contribution is limited to ±20, to ±10 for
senders that send both kinds of messages, and to ±5 for senders the user has corrected. A positive
reputation is ignored when the content score is below 15, so a known advertiser can't get an OTP or
a plain text dismissed on reputation alone.

## 5. Decision

In order, first match wins:

1. Content missing or redacted (for example lock-screen "hidden" placeholders): **unknown**, kept.
2. Protected category: **protected**, kept.
3. Allowed sender: **safe**, kept.
4. Blocked sender: **promotional**.
5. Score ≥ threshold **and** minimum evidence: **promotional**. Minimum evidence means an opt-out
   instruction, a positive custom rule, or matches in at least two content groups.
6. Score ≥ threshold without enough evidence, or score ≥ max(30, threshold − 30): **suspicious**,
   kept.
7. Otherwise: **safe**.

Only *promotional* results lead to a dismissed notification, and only in Active mode.

| Sensitivity | Threshold |
| --- | --- |
| Conservative | 90 |
| Balanced (default) | 70 |
| Strict | 50 |
| Very strict | 35 |

## 6. Tests

`DetectionEngineTest` checks that the seven real promotional samples are promotional at Balanced
and that the ten legitimate samples (OTP, banking, delivery, appointment, bills, personal messages)
are never dismissed at any sensitivity. It also covers normalisation variants, protection that can't
be disabled, reputation bounds, custom rules and combination caps.
