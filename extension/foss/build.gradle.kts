plugins {
  id("java-toolchain-convention")
  id(libs.plugins.android.library.get().pluginId)
  id("tgx-module")
}

dependencies {
  api(project(":extension:bridge"))
  implementation(libs.okhttp.legacy)
  implementation(project(":tdlib"))
}

android {
  namespace = "tgx.extension.foss"
}