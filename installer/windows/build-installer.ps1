# Builds the Windows installer (.exe) for POS System for Tavuzi Gadgets on this PC. Written by BS Codes.
#
# BS Codes runs this from the Build tab ("Build Windows installer"); you can also
# run it yourself from the project folder:
#   powershell -ExecutionPolicy Bypass -File installer\windows\build-installer.ps1 -AppVersion 1.0.1
#
# It:
#   1. builds the web app (src/frontend, if there is one) and the Spring Boot jar
#   2. adds a private Java runtime (jlink), PostgreSQL, WinSW (runs the app as a service)
#      and cloudflared (remote access from a phone, set up later with remote-access.ps1)
#   3. makes one setup file with Inno Setup (installer.iss) in installer\windows\Output
# PostgreSQL and WinSW are downloaded once and kept in the cache folder, so later
# builds work offline and take a few minutes.
#
# Needs on this PC: JDK 21 (with jmods), Maven, Node.js (for a web app) and Inno Setup 6.
param(
    [string]$AppVersion = '1.0.0',
    [string]$CacheDir = "$env:LOCALAPPDATA\BSCodes\installer-cache"
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

# Keep the PostgreSQL MAJOR version (17) fixed for a client: a new major
# version cannot open the old database files without pg_upgrade.
$PostgresZip = 'https://get.enterprisedb.com/postgresql/postgresql-17.6-1-windows-x64-binaries.zip'
$WinswExe = 'https://github.com/winsw/winsw/releases/download/v2.12.0/WinSW-x64.exe'
# Cloudflare Tunnel, for remote access from the owner's phone (remote-access.ps1).
$CloudflaredExe = 'https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe'

$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = (Resolve-Path (Join-Path $here '..\..')).Path
Set-Location $root

function Step([string]$text) { Write-Output "== $text" }

function Require([string]$command, [string]$hint) {
    if (-not (Get-Command $command -ErrorAction SilentlyContinue)) {
        throw "$command was not found. $hint"
    }
}

function Find-InnoSetup {
    $candidates = @(
        "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
        "$env:ProgramFiles\Inno Setup 6\ISCC.exe",
        "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe"
    )
    foreach ($candidate in $candidates) { if (Test-Path $candidate) { return $candidate } }
    $onPath = Get-Command ISCC.exe -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }
    throw 'Inno Setup 6 was not found. Install it: winget install -e --id JRSoftware.InnoSetup (or https://jrsoftware.org/isdl.php)'
}

# The JDK folder that has jmods (jlink needs them). Asks java itself, because
# "java" on PATH is often a shortcut folder (Oracle's javapath) without them.
function Find-JavaHome {
    if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\jmods")) { return $env:JAVA_HOME }
    # java prints its settings on stderr; in Windows PowerShell 5, reading
    # stderr while ErrorActionPreference is Stop would count as a failure.
    $ErrorActionPreference = 'Continue'
    $settings = & java -XshowSettings:properties -version 2>&1 | Out-String
    $ErrorActionPreference = 'Stop'
    $match = [regex]::Match($settings, 'java\.home = (.+)')
    if ($match.Success) {
        $javaHome = $match.Groups[1].Value.Trim()
        if (Test-Path "$javaHome\jmods") { return $javaHome }
    }
    throw 'No full JDK 21 found (jlink needs its jmods folder). Install it: winget install -e --id EclipseAdoptium.Temurin.21.JDK'
}

# Downloads a file into the cache once (curl.exe is part of Windows 10 and 11).
function Get-Cached([string]$url, [string]$what) {
    New-Item -ItemType Directory -Force $CacheDir | Out-Null
    $file = Join-Path $CacheDir (Split-Path $url -Leaf)
    if (-not (Test-Path $file)) {
        # Write-Host, not Step: anything written to the output inside a function becomes part
        # of its return value (the caller would get this text as well as the file path).
        Write-Host "== Downloading $what (only the first time)"
        & curl.exe -L --fail --silent --show-error -o "$file.part" $url
        if ($LASTEXITCODE -ne 0) { throw "Downloading $what failed: $url" }
        Move-Item -Force "$file.part" $file
    }
    return $file
}

