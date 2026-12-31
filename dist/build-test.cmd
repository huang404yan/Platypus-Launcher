@echo off
rem Usage: double-click this file, or from a terminal:
rem     build-test.cmd                  (dry-run, auto next sequence)
rem     build-test.cmd -Seq 25 -Apply   (build + verify + rolling delete)
rem Launcher for double-click use. ASCII only on purpose: .cmd is decoded as
rem ANSI, so any Chinese text in this file would be garbled.
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-test.ps1" %*
set RC=%ERRORLEVEL%
echo.
echo Exit code: %RC%
pause
exit /b %RC%
