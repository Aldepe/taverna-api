# Shared by the other scripts. It works with the PowerShell that comes with Windows (5.1),
# which misreads accents in files like this one: only plain letters here.

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
Set-StrictMode -Version Latest

$ApiRepo = Split-Path -Parent $PSScriptRoot
$WebRepo = if ($env:TAVERNA_WEB_REPO) { $env:TAVERNA_WEB_REPO } else { Join-Path (Split-Path -Parent $ApiRepo) 'taverna-web' }

# What has to survive an update lives here: outside the repositories, and outside OneDrive.
$TavernaHome = if ($env:TAVERNA_HOME) { $env:TAVERNA_HOME } else { Join-Path $env:USERPROFILE 'Taverna' }
$Instance = if ($env:TAVERNA_INSTANCE) { $env:TAVERNA_INSTANCE } else { 'taverna' }

$AppDir = Join-Path $TavernaHome 'app'
$ConfigDir = Join-Path $TavernaHome 'config'
$LogDir = Join-Path $TavernaHome 'logs'
$LogFile = Join-Path $LogDir 'taverna.log'
$PidFile = Join-Path $TavernaHome 'taverna.pid'
$SettingsFile = Join-Path $ConfigDir 'settings.txt'
$PasswordFile = Join-Path $ConfigDir 'db-password.txt'

$DockerTimeout = 120
$StartTimeout = 90

function Write-Step([string]$Text) { Write-Host "- $Text" }

# Runs a script and explains what went wrong without a wall of red text.
function Invoke-Main([scriptblock]$Main) {
    try {
        & $Main
        exit 0
    } catch {
        Write-Host ''
        Write-Host $_.Exception.Message -ForegroundColor Red
        exit 1
    }
}

# Sets variables only while something runs. Left behind, they would point development at the real data.
function Use-Environment([hashtable]$Variables, [scriptblock]$Action) {
    foreach ($name in $Variables.Keys) { Set-Item "env:$name" $Variables[$name] }
    try { & $Action } finally { foreach ($name in $Variables.Keys) { Remove-Item "env:$name" } }
}

function Get-Settings {
    New-Item -ItemType Directory -Force $ConfigDir, $LogDir | Out-Null
    if (-not (Test-Path $SettingsFile)) {
        Set-Content $SettingsFile -Encoding ascii -Value @'
# Settings of Taverna. Stop it and start it again after a change.

# On this PC it opens at http://localhost:8100
PORT=8100

# The database. Only this PC can reach it.
DB_PORT=5440

# With true, other devices in your network can open Taverna.
LOCAL_NETWORK=false
'@
    }
    $settings = @{ PORT = '8100'; DB_PORT = '5440'; LOCAL_NETWORK = 'false' }
    foreach ($line in Get-Content $SettingsFile) {
        if ($line -match '^\s*([A-Z_]+)\s*=\s*(.*?)\s*$') { $settings[$Matches[1]] = $Matches[2] }
    }
    foreach ($name in 'PORT', 'DB_PORT') {
        $port = 0
        if (-not [int]::TryParse($settings[$name], [ref]$port) -or $port -lt 1024 -or $port -gt 65535) {
            throw "$name has to be a number between 1024 and 65535. It is '$($settings[$name])' in $SettingsFile"
        }
    }
    return $settings
}

function Get-Java {
    $found = @()
    if ($env:JAVA_HOME) { $found += Join-Path $env:JAVA_HOME 'bin\java.exe' }
    $onPath = Get-Command java.exe -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($onPath) { $found += $onPath.Source }
    foreach ($java in $found) {
        if (-not (Test-Path $java)) { continue }
        $version = & $java --version | Select-Object -First 1
        if ($version -match '^\S+ (\d+)' -and [int]$Matches[1] -ge 21) { return $java }
    }
    throw 'Taverna needs Java 21 or newer. Install it from https://adoptium.net and try again.'
}

function Assert-PortFree([int]$Port, [string]$Setting) {
    $connection = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $connection) { return }
    $owner = Get-Process -Id $connection.OwningProcess -ErrorAction SilentlyContinue
    $name = if (-not $owner) { 'another program' } elseif ($owner.ProcessName -match 'docker|wslrelay') { 'a Docker container' } else { $owner.ProcessName }
    throw "Port $Port is already used by $name. Close it, or change $Setting in $SettingsFile"
}

# --- Docker and the database

function Test-Docker {
    cmd /c 'docker info >nul 2>&1'
    return $LASTEXITCODE -eq 0
}

