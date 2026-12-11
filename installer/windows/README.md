# Windows installer for POS System for Tavuzi Gadgets

Written by BS Codes. One setup file that installs everything the client's PC needs:
the app, its own Java runtime and PostgreSQL. Nothing else has to be installed first.

## Making a new installer

In BS Codes: open the project → **Build** tab → **Build Windows installer**. BS Codes runs
`installer\windows\build-installer.ps1` on this PC: it builds the web app and the jar, adds
a private Java runtime, PostgreSQL and WinSW, and makes the `.exe` with Inno Setup in
`installer\windows\Output\`. The first build downloads PostgreSQL once (~300 MB, cached in
`%LOCALAPPDATA%\BSCodes\installer-cache`); later builds take a few minutes.

You can also run it yourself from the project folder:

```powershell
powershell -ExecutionPolicy Bypass -File installer\windows\build-installer.ps1 -AppVersion 1.0.5
```

Needs JDK 21, Maven, Node.js (for a web app) and Inno Setup 6
(`winget install -e --id JRSoftware.InnoSetup`).

**Test before giving it to a client:** install it in **Windows Sandbox** (Windows 11 Pro:
Start → "Turn Windows features on or off" → Windows Sandbox), which is thrown away when
closed. Run the setup there, check the app opens, then run the same setup again to check an
upgrade keeps the data and makes `backups\before-upgrade-*.dump`.

## Installing on the client's PC

1. Copy `pos-system-for-tavuzi-gadgets-setup-<version>.exe` to the PC (flash disk or download) and double-click it.
2. Click through the steps (it needs an administrator account).
3. When it finishes, the app opens in the browser. A desktop file
   **"POS System for Tavuzi Gadgets - first login.txt"** has the owner's username and password: log in, change
   the password, then delete that file.

## What goes where

| What                                    | Where                                                   |
| --------------------------------------- | ------------------------------------------------------- |
| App, Java, PostgreSQL                   | `C:\Program Files\POS System for Tavuzi Gadgets\`                         |
| Settings (shop details, M-Pesa keys, …) | `C:\ProgramData\pos-system-for-tavuzi-gadgets\config\application.properties` |
| Ports and generated passwords           | `C:\ProgramData\pos-system-for-tavuzi-gadgets\config\install.json`           |
| Database files                          | `C:\ProgramData\pos-system-for-tavuzi-gadgets\pgdata\`                       |
| Nightly backups (21:00, newest 14 kept) | `C:\ProgramData\pos-system-for-tavuzi-gadgets\backups\`                      |
| Logs (setup, app, backup)               | `C:\ProgramData\pos-system-for-tavuzi-gadgets\logs\`                         |

- Database: `pos_system_for_tavuzi_gadgets`, user `pos_system_for_tavuzi_gadgets`, on `localhost` port 5433 (or the next free port).
- Windows services: `pos-system-for-tavuzi-gadgets-db` (PostgreSQL) and `pos-system-for-tavuzi-gadgets` (the app). Both start with the PC.
- The app listens on port 8080 (or the next free port); phones and tablets on the same Wi-Fi
  can open `http://<pc-address>:<port>/`.

## Remote access (the owner's phone, from anywhere)

The installer includes `cloudflared` (Cloudflare Tunnel) in `tools\`, but it does nothing until
it is set up, once:

1. The shop needs a domain (e.g. `shop.co.ke`) added to a free Cloudflare account.
2. In Cloudflare: **Zero Trust → Networks → Tunnels → Create a tunnel** (Cloudflared). Add a
   public hostname (e.g. `pos.shop.co.ke`) pointing to `HTTP localhost:<port>` (the app's port).
3. On the PC: Start menu → **Set up remote access (POS System for Tavuzi Gadgets)** → paste the install command
   or token Cloudflare shows. It runs as the `Cloudflared` Windows service and starts with the PC.
   Run it again to change the token; `remote-access.ps1 -Remove` switches it off.

Nothing is opened on the router: the tunnel connects out to Cloudflare. The same https address
is what M-Pesa, SMS and social media callbacks need. Uninstalling the app removes the tunnel.

## Changing a setting

Edit `application.properties` as administrator (Notepad → Run as administrator), save, then
restart the PC or the `pos-system-for-tavuzi-gadgets` service (Services app → right-click → Restart).

## Upgrading

Run the newer setup file on the PC. The database, passwords and settings are kept; new
settings from `.env.example` are added with their example values. Before the new version
starts, setup backs up the database to `backups\before-upgrade-<date>.dump` (newest 5 kept);
if that backup fails, setup stops and the database is left untouched.

## Restoring a backup

In PowerShell as administrator (replace the file name and the port/password from `install.json`):

```powershell
Stop-Service pos-system-for-tavuzi-gadgets
$env:PGPASSWORD = '<dbPassword from install.json>'
& 'C:\Program Files\POS System for Tavuzi Gadgets\pgsql\bin\pg_restore.exe' -h localhost -p 5433 -U pos_system_for_tavuzi_gadgets -d pos_system_for_tavuzi_gadgets --clean --if-exists 'C:\ProgramData\pos-system-for-tavuzi-gadgets\backups\<file>.dump'
Start-Service pos-system-for-tavuzi-gadgets
```

## Uninstalling

Settings → Apps → POS System for Tavuzi Gadgets → Uninstall. The data in `C:\ProgramData\pos-system-for-tavuzi-gadgets` is kept on
purpose; delete that folder by hand only if the records are truly not needed.
