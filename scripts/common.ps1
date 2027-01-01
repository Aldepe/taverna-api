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
$AppBeforeDir = Join-Path $TavernaHome 'app-before'
$ConfigDir = Join-Path $TavernaHome 'config'
$LogDir = Join-Path $TavernaHome 'logs'
$ImagesDir = Join-Path $TavernaHome 'images'
$LogFile = Join-Path $LogDir 'taverna.log'
$PidFile = Join-Path $TavernaHome 'taverna.pid'
$SettingsFile = Join-Path $ConfigDir 'settings.txt'
$PasswordFile = Join-Path $ConfigDir 'db-password.txt'
$MailPasswordFile = Join-Path $ConfigDir 'mail-password.txt'
$ControlSecretFile = Join-Path $ConfigDir 'control-secret.txt'
$CopiesDir = Join-Path $TavernaHome 'copies'
# It is there while Taverna should be open. If it is there and nobody answers, something has gone wrong.
$OpenFile = Join-Path $TavernaHome 'open.txt'
$DockerTimeout = 120
# Usually it takes fifteen seconds, but in a PC that is busy with something else it can be ten times more. If it breaks, it is
# known at once. The tests can have even more patience.
$StartTimeout = if ($env:TAVERNA_PATIENCE) { [int]$env:TAVERNA_PATIENCE } else { 240 }

function Write-Step([string]$Text) { Write-Host "- $Text" }

function Write-Hint([string]$Text) { Write-Host $Text -ForegroundColor Yellow }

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

# Opening, closing and going back cannot happen at the same time, and Windows can want to open it when somebody closes it.
function Invoke-Alone([scriptblock]$Action) {
    $turn = New-Object Threading.Mutex $false, "Local\Taverna-$Instance"
    try { $isMine = $turn.WaitOne(0) } catch [Threading.AbandonedMutexException] { $isMine = $true }
    if (-not $isMine) { throw 'Another window is opening or closing Taverna. Wait until it finishes, and try again.' }
    try { & $Action } finally { $turn.ReleaseMutex() }
}

# A text that nobody can guess.
function New-Secret {
    $bytes = New-Object byte[] 32
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

# Sets variables only while something runs. Left behind, they would point development at the real data.
function Use-Environment([hashtable]$Variables, [scriptblock]$Action) {
    foreach ($name in $Variables.Keys) { Set-Item "env:$name" $Variables[$name] }
    try { & $Action } finally { foreach ($name in $Variables.Keys) { Remove-Item "env:$name" -ErrorAction Ignore } }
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

# With true, people can come in from the Internet. internet.bat prepares what it needs and changes it here.
INTERNET=false

# With true, other devices in your network can open Taverna without going through the Internet.
LOCAL_NETWORK=false

# The address of the links that Taverna sends. When it is empty, Taverna knows it by itself.
# Only needed if the players come in through another one, such as a domain of your own: https://taverna.example.com
PUBLIC_ADDRESS=

# Where the copies go, besides this PC. Empty means nowhere else. It can be a folder that goes to the cloud, or another
# disk: D:\Taverna
COPIES_AWAY=

# With true, Windows looks every minute at whether Taverna still answers, and opens it again if it has closed by itself.
WATCH=true

# The account that sends the messages. When MAIL_HOST is empty, Taverna does not send any. mail.bat changes it.
MAIL_HOST=
MAIL_PORT=587
MAIL_USER=
MAIL_FROM=
'@
    }
    $settings = @{
        PORT = '8100'; DB_PORT = '5440'; INTERNET = 'false'; LOCAL_NETWORK = 'false'; PUBLIC_ADDRESS = ''
        MAIL_HOST = ''; MAIL_PORT = '587'; MAIL_USER = ''; MAIL_FROM = ''; COPIES_AWAY = ''; WATCH = 'true'
    }
    foreach ($line in Get-Content $SettingsFile -Encoding utf8) {
        if ($line -match '^\s*([A-Z_]+)\s*=\s*(.*?)\s*$') { $settings[$Matches[1]] = $Matches[2] }
    }
    foreach ($name in 'PORT', 'DB_PORT') {
        $port = 0
        if (-not [int]::TryParse($settings[$name], [ref]$port) -or $port -lt 1024 -or $port -gt 65535) {
            throw "$name has to be a number between 1024 and 65535. It is '$($settings[$name])' in $SettingsFile"
        }
    }
    if ($settings.PUBLIC_ADDRESS -and $settings.PUBLIC_ADDRESS -notmatch '^https?://[^/\s]+/?$') {
        throw "PUBLIC_ADDRESS has to look like http://my-pc:8100. It is '$($settings.PUBLIC_ADDRESS)' in $SettingsFile"
    }
    if ($settings.COPIES_AWAY -and -not [IO.Path]::IsPathRooted($settings.COPIES_AWAY)) {
        throw "COPIES_AWAY has to be a whole folder, such as D:\Taverna. It is '$($settings.COPIES_AWAY)' in $SettingsFile"
    }
    return $settings
}

