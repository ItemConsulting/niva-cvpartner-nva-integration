import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  kotlin("jvm") version "2.4.21"
  id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
  id("com.microsoft.azure.azurefunctions") version "1.18.0"
  application
}

group = "no.niva"
version = "1.0-SNAPSHOT"

repositories {
  mavenCentral()
}

dependencies {
  implementation("com.github.kittinunf.fuel:fuel:2.3.1")
  implementation("com.github.kittinunf.fuel:fuel-jackson:2.3.1")
  implementation(platform("com.fasterxml.jackson:jackson-bom:2.22.4"))
  implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
  implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
  implementation(kotlin("reflect"))
  implementation("com.microsoft.azure.functions:azure-functions-java-library:3.3.0")
  testImplementation(kotlin("test"))
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
  environment("tagIdNva", "test")
  environment("cvtoken", "test")
  // A closed local port too, so a write that slipped past the dry run would fail instead of returning the dry-run result
  environment("cvPartnerUrl", "http://127.0.0.1:9")
  // Tests run with the default, which must be a dry run
  environment.remove("dryRun")
  // A closed local port, so no test reaches the real NVA API
  environment("NVA_BASE_URL", "http://127.0.0.1:9")
  useJUnitPlatform()
}

java {
  sourceCompatibility = JavaVersion.VERSION_21
  targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
  compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
}

application {
  mainClass.set("no.niva.cvpartner.nva.MainKt")
}

azurefunctions {
  subscription = project.findProperty("azure.subscription") as? String
  resourceGroup = project.findProperty("azure.resourcegroup") as? String
  appName = "Nva-CVPartner-Integration"
  pricingTier = "Consumption"
  region = "norwayeast"
  setRuntime(
    closureOf<com.microsoft.azure.gradle.configuration.GradleRuntimeConfig> {
      os("Windows")
      javaVersion("21")
    },
  )

  setAuth(
    closureOf<com.microsoft.azure.gradle.auth.GradleAuthConfig> {
      type = "azure_cli"
    },
  )
}
