# Puts everything as it was in one of the copies. What there is now is saved first in another one.
param([string]$Copy = '', [string]$From = '', [switch]$OldVersion, [switch]$Yes, [switch]$NoBrowser)
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'copies.ps1')
. (Join-Path $PSScriptRoot 'watching.ps1')
$Reasons = @{
    HAND = 'made by hand'; EVENING = 'after a game'; DAY = 'the one of that day'; LONG = 'in the middle of a game'
    UPDATE = 'before an update'; STOP = 'when it was closed'; RESTORE = 'before going back'
}

function Select-Copy([object[]]$Copies) {
    Write-Host ''
    for ($i = 0; $i -lt $Copies.Count; $i++) {
        $about = $Copies[$i].About
        $when = [DateTime]::Parse($about.madeAt).ToString('dddd d MMMM yyyy, HH:mm')
        Write-Host ("{0,3}  {1,-38} {2,-26} {3}" -f ($i + 1), $when, $Reasons[$about.reason], (@($about.campaigns | ForEach-Object name) -join ', '))
    }
    Write-Host ''
    while ($true) {
        $number = 0
        if ([int]::TryParse((Read-Answer 'Which one, by its number'), [ref]$number) -and $number -ge 1 -and $number -le $Copies.Count) { return $Copies[$number - 1] }
        Write-Hint "A number between 1 and $($Copies.Count)."
    }
}

Invoke-Main {
    # In a new PC there are no settings yet, and the ones of the copy are the good ones.
    $isNew = -not (Test-Path $SettingsFile)
    $settings = Get-Settings
    $places = @($From, $CopiesDir, $settings.COPIES_AWAY | Where-Object { $_ })
    $copies = @(Get-Copies $places)
    if (-not $copies -and -not $From -and -not $Yes) {
        $From = (Read-Answer 'There are no copies in this PC. In which folder are they').Trim('"')
        $copies = @(Get-Copies $From)
    }
    if (-not $copies) { throw "There are no copies in $(@($places + $From | Select-Object -Unique) -join ', ')" }
    $chosen = if ($Copy) { $copies | Where-Object Id -eq $Copy | Select-Object -First 1 } else { Select-Copy $copies }
    if (-not $chosen) { throw "There is no copy $Copy" }

    if (-not $Yes) {
        Write-Host ''
        Write-Host 'Everything goes back to that moment: all the campaigns and all the accounts. What there is now is saved first in another copy.'
        if ((Read-Answer 'Write YES to go back') -cne 'YES') { throw 'Nothing has changed.' }
    }
    if ($isNew -and (Test-Path (Join-Path $chosen.Folder 'settings.txt'))) {
        Copy-Item (Join-Path $chosen.Folder 'settings.txt') $SettingsFile -Force
        $settings = Get-Settings
    }

    if (-not (Test-Path (Join-Path $AppDir 'version.txt'))) {
        Start-Docker
        Install-Taverna
    }
    # After an update that has gone wrong, the data of before is not enough.
    $before = Join-Path $AppBeforeDir 'version.txt'
    $goesBack = (Test-Path $before) -and ((Get-Content $before) -join ', ') -eq $chosen.About.code
    if ($goesBack -and -not $OldVersion) { $goesBack = -not $Yes -and (Read-Answer 'It is from before the last update. Go back to that version of Taverna too (yes or no)') -match '^[ys]' }
    if (-not $goesBack -and $chosen.About.schema -gt (Get-InstalledSchema)) {
        throw 'That copy is from a later version of Taverna. Open update.bat with the newest code, and then this one again.'
    }
    Invoke-Alone {
        Remove-Watch
        Close-Taverna $settings $true
        Start-Docker
        Write-Step 'Starting the database'
        Start-Database $settings
        $isSaved = $false
        if (Read-Database "select to_regclass('public.campaign')") {
            Write-Step 'Saving what there is now'
            try {
                New-Copy $settings 'RESTORE' -Quick | Out-Null
                $isSaved = $true
            } catch {
                # Maybe this is why somebody wants to go back.
                Write-Hint "What there is now cannot be saved: $($_.Exception.Message)"
                if (-not $Yes -and (Read-Answer 'Write YES to go back anyway') -cne 'YES') { throw 'Nothing has changed.' }
            }
        }
        Write-Step 'Bringing everything back'
        Restore-Copy $chosen $isSaved
        if ($goesBack) { Switch-Version }
        Open-Taverna $settings (Test-InternetReady $settings)
        Set-Content $OpenFile (Get-Date -Format o)
        Set-Watch $settings
    }
    Write-Host ''
    Write-Host 'Everything is as it was. Everybody has to sign in again.' -ForegroundColor Green
    if (-not $NoBrowser) { Start-Process "http://localhost:$($settings.PORT)" }
}
