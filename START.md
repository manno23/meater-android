Use the existing /workspace/meater-android checkout in this isolated environment. Do not create a worktree unless explicitly requested. Run in Bash:
cd /workspace/meater-android
source /workspace/android/env.sh
gradle -Pkotlin.compiler.execution.strategy=in-process --max-workers=4 :app:testDebugUnitTest :app:assembleDebug
Check the test XML in app/build/test-results/testDebugUnitTest and verify the APK with "$ANDROID_HOME/build-tools/34.0.0/apksigner" verify app/build/outputs/apk/debug/app-debug.apk. No server is needed. Live BLE validation requires a device and probe.
