# Chooses the account that sends the messages, or goes back to not sending any.
. (Join-Path $PSScriptRoot 'common.ps1')

Invoke-Main {
    $settings = Get-Settings
    if ($settings.MAIL_HOST) {
        Write-Host "The messages are sent from $($settings.MAIL_FROM)."
        if ((Read-Answer 'Stop sending them? (yes or no)' 'no') -match '^(y|s)') {
            Set-Setting MAIL_HOST ''
            Remove-Item $MailPasswordFile -ErrorAction Ignore
            Write-Host 'Taverna does not send messages any more.'
        } else {
            Request-Mail $settings
        }
    } else {
        Request-Mail $settings
    }
    if (Get-Server) { Write-Host 'Taverna is running: stop it and start it again to notice the change.' }
}
