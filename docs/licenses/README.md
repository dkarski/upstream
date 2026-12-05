# Runtime dependency notices

Run `source scripts/env.sh && python3 scripts/licenses.py` after every dependency change and commit both outputs:

- `app/src/main/res/raw/license_runtime.txt`: the resolved release-runtime libraries and the original notice texts they embed (also in nested AAR/JAR files). About > Licenses shows it as "Runtime libraries".
- `docs/licenses/artifacts.json`: exact artifact hashes and every extracted notice path and hash, without local cache paths.

The inventory is taken before shrinking, so it is a superset of the final APK. Notice bodies are kept without trimming or newline normalization. A missing embedded notice is never proof that a library has no license obligations: check source evidence and packaged resources separately.

A notice that no artifact embeds (for example a native library bundled inside a dependency) goes into this folder as `<Name>.txt`, copied unchanged from upstream; the generator appends it under its file name. Bundled assets such as fonts or icon sets also need their full licence text in `res/raw` and a row in `Licenses` in `ui/AboutScreen.kt`.

`--offline` restricts the generator to the local Gradle cache. LICENSE covers the application code; it does not relicense third-party material.
