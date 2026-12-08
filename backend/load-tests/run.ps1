param(
    [Parameter(Mandatory = $true)][string]$PgBin,
    [Parameter(Mandatory = $true)][string]$K6Path,
    [string]$JavaHome = $env:JAVA_HOME,
    [ValidateRange(1, 10)][int]$Repeats = 3,
    [ValidateRange(1024, 65535)][int]$PgPort = 55432,
    [ValidateRange(1024, 65535)][int]$HttpPort = 18080,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$backend = Split-Path $PSScriptRoot -Parent
$java = Join-Path $JavaHome 'bin/java.exe'
$psql = Join-Path $PgBin 'psql.exe'
$pgctl = Join-Path $PgBin 'pg_ctl.exe'
foreach ($executable in @($java, $K6Path, $psql, $pgctl, (Join-Path $PgBin 'initdb.exe'))) {
    if (!(Test-Path -LiteralPath $executable)) { throw "Missing executable: $executable" }
}
if ($PgPort -eq $HttpPort) { throw 'PostgreSQL and HTTP ports must differ' }
# Reserve-check both loopback ports before creating anything; never connect to an existing database service.
foreach ($port in @($PgPort, $HttpPort)) {
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $port)
    try { $listener.Start() } finally { $listener.Stop() }
}
$runRoot = Join-Path $backend ('target/week6-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
$pgData = Join-Path $runRoot 'postgres'
New-Item -ItemType Directory -Path $runRoot | Out-Null
$results = @()
$pgStarted = $false
$server = $null
$originalJavaHome = $env:JAVA_HOME
function Invoke-Sql([string]$Database, [string]$Sql) {
    $output = & $psql -X -h 127.0.0.1 -p $PgPort -U loadtest -d $Database -v ON_ERROR_STOP=1 -At -c $Sql
    if ($LASTEXITCODE -ne 0) { throw "PostgreSQL command failed ($Database)" }
    return $output
}
function Read-Metric($Summary, [string]$Name, [string]$Statistic) {
    return $Summary.metrics.$Name.values.$Statistic
}
try {
    if (!$SkipBuild) {
        Push-Location $backend
        try {
            $env:JAVA_HOME = $JavaHome
            & .\mvnw.cmd -B test-compile dependency:build-classpath '-Dmdep.outputFile=target/load-classpath.txt' '-DincludeScope=test'
            if ($LASTEXITCODE -ne 0) { throw 'Maven compilation failed' }
        } finally { Pop-Location }
    }
    $classpath = (Join-Path $backend 'target/test-classes') + ';' + (Join-Path $backend 'target/classes') + ';' + (Get-Content (Join-Path $backend 'target/load-classpath.txt') -Raw).Trim()
    & (Join-Path $PgBin 'initdb.exe') -D $pgData -U loadtest --auth=trust --encoding=UTF8 --locale=C *> (Join-Path $runRoot 'initdb.log')
    if ($LASTEXITCODE -ne 0) { throw "initdb failed; see $runRoot/initdb.log" }
    & $pgctl -D $pgData -l (Join-Path $runRoot 'postgres.log') -o "-h 127.0.0.1 -p $PgPort" -w start
    if ($LASTEXITCODE -ne 0) { throw 'Isolated PostgreSQL startup failed' }
    $pgStarted = $true
    $environment = [ordered]@{
        measuredAt = (Get-Date).ToString('o')
        java = ((& $java -version 2>&1) | Out-String).Trim()
        postgres = (& $psql --version | Out-String).Trim()
        k6 = (& $K6Path version | Out-String).Trim()
        processors = [Environment]::ProcessorCount
        os = [Environment]::OSVersion.VersionString
        heap = '512 MiB'; hikariPool = 20; repeats = $Repeats
        note = 'All processes on one machine; fresh isolated database and JVM per run; loopback only.'
    }
    for ($round = 1; $round -le $Repeats; $round++) {
        # Alternate ordering to reduce systematic cache/order bias.
        $modes = if ($round % 2 -eq 1) { @('platform', 'virtual') } else { @('virtual', 'platform') }
        foreach ($mode in $modes) {
            $name = "$round-$mode"
            $directory = Join-Path $runRoot $name
            New-Item -ItemType Directory -Path $directory | Out-Null
            # This cluster was initialized above in a new directory owned by this invocation.
            Invoke-Sql postgres 'DROP DATABASE IF EXISTS datsan_loadtest' | Out-Null
            Invoke-Sql postgres 'CREATE DATABASE datsan_loadtest' | Out-Null
            $fixture = Join-Path $directory 'fixture.json'
            $virtual = ($mode -eq 'virtual').ToString().ToLowerInvariant()
            $arguments = @('-Xms512m', '-Xmx512m', '-Duser.timezone=Asia/Ho_Chi_Minh', '-cp', ('"' + $classpath + '"'), 'vn.datsan.backend.booking.BookingLoadServer',
                "--server.address=127.0.0.1", "--server.port=$HttpPort",
                "--spring.datasource.url=jdbc:postgresql://127.0.0.1:$PgPort/datsan_loadtest",
                '--spring.datasource.username=loadtest', '--spring.datasource.password=',
                '--spring.datasource.hikari.maximum-pool-size=20', "--spring.threads.virtual.enabled=$virtual",
                '--datsan.jobs.enabled=false', '--logging.level.root=WARN', '--datsan.auth.access-token-ttl=1h',
                ('"--load.fixture=' + $fixture + '"'))
            Write-Host "Starting $name"
            $server = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $backend -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $directory 'server.log') -RedirectStandardError (Join-Path $directory 'server-error.log')
            try {
                $deadline = (Get-Date).AddSeconds(150)
                while (!(Test-Path -LiteralPath $fixture)) {
                    if ($server.HasExited) { throw "Server exited; see $directory/server*.log" }
                    if ((Get-Date) -gt $deadline) { throw "Fixture timeout; see $directory/server*.log" }
                    Start-Sleep -Milliseconds 500
                }
                foreach ($scenario in @('warmup', 'race', 'throughput')) {
                    $summaryPath = Join-Path $directory "$scenario.json"
                    & $K6Path run --quiet --no-color -e "FIXTURE=$fixture" -e "SCENARIO=$scenario" -e "SUMMARY=$summaryPath" -e "BASE_URL=http://127.0.0.1:$HttpPort" (Join-Path $PSScriptRoot 'booking.js') *> (Join-Path $directory "$scenario.log")
                    if ($LASTEXITCODE -ne 0) { throw "k6 $name/$scenario failed; see $directory/$scenario.log and .json" }
                    Write-Host "Passed $name/$scenario"
                }
                $verification = Invoke-Sql datsan_loadtest @'
SELECT json_build_object(
 'raceBookings', (SELECT count(*) FROM bookings WHERE note='k6-race'),
 'raceHolds', (SELECT count(*) FROM bookings WHERE note='k6-race' AND status='HOLD'),
 'warmupBookings', (SELECT count(*) FROM bookings WHERE note='k6-warmup'),
 'throughputBookings', (SELECT count(*) FROM bookings WHERE note='k6-throughput'),
 'bookings', (SELECT count(*) FROM bookings),
 'invoices', (SELECT count(*) FROM booking_invoices),
 'holdEvents', (SELECT count(*) FROM booking_status_events WHERE to_status='HOLD'),
 'idempotencyRows', (SELECT count(*) FROM booking_create_requests),
 'overlappingActivePairs', (SELECT count(*) FROM bookings a JOIN bookings b
   ON a.id<b.id AND a.court_id=b.court_id AND a.starts_at<b.ends_at AND a.ends_at>b.starts_at
   WHERE a.status IN ('HOLD','PAYMENT_GRACE','PAID','CONFIRMED') AND b.status IN ('HOLD','PAYMENT_GRACE','PAID','CONFIRMED'))
)
'@ | ConvertFrom-Json
                $expected = @{raceBookings=1; raceHolds=1; warmupBookings=2000; throughputBookings=20000; bookings=22001; invoices=22001; holdEvents=22001; idempotencyRows=22001; overlappingActivePairs=0}
                foreach ($field in $expected.Keys) {
                    if ($verification.$field -ne $expected[$field]) { throw "Database check failed: $field=$($verification.$field), expected $($expected[$field])" }
                }
                $verification | ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $directory 'database.json')
                $race = Get-Content (Join-Path $directory 'race.json') -Raw | ConvertFrom-Json
                $throughput = Get-Content (Join-Path $directory 'throughput.json') -Raw | ConvertFrom-Json
                $results += [ordered]@{
                    round=$round; mode=$mode; requestsPerSecond=$throughput.requestsPerSecond
                    activeSeconds=$throughput.activeSeconds
                    latencyP95Ms=(Read-Metric $throughput 'http_req_duration' 'p(95)')
                    latencyP99Ms=(Read-Metric $throughput 'http_req_duration' 'p(99)')
                    created=(Read-Metric $throughput 'booking_created' 'count')
                    raceCreated=(Read-Metric $race 'booking_created' 'count')
                    raceConflicts=(Read-Metric $race 'slot_conflict' 'count')
                    raceLaunchSpreadMs=((Read-Metric $race 'launch_delay_ms' 'max') - (Read-Metric $race 'launch_delay_ms' 'min'))
                    wrongThreadMode=(Read-Metric $throughput 'wrong_thread_mode' 'count')
                    unexpectedResponses=(Read-Metric $throughput 'unexpected_response' 'count')
                    database=$verification
                }
                [ordered]@{environment=$environment; runs=$results} | ConvertTo-Json -Depth 10 | Set-Content -Encoding UTF8 (Join-Path $runRoot 'results.json')
                Write-Host ("Verified {0}: {1:N2} bookings/s" -f $name, $throughput.requestsPerSecond)
            } finally {
                if ($server -and !$server.HasExited) { Stop-Process -Id $server.Id; $server.WaitForExit() }
                $server = $null
            }
        }
    }
    Write-Host "Completed. Aggregate results (no tokens): $runRoot/results.json"
    Write-Host 'Keep fixture.json private; it contains short-lived test JWTs.'
} finally {
    $env:JAVA_HOME = $originalJavaHome
    if ($server -and !$server.HasExited) { Stop-Process -Id $server.Id; $server.WaitForExit() }
    if ($pgStarted) { & $pgctl -D $pgData -m fast -w stop }
}
