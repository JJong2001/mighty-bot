# mighty.ai.play.JokerCallInferenceTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| completedCallKeepsOnlyLeaderAndMightyResponder(Trump)[1] | 유지 | 삽 기루에서 끌3 빵에 다리A로 응답한 자리와 발사자만 조커 후보로 남는다. |
| completedCallKeepsOnlyLeaderAndMightyResponder(Trump)[2] | 유지 | 다리 기루에서는 마이티가 삽A라 끌3에 삽A를 낸 사람은 배제할 수 없다. |
| completedCallKeepsOnlyLeaderAndMightyResponder(Trump)[3] | 유지 | 트 기루의 1구 다리A 승자가 총을 쏜다. 2구 삽A 응답자와 발사자만 가능하다. |
| completedCallKeepsOnlyLeaderAndMightyResponder(Trump)[4] | 유지 | 끌 기루는 삽3이 총이다. 같은 삽의 마이티로 대신 낼 수 있어 그 보유자도 남긴다. |
| completedCallKeepsOnlyLeaderAndMightyResponder(Trump)[5] | 유지 | 노기루의 일반 조커 보유 추정보다 실제 끌3 발사와 마이티 응답을 우선한다. |
| currentCallDoesNotExcludeMightyResponderOrSeatStillWaiting(Trump)[1] | 유지 | 삽 공약 진행 중 빵에 다리A가 나오면 아직 응답하지 않은 주공과 발사자도 남긴다. |
| currentCallDoesNotExcludeMightyResponderOrSeatStillWaiting(Trump)[2] | 유지 | 다리 공약 빵에 삽A가 나와도 뒤 자리를 응답 전부터 배제하지 않는다. |
| currentCallDoesNotExcludeMightyResponderOrSeatStillWaiting(Trump)[3] | 유지 | 트 공약의 일반 끌4 응답자는 제외하되 대기자와 삽A 보유자는 포함한다. |
| currentCallDoesNotExcludeMightyResponderOrSeatStillWaiting(Trump)[4] | 유지 | 끌 공약에서 삽3 발사를 일반 추종으로 오인하지 않는다. 삽4 응답자만 빠진다. |
| currentCallDoesNotExcludeMightyResponderOrSeatStillWaiting(Trump)[5] | 유지 | 노기루 진행 중 조커 응답 전에는 발사자·마이티·대기자의 세 자리가 모두 가능하다. |
| ordinaryGunLeadDoesNotForceAnyResponse(Trump)[1] | 유지 | 삽 기루에서 호출 표시 없는 끌3에 다리A가 나와도 일반 응답자들의 조커를 배제하지 않는다. |
| ordinaryGunLeadDoesNotForceAnyResponse(Trump)[2] | 유지 | 다리 기루의 끌3 일반 선출은 삽A를 낸 자리뿐 아니라 다른 자리도 후보로 남긴다. |
| ordinaryGunLeadDoesNotForceAnyResponse(Trump)[3] | 유지 | 트 기루의 총 카드 자체는 호출 근거가 아니다. 끌4·5·6 추종도 강제 조커 미보유가 아니다. |
| ordinaryGunLeadDoesNotForceAnyResponse(Trump)[4] | 유지 | 끌 기루의 삽3을 일반 카드로 내면 삽 추종을 호출 증거로 쓰지 않는다. |
| ordinaryGunLeadDoesNotForceAnyResponse(Trump)[5] | 유지 | 노기루도 빵 선언이 없으면 자기 외 네 자리 모두 조커를 가질 수 있다. |
| callerWithoutJokerCanIdentifyOnlyMightyResponder() | 유지 | 자신이 발사했고 조커를 들지 않았으므로 다 응답한 뒤 마이티를 낸 자리만 손패 후보로 남는다. |
| ownJokerRemainsKnownBeforeForcedResponse() | 유지 | 내가 직접 조커를 들고 응답할 차례라면 타인의 추정보다 보유 사실이 우선하고 조커 외 행동은 없다. |
| mightyResponseRemainsLegalWithJokerInSameHand(Trump)[1] | 유지 | 삽 기루의 유효 빵은 조커와 다리A 두 응답 모두 합법이다. |
| mightyResponseRemainsLegalWithJokerInSameHand(Trump)[2] | 유지 | 다리 기루에서는 끌3에 조커 또는 삽A만 가능하다. |
| mightyResponseRemainsLegalWithJokerInSameHand(Trump)[3] | 유지 | 트 기루라도 기루7은 조커콜을 막지 못하고 삽A는 가능하다. |
| mightyResponseRemainsLegalWithJokerInSameHand(Trump)[4] | 유지 | 끌 기루에서 삽3을 쐈을 때 삽A는 같은 문양이면서도 유효한 조커 대체다. |
| mightyResponseRemainsLegalWithJokerInSameHand(Trump)[5] | 유지 | 노기루에서 마쪼를 동시에 보유해도 조커를 무조건 내도록 제한하지 않는다. |
| playedJokerIsNotAssignedToAnyRemainingHand() | 유지 | 실제로 2구에 조커가 소모되면 보유 후보와 상대 가중치 모두 비어야 한다. |
| callEvidenceStopsAddingFourthPointToDeclarerWinner() | 수정 | 야당에 조커가 집중될 때 앞선 트 AKQ에 네 번째 점수를 보태지 않는다. 같은 선택의 0점 단언 중복만 없애고 끌T 위험과 실제 다리5 선택은 남겼다. |
| sameCardsWithoutCallDoNotNarrowJokerOwnership() | 유지 | 같은 카드라도 빵이 없으면 상대 조커 집중 근거가 없어지는 대조다. |
| existingPlanAfterUsesCallConstraints(boolean, LeadProspect)[1] | 유지 | 끌3 호출에 응답한 뒤 트K로 잡았을 때 조커 후보가 앞자리로 좁혀져 우리 편 선이 예상된다. |
| existingPlanAfterUsesCallConstraints(boolean, LeadProspect)[2] | 유지 | 보통 끌3이었다면 트K 뒤 조커를 배제할 수 없어 선 전망이 미정으로 남는다. |
