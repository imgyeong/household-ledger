#!/usr/bin/env bash
# 컴파일 후 가계부 실행. 사용법: ./run.sh [데이터파일]
set -e
cd "$(dirname "$0")"
./build.sh > /dev/null
java -cp out ledger.Main "$@"
