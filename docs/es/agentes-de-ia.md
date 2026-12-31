[← Documentación](README.md)

# Agentes de IA (MCP)

La versión de Windows puede prestarle un dispositivo a un agente de IA, como Claude Code, para que instale tu app, la use y te cuente lo que vio. Es un servidor [MCP](https://modelcontextprotocol.io/) local, apagado por defecto.

## Activarlo

1. En **Ajustes > Agentes de IA**, activa el servidor.
2. Añádelo a tu agente. En Claude Code:

   ```powershell
   claude mcp add --transport http androidutilities http://127.0.0.1:47921/mcp
   ```

El servidor solo escucha en tu PC y funciona mientras la app está abierta.

## Lo que permites

| Ajuste | Qué cambia |
| --- | --- |
| **Solo mirar** | Los agentes ven los dispositivos, las capturas, los elementos de la pantalla y el registro. No pueden tocar, escribir ni cambiar nada. |
| **Permitir comandos e instalaciones** | Añade los comandos de shell, instalar y desinstalar apps, y copiar archivos. |

## Herramientas

| Para | Herramientas |
| --- | --- |
| Ver | `devices`, `screenshot`, `ui_elements`, `device_info`, `list_apps`, `app_storage`, `list_files` |
| Actuar | `tap`, `swipe`, `scroll_to`, `key`, `type_text`, `get_clipboard`, `set_clipboard`, `launch_app`, `open_mirror`, `connect` |
| Probar | `wait_for_element`, `wait_for_log`, `logcat`, `crashes`, `start_recording`, `stop_recording`, `save_screenshot` |
| Comandos, si los permites | `shell`, `install_apk`, `push_file`, `pull_file`, `save_apk`, `copy_app`, `set_app_enabled`, `uninstall_app`, `clear_caches` |

> [!WARNING]
> Un agente con los comandos permitidos puede hacer en el teléfono casi todo lo que puedes hacer tú. Usa un dispositivo de pruebas, o un emulador, si en el tuyo hay algo que no quieras perder.
