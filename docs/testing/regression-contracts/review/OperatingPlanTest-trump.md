# mighty.ai.play.OperatingPlanTest

| 메서드 | 판정 | 근거 |
|---|---|---|
| probesTrumpAceAfterMightyBeforeJoker() | 유지 | 엿삽 솔 초구 마이티 후 삽A로 기루 분포를 확인할 수 있어 조커 지정권을 소비할 필요가 없다. |
| mightyStillPrecedesAceProbe() | 유지 | 같은 패의 초구에서는 기루 선출 제한이 있다. 마이티로 선을 유지하는 진입점과 다음 구 삽A를 분리해 보호한다. |
| stopsForcingJokerTrumpAfterSuccessfulAceProbe() | 유지 | 초구 삽 세 장과 2구 다섯 장, 손패 다섯 장으로 기루가 끝났다. 추가 삽컴만 금지한다. 세 사람이 초구 다리가 없는 극단적 배분이다. |
| infersFriendFromEarlyReturn() | 수정 | 엿삽 주공이 삽2 한 장이고 세 명이 모두 무늬가 없던 조합을 마이티와 기루 여섯 장으로 바꿨다. 끌A 승자의 삽K 반환을 우호 신호로 읽되 조커프 공식 공개는 기다린다. |
| oppositionUsesSamePublicFriendSignal() | 수정 | 같은 2구를 삽2 보유 야당 시점으로 본다. 미공개 반환자를 동료로 오인하지 않는지 본다. 비주공의 묻기 인수를 비웠다. |
| oppositionCannotBypassTrumpAvoidanceWithMaster() | 수정 | 야당 마이티·삽AK 보유로 솔 주공이 상당히 불리한 극단 사례다. 탑 기루만으로 탈기 근거가 되지 않는다. 묻기를 야당 입력에서 제거했다. 일반적인 솔 비딩 사례로 쓰지 않는다. |
| keepsStrongLastTrumpWhenSidesAreWeak() | 수정 | 트 4~6구를 AKQ로 변경하고 J를 묻어 주공 트2와 함께 전원 무문양을 설명한다. 외부 삽K를 빼도 사이드 승구가 없어 A를 회수용으로 남긴다. |
| extractsLastWeakerTrumpForConnectedSide() | 수정 | 트 AKQ와 묻힌 J2를 반영했다. 이번에는 끌AK를 보호하려고 삽A로 K를 뺀다. 기루를 남기는 앞 사례와 짝을 이룬다. |
| preservesLastTrumpWhenFriendCanStillHoldTheOther() | 유지 | 외부 삽8은 초구에 공개된 조커프에게도 가능하다. 무조건 제거하지 않고 끌A로 진행한다. 초구 조커 무효 사용은 소유자를 공개하는 합성 전제다. |
| playsSideBeforeLosingLastTrumpLead() | 수정 | 같은 트 전원 무문양 모순을 고쳤다. 내 삽2로 외부 A를 뽑으면 선을 잃으므로 끌A부터 진행한다. |

마지막 기루 비교에서 초구 조커 소모는 마쪼가 더 이상 개입하지 않게 한 합성 조건이다. 초구 무효 조커를 권장하지 않는다.
