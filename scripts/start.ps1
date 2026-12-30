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
    if ($settings.MAIL_HOST -and -not (Test-Mail $settings)) {
        Write-Hint 'The password of the mail account cannot be read, so Taverna will not send messages. mail.bat asks for it again.'
    }
    $isOpen = $settings.INTERNET -eq 'true'
    if ($isOpen -and -not (Get-InternetAddress)) {
        Write-Hint 'Tailscale is not ready, so nobody can come in from the Internet. Open internet.bat to see why.'
        $isOpen = $false
    }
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
        if ($isOpen) {
            Write-Step 'Opening it to the Internet'
            Open-Internet $settings.PORT
        }
    } catch {
        Stop-Server
        Stop-Database $settings
        throw
    }

    Write-Host ''
    Write-Host "Taverna is running: $address" -ForegroundColor Green
    $shared = Get-PublicAddress $settings
    if ($shared -ne $address) { Write-Host "From other devices: $shared" }
    if ($isOpen -and -not (Test-FromOutside $shared)) {
        Write-Hint 'It does not answer from the Internet yet. A new address can take ten minutes to work the first time.'
    }
    if (-not $NoBrowser) { Start-Process $address }
}
