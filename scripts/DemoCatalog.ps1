param([ValidateSet('check','install','extend')][string]$Mode='check')
. "$PSScriptRoot/Common.ps1"
if (!(Test-Path -LiteralPath 'build/cinema-catalog.jar')) { & "$PSScriptRoot/Build.ps1" }
& $javaExe '-Dfile.encoding=UTF-8' -cp 'build/cinema-catalog.jar;lib/*' 'scripts/DemoCatalog.java' "--$Mode"
if ($LASTEXITCODE -ne 0) { throw 'Unable to prepare the demo catalog. Check the local configuration and existing schedule.' }
