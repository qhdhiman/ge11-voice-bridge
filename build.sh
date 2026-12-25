#!/bin/bash
# 构建音乐语音桥（debug 签名），产物输出到 dist/音乐语音桥-v<versionName>.apk
# versionName 在 app/build.gradle 里维护，每次发版先改它。
set -e
cd "$(dirname "$0")"

# 1) Java：优先使用已配置的 JAVA_HOME；否则尝试 Android Studio 自带 JBR / 系统候选
if [ -z "$JAVA_HOME" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
  for cand in "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
              "/usr/lib/jvm/java-17-openjdk-amd64" \
              "/Library/Java/JavaVirtualMachines/*/Contents/Home"; do
    for j in $cand; do
      if [ -x "$j/bin/java" ]; then export JAVA_HOME="$j"; break 2; fi
    done
  done
fi

# 2) Gradle：优先 GRADLE_BIN；其次项目 gradlew / PATH 中的 gradle；最后自动找 ~/.gradle 里的 7.6.3 发行版
if [ -n "$GRADLE_BIN" ] && [ -x "$GRADLE_BIN" ]; then
  GR="$GRADLE_BIN"
elif [ -x "./gradlew" ]; then
  GR="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
  GR=gradle
else
  GR=$(ls -d "$HOME"/.gradle/wrapper/dists/gradle-7.6.3-bin/*/gradle-7.6.3/bin/gradle 2>/dev/null | head -1 || true)
fi
if [ -z "$GR" ]; then
  echo "未找到 Gradle（需要 Gradle 7.6.x）：请安装 gradle、生成 gradlew，或设置 GRADLE_BIN=/path/to/gradle" >&2
  exit 1
fi

"$GR" -Dorg.gradle.native=false --no-daemon :app:assembleDebug

VER=$(grep -oE "versionName '[^']+'" app/build.gradle | awk '{print $2}' | tr -d "'")
OUT="dist/音乐语音桥-v${VER}.apk"
mkdir -p "$(dirname "$OUT")"
cp app/build/outputs/apk/debug/app-debug.apk "$OUT"
echo "==> $OUT  (versionName=$VER)"
