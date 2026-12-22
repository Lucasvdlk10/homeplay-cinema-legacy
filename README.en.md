# HomePlay Cinema (Legacy — TCP version)

🇧🇷 [Português](README.md) · 🇺🇸 English

Legacy version of HomePlay Cinema, kept public **to document and debug the connection problems** that led to the DLNA migration. If you know local networking/Windows and want to help, start with [CONNECTION_ISSUES.md](CONNECTION_ISSUES.md).

## The problem, in short

The TV app connected over raw TCP to the notebook at a fixed address. After reboots, the notebook sometimes showed up as unavailable — the report associated this with possible IP/MAC changes, with no before/after capture proving such a change; in one direct observation, the server simply was not running when diagnosis began.

Tried: router IP/MAC reservation, Windows network set to Private, firewall rules scoped to the executable/TV IP/ports (TCP 8097, UDP 8098), and auto-starting the server at login. What worked, what didn't, and what stayed unverified (router table, DHCP scope, client/AP isolation) is detailed in [CONNECTION_ISSUES.md](CONNECTION_ISSUES.md), in Portuguese and English, with the original network IPs anonymized to generic examples.

## How it worked

- Last pre-DLNA release: **Android TV 1.2-visual-pipoca** client and **HomePlay Python server 1.5.0**.
- The client broadcasts on **UDP 8098**, checks the signed reply, falls back to the saved or configured host, and creates an HTTP session over **TCP 8097**.
- This export preserves the reconnection logic rather than attempting a fix.

> Safety: HTTP has no TLS and media/thumbnail URLs do not require sessions. Run it only on an isolated private LAN with test files, firewall restricted to the executable/TV IP/ports, and never forward these ports to the internet. The APK embeds the pairing key: do not publish it.

## Running it

Requirements: Windows 11, Python 3.10+ (standard library), JDK 17, Android SDK Platform 35, Build-Tools 35.0.0, Platform-Tools (ADB), and an Android TV API 26+ device with authorized debugging. No Gradle required.

Full setup (environment variables, local key, pairing via `python settings.py --init`, `config.local.json`) is in [NOTES.md](NOTES.md#english). In short:

```powershell
python test_controls.py
python test_library.py
python build.py
python homeplay_server.py
```

Leave the server running and, in another PowerShell at the root (repeating the environment variables):

```powershell
Invoke-RestMethod http://127.0.0.1:8097/api/health
adb devices
adb install -r private/Cinema-legacy.apk
adb shell am start -n org.example.homeplay.cinema.legacy/.MainActivity
```

The default `bind` is loopback only (`127.0.0.1`). For TV testing, restrict the firewall first, then set `bind` to `0.0.0.0` in `config.local.json` and restart the server.

## Current version

The current version uses DLNA and lives at [homeplay-cinema](https://github.com/Lucasvdlk10/homeplay-cinema).

## License

[MIT](LICENSE)
