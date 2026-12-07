#!/usr/bin/env sh
# Nạp file markdown tóm tắt lý thuyết vào các chương (tên file = tên chủ đề). Chạy tại thư mục PROJECT.
# Ví dụ: tools/import_summaries.sh data/summaries/IT3100-oop        (thêm --check để chỉ kiểm tra)
# Tham số: --db --course --check
cd "$(dirname "$0")/.." || exit 2
args=""
for a in "$@"; do args="$args \"$a\""; done
exec mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.ImportSummaries "-Dexec.args=$args"
