# Shows a notification of Windows about something that whoever looks after Taverna has to know.
param([Parameter(Mandatory)][ValidateSet('BACK', 'DOWN', 'NO_COPY', 'LITTLE_DISK', 'NOT_FROM_OUTSIDE')][string]$About, [string]$Detail = '')
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'watching.ps1')

Invoke-Main { Show-Notice $About $Detail }
