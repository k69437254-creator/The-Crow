pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "The-Crow"
include(":app")

gradle.buildFinished {
    failure?.let { f ->
        val chain = generateSequence(f) { it.cause }.take(8)
            .joinToString(" <- ") { (it.message ?: it.javaClass.name) }
            .replace("%", "%25").replace("\n", " | ").replace("\r", "").take(3500)
        println("::error title=Crow build failure::" + chain)
    }
}
