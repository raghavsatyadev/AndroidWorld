# AndroidWorld feature matrix

Standalone Compose Multiplatform desktop app (Material 3 Expressive) for managing Android devices and emulators, with a built-in local MCP server for coding agents. Not an IDE plugin. See [README.md](README.md) for install steps and credits.

## Screens

| Area | Location in rail | What it includes |
| --- | --- | --- |
| Home | Primary | Connected device hero card, specs, foreground app strip, quick screenshot, live mirror launch, MCP toggle/copy, remote & controls tab |
| Screen | Primary | scrcpy screen share, control, and recording; Layout Inspector with UI tree and TalkBack audit; embedded gRPC emulator view with foldable postures |
| Apps | Primary | Installed apps list with icons, pins, launch/stop/clear/uninstall, runtime permissions, deep links, SharedPreferences editor, and SQLite editor |
| Logcat | Primary | Live logcat viewer with severity, text, tag, and package filters, pause/follow, and wrap toggle |
| Files | More | Device file browser with drag-and-drop push and pull |
| Data | More | Contacts, SMS, call log, and calendar viewer with CSV export |
| Controls | More | Display size, density, font scale, dark mode, developer toggles including Force RTL, region/GPS, HTTP proxy, emulator network throttling, deep link launcher, TV remote, and software keyboard |
| System | More | Properties, settings, and services editors |
| Commands | More | Searchable ADB command catalog with inline output, built-in shell terminal, and dumpsys viewer |
| Emulators | More | AVD lifecycle management plus system image catalog and download via Google's `android` CLI |
| Settings | Bottom | MCP server card (`Off`, `Read only`, `Full control`, masked token, active/idle session list with call log, 7 one-click agent buttons), tool paths and capture dir, theme toggle, replayable 5-step setup guide, opt-in diagnostics |

## Local MCP server (44 tools)

Loopback HTTP server on `127.0.0.1` protected by a generated bearer token. Runs inside the GUI or headlessly with `--mcp` (hands off automatically when the GUI opens). One-click setup supports:

- Claude Code
- Antigravity
- Cursor
- VS Code
- Gemini CLI
- Codex
- Windsurf

| Group | Tools |
| --- | --- |
| Devices & settings | `list_devices`, `get_device_state`, `set_device_settings` |
| Apps & data | `list_apps`, `open_app`, `manage_app`, `list_permissions`, `set_permission`, `logcat`, `read_preferences`, `query_database` |
| Screen & input | `screenshot`, `get_ui`, `accessibility_audit`, `tap`, `swipe`, `type_text`, `press_key` |
| Diagnostics & helper | `get_work_jobs`, `get_last_crash`, `release_ui_agent` |
| Emulators & system images | `list_avds`, `manage_avd`, `create_avd`, `set_emulator_camera`, `list_system_images`, `manage_system_image` |
| Files, shell & install | `list_files`, `push_file`, `pull_file`, `run_shell`, `install_apk` |
| Device data & system | `read_device_data`, `system_info`, `set_system_value`, `deep_links`, `open_deep_link` |
| Controls, network, TV & capture | `network_controls`, `device_posture`, `tv_remote`, `wifi_pair`, `recording_control`, `mirror_device`, `full_page_screenshot` |

Read only mode exposes the reading tools only. Deleting or wiping a virtual device and removing a system image ask in AndroidWorld first, like Clear data and Uninstall.

## Agent settings & diagnostics

- All app settings live under `~/.androidworld` (`%USERPROFILE%\.androidworld` on Windows) and can be exported or imported as one JSON file: see [docs/agent-settings.md](docs/agent-settings.md).
- Diagnostics are opt-in under Settings > Support & Diagnostics and stay local until you submit a GitHub issue.
- Single-instance lock keeps one running desktop or headless MCP process per user profile.
- System tray icon includes a quick flyout showing MCP and recording status.
