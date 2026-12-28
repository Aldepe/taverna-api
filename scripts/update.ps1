# Builds what is in both repositories now and installs it as the version that starts from here on.
. (Join-Path $PSScriptRoot 'common.ps1')

Invoke-Main {
    Get-Settings | Out-Null
    Install-Taverna
    Write-Host 'Updated. Start Taverna to use the new version.'
}
