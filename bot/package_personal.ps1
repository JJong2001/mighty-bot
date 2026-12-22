param([Parameter(Mandatory)][string]$Jdk)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$head = (& git -C $repo rev-parse HEAD).Trim()
if ($LASTEXITCODE -ne 0 -or $head -notmatch '^[a-f0-9]{40}$') { throw 'Cannot resolve source commit.' }
if ((& git -C $repo status --porcelain --untracked-files=no)) { throw 'Tracked source differs from HEAD.' }
$name = "MightyBot-Personal-$($head.Substring(0,7))-Windows-x64"
$folder = Join-Path $repo "outputs/$name"
$zip = "$folder.zip"
if ((Test-Path -LiteralPath $folder) -or (Test-Path -LiteralPath $zip)) { throw 'Refusing to overwrite a personal package.' }
$engine = Join-Path $repo 'engine'
$env:JAVA_HOME = (Resolve-Path $Jdk).Path
& (Join-Path $engine 'gradlew.bat') -p $engine --offline --console=plain :bridge:botJar :launcher:jar
if ($LASTEXITCODE -ne 0) { throw 'Engine/launcher build failed.' }
$jar = Join-Path $PSScriptRoot 'build/libs/bot-bridge.jar'
$launcher = Join-Path $PSScriptRoot 'launcher/build/libs/bot-launcher.jar'
$version = [regex]::Match([IO.File]::ReadAllText((Join-Path $engine 'src/mighty/ApplicationInfo.java')),'VERSION\s*=\s*"([0-9.]+)"').Groups[1].Value
if (!$version) { throw 'Required package inputs are missing.' }
$stage = Join-Path ([IO.Path]::GetTempPath()) ('MightyBot-Personal-' + [Guid]::NewGuid())
$inputDir = Join-Path $stage 'input'
$runtime = Join-Path $stage 'linked-runtime'
New-Item -ItemType Directory -Path $inputDir | Out-Null
Copy-Item -LiteralPath $jar,$launcher -Destination $inputDir
# A personal build must never be replaced by the public update channel.
@("bundledVersion=$version", 'manifestUrl=') | Set-Content -Encoding ASCII (Join-Path $inputDir 'updates.properties')
$modules = & (Join-Path $Jdk 'bin/jdeps.exe') --multi-release 17 --print-module-deps $jar $launcher
if ($LASTEXITCODE -ne 0 -or !$modules) { throw 'Java module detection failed.' }
$linked = ((($modules -split ',') + @('jdk.crypto.ec')) | Sort-Object -Unique) -join ','
& (Join-Path $Jdk 'bin/jlink.exe') --add-modules $linked --strip-debug --no-header-files --no-man-pages --output $runtime
if ($LASTEXITCODE -ne 0) { throw 'Bundled runtime failed.' }
New-Item -ItemType Directory -Path $folder | Out-Null
& (Join-Path $Jdk 'bin/jpackage.exe') --type app-image --dest $folder --input $inputDir --name MightyBot --app-version $version --main-jar bot-launcher.jar --main-class mighty.launcher.BotLauncher --runtime-image $runtime --java-options '-Dfile.encoding=UTF-8' --win-console
if ($LASTEXITCODE -ne 0) { throw 'Windows app-image packaging failed.' }
$app = Join-Path $folder 'MightyBot'
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'record_settings.cmd') -Destination $app
$hash = (Get-FileHash -LiteralPath (Join-Path $app 'app/bot-bridge.jar') -Algorithm SHA256).Hash.ToLowerInvariant()
@("sourceCommit=$head","engineVersion=$version","bridgeSha256=$hash",'updateChannel=disabled-personal') |
  Set-Content -Encoding ASCII (Join-Path $app 'PERSONAL-BUILD.txt')
@('마이티 개인판 (Windows x64)', '',
  'ZIP 전체를 풀고 MightyBot.exe를 실행합니다. app과 runtime 폴더는 함께 둡니다.',
  '준비 완료 창을 열어 둔 채 기존 게임에서 연결을 사용합니다.',
  '별도 Java 설치나 JVM 옵션은 필요하지 않습니다.',
  '이 개인판은 공개 업데이트 피드로 엔진을 바꾸지 않습니다.',
  '기존에 실행 중인 마이티 봇이 있다면 그 창을 닫은 뒤 실행합니다.') |
  Set-Content -Encoding UTF8 (Join-Path $app '사용법.txt')
Compress-Archive -LiteralPath $app -DestinationPath $zip
[pscustomobject]@{ Commit=$head; App=$app; Zip=$zip; BridgeSha256=$hash }
