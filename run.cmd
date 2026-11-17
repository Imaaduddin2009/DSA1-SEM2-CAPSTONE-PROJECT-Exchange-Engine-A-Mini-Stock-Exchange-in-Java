@echo off
rem One-command build and run; bypasses the PowerShell script-execution policy.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run.ps1"
exit /b %ERRORLEVEL%
