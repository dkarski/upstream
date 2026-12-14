# Releasing

Releases are made by GitHub Actions only: [release-please](https://github.com/googleapis/release-please) proposes the
version and the changelog, CI builds and signs the APK and publishes the GitHub Release. The maintainer has one manual
step: merging the release pull request. This is the shared standard of the Kompakt apps; the initial setup is complete.

## Version and changelog

`version.txt` holds the version (X.Y.Z). `versionName` is read from it and `versionCode` is derived from it
(`1.2.3` becomes `1002003`). Do not edit it or `CHANGELOG.md` by hand: the release pull request updates both.

Pull requests are squash-merged and their titles follow Conventional Commits (checked by CI, see
[CONTRIBUTING.md](../CONTRIBUTING.md#pull-requests)). `feat` makes a minor release, `fix` and `perf` a patch release,
`feat!` a major release; the other types do not appear in the changelog.

## Release

1. After each merge to `main`, the Release workflow updates a pull request named `chore(release): vX.Y.Z` with the next
   version and the new `CHANGELOG.md` section.
2. Review the version and the changelog. The section becomes the release notes.
3. Pull requests opened by the bot do not trigger CI. Run *Actions > CI > Run workflow* on the release branch, wait for
   the `Build` check, then squash-merge the release pull request. This merge is the release decision.
4. The workflow tags the commit, creates a draft release and builds the APK without the key. A separate job signs it,
   verifies the signing certificate, package name, `versionName` and `versionCode`, attaches `upstream-X.Y.Z.apk` with its
   `.sha256` file and publishes the release.

The release title is the tag, `vX.Y.Z`. The release notes are the changelog section without commit links, followed by a
link to the full comparison. A release with a notable change can get a short name after a colon; use the same name in
InkApps:

```sh
gh release edit v1.1.0 --title "v1.1.0: Play in your language"
```

If signing or infrastructure fails, the release stays a draft. Correct the configuration, then run
*Actions > Release > Run workflow* on `main` with the tag, for example `v1.1.0`. It builds the same tagged commit,
verifies it and publishes the draft. A published release is never rebuilt. If the app code has to change, delete the
draft release and its tag, and release a new version.

## Publishing in InkApps

1. Download `upstream-X.Y.Z.apk` from the GitHub release and check it: `shasum -a 256 -c upstream-X.Y.Z.apk.sha256`.
2. In the InkApps Developer Portal, add a new version of the app and upload this APK. Do not rebuild it. The portal
   accepts `.apk` only, max 250 MB.
3. Use the release notes, shortened if needed, as the changelog. If the icon changed, upload `store/icon-100.png`
   from the release commit (`python3 scripts/store_icon.py check` passes; the portal adds the border). The portal
   takes a new icon only with a new version.
4. Submit it for review. When the status is *Accepted*, release the version.

GitHub Releases and InkApps get the same signed bytes, so users can switch between the two sources without
reinstalling.

## Signing

The signing key is not in the repository and not on any build machine. GitHub stores it in the `release` environment,
which only `main` can use, so pull request builds cannot read it. The release APK is built without the key; the signing
job runs no code from the repository (only the runner's Android SDK tools and the GitHub CLI) and signs only tags that
are part of `main`. Workflow actions are pinned to commit SHAs and updated by Dependabot.

| Name | Kind | Content |
|---|---|---|
| `RELEASE_KEYSTORE_BASE64` | secret | the keystore file, base64-encoded |
| `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` | secrets | keystore credentials |
| `RELEASE_CERT_SHA256` | variable | SHA-256 of the signing certificate, lowercase hex without colons |

### Signing keys

**Every app has its own key**, created by `scripts/make-keystore.sh` as `~/.kompakt/upstream.jks`. Never reuse the key of
another app:

- A leaked or lost key affects one app, not all of them.
- One app can be handed over to another maintainer or publisher without giving away the key of the others.
- Android lets apps signed with the same key share signature-protected permissions and trust each other; separate keys
  keep apps with personal data apart from the rest.
- In a CI release a key costs five values in one environment, so a separate key adds no work per release.

Every version of an app must be signed with the same key. Android rejects an update signed with another key, so users
would have to uninstall the app and lose their data. Therefore an app that was already released keeps its key even
when it differs from this rule, and its key is never replaced.

Keep an offline backup of every keystore and its password outside this computer (for example in a password manager and
on an encrypted external drive). The GitHub secret is not a backup: secrets cannot be read back.
