# Stops the server and then the database. The data stays.
. (Join-Path $PSScriptRoot 'common.ps1')

Invoke-Main {
    $settings = Get-Settings
    if ($settings.INTERNET -eq 'true') {
        Write-Step 'Closing it to the Internet'
        Close-Internet
    }
    if (Get-Server) {
        Write-Step 'Stopping the server'
        Stop-Server
    }
    Write-Step 'Stopping the database'
    Stop-Database $settings
    Write-Host 'Taverna is stopped.'
}
