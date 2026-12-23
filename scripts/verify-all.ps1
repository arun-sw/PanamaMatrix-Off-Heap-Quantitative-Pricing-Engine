param([switch]$Smoke, [string]$Compiler = "gcc")
$ErrorActionPreference = "Stop"
function Assert-Exit([string]$Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step failed (exit code $LASTEXITCODE)." }
}
Push-Location (Join-Path $PSScriptRoot "..")
try {
    $Java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\java.exe" } else { "java" }
    & $Java -version
    Assert-Exit "Java version check"
    & mvn -version
    Assert-Exit "Maven version check"
    if (Test-Path "target" -PathType Container) {
        & mvn clean
        Assert-Exit "Maven clean"
    }
    & (Join-Path $PSScriptRoot "build-native.ps1") -Compiler $Compiler
    $Library = (Resolve-Path "target/native/panama_math.dll").Path
    & mvn "-Dpanama.native.path=$Library" verify
    Assert-Exit "Integration tests"
    if ($Smoke) {
        & $Java --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar DotBenchmark -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
        Assert-Exit "Dot benchmark smoke"
        & $Java --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar NativeTransferBenchmark -p "libraryPath=$Library" -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
        Assert-Exit "Native transfer benchmark smoke"
    }
} finally {
    Pop-Location
}
