@echo off
setlocal
cd /d "%~dp0" || exit /b 1
echo FandIt - Account and item integration preview
echo Keep this window open. Press Ctrl+C to stop.
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\preview-board.ps1" -OpenBrowser
if errorlevel 1 pause
