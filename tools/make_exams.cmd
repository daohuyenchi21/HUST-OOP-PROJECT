@echo off
rem Nhap ngan hang va tao hang loat de cuoi ky. Chay tai bat ky dau.
rem Vi du: tools\make_exams.cmd --import data\banks\IT3100-oop\IT3100-oop.json --approve-imported
cd /d "%~dp0.."
call tools\load_env.cmd
set ARGS=
:loop
if "%~1"=="" goto run
set ARGS=%ARGS% "%~1"
shift
goto loop
:run
mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.MakeExams "-Dexec.args=%ARGS%"
exit /b %ERRORLEVEL%
