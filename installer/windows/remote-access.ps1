# Sets up remote access for POS System for Tavuzi Gadgets: the owner can open the system on a
# phone from anywhere, at a fixed https address. Written by BS Codes.
#
# How: a free Cloudflare Tunnel. cloudflared (installed with the app, in tools\)
# runs as a Windows service and connects OUT to Cloudflare, so nothing has to be
# opened on the shop's router and it works on any internet (also Safaricom
# home internet). It starts with the PC.
#
# The owner makes the tunnel in the Cloudflare dashboard (the app's Remote access
# screen shows the steps) and pastes its token here. Run from the Start menu:
# "Set up remote access (POS System for Tavuzi Gadgets)". Running it again replaces the token.
#   powershell -ExecutionPolicy Bypass -File remote-access.ps1 [-Token <token>] [-Remove]
param(
  [string]$Token = '',
  [switch]$Remove
)
$ErrorActionPreference = 'Stop'

$Slug = 'pos-system-for-tavuzi-gadgets'
$AppName = 'POS System for Tavuzi Gadgets'
$Service = 'Cloudflared'
$cloudflared = Join-Path $PSScriptRoot 'tools\cloudflared.exe'

# Installing a Windows service needs administrator rights: ask for them (UAC).
$me = New-Object Security.Principal.WindowsPrincipal([Security.Principal.WindowsIdentity]::GetCurrent())
if (-not $me.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
  $again = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$PSCommandPath`"")
  if ($Token) { $again += @('-Token', $Token) }
  if ($Remove) { $again += '-Remove' }
  Start-Process -FilePath 'powershell.exe' -ArgumentList $again -Verb RunAs
  exit 0
}

function Finish([string]$text) {
  Write-Output ''
  Write-Output $text
  Read-Host 'Press Enter to close' | Out-Null
}

try {
  if (-not (Test-Path $cloudflared)) {
    throw "cloudflared.exe is missing ($cloudflared). Reinstall $AppName with a newer setup file."
  }

  $existing = Get-Service -Name $Service -ErrorAction SilentlyContinue
  if ($Remove) {
    if ($existing) {
      Stop-Service -Name $Service -Force -ErrorAction SilentlyContinue
      & $cloudflared service uninstall
    }
    Finish 'Remote access is switched off. The system still works in the shop.'
    exit 0
  }

  Write-Output "Remote access for $AppName"
  Write-Output '---------------------------------------------'
  Write-Output 'In Cloudflare: Zero Trust -> Networks -> Tunnels -> your tunnel.'
  Write-Output 'Copy the install command shown there and paste it below (or only the token).'
  Write-Output ''
  if (-not $Token) { $Token = Read-Host 'Paste here and press Enter' }

  # People paste the whole command ("cloudflared.exe service install eyJh..."):
  # the token is the last, long word of it.
  $words = @($Token.Trim() -split '\s+' | Where-Object { $_ -ne '' })
  if ($words.Count -gt 0) { $Token = $words[$words.Count - 1] }
  if ($Token -notmatch '^[A-Za-z0-9_=+/.\-]{50,}$') {
    throw 'That does not look like a tunnel token. Copy the install command from Cloudflare again.'
  }

  if ($existing) {
    Write-Output 'Replacing the existing tunnel...'
    Stop-Service -Name $Service -Force -ErrorAction SilentlyContinue
    & $cloudflared service uninstall
    Start-Sleep -Seconds 2
  }
  & $cloudflared service install $Token
  if ($LASTEXITCODE -ne 0) { throw "cloudflared could not install the service (exit code $LASTEXITCODE)." }
  Start-Service -Name $Service -ErrorAction SilentlyContinue

  # Open the app's Remote access screen to type the address and check it.
  $port = 8080
  $state = Join-Path $env:ProgramData "$Slug\config\install.json"
  if (Test-Path $state) { $port = (Get-Content -Path $state -Raw | ConvertFrom-Json).appPort }
  Start-Process "http://localhost:$port/settings/remote-access"
  Finish 'Remote access is on. In the system (just opened), type the shop''s address under Remote access and press Save and check.'
} catch {
  Finish "Remote access was NOT set up: $($_.Exception.Message)"
  exit 1
}
