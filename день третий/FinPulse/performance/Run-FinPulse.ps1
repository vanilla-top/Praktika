param(
 [Parameter(Mandatory=$true)][ValidatePattern('^[a-zA-Z0-9._:-]+$')][string]$Serial,
 [ValidateRange(3,30)][int]$Runs=5,
 [string]$Apk=(Join-Path $PSScriptRoot '../app/build/outputs/apk/perf/app-perf.apk'),
 [string]$LogRoot=(Join-Path $PSScriptRoot 'logs')
)
$ErrorActionPreference='Stop'
$pkg='fin.pulse.app.perf'
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{"$HOME/AppData/Local/Android/Sdk"}
$adb=Join-Path $sdk 'platform-tools/adb.exe'
$dir=Join-Path $LogRoot (Get-Date -Format 'yyyyMMdd-HHmmss')
New-Item -ItemType Directory -Force $dir | Out-Null
$log=Join-Path $dir 'run.log'
$trace=Join-Path $dir 'app.log'
function Write-RunEvent([string]$message){
 $line="$(Get-Date -Format o) $message"
 Add-Content -LiteralPath $log -Value $line -Encoding utf8
 Write-Host $line
}
function Invoke-Device {
 $result=& $adb -s $Serial @args
 if($LASTEXITCODE -ne 0){throw "adb $args failed $result"}
 return ($result -join [Environment]::NewLine)
}
function Wait-EventLine([string]$pattern,[int]$seconds){
 $limit=(Get-Date).AddSeconds($seconds)
 do{
  Start-Sleep -Seconds 1
  $lines=Get-Content $trace -ErrorAction SilentlyContinue
  if($lines -match 'FinPulseTest.*ERROR '){throw "App error. See app.log"}
  if($lines -match $pattern){return}
 }while((Get-Date) -lt $limit)
 throw "Timeout: $pattern"
}
$collector=$null
try{
 Write-RunEvent "START device=$Serial package=$pkg apkSHA256=$((Get-FileHash $Apk).Hash)"
 if((Invoke-Device shell getprop sys.boot_completed).Trim() -ne '1'){throw 'Wait for Android to finish booting'}
 Write-RunEvent "Android $(Invoke-Device shell getprop ro.build.version.release) $(Invoke-Device shell getprop ro.product.model)"
 Invoke-Device shell wm size | Set-Content "$dir/display.txt"
 Invoke-Device shell dumpsys display | Select-String 'refreshRate|fps=|mActiveModeId' | Add-Content "$dir/display.txt"
 $install=Invoke-Device install -r $Apk
 Write-RunEvent $install
 if($install -notmatch 'Success'){throw 'Install failed'}
 Invoke-Device shell am force-stop $pkg | Out-Null
 $collector=Start-Process -FilePath $adb -WindowStyle Hidden -PassThru -ArgumentList @('-s',$Serial,'logcat','-T','1','-v','threadtime','FinPulseTest:I','*:S') -RedirectStandardOutput $trace -RedirectStandardError "$dir/adb-errors.log"
 Start-Sleep -Seconds 1
 Write-RunEvent (Invoke-Device shell am start -n "$pkg/fin.pulse.SeedActivity")
 Wait-EventLine 'SEEDED count=10000' 180
 Write-RunEvent 'Database verified: 10000 rows'
 $times=@()
 for($i=1;$i -le $Runs;$i++){
  Invoke-Device shell am force-stop $pkg | Out-Null
  Start-Sleep -Seconds 1
  $result=Invoke-Device shell am start -W -n "$pkg/fin.pulse.PinActivity"
  Write-RunEvent "cold=$i $result"
  $ms=$null
  if($result -match 'Status:\s*ok' -and $result -match 'TotalTime:\s*(\d+)'){$ms=[int]$Matches[1];$times+=$ms}
  [pscustomobject]@{Run=$i;TotalMs=$ms;Within1500=($null -ne $ms -and $ms -le 1500)} | Export-Csv "$dir/startup.csv" -Append
  Start-Sleep -Seconds 1
 }
 $passed=(@($times|Where-Object {$_ -le 1500})).Count
 Write-RunEvent "COLD_START within1500ms=$passed/$Runs maxMs=$(($times|Measure-Object -Maximum).Maximum)"
 Invoke-Device shell am force-stop $pkg | Out-Null
 Write-RunEvent (Invoke-Device shell am start -n "$pkg/fin.pulse.PinActivity" --ez scrollTest true)
 Wait-EventLine 'LIST count=10000' 240
 Write-RunEvent 'List visible. Waiting for three scroll segments'
 Wait-EventLine 'FinPulseTest.*COMPLETE' 300
 Invoke-Device shell dumpsys gfxinfo $pkg framestats | Set-Content "$dir/gfxinfo.txt"
 Invoke-Device shell dumpsys meminfo $pkg | Set-Content "$dir/memory.txt"
 $data=Get-Content $trace
 $data | Where-Object {$_ -match 'DASHBOARD|PAGE index|END index'} | ForEach-Object {Write-RunEvent $_}
 foreach($index in 0,5000,9900){
  $values=@(foreach($row in $data){
   if($row -match "FRAME_US index=$index values=([0-9,]+)"){
    foreach($v in $Matches[1].Split(',')){[int]$v}
   }
  })
  $sorted=@($values|Sort-Object)
  $n=$values.Count
  if(!$n -or !($data -match "END index=$index .*samples=$n$")){throw "Incomplete frame trace at $index"}
  $p95=$sorted[[math]::Ceiling($n*0.95)-1]/1000
  $fps=[math]::Round(1000000/($values|Measure-Object -Average).Average,2)
  $slow=@($values|Where-Object {$_ -gt 17000}).Count
  [pscustomobject]@{Index=$index;Samples=$n;MeanCallbackFPS=$fps;P95ms=$p95;Over17ms=$slow} | Export-Csv "$dir/scroll.csv" -Append
  Write-RunEvent "SCROLL index=$index callbackFPS=$fps P95ms=$p95 over17ms=$slow/$n"
 }
 Write-RunEvent "COMPLETE startupPassed=$($passed -eq $Runs) logs=$dir"
}catch{
 Write-RunEvent "FAILED $_"
 throw
}finally{
 if($collector -and !$collector.HasExited){$collector.Kill();$collector.WaitForExit()}
}
