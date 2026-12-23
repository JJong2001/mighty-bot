$ErrorActionPreference = 'Stop'
$dir = 'build/burial-audit'
New-Item -ItemType Directory -Force $dir | Out-Null
$src = Get-Content src/mighty/ai/play/TrumpOwnership.java -Raw -Encoding utf8
if (!$src.Contains(' ? 0 : 0.3;')) { throw 'Baseline weight changed' }
$src.Replace(' ? 0 : 0.3;', ' ? 0 : auditBurialWeight();').Replace('public final class TrumpOwnership {', 'public final class TrumpOwnership {
  private static double auditBurialWeight() {
    return Double.parseDouble(System.getProperty("audit.burial", "0.3"));
  }') | Set-Content "$dir/TrumpOwnership.java" -Encoding utf8
$bench = 'benchmark/mighty/benchmark'
& "$env:JAVA_HOME\bin\javac.exe" -encoding UTF-8 -cp build/classes/java/main -d $dir "$dir/TrumpOwnership.java" "$bench/TrumpBurialCalibration.java" "$bench/TrumpDiscardAudit.java"
if ($LASTEXITCODE) { throw 'Audit compilation failed' }
$a = @('-Xmx640m','-cp',"$dir;build/classes/java/main",'mighty.benchmark.TrumpBurialCalibration')
& "$env:JAVA_HOME\bin\java.exe" @a 3 stress paired > "$dir/stress.csv"
if ($LASTEXITCODE) { throw 'Stress replay failed' }
& "$env:JAVA_HOME\bin\java.exe" @a 60 paired > "$dir/main.csv"
if ($LASTEXITCODE) { throw 'Replay failed' }
