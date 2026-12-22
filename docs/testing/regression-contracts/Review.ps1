$ErrorActionPreference = 'Stop'
$index = @{}
$root = Join-Path $PSScriptRoot 'review'
foreach ($file in Get-ChildItem -LiteralPath $root -Recurse -Filter '*.md') {
    $lines = Get-Content -LiteralPath $file.FullName -Encoding utf8
    $class = $lines[0] -replace '^# ', ''
    for ($i = 1; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -notmatch '^\|\s*([^|]+)\|\s*(유지|수정|보류|삭제)\s*\|\s*(.+?)\s*\|$') { continue }
        $method = $Matches[1].Trim().Trim([char]96)
        $key = "$class#$method"
        if ($index.ContainsKey($key)) { throw "중복 검수 $key" }
        $index[$key] = [pscustomobject]@{
            판정 = $Matches[2]
            근거 = $Matches[3]
            위치 = $file.FullName.Substring($root.Length + 1).Replace('\', '/') + '#L' + ($i + 1)
        }
    }
}
$rows = Import-Csv (Join-Path $PSScriptRoot 'a637fcd.csv') -Encoding utf8
$results = foreach ($row in $rows) {
    $key = $row.클래스 + '#' + $row.'메서드와 순번'
    if (!$index.ContainsKey($key)) { throw "누락 $key" }
    $item = $index[$key]
    if ([string]::IsNullOrWhiteSpace($item.근거)) { throw "근거 없음 $key" }
    [pscustomobject]@{
        클래스 = $row.클래스
        실행 = $row.'메서드와 순번'
        표시명 = $row.표시명
        기존역할 = $row.'검사 역할'
        판정 = $item.판정
        근거 = $item.근거
        문서 = $item.위치
    }
    $index.Remove($key)
}
if ($index.Count) { throw "기준에 없는 항목 $($index.Keys)" }
$results | Export-Csv (Join-Path $PSScriptRoot 'review.csv') -Encoding utf8 -NoTypeInformation
$results | Group-Object 기존역할, 판정 | Select-Object Count, Name
