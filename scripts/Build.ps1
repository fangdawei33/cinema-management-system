. "$PSScriptRoot/Common.ps1"
$laf = 'lib/flatlaf-3.6.1.jar'
if (!(Test-Path -LiteralPath $laf)) {
  New-Item -ItemType Directory -Path 'lib' -Force | Out-Null
  Invoke-WebRequest -Uri 'https://repo.maven.apache.org/maven2/com/formdev/flatlaf/3.6.1/flatlaf-3.6.1.jar' -OutFile $laf -UseBasicParsing
}
if ((Get-FileHash $laf -Algorithm SHA256).Hash -ne '687BE33E1E3EFACE1681FD194732D16E008126A47B6116B4301E7070C918C4C9') { throw 'FlatLaf hash mismatch' }
$outputDir = Join-Path $projectRoot 'build/classes'
New-Item -ItemType Directory -Path $outputDir -Force | Out-Null
$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/main/java') -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName)
& $javacExe --release 17 -encoding UTF-8 -cp "lib/*" -d $outputDir @sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
& $jarExe --create --file (Join-Path $projectRoot 'build/cinema-catalog.jar') --main-class cn.edu.cinema.App -C $outputDir . -C 'src/main/resources' .
if ($LASTEXITCODE -ne 0) { throw 'Packaging failed.' }
Write-Host 'Build complete: build/cinema-catalog.jar'
