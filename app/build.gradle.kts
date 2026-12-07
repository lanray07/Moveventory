import java.net.URI
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}
val ownerSigning=listOf("MOVEVENTORY_SIGNING_STORE","MOVEVENTORY_SIGNING_STORE_PASSWORD","MOVEVENTORY_SIGNING_ALIAS","MOVEVENTORY_SIGNING_KEY_PASSWORD").map { providers.environmentVariable(it).orNull }
fun configLiteral(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "").replace("\r", "") + "\""
require(ownerSigning.all { it.isNullOrEmpty() } || ownerSigning.all { !it.isNullOrEmpty() }) { "Provide all four MOVEVENTORY_SIGNING variables, or leave all four unset for an unsigned release." }
android {
    namespace = "com.moveventory.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.moveventory.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "0.6.1"
        buildConfigField("String", "BILLING_VERIFIER_URL", configLiteral(providers.environmentVariable("MOVEVENTORY_BILLING_VERIFIER_URL").orNull ?: ""))
        buildConfigField("String", "BILLING_PUBLIC_KEY", configLiteral(providers.environmentVariable("MOVEVENTORY_BILLING_PUBLIC_KEY").orNull ?: ""))
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true; buildConfig = true }
    signingConfigs {
        if(ownerSigning.all { !it.isNullOrEmpty() }) create("ownerRelease") {
            storeFile=file(ownerSigning[0]!!); storePassword=ownerSigning[1]; keyAlias=ownerSigning[2]; keyPassword=ownerSigning[3]
        }
    }
    bundle { language { enableSplit=false } }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-dev" }
        release { isMinifyEnabled = false; signingConfig=signingConfigs.findByName("ownerRelease") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
tasks.register("validateProductionBilling") {
    doLast {
        val endpoint = providers.environmentVariable("MOVEVENTORY_BILLING_VERIFIER_URL").orNull ?: ""
        val uri = URI(endpoint)
        require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null) { "Configure the approved production HTTPS receipt verifier before preparing a production candidate." }
        val publicKey = providers.environmentVariable("MOVEVENTORY_BILLING_PUBLIC_KEY").orNull ?: ""
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)))
        require((key as RSAPublicKey).modulus.bitLength() >= 3072) { "Use the production verifier's RSA-3072 or stronger public key." }
        require(file("src/main/assets/AppstoreAuthenticationKey.pem").isFile) { "Amazon's app-specific public authentication key is missing." }
        println("Production billing configuration syntax passed. Deployed-service, receipt and store-sandbox checks remain mandatory.")
    }
}
dependencies {
    implementation("com.amazon.device:amazon-appstore-sdk:3.0.9")
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.code.gson:gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
