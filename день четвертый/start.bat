@echo off
cd /d "%~dp0"
if exist "%USERPROFILE%\miniconda3\python.exe" (
  "%USERPROFILE%\miniconda3\python.exe" -B demo.py
) else (
  python -B demo.py
)
pause
