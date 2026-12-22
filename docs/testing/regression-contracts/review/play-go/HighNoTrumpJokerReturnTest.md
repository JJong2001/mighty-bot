# mighty.ai.play.HighNoTrumpJokerReturnTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| readsTheOpeningBeforeTheLowJokerCall(String)[1] | 유지 | 삽K 후 다리5로 조커프를 찾았다. 더 높은 일반 삽 탑을 남겼다는 신호가 없어 다른 문양으로 반환한다. |
| readsTheOpeningBeforeTheLowJokerCall(String)[2] | 유지 | 삽Q 선취는 K를 남겼을 가능성이 있어 삽 소진으로 판정하지 않는다. |
| readsTheOpeningBeforeTheLowJokerCall(String)[3] | 유지 | 삽J도 QK의 가능성을 남긴다. K에서만 나오는 소진 단서를 구분한다. |
| returnsTheLowRequestWithoutSeeingTheSpadeHonors(int, int)[1] | 유지 | 엿삽→곱노에서 끌A 후 다리2로 조커를 요청했다. 프렌드가 삽 상위를 추측해 삽으로 되돌리지 않는다. |
| returnsTheLowRequestWithoutSeeingTheSpadeHonors(int, int)[2] | 유지 | 곱삽→덜노에서도 주공 마이티를 삽에 직접 쓸 수 있어 다리 요청을 우선한다. |
| returnsTheLowRequestWithoutSeeingTheSpadeHonors(int, int)[3] | 유지 | 덜삽→홉노는 공약이 높아도 손패 비공개를 유지하며 같은 다리 반환을 확인한다. |
| returnsTheLowRequestWithoutSeeingTheSpadeHonors(int, int)[4] | 유지 | 엿삽→홉노처럼 세 단계 뛰어도 호출과 삽 주력의 관계는 같다. |
| returnsTheAnnouncedNonMightySuit(int)[1] | 유지 | 엿트→곱노는 마이티가 트에 직접 들어갈 수 없어 공개한 트를 반환한다. |
| returnsTheAnnouncedNonMightySuit(int)[2] | 유지 | 곱트→덜노도 트를 가진 조커프가 다리 요청보다 기루 이력의 트를 우선하는 대조다. |
| returnsTheAnnouncedNonMightySuit(int)[3] | 유지 | 덜트→홉노는 높은 목표에서도 트 반환을 보호한다. 삽 공약 전환의 특례를 일반화하지 않는다. |
| keepsTheOrdinaryFallbackWhenTheRequestedSuitIsAbsent(int)[1] | 유지 | 곱노에 다리가 없으면 요청을 따를 수 없다. 엿삽 이력으로 돌아가는 대체 수다. |
| keepsTheOrdinaryFallbackWhenTheRequestedSuitIsAbsent(int)[2] | 유지 | 덜노에서도 다리 무문양이면 곱삽 신호를 활용한다. 없는 카드를 전제로 판단하지 않는다. |
| keepsTheOrdinaryFallbackWhenTheRequestedSuitIsAbsent(int)[3] | 유지 | 홉노의 덜삽 이력에서 다리가 없을 때 삽 반환을 금지하지 않는다. |
| cashesTheSpadeHonorsBeforeCallingJokerInDiamonds(int)[1] | 유지 | 곱노 주공이 끌A 뒤 삽KQ를 먼저 정리하고 다리2에 조커를 불러 마이티를 남긴다. 완전 배분에서 다리 반환까지 확인한다. |
| cashesTheSpadeHonorsBeforeCallingJokerInDiamonds(int)[2] | 유지 | 덜노에서 동일한 세 승구 후 다리컴을 요청하고 프렌드가 다리를 돌려주는지 본다. |
| cashesTheSpadeHonorsBeforeCallingJokerInDiamonds(int)[3] | 유지 | 홉노에서도 마이티를 조기에 쓰지 않고 다리 반환을 받아 사용하는 경로를 살린다. |
| keepsTheExistingEarlyCallWithoutTheSpadeConversion() | 유지 | 트로부터 곱노로 바뀌면 삽 정리가 우선이라는 공개 근거가 없어 조기 다리2 요청을 유지한다. |
| keepsTheEarlyCallWhenTheSecondSpadeHonorIsNotATop() | 유지 | 삽KJ 사이 Q가 밖에 있어 둘째 삽 승구가 불확실하다. 끌A 뒤 바로 다리2로 호출한다. |
