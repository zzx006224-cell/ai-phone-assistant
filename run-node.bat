@echo off
rem Use Node.js 18+ if installed, otherwise a private copy in .runtime
if not defined PHONE_NO_SYSTEM_NODE node -e "process.exit(+process.versions.node.split('.')[0]>=18?0:1)" >nul 2>nul && (
  node %*
  exit /b
)
if not exist "%~dp0.runtime\node\node.exe" powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0get-node.ps1"
if not exist "%~dp0.runtime\node\node.exe" exit /b 1
"%~dp0.runtime\node\node.exe" %*
