$ErrorActionPreference = "Stop"
$SDK = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$BT  = (Get-ChildItem "$SDK\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName
$JAR = (Get-ChildItem "$SDK\platforms" -Directory | Sort-Object Name -Descending | Select-Object -First 1).FullName + "\android.jar"

Remove-Item calc.unsigned.apk,calc.raw.apk,calc.aligned.apk,calc.apk,classes.dex -ErrorAction SilentlyContinue
Remove-Item obj,dex,stage -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force obj,dex,stage | Out-Null

javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $JAR -d obj A.java
if ($LASTEXITCODE) { "javac: ошибка"; exit 1 }

$classes = Get-ChildItem obj -Recurse -Filter *.class | ForEach-Object FullName
java -cp "$BT\lib\d8.jar" com.android.tools.r8.R8 --release --min-api 26 `
    --lib $JAR --pg-conf keep.pro --output dex $classes
if ($LASTEXITCODE -or -not (Test-Path dex\classes.dex)) { "R8: ошибка"; exit 1 }
Copy-Item dex\classes.dex classes.dex
"dex: {0} байт" -f (Get-Item classes.dex).Length

& "$BT\aapt.exe" package -f -M AndroidManifest.xml -S res -I $JAR -F calc.unsigned.apk
if ($LASTEXITCODE) { "aapt: ошибка"; exit 1 }

# пересобираем архив через jar: гарантированный STORED и чистый локальный заголовок
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory("$PWD\calc.unsigned.apk", "$PWD\stage")
Copy-Item classes.dex stage\classes.dex
$names = Get-ChildItem stage -Recurse -File |
    ForEach-Object { $_.FullName.Substring("$PWD\stage\".Length) -replace '\\','/' }
Push-Location stage
jar --create --no-manifest --no-compress --file ..\calc.raw.apk $names
$rc = $LASTEXITCODE
Pop-Location
if ($rc) { "jar: ошибка"; exit 1 }

& "$BT\zipalign.exe" -f -p 4 calc.raw.apk calc.aligned.apk
if ($LASTEXITCODE) { "zipalign: ошибка"; exit 1 }

if (!(Test-Path key.jks)) {
    keytool -genkeypair -keystore key.jks -alias k -keyalg EC -groupname secp256r1 `
        -validity 10000 -storepass 123456 -keypass 123456 -dname "CN=calc"
}
& "$BT\apksigner.bat" sign --ks key.jks --ks-pass pass:123456 `
    --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled false --v4-signing-enabled false `
    --out calc.apk calc.aligned.apk
if ($LASTEXITCODE) { "apksigner: ошибка"; exit 1 }
"APK: {0} байт" -f (Get-Item calc.apk).Length

# --- что реально лежит внутри ---
$z = [IO.Compression.ZipFile]::OpenRead("$PWD\calc.apk")
$z.Entries | Select-Object FullName, Length, CompressedLength |
    Sort-Object Length -Descending | Format-Table -AutoSize
$z.Dispose()

$b = [IO.File]::ReadAllBytes("$PWD\calc.apk")
for ($i = $b.Length - 22; $i -ge 0; $i--) {
    if ($b[$i] -eq 0x50 -and $b[$i+1] -eq 0x4B -and $b[$i+2] -eq 5 -and $b[$i+3] -eq 6) { $eo = $i; break }
}
$cnt = [BitConverter]::ToUInt16($b, $eo + 10)
$p   = [BitConverter]::ToUInt32($b, $eo + 16)
for ($k = 0; $k -lt $cnt; $k++) {
    $nl = [BitConverter]::ToUInt16($b, $p + 28)
    $el = [BitConverter]::ToUInt16($b, $p + 30)
    $cl = [BitConverter]::ToUInt16($b, $p + 32)
    $nm = [Text.Encoding]::ASCII.GetString($b, $p + 46, $nl)
    if ($nm -eq "classes.dex") {
        $lo  = [BitConverter]::ToUInt32($b, $p + 42)
        $fl  = [BitConverter]::ToUInt16($b, $lo + 6)
        $me  = [BitConverter]::ToUInt16($b, $lo + 8)
        $lnl = [BitConverter]::ToUInt16($b, $lo + 26)
        $lel = [BitConverter]::ToUInt16($b, $lo + 28)
        $off = $lo + 30 + $lnl + $lel
        "dex method : $me   (нужно 0)"
        "descriptor : " + (($fl -band 8) -ne 0) + "   (нужно False)"
        "dataOffset : $off   mod4=" + ($off % 4) + "   (нужно 0)"
    }
    $p += 46 + $nl + $el + $cl
}
