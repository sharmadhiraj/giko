# Development

Kotlin and Jetpack Compose. You need JDK 17 and the Android SDK.

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug
./gradlew testDebugUnitTest    # unit tests
```

On a connected phone with a debug build:

- `tools/device_test.py`: the helper alone.
- `tools/loop_test.py`: the whole agent with a scripted AI, costs nothing.
- `tools/agent_test.py "<task>"`: one task with your real AI.

The code map, the rules and the lessons learned are in [CLAUDE.md](../CLAUDE.md).

## Release

1. Raise `appVersion` in `app/build.gradle.kts` and add a `## <version>` section to `CHANGELOG.md`. It becomes the release text.
2. Commit and push, then `git tag v1.2.3 && git push origin v1.2.3`.

The [Release workflow](../.github/workflows/release.yml) tests, builds, signs and publishes `giko.apk`. The name has no version, so
[the download link](https://github.com/sharmadhiraj/giko/releases/latest/download/giko.apk) always gives the newest one. Run it by hand to try
everything except publishing.

The signing key is not in the repo. The workflow gets it from the secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`. For a signed build on your own
computer, put `giko-release.jks` and `keystore.properties` into `keystore/`. Without them a release build stays unsigned.

The [website](https://giko.sharmadhiraj.com/) is in `site/`. A push that changes it publishes it.
