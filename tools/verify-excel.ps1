$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    New-Item -ItemType Directory -Force .tools/test-classes | Out-Null
    javac app/src/main/java/com/gladbox/driftscroll/ImportCompatibility.java -encoding UTF-8 -d .tools/test-classes app/src/main/java/com/gladbox/driftscroll/ExcelBook.java app/src/main/java/com/gladbox/driftscroll/ExcelNavigation.java app/src/main/java/com/gladbox/driftscroll/ExcelPacing.java app/src/main/java/com/gladbox/driftscroll/TypingSchedule.java tests/ExcelBookTest.java tests/ExcelNavigationTest.java tests/ExcelPacingTest.java tests/TypingScheduleTest.java
    if ($LASTEXITCODE -ne 0) { throw 'Excel and schedule test compilation failed' }
    foreach ($test in @('ExcelBookTest','ExcelNavigationTest','ExcelPacingTest','TypingScheduleTest')) {
        java -cp .tools/test-classes $test
        if ($LASTEXITCODE -ne 0) { throw "$test failed" }
    }
} finally { Pop-Location }
