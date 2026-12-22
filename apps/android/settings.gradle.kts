pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "GoreeCloudViewer"
include(":app", ":gc-ui-compose")
project(":gc-ui-compose").projectDir = file("../../third_party/gc-ui/android/material3-expressive/gc-ui-compose")
