@echo off
rem Nap file markdown tom tat ly thuyet vao cac chuong. Chay tai bat ky dau; doc neon.env (tuc ghi vao Neon that neu co).
rem Vi du: tools\import_summaries.cmd data\summaries\IT3100-oop       (them --check de chi kiem tra)
cd /d "%~dp0.."
call tools\load_env.cmd
set ARGS=
:loop
if "%~1"=="" goto run
set ARGS=%ARGS% "%~1"
shift
goto loop
:run
mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.ImportSummaries "-Dexec.args=%ARGS%"
exit /b %ERRORLEVEL%
