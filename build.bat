@echo off
call gradlew.bat build > build-log.txt 2>&1
if errorlevel 1 (echo LOI - hay gui file build-log.txt) else (echo XONG - file jar nam trong build\libs)
pause
