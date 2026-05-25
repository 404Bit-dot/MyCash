# 将当前 PowerShell 会话切换到 JDK 21，与 IDEA 中常用的 Microsoft OpenJDK 21 一致。
# 用法：  . .\scripts\set-java21.ps1
# 然后：  mvn -pl mycash-service spring-boot:run

$jdk21 = Join-Path $env:USERPROFILE ".jdks\ms-21.0.8"
if (-not (Test-Path $jdk21)) {
    Write-Error "未找到 $jdk21。若本机 JDK 21 路径不同，请编辑 scripts\set-java21.ps1 中的 `$jdk21。"
    return
}
$env:JAVA_HOME = $jdk21
$env:Path = "$jdk21\bin;" + $env:Path
Write-Host "JAVA_HOME=$env:JAVA_HOME"
java -version