# Copies a folder quickly. robocopy's exit codes 0-7 mean success.
function Copy-Folder([string]$from, [string]$to) {
    & robocopy.exe $from $to /E /NFL /NDL /NJH /NJS /NP | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Copying $from failed (robocopy $LASTEXITCODE)" }
    $global:LASTEXITCODE = 0
}

Require 'java' 'Install JDK 21: winget install -e --id EclipseAdoptium.Temurin.21.JDK'
Require 'mvn' 'Install Maven (Build tab -> check toolchains shows the command).'
$iscc = Find-InnoSetup
$env:JAVA_HOME = Find-JavaHome

$build = Join-Path $here 'build'
if (Test-Path $build) { Remove-Item -Recurse -Force $build }
New-Item -ItemType Directory -Force "$build\app" | Out-Null

if (Test-Path 'src\frontend\package.json') {
    Require 'npm' 'Install Node.js: winget install -e --id OpenJS.NodeJS.LTS'
    Step 'Building the web app'
    Push-Location 'src\frontend'
    & npm.cmd ci --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw 'npm ci failed' }
    & npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw 'npm run build failed' }
    Pop-Location
}

Step 'Building the app (mvn package)'
& mvn.cmd -B -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw 'mvn package failed' }
$jar = Get-ChildItem 'target\*.jar' | Where-Object { $_.Name -notlike '*-plain.jar' } | Select-Object -First 1
if (-not $jar) { throw 'No jar in target\ - did mvn package work?' }
Copy-Item $jar.FullName "$build\app\app.jar"
if (Test-Path '.env.example') { Copy-Item '.env.example' "$build\settings-example.env" }
else { New-Item -ItemType File "$build\settings-example.env" | Out-Null }

Step 'Making a private Java runtime (jlink)'
& "$env:JAVA_HOME\bin\jlink.exe" --module-path "$env:JAVA_HOME\jmods" --add-modules ALL-MODULE-PATH `
    --strip-debug --no-header-files --no-man-pages --compress=zip-6 --output "$build\java"
if ($LASTEXITCODE -ne 0) { throw 'jlink failed' }

# PostgreSQL server and tools only (no pgAdmin, StackBuilder or docs), unpacked once into the cache.
$pgZip = Get-Cached $PostgresZip 'PostgreSQL 17 (about 300 MB)'
$pgDir = Join-Path $CacheDir ([IO.Path]::GetFileNameWithoutExtension($pgZip))
if (-not (Test-Path "$pgDir\pgsql\bin\postgres.exe")) {
    Step 'Unpacking PostgreSQL (only the first time)'
    if (Test-Path $pgDir) { Remove-Item -Recurse -Force $pgDir }
    New-Item -ItemType Directory -Force $pgDir | Out-Null
    & tar.exe -xf $pgZip -C $pgDir
    if ($LASTEXITCODE -ne 0) { throw 'Unpacking PostgreSQL failed' }
    foreach ($extra in 'pgAdmin 4', 'StackBuilder', 'doc', 'include', 'symbols') {
        Remove-Item -Recurse -Force "$pgDir\pgsql\$extra" -ErrorAction SilentlyContinue
    }
}
Step 'Adding PostgreSQL'
Copy-Folder "$pgDir\pgsql" "$build\pgsql"

$winsw = Get-Cached $WinswExe 'WinSW (the service runner)'
Copy-Item $winsw "$build\app\service.exe"

# Delete the cached copy to pick up a newer cloudflared on the next build.
$tunnel = Get-Cached $CloudflaredExe 'cloudflared (remote access)'
New-Item -ItemType Directory -Force "$build\tools" | Out-Null
Copy-Item $tunnel "$build\tools\cloudflared.exe"

Step "Making the setup file with Inno Setup (version $AppVersion)"
& $iscc /Qp "/DAppVersion=$AppVersion" (Join-Path $here 'installer.iss')
if ($LASTEXITCODE -ne 0) { throw 'Inno Setup failed' }

$exe = Get-ChildItem (Join-Path $here 'Output\*.exe') | Sort-Object LastWriteTime -Descending | Select-Object -First 1
# BS Codes reads this line to show the result on the Build tab.
Write-Output "INSTALLER: $($exe.Name) ($($exe.Length) bytes)"
