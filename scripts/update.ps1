# Builds what is in both repositories now and installs it as the version that starts from here on. Before that, everything
# goes to a copy, and the version that there was stays next to the new one. restore.bat can go back to both.
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'copies.ps1')

Invoke-Main {
    $settings = Get-Settings
    Invoke-Alone {
        if (Get-Server) { throw 'Taverna is running. Stop it before updating it.' }
        if (Test-Path (Join-Path $AppDir 'version.txt')) {
            Start-Docker
            $wasRunning = [bool](Get-Container)
            Start-Database $settings
            Write-Step 'Making a copy of everything'
            $copy = New-Copy $settings 'UPDATE'
            try { Send-CopyAway $settings $copy.id | Out-Null } catch { Write-Hint "The copy is only in this PC: $($_.Exception.Message)" }
            if (-not $wasRunning) { Stop-Database $settings }
        }
        Install-Taverna
    }
    Write-Host 'Updated. Start Taverna to use the new version.'
}
