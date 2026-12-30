# Makes a link to choose another password, for somebody who has lost it. Whoever has this PC sends it to them.
param([string]$Email = '', [switch]$NoCopy)
. (Join-Path $PSScriptRoot 'common.ps1')

function New-Secret {
    $bytes = New-Object byte[] 32
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

# The database only keeps this, so nobody who reads it could use the link.
function Get-Hash([string]$Secret) {
    $hash = [Security.Cryptography.SHA256]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes($Secret))
    return -join ($hash | ForEach-Object { $_.ToString('x2') })
}

Invoke-Main {
    $settings = Get-Settings
    $database = docker ps --quiet --filter "label=com.docker.compose.project=$Instance"
    if (-not (Get-Server) -or -not $database) { throw 'Taverna has to be running. Open start.bat first.' }
    if (-not $Email) { $Email = Read-Answer 'Email address of the account' }

    $secret = New-Secret
    $sql = @'
insert into email_link (secret_hash, purpose, email, expires_at)
select :'hash', 'RESET_PASSWORD', email, now() + interval '1 hour' from account where email = lower(trim(:'email'))
returning email;
'@
    $found = $sql | docker exec --interactive $database psql --quiet --tuples-only --no-align `
        --variable "hash=$(Get-Hash $secret)" --variable "email=$Email" --username taverna --dbname taverna
    if ($LASTEXITCODE -ne 0) { throw 'The database could not make the link.' }
    if (-not $found) { throw "There is no account with the address $Email" }

    $link = "$(Get-PublicAddress $settings)/contrasena#$secret"
    Write-Host ''
    Write-Host $link -ForegroundColor Green
    if (-not $NoCopy) {
        Set-Clipboard $link
        Write-Host 'It is copied.'
    }
    Write-Host 'Send it to them: it works once, and for one hour.'
}