function Set-Setting([string]$Name, [string]$Value) {
    $lines = @(Get-Content $SettingsFile -Encoding utf8)
    $found = $false
    $lines = @(foreach ($line in $lines) { if ($line -match "^\s*$Name\s*=") { "$Name=$Value"; $found = $true } else { $line } })
    if (-not $found) { $lines += "$Name=$Value" }
    Set-Content $SettingsFile -Encoding utf8 -Value $lines
}

# The address of this PC in its network, or nothing when it is not connected to any.
function Get-NetworkAddress {
    Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway } | ForEach-Object { $_.IPv4Address.IPAddress } | Select-Object -First 1
}

# Where the links of the messages and of the invitations lead.
function Get-PublicAddress([hashtable]$Settings) {
    if ($Settings.PUBLIC_ADDRESS) { return $Settings.PUBLIC_ADDRESS }
    if ($Settings.INTERNET -eq 'true') {
        $address = Get-InternetAddress
        if ($address) { return $address }
    }
    $name = if ($Settings.LOCAL_NETWORK -eq 'true') { Get-NetworkAddress }
    if (-not $name) { $name = 'localhost' }
    return "http://${name}:$($Settings.PORT)"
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

# --- The Internet. Tailscale gives this PC an address with encryption, and brings here whoever opens it.

function Get-Tailscale {
    if ($env:TAVERNA_TAILSCALE) { return $env:TAVERNA_TAILSCALE }
    $usual = Join-Path $env:ProgramFiles 'Tailscale\tailscale.exe'
    if (Test-Path $usual) { return $usual }
    $onPath = Get-Command tailscale.exe -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($onPath) { return $onPath.Source }
    return $null
}

# What Tailscale knows about this PC: whether somebody has signed in, its name, and whether it can be on the Internet.
function Get-Tailnet {
    $tailnet = @{ SignedIn = $false; Name = ''; Allowed = $false }
    if (-not (Get-Tailscale)) { return $tailnet }
    $answer = (cmd /c "`"$(Get-Tailscale)`" status --json 2>nul") -join "`n"
    if (-not $answer) { return $tailnet }
    $state = $answer | ConvertFrom-Json
    $tailnet.SignedIn = $state.BackendState -eq 'Running'
    if ($tailnet.SignedIn) {
        $tailnet.Name = $state.Self.DNSName.TrimEnd('.')
        $can = $state.Self.PSObject.Properties['CapMap']
        $tailnet.Allowed = [bool]($can -and $can.Value -and $can.Value.PSObject.Properties['funnel'])
    }
    return $tailnet
}

# The address that anybody can open, or nothing when Tailscale is not ready.
function Get-InternetAddress {
    $tailnet = Get-Tailnet
    if ($tailnet.SignedIn -and $tailnet.Allowed) { return "https://$($tailnet.Name)" }
    return $null
}

# It goes on being open until it is closed, also if Tailscale updates itself in the middle of a game.
function Open-Internet([int]$Port) {
    cmd /c "`"$(Get-Tailscale)`" funnel --bg --yes http://127.0.0.1:$Port >nul 2>&1"
    if ($LASTEXITCODE -ne 0) { throw 'Tailscale could not open the address.' }
}

function Close-Internet {
    if (Get-Tailscale) { cmd /c "`"$(Get-Tailscale)`" funnel --https=443 off >nul 2>&1" }
}

# Where everybody else finds a name, or nothing. Windows sends the names of Tailscale to Tailscale, whatever server they
# are asked to, and in this PC they lead to this PC. So this one is asked on a web page.
function Get-PublicPlace([string]$Name) {
    $page = (curl.exe --silent --max-time 10 --header 'accept: application/dns-json' "https://1.1.1.1/dns-query?name=$Name&type=A") -join ''
    return [regex]::Match($page, '"data"\s*:\s*"(\d+\.\d+\.\d+\.\d+)"').Groups[1].Value
}

# Goes out to the Internet and comes back, as anybody else would.
function Test-FromOutside([string]$Address) {
    $name = ([uri]$Address).Host
    $place = Get-PublicPlace $name
    if (-not $place) { return $false }
    $answer = curl.exe --silent --max-time 20 --resolve "${name}:443:$place" "$Address/api/v1/status"
    return ($answer -join '') -match '"version"'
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
        [IO.File]::WriteAllText($PasswordFile, ((New-Secret) -replace '[^A-Za-z0-9]', ''))
    }
    $running = docker ps --quiet --filter "label=com.docker.compose.project=$Instance"
    if (-not $running) { Assert-PortFree $Settings.DB_PORT 'DB_PORT' }
    Invoke-Compose $Settings @('up', '--detach', '--wait', '--wait-timeout', '60')
    if ($lostPassword) { Write-Step 'The password of the database was missing: setting a new one' }
    Protect-Database
}

# The server works as somebody who can only touch its own database. The one who can do everything, also outside it, has no
# password, so nobody comes in as them from out of the container. Inside no password is needed, and that is how a lost one
# is replaced instead of losing the data.
function Protect-Database {
    $container = docker ps --quiet --filter "label=com.docker.compose.project=$Instance"
    @"
do `$`$
declare thing record;
begin
    if not exists (select from pg_roles where rolname = 'taverna_server') then create role taverna_server login; end if;
    alter role taverna_server password '$(Get-Content $PasswordFile)';
    alter role taverna password null;
    alter database taverna owner to taverna_server;
    alter schema public owner to taverna_server;
    for thing in select relkind, oid::regclass as name from pg_class where relnamespace = 'public'::regnamespace and relkind in ('r', 'v', 'S') and pg_get_userbyid(relowner) <> 'taverna_server' order by relkind = 'S' loop
        begin
            execute format('alter %s %s owner to taverna_server', case thing.relkind when 'v' then 'view' when 'S' then 'sequence' else 'table' end, thing.name);
        exception when feature_not_supported then null; -- The sequence of a column goes with its table.
        end;
    end loop;
    for thing in select cfgname as name from pg_ts_config where cfgnamespace = 'public'::regnamespace and pg_get_userbyid(cfgowner) <> 'taverna_server' loop
        execute format('alter text search configuration public.%I owner to taverna_server', thing.name);
    end loop;
end `$`$;
"@ | docker exec --interactive $container psql --quiet --set ON_ERROR_STOP=1 --username taverna --dbname taverna
    if ($LASTEXITCODE -ne 0) { throw 'The database could not be prepared for the server.' }
}

function Stop-Database([hashtable]$Settings) {
    if (Test-Docker) { Invoke-Compose $Settings @('stop') }
}

# --- The mail

# Windows encrypts the password, and only this user can read it, in this PC. Nothing when there is none to read.
function Get-MailPassword {
    if (-not (Test-Path $MailPasswordFile)) { return $null }
    try { return Get-Content $MailPasswordFile | ConvertTo-SecureString } catch { return $null }
}

# The password never travels without encryption, except to a mail server that is in this same PC.
function Test-MailEncrypted([string]$MailHost) { $MailHost -notin 'localhost', '127.0.0.1' }

function Send-TestMessage([hashtable]$Mail) {
    # The PowerShell that comes with Windows can still offer versions of TLS that nobody accepts any more.
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $client = New-Object Net.Mail.SmtpClient $Mail.Host, ([int]$Mail.Port)
    try {
        $client.EnableSsl = Test-MailEncrypted $Mail.Host
        $client.Timeout = 20000
        $client.Credentials = New-Object Net.NetworkCredential $Mail.User, $Mail.Password
        $client.Send($Mail.From, $Mail.From, 'Taverna ya puede enviar mensajes', 'Es una prueba. No hay que hacer nada.')
    } finally {
        $client.Dispose()
    }
}

function Save-Mail([hashtable]$Mail) {
    $Mail.Password | ConvertFrom-SecureString | Set-Content $MailPasswordFile -Encoding ascii
    Set-Setting MAIL_PORT $Mail.Port
    Set-Setting MAIL_USER $Mail.User
    Set-Setting MAIL_FROM $Mail.From
    Set-Setting MAIL_HOST $Mail.Host
}

function Read-Answer([string]$Question, [string]$Usual) {
    if ($Usual) { $Question = "$Question [$Usual]" }
    while ($true) {
        $answer = Read-Host $Question
        if ($null -eq $answer) { throw 'This needs somebody to answer. Open it with a double click.' }
        if ($answer.Trim()) { return $answer.Trim() }
        if ($Usual) { return $Usual }
    }
}

# What was answered the last time only has to be accepted with Enter, except for the password.
function Read-MailAccount([hashtable]$Last) {
    while ($true) {
        $from = Read-Answer 'Address that will send the messages' $Last.From
        if ($from -match '@(outlook|hotmail|live|msn)\.(com?\.)?[a-z]{2,3}$') {
            Write-Hint 'The personal accounts of Outlook no longer let programs send messages with a password. Another one is needed.'
        } elseif ($from -match '^[^@\s]+@[^@\s]+\.[^@\s]+$') {
            break
        } else {
            Write-Hint 'That is not an email address.'
        }
    }
    $gmail = $from -match '@(gmail|googlemail)\.com$'
    if ($gmail) {
        Write-Host 'Gmail needs an app password, which is not the one you use every day. It is created here:'
        Write-Host '  https://myaccount.google.com/apppasswords'
        Write-Host 'If that page says that it is not available, turn on the verification in two steps first.'
        $mail = @{ From = $from; Host = 'smtp.gmail.com'; Port = '587'; User = $from }
    } else {
        $sameAddress = $from -eq $Last.From
        $mail = @{ From = $from }
        $mail.Host = Read-Answer 'Mail server' $(if ($sameAddress) { $Last.Host } else { "smtp.$(($from -split '@')[1])" })
        $mail.Port = Read-Answer 'Port' '587'
        while ($mail.Port -notmatch '^\d+$' -or $mail.Port -eq '465') {
            Write-Hint 'It has to be the port that uses STARTTLS, which is nearly always 587.'
            $mail.Port = Read-Answer 'Port' '587'
        }
        $mail.User = Read-Answer 'Name of the user' $(if ($sameAddress) { $Last.User } else { $from })
    }
    $mail.Password = Read-Host "$(if ($gmail) { 'App password' } else { 'Password' }) (it is not shown while you write it)" -AsSecureString
    if ($gmail) {
        # Google shows it in groups of four letters.
        $plain = (New-Object Net.NetworkCredential '', $mail.Password).Password -replace '\s'
        $mail.Password = New-Object Security.SecureString
        foreach ($letter in $plain.ToCharArray()) { $mail.Password.AppendChar($letter) }
    }
    return $mail
}

# Whether Taverna sends messages. Without them, an invitation is enough to open an account.
function Test-Mail([hashtable]$Settings) {
    return [bool]($Settings.MAIL_HOST -and $Settings.MAIL_USER -and $Settings.MAIL_FROM -and (Get-MailPassword))
}

# Asks for the account that sends the messages, and saves it only after a message has really been sent.
function Request-Mail([hashtable]$Settings) {
    Write-Host ''
    Write-Host 'With an account that can send messages, everybody gets a link to open their account and to'
    Write-Host 'recover their password alone. A free one of Gmail is enough, and a new one only for this is'
    Write-Host 'better than your own.'
    Write-Host ''
    $mail = @{ From = $Settings.MAIL_FROM; Host = $Settings.MAIL_HOST; User = $Settings.MAIL_USER }
    while ($true) {
        $mail = Read-MailAccount $mail
        Write-Step "Sending a test message to $($mail.From)"
        try {
            Send-TestMessage $mail
            break
        } catch {
            $reason = $_.Exception
            while ($reason.InnerException) { $reason = $reason.InnerException }
            Write-Host ''
            Write-Host "It could not be sent, so nothing has been saved: $($reason.Message)" -ForegroundColor Red
            Write-Host 'Look at the answers and try again, or close this window to leave it for later.'
            Write-Host ''
        }
    }
    Save-Mail $mail
    Write-Step 'It has been sent, and the account is saved'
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

function Start-Server([hashtable]$Settings, [bool]$IsOpen) {
    $variables = @{
        SPRING_PROFILES_ACTIVE = 'prod'
        TAVERNA_PORT           = $Settings.PORT
        TAVERNA_ADDRESS        = if ($Settings.LOCAL_NETWORK -eq 'true') { '0.0.0.0' } else { '127.0.0.1' }
        TAVERNA_DB_PORT        = $Settings.DB_PORT
        # By its name in Spring, because the versions before this one do not have another for it.
        SPRING_DATASOURCE_USERNAME = 'taverna_server'
        TAVERNA_DB_PASSWORD    = Get-Content $PasswordFile
        TAVERNA_WEB_ROOT       = Join-Path $AppDir 'web'
        TAVERNA_LOG_DIR        = $LogDir
        TAVERNA_IMAGES_DIR     = $ImagesDir
        TAVERNA_CAMPAIGN_FILES_DIR = Join-Path $TavernaHome 'files'
        TAVERNA_PUBLIC_URL     = Get-PublicAddress $Settings
        TAVERNA_INTERNET       = "$IsOpen".ToLower()
        TAVERNA_COPY_SCRIPT    = Join-Path $PSScriptRoot 'copy.ps1'
        TAVERNA_COPIES_DIR     = $CopiesDir
        TAVERNA_COPIES_AWAY    = $Settings.COPIES_AWAY
        TAVERNA_NOTICE_SCRIPT  = Join-Path $PSScriptRoot 'notice.ps1'
        TAVERNA_CONTROL_SECRET = Get-ControlSecret
    }
    if (Test-Mail $Settings) {
        $variables += @{
            TAVERNA_MAIL_HOST      = $Settings.MAIL_HOST
            TAVERNA_MAIL_PORT      = $Settings.MAIL_PORT
            TAVERNA_MAIL_USER      = $Settings.MAIL_USER
            TAVERNA_MAIL_PASSWORD  = (New-Object Net.NetworkCredential '', (Get-MailPassword)).Password
            TAVERNA_MAIL_FROM      = $Settings.MAIL_FROM
            TAVERNA_MAIL_ENCRYPTED = "$(Test-MailEncrypted $Settings.MAIL_HOST)".ToLower()
        }
    }
    $java = Get-Java
    # Whoever opened this script may have turned Ctrl+C off, and the server would inherit it and never hear Stop-Server.
    $console = Add-Type -Namespace Taverna -Name ConsoleSetup -PassThru -MemberDefinition '[DllImport("kernel32.dll")] public static extern bool SetConsoleCtrlHandler(IntPtr handler, bool add);'
    $console::SetConsoleCtrlHandler([IntPtr]::Zero, $false) | Out-Null
    Use-Environment $variables {
        $process = Start-Process $java -ArgumentList '-Xmx512m', '-XX:+ExitOnOutOfMemoryError', "-XX:ErrorFile=`"$(Join-Path $LogDir 'crash-%p.log')`"", '-jar', "`"$(Join-Path $AppDir 'taverna-api.jar')`"" `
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

# What only the scripts can ask the server for. They show that they are in this PC with a text that is in its settings.
function Get-ControlSecret {
    if (-not (Test-Path $ControlSecretFile)) { [IO.File]::WriteAllText($ControlSecretFile, (New-Secret)) }
    return Get-Content $ControlSecretFile
}

# Nothing when the server does not answer, or when it is of a version that does not know about this.
function Invoke-Control([hashtable]$Settings, [string]$Method, [string]$Path, [hashtable]$Body) {
    $request = @{ Uri = "http://127.0.0.1:$($Settings.PORT)/api/v1/control/$Path"; Method = $Method; UseBasicParsing = $true; TimeoutSec = 10 }
    $request.Headers = @{ 'X-Taverna-Control' = Get-ControlSecret }
    if ($Body) { $request.ContentType = 'application/json'; $request.Body = ConvertTo-Json $Body }
    try { return Invoke-RestMethod @request } catch { return $null }
}

function Get-PeopleInside([hashtable]$Settings) {
    $answer = Invoke-Control $Settings GET 'people'
    if ($answer) { return @($answer.people) }
    return @()
}

function Test-KeyPressed {
    try {
        if ([Console]::KeyAvailable) { [Console]::ReadKey($true) | Out-Null; return $true }
    } catch { } # Without a window there are no keys.
    return $false
}

# Whoever is playing is told, and has a minute to finish what they were doing.
function Send-Farewell([hashtable]$Settings, [bool]$ComesBack) {
    # When there is only one, PowerShell would give the name and not a list.
    $people = @(Get-PeopleInside $Settings)
    if (-not $people) { return }
    $seconds = 60
    Invoke-Control $Settings POST 'closing' @{ seconds = $seconds; comesBack = $ComesBack } | Out-Null
    Write-Step "$($people -join ', ') $(if ($people.Count -eq 1) { 'is' } else { 'are' }) inside, and now they know that it closes in a minute. Press any key not to wait"
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline -and -not (Test-KeyPressed) -and (Get-PeopleInside $Settings)) { Start-Sleep -Milliseconds 500 }
}

# Opens everything in order: the database, the server and the door to the Internet. Nothing is left half open.
function Open-Taverna([hashtable]$Settings, [bool]$IsOpen) {
    try {
        Write-Step 'Starting the database'
        Start-Database $Settings
        Write-Step 'Starting the server'
        Wait-Server (Start-Server $Settings $IsOpen) $Settings.PORT
        if ($IsOpen) {
            Write-Step 'Opening it to the Internet'
            Open-Internet $Settings.PORT
        }
    } catch {
        Stop-Server
        Stop-Database $Settings
        throw
    }
}

# The other way round. The data stays.
function Close-Taverna([hashtable]$Settings, [bool]$ComesBack) {
    Remove-Item $OpenFile -ErrorAction SilentlyContinue
    if (Get-Server) { Send-Farewell $Settings $ComesBack }
    if ($Settings.INTERNET -eq 'true') {
        Write-Step 'Closing it to the Internet'
        Close-Internet
    }
    if (Get-Server) {
        Write-Step 'Stopping the server'
        Stop-Server
    }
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

# The command can be several, and the log needs what all of them say.
function Start-Build([string]$Name, [string]$Directory, [string]$Command) {
    $log = Join-Path $LogDir "build-$Name.log"
    $process = Start-Process cmd.exe -ArgumentList '/c', "($Command) > `"$log`" 2>&1" -WorkingDirectory $Directory -WindowStyle Hidden -PassThru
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
    # The one that there was stays, to be able to go back to it.
    if (Test-Path $AppBeforeDir) { Remove-Item $AppBeforeDir -Recurse -Force }
    if (Test-Path $AppDir) { Rename-Item $AppDir (Split-Path $AppBeforeDir -Leaf) }
    Rename-Item $new (Split-Path $AppDir -Leaf)
}
