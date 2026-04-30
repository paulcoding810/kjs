import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKotlinMultiplatformLibrary)
    alias(libs.plugins.skie)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.vanniktechMavenPublish)
    id("maven-publish")
    id("signing")
}

group = "com.paulcoding"
version = "0.1.0"

kotlin {
    android {
        namespace = "com.paulcoding.kjs.engine"
        compileSdk = libs.versions.android.compileSdk.get().toInt()

        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }

        // https://github.com/react-native-async-storage/async-storage/blob/ac228abd4aecee067f8f44a946e5a3221ad500a2/shared-storage/build.gradle.kts#L6

        withHostTest { isIncludeAndroidResources = true }

        /**
         * For some reason, device tests needs to be set up too, in order for test runner for
         * android to work correctly. Otherwise, it fails with missing android/Application class.
         */
        withDeviceTest {}
    }

    val xcf = XCFramework()
    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = true
            xcf.add(this)
        }
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlin.stdlib.common)
                implementation(libs.okio)
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.kotlinx.json)
                implementation(libs.ksoup)
            }
        }

        androidMain {
            dependencies {
                implementation(libs.rhino)
                implementation(libs.ktor.client.android)
                implementation(libs.slf4j.android)
            }
        }

        iosMain {
            dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.ktor.client.mock)
            }
        }

        getByName("androidHostTest") {
            dependencies {
                implementation(libs.kotlin.testJunit)
                implementation(libs.slf4j.nop)
            }
            configurations.all {
                exclude(group = "org.slf4j", module = "slf4j-android")
            }
        }
    }
}


mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
    coordinates(
        groupId = "com.paulcoding",
        artifactId = "kjs",
        version = "0.1.0"
    )

    pom {
        name = "KJS"
        description = "Kotlin Multiplatform JavaScript Engine"
        url = "https://github.com/paulcoding810/kjs"

        licenses {
            license {
                name = "MIT License"
                url = "https://opensource.org/licenses/MIT"
            }
        }

        developers {
            developer {
                id = "paulcoding810"
                name = "PaulCoding"
            }
        }

        scm {
            connection = "scm:git:git://github.com/paulcoding810/kjs.git"
            developerConnection = "scm:git:ssh://github.com/paulcoding810/kjs.git"
            url = "https://github.com/paulcoding810/kjs"
        }
    }
}

skie {
    features {
        enableFutureCombineExtensionPreview = true
        enableFlowCombineConvertorPreview = true
    }
    build {
        produceDistributableFramework()
    }
}
