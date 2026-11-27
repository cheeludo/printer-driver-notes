@echo off
rem Builds the mod on your PC and puts it in your Fabric Loader 26.3 mods folder.
rem Needs Java 25 (JDK): https://adoptium.net  (Temurin 25, Windows x64, .msi)
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java isn't installed yet. Get "Temurin 25 JDK" from https://adoptium.net and run this again.
  pause
  exit /b 1
)
echo Building the mod (the first time takes a few minutes)...
call gradlew.bat build -x test
if errorlevel 1 (
  echo The build failed. Send Claude a screenshot of the red text above.
  pause
  exit /b 1
)
set MODS=%APPDATA%\.minecraft\installations\Fabric Loader 26.3\mods
for %%f in (build\libs\*.jar) do (
  echo %%~nxf | findstr /i "sources" >nul || copy /y "%%f" "%MODS%\girlfriend-mod-2.4.0.jar" >nul
)
echo Done! The new jar is in your mods folder. Start Minecraft~
pause
