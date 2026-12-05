$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    javac app/src/main/java/com/gladbox/driftscroll/ImportCompatibility.java -d .tools/test-classes app/src/main/java/com/gladbox/driftscroll/TypingRhythm.java app/src/main/java/com/gladbox/driftscroll/SourceText.java app/src/main/java/com/gladbox/driftscroll/TypingMistakes.java app/src/main/java/com/gladbox/driftscroll/ReadingPace.java tests/ReadingPaceTest.java tests/TypingRhythmTest.java tests/SourceAndMistakesTest.java
    if ($LASTEXITCODE -ne 0) { throw 'Typing test compilation failed' }
    java -cp .tools/test-classes TypingRhythmTest
    if ($LASTEXITCODE -ne 0) { throw 'Typing tests failed' }
    java -cp .tools/test-classes SourceAndMistakesTest
    if ($LASTEXITCODE -ne 0) { throw 'File import and recovery tests failed' }
    java -cp .tools/test-classes ReadingPaceTest
    if ($LASTEXITCODE -ne 0) { throw 'Context pacing tests failed' }
} finally { Pop-Location }
