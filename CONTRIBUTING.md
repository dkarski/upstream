# Contributing

Bug reports and wording corrections are welcome. Include the app version, device/Android version, steps to reproduce,
and what you expected. Use synthetic data in examples and screenshots; please do not attach personal data or device
backups. For private security reports, see [SECURITY](SECURITY.md).

UI changes should follow MMD and the existing monochrome components (see [CLAUDE.md](CLAUDE.md)). Run
`scripts/i18n_check.py` after string edits, keep every language complete and preserve format arguments. Document the reason for each new
dependency in [Technical decisions](docs/DECISIONS.md).

Use a small work branch and describe the behavior changed and the checks performed. Commit messages are one or two
sentences in the passive voice; the pull request title follows the rules in [Pull requests](#pull-requests). See
[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) for participation guidelines.

## Build and check

On macOS, install Android Studio and the Android SDK (platform 35, build-tools 35 and platform-tools).
`scripts/env.sh` uses the bundled JBR; `KOMPAKT_JAVA_HOME` and `ANDROID_HOME` can override the defaults.
The build targets Java 17 and Android API 31 or later.

```sh
source scripts/env.sh
python3 scripts/i18n_check.py --quiet
python3 scripts/launcher_icon.py check   # themed icon: the monochrome layer must be the mark alone
./gradlew :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

For device tests use the separate `.test` app, so the data of the `.debug` build stays untouched:

```sh
./gradlew :app:assembleDebug -PtestInstall
adb -s "$ANDROID_SERIAL" install -r "$(python3 -c 'import json,pathlib; p=pathlib.Path("app/build/outputs/apk/debug/output-metadata.json"); print(p.parent / json.loads(p.read_text())["elements"][0]["outputFile"])')"
python3 scripts/uitest.py smoke        # Home > Settings > Language/About and back, with screenshots
python3 scripts/ux_smoke.py            # Upstream: short game flows (or one: ux_smoke.py catalog); fixtures from scripts/fixtures
scripts/test.sh dev                    # unit + integration + static + build, no device; other profiles: scripts/test.sh
```

To check R8 on the device with the developer debug certificate:

```sh
./gradlew :app:assembleMinifiedTest
# app/build/outputs/apk/minifiedTest/upstream-<version>-minifiedTest.apk: minified, non-debuggable, .test only
```

It is not a production build and must not be distributed as one. The unsigned `assembleRelease` compile check needs no
key. Release APKs are signed only by the Release workflow; see [releasing](docs/RELEASING.md).

## Pull requests

Pull requests are squash-merged. The title becomes the commit on `main` and, for `feat`, `fix` and `perf`, a line in
the changelog. Titles follow [Conventional Commits](https://www.conventionalcommits.org/), checked by CI; release pull
requests of the bot are exempt.

| Type | Use for | Version |
|---|---|---|
| `feat` | a new or improved feature | minor |
| `fix` | a bug in a published version | patch |
| `perf` | a speed or memory improvement | patch |
| `docs`, `ci`, `build`, `chore`, `refactor`, `test` | everything else | none, not in the changelog |

`feat!:` marks a breaking change and makes a major release.

Write the subject for users, as one sentence in the passive voice that starts with a capital letter and has no final
period: `feat: Puzzle selection was added`, not `feat: add PuzzleStore`. Judge it against the latest published release:
clearer texts are `feat`, not `fix`, and a change to something new in the same unreleased version gets no line of its
own.

If a pull request has several user-visible changes, list them at the end of its description. Each line becomes a
changelog entry:

```text
BEGIN_COMMIT_OVERRIDE
feat: Puzzle selection was added
fix: The selected puzzle was restored after a language change
END_COMMIT_OVERRIDE
```

## Project documentation

- [Technical decisions](docs/DECISIONS.md)
- [Translations](docs/TRANSLATIONS.md)
- [Releasing and signing keys](docs/RELEASING.md)
- [Translations of legal texts](docs/i18n/LEGAL_TEXTS.md)
- [Runtime dependency notices](docs/licenses/README.md)

Device commands require the intended `ANDROID_SERIAL`. Read [device readiness](docs/DEVICE.md) before installation or UI checks; build first and install on that serial only.
