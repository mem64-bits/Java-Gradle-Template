# Java-Learning

This is a multi-project repository for learning Java built with Gradle.
Projects are built as jar packages and can be used as modular dependencies for other projects.

Support for Gradle libraries is included in the `build.gradle.kts` file of each project.
Versions are controlled by `gradle/libs.versions.toml` in the root directory of the repository.
You can also create your own libraries in `libs/custom` and add them to the `build.gradle.kts` file of the project you want to use them in.

By placing custom libraries in `libs/custom`, you can use them globally throughout all projects
and also compile them to `.jar` (in `/out/libraries`) for use in other projects or applications.

Drag and drop support is included in the main `build.gradle.kts` file allowing
for any `.jar` library to be accessible after moving it to the `libs/external` folder.

## Requirements
- Java 25 (toolchain target in Gradle)
- Gradle Wrapper (`gradlew` / `gradlew.bat` included)
- C++ toolchain only if building native modules (`src/main/cpp`) ()

## How module discovery works
The repository auto-discovers modules from:
- `Projects/`
- `libs/custom/`

Any directory that contains `build.gradle.kts` is registered as a Gradle module.
Module names are flattened from folder paths (example: `Projects/System/SystemInfo` -> `:system-systeminfo`).
If a module also contains `src/main/cpp`, an extra native module is registered automatically with `-native` suffix.

## Output locations
- Application jars (projects with `Main.java`) -> `out/binaries/com/github/mem64bits/...`
- Library jars (no runnable `Main.java`) -> `out/libraries/com/github/mem64bits/...`
- Native shared libraries (`.dll` / `.so`) -> copied to matching `out/binaries/...` folder

## Build Commands
- `./gradlew buildAll` -: Builds all discovered modules and creates jars/native outputs.
- `./gradlew createProject -PnewModule="Example/HelloWorld"` -: Creates a new Java module inside `Projects` with package and starter `Main.java`.
- `./gradlew createNativeProject -PnewModule="Example/NativeHello"` -: Creates a Java + C++ (Panama-style) hybrid module with starter bridge files.
- `./gradlew clean` -: Cleans build output for all projects.

## Dependency examples
Use internal project modules:
- `implementation(project(":models-databox"))`

Use version catalog libraries (`gradle/libs.versions.toml`):
Add to dependencies{} block in `build.gradle.kts`:
- `implementation(libs.oshi.core)`
- `implementation(libs.slf4j.simple)`

