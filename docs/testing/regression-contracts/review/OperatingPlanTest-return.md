# mighty.ai.play.OperatingPlanTest

| 메서드 | 판정 | 근거 |
|---|---|---|
| declarerDoesNotSpendJokerOnAnAlreadyClearedTrumpSuit() | 유지 | 53장 재생으로 외부 기루 0장을 확인한다. 삽J와 조커가 함께 있어도 이미 끝난 문양의 조커컴은 불필요하다. |
| friendDoesNotReturnOnlyAlliedTrumps() | 수정 | 야당 전원이 삽을 못 낸 뒤 남은 기루 수를 주공 손과 묻기에 억지로 몰지 않도록 프렌드 잔여 기루를 다섯 장으로 늘렸다. 재반환은 여당 기루만 줄인다. |
| friendAvoidsRuffedSuitInFallback() | 수정 | 프렌드가 냈던 트에 야당 삽2 간이 나왔다. 다른 문양이 있고 아직 기루 위협이 있어 낮은 카드 선택에서도 트를 피한다. 비공개 묻기 입력 제거. |
| declarerRequestedSuitIsException() | 수정 | 주공이 초구 트A로 이겼어도 나중에 야당이 트에 간한 사실이 더 최근 근거다. 메서드명과 달리 트 재반환 금지를 검사한다. 묻기 입력 제거. |
| ruffedSuitBecomesAvailableAfterTrumpClearance() | 수정 | 야당 셋의 무기루 이후 외부 삽 열 장을 주공 여섯 장과 묻기 세 장에 넣을 수 없었다. 프렌드가 삽 네 장을 들게 해 해소했다. 트가 다시 가능하다는 것만 검사한다. |
| friendAvoidsRepeatedUnrequestedSuit() | 수정 | 주공 요청 없이 프렌드가 트AK를 이미 두 번 냈다. 간이 직접 보이지 않아도 세 번째 반복을 피하는 조건이다. 묻기 입력 제거. |
| feedsMiddleSidePointOnOpening() | 수정 | 엿트 다리 QT5에서 마이티에 T를 싣고 Q와 5를 남긴다. 쓸 수 있는 기루 두 장을 일부러 묻던 조건을 삽 물패로 바꿨다. |
| continuesSideProbeAfterMiddlePoint() | 수정 | 앞 사례의 10장과 묻기를 맞춰 다리T와 트A 사용 후 8장을 복원했다. 프렌드의 트8 반환에 야당이 모두 무기루라 다리5로 상위를 유도한다. |
| supportsMiddlePointInsteadOfReservingWholeSuit() | 수정 | 초구 승자를 프렌드로 지정해 마이티가 나오기 전에 이미 공개된 모순을 없앴다. 엿트에 트 저랭크 네 장뿐이던 손도 보강했다. 마이티에 T를 실어 다리 Q5를 남긴다. |
| followsAceWithKingBeforeJoker() | 유지 | 삽A 사용 후 K가 직접 이긴다. 조커를 즉시 소모할 필요가 없다. 솔 운영 중 선택만 검증한다. |
| promotedQueenContinuesBeforeJoker() | 유지 | K가 삽A에 빠졌다면 Q가 같은 역할을 한다. 보유 랭크가 바뀌어도 조커를 남긴다. |
| outstandingKingStillNeedsJoker() | 유지 | 같은 QJ6에서 K가 빠지지 않았다. 먼저 조커로 기루를 돌려 K 소모를 시도한다. 성공 보장은 아니다. |
