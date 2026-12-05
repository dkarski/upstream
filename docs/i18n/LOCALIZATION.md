# Localization

English and Polish strings are maintained in app/src/main/res/values/strings.xml and values-pl/strings.xml. Translations are in docs/i18n/translations; their source-text hashes identify entries that need an update. The glossary records names and recurring terms.

Use scripts/translate.py catalog, status --strict and brief TAG to identify changed texts. Import a JSON mapping with import TAG FILE.json, then run generate. Check the output with scripts/i18n_check.py --quiet and translate.py check --quality.

The Real River uses its own inspiration_strings.xml resources in nine languages; other languages use English. Android qualifiers, placeholders and XML escaping must be preserved. Never put credentials or API keys in translation files.
