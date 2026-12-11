#!/usr/bin/env bash
# 소스 컴파일 (결과: out/ 폴더)
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out
javac -encoding UTF-8 -d out $(find src test -name "*.java")
echo "컴파일 완료 → out/"
