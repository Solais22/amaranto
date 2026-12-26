#!/bin/sh
# Compila y prueba sin Gradle la lógica que no depende de Android. Requiere Java 17+ y:
#   KOTLIN_HOME  carpeta del compilador de Kotlin (la que contiene bin/ y lib/)
#   JUNIT_CP     rutas de junit-4.13.2.jar y hamcrest-core-1.3.jar separadas por ':'
# Las pantallas de Android solo se compilan con Gradle (ver README).
set -eu
: "${KOTLIN_HOME:?Define KOTLIN_HOME}"
: "${JUNIT_CP:?Define JUNIT_CP}"
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
kotlinc="$KOTLIN_HOME/bin/kotlinc"
libs="$KOTLIN_HOME/lib/kotlin-stdlib.jar:$KOTLIN_HOME/lib/kotlin-test.jar:$KOTLIN_HOME/lib/kotlin-test-junit.jar"
libs="$libs:$KOTLIN_HOME/lib/kotlinx-coroutines-core-jvm.jar"

run_tests() { # carpeta-de-pruebas nombre classpath
    "$kotlinc" "$1" -Xfriend-paths="$out/$2.jar" -classpath "$3:$libs:$JUNIT_CP" -jvm-target 17 -d "$out/$2-test"
    classes=$(cd "$out/$2-test" && find . -name '*Test.class' | sed 's|^\./||;s|\.class$||;s|/|.|g' | sort)
    # shellcheck disable=SC2086
    java -cp "${1%/kotlin}/resources:$out/$2-test:$3:$libs:$JUNIT_CP" org.junit.runner.JUnitCore $classes
}

echo "== core:model"
"$kotlinc" core/model/src/main/kotlin -jvm-target 17 -d "$out/model.jar"
run_tests core/model/src/test/kotlin model "$out/model.jar"

echo "== core:engine"
"$kotlinc" core/engine/src/main/kotlin -classpath "$out/model.jar" -jvm-target 17 -d "$out/engine.jar"
run_tests core/engine/src/test/kotlin engine "$out/model.jar:$out/engine.jar"

echo "== core:layout"
"$kotlinc" core/layout/src/main/kotlin -classpath "$out/model.jar" -jvm-target 17 -d "$out/layout.jar"
run_tests core/layout/src/test/kotlin layout "$out/model.jar:$out/layout.jar"

echo "== core:docx"
"$kotlinc" core/docx/src/main/kotlin -classpath "$out/model.jar" -jvm-target 17 -d "$out/docx.jar"
run_tests core/docx/src/test/kotlin docx "$out/model.jar:$out/docx.jar"

echo "== lógica de la app (movimiento, datos y filtros)"
motion=core/designsystem/src/main/kotlin/com/amaranto/core/designsystem
data=data/src/main/kotlin/com/amaranto/data
"$kotlinc" \
    "$motion/tokens/MotionTokens.kt" \
    "$motion/motion/RubberBand.kt" "$motion/motion/MotionMath.kt" "$motion/motion/ScrollHideTracker.kt" \
    "$data/model" "$data/format" \
    "$data/documents/DocumentRepository.kt" "$data/documents/InMemoryDocumentRepository.kt" \
    "$data/documents/DocumentIndex.kt" "$data/documents/ContentStore.kt" \
    "$data/documents/StoredDocumentRepository.kt" "$data/documents/AutoSaver.kt" \
    "$data/documents/FreshDocuments.kt" "$data/documents/SampleDocuments.kt" "$data/documents/SampleContent.kt" "$data/documents/TemplateContent.kt" \
    "$data/documents/DocumentSearch.kt" "$data/documents/UserTemplates.kt" "$data/word/WordNames.kt" "$data/update/ReleaseParser.kt" \
    feature/home/src/main/kotlin/com/amaranto/feature/home/Greeting.kt \
    feature/library/src/main/kotlin/com/amaranto/feature/library/LibraryFilter.kt \
    feature/templates/src/main/kotlin/com/amaranto/feature/templates/TemplateCatalog.kt \
    -classpath "$out/model.jar:$libs" -jvm-target 17 -d "$out/app.jar"
mkdir "$out/app-src"
for dir in core/designsystem data feature/home feature/library feature/templates; do
    mkdir -p "$out/app-src/$dir" && cp -r "$dir/src/test/kotlin/." "$out/app-src/$dir/"
done
run_tests "$out/app-src" app "$out/model.jar:$out/app.jar"
