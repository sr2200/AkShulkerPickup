@echo off
rem AK Shulker Picker: release build (see CLAUDE.md, versions).
rem   release.bat patch   0.2.0 -> 0.2.1  bug fixes only
rem   release.bat minor   0.2.1 -> 0.3.0  added or changed features (worlds and settings still work)
rem   release.bat major   0.3.0 -> 1.0.0  worlds, settings or data pack formats change
rem   release.bat nobump  build the version in gradle.properties again (after a failed build)
rem   1. tools\version\bump.ps1: "version" in gradle.properties, and the "unreleased" heading in
rem      Docs\release\CHANGES.md and CHANGES-short.md becomes "## <version> (<date>)"
rem   2. "gradlew build releaseZip -Prelease": unit tests, the mod jar (build\libs) and the distribution zip
rem      (build\distributions: the jar, src\dist\README.txt and LICENSE). Version <version>+<Minecraft>.
rem   3. The download page thumbnail (Docs\release\thumbnail.png, needs pwsh) and screenshots (shots.bat: opens a game window for a few minutes, do not touch
rem      it; Docs\release\Screenshot\auto)
rem   Other arguments go to Gradle (e.g. release.bat minor --offline)
setlocal
cd /d "%~dp0"

set "PART=%~1"
if /i "%PART%"=="patch" goto bump
if /i "%PART%"=="minor" goto bump
if /i "%PART%"=="major" goto bump
if /i "%PART%"=="nobump" goto shifted
echo Usage: release.bat patch ^| minor ^| major ^| nobump
echo   patch  bug fixes only (0.2.0 -^> 0.2.1)
echo   minor  added or changed features (0.2.1 -^> 0.3.0)
echo   major  worlds, settings or data pack formats change (0.3.0 -^> 1.0.0)
echo   nobump build the version in gradle.properties again
exit /b 1

:bump
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\version\bump.ps1" -Part %PART%
if errorlevel 1 (
  echo Version update failed.
  exit /b 1
)

:shifted
shift

rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
call "%~dp0gradlew.bat" build releaseZip -Prelease %1 %2 %3 %4
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)

rem Thumbnail for the download page (has the version on it). Needs PowerShell 7 (pwsh): Windows PowerShell 5 garbles the Japanese text.
where pwsh >nul 2>nul
if errorlevel 1 (
  echo pwsh not found: thumbnail not updated. Run tools\thumbnail\genthumb.ps1 with PowerShell 7.
) else (
  pwsh -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\thumbnail\genthumb.ps1"
  if errorlevel 1 echo Thumbnail update failed.
)

rem Screenshots for the download page (a game window opens for a few minutes).
call "%~dp0shots.bat" %1 %2 %3 %4
if errorlevel 1 echo Screenshots failed: run shots.bat again (see the log above).

echo.
echo Mod jar:          %~dp0build\libs
echo Distribution zip: %~dp0build\distributions

rem Publishing on GitHub: the "release" workflow (.github/workflows/release.yml) runs when the tag is pushed.
for /f "tokens=2 delims==" %%v in ('findstr /b "version=" "%~dp0gradle.properties"') do set "VER=%%v"
echo.
echo To publish v%VER% on GitHub Releases: commit and push, then
echo   git tag v%VER%
echo   git push origin v%VER%
endlocal
