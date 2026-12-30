# LDH Companion

**Manage your [LazyDroidHost](https://github.com/LazyDroidHost/lazy-droid-host) phones from another Android phone or
tablet.** See how they are and what they serve, and add, update or change websites, for as many phones as you like.

> **In development.** There are early test versions. What the app can't do so far is on the
> [admin page](https://github.com/LazyDroidHost/lazy-droid-host/blob/main/docs/ADMIN.md) of the phone and in
> [`ldh`](https://github.com/LazyDroidHost/ldh-cli).

## What it does

- **Several phones.** Give each one any name you like, such as `A8+ (local)`, and switch between them with **Change phone** at the top.
- **Start and Stop.** Wake the websites of a phone up, or put them to sleep. For this, the phone needs LazyDroidHost
  0.1.0-beta.20 or newer.
- **Status.** Battery, processor, memory, storage, the version of LazyDroidHost, your own domain, and the last problems.
- **Websites.** What is live, its addresses, visits, versions, and what needs a look. Add and remove websites, install
  releases, go back to an older version, and change the settings of each. That includes HTTPS on the local network, with the
  certificates that are on the phone.
- **Statistics.** Visitors, speed, errors, and what the phone needs for them, as numbers and charts.
- **Logs.** Of LazyDroidHost and of each website, while it happens. Show only errors, or leave out bots.
- **Settings of LazyDroidHost**, and its updates.
- **Dark or light**, or whatever your device uses.

Before something is removed or replaced, the app asks, and says on which phone.

Not yet: the settings of web apps, the token for your own domain, adding certificates, and backups.

## Install

You need Android 9 or newer.

1. On the device from which you want to manage your phones, open the
   [Releases page](https://github.com/LazyDroidHost/ldh-companion/releases), and download the newest `.apk` file.
2. Open the file. Android asks you once to allow your browser to install apps.

The app doesn't look for new versions by itself yet. To update, do the same with a newer file. Your phones stay saved.

## Connect to a phone

1. In LazyDroidHost on the phone, open **Connect** and turn on the **admin page**. It shows a key, only once. The
   [admin guide](https://github.com/LazyDroidHost/lazy-droid-host/blob/main/docs/ADMIN.md) has the details, also for a
   phone that you want to reach from anywhere.
2. In this app, enter the address, for example `http://192.168.1.50:8089`, and the key. A name is up to you.
3. If the admin page has HTTPS, the address starts with `https://`. With a certificate that the phone made itself, the app
   shows its fingerprint, a long code that only this certificate has. Compare it with the one in LazyDroidHost under
   **Connect > Admin page > HTTPS**, and trust it only if they are the same. The key isn't sent before that.
4. If Cloudflare Access is in front of the phone, turn that on in the form and enter a
   [service token](https://github.com/LazyDroidHost/lazy-droid-host/blob/main/docs/ADMIN.md#protect-it-with-cloudflare-access).

## Your keys

- They are stored encrypted, and only on this device. They are in no backup, so a new device needs them again.
- The app speaks only to the phones you connect to. No accounts, no tracking.
- With an address that starts with `http://`, the key isn't encrypted on its way. Use that only on a network you trust, or
  turn on HTTPS for the admin page in LazyDroidHost. Then edit the phone here, because its address changes.
- If a phone suddenly has another certificate, the app sends it nothing and tells you. If somebody changed it on the phone,
  edit the phone here and compare the new one.

## Contributing

Bug reports, fixes and ideas are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) says how to build the app.

## License

[BSD 3-Clause](LICENSE) © Joseph Baking. The titles in the app are in the font
[Space Grotesk](https://github.com/floriankarsten/space-grotesk), under the
[SIL Open Font License](design/SPACE-GROTESK-LICENSE.txt).
