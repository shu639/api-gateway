$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$frontend = Join-Path $root 'admin-ui'

Push-Location $frontend
try {
    npm ci
    npm run build
} finally {
    Pop-Location
}

& (Join-Path $root 'mvnw.cmd') -B -DskipTests package
