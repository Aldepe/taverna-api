@echo off
powershell -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\internet.ps1" %*
pause
