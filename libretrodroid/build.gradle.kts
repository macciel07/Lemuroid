// LibretroDroid (GPL-3.0) at ff29deb257cf835d20a44676f1c84c374778e855, plus the libretro sensor interface.
// oboe and libretro-common are checked out by the workflow, see .github/workflows/build.yml.
plugins {
    id("com.android.library")
    id("kotlin-android")
}

android {
    namespace = "com.swordfish.libretrodroid"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments("-DANDROID_STL=c++_static")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(kotlin(deps.libs.kotlin.stdlib))
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.5.1")
    implementation("androidx.graphics:graphics-core:1.1.0-beta01")
}
