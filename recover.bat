@echo off
powershell -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\recover.ps1" %*
pause
