# Stops the server and then the database. The data stays, and what is in no copy yet goes to one.
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'copies.ps1')
. (Join-Path $PSScriptRoot 'watching.ps1')

Invoke-Main {
    $settings = Get-Settings
    Invoke-Alone {
        Remove-Watch
        Close-Taverna $settings $false
        Save-WhatIsNew $settings 'STOP'
        Write-Step 'Stopping the database'
        Stop-Database $settings
    }
    Write-Host 'Taverna is stopped.'
}
