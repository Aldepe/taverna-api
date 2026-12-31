# Windows looks after Taverna while it should be open. It needs common.ps1.

$TaskName = if ($Instance -eq 'taverna') { 'Taverna' } else { "Taverna ($Instance)" }
$WatchFile = Join-Path $TavernaHome 'watch.json'
$WatchLog = Join-Path $LogDir 'watch.log'

function Write-WatchLog([string]$Text) { Add-Content $WatchLog "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') $Text" -Encoding utf8 }

# The door to the Internet is ready when somebody has signed in to Tailscale and has allowed it.
function Test-InternetReady([hashtable]$Settings) { $Settings.INTERNET -eq 'true' -and [bool](Get-InternetAddress) }

# A task of this user, without any special permission. It looks every minute with a program that takes nothing, and only
# when nobody answers it opens watch.ps1. It also works after turning the PC on, when this user comes in.
function Set-Watch([hashtable]$Settings) {
    if ($Settings.WATCH -ne 'true') {
        Remove-Watch
        return
    }
    try {
        # Without conhost, a black window would come out every minute.
        $look = "`"$(Join-Path $PSScriptRoot 'watch.cmd')`" $($Settings.PORT) `"$TavernaHome`" $Instance"
        $task = @{
            TaskName = $TaskName
            Description = 'Opens Taverna again if it closes by itself. It goes away when Taverna is stopped.'
            Action = New-ScheduledTaskAction -Execute 'conhost.exe' -Argument "--headless cmd.exe /c `"$look`"" -WorkingDirectory $TavernaHome
            Trigger = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes 1)
            Settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable -MultipleInstances IgnoreNew -ExecutionTimeLimit (New-TimeSpan -Minutes 20) -Priority 4
            Force = $true
        }
        Register-ScheduledTask @task | Out-Null
        Remove-Item $WatchFile -ErrorAction SilentlyContinue
    } catch {
        Write-Hint "Windows will not open Taverna again if it closes by itself: $($_.Exception.Message)"
    }
}

function Remove-Watch {
    if (Get-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue) { Unregister-ScheduledTask -TaskName $TaskName -Confirm:$false }
    Remove-Item $WatchFile -ErrorAction SilentlyContinue
}

# --- The notifications. They are in Spanish, like everything that is on the screen of Taverna, and the accents are written
# with their numbers because of the letters of this PowerShell.

$Notices = @{
    BACK = 'Se hab&#237;a cerrado y ya est&#225; encendida', 'Fue a las {0}. No se ha perdido nada de lo que estaba guardado.'
    DOWN = 'Taverna se ha cerrado y no se puede encender', 'Se intentar&#225; otra vez dentro de un rato. {0}'
    NO_COPY = 'Falta una copia de Taverna', 'No se ha podido hacer o llevar a su otro sitio. En &#171;C&#243;mo va Taverna&#187; pone por qu&#233;.'
    LITTLE_DISK = 'Queda poco sitio en el disco', 'Con menos de 3 GB, Taverna puede dejar de guardar cosas.'
    NOT_FROM_OUTSIDE = 'No se puede entrar en Taverna desde Internet', 'Abre internet.bat para ver qu&#233; pasa. Tailscale pide entrar otra vez cada seis meses.'
}

# Windows only shows the notifications of the programs that it knows.
function Register-Notices {
    $key = 'HKCU:\Software\Classes\AppUserModelId\Taverna'
    if (Test-Path $key) { return }
    New-Item $key -Force | Out-Null
    New-ItemProperty $key -Name DisplayName -Value 'Taverna' -Force | Out-Null
}

function Show-Notice([string]$About, [string]$Detail = '') {
    $title, $text = $Notices[$About]
    $detail = [Security.SecurityElement]::Escape($Detail)
    $words = "<toast><visual><binding template=`"ToastGeneric`"><text>$title</text><text>$($text -f $detail)</text></binding></visual></toast>"
    # The tests only want to know that it would have been shown.
    if ($env:TAVERNA_NOTICES) {
        Add-Content $env:TAVERNA_NOTICES $words
        return
    }
    try {
        Register-Notices
        [Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null
        [Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null
        $page = New-Object Windows.Data.Xml.Dom.XmlDocument
        $page.LoadXml($words)
        $notice = New-Object Windows.UI.Notifications.ToastNotification $page
        $notice.Tag = $About
        [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('Taverna').Show($notice)
    } catch {
        Write-WatchLog "The notification $About could not be shown: $($_.Exception.Message)"
    }
}
