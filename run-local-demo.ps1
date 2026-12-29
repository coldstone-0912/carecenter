$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$parent = Split-Path $root -Parent
$bundledJdk = Get-ChildItem (Join-Path $parent 'jdk') -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $env:JAVA_HOME -and $bundledJdk) { $env:JAVA_HOME = $bundledJdk.FullName }
if ($env:JAVA_HOME) { $env:Path = "$env:JAVA_HOME\bin;$env:Path" }
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw '需要 JDK 21，请先安装并设置 JAVA_HOME。' }
$bundledMaven = Get-ChildItem (Join-Path $parent 'maven') -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
if ($bundledMaven) { $maven = Join-Path $bundledMaven.FullName 'bin\mvn.cmd' }
elseif (Get-Command mvn -ErrorAction SilentlyContinue) { $maven = (Get-Command mvn).Source }
else { $maven = Join-Path $root 'mvnw.cmd' }
$node = (Get-Command node -ErrorAction Stop).Source
$vite = Join-Path $root 'frontend\node_modules\vite\bin\vite.js'
if (-not (Test-Path $vite)) {
    throw '请先在 frontend 目录运行 pnpm install --frozen-lockfile。需要 Node.js 22.13+ 和 pnpm 11。'
}
foreach ($port in @(18080,5173)) {
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,$port)
    try { $listener.Start() } catch { throw "端口 $port 已被占用，请先关闭占用程序。" } finally { $listener.Stop() }
}
$logs = Join-Path $root '.local-demo'
New-Item -ItemType Directory -Force $logs | Out-Null
$bundledTemp = Join-Path $parent 'temp'
if (Test-Path $bundledTemp) {
    $env:TEMP = $bundledTemp
    $env:TMP = $bundledTemp
    $env:JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=`"$bundledTemp`""
}
$env:DB_URL = 'jdbc:h2:mem:localdemo;MODE=MySQL;DB_CLOSE_DELAY=-1'
$env:DB_USER = 'sa'
$env:DB_PASSWORD = ''
$env:DB_INIT_SQL = 'SELECT 1'
$env:CARE_ADMIN_PASSWORD = 'local-admin-password'
$env:CARE_NURSE_PASSWORD = 'local-nurse-password'
$env:API_PROXY_TARGET = 'http://localhost:18080'
$env:SERVER_PORT = '18080'
$env:SPRING_PROFILES_ACTIVE = 'demo'
$argsList = @('-q','-Dspring-boot.run.useTestClasspath=true','spring-boot:run')
$localRepo = Join-Path $parent 'm2'
if (Test-Path $localRepo) { $argsList = @("-Dmaven.repo.local=`"$localRepo`"") + $argsList }
$backend = $null
try {
    $backend = Start-Process -FilePath $maven -ArgumentList $argsList -WorkingDirectory $root -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logs 'backend.log') -RedirectStandardError (Join-Path $logs 'backend-error.log') -PassThru
    Write-Host '正在启动后端，请稍候…'
    $ready = $false
    for ($i = 0; $i -lt 120; $i++) {
        if ($backend.HasExited) { break }
        $client = [System.Net.Sockets.TcpClient]::new()
        try { $client.Connect('127.0.0.1',18080); $ready = $true; break } catch {} finally { $client.Dispose() }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw "后端启动失败，请查看 $logs 中的日志。" }
    Write-Host '访问 http://localhost:5173'
    Write-Host '管理员 admin / local-admin-password'
    Write-Host '护理员 nurse / local-nurse-password'
    Write-Host '按 Ctrl+C 停止。演示数据仅保存在内存。'
    Push-Location (Join-Path $root 'frontend')
    try { & $node $vite --host 127.0.0.1 --port 5173 --strictPort } finally { Pop-Location }
} finally {
    if ($backend -and -not $backend.HasExited) { & taskkill.exe /PID $backend.Id /T /F | Out-Null }
}
