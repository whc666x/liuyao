@echo off
rem 六爻排盘 用户系统后端（本机测试）
cd /d %~dp0
"C:\Program Files\Microsoft\jdk-17.0.13.11-hotspot\bin\java.exe" -Dfile.encoding=UTF-8 -jar liuyao-server.jar
pause
