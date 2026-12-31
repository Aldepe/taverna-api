# Makes a copy of everything. The server also opens it by itself when a game ends, and once a day.
param([ValidateSet('HAND', 'EVENING', 'DAY', 'LONG', 'UPDATE', 'STOP', 'RESTORE')][string]$Reason = 'HAND', [switch]$Quick, [switch]$OnlySend, [switch]$Json)
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'copies.ps1')

# The server reads what this says, and it expects the letters as everybody writes them today.
if ($Json) { try { [Console]::OutputEncoding = New-Object Text.UTF8Encoding $false } catch { } }

Invoke-Main {
    $settings = Get-Settings
    if ($OnlySend) {
        Send-MissingCopies $settings
        if ($Json) { Write-Output (ConvertTo-Json @{ id = ''; away = $true; problem = '' } -Compress) }
        return
    }
    if (-not (Get-Container)) { throw 'The database has to be running. Open start.bat first.' }
    if (-not $Json) { Write-Step 'Making a copy of everything' }
    $copy = New-Copy $settings $Reason -Quick:$Quick
    $problem = ''
    $isAway = $false
    try { $isAway = Send-CopyAway $settings $copy.id } catch { $problem = $_.Exception.Message }
    if ($Json) {
        Write-Output (ConvertTo-Json @{ id = $copy.id; away = $isAway; problem = $problem } -Compress)
        return
    }
    Write-Host ''
    Write-Host "It is in $(Join-Path $CopiesDir $copy.id)" -ForegroundColor Green
    if ($isAway) { Write-Host "And in $(Join-Path $settings.COPIES_AWAY $copy.id)" }
    if ($problem) { Write-Hint "It could not be taken to $($settings.COPIES_AWAY): $problem" }
}
