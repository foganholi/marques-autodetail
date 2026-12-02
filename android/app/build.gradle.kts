import java.net.URI

plugins { id("com.android.application") }

val onlineApiUrl = providers.gradleProperty("eliteApiUrl")
    .orElse("https://configure.example/api/")
    .get()

val validarEndpointOnline = tasks.register("validarEndpointOnline") {
    doLast {
        val uri = URI(onlineApiUrl)
        require(uri.scheme == "https" && uri.host != null &&
            uri.host != "configure.example" && uri.host != "localhost" &&
            uri.host != "10.0.2.2" && uri.path == "/api/" &&
            uri.query == null && uri.fragment == null && uri.userInfo == null) {
            "Informe -PeliteApiUrl=https://SEU_HOST/api/ para gerar o APK conectado ao servidor."
        }
    }
}

android {
    namespace = "com.MatheusFoganholi.marquesautodetail"
    compileSdk { version = release(36) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.MatheusFoganholi.marquesautodetail"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/api/\"")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".e2e"
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:18081/api/\"")
            signingConfig = signingConfigs.getByName("debug")
            enableAndroidTestCoverage = true
        }
        // Variante para usar o app com a API local, sem o proxy das jornadas E2E.
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:18090/api/\"")
            enableAndroidTestCoverage = false
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // APK de apresentação instalado diretamente no Android, conectado por HTTPS à VPS.
        create("online") {
            initWith(getByName("release"))
            applicationIdSuffix = ".online"
            versionNameSuffix = "-catalogo2"
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            enableAndroidTestCoverage = false
            buildConfigField("String", "API_BASE_URL", "\"$onlineApiUrl\"")
            matchingFallbacks += listOf("release", "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures { buildConfig = true }
}

tasks.matching { it.name == "preOnlineBuild" }.configureEach {
    dependsOn(validarEndpointOnline)
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.8.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.2.0")
    implementation("androidx.core:core-ktx:1.10.1")
    implementation("com.google.android.material:material:1.10.0")

    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
