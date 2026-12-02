<div align="center">

<img src="desktop/src/main/resources/androidworld-logo.svg" alt="AndroidWorld logo" width="120">

# AndroidWorld

**A clean desktop cockpit for controlling Android phones and emulators — with a built-in MCP server so AI coding agents can see, tap, type, and debug your apps in real time.**

[![Platforms](https://img.shields.io/badge/Platforms-Windows%20%7C%20macOS%20%7C%20Linux-0f766e?style=flat-square)](#build-and-run)
[![MCP](https://img.shields.io/badge/AI%20Agents-Built--in%20MCP%20Server-7c3aed?style=flat-square)](#what-it-does)
[![License: MIT](https://img.shields.io/badge/License-MIT-f59e0b?style=flat-square)](LICENSE)

[Feature Matrix](FEATURES.md) · [Build &amp; Run](#build-and-run) · [Credits](#credits)

</div>

<p align="center">
  <img src="docs/store/screenshots/01-device.png" width="100%" alt="Device screen with device facts, the app in front and a remote control for an emulator">
</p>
<p align="center">
  <img src="docs/store/screenshots/02-logcat.png" width="49%" alt="Live logcat with level, text and package filters">
  <img src="docs/store/screenshots/03-commands.png" width="49%" alt="Catalog of common adb shell commands with category filters">
</p>

---

## What It Does

<table>
  <tr>
    <td width="50%">
      <strong>📱 Devices, Mirroring &amp; Emulators</strong><br>
      Switch phones and emulators, take full-scroll screenshots, mirror or record screens (via scrcpy), and create/start/stop AVDs without opening Android Studio.
    </td>
    <td width="50%">
      <strong>🤖 Fast MCP Server for AI Agents</strong><br>
      Let Claude Code, Antigravity, Codex, or Cursor inspect UI trees in ~20 ms, tap/swipe with settle verification, type Unicode text, audit TalkBack accessibility, and read crashes or WorkManager jobs — even headlessly with <code>--mcp</code>.
    </td>
  </tr>
  <tr>
    <td>
      <strong>🔍 Live Logs, Apps &amp; Data</strong><br>
      Filter live logcat by app or severity, edit SharedPreferences and SQLite databases directly, toggle permissions, and launch deep links.
    </td>
    <td>
      <strong>🎛️ Quick Test Controls</strong><br>
      Flip dark mode, font scale, display density, locale/RTL, GPS location, proxy, network throttling, and run common shell commands from one screen.
    </td>
  </tr>
</table>

See [FEATURES.md](FEATURES.md) for the complete feature list.

## Build and Run

Requires **JDK 21** and Android SDK platform tools (`adb`) on `PATH`. Optional: Google's [`android` CLI](https://developer.android.com/tools) and [scrcpy](https://github.com/Genymobile/scrcpy).

```bash
./gradlew :desktop:run                # launch desktop app
./gradlew :desktop:run --args="--mcp" # run MCP server headlessly (hands off cleanly when GUI opens)
./gradlew test                        # run unit tests
```

AI agents can read or set every setting as one JSON file: see [Settings for AI agents](docs/agent-settings.md).

Modules: `:domain`, `:application`, `:adapters-jvm`, and `:adapters-adb` form the device core (`io.github.raghavsatyadev.androidworld.core`); `:desktop` is the Compose desktop app (`io.github.raghavsatyadev.androidworld.desktop`).

## Support

<div align="center">

<a href="https://raghavsatyadev.github.io/donate/">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raghavsatyadev.github.io/donate/card-dark.png">
    <img src="https://raghavsatyadev.github.io/donate/card-light.png" width="720" alt="Support my work: scan the QR or copy the UPI ID satyadev@goaxb">
  </picture>
</a>

</div>

```text
satyadev@goaxb
```

<div align="center">

Outside India:

[![Sponsor on GitHub](https://img.shields.io/badge/Sponsor_on-GitHub-ea4aaa?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/raghavsatyadev)

</div>

## License

MIT, see [LICENSE](LICENSE). Third-party code keeps its own license, listed below.

## Credits

AndroidWorld builds on three projects, used with their authors' permission:

| Project | Used for | License |
| --- | --- | --- |
| [AndroidDeveloperToolkit](https://github.com/dkej123/AndroidDeveloperToolkit) (Device Cockpit) | The device core (`domain`, `application`, `adapters-jvm`, `adapters-adb`): device model, logcat pipeline, screenshots, app data, device controls and the MCP server. Local change: `ProcessOutputKind.Detached` in `JvmProcessExecutor`, for `android emulator start`. | MIT (below) |
| [porpita](https://github.com/rajumark/porpita) | Feature and UI reference; the command browser catalog is a pruned, corrected rewrite of its command list | Used with permission |
| robomori (AvdBuddy) | Screen share: `desktop/.../mirror/ScrcpyMirror.kt` and `ScrcpyControl.kt` are ported from it (HID keyboard left out) | Used with permission |

The device core in turn ports parts of [Oh My Android](https://github.com/ateymoori/oh-my-android)
(layout snapshot, UI tree text, accessibility traversal, input, foreground app, setting toggles,
locale, emulator location and MCP tools), MIT. The warm on-device `UiAutomation` + clipboard text
helper (`UiAgentMain`) adapts the `app_process` `UiAutomation` caching/prefetch and clipboard-paste
patterns from [phonedriver](https://github.com/hridaya423/phonedriver) and
[scrcpy](https://github.com/Genymobile/scrcpy) (`ShellContext` `ClipboardManager` `mContext` patch).
H.264 decoding for screen share uses
[JCodec](https://github.com/jcodec/jcodec) 0.2.5, BSD 2-Clause. The embedded emulator screen uses
`adapters-emulator/src/main/proto/emulator_controller.proto` from the Android Emulator (AOSP), Apache 2.0.

<details>
<summary>License texts</summary>

AndroidDeveloperToolkit (Device Cockpit):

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
