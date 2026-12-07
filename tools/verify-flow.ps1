$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    New-Item -ItemType Directory -Force .tools/test-classes | Out-Null
    javac app/src/main/java/com/gladbox/driftscroll/StopTime.java tests/StopTimeTest.java app/src/main/java/com/gladbox/driftscroll/AltTabOrder.java tests/AltTabOrderTest.java app/src/main/java/com/gladbox/driftscroll/ImportCompatibility.java -encoding UTF-8 -d .tools/test-classes app/src/main/java/com/gladbox/driftscroll/FlowClock.java app/src/main/java/com/gladbox/driftscroll/FlowOrder.java app/src/main/java/com/gladbox/driftscroll/SessionCountdown.java tests/SessionCountdownTest.java app/src/main/java/com/gladbox/driftscroll/FlowStyle.java tests/FlowStyleTest.java app/src/main/java/com/gladbox/driftscroll/ExcelBook.java app/src/main/java/com/gladbox/driftscroll/SourceText.java app/src/main/java/com/gladbox/driftscroll/DocxText.java tests/DocxTextTest.java tests/FlowTest.java tests/ImportCompatibilityTest.java
    if ($LASTEXITCODE -ne 0) { throw 'Flow test compilation failed' }
    java -cp .tools/test-classes ImportCompatibilityTest
    if ($LASTEXITCODE -ne 0) { throw 'Compatibility tests failed' }
    java -cp .tools/test-classes AltTabOrderTest
    if ($LASTEXITCODE -ne 0) { throw 'Alt+Tab tests failed' }
    java -cp .tools/test-classes StopTimeTest
    if ($LASTEXITCODE -ne 0) { throw 'Stop time tests failed' }
    java -cp .tools/test-classes FlowTest
    if ($LASTEXITCODE -ne 0) { throw 'Flow tests failed' }
    java -cp .tools/test-classes SessionCountdownTest
    if ($LASTEXITCODE -ne 0) { throw 'Session countdown tests failed' }
    java -cp .tools/test-classes FlowStyleTest
    if ($LASTEXITCODE -ne 0) { throw 'Flow style tests failed' }
    java -cp .tools/test-classes DocxTextTest
    if ($LASTEXITCODE -ne 0) { throw 'DOCX tests failed' }
} finally { Pop-Location }
