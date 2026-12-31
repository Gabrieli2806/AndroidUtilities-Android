[← Documentation](README.md)

# AI agents (MCP)

The Windows version can lend a device to an AI agent, such as Claude Code, so that it installs your app, uses it and tells you what it saw. It is a local [MCP](https://modelcontextprotocol.io/) server, off by default.

## Turn it on

1. In **Settings > AI agents**, turn the server on.
2. Add it to your agent. In Claude Code:

   ```powershell
   claude mcp add --transport http androidutilities http://127.0.0.1:47921/mcp
   ```

The server listens only on your PC and works while the app is open.

## What you allow

| Setting | What it changes |
| --- | --- |
| **Only look** | Agents see devices, screenshots, the screen's elements and the log. They cannot touch, type or change anything. |
| **Allow commands and installs** | Adds shell commands, installing and uninstalling apps, and copying files. |

## Tools

| For | Tools |
| --- | --- |
| Seeing | `devices`, `screenshot`, `ui_elements`, `device_info`, `list_apps`, `app_storage`, `list_files` |
| Acting | `tap`, `swipe`, `scroll_to`, `key`, `type_text`, `get_clipboard`, `set_clipboard`, `launch_app`, `open_mirror`, `connect` |
| Testing | `wait_for_element`, `wait_for_log`, `logcat`, `crashes`, `start_recording`, `stop_recording`, `save_screenshot` |
| Commands, if allowed | `shell`, `install_apk`, `push_file`, `pull_file`, `save_apk`, `copy_app`, `set_app_enabled`, `uninstall_app`, `clear_caches` |

> [!WARNING]
> An agent with commands allowed can do on the phone almost everything you can. Use a test device, or an emulator, when there is something on yours that you would not like to lose.
