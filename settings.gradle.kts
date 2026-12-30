pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "TallerApp"
include(":app", ":core")
// La Aurora de mentira solo existe en la prueba en teléfono, que es la única que pone NUMERO_VERSION.
if (System.getenv("NUMERO_VERSION") != null) {
    include(":llamador")
    project(":llamador").projectDir = file("pruebas/telefono/llamador")
}
