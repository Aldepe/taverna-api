@echo off
powershell -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\update.ps1" %*
if errorlevel 1 pause
