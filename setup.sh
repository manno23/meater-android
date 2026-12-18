#!/bin/bash
set -eu
mkdir -p /workspace/android
cd /workspace/android
set -e
fetch(){ if ! echo "$3  $2" | "$4" -c - 2>/dev/null; then curl -fsSL "$1" -o "$2"; fi; echo "$3  $2" | "$4" -c -; }
fetch https://dl.google.com/android/repository/platform-35_r02.zip p.zip 0bb560a90a7a2cbd0dd8348224d518b638fe7949 sha1sum &
p=$!
fetch https://dl.google.com/android/repository/build-tools_r34-linux.zip b.zip d6d58e0c6925a9e4d9a541e84cd1f405c2f9d2a9 sha1sum &
b=$!
url=https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.14%2B7/OpenJDK17U-jdk_x64_linux_hotspot_17.0.14_7.tar.gz
fetch "$url" j.tar.gz a3af83983fb94dd7d11b13ba2dba0fb6819dc2caaf87e6937afd22ad4680ae9a sha256sum &
j=$!
wait $p; wait $b; wait $j
fetch https://services.gradle.org/distributions/gradle-8.10.2-bin.zip g.zip 31c55713e40233a8303827ceb42ca48a47267a0ad4bab9177123121e71524c26 sha256sum
[ -x gradle-8.10.2/bin/gradle ] || unzip -qo g.zip
mkdir -p jdk build-tools platforms
mkdir -p user/.android
[ -x jdk/bin/javac ] || tar xzf j.tar.gz --strip-components=1 -C jdk
[ -f platforms/android-35/android.jar ] || unzip -qo p.zip -d platforms
if [ ! -x build-tools/34.0.0/aapt2 ]; then
unzip -qo b.zip -d build-tools
mv build-tools/android-14 build-tools/34.0.0
fi
cat > env.sh <<'ENV'
export ANDROID_HOME=/workspace/android JAVA_HOME=/workspace/android/jdk GRADLE_USER_HOME=/workspace/android/cache
export ANDROID_USER_HOME=/workspace/android/user/.android ANDROID_SDK_HOME=/workspace/android/user
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/gradle-8.10.2/bin:$PATH"
export GRADLE_OPTS="$(python3 -c 'import urllib.parse as u,os;p=u.urlparse(os.getenv("HTTPS_PROXY",""));print(" ".join(f"-D{x}.proxyHost={p.hostname} -D{x}.proxyPort={p.port}" for x in ("http","https")) if p.hostname else "")') -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
ENV
source ./env.sh
javac -version
gradle --version
test -f platforms/android-35/android.jar
test -x build-tools/34.0.0/aapt2
