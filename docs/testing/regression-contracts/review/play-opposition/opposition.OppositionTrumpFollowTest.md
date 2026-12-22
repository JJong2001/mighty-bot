# mighty.ai.play.opposition.OppositionTrumpFollowTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| sacrificesEachConfirmedIntermediateRankWhenThreatIsBehind() | 수정 | 다리2에 T·J·Q와 5 두 장이면 짧은 중간 점수를 먼저 내어 특수카드를 압박한다. 뒤에 남은 자리가 실제 주공인지 확인하도록 고쳤다. |
| preservesOrdinaryTopButPressuresBlockedShortHonor() | 수정 | 다리A5는 5를 내서 탑을 지키고 K5는 외부 A에 막혀 K로 압박한다. 엔진의 탑 판정에 기대값을 맡기던 순환 검증을 제거했다. |
| doesNotSacrificeAfterBothSpecialsWerePlayed() | 유지 | 초구에 마쪼가 모두 소진됐다면 다리T로 해당 특수카드를 압박할 이유가 없어 5를 낸다. 솔에서 마쪼가 모두 외부인 극단 조건 실험이다. |
| doesNotSacrificeWhenDeclarerHasAlreadyPlayedThisTrick() | 수정 | 다리2를 주공이 이미 냈다면 뒤에는 야당만 남아 5를 낸다. 임의 좌석 대신 실제 주공의 응수 완료를 확인한다. |
