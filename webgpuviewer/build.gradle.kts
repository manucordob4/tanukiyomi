// Adapted from https://github.com/mpreg-ca/webgpuviewer (tag 60)
// Copyright 2026 w, MIT
// Tanukiyomi-specific file: the high quality renderer's library, kept here so its transitions can be changed
plugins {
    alias(mihonx.plugins.android.library)
    alias(mihonx.plugins.compose)
}

android {
    namespace = "ca.mpreg.webgpuviewer"

    defaultConfig {
        consumerProguardFiles("proguard-rules.txt")

        externalNativeBuild {
            cmake {
                cppFlags("-O3 -flto")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

dependencies {
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.core)
    implementation(sylibs.androidx.window)
    implementation(libs.androidx.compose.foundation)
    // ComposePageHost installs the view-tree owners its off-window children need.
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(sylibs.androidx.savedstate)

    api(sylibs.androidx.webgpu)
}
