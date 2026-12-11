#!/usr/bin/env bash
# 컴파일 후 자동 테스트 실행
set -e
cd "$(dirname "$0")"
./build.sh > /dev/null
java -cp out ledger.LedgerTest
