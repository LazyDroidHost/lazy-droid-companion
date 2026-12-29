# LazyDroid Companion

**Manage your [LazyDroidHost](https://github.com/LazyDroidHost/lazy-droid-hosting) phones from another Android phone or
tablet.** See how they are and what they serve, and add, update or change websites, for as many phones as you like.

> **In development.** There are early test versions. What the app can't do so far is on the
> [admin page](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/ADMIN.md) of the phone and in
> [`ldh`](https://github.com/LazyDroidHost/ldh).

## What it does

- **Several phones.** Give each one a name, and switch between them with a tap on the name at the top.
- **Status.** Battery, memory, storage, the version of LazyDroidHost, your own domain, and the last problems.
- **Websites.** What is live, its addresses, visits, versions, and what needs a look. Add and remove websites, install
  releases, go back to an older version, and change the settings of each.
- **Logs.** Of LazyDroidHost and of each website, while it happens. Show only errors, or leave out bots.

- **Settings of LazyDroidHost**, and its updates.

Before something is removed or replaced, the app asks, and says on which phone.

Not yet: statistics, the settings of web apps, the token for your own domain, and backups.

## Install

You need Android 9 or newer.

1. On the device from which you want to manage your phones, open the
   [Releases page](https://github.com/LazyDroidHost/lazy-droid-companion/releases), and download the newest `.apk` file.
2. Open the file. Android asks you once to allow your browser to install apps.

The app doesn't look for new versions by itself yet. To update, do the same with a newer file. Your phones stay saved.

## Connect to a phone

1. In LazyDroidHost on the phone, open **Connect** and turn on the **admin page**. It shows a key, only once. The
   [admin guide](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/ADMIN.md) has the details, also for a
   phone that you want to reach from anywhere.
2. In this app, enter the address, for example `http://192.168.1.50:8089`, and the key. A name is up to you.
3. If Cloudflare Access is in front of the phone, turn that on in the form and enter a
   [service token](https://github.com/LazyDroidHost/lazy-droid-hosting/blob/main/docs/ADMIN.md#protect-it-with-cloudflare-access).

## Your keys

- They are stored encrypted, and only on this device. They are in no backup, so a new device needs them again.
- The app speaks only to the phones you connect to. No accounts, no tracking.
- With an address that starts with `http://`, the key isn't encrypted on its way. Use that only on a network you trust.

## Contributing

Bug reports, fixes and ideas are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) says how to build the app.

## License

[BSD 3-Clause](LICENSE) © Joseph Baking
