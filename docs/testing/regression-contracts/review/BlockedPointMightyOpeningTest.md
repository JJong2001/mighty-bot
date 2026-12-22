# BlockedPointMightyOpeningTest 개별 검수

기준 a637fcd.csv. 첫 17건은 developsSideWithoutBreakingPromotablePoints의 CsvSource 순서다. 주공이 곱트 마이티프로 끌을 개발하는 초구다. 트 장수는 끌 장수에 맞춰 변하므로 서로 다른 길이의 행을 한 장만 바뀐 비교로 해석하지 않는다.

| 순번 | 끌 | 판정 | 근거 |
|---|---|---|---|
| 1 | QT5 | 유지 | T로 점수를 실으면서 상위를 유도하고 고립 Q를 남긴다. |
| 2 | Q75 | 유지 | T가 사라져 5로 호출한다. 7보다 5를 택하는 것은 낮은 패부터 쓰는 기존 순서다. |
| 3 | KQ5 | 유지 | 5로 호출하고 한 장이 A에 맞아도 다른 한 장이 탑이 된다. |
| 4 | AQ5 | 유지 | 5 호출과 A 선취 후 Q 호출이 모두 가능하다. 첫 수 Q와 혼동하지 않는다. |
| 5 | T75 | 유지 | 승격하려면 상위 네 장을 넘어야 하는 T를 마이티에 싣는다. |
| 6 | QJ5 | 수정 | Q와 J 사이에 다른 랭크가 없다. 두 점수 모두 호출 가능하다. |
| 7 | JT5 | 수정 | J도 T처럼 한 점이며 연결을 끊지 않는다. |
| 8 | KJ5 | 유지 | J와 K 사이의 Q 때문에 두 카드가 동등하지 않다. J로 호출해 K를 살린다. |
| 9 | KQT5 | 유지 | T로 호출하면 KQ가 남는다. J가 없어 T까지 같은 묶음으로 취급할 수 없다. |
| 10 | QJT5 | 수정 | 세 점수가 연속이라 어느 하나로 호출해도 두 장이 상대적으로 연결된다. |
| 11 | KQJ5 | 유지 | A 한 장만 넘으면 연속 승구가 되므로 5를 사용한다. |
| 12 | AQJ5 | 유지 | 사용자 판단은 5 호출이다. A와 QJ를 보존하면서 K 소진을 유도한다. |
| 13 | AJT5 | 수정 | Q까지 빠져 있어 J와 T 중 하나로 먼저 점수를 싣는다. 두 장의 순서는 자유다. |
| 14 | QJ75 | 수정 | 물패가 두 장이어도 Q와 J의 상대적인 연결은 같다. |
| 15 | QJT75 | 수정 | 끌 다섯 장에서도 연속 점수 3장 중 T만 강제할 근거가 없다. |
| 16 | KQ75 | 수정 | KQ 보존이 목적이므로 5와 7 모두 물패 호출로 허용한다. |
| 17 | KQJT5 | 유지 | 전부 A 바로 아래인 네 점수를 지키고 유일한 5로 요청한다. |

| 메서드 | 판정 | 근거 |
|---|---|---|
| seeksMightyAfterDrawingTrumpsAccordingToJokerExposure [1] | 수정 | 조커 생존 시 끌A 뒤 트A 선출을 평가 정책에서도 확인한다. 트AK 후 끌Q 호출은 점수를 실어 마이티를 만나는 계획이다. |
| 같은 메서드 [2] | 수정 | 조커가 트A를 먹고 삽2를 트8로 간한 뒤에도 끌Q로 호출한다. 조커 소모만으로 끌5로 바뀌지 않게 한다. 앞 사례와 구 수가 다르다. |
| uncertainSupportDoesNotExposeTheTen | 수정 | 초구프와 조커프는 초구 승리가 보장되지 않는다. 끌T 노출을 피하는 끌5를 평가에서도 확인한다. |
| savesGunAndTakesAceFirst | 수정 | 끌3을 갖고 있을 때 끌A로 선을 잡아 다음 구 조커콜 기회를 확보한다. 평가에서도 초구를 확인하며 실제 2구는 다루지 않는다. |
| keepsMightyUnderDeclarersOrdinaryTopWhenAnotherFollowIsLegal | 수정 | 삽 기루에서 주공 다리K가 일반 탑이다. 아직 간이 나오지 않았으므로 낮은 다리로 따라 주공의 조커콜 선택권을 보존한다. |
| leadsBlockedTenFromTheShortSideAndKeepsTheTrumpRun | 유지 | 다리 8장을 건드리지 않고 끌 T6 중 승격하기 힘든 T를 마이티에 맡긴다. |
| keepsTheKingWhenOneOutsideAboveItCanBeCleared | 수정 | T를 K로 바꾸면 A 하나만 제거하면 된다. 6으로 호출하는지 평가에서도 확인한다. |
| mightyFriendTakesThePointLeadWhenThereIsNoOrdinaryWinner | 수정 | 바로 뒤 프렌드는 끌2로 T를 보호할 수 없다. 마이티로 받는지 평가까지 확인한다. |
| mightyFriendWinsWithAnOrdinaryAceWhenThatIsEnough | 수정 | 막자리에서 끌A가 Q를 확실하게 이긴다. 마이티를 남겨 기루에 쓸 수 있는지 평가에서도 확인한다. |

## 동료 검토 요청

곱트 마이티프, 주공 트 AKQJ9 다리3에 끌 AQJ5 또는 AJT5다. 사용자는 두 경우 모두 끌A 선출을 선호하지 않는다. 현재는 각각 5와 J 또는 T를 허용한다. 동료에게는 A 선취 후 점수 호출이 더 유리한 배분이 있는지, 첫 구 간 위험과 이후 프렌드 반환 기회를 감안해도 허용할 만한지 의견을 요청한다. 끌 AQ5의 두 가지 허용 수순을 이 두 패에 자동 적용하지 않는다.
