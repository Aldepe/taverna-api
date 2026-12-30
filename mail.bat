@echo off
powershell -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\mail.ps1" %*
pause
