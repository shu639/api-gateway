param(
    [string]$AdminBase = 'http://127.0.0.1:8081',
    [string]$GatewayBase = 'http://127.0.0.1:8080',
    [string]$AdminToken = 'admin-secret'
)

$ErrorActionPreference = 'Stop'
$adminHeaders = @{
    'X-Admin-Token' = $AdminToken
    'Content-Type'  = 'application/json'
}

$suffix = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$createdRoutes = New-Object System.Collections.Generic.List[long]
$createdKeys = New-Object System.Collections.Generic.List[long]

function Invoke-AdminPost([string]$path, $body) {
    $json = if ($body -is [string]) { $body } else { $body | ConvertTo-Json -Depth 8 }
    return Invoke-RestMethod -Method Post -Uri "$AdminBase$path" -Headers $adminHeaders -Body $json
}

function New-Route(
    [string]$name,
    [string]$path,
    [string]$stripPrefix,
    [string]$upstream,
    [bool]$authRequired = $false,
    [int]$qps = 0,
    [int]$burst = 0,
    [bool]$circuitBreaker = $false) {
    $body = @{
        name                     = $name
        pathPattern              = $path
        method                   = 'ALL'
        stripPrefix              = $stripPrefix
        authRequired             = $authRequired
        timeoutMs                = 3000
        retryCount               = 0
        rateLimitQps             = $qps
        rateLimitBurst           = $burst
        circuitBreakerEnabled    = $circuitBreaker
        circuitBreakerWindowSize = 5
        circuitBreakerMinCalls   = 1
        circuitBreakerFailureRate = 50
        circuitBreakerOpenMs     = 500
        upstreams                = @(@{ url = $upstream; weight = 1; enabled = $true })
        enabled                  = $true
    }
    $created = Invoke-AdminPost '/admin/api/routes' $body
    $id = [long]$created.data.id
    $createdRoutes.Add($id)
    return $created.data
}

function New-ApiKey([string]$name, [int]$qps = 0, [int]$burst = 0) {
    $body = @{
        name          = $name
        enabled       = $true
        rateLimitQps  = $qps
        rateLimitBurst = $burst
    }
    $created = Invoke-AdminPost '/admin/api/keys' $body
    $createdKeys.Add([long]$created.data.id)
    return $created.data
}

function Invoke-Gateway([string]$path, [hashtable]$headers = @{}) {
    $arguments = @('-s', '-o', 'NUL', '-w', '%{http_code}')
    foreach ($key in $headers.Keys) {
        $arguments += @('-H', "${key}: $($headers[$key])")
    }
    $arguments += "$GatewayBase$path"
    return [int](& curl.exe @arguments)
}

function Assert-Status([int]$expected, [string]$path, [string]$description, [hashtable]$headers = @{}) {
    $actual = Invoke-Gateway $path $headers
    if ($actual -ne $expected) {
        throw "$description failed: expected $expected, got $actual"
    }
    Write-Host "PASS  $description ($actual)"
}

try {
    Write-Host "== Health =="
    Assert-Status 200 '/__health' 'gateway health'

    $demoPrefix = "/smoke-demo-$suffix"
    $securePrefix = "/smoke-secure-$suffix"
    $ratePrefix = "/smoke-rate-$suffix"
    $cbPrefix = "/smoke-cb-$suffix"
    $upstream = "$AdminBase/demo"

    Write-Host "== Routing and forwarding =="
    $demoRoute = New-Route "smoke-demo-$suffix" "$demoPrefix/**" $demoPrefix $upstream
    Start-Sleep -Milliseconds 300
    Assert-Status 200 "$demoPrefix/echo?x=1" 'route forwarding'
    Assert-Status 404 '/smoke-missing' 'unmatched route'

    Write-Host "== API key auth =="
    New-Route "smoke-secure-$suffix" "$securePrefix/**" $securePrefix $upstream $true | Out-Null
    $key = New-ApiKey "smoke-key-$suffix"
    Start-Sleep -Milliseconds 300
    Assert-Status 401 "$securePrefix/echo" 'missing API key'
    Assert-Status 200 "$securePrefix/echo" 'valid API key' @{ 'X-API-Key' = $key.plaintextKey }

    Write-Host "== Rate limit =="
    New-Route "smoke-rate-$suffix" "$ratePrefix/**" $ratePrefix $upstream $false 1 1 | Out-Null
    Start-Sleep -Milliseconds 300
    Assert-Status 200 "$ratePrefix/echo" 'rate limit first request'
    Assert-Status 429 "$ratePrefix/echo" 'rate limit second request'
    Start-Sleep -Milliseconds 1200
    Assert-Status 200 "$ratePrefix/echo" 'rate limit recovery'

    Write-Host "== Circuit breaker =="
    New-Route "smoke-cb-$suffix" "$cbPrefix/**" $cbPrefix $upstream $false 0 0 $true | Out-Null
    Start-Sleep -Milliseconds 300
    Assert-Status 500 "$cbPrefix/status/500" 'breaker receives upstream 500'
    Assert-Status 503 "$cbPrefix/echo" 'breaker open'
    Start-Sleep -Milliseconds 700
    Assert-Status 200 "$cbPrefix/echo" 'breaker half-open recovery'

    Write-Host "== Metrics and logs =="
    $overview = Invoke-RestMethod -Uri "$AdminBase/admin/api/metrics/overview" -Headers $adminHeaders
    if ([long]$overview.data.requests -lt 1) {
        throw 'metrics overview did not record requests'
    }
    Write-Host "PASS  metrics overview requests=$($overview.data.requests)"

    Start-Sleep -Milliseconds 1200
    $logs = Invoke-RestMethod -Uri "$AdminBase/admin/api/logs?page=1&size=5" -Headers $adminHeaders
    if ([long]$logs.data.total -lt 1) {
        throw 'access log query returned no records'
    }
    Write-Host "PASS  access log query total=$($logs.data.total)"
} finally {
    Write-Host "== Cleanup =="
    foreach ($keyId in $createdKeys) {
        try {
            Invoke-RestMethod -Method Delete -Uri "$AdminBase/admin/api/keys/$keyId" -Headers $adminHeaders | Out-Null
        } catch {
            Write-Warning "Failed to delete key $keyId"
        }
    }
    foreach ($routeId in $createdRoutes) {
        try {
            Invoke-RestMethod -Method Delete -Uri "$AdminBase/admin/api/routes/$routeId" -Headers $adminHeaders | Out-Null
        } catch {
            Write-Warning "Failed to delete route $routeId"
        }
    }
}

Write-Host 'Smoke test completed successfully.'
