<div align="center">

<img src="desktop/src/main/resources/androidworld-logo.svg" alt="AndroidWorld logo" width="112">

# AndroidWorld

Desktop app for managing Android phones and emulators, with a built-in local MCP server so coding agents can inspect UI trees, tap, type, and debug apps in real time.

[![Platforms](https://img.shields.io/badge/Platforms-Windows%20%7C%20macOS%20%7C%20Linux-1b6b46?style=flat-square)](#build-and-run)
[![MCP Server](https://img.shields.io/badge/MCP-Local%20Agent%20Server-3b4cca?style=flat-square)](#what-it-does)
[![License: MIT](https://img.shields.io/badge/License-MIT-d97706?style=flat-square)](LICENSE)

[Feature Matrix](FEATURES.md) · [Build and Run](#build-and-run) · [Credits](#credits)

</div>

<p align="center">
  <img src="docs/store/screenshots/01-device.png" width="94%" alt="Device overview with hardware telemetry, foreground app actions, and remote control">
</p>
<p align="center">
  <img src="docs/store/screenshots/02-logcat.png" width="46%" alt="Live logcat viewer with severity, text, and package filters">
  <img src="docs/store/screenshots/03-commands.png" width="46%" alt="ADB shell command catalog with category filters">
</p>

---

## What It Does

<table>
  <tr>
    <td width="50%">
      <strong>Devices, Mirroring, and Emulators</strong><br>
      Switch between USB or Wi-Fi phones and emulators, capture full-page screenshots, mirror or record screens with scrcpy, and create, start, or stop AVDs without opening Android Studio.
    </td>
    <td width="50%">
      <strong>Local MCP Server for Coding Agents</strong><br>
      Let Claude Code, Antigravity, Codex, or Cursor read live UI trees in ~20 ms, tap and swipe with settle checks, type Unicode text, audit TalkBack labels, and inspect crashes or WorkManager jobs. Also runs headlessly with <code>--mcp</code>.
    </td>
  </tr>
  <tr>
    <td>
      <strong>Live Logs, Apps, and Storage</strong><br>
      Filter live logcat by package or severity, edit SharedPreferences and SQLite tables in place, toggle runtime permissions, browse device files, and test deep links.
    </td>
    <td>
      <strong>Device Test Controls</strong><br>
      Toggle dark mode, font scale, screen density, locale and RTL layout, emulator GPS coordinates, HTTP proxy, and network speed limits, or run saved ADB commands from one place.
    </td>
  </tr>
</table>

A sun/moon button in the header switches light or dark with a circular reveal, app rows and the system images card grow into their pages, and the Windows build caches its classes to speed up later launches.

See [FEATURES.md](FEATURES.md) for the full tool and screen list.

## Build and Run

Requires **JDK 21** and Android SDK platform-tools (`adb`) on `PATH`. Optional tools: Google's [`android` CLI](https://developer.android.com/tools) for headless AVD management and [scrcpy](https://github.com/Genymobile/scrcpy) for low-latency screen mirroring.

```bash
./gradlew :desktop:run                # launch the desktop app
./gradlew :desktop:run --args="--mcp" # run only the local MCP server (hands off when the GUI opens)
./gradlew test                        # run unit tests
```

Coding agents can read or update app settings in one JSON file: see [Settings for AI agents](docs/agent-settings.md).

Modules: `:domain`, `:application`, `:adapters-jvm`, and `:adapters-adb` form the device core (`io.github.raghavsatyadev.androidworld.core`), `:adapters-emulator` handles gRPC emulator frames, and `:desktop` is the Compose Desktop UI (`io.github.raghavsatyadev.androidworld.desktop`).

## Support

My apps and tools are free and open source. If one saves you time, you can support the work:

| India (UPI) | International (GitHub Sponsors) |
| :---: | :---: |
| <a href="https://raghavsatyadev.github.io/donate/"><img src="https://raghavsatyadev.github.io/donate/upi-qr.png" width="136" alt="UPI QR code for satyadev@goaxb" /></a><br />`satyadev@goaxb` · [Open donate page](https://raghavsatyadev.github.io/donate/) | [![Sponsor on GitHub](https://img.shields.io/badge/Sponsor_on_GitHub-raghavsatyadev-1b6b46?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/raghavsatyadev)<br />One-time or monthly via GitHub Sponsors |

## License

MIT, see [LICENSE](LICENSE). Third-party code keeps its own license, listed below.

## Credits

AndroidWorld builds on three projects, used with their authors' permission:

| Project | Used for | License |
| --- | --- | --- |
| [AndroidDeveloperToolkit](https://github.com/dkej123/AndroidDeveloperToolkit) | The device core (`domain`, `application`, `adapters-jvm`, `adapters-adb`): device model, logcat pipeline, screenshots, app data, device controls, and the MCP server. Local change: `ProcessOutputKind.Detached` in `JvmProcessExecutor` for `android emulator start`. | MIT (below) |
| [porpita](https://github.com/rajumark/porpita) | Feature and UI reference; the command browser catalog is a pruned, corrected rewrite of its command list. | Used with permission |
| robomori (AvdBuddy) | Screen share: `desktop/.../mirror/ScrcpyMirror.kt` and `ScrcpyControl.kt` are ported from it (HID keyboard left out). | Used with permission |

The device core in turn ports parts of [Oh My Android](https://github.com/ateymoori/oh-my-android)
(layout snapshot, UI tree text, accessibility traversal, input, foreground app, setting toggles,
locale, emulator location, and MCP tools), MIT. The warm on-device `UiAutomation` and clipboard text
helper (`UiAgentMain`) adapts the `app_process` `UiAutomation` caching/prefetch and clipboard-paste
patterns from [phonedriver](https://github.com/hridaya423/phonedriver) and
[scrcpy](https://github.com/Genymobile/scrcpy) (`ShellContext` `ClipboardManager` `mContext` patch).
H.264 decoding for screen share uses
[JCodec](https://github.com/jcodec/jcodec) 0.2.5, BSD 2-Clause. The embedded emulator screen uses
`adapters-emulator/src/main/proto/emulator_controller.proto` from the Android Emulator (AOSP), Apache 2.0.

<details>
<summary>License texts</summary>

AndroidDeveloperToolkit:

```
MIT License

Copyright (c) 2026 Damian Kwaśniak

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

Oh My Android (ported at commit `f7419042ef55893831350f17013a3b1ed783a10c`):

```
MIT License

Copyright (c) 2026 Royan AB

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

</details>
