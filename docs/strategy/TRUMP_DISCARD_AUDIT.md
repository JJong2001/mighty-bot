# 기루 공약의 묻기 검사

공통판 2effc32에서 시작 10장에 낙찰 문양 5장 이상을 가진 배패를 생성했다. 15~17 낙찰과 주공 0번을 고정하고 실제 입찰 과정은 생략했다. 같은 패를 다른 경로로 재확인한 결과는 합산하지 않는다. 시간 제한이 있는 비교 결과는 재실행 시 달라질 수 있다.

| 경로 | 표본 | 최종 기루를 묻은 판 |
|---|---:|---:|
| RuleDiscardPolicy 단독, 공약 고정 | 2,400 | 4 |
| 같은 정책, 시작 기루 8장 이상 별도 표본 | 240 | 3 |
| 바닥 후 PreparationPlanner, 첫 24판 재사용 | 24 | 0 (기루 23판, 노기루 1판) |
| RoundPreparation, 별도 배패에서 바닥 전부터 프렌드 지정까지 | 12 | 1 |

## 일반적인 길이에서도 기루를 묻은 사례

full 8은 17♠ 낙찰 후 그대로 17♠ 조커 프렌드다. 최초 ♠QJ10842 ♦A3 ♣Q8에 바닥 ♠6 ♥3 ♣2가 들어왔다. 단독 정책은 ♦3 ♣Q ♥3을 묻었고, 실제 준비 절차는 ♦3 ♥3 ♠10을 묻었다. 같은 배패로 세 번 더 재생해 같은 결과를 얻었다. 두 선택 모두 점수 카드 한 장을 묻지만 후자는 기루 한 장을 줄이고 ♣Q를 남긴다. 이 비교만으로 어느 쪽이 정산상 유리한지는 알 수 없다.

## 재현

engine에서 JDK 17로 실행한다. CSV의 hand는 최초 10장 다음에 바닥 3장을 붙인 순서다. finalBuried는 최종 기루 기준이며 노기루는 0이다.

```powershell
.\gradlew.bat :compileJava
javac -encoding UTF-8 -cp build/classes/java/main -d build/replay benchmark/mighty/benchmark/TrumpDiscardAudit.java
$audit = @('-Xmx768m','-cp','build/replay;build/classes/java/main','mighty.benchmark.TrumpDiscardAudit')
java @audit fixed 2400
java @audit long 240
java @audit live 24
java @audit full 12
java @audit repeat 3
java @audit recheck 7
```

## 단독 정책에서 기루를 묻은 7판의 실제 준비 절차 재검사

- fixed 291, 446, 1495는 기존 공약을 유지하고 기루를 보존했다. 828은 15♠에서 16♦로 바꿔 ♠3·4·5를 묻었다.
- long 115는 16♣에서 20노로 바꿨다. long 154는 17♥를 유지하고 ♥10·♦10·♠Q를 묻었다. 기루 10장과 마이티가 있어 마이티 보존 시 기루 한 장을 묻어야 한다.
- long 134는 15♥를 유지하고 ♥10·J·Q를 묻었다. 바닥 포함 ♥11장과 ♠A·9이므로 마이티 보존에 필요한 기루 묻기는 두 장이다. ♠9까지 남긴 이유는 별도 검토 대상이다.

표본은 낙찰 직후부터 시작하므로 실제 기루 묻기 빈도로 일반화할 수 없다. 추론에서 기루 묻기 가능성을 0으로 고정하면 위 사례와 충돌한다.
