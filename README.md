# LazyDroid Companion

**Manage your [LazyDroidHost](https://github.com/LazyDroidHost/lazy-droid-hosting) phones from another Android phone or
tablet.** See how they are, what they serve, and what happened, for as many phones as you like.

> **In development.** There is no release yet, and so far the app only shows things. To change something, use the
> [admin page](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/ADMIN.md) or
> [`ldh`](https://github.com/LazyDroidHost/ldh).

## What it does

- **Several phones.** Give each one a name, and switch between them with a tap on the name at the top.
- **Status.** Battery, memory, storage, the version of LazyDroidHost, your own domain, and the last problems.
- **Websites.** What is live, its addresses, visits, versions, and what needs a look.
- **Logs.** Of LazyDroidHost and of each website, while it happens. Show only errors, or leave out bots.

Next: install releases, go back to an older version, add and change websites, and see statistics.

## Connect to a phone

1. In LazyDroidHost on the phone, open **Connect** and turn on the **admin page**. It shows a key, only once. The
   [admin guide](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/ADMIN.md) has the details, also for a
   phone that you want to reach from anywhere.
2. In this app, enter the address, for example `http://192.168.1.50:8089`, and the key. A name is up to you.
3. If Cloudflare Access is in front of the phone, turn that on in the form and enter a
   [service token](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/ADMIN.md#protect-it-with-cloudflare-access).

You need Android 9 or newer.

## Your keys

- They are stored encrypted, and only on this device. They are in no backup, so a new device needs them again.
- The app speaks only to the phones you connect to. No accounts, no tracking.
- With an address that starts with `http://`, the key isn't encrypted on its way. Use that only on a network you trust.

## Contributing

Bug reports, fixes and ideas are welcome. You need **JDK 25** and the **Android SDK**:

```sh
./gradlew assembleDebug                      # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest lintDebug        # unit tests and Android's own checks
```

Without them, open a pull request: CI builds the app and attaches it to the run, as `lazydroid-companion-debug-apk`.

The [API](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/API.md) belongs to LazyDroidHost. The rules
for work in this repository are in [`DOX.md`](DOX.md).

## License

[BSD 3-Clause](LICENSE) © Joseph Baking
