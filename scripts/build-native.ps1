param([string]$Compiler = "gcc")
$ErrorActionPreference = "Stop"
Push-Location (Join-Path $PSScriptRoot "..")
try {
    New-Item -ItemType Directory -Force "target/native" | Out-Null
    & $Compiler -std=c11 -O2 -Wall -Wextra -Werror -ffp-contract=off -shared -o "target/native/panama_math.dll" "native/panama_math.c"
    if ($LASTEXITCODE -ne 0) { throw "Native C build failed (exit code $LASTEXITCODE)." }
} finally {
    Pop-Location
}
