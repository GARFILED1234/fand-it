@echo off
setlocal
title FandIt - Local Demo
cd /d "%~dp0" || exit /b 1
set "open=-OpenBrowser"
if /i "%~1"=="--no-open" set "open="
echo FandIt - http://127.0.0.1:5173/
echo Keep this window open. Press Ctrl+C to stop the demo.
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0scripts\dev.ps1" %open%
if errorlevel 1 (
  echo Startup failed. Check the messages above.
  pause
  exit /b 1
)
exit /b 0
