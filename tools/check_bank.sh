#!/usr/bin/env sh
# Kiểm tra ngân hàng câu hỏi (TXT/JSON). Chạy tại thư mục PROJECT.
# Ví dụ: tools/check_bank.sh data/samples
#        tools/check_bank.sh --db smartexam.db --strict bank/mon-moi.txt
# Xem đầy đủ: tools/check_bank.sh --help
cd "$(dirname "$0")/.." || exit 2
args=""
for a in "$@"; do args="$args \"$a\""; done
exec mvn -q compile exec:java -Dexec.mainClass=com.smartexam.tools.CheckBank "-Dexec.args=$args"
