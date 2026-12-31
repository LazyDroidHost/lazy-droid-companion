# LDH Companion

**Manage your [LazyDroidHost](https://github.com/LazyDroidHost/lazy-droid-host) phones from another Android phone or
tablet.** See how they are and what they serve, and add, update or change websites, for as many phones as you like.

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="images/list-dark.webp"><img src="images/list-light.webp" alt="The Websites screen: how the phone is, and its four websites with their visitors." width="210" height="463" loading="lazy"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="images/site-dark.webp"><img src="images/site-light.webp" alt="One website: version, visitors, storage and addresses." width="210" height="463" loading="lazy"></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="images/trust-dark.webp"><img src="images/trust-light.webp" alt="The app shows the fingerprint of a certificate, and asks whether this is your phone." width="210" height="463" loading="lazy"></picture>
</p>

## What it does

- **Several phones.** Give each one any name you like, such as `A8+ (local)`, and switch between them with **Change phone** at the top.
- **Start and Stop.** Wake the websites of a phone up, or put them to sleep.
- **Status.** Battery, processor, memory, storage, the version of LazyDroidHost, your own domain, and the last problems.
- **Websites.** What is live, its addresses, visits, versions, and what needs a look. Add and remove websites, install
  releases, go back to an older version, and change the settings of each. That includes HTTPS on the local network, with the
  certificates that are on the phone, and websites from a private repository or another git server that the phone knows.
- **Statistics.** Visitors, speed, errors, and what the phone needs for them, as numbers and charts.
- **Web apps.** Fill in the settings that a web app asks for, and let it share a Runner that is already on the phone. See the versions of the
  Runners, and update them.
- **Logs.** Of LazyDroidHost and of each website, while it happens. Show only errors, leave out bots, or delete a log.
- **Backup.** Save the websites and settings of a phone to a file, and restore them, also on another phone.
- **Settings of LazyDroidHost**, and its updates.
- **Updates of this app**, by itself if you like.
- **Dark or light**, or whatever your device uses.

Before something is removed or replaced, the app asks, and says on which phone.

**Only on the phone itself,** on purpose: your own domain and the token of its Cloudflare Tunnel, certificates, git servers with
their logins, and installing Runners. This app shows how they are.

No second Android device? The [admin page](https://github.com/LazyDroidHost/lazy-droid-host/blob/main/docs/ADMIN.md) does the
same in a browser, and [`ldh`](https://github.com/LazyDroidHost/ldh-cli) on the command line.

## Install

You need Android 9 or newer.

1. On the device from which you want to manage your phones, open the
   [newest release](https://github.com/LazyDroidHost/ldh-companion/releases/latest), and download its `.apk` file.
2. Open the file. Android asks you once to allow your browser to install apps.

**During 2027, Android starts to ask for one more step.** Google is making Android check who has made an app, and this one isn't
registered with Google. Once the check reaches your device, you allow apps from unverified developers there, **once for each
device**, and then tap **Install anyway**. Updates need it too. It takes a day, because Android makes you wait. The setup guide of
LazyDroidHost says
[how it works](https://github.com/LazyDroidHost/lazy-droid-host/blob/main/docs/GETTING-STARTED.md#apps-from-unverified-developers).

## Update

The app looks for new versions of itself every few hours, and shows a card at the top of **Websites** when there is one. Tap
**Update**. The first time, Android asks you to allow this app to install apps. It only installs its own updates. Your phones
stay saved.

Under **Settings** > **This app**, you can choose:

| | What happens |
| --- | --- |
| **Install automatically** | Needs Android 12 or newer. The update comes over Wi-Fi, while you don't use the app |
| **Ask first** | You get a notification, if you allow them there. This is the choice at the start |
| **Don't check** | Only **Check now** looks for a new version |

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
- The app speaks only to the phones you connect to, and to GitHub for its own new versions. GitHub never gets your keys or
  addresses of your phones. No accounts, no tracking.
- With an address that starts with `http://`, the key isn't encrypted on its way. Use that only on a network you trust, or
  turn on HTTPS for the admin page in LazyDroidHost. Then edit the phone here, because its address changes.
- The app doesn't check your other phones with `http://` by itself, only the one in use. After the app starts, and each time your
  device joins a network, it waits until you tap **Connect on this network** before it sends that phone's key without encryption.
- If a phone suddenly has another certificate, the app sends it nothing and tells you. If somebody changed it on the phone,
  edit the phone here and compare the new one.

## Contributing

Bug reports, fixes and ideas are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) says how to build the app.

## License

[BSD 3-Clause](LICENSE) © Joseph Baking. The titles in the app are in the font
[Space Grotesk](https://github.com/floriankarsten/space-grotesk), under the
[SIL Open Font License](design/SPACE-GROTESK-LICENSE.txt).
