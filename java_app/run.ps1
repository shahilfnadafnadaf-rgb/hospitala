$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$srcDir = Join-Path $scriptDir "src"
$outDir = Join-Path $scriptDir "out"

function Find-JdkTool($toolName) {
    $cmd = Get-Command $toolName -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $jbr = "C:\Program Files\Android\Android Studio\jbr\bin\$toolName.exe"
    if (Test-Path $jbr) { return $jbr }
    throw "Could not find $toolName. Install JDK 21 or Android Studio."
}

$javac = Find-JdkTool "javac"
$java = Find-JdkTool "java"

if (Test-Path $outDir) { Remove-Item -Recurse -Force $outDir }
New-Item -ItemType Directory -Path $outDir | Out-Null

$sources = Get-ChildItem -Path $srcDir -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
Write-Host "Compiling MedCore HMS Java 21 sources..."
& $javac -d $outDir $sources

$port = if ($env:PORT) { $env:PORT } else { "8080" }
Write-Host "Starting server on http://127.0.0.1:$port ..."
& $java -cp $outDir medcore.HospitalServer $port
