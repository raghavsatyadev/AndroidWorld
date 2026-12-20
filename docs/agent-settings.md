# Settings for AI agents

Every AndroidWorld setting lives in one JSON file. The format is
[settings.schema.json](settings.schema.json); [settings.example.json](settings.example.json) is an
example. AndroidWorld is offline and has no account, so this file is the whole configuration.

The schema describes every setting: what it does, its allowed values and its default.
[settings.defaults.json](settings.defaults.json) has the settings at their fresh-install values, a
starting point to fill in. The MCP access, port and token are left out, so importing it never cuts
off the agent. Importing a file overwrites every setting it lists, so use the defaults file whole
only on a fresh install; on an install already in use, ask for `settings.current.json` (below) and
start from it, or send
only the settings to change. On a fresh install, open the app once first so its settings folder
exists.

## Files

All in `~/.androidworld` (`%USERPROFILE%\.androidworld` on Windows), next to the app's own
`state.json`:

| File | What it is |
| --- | --- |
| `settings-export.request` | An empty file made by the agent; it asks for `settings.current.json` and is then deleted |
| `settings.current.json` | Every setting, in plain text; written only when asked for, and deleted about a minute later |
| `settings-import.json` | Written by the agent: only the keys to change, or a whole exported file; deleted once applied |
| `settings-import.result.json` | `{"ok", "applied", "ignored", "errors"}` for the last import |

`settings.current.json` holds the MCP token in plain text, so AndroidWorld never writes it on its
own: it appears only after `settings-export.request` is created (AppKit 0.2.15+ contract). A copy
left over from an earlier run is deleted at start when no request is waiting, and a copy is deleted
about 60 seconds after it is written. Re-create the request after an import to see the new values.

A request or an import is handled when AndroidWorld starts (desktop window or `--mcp`) and within about 3
seconds while it runs. A key that fails a check is listed in `errors` and skipped; the other keys
still apply. Unknown keys are listed in `ignored`. `deepLinks` merges field by field; every other
key replaces its value. **Restart AndroidWorld** after a live import: the window and the MCP
server read most settings when they start.

## Keys

| Key | Meaning |
| --- | --- |
| `adbPathOverride`, `scrcpyPathOverride` | Full paths to `adb` and `scrcpy`; `null` finds them |
| `captureDirectory` | Where screenshots and recordings go; `null` uses the default |
| `logcatBufferSizeKb` | Logcat buffer size |
| `talkBackOnCommand`, `talkBackOffCommand` | Custom shell commands for the TalkBack switch |
| `copyScreenshotsToClipboard` | Copy each screenshot to the clipboard |
| `logMinLevel`, `logPackageFilterOn`, `logWrap` | Logcat filters (`logMinLevel`: `null` or `"VERBOSE"`, `"DEBUG"`, `"INFO"`, `"WARN"`, `"ERROR"`, `"ASSERT"`) |
| `mcpAccess` | `"Off"`, `"ReadOnly"` or `"FullControl"` |
| `mcpPort` | MCP server port; `0` picks a free one |
| `mcpToken` | The bearer token agents send (plain text); `null` makes a new one |
| `pinnedPackages` | Apps pinned in the app list |
| `themeMode` | `"LIGHT"` or `"DARK"` (default `"DARK"`) |
| `shareMaxSize`, `shareMaxFps`, `shareBitRate`, `shareAuto` | Screen share stream settings |
| `recentProxies` | Recent proxy `host:port` values, newest first |
| `deepLinks` | Deep-link launcher history and form options |

The selected device and app, the last screen shown, and saved device languages are session state
and are not in the file.
