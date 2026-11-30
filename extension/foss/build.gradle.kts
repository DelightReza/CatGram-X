plugins {
  id("java-toolchain-convention")
  id(libs.plugins.android.library.get().pluginId)
  id("tgx-module")
}

dependencies {
  // FOSS extension uses bridge interfaces (minimal dependency for compatibility)
  api(project(":extension:bridge"))
  implementation(project(":tdlib"))
}

android {
  namespace = "tgx.extension.foss"
}