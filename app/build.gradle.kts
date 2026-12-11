plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

// Endereço do seu Trackify e id do app. Vêm do GitHub Actions (variáveis do repositório)
// ou do gradle.properties / linha de comando (-Ptrackify.url=...) para compilar no computador.
fun config(env: String, prop: String, padrao: String) =
    (System.getenv(env)?.takeIf { it.isNotBlank() } ?: (findProperty(prop) as String?)?.takeIf { it.isNotBlank() } ?: padrao)

val trackifyUrl = config("TRACKIFY_URL", "trackify.url", "https://trackify.exemplo.workers.dev").trimEnd('/')
val trackifyAppId = config("TRACKIFY_APP_ID", "trackify.appId", "app.trackify")

android {
    namespace = "app.trackify"
    compileSdk = 34

    defaultConfig {
        applicationId = trackifyAppId
        minSdk = 26
        targetSdk = 34
        // O número da versão vem do GitHub Actions (cada build sobe 1), para o Android aceitar a atualização.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        buildConfigField("String", "TRACKIFY_URL", "\"$trackifyUrl\"")
    }

    buildFeatures {
        buildConfig = true
    }

    // Chave de assinatura: precisa ser sempre a mesma para cada versão nova instalar por cima da anterior.
    // No GitHub Actions ela vem dos segredos do repositório (veja o README). Nunca suba o arquivo .jks.
    val chave = System.getenv("TRACKIFY_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (chave != null) {
            create("fixa") {
                storeFile = chave
                storePassword = System.getenv("TRACKIFY_KEYSTORE_SENHA")
                keyAlias = System.getenv("TRACKIFY_KEY_ALIAS") ?: "trackify"
                keyPassword = System.getenv("TRACKIFY_KEY_SENHA") ?: System.getenv("TRACKIFY_KEYSTORE_SENHA")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Sem a chave (compilando no computador), o release sai com a chave de debug, só para testar.
            signingConfig = if (chave != null) signingConfigs.getByName("fixa") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
