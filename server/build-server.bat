@echo off
cd /d %~dp0
if not exist classes mkdir classes
"C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin\javac.exe" -encoding UTF-8 -d classes LiuYaoServer.java LiuYaoWeb.java ..\src\LiuYaoCore.java ..\src\LiuYaoAux.java ..\src\LiuYaoText.java ..\src\LiuYaoHistory.java ..\src\LiuYaoSheets.java
if errorlevel 1 (echo compile failed & pause & exit /b 1)
if exist classes\web rmdir /s /q classes\web
xcopy /e /i /q web classes\web
"C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin\jar.exe" --create --file liuyao-server.jar --main-class LiuYaoServer -C classes .
echo build ok: %cd%\liuyao-server.jar
pause