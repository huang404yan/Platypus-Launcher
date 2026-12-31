@echo off
rem Usage: double-click this file, or from a terminal:
rem     build-release.cmd                (interactive menu, dry-run preview)
rem     build-release.cmd -Menu 5 -Apply (build everything)
rem Launcher for double-click use. ASCII only on purpose: .cmd is decoded as
rem ANSI, so any Chinese text in this file would be garbled.
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-release.ps1" %*
set RC=%ERRORLEVEL%
echo.
echo Exit code: %RC%
pause
exit /b %RC%
