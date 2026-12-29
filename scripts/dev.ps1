# Development: the server and the web in two windows, both reloading when the code changes.
# It has its own ports and its own database, so the Taverna you play with is never touched.
. (Join-Path $PSScriptRoot 'common.ps1')

Invoke-Main {
    Get-Java | Out-Null
    Assert-PortFree 8110 'server.port'
    Assert-PortFree 4210 'port in angular.json'
    Start-Docker
    if (-not (Test-Path (Join-Path $WebRepo 'node_modules'))) {
        Write-Step 'Installing the packages of the web'
        Push-Location $WebRepo
        try { npm.cmd ci; if ($LASTEXITCODE -ne 0) { throw 'The packages of the web could not be installed.' } } finally { Pop-Location }
    }
    Start-Process powershell -ArgumentList '-NoExit', '-Command', '.\mvnw.cmd spring-boot:run' -WorkingDirectory $ApiRepo
    Start-Process powershell -ArgumentList '-NoExit', '-Command', 'npm.cmd start' -WorkingDirectory $WebRepo
    Write-Host 'Two windows are opening. When both are ready:'
    Write-Host '  the web                http://localhost:4210'
    Write-Host '  the API documentation  http://localhost:8110/swagger-ui.html'
    Write-Host '  the messages it sends  http://localhost:8125'
    Write-Host 'Close them with Ctrl+C.'
}
