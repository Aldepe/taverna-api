# Nobody has answered in the place of Taverna. If it should be open, this opens it again. watch.cmd is who calls it.
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'watching.ps1')

# It can be busy for a while, for example when the PC has just woken up.
$MissesUntilItIsHung = 3
$LongestWait = 60

function Read-Watch {
    $watch = @{ misses = 0; tries = 0; next = ''; since = Get-Date -Format o }
    if (Test-Path $WatchFile) {
        $saved = Get-Content $WatchFile -Raw | ConvertFrom-Json
        # What happened long ago has nothing to do with this.
        if ((Get-Date) - (Get-Item $WatchFile).LastWriteTime -lt [TimeSpan]::FromMinutes($LongestWait + 5)) {
            foreach ($name in @($watch.Keys)) { $watch[$name] = $saved.$name }
        }
    }
    return $watch
}

function Save-Watch([hashtable]$Watch) { Set-Content $WatchFile (ConvertTo-Json $Watch) -Encoding ascii }

function Test-Answers([string]$Port) {
    curl.exe --silent --fail --max-time 8 --output nul "http://127.0.0.1:$Port/actuator/health/readiness"
    return $LASTEXITCODE -eq 0
}

Invoke-Main {
    if (-not (Test-Path $OpenFile)) { return }
    $settings = Get-Settings
    Invoke-Alone {
        # Somebody may have opened it, or closed it, a moment ago.
        if (-not (Test-Path $OpenFile) -or (Test-Answers $settings.PORT)) { return }
        $watch = Read-Watch
        if ($watch.next -and (Get-Date) -lt [DateTime]$watch.next) { return }

        $server = Get-Server
        if ($server) {
            $watch.misses++
            Save-Watch $watch
            Write-WatchLog "The server is open and does not answer ($($watch.misses))"
            if (-not (docker ps --quiet --filter "label=com.docker.compose.project=$Instance")) {
                Write-WatchLog 'Its database is closed: opening it'
                Start-Docker
                Start-Database $settings
                return
            }
            if ($watch.misses -lt $MissesUntilItIsHung) { return }
            Write-WatchLog 'Closing it by force'
            Stop-Process -Id $server.Id -Force
        }

        Write-WatchLog "Taverna is closed and it should be open. Opening it, try $($watch.tries + 1)"
        try {
            Start-Docker
            Open-Taverna $settings (Test-InternetReady $settings)
            Write-WatchLog 'It is open again'
            Remove-Item $WatchFile -ErrorAction SilentlyContinue
            Show-Notice BACK ([DateTime]$watch.since).ToString('H:mm')
        } catch {
            $watch.tries++
            $watch.misses = 0
            $wait = [Math]::Min($LongestWait, [Math]::Pow(2, $watch.tries))
            $watch.next = (Get-Date).AddMinutes($wait).ToString('o')
            Save-Watch $watch
            Write-WatchLog "It could not be opened. The next try is in $wait minutes. $($_.Exception.Message)"
            if ($watch.tries -eq 1) { Show-Notice DOWN (($_.Exception.Message -split "`n")[0]) }
        }
    }
}
