$out='outputs/s06';$rows=foreach($f in Get-ChildItem $out -Filter 'fixed-*.tsv'){
foreach($line in Get-Content $f.FullName){if(!$line.StartsWith("H`t")){continue};$a=$line.Split("`t");if($a[4] -ne 'USERfirst'){continue}
$history=$a[7]
$tricks=[regex]::Matches($history,'PublicTrick\[number=TrickNumber\[value=(\d+)\], cards=\[(.*?)\], winner=Seat\[index=(\d+)\]\]')
if($tricks.Count -lt 2){continue}
$t1=$tricks[0];$t2=$tricks[1];$fseat=[int]$t1.Groups[3].Value;$cards=[regex]::Match($a[5], "Seat\[index=$fseat\]=\[([^\]]+)\]").Groups[1].Value.Split(', ')
$played=$t1.Groups[2].Value;$first=[regex]::Match($played, "seat=Seat\[index=$fseat\], action=StandardPlay\[card=(D\w+)").Groups[1].Value
$returnAvailable=@($cards|Where-Object {$_ -like 'D*' -and $_ -ne $first}).Count -gt 0
$returned=$t2.Groups[2].Value -match '^PublicPlay\[seat=Seat\[index=\d+\], action=StandardPlay\[card=D'
$sa=$t2.Groups[2].Value -match 'seat=Seat\[index=0\], action=StandardPlay\[card=SA'
$jokerD=$history -match 'seat=Seat\[index=0\], action=JokerLead\[declaredSuit=DIAMOND'
[pscustomobject]@{Cohort=$a[1];Mode=$a[3];Seed=$a[2];FriendSeat=$fseat;ReturnAvailable=$returnAvailable;ReturnedDiamond=$returned;MightyOnSecond=$sa;JokerLeadDiamond=$jokerD}
}}
$rows|Export-Csv docs/testing/fifteen-fight/s06-data/user-return.csv -NoTypeInformation -Encoding utf8
$rows|Group-Object Cohort,Mode|%{[pscustomobject]@{G=$_.Name;N=$_.Count;Available=@($_.Group|? ReturnAvailable).Count;Returned=@($_.Group|? ReturnedDiamond).Count;Mighty=@($_.Group|? MightyOnSecond).Count;JokerD=@($_.Group|? JokerLeadDiamond).Count}}|Format-Table