function Start-Docker {
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        throw 'Taverna keeps its data in Docker. Install Docker Desktop from https://www.docker.com and try again.'
    }
    if (Test-Docker) { return }
    Write-Step 'Opening Docker Desktop, which can take a minute'
    cmd /c 'docker desktop start >nul 2>&1'
    $deadline = (Get-Date).AddSeconds($DockerTimeout)
    while (-not (Test-Docker)) {
        if ((Get-Date) -gt $deadline) {
            throw 'Docker Desktop did not start. Open it yourself, wait until it says it is running, and try again.'
        }
        Start-Sleep -Seconds 2
    }
}

function Invoke-Compose([hashtable]$Settings, [string[]]$Arguments) {
    Use-Environment @{ TAVERNA_DB_PORT = $Settings.DB_PORT; TAVERNA_DB_PASSWORD_FILE = $PasswordFile } {
        docker compose --progress quiet --project-name $Instance --file (Join-Path $ApiRepo 'compose.prod.yaml') @Arguments
        if ($LASTEXITCODE -ne 0) { throw "Docker could not do this: docker compose $($Arguments -join ' ')" }
    }
}

function Start-Database([hashtable]$Settings) {
    $lostPassword = $false
    if (-not (Test-Path $PasswordFile)) {
        $lostPassword = [bool](docker volume ls --quiet --filter "name=^$($Instance)_data$")
        $bytes = New-Object byte[] 32
        $random = [Security.Cryptography.RandomNumberGenerator]::Create()
        $random.GetBytes($bytes)
        [IO.File]::WriteAllText($PasswordFile, ([Convert]::ToBase64String($bytes) -replace '[^A-Za-z0-9]', ''))
    }
    $running = docker ps --quiet --filter "label=com.docker.compose.project=$Instance"
    if (-not $running) { Assert-PortFree $Settings.DB_PORT 'DB_PORT' }
    Invoke-Compose $Settings @('up', '--detach', '--wait', '--wait-timeout', '60')
    if ($lostPassword) {
        # Inside the container no password is needed, so a lost one is replaced instead of losing the data.
        Write-Step 'The password of the database was missing: setting a new one'
        $container = docker ps --quiet --filter "label=com.docker.compose.project=$Instance"
        "alter user taverna password '$(Get-Content $PasswordFile)'" | docker exec --interactive $container psql --quiet --username taverna --dbname taverna
        if ($LASTEXITCODE -ne 0) { throw 'The new password of the database could not be set.' }
    }
}

function Stop-Database([hashtable]$Settings) {
    if (Test-Docker) { Invoke-Compose $Settings @('stop') }
}

# --- The server

# The running server, or nothing.
function Get-Server {
    if (-not (Test-Path $PidFile)) { return $null }
    $id, $startTime = (Get-Content $PidFile) -split ' '
    $process = Get-Process -Id $id -ErrorAction SilentlyContinue
    # Windows reuses the numbers of closed programs, so the start time has to match as well.
    if ($process -and $process.StartTime.Ticks -eq [long]$startTime) { return $process }
    Remove-Item $PidFile
    return $null
}

function Start-Server([hashtable]$Settings) {
    $variables = @{
        SPRING_PROFILES_ACTIVE = 'prod'
        TAVERNA_PORT           = $Settings.PORT
        TAVERNA_ADDRESS        = if ($Settings.LOCAL_NETWORK -eq 'true') { '0.0.0.0' } else { '127.0.0.1' }
        TAVERNA_DB_PORT        = $Settings.DB_PORT
        TAVERNA_DB_PASSWORD    = Get-Content $PasswordFile
        TAVERNA_WEB_ROOT       = Join-Path $AppDir 'web'
        TAVERNA_LOG_DIR        = $LogDir
    }
    $java = Get-Java
    # Whoever opened this script may have turned Ctrl+C off, and the server would inherit it and never hear Stop-Server.
    $console = Add-Type -Namespace Taverna -Name ConsoleSetup -PassThru -MemberDefinition '[DllImport("kernel32.dll")] public static extern bool SetConsoleCtrlHandler(IntPtr handler, bool add);'
    $console::SetConsoleCtrlHandler([IntPtr]::Zero, $false) | Out-Null
    Use-Environment $variables {
        $process = Start-Process $java -ArgumentList '-Xmx512m', '-jar', "`"$(Join-Path $AppDir 'taverna-api.jar')`"" `
            -WorkingDirectory $TavernaHome -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput (Join-Path $LogDir 'console.log') -RedirectStandardError (Join-Path $LogDir 'console-errors.log')
        Set-Content $PidFile "$($process.Id) $($process.StartTime.Ticks)"
        $process
    }
}

