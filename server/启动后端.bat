@echo off
cd /d %~dp0
set JAVA=java
if exist "..\runtime\bin\java.exe" set JAVA="..\runtime\bin\java.exe"
if not exist "..\runtime\bin\java.exe" set JAVA="C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin\java.exe"
%JAVA% -Dfile.encoding=UTF-8 -jar liuyao-server.jar
pause
