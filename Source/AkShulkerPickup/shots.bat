@echo off
rem Ak Shulker Picker: screenshots for the download page (Docs\release\post-draft.md).
rem   Opens a game window for a few minutes (do not touch it while it runs): a new flat world with a mine tunnel and a
rem   wheat field, the bulk break frames, the picker's settings screen, its tooltip and the bulk break settings, 1920x1080.
rem   The images go to Docs\release\Screenshot\auto (bulk_break.png, settings.png, tooltip.png, bulk_settings.png,
rem   harvest.png). The version number is not raised. Other arguments go to Gradle (e.g. shots.bat --offline).
setlocal
cd /d "%~dp0"

rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
call "%~dp0gradlew.bat" runClientGameTestShots %1 %2 %3 %4
if errorlevel 1 (
  echo Some screenshots could not be taken. See the log above.
  exit /b 1
)
echo Screenshots: %~dp0..\..\Docs\release\Screenshot\auto
endlocal
