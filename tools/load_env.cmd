@echo off
rem Doc neon.env (KEY=VALUE, dong bat dau bang # la ghi chu) vao bien moi truong cua cua so hien tai.
if not exist "%~dp0..\neon.env" goto :eof
for /f "usebackq eol=# tokens=1* delims==" %%A in ("%~dp0..\neon.env") do set "%%A=%%B"
