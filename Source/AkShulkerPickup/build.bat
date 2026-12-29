@echo off
rem AK Shulker Picker: development build.
rem   Runs "gradlew build": unit tests and the mod jar (build\libs). No distribution zip (use release.bat).
rem   The version is not raised: build.gradle names a development build <next patch>-dev.<commits>+<Minecraft>
rem   (e.g. 0.1.1-dev.3+26.4.1). gradle.properties changes only when publishing (release.bat).
rem   With "gametest": also runs the server game tests (no window).
rem   Other arguments go to Gradle (e.g. build.bat --offline, build.bat gametest --offline)
rem   "nobump" is accepted and ignored (the old way raised the version on every build).
setlocal
cd /d "%~dp0"

set "GAMETEST=0"
:args
if /i "%~1"=="nobump" (
  shift
  goto args
)
if /i "%~1"=="gametest" (
  set "GAMETEST=1"
  shift
  goto args
)

set "TASKS=build"
if "%GAMETEST%"=="1" set "TASKS=build runGameTest --continue"
rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
call "%~dp0gradlew.bat" %TASKS% %1 %2 %3 %4
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)

echo.
echo Mod jar: %~dp0build\libs
endlocal
