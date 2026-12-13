# Security

## Reporting a vulnerability

Report vulnerabilities privately through the repository's GitHub security advisories (Security > Report a
vulnerability), not in public issues. Include the app version and synthetic reproduction steps; do not send personal
data, backups, signing keys or passwords.

<!-- Turn on "Private vulnerability reporting" in the repository settings (Settings > Advanced Security). -->

Upstream has no network access, permissions or accounts. The most relevant issues are in how the app is built,
signed and released.

## Verifying a download

<!-- After the first signed release, replace the line below with the certificate fingerprint printed by
scripts/make-keystore.sh (the same value as RELEASE_CERT_SHA256), in an indented block. -->
Production signing certificate SHA-256:

    62addaa43582e11b7135fba5379802f05e964498bf202a270937f19cc1dff7fb

Every release is signed with the same key. To check an APK, run `apksigner verify --print-certs upstream-X.Y.Z.apk`
(Android SDK Build-Tools) and compare the `SHA-256 digest` with the fingerprint above. The `.sha256` file attached to
each release only confirms that the download is complete.
