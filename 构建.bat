@echo off
REM ---- [变色龙无垠版] CNPC-Gecko-Addon Build entry ----
chcp 65001 >nul

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0_build_run.ps1" %*

pause
