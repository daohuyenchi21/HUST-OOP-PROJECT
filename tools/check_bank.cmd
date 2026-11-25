@echo off
rem Kiem tra ngan hang cau hoi (TXT/JSON). Chay tai bat ky dau.
rem Vi du: tools\check_bank.cmd data\samples
rem        tools\check_bank.cmd --db smartexam.db --strict bank\mon-moi.txt
rem Xem day du: tools\check_bank.cmd --help
cd /d "%~dp0.."
set ARGS=
:loop
if "%~1"=="" goto run
set ARGS=%ARGS% "%~1"
shift
goto loop
:run
mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.CheckBank "-Dexec.args=%ARGS%"
exit /b %ERRORLEVEL%
