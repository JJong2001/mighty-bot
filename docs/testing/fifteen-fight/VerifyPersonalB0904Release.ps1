param([Parameter(Mandatory)][string]$App,[Parameter(Mandatory)][string]$Zip,[Parameter(Mandatory)][string]$Evidence)
$ErrorActionPreference='Stop'
$App=(Resolve-Path -LiteralPath $App).Path
$Evidence=(Resolve-Path -LiteralPath $Evidence).Path
$jar=Join-Path $App 'app/bot-bridge.jar'
$hash=(Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash.ToLowerInvariant()
$overrides=@('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS')|Where-Object {![string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_))}
if($overrides){throw "Inherited JVM options: $($overrides -join ', ')"}
if(!(Select-String -LiteralPath (Join-Path $App 'app/updates.properties') -Pattern '^manifestUrl=$' -Quiet) -or (Test-Path -LiteralPath (Join-Path $App 'app/updates/active-version'))){throw 'Unexpected update configuration'}
$port=18743
$normal=!(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
if(!$normal){$l=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0);$l.Start();$port=$l.LocalEndpoint.Port;$l.Stop()}
$base="http://127.0.0.1:$port"
$launch=@{FilePath=(Join-Path $App 'MightyBot.exe');WorkingDirectory=$App;WindowStyle='Hidden';PassThru=$true;RedirectStandardOutput=(Join-Path $Evidence 'launcher-stdout.txt');RedirectStandardError=(Join-Path $Evidence 'launcher-stderr.txt')}
if(!$normal){$launch.ArgumentList=@("$port")}
$colors=@('Red','Blue','White','Green','Yellow')
function Req($phase,$actor,$hand){@{requestId=[guid]::NewGuid().ToString();phase=$phase;self=$actor;hand=($hand -split ' ');order=$colors;active=$colors;score=40}}
function Card($seat,$card){@{color=$seat;card=$card}}
function Ask($req){Invoke-RestMethod "$base/act" -Method Post -ContentType 'application/json' -Headers @{'X-Mighty-Bridge'='1'} -Body ($req|ConvertTo-Json -Depth 12 -Compress) -TimeoutSec 35}
$p=Start-Process @launch
$child=$null
try{
  $health=$null
  for($i=0;$i -lt 60 -and !$health;$i++){Start-Sleep -Milliseconds 250;try{$health=Invoke-RestMethod "$base/health" -TimeoutSec 2}catch{}}
  if(!$health -or $health.buildSha256 -ne $hash){throw 'Running engine hash did not match package'}
  $pidOnPort=(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction Stop|Select-Object -First 1).OwningProcess
  $owned=Get-CimInstance Win32_Process -Filter "ProcessId=$pidOnPort"
  if(!$owned -or $owned.ExecutablePath -ne (Join-Path $App 'runtime/bin/java.exe')){throw 'Listener did not come from packaged runtime'}
  $child=$owned.ProcessId
  $on=@('trumpJokerFriendWaitForCall','noTrumpJokerOpeningWinnerRequired','noTrumpRebidPriority','declarerFriendWinnerYieldRefined','declarerMightyJokerRotation','declarerNoTrumpSideLoss','noTrumpLongMainFullReturn','contextualAuction','splitFifteenEntry','auctionPosterior','auctionPosteriorHybrid','noTrumpJokerFriendTiming','noTrumpJokerOrdinaryReturn','noTrumpMidTossFriend','friendFullAwardReturn','noTrumpMidToss','oppositionForecast','oppositionAttackRefresh','oppositionGuardHandoff','declarerEarlyLossTiming','openingFriendDevelopment')
  foreach($n in $on){if($health.strategyOptions."mighty.experimental.$n" -ne $true){throw "Default not ON: $n"}}
  foreach($n in @('noTrumpRebidRevised','noTrumpRebidPaths')){if($health.strategyOptions."mighty.experimental.$n" -ne $false){throw "Default not OFF: $n"}}
  if($health.strategyOptions.'mighty.ai.promotionFriend' -ne $true){throw 'promotionFriend lost'}
  $q=Req 'bidding' 'Red' 'H7 C10 DK D6 D4 DA C2 SA HA D2'
  $q.opening='Red'
  $q.auction=@(@{color='Red';type='bid';points=15;trump='N'},@{color='Blue';type='bid';points=16;trump='S'},@{color='White';type='pass'},@{color='Green';type='pass'},@{color='Yellow';type='pass'})
  $b=Ask $q
  if($b.type -ne 'bid' -or $b.points -ne 16 -or $b.trump -ne 'N'){throw 'B08-R2 HTTP fixture did not rebid 16NT'}
  $q=Req 'play' 'Green' 'JK D10 D3 H2 C7 S2 S3 D5 H3'
  $q.contract=@{points=16;trump='D'};$q.declarer='Red';$q.friend='JK'
  $q.history=@(@{number=1;winner='Yellow';plays=@((Card Red C2),(Card Blue C6),(Card White C4),(Card Green C5),(Card Yellow CA))})
  $q.trick=@((Card Yellow HA),(Card Red HJ),(Card Blue HK),(Card White HQ))
  $wait=Ask $q
  if($wait.card -ne 'H2'){throw "F01 wait smoke chose $($wait.card)"}
  $q.requestId=[guid]::NewGuid().ToString();$q.hand='JK D10 D3 C7 S2 S3 H3 H4' -split ' '
  $q.history+=@{number=2;winner='Red';plays=@((Card Yellow HA),(Card Red SA),(Card Blue HK),(Card White HQ),(Card Green H2))}
  $q.trick=@((Card Red D2),(Card Blue DQ),(Card White D4))
  $answer=Ask $q
  if($answer.card -ne 'JK'){throw "F01 call smoke chose $($answer.card)"}
  $q=Req 'friend' 'Red' 'C8 S4 H4 D4 HJ H10 HA H3 D6 D9';$q.contract=@{points=16;trump='N'};$q.discarded=@('C4','C2','S10')
  $safe=Ask $q
  if($safe.type -ne 'friend' -or $safe.friend -eq 'JK'){throw 'F02 smoke allowed Joker friend without a secure opener'}
  # D18: the same legal replay used in the engine test, with public friend and burial.
  $q=Req 'play' 'Red' 'SA JK CJ D2'
  $q.contract=@{points=16;trump='N'};$q.declarer='Red';$q.friend='HJ';$q.publicFriend='Yellow';$q.discarded=@('C3','D3','D4')
  $q.history=@(
    @{number=1;winner='Red';plays=@((Card Red HA),(Card Blue H2),(Card White H3),(Card Green H9),(Card Yellow HJ))},
    @{number=2;winner='Red';plays=@((Card Red HK),(Card Blue C2),(Card White H5),(Card Green H10),(Card Yellow H6))},
    @{number=3;winner='Red';plays=@((Card Red HQ),(Card Blue C8),(Card White H4),(Card Green S2),(Card Yellow DQ))},
    @{number=4;winner='Red';plays=@((Card Red CA),(Card Blue D9),(Card White C4),(Card Green C5),(Card Yellow C10))},
    @{number=5;winner='Red';plays=@((Card Red CK),(Card Blue D7),(Card White D6),(Card Green C7),(Card Yellow C9))},
    @{number=6;winner='Red';plays=@((Card Red CQ),(Card Blue S8),(Card White D8),(Card Green S6),(Card Yellow C6))}
  );$q.trick=@();$q.auction=@(@{color='Red';type='bid';points=16;trump='N'})
  $early=Ask $q
  if($early.card -ne 'D2'){throw "D18 HTTP smoke chose $($early.card)"}
  $q=Req 'play' 'Red' 'SJ S7 S6 S4 S3 DK HA HJ H9 H6'
  $q.contract=@{points=15;trump='S'};$q.declarer='Red';$q.friend='DA';$q.discarded=@('C2','C4','C5');$q.history=@();$q.trick=@()
  $b09=Ask $q
  if($b09.card -ne 'DK'){throw "B09-02 HTTP smoke chose $($b09.card)"}
  $q=Req 'play' 'Blue' 'CQ SQ C9 CK S2 C8 D10 D9 C10'
  $q.contract=@{points=16;trump='H'};$q.declarer='Red';$q.friend='CJ';$q.publicFriend='Blue'
  $q.history=@(@{number=1;winner='Red';plays=@((Card Red CA),(Card Blue CJ),(Card White C2),(Card Green C3),(Card Yellow C4))})
  $q.trick=@((Card Red H9));$q.auction=@(@{color='Red';type='bid';points=16;trump='H'})
  $noDonate=Ask $q
  if($noDonate.card -notin @('C9','S2','C8','D9')){throw "F08 HTTP smoke chose $($noDonate.card)"}
  # D19 exact friend-to-play handoff from the current personal revision.
  $q=Req 'friend' 'Red' 'D9 D5 SA HK DA D4 D7 DQ H4 D2'
  $q.roundId='d19-smoke-'+[guid]::NewGuid().ToString()
  $q.contract=@{points=16;trump='D'};$q.discarded=@('C9','CJ','CQ')
  $q.auction=@(@{color='Red';type='bid';points=16;trump='D'})
  $development=Ask $q
  if($development.friend -notin @('FIRST','JK','HA')){throw 'D19 invalid friend'}
  $q.requestId=[guid]::NewGuid().ToString();$q.phase='play';$q.declarer='Red'
  $q.friend=$development.friend;$q.history=@();$q.trick=@()
  $developmentOpening=Ask $q
  if($developmentOpening.card -ne 'H4'){throw 'D19 opening handoff lost'}

  # A synthetic reconstruction: original 13 cards and auction were not known.
  # Record each autonomous attempt; do not manufacture a 20NT response.
  $attempts=@();$sideReturn=$null
  foreach($i in 1..3){
    $q=Req 'discard' 'Red' 'SA D5 CA CK HA HQ HJ H10 H2 JK D2 S2 C2'
    $q.roundId='d17-side-smoke-'+[guid]::NewGuid().ToString()
    $q.contract=@{points=17;trump='H'};$q.contractHistory=@($q.contract)
    $q.auction=@(@{color='Red';type='bid';points=17;trump='H'},@{color='Blue';type='pass'},@{color='White';type='pass'},@{color='Green';type='pass'},@{color='Yellow';type='pass'})
    $q.balances=@{Red=40;Blue=40;White=40;Green=40;Yellow=40};$q.pot=0
    $t=[Diagnostics.Stopwatch]::StartNew();$d=Ask $q;$t.Stop()
    $attempts+=@{discard=$d;elapsedMs=$t.ElapsedMilliseconds}
    if($d.plannedContract.points -ne 20 -or $d.plannedContract.trump -ne 'N' -or @($d.declarations|Where-Object {$_.points -eq 20 -and $_.trump -eq 'H'}).Count -eq 0){continue}
    $history=@($q.contract)+@($d.declarations)
    $q.phase='friend';$q.requestId=[guid]::NewGuid().ToString()
    $q.hand=@($q.hand|Where-Object {$_ -notin $d.cards});$q.discarded=@($d.cards)
    $q.contract=$d.plannedContract;$q.contractHistory=$history
    $f=Ask $q
    if($f.friend -ne 'FIRST'){throw 'Full return exact first friend lost'}
    $q.phase='play';$q.requestId=[guid]::NewGuid().ToString();$q.declarer='Red';$q.friend=$f.friend;$q.history=@();$q.trick=@()
    $open=Ask $q
    if($open.card -notin @('D2','D5','S2')){throw "Full return opening lost: $($open.card)"}
    $sideReturn=@{discard=$d;friend=$f;opening=$open;history=$history};break
  }
  if(!$sideReturn){throw ('No verified 20H to 20NT first-friend preparation: '+($attempts|ConvertTo-Json -Depth 7 -Compress))}
  # B09-04: synthetic 15D award. Verify normal preparation then the same
  # request's persisted friend and opening, not a forced contract.
  $diamondAttempts=@();$diamondResolution=$null
  foreach($i in 1..3){
    $q=Req 'discard' 'Red' 'DA DK DQ DJ D10 D8 D4 JK C3 C5 S2 H3 H4'
    $q.roundId='b09-04-smoke-'+[guid]::NewGuid().ToString()
    $q.contract=@{points=15;trump='D'};$q.contractHistory=@($q.contract)
    $q.auction=@(@{color='Red';type='bid';points=15;trump='D'},@{color='Blue';type='pass'},@{color='White';type='pass'},@{color='Green';type='pass'},@{color='Yellow';type='pass'})
    $q.balances=@{Red=40;Blue=40;White=40;Green=40;Yellow=40};$q.pot=0
    $t=[Diagnostics.Stopwatch]::StartNew();$d=Ask $q;$t.Stop()
    $diamondAttempts+=@{discard=$d;elapsedMs=$t.ElapsedMilliseconds}
    if($d.plannedContract.trump -ne 'N'){continue}
    $hist=@($q.contract)+@($d.declarations)
    $q.phase='friend';$q.requestId=[guid]::NewGuid().ToString()
    $q.hand=@($q.hand|Where-Object {$_ -notin $d.cards});$q.discarded=@($d.cards)
    $q.contract=$d.plannedContract;$q.contractHistory=$hist
    $f=Ask $q
    if($f.friend -ne 'SA'){continue}
    $q.phase='play';$q.requestId=[guid]::NewGuid().ToString();$q.declarer='Red';$q.friend=$f.friend;$q.history=@();$q.trick=@()
    $open=Ask $q
    if($open.card -match '^D'){continue}
    $diamondResolution=@{discard=$d;friend=$f;opening=$open;history=$hist};break
  }
  if(!$diamondResolution){throw ('No verified 15D -> NT Mighty side invitation: '+($diamondAttempts|ConvertTo-Json -Depth 7 -Compress))}
  $zipfile=[IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Zip).Path)
  try{
    $entry=$zipfile.Entries|Where-Object {$_.FullName.Replace('\','/') -eq 'MightyBot/app/bot-bridge.jar'}
    if(!$entry){throw 'ZIP has no engine'}
    $stream=$entry.Open()
    try{$zh=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($stream)).ToLowerInvariant()}finally{$stream.Dispose()}
    if($hash -ne $zh){throw 'ZIP engine differs from package'}
  }finally{$zipfile.Dispose()}
  $raw=[IO.File]::ReadAllBytes((Join-Path $App 'MightyBot.exe'));$pe=[BitConverter]::ToInt32($raw,0x3c)
  if([BitConverter]::ToUInt16($raw,$pe+4) -ne 0x8664){throw 'Launcher is not x64'}
  $result=[ordered]@{defaultPort=$normal;port=$port;bridgeSha256=$hash;health=$health;bid=$b;wait=$wait;answer=$answer;friend=$safe;earlyLoss=$early;b09MightyOpening=$b09;noDonate=$noDonate;
    d19Friend=$development;d19Opening=$developmentOpening;sideReturnAttempts=$attempts;sideReturn=$sideReturn;
    diamondAttempts=$diamondAttempts;diamondResolution=$diamondResolution;
    zipSha256=(Get-FileHash -LiteralPath $Zip -Algorithm SHA256).Hash.ToLowerInvariant();zipBytes=(Get-Item -LiteralPath $Zip).Length}
  $result|ConvertTo-Json -Depth 15|Set-Content -LiteralPath (Join-Path $Evidence 'package-smoke.json') -Encoding utf8
  $result|ConvertTo-Json -Depth 15
}finally{
  if($child){Stop-Process -Id $child -ErrorAction SilentlyContinue}
  if($p -and !$p.HasExited){Stop-Process -Id $p.Id -ErrorAction SilentlyContinue}
}
