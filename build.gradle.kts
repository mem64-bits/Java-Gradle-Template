import org.gradle.language.cpp.tasks.CppCompile
import org.gradle.nativeplatform.tasks.LinkSharedLibrary
import org.gradle.nativeplatform.toolchain.VisualCpp

plugins {
    java
    application
}

allprojects {
    group = "com.github.mem64bits"
    version = "1.0.0"
    repositories { mavenCentral() }
}

subprojects {
    val flatName = project.name
    val isNative = flatName.endsWith("-native")
    val baseName = flatName.removeSuffix("-native")

    val packageSuffix = baseName.replace("-", ".")
    val folderHierarchy = baseName.replace("-", "/")
    val fullPackagePath = "com.github.mem64bits.$packageSuffix"
    val mainClassPath = "$fullPackagePath.Main"

    if (!isNative && file("src/main/java").exists()) {
        apply(plugin = "java")

        val isProjectFolder = project.projectDir.path.contains("Projects", ignoreCase = true)
        val hasMain = file("src/main/java/${fullPackagePath.replace(".", "/")}/Main.java").exists()

        if (isProjectFolder && hasMain) {
            apply(plugin = "application")
            application {
                mainClass.set(mainClassPath)
                applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
            }
        }

        java { toolchain { languageVersion.set(JavaLanguageVersion.of(25)) } }

        tasks.jar {
            archiveFileName.set("$fullPackagePath.jar")
            manifest {
                attributes(
                    "Main-Class" to mainClassPath,
                    "Implementation-Title" to project.name,
                    "Implementation-Version" to project.version,
                    "Implementation-Vendor" to "mem64bits"
                )
            }

            val outDir = if (project.plugins.hasPlugin("application")) {
                rootProject.layout.projectDirectory.dir("out/binaries/com/github/mem64bits/$folderHierarchy")
            } else {
                rootProject.layout.projectDirectory.dir("out/libraries/com/github/mem64bits/$folderHierarchy")
            }
            destinationDirectory.set(outDir)

            if (project.plugins.hasPlugin("application")) {
                duplicatesStrategy = DuplicatesStrategy.EXCLUDE
                from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) })
            }

            if (rootProject.findProject(":$flatName-native") != null) {
                dependsOn(":$flatName-native:assemble")
            }
        }

        val createLaunchers by tasks.registering {
            onlyIf { project.plugins.hasPlugin("application") }
            dependsOn(tasks.jar)
            val jarTask = tasks.jar.get()
            doLast {
                val outDir = jarTask.destinationDirectory.get().asFile
                val jarName = jarTask.archiveFileName.get()
                File(outDir, "${project.name}.bat").writeText("@echo off\njava --enable-native-access=ALL-UNNAMED -jar \"%~dp0$jarName\"\npause")
                val shFile = File(outDir, "${project.name}.sh")
                shFile.writeText($$"#!/bin/sh\nDIR=\"$(cd \"$(dirname \"$0\")\" && pwd)\"\njava --enable-native-access=ALL-UNNAMED -jar \"$DIR/$$jarName\"")
                shFile.setExecutable(true, false)
            }
        }
        tasks.jar { finalizedBy(createLaunchers) }
    }

    if (isNative) {
        apply(plugin = "cpp-library")

        configure<org.gradle.language.cpp.CppLibrary> {
            linkage.set(listOf(Linkage.SHARED))
            source.from(file("src/main/cpp"))
            privateHeaders.from(file("src/main/cpp/include"))
        }

        tasks.withType<CppCompile>().configureEach {
            compilerArgs.add("-std=c++23")

            // Use .map to lazily evaluate the toolchain type without calling .get()
            compilerArgs.addAll(toolChain.map { tc ->
                if (tc is VisualCpp) {
                    // MSVC Optimized Performance & Strictness
                    listOf(
                        "/W4", "/permissive-", "/utf-8", "/Zc:__cplusplus", "/Zc:inline",
                        "/O2", "/Oi", "/Gy", "/arch:AVX2", "/GL", "/Gw",
                        "/D_CRT_SECURE_NO_WARNINGS", "/DNOMINMAX", "/DNDEBUG"
                    )
                } else {                    // GCC/Clang Optimized Performance & Strictness
                    listOf(
                        "-Wall", "-Wextra", "-Wshadow", "-Wdouble-promotion",
                        "-O3", "-mavx2", "-mfma", "-flto",
                        "-ffunction-sections", "-fdata-sections",
                        "-DNDEBUG"
                    )
                }
            })
        }

        tasks.withType<LinkSharedLibrary>().configureEach {
            linkerArgs.addAll(toolChain.map { tc ->
                if (tc is VisualCpp) {
                    listOf("/LTCG", "/OPT:REF", "/OPT:ICF", "/INCREMENTAL:NO")
                } else {
                    val args = mutableListOf("-flto", "-Wl,--as-needed", "-Wl,--gc-sections")

                    if (!System.getProperty("os.name").lowercase().contains("win")) {
                        args.addAll(listOf("-lm", "-ldl", "-lpthread"))
                    }
                    args
                }
            })
        }

        val deployNative by tasks.registering(Copy::class) {
            dependsOn(tasks.withType<LinkSharedLibrary>())
            from(layout.buildDirectory.dir("lib/main/release"))
            into(rootProject.layout.projectDirectory.dir("out/binaries/com/github/mem64bits/$folderHierarchy"))
        }

        tasks.named("assemble") { finalizedBy(deployNative) }
    }
}

