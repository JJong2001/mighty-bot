param([string]$InputDir='outputs/phase35-audit',[string]$Output='outputs/phase35-audit/summary.csv')
$ErrorActionPreference='Stop'
$rows=@()
foreach($name in @('timed','fixed')){
  $row=$null
  foreach($l in Get-Content (Join-Path $InputDir "$name.tsv") -Encoding utf8){
    $p=$l -split "`t"
    switch($p[0]){
      'CASE' { $row=[ordered]@{case=$p[1];mode=$p[2];clock=$p[3];seed=$p[4];award=$p[5];current=$p[6];own=$p[7];kitty=$p[8];flags=$p[10];ordinaryCount='';contracts='';burialPairCount=0;fastBase='';initialSelected='';selected='';ms='';resolved='';openingMatches='';friendMatches='';contractMatches='';plannedSecondWhenOwnLead='';chips='';points='';makes='';backrun='';firstTwo='';evidence=''} }
      'COUNT' { if($p[1]-eq 'ORDINARY'){$row.ordinaryCount=[int]$p[2];$row.contracts=$p[3]}else{$row.burialPairCount=[int]$p[2]} }
      'FAST_BASE' { $row.fastBase=$p[1] }
      'SELECT_STAGE' { $row.initialSelected=$p[1] }
      'SELECT' { $row.ms=[int]$p[1];$row.selected=$p[2] }
      'RESOLVE' { $row.resolved=($p[1..($p.Count-1)]-join ' ') }
      'EXEC' {
        $first=[regex]::Match($row.selected,'openingLead=Optional\[([^\]]+)\]').Groups[1].Value
        $second=[regex]::Match($row.selected,'secondLead=Optional\[([^\]]+)\]').Groups[1].Value
        $friend=[regex]::Match($row.selected,'friend=(.+?), reason=').Groups[1].Value
        $contract=[regex]::Match($row.selected,'contract=(Bid\[[^\]]+\])').Groups[1].Value
        $actual=[regex]::Matches($p[3],'Seat\[index=(\d+)\]:([^,\]\s]+)')
        $row.openingMatches=if($first){$actual.Count -gt 0 -and $actual[0].Groups[2].Value -eq $first}else{'not specified'}
        $row.friendMatches=$p[2] -eq "Optional[$friend]"
        $row.contractMatches=$p[1] -eq $contract
        $row.plannedSecondWhenOwnLead=if(!$second){'not specified'}elseif($actual.Count -lt 6 -or $actual[5].Groups[1].Value -ne '0'){'lead not retained'}else{$actual[5].Groups[2].Value -eq $second}
        $row.firstTwo=$p[3]
        $row.points=[int]($p[4]-replace '^points=','')
        $row.chips=[int]($p[5]-replace '^chips=','')
        $row.makes=$p[6]-replace '^makes=',''
        $row.backrun=$p[7]-replace '^backrun=',''
      }
      'TRACE' { if($p[1] -match '^(D06 (candidates|screen|confirmed|incomplete|comparison)|D13 (candidates|selected)|D19_DEVELOPMENT_FRIEND|E02 (timeout|admitted|selected|screen pairs)|PUBLIC_RETURN_POLICY_PARITY|INSUFFICIENT_PAIRED_EVIDENCE|NO_COMPLETED_SAMPLE|FINAL_SIDE_RESOLUTION|PREPARED_UPGRADE_CONFIRM)'){$row.evidence+=($p[1] -split ' plans=',2)[0]+' || ' } }
      'END' { $rows+=[pscustomobject]$row; $row=$null }
    }
  }
}
$rows|Export-Csv $Output -NoTypeInformation -Encoding utf8
$rows|Group-Object clock|ForEach-Object {Write-Host "$($_.Name) count=$($_.Count)"}
$rows|Where-Object {$_.openingMatches -eq $false -or $_.friendMatches -eq $false -or $_.contractMatches -eq $false -or $_.plannedSecondWhenOwnLead -eq $false}|Select-Object case,mode,clock,openingMatches,friendMatches,contractMatches,plannedSecondWhenOwnLead|Format-Table
