rootProject.name = "Java-Learning"

fun discover(dir: File, prefix: List<String> = emptyList()) {
    val ignored = listOf("build", "out", "src", "include", ".gradle", ".idea")
    dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") && !ignored.contains(it.name) }?.forEach { subDir ->
        val currentStack = prefix + subDir.name.replace(" ", "").lowercase()

        if (File(subDir, "build.gradle.kts").exists()) {
            val flatName = currentStack.joinToString("-")

            // 1. Register Java Project
            include(flatName)
            project(":$flatName").projectDir = subDir

            // 2. Register C++ Project for the SAME directory (The Android way)
            if (File(subDir, "src/main/cpp").exists()) {
                val nativeName = "$flatName-native"
                include(nativeName)
                project(":$nativeName").projectDir = subDir
            }
        } else {
            discover(subDir, currentStack)
        }
    }
}

discover(file("Projects"))
discover(file("libs/custom"))
