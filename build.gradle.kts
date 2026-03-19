import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
  kotlin("jvm") version "1.6.20"
  id("org.jlleitschuh.gradle.ktlint") version "10.3.0"
  id("com.microsoft.azure.azurefunctions") version "1.12.1"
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
  implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.13.3")
  implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.13.3")
  implementation("io.github.microutils:kotlin-logging-jvm:2.1.21")
  implementation("org.slf4j:slf4j-simple:1.7.36")
  implementation("com.microsoft.azure.functions:azure-functions-java-library:3.0.0")
  testImplementation("org.jetbrains.kotlin:kotlin-test:1.6.21")
}

tasks.test {
  environment("tagIdNva", "test")
  environment("cvtoken", "test")
  environment("cvPartnerUrl", "test")
  useJUnitPlatform()
}

tasks.withType<KotlinCompile> {
  kotlinOptions.jvmTarget = "1.8"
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
    }
  )

  setAuth(
    closureOf<com.microsoft.azure.gradle.auth.GradleAuthConfig> {
      type = "azure_cli"
    }
  )
}
