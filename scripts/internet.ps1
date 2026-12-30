# Lets people come in from the Internet, or stops letting them. The first time it prepares everything that this needs.
param([ValidateSet('', 'on', 'off')][string]$Turn = '', [switch]$Yes, [switch]$NoBrowser)
. (Join-Path $PSScriptRoot 'common.ps1')

$SignInTimeout = 600

function Test-Yes([string]$Question) {
    if ($Yes) { return $true }
    $answer = Read-Host "$Question (yes or no)"
    while ($null -ne $answer -and $answer.Trim() -notmatch '^(y|n|s)') { $answer = Read-Host 'Yes or no' }
    if ($null -eq $answer) { throw 'This needs somebody to answer. Open internet.bat with a double click.' }
    return $answer.Trim() -notmatch '^n'
}

function Install-Tailscale {
    Write-Host 'Tailscale brings them to this PC. It is free, and only this PC needs it: your players install nothing.'
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        throw 'Install it from https://tailscale.com/download and open internet.bat again.'
    }
    if (-not (Test-Yes 'Download it from tailscale.com and install it? It takes up around 170 MB')) { throw 'Nothing has changed.' }
    winget install --id Tailscale.Tailscale --exact --source winget
    if (-not (Get-Tailscale)) { throw 'It has not been installed. Install it from https://tailscale.com/download and open internet.bat again.' }
}

function Wait-Until([scriptblock]$Condition) {
    $deadline = (Get-Date).AddSeconds($SignInTimeout)
    while (-not (& $Condition)) {
        if ((Get-Date) -gt $deadline) { throw 'It has taken too long. Open internet.bat again when you are ready.' }
        Start-Sleep -Milliseconds 700
    }
}

# Tailscale gives the address of a page and waits until somebody has done there what it asks for.
function Wait-ForPage([string[]]$Arguments, [scriptblock]$Done) {
    $output = Join-Path $LogDir 'tailscale.txt'
    $errors = Join-Path $LogDir 'tailscale-errors.txt'
    $process = Start-Process (Get-Tailscale) -ArgumentList $Arguments -WindowStyle Hidden -PassThru -RedirectStandardOutput $output -RedirectStandardError $errors
    $null = $process.Handle
    $script:page = ''
    try {
        Wait-Until {
            $said = "$(Get-Content $output, $errors -Raw -ErrorAction SilentlyContinue)"
            $found = [regex]::Match($said, 'https://login\.tailscale\.com/\S+')
            if ($found.Success -and -not $script:page) {
                $script:page = $found.Value
                Write-Host "  $script:page"
                if (-not $NoBrowser) { Start-Process $script:page }
            }
            if (& $Done) { return $true }
            if ($process.HasExited -and $process.ExitCode) { throw "Tailscale says: $($said.Trim())" }
            return $false
        }
    } finally {
        if (-not $process.WaitForExit(5000)) { $process.Kill() }
    }
}

function Connect-Tailscale {
    Write-Step 'Sign in to Tailscale in the page that opens. A new account is free'
    Wait-ForPage @('up') { (Get-Tailnet).SignedIn }
}

# Only the owner of the account can allow it, once.
function Request-Permission([int]$Port) {
    Write-Step 'Allow it in the page that opens: it is the button to enable Funnel'
    try { Wait-ForPage @('funnel', '--bg', "http://127.0.0.1:$Port") { (Get-Tailnet).Allowed } } finally { Close-Internet }
}

Invoke-Main {
    $settings = Get-Settings
    $isOn = $settings.INTERNET -eq 'true'
    if (-not $Turn) {
        $ready = Get-InternetAddress
        $Turn = if ($isOn -and $ready -and (Test-Yes "People can come in from the Internet at $ready. Close it?")) { 'off' } else { 'on' }
    }
    if ($Turn -eq 'off') {
        Close-Internet
        Set-Setting INTERNET 'false'
        Write-Host 'Nobody can come in from the Internet any more.'
        if (Get-Server) { Write-Host 'Stop Taverna and start it again, so that its links lead to this PC.' }
        return
    }

    if (-not (Get-Tailscale)) { Install-Tailscale }
    if (-not (Get-Tailnet).SignedIn) { Connect-Tailscale }
    $name = (Get-Tailnet).Name
    if ($name -notmatch '^taverna' -and (Test-Yes "Everybody will see the name of this PC in the address: $name. Call it taverna instead?")) {
        & (Get-Tailscale) set --hostname=taverna
        Wait-Until { (Get-Tailnet).Name -match '^taverna' }
    }
    if (-not (Get-Tailnet).Allowed) { Request-Permission $settings.PORT }

    Set-Setting INTERNET 'true'
    Write-Host ''
    Write-Host "This is the address of Taverna: $(Get-InternetAddress)" -ForegroundColor Green
    Write-Host 'From now on start.bat opens it to the Internet, and stop.bat closes it.'
    if (Get-Server) { Write-Host 'Taverna is running: stop it and start it again to use the new address.' }
}
