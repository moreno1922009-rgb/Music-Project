#!/usr/bin/env bash
# Optional guest build for networks without JitPack. Android SDK 37, NDK 27.0.12077973, JDK 21.
# Keep dependency checkouts and local Gradle projects out of the source tree.
set -euo pipefail
cd "$(dirname "$0")/.."
root="$PWD"
deps="$(mktemp -d "${TMPDIR:-/tmp}/oceans-preview.XXXXXXXX")"
printf 'Compiling external sources in %s\n' "$deps"
cd "$deps"
checkout_source() {
    git init -q "$1"
    git -C "$1" fetch -q --depth 1 "https://github.com/$2.git" "$3"
    git -C "$1" checkout -q --detach FETCH_HEAD
    test "$(git -C "$1" rev-parse HEAD)" = "$3"
}
checkout_source newpipe TeamNewPipe/NewPipeExtractor c1336db34acf50bf3b3ef2ecbe195b2d49162631
checkout_source nano TeamNewPipe/nanojson e9d656ddb49a412a5a0a5d5ef20ca7ef09549996
checkout_source innertubex MetrolistGroup/innertubex 64c7df4d88d27e6964157b3b341f7ec70f88ea6e
checkout_source quack MetrolistGroup/quackjs d867d98f9f2562009399cdfecd67e626a086f878
checkout_source pinyin promeG/TinyPinyin c4c65b9c0c82cc8e60ef081e91f3cc66b7829dcc
checkout_source corner racra/smooth-corner-rect-android-compose 40e5456d8b35ccb43d2a4cfe7e340669a14c34b8
mkdir -p extpipe extpin extx extcurve/src/main/kotlin
cp -R corner/Smooth-corner-rect-library/src/main/java/racra extcurve/src/main/kotlin/
cat > local.gradle <<'GRADLE'
beforeSettings { s ->
  s.pluginManagement.resolutionStrategy.eachPlugin {
    if(requested.id.id=="com.google.dagger.hilt.android" && requested.version) useModule("com.google.dagger:hilt-android-gradle-plugin:"+requested.version)
    if(requested.id.id=="com.google.protobuf" && requested.version) useModule("com.google.protobuf:protobuf-gradle-plugin:"+requested.version)
  }
  s.pluginManagement.repositories { google(); mavenCentral(); gradlePluginPortal() }
}
settingsEvaluated { s ->
    s.dependencyResolutionManagement.repositories.removeAll { it.hasProperty('url') && it.url.host in ['maven-central.storage-download.googleapis.com','jitpack.io','maven.aliyun.com'] }
    ['extpipe','extpin','extcurve','extx'].each { name ->
      s.include(":"+name)
      s.project(":"+name).projectDir = new File(System.getProperty("oceans.deps"), name)
    }
}
allprojects { p ->
    p.configurations.configureEach {
        resolutionStrategy.dependencySubstitution {
            substitute module('com.github.TeamNewPipe:NewPipeExtractor:v0.25.2') using project(':extpipe')
            substitute module('com.github.promeG:tinypinyin:2.0.3') using project(':extpin')
            substitute module('com.github.racra:smooth-corner-rect-android-compose:v1.0.0') using project(':extcurve')
            substitute module('com.github.MetrolistGroup.innertubex:innertubex:v0.11.6') using project(':extx')
        }
    }
}
GRADLE

cat > extpipe/build.gradle <<'GRADLE'
apply plugin: 'java-library'
apply plugin: 'com.google.protobuf'
java {sourceCompatibility=JavaVersion.VERSION_11; targetCompatibility=JavaVersion.VERSION_11}
sourceSets.main {
  java.srcDirs '../newpipe/extractor/src/main/java','../newpipe/timeago-parser/src/main/java','../nano/src/main/java'
  proto.srcDir '../newpipe/extractor/src/main/proto'
}
dependencies {
  implementation 'com.google.code.findbugs:jsr305:3.0.2'
  implementation 'org.jsoup:jsoup:1.22.1'
  implementation 'com.google.protobuf:protobuf-javalite:4.33.5'
  implementation 'org.mozilla:rhino:1.8.1'
  implementation 'org.mozilla:rhino-engine:1.8.1'
}
protobuf {
  protoc { artifact = 'com.google.protobuf:protoc:4.33.5' }
  generateProtoTasks { all().each {task -> task.builtins { java {option 'lite'} } } }
}
jar { exclude '**/*.proto' }
GRADLE

cat > extpin/build.gradle <<'GRADLE'
apply plugin:'java-library'
java {sourceCompatibility=JavaVersion.VERSION_1_8; targetCompatibility=JavaVersion.VERSION_1_8}
sourceSets.main.java.srcDir '../pinyin/lib/src/main/java'
dependencies { implementation 'org.ahocorasick:ahocorasick:0.3.0' }
GRADLE

cat > extx/build.gradle <<'GRADLE'
apply plugin:'org.jetbrains.kotlin.multiplatform'
apply plugin:'org.jetbrains.kotlin.plugin.serialization'
kotlin {
  jvm()
  sourceSets {
    commonMain {
      kotlin.srcDirs '../innertubex/src/commonMain/kotlin','../quack/src/commonMain/kotlin'
      dependencies {
        api 'io.ktor:ktor-client-core:3.6.0'
        api 'org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0'
        api 'org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0'
      }
    }
    jvmMain { kotlin.srcDir '../innertubex/src/jvmCommonMain/kotlin' }
  }
}
GRADLE

cat > extcurve/build.gradle <<'GRADLE'
apply plugin: 'com.android.library'
android { namespace='racra.compose.smooth_corner_rect_library'; compileSdk=37; defaultConfig {minSdk=24}
}
dependencies { implementation 'androidx.compose.foundation:foundation:1.10.2' }
GRADLE

cd "$root"
./gradlew -I "$deps/local.gradle" -Doceans.deps="$deps" --no-configuration-cache \
    -POCEANS_SUPABASE_URL= -POCEANS_SUPABASE_PUBLISHABLE_KEY= \
    :app:assembleUniversalFossFast :app:assembleArm64FossFast
