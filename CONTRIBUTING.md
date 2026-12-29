# Contributing

Bug reports, fixes and ideas are welcome. Open an
[issue](https://github.com/LazyDroidHost/lazy-droid-companion/issues) before you start on something big.

## Build

You need **JDK 25** and the **Android SDK**. Android Studio installs both.

```sh
./gradlew assembleDebug                      # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest lintDebug        # unit tests and Android's own checks
```

No Android SDK? Push a branch and open a pull request. CI builds it and attaches the APK to the run, as
`lazydroid-companion-debug-apk`.

Debug builds install as a separate app next to a release build. Each computer signs them with a key of its own, so one from
elsewhere has to be uninstalled first.

The [API](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/API.md) belongs to LazyDroidHost. The rules for
work in this repository are in [`DOX.md`](DOX.md).

**Don't change anything in `design/` here.** The look of the app is shared with LazyDroidHost, and this folder is a copy. Its
home is [`design/` in LazyDroidHost](https://github.com/LazyDroidHost/lazy-droid-hosting/tree/main/design). CI compares the
two, so a change made only here fails.

## Releases (maintainers)

Push a version tag. The release workflow builds a signed APK, checks which key signed it, and publishes it with its checksum.

| Tag | Published as |
| --- | --- |
| `v0.1.0-beta.1` | Pre-release |
| `v0.1.0` | Full release |

To test the signing without publishing, start the workflow by hand: `gh workflow run release.yml`.

### The signing key

Android installs an update only if it has the same signature as the installed app, so every release uses one key. If it's
lost, everybody has to uninstall and start over. It's kept outside of the repository, and it isn't the key of LazyDroidHost.
These repository secrets hold a copy for the workflow:

| Secret | Content |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | The keystore file, as base64 |
| `SIGNING_KEYSTORE_PASSWORD` | Its password |
| `SIGNING_KEY_ALIAS` | `lazydroid-companion` |
| `SIGNING_KEY_PASSWORD` | The same password |

The certificate's SHA-256 fingerprint is public. The workflow compares every build with it:

```text
11:30:0D:E8:F8:7B:8F:D6:33:1D:9E:33:B5:82:45:27:83:4B:92:7B:70:6E:F3:5D:08:B5:09:3C:FF:2F:77:99
```

To check an APK yourself: `apksigner verify --print-certs lazydroid-companion-<version>.apk`.

## License

By contributing, you agree that your contributions are licensed under the project's [BSD 3-Clause License](LICENSE).
