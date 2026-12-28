@echo off
chcp 65001 >nul
cd /d "%~dp0"
call "%~dp0run-node.bat" "%~dp0setup.js" %*
pause