tasks.register("createProject") {
    group = "automation"
    val newModuleProvider = providers.gradleProperty("newModule")
    doLast {
        val inputPath = newModuleProvider.orNull ?: throw GradleException("Use -PnewModule='Path'")
        val sanitizedProjectName = inputPath.replace(" ", "").lowercase().replace("/", "-")
        val packageSuffix = sanitizedProjectName.replace("-", ".")
        val fullPackage = "com.github.mem64bits.$packageSuffix"
        val targetDir = File(rootProject.projectDir, "Projects/$inputPath")
        val javaSrcDir = File(targetDir, "src/main/java/${fullPackage.replace(".", "/")}")

        javaSrcDir.mkdirs()
        File(targetDir, "build.gradle.kts").writeText("// Pure Java Module\n")
        File(javaSrcDir, "Main.java").writeText("""
            package $fullPackage;
            public class Main {
                public static void main(String[] args) {
                    System.out.println("Java Project Online: $fullPackage");
                }
            }
        """.trimIndent())
        println("\nCreated Java Module in: Projects/$inputPath")
    }
}

tasks.register("createNativeProject") {
    group = "automation"
    val newModuleProvider = providers.gradleProperty("newModule")
    doLast {
        val inputPath = newModuleProvider.orNull ?: throw GradleException("Use -PnewModule='Path'")
        val sanitizedProjectName = inputPath.replace(" ", "").lowercase().replace("/", "-")
        val packageSuffix = sanitizedProjectName.replace("-", ".")
        val fullPackage = "com.github.mem64bits.$packageSuffix"
        val targetDir = File(rootProject.projectDir, "Projects/$inputPath")
        val javaSrcDir = File(targetDir, "src/main/java/${fullPackage.replace(".", "/")}")
        val cppSrcDir = File(targetDir, "src/main/cpp")
        val cppIncDir = File(targetDir, "src/main/cpp/include")

        javaSrcDir.mkdirs()
        cppSrcDir.mkdirs()
        cppIncDir.mkdirs()

        File(targetDir, "build.gradle.kts").writeText("// Hybrid Panama Module\n")
        File(javaSrcDir, "Main.java").writeText("""
            package $fullPackage;
            import java.lang.foreign.*;
            import java.lang.invoke.MethodHandle;
            import java.nio.file.Path;
            import java.nio.file.Paths;

            public class Main {
                public static void main(String[] args) throws Throwable {
                    System.out.println("Panama Hybrid Module Online: $fullPackage");
                    String rawName = "$sanitizedProjectName-native";
                    String libName = System.getProperty("os.name").toLowerCase().contains("win") ? rawName + ".dll" : "lib" + rawName + ".so";
                    Path libPath = Paths.get(System.getProperty("user.dir"), libName).toAbsolutePath();
                    try {
                        System.load(libPath.toString());
                        System.out.println("[Java] Successfully linked to " + libName);
                        Linker linker = Linker.nativeLinker();
                        SymbolLookup lookup = SymbolLookup.loaderLookup();
                        MethodHandle process = linker.downcallHandle(
                            lookup.find("process_data").orElseThrow(),
                            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT)
                        );
                        int result = (int) process.invokeExact(100);
                        System.out.println("[C++] Native function returned: " + result);
                    } catch (UnsatisfiedLinkError e) {
                        System.err.println("Could not find library at: " + libPath);
                    }
                }
            }
        """.trimIndent())

        File(cppIncDir, "bridge.h").writeText("#pragma once\nextern \"C\" { __declspec(dllexport) int process_data(int value); }\n")
        File(cppSrcDir, "bridge.cpp").writeText("#include \"bridge.h\"\n#include <iostream>\nextern \"C\" { int process_data(int value) { return value * 10; } }\n")
        println("\nCreated Hybrid Module in: Projects/$inputPath")
    }
}

tasks.register("buildAll") {
    group = "build"
    dependsOn(subprojects.mapNotNull { it.tasks.findByName("jar") ?: it.tasks.findByName("assemble") })
}

tasks.register<GradleBuild>("runProject") {
    group = "application"
    description = "Runs one runnable module. Use -Pmodule='project-path' (example: testing-helloworld)."

    val moduleProvider = providers.gradleProperty("module")

    doFirst {
        val rawModule = moduleProvider.orNull?.trim().orEmpty()
        if (rawModule.isEmpty()) {
            throw GradleException(
                "Missing module. Use -Pmodule='testing-helloworld' or -Pmodule=':testing-helloworld'."
            )
        }

        val modulePath = if (rawModule.startsWith(":")) rawModule else ":$rawModule"
        val targetProject = rootProject.findProject(modulePath)
            ?: throw GradleException(
                "Module '$modulePath' was not found. Run './gradlew projects' to list available modules."
            )

        if (targetProject.tasks.findByName("run") == null) {
            throw GradleException(
                "Module '$modulePath' is not runnable (no ':run' task). Build it with '$modulePath:jar' or choose an application module."
            )
        }

        tasks = listOf("$modulePath:run")
    }
}
