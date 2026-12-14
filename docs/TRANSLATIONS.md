# Translations

Upstream ships with 63 interface languages. The app follows the phone language by default.
Choose **Settings > Language** to override it or select **System default** to follow the phone again.
All translations are included in the APK.

## Interface

English is the source and fallback. The [English strings](../app/src/main/res/values/strings.xml)
and [Polish strings](../app/src/main/res/values-pl/strings.xml) are maintained directly.
For other languages, follow the [localization workflow](i18n/LOCALIZATION.md).
Keep format arguments intact and check long labels and right-to-left layouts on the small screen.

## The Real River

The illustrated text has its own Android resources in English, Polish, Czech, Dutch, French, German,
Italian, Portuguese and Spanish. Other interface languages use the English text.
Keep these resources separate from the interface translation catalog.

See [Privacy and legal text translations](i18n/LEGAL_TEXTS.md) for the in-app legal notes.
