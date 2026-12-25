param([string]$Classes="build/classes/java/main",[int]$Count=12)
$ErrorActionPreference="Stop"
$dir="build/weight-audit"
New-Item -ItemType Directory -Force $dir | Out-Null
# Compile instrumented copies only. Production bytecode stays untouched.
foreach ($name in "TrumpOwnership","CardLocationInference","JokerBelief") {
  $src=Get-Content "src/mighty/ai/play/$name.java" -Raw -Encoding UTF8
  $pairs=switch($name){
    TrumpOwnership {@{"? 0 : 0.3"="? 0 : weight(1,0.3)";"? 0.08"="? weight(2,0.08)";"? 2.0"="? weight(3,2.0)"}}
    CardLocationInference {@{"? 4.0"="? weight(4,4.0)";"Math.pow(0.25"="Math.pow(weight(5,0.25)"}}
    JokerBelief {@{"? 8.0"="? weight(6,8.0)"}}
  }
  foreach($k in $pairs.Keys){
    if($src.Split([string[]]@($k),[StringSplitOptions]::None).Length -ne 2){throw $k}
    $src=$src.Replace($k,$pairs[$k])
  }
  [IO.File]::WriteAllText("$pwd/$dir/$name.java",$src.Replace("package mighty.ai.play;","package mighty.ai.play; import static mighty.benchmark.WeightReplay.weight;"))
}
$files=Get-ChildItem "$dir/*.java" | ForEach-Object FullName
javac -encoding UTF-8 -cp $Classes -d $dir @files benchmark/mighty/benchmark/WeightReplay.java benchmark/mighty/benchmark/TrumpDiscardAudit.java
if($LASTEXITCODE){throw "compile"}
java "-Daudit.isolated=true" -Xmx512m -cp "$dir;$Classes" mighty.benchmark.WeightReplay $Count
if($LASTEXITCODE){throw "replay"}
