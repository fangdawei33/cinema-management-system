. "$PSScriptRoot/Common.ps1"
if (!(Test-Path -LiteralPath 'build/cinema-catalog.jar')) { & "$PSScriptRoot/Build.ps1" }
$source = 'src/test/java/cn/edu/cinema/DatabaseChecks.java'
& $javaExe '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp 'build/cinema-catalog.jar;lib/*' $source
if ($LASTEXITCODE -ne 0) { throw 'Database checks failed.' }
