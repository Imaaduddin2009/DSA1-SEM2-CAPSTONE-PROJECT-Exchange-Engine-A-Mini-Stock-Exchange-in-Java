@echo off
rem Compile core + extensions and run the JSON exporter. Safe next to run.cmd.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0export.ps1" %*
exit /b %ERRORLEVEL%
