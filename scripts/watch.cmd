@echo off
rem Windows opens this every minute while Taverna should be open: the port, the folder of its data and its name.
curl.exe --silent --fail --max-time 8 --output nul http://127.0.0.1:%1/actuator/health/readiness && exit /b 0
set "TAVERNA_HOME=%~2"
set "TAVERNA_INSTANCE=%3"
powershell -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0watch.ps1"
