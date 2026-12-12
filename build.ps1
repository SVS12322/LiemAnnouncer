# ============================================================
#  LiemAnnouncer — build script (khong can Maven/Gradle)
#  Chay: powershell -ExecutionPolicy Bypass -File build.ps1
# ============================================================
$ErrorActionPreference = 'Stop'
$proj = $PSScriptRoot
$java = Join-Path $env:LOCALAPPDATA 'Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime\java-runtime-delta\windows-x64\java-runtime-delta\bin'

if (-not (Test-Path (Join-Path $java 'javac.exe'))) {
    Write-Host "[LOI] Khong thay JDK tai $java"
    Write-Host "Sua bien `$java trong build.ps1 tro toi thu muc bin cua JDK 21."
    exit 1
}

$out = Join-Path $proj 'build\classes'
$buildDir = Join-Path $proj 'build'
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory -Force -Path $out | Out-Null

Write-Host '[1/3] Compile...'
$libs = Get-ChildItem (Join-Path $proj 'libs') -Filter *.jar | ForEach-Object { $_.FullName }
$cp = $libs -join ';'
$sources = Get-ChildItem (Join-Path $proj 'src\main\java') -Recurse -Filter *.java | ForEach-Object { $_.FullName }

# javac argfile: forward slash (backslash la escape char), quote tung dong de
# chap nhan space trong duong dan, va luu UTF-8 KHONG BOM.
$argFile = Join-Path $buildDir 'sources.txt'
$lines = $sources | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' }
[System.IO.File]::WriteAllLines($argFile, $lines, (New-Object System.Text.UTF8Encoding $false))

& (Join-Path $java 'javac.exe') -encoding UTF-8 -nowarn --release 21 -cp $cp -d $out "@$argFile"
if ($LASTEXITCODE -ne 0) {
    Write-Host '[LOI] Compile that bai'
    exit 1
}

Write-Host '[2/3] Copy resources...'
Copy-Item (Join-Path $proj 'src\main\resources\*') $out -Recurse -Force

Write-Host '[3/3] Dong goi jar...'
$jarPath = Join-Path $buildDir 'LiemAnnouncer-1.0.0.jar'
if (Test-Path $jarPath) { Remove-Item $jarPath -Force }
& (Join-Path $java 'jar.exe') --create --file $jarPath -C $out .
if ($LASTEXITCODE -ne 0) {
    Write-Host '[LOI] Dong goi that bai'
    exit 1
}

$size = [math]::Round((Get-Item $jarPath).Length / 1KB, 1)
Write-Host ''
Write-Host "XONG: $jarPath ($size KB)"
