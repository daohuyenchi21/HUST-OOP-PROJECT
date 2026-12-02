#!/usr/bin/env sh
# Nhập ngân hàng và tạo hàng loạt đề cuối kỳ. Chạy tại thư mục PROJECT.
# Ví dụ: tools/make_exams.sh --import data/banks/IT3100-oop/IT3100-oop.json --approve-imported
#        DATABASE_URL=postgresql://... SMARTEXAM_ADMIN_PASSWORD=... tools/make_exams.sh --exams 10
# Tham số: --db --course --import --approve-imported --exams --count --minutes --prefix --seed
cd "$(dirname "$0")/.." || exit 2
args=""
for a in "$@"; do args="$args \"$a\""; done
exec mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.MakeExams "-Dexec.args=$args"
