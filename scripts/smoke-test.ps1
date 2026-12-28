# Checks that everything works together: it builds, starts, breaks and stops a separate copy of Taverna.
# The copy has its own ports and data, so the one you play with is not touched. It takes about a minute.
$env:TAVERNA_INSTANCE = 'taverna-smoke'
$env:TAVERNA_HOME = Join-Path ([IO.Path]::GetTempPath()) "taverna-smoke-$PID"
. (Join-Path $PSScriptRoot 'common.ps1')

$port, $dbPort = 8190, 5490
$clock = [Diagnostics.Stopwatch]::StartNew()

function Assert-That([string]$What, [bool]$IsTrue) {
    if (-not $IsTrue) { throw "FAILED: $What" }
    Write-Host ('{0,5:n1} s  ok  {1}' -f $clock.Elapsed.TotalSeconds, $What)
}

# Runs one of the scripts like a double click would, and gives back what it said.
function Invoke-Script([string]$Name, [string]$Arguments = '') {
    $output = Join-Path $TavernaHome 'output.txt'
    $process = Start-Process powershell -ArgumentList "-NoProfile -ExecutionPolicy RemoteSigned -File `"$(Join-Path $PSScriptRoot "$Name.ps1")`" $Arguments" `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput $output -RedirectStandardError "$output.errors"
    $null = $process.Handle
    if (-not $process.WaitForExit(170000)) { throw "$Name.ps1 did not finish" }
    return @{ Worked = $process.ExitCode -eq 0; Text = (Get-Content $output -Raw) }
}

# curl gives the answer also when it is an error, which Invoke-WebRequest does not.
function Get-Text([string]$Path) { (curl.exe --silent --max-time 15 "http://localhost:$port$Path") -join "`n" }
function Get-Status { Get-Text '/api/v1/status' | ConvertFrom-Json }
function Get-Database { docker ps --quiet --filter "label=com.docker.compose.project=$Instance" }

# The address of this PC in its network, or nothing when it is not connected to any.
$network = Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway } | ForEach-Object { $_.IPv4Address.IPAddress } | Select-Object -First 1
function Test-Network { ((curl.exe --silent --max-time 5 "http://${network}:$port/") -join "") -match '<app-root>' }

$problem = $null
$listener = $null
try {
    New-Item -ItemType Directory -Force $ConfigDir | Out-Null
    Set-Content $SettingsFile "PORT=$port", "DB_PORT=$dbPort"

    $start = Invoke-Script start '-NoBrowser'
    Assert-That "the first start builds and opens everything`n$($start.Text)" $start.Worked
    Assert-That 'the browser gets the web' ((Get-Text '/') -match '<app-root>')
    Assert-That 'any screen can be opened by its address' ((Get-Text '/campaigns/1') -match '<app-root>')
    Assert-That 'the server saved its first start' ((Get-Status).starts -eq 1)
    Assert-That 'the database only listens on this PC' ((docker port (Get-Database)) -match '-> 127\.0\.0\.1:' -and -not ((docker port (Get-Database)) -match '0\.0\.0\.0|\[::\]'))

    if ($network) { Assert-That 'other devices cannot open it' (-not (Test-Network)) }

    $server = Get-Server
    $again = Invoke-Script start '-NoBrowser'
    Assert-That 'starting twice keeps the one that is running' ($again.Worked -and $again.Text -match 'already running' -and (Get-Server).Id -eq $server.Id)
    $update = Invoke-Script update
    Assert-That 'it does not update while it is running' (-not $update.Worked -and $update.Text -match 'Stop it before')

    $database = Get-Database
    docker stop $database | Out-Null
    Assert-That 'without the database it says so' ((Get-Status).detail -eq 'The database is not responding.')
    docker start $database | Out-Null
    $deadline = (Get-Date).AddSeconds(20)
    while (-not ((Get-Text '/api/v1/status') -match '"starts"') -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 500 }
    Assert-That 'it recovers by itself when the database is back' ((Get-Text '/api/v1/status') -match '"starts"')

    $stop = Invoke-Script stop
    Assert-That 'stop closes the server and the database' ($stop.Worked -and $server.HasExited -and -not (Get-Database))
    Assert-That 'the server had time to finish what it was doing' ((Get-Content $LogFile -Raw) -match 'graceful shutdown')

    Remove-Item $PasswordFile
    Add-Content $SettingsFile 'LOCAL_NETWORK=true'
    $restart = Invoke-Script start '-NoBrowser'
    Assert-That 'it starts again, even without the password of the database' $restart.Worked
    Assert-That 'the data is still there' ((Get-Status).starts -eq 2)
    if ($network) { Assert-That 'with the local network allowed, they can' ((Test-Network) -and $restart.Text.Contains("http://${network}:$port")) }
    Assert-That 'and stops again' (Invoke-Script stop).Worked

    $listener = New-Object Net.Sockets.TcpListener ([Net.IPAddress]::Loopback), $port
    $listener.Start()
    $busy = Invoke-Script start '-NoBrowser'
    Assert-That 'a busy port is explained' (-not $busy.Worked -and $busy.Text -match "Port $port is already used by powershell" -and -not (Get-Database))
} catch {
    $problem = $_.Exception.Message
} finally {
    if ($listener) { $listener.Stop() }
    Stop-Server
    # Only the data of this test: its project has a name of its own.
    if (Test-Path $PasswordFile) { Invoke-Compose @{ DB_PORT = $dbPort } @('down', '--volumes') }
    if (-not $problem) { Remove-Item $TavernaHome -Recurse -Force }
}
if ($problem) {
    Write-Host $problem -ForegroundColor Red
    Write-Host "What it left behind is in $TavernaHome"
    exit 1
}
Write-Host ('Everything works together. {0:n0} seconds.' -f $clock.Elapsed.TotalSeconds) -ForegroundColor Green
