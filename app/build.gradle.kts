plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// PJSIP (libpjsua2.so + classes Java geradas pelo SWIG) é compilado por tools/pjsip/build-pjsip.sh.
// Se não existir, o app compila mesmo assim e o backend SIP informa "biblioteca SIP não incluída".
val pjsipDir = rootProject.file("third_party/pjsip")
val hasPjsip = pjsipDir.resolve("java/org/pjsip/pjsua2/Endpoint.java").exists()

android {
    namespace = "br.com.accesscontrol"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "br.com.accesscontrol"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.3.0"
        buildConfigField("boolean", "HAS_PJSIP", hasPjsip.toString())
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Assinatura: configure signingConfigs com a sua keystore antes de distribuir.
            // Sem isso, o APK de release usa a chave de debug apenas para testes locais.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // Um APK por ABI: o celular só recebe a biblioteca nativa da própria arquitetura.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }

    sourceSets {
        getByName("main") {
            if (hasPjsip) {
                java.srcDir(pjsipDir.resolve("java"))
                kotlin.srcDir("src/pjsip/java")
                jniLibs.srcDir(pjsipDir.resolve("jniLibs"))
            }
        }
    }

    packaging {
        jniLibs.useLegacyPackaging = false
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // Compat de notificação (CallStyle), ServiceCompat etc.
    implementation(libs.androidx.core.ktx)
    // Ponto de entrada Compose em Activity.
    implementation(libs.androidx.activity.compose)
    // collectAsStateWithLifecycle (para de observar quando a tela não está visível).
    implementation(libs.androidx.lifecycle.runtime.compose)
    // Saber se o app está em primeiro plano (sonda de rede só com a tela visível).
    implementation(libs.androidx.lifecycle.process)
    // Instala o Baseline Profile no primeiro uso (abertura mais rápida).
    implementation(libs.androidx.profileinstaller)
    // UI: apenas foundation + ui (sem Material3 completo, sem ícones estendidos).
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)

    testImplementation(libs.junit)
}
