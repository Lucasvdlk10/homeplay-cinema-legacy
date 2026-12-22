@echo off
setlocal
cd /d "%~dp0"
netstat -ano | findstr /R /C:":8097 .*LISTENING" >nul
if not errorlevel 1 exit /b 0
start "HomePlay Server" /min pythonw.exe "%~dp0homeplay_server.py"
