# mighty.ai.play.TrumpRetentionTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| lastSeatOverruffDependsOnRemainingDiscards(String, boolean)[1] | 유지 | 곱다리 막자리 주공은 삽257·끌356이 남아 다리J에 K로 덮기보다 외부 물패를 줄일 수 있다. |
| lastSeatOverruffDependsOnRemainingDiscards(String, boolean)[2] | 유지 | 곱다리에서 외부가 삽KQJ·끌AKQ면 버릴 물패가 없어 K로 덮는다. |
| oppositionNeedsBothAVoidAndPointsToLoad(String, boolean)[1] | 유지 | 야당 다리23이면 2를 버려도 무늬를 끊을 수 없어 삽T 지원을 위한 낮간 조건이 안 된다. |
| oppositionNeedsBothAVoidAndPointsToLoad(String, boolean)[2] | 유지 | 야당 다리2 단장이어도 삽2~9뿐이면 이후 지원할 점수가 없어 낮간을 허용하지 않는다. |
| oppositionNeedsBothAVoidAndPointsToLoad(String, boolean)[3] | 유지 | 야당 다리2 단장과 삽T가 함께 있으면 기루를 비워 지원할 수 있어 낮간을 후보로 허용한다. |
| declarerPreservesLosingTrumpsUnlessForced(String, String)[1] | 수정 | 선이 이어지는 이력으로 바꾸고 다리J보다 낮은 T3을 간에 쓰지 않고 삽2를 버리는지 확인한다. |
| declarerPreservesLosingTrumpsUnlessForced(String, String)[2] | 수정 | 같은 8구에 삽K만 외부여도 지는 기루 둘을 아끼는 필터가 실전과 평가 모두에 적용되는지 본다. |
| declarerPreservesLosingTrumpsUnlessForced(String, String)[3] | 수정 | 다리T가 앞서 소진된 9구로 복원했다. Q3만 남은 주공이 J를 이길 Q를 선택한다. |
| declarerPreservesLosingTrumpsUnlessForced(String, String)[4] | 수정 | 다리Q가 이미 나간 9구에는 T3만 남아 모두 지므로 합법 수 전체를 남긴다. |
