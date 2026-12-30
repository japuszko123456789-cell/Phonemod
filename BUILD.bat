@echo off
cd /d "%~dp0"
call gradlew.bat build > build-log.txt 2>&1
type build-log.txt
echo.
echo If it says BUILD SUCCESSFUL, your mod is in build\libs
pause
