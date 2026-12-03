@echo off
rem Chay web. Neu neon.env co DATABASE_URL thi dung Neon, khong thi dung smartexam.db (SQLite).
cd /d "%~dp0.."
call tools\load_env.cmd
if defined DATABASE_URL (echo [SmartExam] Dang dung NEON Postgres) else (echo [SmartExam] Dang dung SQLite smartexam.db)
mvn -q exec:java
