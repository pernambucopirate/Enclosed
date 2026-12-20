# Contributing to Enclosed

Thanks for helping! Bug reports, translations and pull requests are welcome.

## Reporting bugs

Open an [issue](https://github.com/pernambucopirate/Enclosed/issues) with:
- your phone model and Android version;
- what you did, what you expected and what happened;
- if Enclosed shows an error in *Protection → Enclosed's last error*, tap **Copy details** and paste them.

## Translations

Interface texts live in `app/src/main/res/values*/strings.xml`:

| Folder | Language |
|---|---|
| `values` | English (base) |
| `values-pt` | Português |
| `values-es` | Español |
| `values-zh-rCN` | 中文（简体） |
| `values-hi` | हिन्दी |
| `values-fr` | Français |
| `values-ar` | العربية |
| `values-bn` | বাংলা |
| `values-ru` | Русский |
| `values-ur` | اردو |

Rules:
- Keep placeholders exactly as they are (`%1$s`, `%2$d`…); you may change their order in the sentence.
- Escape apostrophes and quotes (`\'`, `\"`).
- Keep "Enclosed" untranslated.

To add a new language: create `values-XX/strings.xml` with every string, add the locale to
`res/xml/locales_config.xml` and to `LocaleHelper.LANGUAGES`.

## Code

- Kotlin + Jetpack Compose, minSdk 24, targetSdk 35.
- Never hard-code user-visible text: use `stringResource(R.string.…)` in Compose, `L.s(ctx, R.string.…)` elsewhere,
  and `Loc` for times, durations and days.
- Pure logic goes in `core/` (no Android imports) so it can be tested on the JVM.
- New source files start with `// SPDX-License-Identifier: GPL-3.0-or-later`.
- Guard APIs newer than Android 7.0 with `Build.VERSION.SDK_INT` checks.

By contributing, you agree that your contributions are licensed under the GPL-3.0-or-later.
