[Console]::OutputEncoding = [Text.Encoding]::UTF8
$pkg = "c.a"; $act = "c.a/.A"
function Sh($c) { (adb shell $c) -join "`n" }
function Xml { Sh "uiautomator dump /sdcard/ui.xml" | Out-Null; Sh "cat /sdcard/ui.xml" }
function NodeText($x, $cls) {
    if ($x -match ('<node[^>]*class="' + [regex]::Escape($cls) + '"[^>]*>')) {
        if ($Matches[0] -match 'text="([^"]*)"') { return $Matches[1] }
    }
    return ""
}
function TypeText($s) { Sh ("input text '" + $s + "'") | Out-Null }
function TapText($s) {
    $x = Xml
    if ($x -match ('<node[^>]*text="' + [regex]::Escape($s) + '"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')) {
        Sh ("input tap " + [int](([int]$Matches[1]+[int]$Matches[3])/2) + " " + [int](([int]$Matches[2]+[int]$Matches[4])/2)) | Out-Null
        Start-Sleep -Milliseconds 300
        return $true
    }
    return $false
}
function TapChip($i) {
    $x = Xml
    if ($x -match '<node[^>]*class="c\.a\.Options"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"') {
        $l=[int]$Matches[1]; $t=[int]$Matches[2]; $r=[int]$Matches[3]; $b=[int]$Matches[4]
        Sh ("input tap " + [int]($l + ($r-$l)*($i+0.5)/7) + " " + [int](($t+$b)/2)) | Out-Null
        Start-Sleep -Milliseconds 400
    }
}

Sh "pm clear $pkg" | Out-Null
Sh "am start -W -n $act" | Out-Null
Start-Sleep -Seconds 2
$procId = (Sh "pidof $pkg").Trim()
if (-not $procId) { "Приложение не запустилось"; exit 1 }
$clk = [int](Sh "getconf CLK_TCK").Trim()
function CpuMs {
    $t = Sh "cat /proc/$procId/stat"
    if (-not $t) { return -1 }
    $f = $t.Trim() -split '\s+'
    if ($f.Count -lt 15) { return -1 }
    ([int]$f[13] + [int]$f[14]) * 1000 / $clk
}
$fails = 0

"--- старт без истории в памяти ---"
Sh "dumpsys meminfo $pkg" | Select-String "TOTAL PSS|Java Heap|Views"

"--- касания по клавишам ---"
Sh "input keyevent 111" | Out-Null
foreach ($k in @('7','×','8','=')) { if (-not (TapText $k)) { "клавиша $k не найдена"; $fails++ } }
$got = NodeText (Xml) "c.a.Display"
if ($got -eq '56') { "7 × 8 = 56        OK" } else { "7 × 8 = $got        FAIL"; $fails++ }
foreach ($k in @('ƒx','2nd','sin⁻¹')) { if (-not (TapText $k)) { "клавиша $k не найдена"; $fails++ } }
Sh "input keyevent 111" | Out-Null
if (-not (TapText '123')) { "возврат 123 не найден"; $fails++ }

"--- клавиатура ---"
$tests = @(
    @('2+3*4=','14'), @('-2^2=','-4'), @('200+10%=','220'), @('0.1+0.2=','0.3'),
    @('sin(30)=','0.5'), @('5!=','120'), @('(2+3=','5'), @('log(1000)=','3'),
    @('sqrt(2)=','1.41421356237'), @('2(3+4)=','14'), @('ln(e)=','1'),
    @('2pi=','6.28318530718'), @('10 mod 3=','1'), @('abs(-7)=','7')
)
foreach ($t in $tests) {
    Sh "input keyevent 111" | Out-Null
    TypeText $t[0]
    Start-Sleep -Milliseconds 300
    $got = NodeText (Xml) "c.a.Display"
    if ($got -ne $t[1]) { "{0,-16} -> {1,-16} FAIL" -f $t[0], $got; $fails++ }
}
"Провалов: $fails"

"--- стоимость 300 вычислений ---"
TapChip 2
Sh "input keyevent 111" | Out-Null
$a = CpuMs
TypeText ('1+1=' * 300)
Start-Sleep -Seconds 5
$b = CpuMs
if ($a -ge 0 -and $b -ge 0) { "На одно вычисление: {0} мс" -f [math]::Round(($b-$a)/300,3) }
"Панель: " + (NodeText (Xml) "c.a.Options")

$unit = (1..40 | ForEach-Object { '8 8 8 8 8 8 8 8 8 8 111' }) -join ' '
$a = CpuMs
Sh "input keyevent $unit" | Out-Null
Start-Sleep -Seconds 1
$b = CpuMs
if ($a -ge 0 -and $b -ge 0) { "На цифру при 300 записях: {0} мс" -f [math]::Round(($b-$a)/400,3) }

Sh "dumpsys meminfo $pkg" | Select-String "TOTAL PSS|Java Heap|Graphics|Activities|Views"
