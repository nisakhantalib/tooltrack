# Local helper for building and running ToolTrack on Windows.
# Start it once (dev-watch.bat). It waits for a request file in .requests\ and runs one fixed action:
#   build   - mvn package (compile + all tests), log in build_log.txt
#   deploy  - start a separate Tomcat (port 8081) with the WAR in H2 demo mode, log in run_log.txt
#   stop    - stop that Tomcat
#   quit    - stop Tomcat and close this window
# Only these actions exist; nothing from the request file is executed.
# Run once instead of waiting:  powershell -File scripts\dev-watch.ps1 build-deploy
param([string]$Once = '')
$ErrorActionPreference = 'Continue'
$root   = Split-Path -Parent $PSScriptRoot
$tools  = (Resolve-Path (Join-Path $root '..\..\tools')).Path
$mvn    = Join-Path $tools 'apache-maven-3.9.9\bin\mvn.cmd'
$repo   = Join-Path $tools 'm2repo'
$tomcat = Join-Path $tools 'apache-tomcat-10.1.34'
$base   = Join-Path $tools 'tomcat-tooltrack'
$req    = Join-Path $root '.requests'
New-Item -ItemType Directory -Force -Path $req | Out-Null

if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem 'C:\Program Files\Java' -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
}

function Status($text) {
    "$((Get-Date).ToString('yyyy-MM-dd HH:mm:ss')) $text" | Out-File -Append -Encoding utf8 (Join-Path $req 'status.txt')
    Write-Host $text
}

function Build {
    $log = Join-Path $root 'build_log.txt'
    "===== Build $(Get-Date) =====" | Out-File -Encoding utf8 $log
    Push-Location (Join-Path $root 'java-app')
    & $mvn -B "-Dmaven.repo.local=$repo" clean package *>> $log
    $code = $LASTEXITCODE
    Pop-Location
    "EXIT_CODE=$code" | Out-File -Append -Encoding utf8 $log
    Status "build finished, exit $code"
}

function Prepare-Base {
    # A second Tomcat "base" that shares the Tomcat install but has its own ports, so the earlier app on 8080 is untouched.
    if (-not (Test-Path (Join-Path $base 'conf\server.xml'))) {
        foreach ($d in 'conf', 'logs', 'temp', 'webapps', 'work') { New-Item -ItemType Directory -Force -Path (Join-Path $base $d) | Out-Null }
        Copy-Item (Join-Path $tomcat 'conf\*') (Join-Path $base 'conf') -Recurse -Force
        $xml = Get-Content (Join-Path $base 'conf\server.xml') -Raw
        $xml = $xml -replace 'port="8005"', 'port="8006"'
        $xml = $xml -replace 'port="8080"', 'port="8081"'
        $xml = $xml -replace '<Connector port="8081" protocol="HTTP/1.1"', '<Connector port="8081" address="127.0.0.1" protocol="HTTP/1.1"'
        Set-Content -Encoding utf8 (Join-Path $base 'conf\server.xml') $xml
    }
}

function Stop-App {
    $env:CATALINA_HOME = $tomcat; $env:CATALINA_BASE = $base
    if (Test-Path (Join-Path $base 'conf\server.xml')) { Start-Process -FilePath (Join-Path $tomcat 'bin\shutdown.bat') -WindowStyle Hidden -Wait }
    Start-Sleep -Seconds 4
    Status 'tomcat stopped'
}

