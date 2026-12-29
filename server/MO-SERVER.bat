@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"
title Dead Horizon Server
set "FV=1.20.1-47.4.0"
set "ARGS=libraries\net\minecraftforge\forge\%FV%\win_args.txt"

echo [1/5] Tim Java 17...
set "J="
for /f "delims=" %%D in ('where java 2^>nul') do call :try "%%D"
if defined JAVA_HOME call :try "%JAVA_HOME%\bin\java.exe"
for %%R in ("%APPDATA%\.minecraft\runtime" "%LOCALAPPDATA%\Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime" "%ProgramFiles%\Eclipse Adoptium" "%ProgramFiles%\Java" "%ProgramFiles(x86)%\Minecraft Launcher\runtime") do if not defined J if exist "%%~R" for /f "delims=" %%D in ('dir /s /b "%%~R\java.exe" 2^>nul') do call :try "%%D"
if not defined J (
  echo.
  echo KHONG THAY JAVA 17. Hay cai ban 17 ^(Windows x64, .msi^) tai: https://adoptium.net
  echo Cai xong thi mo lai file nay.
  goto end
)
echo Dung: %J%

echo [2/5] Kiem tra mod...
if not exist mods mkdir mods
if not exist "mods\deadhorizon*.jar" copy /y "%APPDATA%\.minecraft\mods\deadhorizon*.jar" mods\ >nul 2>nul
if not exist "mods\deadhorizon*.jar" (
  echo CHUA CO MOD. Hay chep file deadhorizon .jar vao thu muc "mods" canh file nay, roi mo lai.
  goto end
)

echo [3/5] Kiem tra Forge server...
if not exist "%ARGS%" (
  echo Dang tai va cai Forge, lan dau mat vai phut...
  curl -fL -o forge-installer.jar "https://maven.minecraftforge.net/net/minecraftforge/forge/%FV%/forge-%FV%-installer.jar" <nul
  if errorlevel 1 (
    echo Tai that bai. Kiem tra mang roi mo lai.
    goto end
  )
  "%J%" -jar forge-installer.jar --installServer > cai-dat.log 2>&1 <nul
)
if not exist "%ARGS%" (
  echo Cai Forge that bai. Gui file cai-dat.log de duoc giup.
  goto end
)

echo [4/5] Dieu khoan Minecraft...
findstr /i /c:"eula=true" eula.txt >nul 2>nul
if errorlevel 1 (
  echo Hay doc dieu khoan: https://aka.ms/MinecraftEULA
  set "A="
  set /p "A=Neu dong y, go: dong y   roi bam Enter: "
  if /i not "!A!"=="dong y" (
    echo Chua dong y nen server khong mo.
    goto end
  )
  echo eula=true> eula.txt
)

echo [5/5] Mo server. Cho toi khi thay chu "Done". Muon tat: go stop roi Enter.
echo Dia chi cho may nay: localhost
for /f "tokens=2 delims=:" %%I in ('ipconfig ^| findstr /c:" 26."') do echo Dia chi Radmin gui cho ban:%%I
echo.
"%J%" -Xms2G -Xmx4G @%ARGS% nogui
:end
echo.
pause
exit /b

:try
if defined J exit /b
if not exist "%~1" exit /b
"%~1" -version 2>&1 <nul | findstr /c:"version \"17" >nul && set "J=%~1"
exit /b
