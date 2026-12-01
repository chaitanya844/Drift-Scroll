$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    javac -d .tools/test-classes app/src/main/java/com/gladbox/driftscroll/TypingRhythm.java app/src/main/java/com/gladbox/driftscroll/SourceText.java app/src/main/java/com/gladbox/driftscroll/TypingMistakes.java tests/TypingRhythmTest.java tests/SourceAndMistakesTest.java
    if ($LASTEXITCODE -ne 0) { throw 'Typing test compilation failed' }
    java -cp .tools/test-classes TypingRhythmTest
    if ($LASTEXITCODE -ne 0) { throw 'Typing tests failed' }
    java -cp .tools/test-classes SourceAndMistakesTest
    if ($LASTEXITCODE -ne 0) { throw 'File import and recovery tests failed' }
} finally { Pop-Location }
