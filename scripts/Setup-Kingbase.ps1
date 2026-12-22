param([string]$HomeDir='D:\Kingbase\ES\V9')
. "$PSScriptRoot/Common.ps1"
New-Item -ItemType Directory -Path 'lib' -Force | Out-Null
$driver = Join-Path $HomeDir 'Interface\jdbc\kingbase8-9.0.0.jar'
if (!(Test-Path -LiteralPath $driver)) { throw 'Specify the KingbaseES V9 installation using -HomeDir.' }
Copy-Item -LiteralPath $driver -Destination 'lib/kingbase8-9.0.0.jar' -Force
& "$PSScriptRoot/Build.ps1"
if (Test-Path -LiteralPath 'config/application.properties') {
    throw 'Local configuration already exists. Refusing to overwrite it.'
}
& $javaExe -cp 'lib/*' 'scripts/InitKingbase.java'
if ($LASTEXITCODE -ne 0) { throw 'Initialization stopped. Inspect cinema_db before retrying.' }
