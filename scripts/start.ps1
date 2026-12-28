# Starts Taverna: first the database, then the server, which also gives the web to the browser.
param([switch]$NoBrowser)
. (Join-Path $PSScriptRoot 'common.ps1')

Invoke-Main {
    $settings = Get-Settings
    $address = "http://localhost:$($settings.PORT)"
    if (Get-Server) {
        Write-Host "Taverna is already running: $address"
        if (-not $NoBrowser) { Start-Process $address }
        return
    }

    Get-Java | Out-Null
    Assert-PortFree $settings.PORT 'PORT'
    Start-Docker
    if (-not (Test-Path (Join-Path $AppDir 'version.txt'))) {
        Install-Taverna
    } elseif ((Get-Content (Join-Path $AppDir 'version.txt') -Raw).Trim() -ne (Get-CodeVersion).Trim()) {
        Write-Step 'There is newer code than the version you are starting. To use it: stop, update, start'
    }

    try {
        Write-Step 'Starting the database'
        Start-Database $settings
        Write-Step 'Starting the server'
        Wait-Server (Start-Server $settings) $settings.PORT
    } catch {
        Stop-Server
        Stop-Database $settings
        throw
    }

    Write-Host ''
    Write-Host "Taverna is running: $address" -ForegroundColor Green
    if ($settings.LOCAL_NETWORK -eq 'true') {
        Get-NetIPConfiguration | Where-Object { $_.IPv4DefaultGateway } | ForEach-Object {
            Write-Host "From other devices in your network: http://$($_.IPv4Address.IPAddress):$($settings.PORT)"
        }
    }
    if (-not $NoBrowser) { Start-Process $address }
}
