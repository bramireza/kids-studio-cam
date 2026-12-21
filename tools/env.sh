#!/usr/bin/env bash
# Relative toolchain resolver for kids-studio-cam-workspace
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TOOLCHAIN="${TOOLCHAIN:-$(dirname "$REPO_ROOT")}"

export ANDROID_HOME="${ANDROID_HOME:-$TOOLCHAIN/sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
export ANDROID_USER_HOME="${ANDROID_USER_HOME:-$TOOLCHAIN/android-home}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$TOOLCHAIN/gradle-home}"
export GRADLE_BIN="${GRADLE_BIN:-$TOOLCHAIN/gradle-home/gradle-8.10.2/bin/gradle}"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$TOOLCHAIN/gradle-home/gradle-8.10.2/bin:$PATH"
