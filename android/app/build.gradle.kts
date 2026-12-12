import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.kotlinx.kover)
}

val catalogOrigin = providers.gradleProperty("zapomni.catalogBaseUrl")
    .orElse("https://153.80.185.223")
    .map { value ->
        val uri = URI.create(value)
        require(
            uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
                uri.query == null && uri.fragment == null && uri.path in listOf("", "/"),
        ) { "zapomni.catalogBaseUrl must be an HTTPS origin" }
        uri.toASCIIString().trimEnd('/')
    }.get()

android {
    namespace = "com.example.cartproject"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.cartproject"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "1.0-rc.3"
        buildConfigField("String", "CATALOG_BASE_URL", "\"$catalogOrigin\"")

        testInstrumentationRunner = "com.example.cartproject.ZapomniTestRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

kover {
    reports {
        filters {
            includes {
                classes("com.example.cartproject.presentation.*")
            }
            excludes {
                classes(
                    "com.example.cartproject.presentation.components.*",
                    "com.example.cartproject.presentation.navigation.*",
                    "com.example.cartproject.presentation.theme.*",
                    "com.example.cartproject.presentation.*ScreenKt*",
                    "com.example.cartproject.presentation.settings.ReminderSettingsKt*",
                    "com.example.cartproject.presentation.*ComposableSingletons*",
                )
            }
        }
        variant("debug") {
            verify {
                rule {
                    minBound(60)
                }
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":domain"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.compose)
    ksp(libs.hilt.compiler)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.hilt.testing)
    kspAndroidTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
