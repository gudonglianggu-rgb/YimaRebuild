#!/bin/sh
cd "$(dirname "$0")"
JAVA_OPTS="-Xmx2048m" exec java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain "$@"
