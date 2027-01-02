Build-only dependencies (not included in release JAR):

1. RWML 1.0.5 mapped game-lib JAR, copied as:
   libs/RWML1.0.5game-lib.jar
2. RWPP unified extension JAR 2.3.1, copied as:
   libs/RWPP-2.3.1.jar

You may alternatively pass both full file paths to build.bat or build.sh.
These JARs are compile-only inputs; their classes are never packaged into this extension.
The separate io.github.rwpp.api transition JAR is not a compile dependency.
