@echo off
setlocal
set VER=9.5.0
set ROOT=%~dp0
set DIST=%ROOT%.gradle-bin\gradle-%VER%
set ZIP=%ROOT%.gradle-bin\gradle-%VER%-bin.zip
if not exist "%DIST%\bin\gradle.bat" (
  if not exist "%ROOT%.gradle-bin" mkdir "%ROOT%.gradle-bin"
  if not exist "%ZIP%" powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%VER%-bin.zip' -OutFile '%ZIP%'"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '%ZIP%' -DestinationPath '%ROOT%.gradle-bin' -Force"
)
call "%DIST%\bin\gradle.bat" %*
endlocal