function Wait-Server([Diagnostics.Process]$Process, [string]$Port) {
    $deadline = (Get-Date).AddSeconds($StartTimeout)
    while ((Get-Date) -lt $deadline) {
        if ($Process.HasExited) {
            $last = Get-Content (Join-Path $LogDir 'console.log'), (Join-Path $LogDir 'console-errors.log') | Where-Object { $_.Trim() } | Select-Object -Last 12
            throw "Taverna closed while it was starting. The end of its log says:`n`n$($last -join "`n")`n`nThe whole log is in $LogDir"
        }
        try {
            Invoke-WebRequest "http://127.0.0.1:$Port/actuator/health/readiness" -UseBasicParsing -TimeoutSec 3 | Out-Null
            return
        } catch {
            Start-Sleep -Milliseconds 500
        }
    }
    throw "Taverna did not finish starting in $StartTimeout seconds. Its log is $LogFile"
}

function Stop-Server {
    $process = Get-Server
    if (-not $process) { return }
    # Like pressing Ctrl+C in its window, so it can finish what it is saving.
    powershell -NoProfile -ExecutionPolicy RemoteSigned -File (Join-Path $PSScriptRoot 'send-ctrl-c.ps1') $process.Id
    if (-not $process.WaitForExit(30000)) {
        Write-Step 'It did not close in 30 seconds: closing it by force'
        Stop-Process -Id $process.Id -Force
    }
    Remove-Item $PidFile -ErrorAction SilentlyContinue
}

# --- Building and installing

function Get-Commit([string]$Repository) {
    if (-not (Get-Command git -ErrorAction SilentlyContinue)) { return 'unknown' }
    return (git -C $Repository rev-parse HEAD)
}

function Get-CodeVersion { "taverna-api $(Get-Commit $ApiRepo)`ntaverna-web $(Get-Commit $WebRepo)" }

function Assert-SameContract {
    $offered, $expected = (Join-Path $ApiRepo 'docs\openapi.json'), (Join-Path $WebRepo 'contract\openapi.json') |
        ForEach-Object { (Get-Content $_ -Raw) -replace "`r`n", "`n" }
    if ($offered -ne $expected) {
        throw "The web was made for another version of the API, so they would not understand each other.`nIn $WebRepo, run: npm run api:update"
    }
}

function Start-Build([string]$Name, [string]$Directory, [string]$Command) {
    $log = Join-Path $LogDir "build-$Name.log"
    $process = Start-Process cmd.exe -ArgumentList '/c', "$Command > `"$log`" 2>&1" -WorkingDirectory $Directory -WindowStyle Hidden -PassThru
    $null = $process.Handle # Without this, Windows PowerShell forgets the exit code.
    return @{ Name = $Name; Process = $process; Log = $log }
}

# Builds both repositories and installs the result. What was installed stays until the new one is complete.
function Install-Taverna {
    if (Get-Server) { throw 'Taverna is running. Stop it before updating it.' }
    if (-not (Test-Path (Join-Path $WebRepo 'package.json'))) {
        throw "The web is not in $WebRepo. Put taverna-web next to taverna-api, or set TAVERNA_WEB_REPO."
    }
    if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) { throw 'Building the web needs Node.js 24. Install it from https://nodejs.org and try again.' }
    Get-Java | Out-Null
    Assert-SameContract

    Write-Step 'Building the server and the web, which can take a minute or two'
    $packages = Join-Path $WebRepo 'node_modules\.package-lock.json'
    $upToDate = (Test-Path $packages) -and (Get-Item $packages).LastWriteTime -ge (Get-Item (Join-Path $WebRepo 'package-lock.json')).LastWriteTime
    $webCommand = if ($upToDate) { 'npm run build' } else { 'npm ci && npm run build' }
    $builds = (Start-Build 'server' $ApiRepo '.\mvnw.cmd -B -q -DskipTests package'), (Start-Build 'web' $WebRepo $webCommand)
    foreach ($build in $builds) { $build.Process.WaitForExit() }
    foreach ($build in $builds) {
        if ($build.Process.ExitCode -ne 0) {
            throw "The $($build.Name) could not be built. The end of its log says:`n`n$((Get-Content $build.Log -Tail 15) -join "`n")`n`nThe whole log is $($build.Log)"
        }
    }

    $new = Join-Path $TavernaHome 'app-new'
    if (Test-Path $new) { Remove-Item $new -Recurse -Force }
    New-Item -ItemType Directory $new | Out-Null
    Copy-Item (Join-Path $ApiRepo 'target\taverna-api.jar') $new
    Copy-Item (Join-Path $WebRepo 'dist\taverna-web\browser') (Join-Path $new 'web') -Recurse
    Set-Content (Join-Path $new 'version.txt') (Get-CodeVersion)
    if (Test-Path $AppDir) { Remove-Item $AppDir -Recurse -Force }
    Rename-Item $new 'app'
}
