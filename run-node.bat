@echo off
rem Use Node.js 18+ if installed, otherwise a private copy in .runtime
set "PHONE_NODE=node"
if defined PHONE_NO_SYSTEM_NODE goto own
node -e "process.exit(+process.versions.node.split('.')[0]>=18?0:1)" >nul 2>nul && goto run
:own
set "PHONE_NODE=%~dp0.runtime\node\node.exe"
if not exist "%PHONE_NODE%" powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0get-node.ps1"
if not exist "%PHONE_NODE%" exit /b 1
:run
"%PHONE_NODE%" %*
exit /b %errorlevel%