function Deploy {
    $log = Join-Path $root 'run_log.txt'
    "===== Deploy $(Get-Date) =====" | Out-File -Encoding utf8 $log
    $out = Join-Path $req 'out'
    New-Item -ItemType Directory -Force -Path $out | Out-Null
    $war = Join-Path $root 'java-app\target\tooltrack.war'
    if (-not (Test-Path $war)) { 'NO_WAR: run build first' | Out-File -Append $log; Status 'deploy failed: no WAR'; return }
    Prepare-Base
    Stop-App
    Remove-Item -Recurse -Force (Join-Path $base 'webapps\tooltrack') -ErrorAction SilentlyContinue
    Remove-Item -Recurse -Force (Join-Path $base 'work\*') -ErrorAction SilentlyContinue
    Copy-Item $war (Join-Path $base 'webapps\tooltrack.war') -Force
    $env:CATALINA_HOME = $tomcat; $env:CATALINA_BASE = $base
    $env:DB_URL = 'jdbc:h2:mem:tooltrack;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1'
    $env:DB_USER = 'sa'; $env:DB_PASSWORD = ''
    $env:API_KEY = 'local-demo-key'
    $env:SESSION_SECRET = 'local-demo-session-secret-0123456789abcdef'   # shared by Tomcat and PHP so one sign-in covers both
    $env:ANALYTICS_URL = 'http://127.0.0.1:8092/'
    # PHP analytics module on 8092, reading the Java API on 8081
    $php = Join-Path $tools 'php\php.exe'
    if (Test-Path $php) {
        Get-CimInstance Win32_Process -Filter "Name='php.exe'" | Where-Object { $_.CommandLine -like '*127.0.0.1:8092*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
        $env:TOOLTRACK_API_URL = 'http://127.0.0.1:8081/tooltrack/api'
        $env:TOOLTRACK_APP_URL = 'http://127.0.0.1:8081/tooltrack/'
        Start-Process -FilePath $php -ArgumentList '-S', '127.0.0.1:8092', '-t', (Join-Path $root 'php-reports\public') -WindowStyle Minimized
    }
    # Start Tomcat in its own minimised window. Start-Process returns at once (startup.bat with output redirected
    # would keep this script waiting until Tomcat stops).
    Start-Process -FilePath (Join-Path $tomcat 'bin\catalina.bat') -ArgumentList 'run' -WindowStyle Minimized
    foreach ($i in 1..40) {
        Start-Sleep -Seconds 2
        try {
            $r = Invoke-WebRequest -UseBasicParsing -TimeoutSec 5 'http://127.0.0.1:8081/tooltrack/api/summary'
            "SUMMARY_HTTP=$($r.StatusCode)" | Out-File -Append $log
            $r.Content | Out-File -Append -Encoding utf8 $log
            foreach ($p in '/tooltrack/', '/tooltrack/tools', '/tooltrack/transfers', '/tooltrack/work-orders', '/tooltrack/reports', '/tooltrack/tools/view?id=6', '/tooltrack/transfers/view?id=2', '/tooltrack/work-orders/view?id=1', '/tooltrack/work-orders/new', '/tooltrack/reports/readiness.pdf', '/tooltrack/transfers/note.pdf?id=1') {
                try { $x = Invoke-WebRequest -UseBasicParsing -TimeoutSec 20 ("http://127.0.0.1:8081" + $p); "PAGE $p $($x.StatusCode) $($x.RawContentLength)" | Out-File -Append $log
                      if ($p -like '*.pdf*') { $name = ($p -replace '^.*/', '' -replace '[?=]', '_'); [IO.File]::WriteAllBytes((Join-Path $out $name), $x.Content) } }
                catch { "PAGE $p FAILED $($_.Exception.Message)" | Out-File -Append $log }
            }
            Status 'deploy finished: http://127.0.0.1:8081/tooltrack/'
            break
        } catch { if ($i -eq 40) { 'APP_DID_NOT_START' | Out-File -Append $log; Status 'deploy failed: app did not start' } }
    }
    # Copy Tomcat's own log next to run_log.txt so it can be read
    Get-ChildItem (Join-Path $base 'logs') -Filter 'catalina.*.log' | Sort-Object LastWriteTime -Descending | Select-Object -First 1 |
        ForEach-Object { Copy-Item $_.FullName (Join-Path $root 'tomcat_log.txt') -Force }
}

if ($Once) {
    switch ($Once) {
        'build'        { Build }
        'deploy'       { Deploy }
        'build-deploy' { Build; Deploy }
        'stop'         { Stop-App }
    }
    exit 0
}

Status "watcher started (JAVA_HOME=$env:JAVA_HOME)"
while ($true) {
    $f = Get-ChildItem $req -File -ErrorAction SilentlyContinue | Where-Object { $_.Name -in 'build', 'deploy', 'stop', 'quit', 'build-deploy' } | Select-Object -First 1
    if ($f) {
        $name = $f.Name
        Remove-Item $f.FullName -Force
        Status "running $name"
        switch ($name) {
            'build'        { Build }
            'deploy'       { Deploy }
            'build-deploy' { Build; Deploy }
            'stop'         { Stop-App }
            'quit'         { Stop-App; Status 'watcher closed'; exit 0 }
        }
    }
    Start-Sleep -Seconds 2
}
