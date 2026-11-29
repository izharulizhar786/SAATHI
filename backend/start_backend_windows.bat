@echo off
cd /d "%~dp0"
echo SAATHI backend setup
where py >nul 2>nul
if errorlevel 1 (
  echo Python launcher not found. Install Python 3.12 from python.org and try again.
  pause
  exit /b 1
)
if not exist ".venv\Scripts\python.exe" (
  py -3.12 -m venv .venv
  if errorlevel 1 (
    echo Python 3.12 is required. Install Python 3.12, then run this file again.
    pause
    exit /b 1
  )
)
".venv\Scripts\python.exe" -m pip install --upgrade pip
".venv\Scripts\python.exe" -m pip install -r requirements.txt
if errorlevel 1 (
  echo Dependency installation failed. Check internet and Python 3.12.
  pause
  exit /b 1
)
if not exist ".env" (
  copy ".env.example" ".env" >nul
  echo Created .env. Open it in Notepad and add your Gemini API key.
  notepad ".env"
  echo Save and close Notepad, then run start_backend_windows.bat again.
  pause
  exit /b 0
)
for /f "usebackq tokens=1,* delims==" %%A in (".env") do (
  if "%%A"=="GEMINI_API_KEY" set "GEMINI_API_KEY=%%B"
  if "%%A"=="GEMINI_MODEL" set "GEMINI_MODEL=%%B"
)
if "%GEMINI_API_KEY%"=="" (
  echo GEMINI_API_KEY is empty. Add it to backend\.env
  pause
  exit /b 1
)
echo Starting SAATHI backend at http://0.0.0.0:8000
".venv\Scripts\python.exe" -m uvicorn main:app --host 0.0.0.0 --port 8000
pause
