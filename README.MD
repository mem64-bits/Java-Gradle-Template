#Java-Learning

This is a multi-project repository for learning Java built with Gradle. 
Projects are built as jar packages and can be used as modular dependencies for other projects.

Support for Gradle libraries is included in the build.gradle.kts file of each project.
Versions are controlled by the libs.versions.toml file in the root directory of the repository.
You can also create your own libraries in `libs/custom` and add them to the build.gradle.kts file of the project you want to use them in.

By placing custom libraries in the libs/custom directory, you can use them globally throughout all projects
and also compile them to .jar (in `/out/libraries`), for use in other projects or applications.

Drag and drop support is included in the main build.gradle.kts file allowing
for any .jar library to be accessible after moving it to the `libs/external` folder 

## Build Commands
- `./gradlew buildAll` -: Builds all projects and generates jar files in the `out/binaries directory following the package structure of each project.
-  `./gradlew createProject -PnewModule="Example/HelloWorld"` -: Creates a new project with the specified name and package structure,
- `./gradlew clean` -: Cleans the build directory for all projects.
- `./gradlew buildLibs` -: Builds all libraries and generates jar files in the `out/libraries` directory.
- `./gradlew getRemoteLibs` -: Mirrors remote dependencies into libs/managed
- `./gradlew createLib -PnewLib="Example/HelloWorld"` -: Creates a new library with the specified name and package structure in libs/custom.