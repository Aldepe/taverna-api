@echo off
powershell -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\restore.ps1" %*
if errorlevel 1 pause
