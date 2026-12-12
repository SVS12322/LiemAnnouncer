@echo off
REM Wrapper: goi build.ps1 (logic that nam trong build.ps1)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build.ps1"
