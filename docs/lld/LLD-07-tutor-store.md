# LLD-07 입력 연습과 저장소

- 대응 HLD 절: 7장(7.1 입력 연습, 7.2 기준값, 7.3 저장 데이터, 7.4 내 획 학습)
- 버전 **0.42** (2026-12-02)
- 0.42(FSS#157, SRS 0.98 FR-TAP-01c ⑦·FR-TUT-12, HLD 0.91 5A "입력 연습"·7.1, TBD-44 OD-1~10 오너 확정 2026-12-02 "전부 권장대로" OD-6): 연습 탭 자판 = **한글이 있는 쿼티**(`TapLayouts.qwerty(QwertyHangul.IN_PRACTICE)` = `QWERTY_HANGUL`, LLD-05A 3.6) — 한글 표시·8방향 판정이 실제와 같다. `PracticeInput`의 탭 자판 조합기 = 두벌식 정책(0.41까지 없음 — 자모를 버렸다). 탭 자판 항목의 판정은 이미 `editor.text`(확정 + 조합 중)로 하므로 자모가 나온 동작에서 ✗이고 ⌫(조합기의 자모 되돌리기)로 앞부분이 되면 ✗가 사라진다(2.4 그대로). 연습 항목은 더하지 않는다. 시험 PR-39, PR-37(자판 배치)
- 0.41(FSS#73, SRS 0.97 FR-SET-11·FR-SUG-01 ⑤, HLD 0.90 7.3): 설정 **"영문 단어 후보"** — 6.1 `Settings.wordSuggest`(기본 false)·키 `word_suggest`, 7절 새 묶음 "단어 후보"(입력 모드 바로 뒤, 스위치 한 줄 + 안내 한 줄)·묶음 순서. 입력 연습의 `BoardFrame`은 이 값을 읽지 않는다(후보 줄 없음, 2.3 그대로). 키보드 쪽 반영은 [LLD-12-suggest.md](LLD-12-suggest.md) 11·14절. 옮겨 오기 없음(새 키)
- 0.40(FSS#140, SRS 0.96 FR-SET-10, HLD 0.89 7.3): 설정 화면 맨 아래에 읽기 전용 "버전" 묶음(7절 표·묶음 순서), 새 7.1 `BuildInfo`(표시 문자열 순수 함수, `BuildConfig` 필드 `GIT_HASH`·`BUILD_DATE`, 빌드 스크립트의 값 출처). 설정 저장 형식은 그대로다.
- 0.39(FSS#96, SRS 0.88 FR-TUT-14~17·TBD-30, HLD 0.81 7.3·7.4, LLD-05 0.38 8.3·11절): **내 획 학습** — 새 8절: 대상 글자와 저장 판정 `MyStrokes`(8.1), 개인 획 저장소 `PersonalStrokeStore`·`PersonalStrokeBook`·`PersonalStrokeCodec`과 파일 형식(판 1, `noBackupFilesDir`, 임시 파일에 쓰고 바꿔 끼움, 읽을 수 없는 파일은 빈 목록으로 보고 그대로 둠, 8.2), 화면과 문구 `MyStrokesScreen`(8.3), 인식 반영(8.4). 주제 목록에 "내 획 학습" 줄(2.3). 연습 주제와 설정 저장 형식은 그대로다.
- 0.38(FSS#98, SRS 0.87 FR-TAP-17 ④, LLD-08 0.34): 연습 탭 자판의 Ctrl·Alt는 편집 줄의 다른 키처럼 보이되 동작이 없다(`tapSink`가 넘기지 않음 — 켜지지 않고 켜짐 표시도 없음), `PracticeEditor.sendChord`는 빈 구현(2.3). 시험 PR-35.
- 0.37(FSS#95, SRS 0.86 FR-CMN-10a·FR-SET-02 삭제·FR-SET-08·부록 A, HLD 0.79 7.1·7.3: 긋기 입력 모드 삭제): ① 입력 연습 — 주제 ④ 긋기(`swipe`)와 ②의 긋기 자판 항목 셋을 뺐다(주제 넷, 54항목, ② 약 25초). `PracticeBoard { TAP_QWERTY, GRAFFITI }`, `PracticeInput`은 `SwipeHost`가 아니다, `PracticeFlow.hint`(반대 방향 획 덧붙임)와 `onAction`의 `reversed`를 지웠다(2절). 규칙의 정본은 SRS 부록 A(A.1 화면, A.2 주제·항목, A.3 판정)다. ② 설정값 `showDirectionGuide`·`showNextChar`·`showCurrentChar`·`showStrokeTrail`·`swipeEnabled`와 그 키를 지웠다(6.1). ③ **옮겨 오기(6.1, LLD 결정 D-69):** 옛 버전이 남긴 `last_mode = "SWIPE"`는 모르는 이름이라 없음으로 읽고, 남은 다섯 키와 `practice_done`의 `swipe`는 **읽지 않고 지우지도 않는다**(시험 SS-15, MC-40~MC-42, PR-36). ④ 설정 화면: 입력 모드 묶음은 한글(두벌식) · 영문(쿼티) · 그래피티 순서의 셋, "안내 표시" 묶음(네 스위치) 삭제(7절). 아래 0.36까지의 이력에 나오는 긋기 연습 자판·SWIPE n.n 절은 이 판에서 없어졌거나 SRS 부록 A로 옮겨졌다.
- 0.36(FSS#86, SRS 0.84 FR-CMN-15·FR-SET-09, HLD 0.77 5A "띄운 자판"·7.3): 방향별 **띄우기**와 띄운 자판의 자리 비율 — `Settings.portraitFloat`·`landscapeFloat`(`FloatSetting(on, fx, fy)`), 키 여섯 개(`float_portrait`·`float_x_portrait`·`float_y_portrait`, 가로도 같음), `SettingsStore.setFloatPosition`(놓을 때 준 축만 씀, 6.1). 설정 화면 방향 상자의 "띄우기" 스위치(7절). 입력 연습 `BoardFrame`은 띄우기를 읽지 않는다(2.3, PR-34).
- 0.35(FSS#85, SRS 0.83 FR-CMN-14 ⑫ 자, HLD 0.76 5A "입력 연습"): 입력 연습의 `BoardFrame`은 틀 전체 배경을 두지 않고 자판 사각형만 칠한다(`KeyboardPlate.rect`·`PlatePainter`, LLD-08 7.3). 남는 자리에는 연습 화면 배경이 보이고 그 터치는 지금처럼 틀이 소비한다(2.3).
- 0.34(FSS#84, SRS 0.82 FR-CMN-14 ⑥⑪·FR-TUT-02·FR-SET-09, HLD 0.75 5A): 입력 연습의 `BoardFrame`이 자판 사각형·여유 칸을 실제 키보드와 같게 놓는다(2.3). 설정 화면의 키 크기 슬라이더 위 끝 = 가용 폭 / 11 올림, 미리보기 전체 폭 = 11 × 키 크기(7절). 저장 형식·키 이름은 그대로다(6.1).
- 0.33(FSS#75, SWIPE 0.57 10.1): ② 기호 입력의 긋기 항목 `(`의 쓰는 법을 `9 키에서 위로`로, 설명 줄을 "숫자 키와 / 키"로 맞췄다(긋기 `.` 키의 ←·↑가 바뀜). 항목 목록은 그대로.
- 0.32(FSS#72, SRS 0.79 FR-TUT-02·11, SWIPE 0.56 10.1): 그래피티 주제 `graffiti`를 `graffiti_ko`(21항목)·`graffiti_en`(27항목)으로 나눴다(2.2, 주제 다섯·63항목). `consonant`·`double`·`letter` 도움 함수, `guideSection()`을 `BoardFactory`에서 `PracticeItem` 확장으로 옮김, `BoardFactory`가 `panel.reveal = guideCells`로 목표 칸을 처음부터 보임(2.3, LLD-05 0.33). `steps`의 `""` = 시프트 획 뒤. 판정 `PracticeItemJudge`와 `PracticeFlow`는 바뀌지 않았다: 자음만 쓰는 항목은 지금 `commit`으로 스페이스 뒤 ✓다. 시험 PR-01·PR-07 고침, PR-24~PR-29 새로.
- 0.31(FSS#57, SRS 0.76 FR-DSP-09·FR-SET-02, SWIPE 0.55 9.3): 설정 `showStrokeTrail`(키 `show_stroke_trail`, 기본 true, 6.1)과 설정 화면 "안내 표시" 묶음의 "획 자국" 줄(7절, 현재 글자 크게 보기 바로 다음).
- 0.30(FSS#54 버그·PM 결정 A, SWIPE 0.54 10.2): **✓ 뒤 다음 항목으로 넘어갈 때 목표 줄이 바뀌지 않던 버그** — `PracticeFlow`의 값이 일반 변수여서, 인자(`flow`·`redraw`)가 같은 화면 함수(`Item` 등)를 Compose가 건너뛰어(strong skipping) 다시 그리지 않았다(판정·자판은 다음 항목, 화면 글자는 앞 항목). `PracticeFlow`의 값을 스냅숏 상태(`mutableStateOf`)로 바꾸고 `tick`·`redraw`를 없앴다(2.3). ✓ 뒤 `holding`: 맞힌 항목을 `RIGHT_HOLD_MS`(1000ms) 보인 뒤 화면이 `advance()`를 부르고, 그동안 `BoardFrame`은 그때 시작한 터치를 통째로 받지 않으며 `onPress`·`onAction`은 아무 일도 하지 않는다. 시험 PR-04·PR-06·PR-08 고침, PR-22·PR-23 새로.
- 0.29(FSS#44 오너 결정, SRS 0.74 FR-SET-09, HLD 0.67): 설정 화면 "자판" 묶음의 키 크기·정렬을 **방향마다 상자 하나**로 — "세로 화면" 상자·"가로 화면" 상자(`OutlinedCard`), 상자 안에 "키 크기"·"정렬". 지금 화면 방향(`LocalConfiguration.orientation`, 가로가 아니면 세로) 상자의 제목 줄 오른쪽 끝에 "지금 화면". 두 상자 늘 보임(7절).
- 0.28(FSS#43 오너 결정·PM 결정, SWIPE 0.53 10.2, SRS 0.73 FR-TUT-12): **긋기·그래피티 항목은 확정된 글자로 판정.** `PracticeItemJudge.step`(동작마다 `steps`와 비교)을 `commit(item, committed, error)`로 바꿨다 — 조합 중 글자는 보지 않고, 확정된 글자열(스페이스 뺌)이 목표의 앞부분이 아니면 ✗, 목표면 ✓(2.4). `PracticeFlow.onAction`에 `composing`(조합 중인 끝부분), 동작 번호 `actions` 삭제(2.3). 끝 동작 = **스페이스**: 긋기 연습 자판의 스페이스 키(`PracticeInput.onFunctionKey`)와 그래피티 패드의 스페이스 키(`tapSink`)가 실제처럼 `InputDispatcher`의 스페이스를 부른다(D-66 바뀜). `BoardFrame`은 조합 부분이 바뀐 것도 동작으로 센다(그래피티 끝 획). 입력 표시는 끝 스페이스를 건너뛴다. 한글 항목 쓰는 법 끝에 `→ 스페이스`, ③·④ 설명에 스페이스 한 줄(2.2). `steps`는 시험이 지키는 실제 표시로 남고 판정에는 쓰지 않는다(D-65 바뀜).
- 0.27(FSS#25, SRS 0.71 FR-CMN-14·FR-SET-09, HLD 0.64 5A): 설정 `portraitWidth`·`landscapeWidth`(`WidthSetting(keyDp, align)` — 키 한 칸 폭, 없음 = 기본값, `KeyboardWidth.FULL` = 꽉 채움; 키 `key_portrait_dp`·`align_portrait`·`key_landscape_dp`·`align_landscape`, 6.1), 설정 화면 "자판" 묶음의 세로·가로 키 크기 슬라이더·전체 폭 미리보기·정렬(7절), 연습 자판 `BoardFrame`의 폭·정렬·여백(2.3). 계산 `KeyboardWidth`는 LLD-08 7.2.
- 0.26(FSS#36·FSS#37, SWIPE 0.52 9.5): 연습 호스트 `PracticeInput`의 `centerText` = `dispatcher.centerText()`라 가운데 글자(지금 조합 중인 한 글자, 점 자리)와 내려간 C 자리·판정이 실제 자판과 같다(2.3).
- 0.25(FSS#31, SRS 0.69 FR-SET-08·FR-CMN-03f ⑦, HLD 0.62 7.1·7.3, SWIPE 0.49 10.0): **쓸 입력 모드.** `Settings`에 `graffitiEnabled`·`swipeEnabled`(기본 켬)와 `enabledModes`, 키 `graffiti_enabled`·`swipe_enabled`(6.1). 설정 화면 첫 묶음 "입력 모드"(체크 상자 넷, 영문·한글은 체크된 채 바꿀 수 없음, 7절). `PracticeTopic.mode`·`offInKeyboard`: 그래피티·긋기 주제는 그 모드가 꺼져도 보이고 할 수 있으며 목록에 "키보드에서 꺼져 있음"(2.1, 2.3). 기호 주제의 긋기 자판 항목은 그대로.
- 0.24(FSS#17 오너 결정 "권장안대로"·오너 결정 A·PM 결정 B, SRS 0.68·HLD 0.61·SWIPE 0.48): **튜터를 입력 연습으로 다시 짰다.** 측정하는 튜터(1·3·5과, `TutorSession`·`TutorStep`·`TutorSteps`, `TutorFlow`, `TutorItemJudge`·`HowTo`, `PracticeEcho`·`PracticeKeyboard`·`PracticeLayouts`, `TypingStats`, `TutorMeasure`, `ThresholdEstimator`)와 기준값 저장(`ThresholdStore`·`ThresholdCodec`, 기준값 JSON 형식, 내보내기·가져오기·초기화 메뉴, `calibration` 쓰기)을 지웠다. 새 구성은 2절: 주제 넷·19항목(`PracticeTopics`), 실제 자판 뷰를 그대로 쓰는 연습 자판(`PracticeInput`이 실제 `InputDispatcher`를 메모리 편집기에 연결), 결과 판정 `PracticeItemJudge`(탭 자판 항목은 ⌫ 반영 글자열), 화면 `PracticeActivity`·`PracticeFlow`, 첫 실행 `PracticeLaunchPolicy`(주제 목록만). 기준값은 코드 상수(3절), 위치 허용 오차는 실행 때 긋기 키 폭 × 0.4. 옛 저장 파일 `thresholds.json`은 읽지 않고 지우지도 않는다(4절). 0.23까지의 기록은 아래 이력과 git에 남는다.
- 0.23(이슈 #251 오너 결정: 공개판·개인판을 하나로(빌드 하나, 긋기 엔진은 모든 빌드)): 공개판 튜터를 지웠다 — 1-1 쿼티(`MinCrossOnQwertyStep`), `QwertyPracticeEcho`, `PracticeLayout.QWERTY_LETTER_KEY`, `PracticeLayouts.QWERTY`, `TutorSession`의 `personal` 구분과 1-1 한쪽 분포 규칙(`ONE_SIDED_DISTANCE`), `TutorMeasure.jitter`·`jitterSample`. `PersonalTutorSteps` → `TutorSteps`. 이 문서의 "public …" 설명은 0.22 이전 기록이고, "personal"은 모든 빌드로 읽는다. `ThresholdEstimator.oneSidedDistance`는 남겼다(쓰는 곳 없음, 튜터 정리 이슈 #224에서).
- 0.22(이슈 #217 오너 결정): **`minCrossDp` = 8dp 고정.** 탭 겹침 안내(`Message.OVERLAP_TAP`, `tutor_overlap_tap`) 삭제(2.3). 튜터는 이 값을 바꾸지 않는다 — public 1-1·personal 1-2의 `MIN_CROSS` 규칙은 표본 수(`NotEnough`)만 보고 값은 그대로, 탭 ↔ 점 겹침은 1-2를 다시 하게 하지 않는다(기록 `calibration.tapDot`에는 남음, 2.2). 저장 파일의 `minCrossDp`는 읽지 않고(없어도·범위 밖이어도 됨) 8을 쓰며, 쓰기는 8을 그대로 적는다(옛 판 호환, 4절).
- 0.21(이슈 #179·#180 후속, SRS 0.44·HLD 0.40·SWIPE 0.35): 연습 자판 **가운데 자음**(`PracticeEcho.center`/`TutorFlow.center`/`PracticeKeyboard(center)`, 0.20의 `composing` 대신, 2.3). 연습 자판의 판정도 C 기준(`SwipePracticeEcho`가 매퍼에 C, 3-1 판정 `judge(…, consonantBox)`, 2.5). **쓰는 법 문구에서 "길게·짧게"를 없애고** SWIPE 10.1의 자음 기준 위치 말로(2.5, D-59 개정). 1과·2과 설명·1-2 지시문·탭 겹침 안내 문구. `ActionRecord.stroke()`는 길이를 넘기지 않는다. `show_current_char`·`ErrorLog.enabled`는 FR-CMN-08 ①/② 분리대로(6.1·6.2).
- 0.20(이슈 #180, SWIPE 0.33 9.5, FR-DSP-10): 연습 자판 **가운데 음절** — `PracticeEcho.composing`(조합 글자 + 임시 ㆍ·‥), `TutorFlow.composing`, `PracticeKeyboard(centerText, redraw)`(2.3, LLD-04 9.5). 표준 ㅢ 모양(시험)은 ㅡ가 ㅣ 아래 1/3(이슈 #179).
- 0.19(이슈 #173 오너 결정, SRS 0.41 FR-TUT-02·03·12·13, HLD 0.37 7.1·7.2, SWIPE 0.32 10장·10.1): 글자 항목은 **자음 탭 + 모음 필순 획**(가 = ㄱ 탭, ㅣ, 가로 점). **1-2**는 가 거 고 구 / 그 기(짝) / 아 오 이(ㅇ, 연습만): 자음 키 누름 + 획마다 축·방향만 판정(길이 안 봄, 변위 0 = ✗, D-60). 1-2가 **탭(1-1 + 1-2 자음 탭) ↔ 점 = `minCrossDp`**, **점 ↔ 긴 획 = `longDp`** 두 경계를 정하고(personal 1-1은 표본만), 겹치면 1-2를 다시(최대 두 번, 그 뒤 공식 값 저장), **`calibration` 기록**(두 경계의 P90·P10·간격·표본 수·더 한 바퀴, 둘째 획 위치 오차 P90·P95, FR-TUT-13). **3-1**은 ㅑㅕㅛㅠ ㅐㅔㅒㅖ ㅘㅙㅚ ㅝㅞㅟ ㅢ 한 바퀴, 결과로 판정(조립기가 받은 획과 남은 모음). **3-2 삭제.** 쓰는 법 안내 = 필순 동작 말 + 위치 말(D-59), 반대 방향 획 뒤 덧붙임 "획은 아래로, 오른쪽으로만 그어요". 오류 진동 = 무시된 획·요소, 조립을 닫으며 버린 획. 겹침 안내 두 가지(탭 ↔ 점, 점 ↔ 긴 획). 연습 자판의 획 자국(`openStrokes`)과 안내 미리보기(`preview`). 기준값 형식 5(`posTolDp`, `calibration`, 형식 1~4의 `longDp`는 기본값).
- 0.18(이슈 #168 오너 결정, SRS 0.38 FR-TUT-02·12, HLD 0.34 7.1·7.2, SWIPE 0.29 10장·10.1): **2과(2-1) 삭제**, 글자 항목은 모두 **그 자음 키에서 긋기 한 번**(가 = ㄱ 키 →, 탭 없음. 3-4만 탭 + 천지인 획 둘). **연습 자음 돌림**: 돌리는 항목은 ㄱ ㄲ ㄴ ㄷ ㄸ ㄹ ㅁ ㅂ ㅃ ㅅ ㅆ ㅇ ㅈ ㅉ ㅊ ㅋ ㅌ ㅍ ㅎ(19개)를 차례로 쓰고, 짝(가 / 그)은 같은 자음, ✗ 뒤에는 같은 자음, 아·오·이는 ㅇ 그대로(순번 안 셈), 1-1은 기본 14자음 그대로(PM 결정 #168), 3-4는 첫 자음 ㄱ 그대로, 단계가 바뀌거나 같은 단계를 다시 하면 ㄱ부터(2.2, D-56). 판정은 `Swipe(key, edges)`·`Pass(key, edges)`(목표 자음 키에서 시작), `Judgement.Wrong`은 값 없음(기준 키 밖·덧붙임 안내 없음), 튜터의 오류 진동은 무시된 천지인 요소만(`PracticeEcho.lastIgnored`, 2.3·2.5). 화면 과 번호 1 기본 / 2 복모음 / 3 문장, 단계 줄도 화면 번호(`TutorFlow.screenId`, 2.2). 1과 설명(긋기 = 자음 + 모음, 받침은 탭, 쌍자음은 위 줄 전용 키, 모음 시작은 ㅇ 키). 기준값 형식 4(`doubleTapWindowMs` 없음, 형식 1~3 읽기, 4·5절). `ThresholdField.DOUBLE_TAP_WINDOW`, `TutorMeasure.interval`·`intervalSample`, `ThresholdEstimator.GAP_OUTLIER_MS`, `HowTo.doubleTap`·`offAnchorHint`, `TutorItemJudge.anchorAfter`, `ItemSpec.tapKey`, `TutorFlow.hint`·`anchorKeyId`, `PracticeEcho.anchorKeyId`를 지웠다.
- 0.17(이슈 #165, PM 결정, SRS 0.37 FR-TUT-09·10, HLD 0.33 7.1, SWIPE 0.28 10장): **5과 연습 자판에 ⌫**(`PracticeKey.backspace`·`RawStroke.backspace`, `SwipePracticeEcho`가 실제 `InputDispatcher.backspace`와 같은 순서로 처리, 2.2·2.3). 타수·정확도는 [다음] 때의 최종 입력 줄(지운 것 제외), 걸린 시간 끝 = 마지막 동작(⌫ 포함) 뗌(2.4, 바뀐 코드 없음: 문장 획에 ⌫ 획도 들어감). 1~3과·public은 ⌫ 없음. "틀린 입력 뒤 다음 글자 안 들어감"은 지금 코드로 재현되지 않음(이슈 #163 수정 뒤, 6.17).
- 0.16(이슈 #160, SRS 0.36 FR-TUT-02, HLD 0.32 7.1·7.2, SWIPE 0.27 10장·10.1): 3과에 **3-4 천지인 키** 한 항목(가 = ㄱ 탭 → 천지인 ↑ → 천지인 탭, 결과로 판정, 측정 없음, 한 번 맞히면 끝, 2.2·2.5). 판정에 `ExpectedAction.Element`, 동작 기록에 `element`. 긋기 연습 자판의 연습 키에 천지인 키가 들어가고(5과 포함) 입력 표시도 천지인 키를 해석한다(ㆍ·‥ 임시 글자 포함, 2.3). 3과 설명에 천지인 키 소개.
- 0.15(이슈 #154, SRS 0.34~0.35 FR-TUT-12·TBD-17, HLD 0.30~0.31 7.1, SWIPE 0.25~0.26 10.1절): **항목 판정**(2.5 `TutorItemJudge`·`HowTo`). 1~3과 항목과 public 1-1은 동작을 뗄 때마다 목표의 같은 차례 동작과 비교해 다르면 바로 ✗(빨강) + 쓰는 법 안내 + 같은 항목 다시, 모두 맞으면 ✓(초록) + 다음 항목. ✗ 시도의 표본은 버리고 진행 수는 ✓만 센다. 측정 단계는 키·탭/긋기·기준 키·처음 통과한 변으로만 판정하고 ✓이면 입력 표시를 목표 글자로(TBD-17 = A). ✓·✗와 입력 표시는 다음 동작을 누를 때 비운다(항목마다 새 `PracticeEcho`). ✗인 기준 키 밖 긋기는 오류 진동(D-48 바뀜). 이상값 처리(3절, D-51). 이슈 #156: 3-3 삭제, 3과 설명에서 나눠 쓰기 문장을 뺌.
- 0.14(이슈 #150, SRS 0.33·HLD 0.29·SWIPE 0.24): 4과(4-1)·3-3 측정·5-1 다시 계산·`SwipeSentenceJudge`를 지웠다. 2-1은 빠른 ㄲ ↔ 보통 ㄱㄱ 두 분포 경계, 연습 항목은 모두 "자음 탭 + 그 키에서 모음 긋기", 1-2에 아·오·이(연습만, 한 바퀴의 마지막, PM 결정), 안내는 기준 키에서만(`anchorKeyId`). 기준값 JSON 형식 3(형식 1·2는 빠진 칸과 `doubleTapWindowMs`를 버리고 읽음, PM 결정).
- `Thresholds`·`ThresholdDefaults`는 [LLD-03-modules.md#34-기준값-kbdstrokethreshold](LLD-03-modules.md#34-기준값-kbdstrokethreshold)에 있다.
- 요구: FR-TUT-01·02·05·06·09·11·12, FR-SET-03~06·08·09, NFR-05, FR-CMN-10a·12·14.

## 1. 범위

| 절 | 구성 요소 |
|---|---|
| 2 | 입력 연습: `PracticeTopics`(2.2), `PracticeInput`·`PracticeEditor`·`PracticeActivity`·`PracticeFlow`(2.3), `PracticeItemJudge`(2.4), `PracticeLaunchPolicy`(2.5) |
| 3 | 고정 기준값 |
| 4 | (삭제) 기준값 저장 — 옛 파일 처리만 |
| 5 | (삭제) 기준값 JSON 형식 |
| 6 | `SettingsStore`, `ErrorLog` |
| 7 | `SettingsActivity` |
| 8 | 내 획 학습(0.39): `MyStrokes`(8.1), `PersonalStrokeStore`·`PersonalStrokeBook`·`PersonalStrokeCodec`(8.2), `MyStrokesScreen`(8.3), 인식 반영(8.4) |

## 2. 입력 연습 (HLD 7.1, SRS 부록 A, FSS#17)

`app` 패키지 `kbd.app.practice`. 화면(`PracticeActivity`)과 연습 자판의 뷰를 빼면 모두 안드로이드 없는 Kotlin이고 JVM으로 시험한다. **아무것도 재지 않는다.** 판정은 실제 엔진이 남긴 결과로만 한다.

### 2.1 타입

```kotlin
enum class PracticeBoard { TAP_QWERTY, GRAFFITI }      // 항목의 연습 자판(0.37: SWIPE 삭제)
data class PracticeItem(
    val target: String, val board: PracticeBoard, val howTo: String,
    val steps: List<String>? = null,       // 탭 자판이 아닌 항목: 동작마다 편집기에 남는 글자열(마지막 = target, 끝 스페이스 전). 0.28부터 판정에 안 씀
    val note: String? = null,              // 목표 줄에 붙이는 짧은 말("숫자 영역", "시프트 + ㄷ")
    val guideCells: List<String> = emptyList(),   // 그래피티 ✗ 때 강조할 안내표 칸 이름
    val lang: GraffitiLang? = null,        // 그래피티 항목의 패드 언어
)
data class PracticeTopic(val id: String, val title: String, val summary: String, val time: String,
                         val intro: List<String>, val items: List<PracticeItem>,
                         val mode: InputMode? = null) {   // 0.25: 끌 수 있는 키보드 모드의 주제(graffiti_ko·graffiti_en = GRAFFITI)
    fun offInKeyboard(enabled: Set<InputMode>): Boolean    // mode != null && mode ∉ enabled
}
enum class Verdict { PENDING, RIGHT, WRONG }
```

- 화면 문구 가운데 주제 이름·한 줄 설명·어림 시간·설명·쓰는 법은 `PracticeTopics`의 Kotlin 상수다(시험이 그대로 읽음). 단추·제목은 `strings_settings.xml`의 `practice_*`.
- **`steps`(LLD 결정 D-65, 0.28 바뀜):** 탭 자판이 아닌 항목의 필순대로 넣었을 때 **각 동작 뒤 편집기의 글자열**이다. 글자열은 조합 중 글자와 임시 ㆍ·‥까지 포함한 실제 표시다(예: 고 = `ㄱ` → `ㄱㆍ` → `고`, 쌍자음 ㄸ = 시프트 획 뒤 `` → `ㄸ`). 이 값은 실제 엔진으로 확인한 값이고, 시험 PR-10·PR-16·PR-20·PR-24가 항목의 필순대로 실제 엔진에 넣어 같음을 지킨다. 0.27까지는 판정이 이 값과 동작마다 비교했으나, 0.28부터 판정은 확정된 글자로만 한다(2.4, FSS#43: 조합 중인 기·ㄱㆍ는 아직 결과가 아니다).

### 2.2 주제와 항목 (SRS 부록 A.2, 설계 권장 글자 그대로)

| 주제(id) | 연습 자판 | 항목: 목표(쓰는 법 / `steps`) |
|---|---|---|
| ① 영문 대문자(`upper`) | 탭 자판 | `A`(a 키에서 위로), `Hi`(h 키에서 위로 → i 탭), `OK`(o 키에서 위로 → k 키에서 위로) |
| ② 기호 입력(`symbol`) | 탭 자판 | `!`(1 키에서 위로), `?`(/ 키에서 위로), `[`(i 키에서 왼쪽으로) |
| ③-1 그래피티 한글(`graffiti_ko`) | 패드 + 안내표 | 자음 14 `ㄱ ㄴ ㄷ ㄹ ㅁ ㅂ ㅅ ㅇ ㅈ ㅊ ㅋ ㅌ ㅍ ㅎ`(`consonant`: 안내표의 <글자> 칸처럼 → 스페이스 / `<글자>`, 칸 <글자>), 쌍자음 5 `ㄲ ㄸ ㅃ ㅆ ㅉ`(`double`: 시프트(아래에서 위로) → <자음> → 스페이스 / ``,`<쌍자음>`, 칸 <자음>·ㄲ, note `시프트 + <자음>`), `가`(ㄱ → ㅣ → 탭 → 스페이스 / `ㄱ`,`기`,`가`, 칸 ㄱ·ㅏ), `고`(ㄱ → 탭 → ㅡ → 스페이스 / `ㄱ`,`ㄱㆍ`,`고`, 칸 ㄱ·ㅗ) |
| ③-2 그래피티 영문(`graffiti_en`) | 패드 + 안내표 | 소문자 26 `a`~`z`(`letter`: 안내표의 <대문자> 칸처럼 / `<글자>`, 칸 <대문자>), `1`(숫자 영역, 칸 1) |

- `PracticeTopics.ALL` = ①, ②, ③-1, ③-2(주제 넷, 54항목 = 3 + 3 + 21 + 27, SRS 부록 A.2). 어림 시간 문구는 ① "약 30초", ② "약 25초", ③-1 "약 2분 20초", ③-2 "약 2분". ②의 설명에서 긋기 자판 줄("앞의 셋은 영문 쿼티 자판, 뒤의 셋은 긋기 자판에서 해요.")을 뺐다(0.37).
- 그래피티 한글 쓰는 법은 자모 차례 + 스페이스(`가 = ㄱ → ㅣ → 탭 → 스페이스`), 영문·숫자는 `<목표> = 안내표의 <글자> 칸처럼`이다(SRS 부록 A.3 문구 규칙). 자음은 `ㄱ = 안내표의 ㄱ 칸처럼 → 스페이스`, 쌍자음은 `ㄸ = 시프트(아래에서 위로) → ㄷ → 스페이스`다(0.32). `SHIFT_CELL` = `ㄲ`: 안내표에서 시프트를 안내하는 유일한 칸이다(LLD-05 10.1, 시프트 칸 자체는 제어 획 구획이라 항목 구획에 보이지 않는다). 영문·숫자는 넣는 즉시 확정되므로 붙이지 않는다(0.28, FSS#43).
- 설명 추가(0.28): ③-1 "글자를 다 쓰면 아래 줄의 스페이스를 눌러요. 그때 맞았는지 봐요."
- 설명(주제마다 3~6줄)은 SRS 부록 A.2 "설명(핵심)" 칸을 말로 풀어 쓴 것이고 한 화면을 넘지 않는다.
- **자음·쌍자음 판정(0.32):** 새 판정은 없다. 시프트 획은 글자도 조합도 바꾸지 않아 `BoardFrame`이 동작으로 세지 않는다. 자음은 조합 중이라 `commit`이 PENDING이고, 패드의 스페이스(`finishAll` + `" "`)로 확정되어 RIGHT다. 틀린 자음도 스페이스에서 WRONG이다. 소문자 항목에 시프트를 먼저 그으면 대문자가 확정되어 WRONG이다(PR-26).
- **옛 저장값(0.32, 0.37):** 설정 `practiceDone`에 남은 옛 `graffiti`·`swipe`는 읽어도 어느 주제와도 맞지 않아 아무 일도 하지 않는다(주제 목록의 ✓는 `topic.id in practiceDone`으로만 본다). 지우지 않는다(SRS FR-CMN-10a ③, 부록 A.1, D-69). 시험 PR-36.
- 시험: PR-01, PR-24, PR-25, PR-26.

### 2.3 화면과 연습 자판 (`PracticeActivity`, `PracticeFlow`, `PracticeInput`)

**흐름 `PracticeFlow`(안드로이드 없음):** `Screen { LIST, INTRO, ITEM, DONE }`. `open(topic)` → INTRO, `start()`([시작]) → ITEM 첫 항목, `stop()`([그만]·[주제 목록으로]) → LIST. 마지막 항목이 ✓이면 DONE으로 가고 `markDone(id)`(→ `SettingsStore.markPracticeDone`)를 부른다. 중간에 그만두면 표시하지 않는다. 표의 값은 Compose 스냅숏 상태(`mutableStateOf`)라 화면은 읽은 값이 바뀌면 스스로 다시 그린다(0.30, FSS#54: 일반 변수일 때 건너뛴 화면 함수가 앞 항목의 목표를 남겼다).

| 값 | 뜻 | 바뀌는 때 |
|---|---|---|
| `verdict` | ✓·✗ | 판정 때 정함. 다음 터치를 누를 때(`onPress`) 지움. ✓는 `advance()` 때 지움(0.30). 탭 자판 항목의 ✗는 글자열이 틀린 동안 남고, ⌫로 앞부분이 되면 지움 |
| `echo` | 입력 표시(FR-TUT-09) | 동작마다 `PracticeEditor.display`. `onPress`에서 지움(탭 자판 항목의 ✗ 동안은 남김) |
| `howTo` | 쓰는 법 한 줄 | ✗ 때 항목의 `howTo`, 그 항목을 맞히면 지움 |
| `highlight` | 안내표 강조 칸 | 그래피티 ✗ 때 `guideCells`, ✓ 때 지움 |
| `holding` | 맞힌 항목을 보이는 중(0.30) | ✓ 때 켬, `advance()`·`stop()`·`open()` 때 끔. 켜진 동안 `onPress`·`onAction`은 아무 일도 하지 않는다 |
| `tryNo` | 시도 번호 | 항목 시작, 탭 자판이 아닌 항목의 ✗ 뒤. 바뀌면 화면이 연습 자판을 새로 만든다(= 판정·조합 상태를 비움, SRS 부록 A.3) |

**`onAction(text, display, error, composing = "")`**(0.37: `reversed` 삭제)**:** `composing`은 `text` 끝의 조합 중인 부분(0.28). 탭 자판 항목은 `PracticeItemJudge.text`, 그 밖은 `PracticeItemJudge.commit(item, text에서 composing을 뺀 확정 글자열, error)`. ✓ → `holding`(같은 자판, 맞힌 항목과 ✓를 그대로 보임), 화면이 `RIGHT_HOLD_MS` = 1000ms 뒤 `advance()` → 다음 항목(새 시도, ✓·입력 표시 지움) 또는 DONE(0.30, SRS 부록 A.3, FSS#54). ✗ → 위 표대로(탭 자판 항목은 비우지 않음).

**연습 편집기 `PracticeEditor : EditorPort`:** 입력창 대신 메모리 글자열. `commitText`는 조합 글자를 바꿔 넣고(InputConnection과 같음), `deleteBefore`는 끝 한 글자를 지운다. `text` = 확정 + 조합(`composing`), `display` = 조합 글자가 있으면 그것(`ㄱㆍ`처럼 그대로), 없으면 확정 글자의 끝 공백을 뺀 마지막 한 글자(0.28: 스페이스 뒤에도 그 글자). `sendKey`·`sendChord`(0.38, 조합 키 입력, LLD-08 4절)는 아무것도 하지 않는다 — 키 입력을 받을 입력창이 없다(FR-TAP-17 ④).

**한 시도 `PracticeInput(board, feedback, errorLog, settings)`:** 실제 `InputDispatcher`·`ComposingController`·`ModeController(모드 하나)`와 모드의 조합기(그래피티 `ComposePolicy.GRAFFITI`, 쿼티 없음)를 `PracticeEditor`에 잇는다. 기준값은 `ThresholdDefaults.VALUES`(3절). 오류 진동(`FeedbackPort.error`)을 지나며 `errored`를 켠다 — SRS 부록 A.3의 ✗ 조건(무시된 천지인 요소, 인식 실패)이 모두 이 진동이다.
- `tapSink`(탭 자판·그래피티 패드에 줌): 글자·숫자·기호는 그대로, 기능 키는 **탭 자판의 ⌫와 그래피티 패드의 스페이스**만 넘긴다(스페이스 = 글자 확정, 0.28, FSS#43). ↵·화살표·Esc·Ctrl·Alt(0.38, FSS#98 — 디스패처에 가지 않으므로 켜지지 않고 `tapSink.chord`가 늘 빈 집합이라 켜짐 표시도 없다, FR-TAP-17 ④)·Del·Tab·모드 키·설정 획, 탭 자판의 스페이스, 패드의 ⌫는 보이되 연습에서는 아무 일도 하지 않는다(SRS 부록 A.3 "편집 줄의 다른 키는 판정에 들어가지 않는다", LLD 결정 D-66).
- `graffiti(templates, lang, flash, redraw)`: 실제 `GraffitiInputHandler`(인식기·`GraffitiState`·천지인 조립기)를 만들고 패드 언어를 항목의 `lang`으로 둔다(한영 전환 획은 연습하지 않음, SRS 부록 A.2 ③).

**연습 자판(`BoardFactory.build`, 시도마다 새로):** 실제 뷰를 `BoardFrame` 안에 둔다.
- 탭 자판: `TapKeyboardView` + `TapLayouts.qwerty(QwertyHangul.IN_PRACTICE)`(0.42: 한글이 있는 쿼티 `QWERTY_HANGUL`, FSS#157 OD-6. 편집 줄 포함, 오너 결정 A), 높이 = 줄 수 × 설정 줄 높이. 조합기는 `PracticeInput`이 `IN_PRACTICE`이면 `HangulComposer(ComposePolicy.DUBEOLSIK)`로 둔다 — ↖·↗ 자모는 조합되고 조합 중인 글자도 `editor.text`에 들어 그 동작에서 ✗(SRS FR-TAP-01c ⑦, PR-39).
- 그래피티: 위에 `GraffitiGuidePanel`(높이 200dp, ✕ 없음 `showClose = false`, 그 항목의 구획만(`PracticeItem.guideSection()`) — 한글 / 영문 / 숫자, `reveal` = 항목의 `guideCells`(0.32: 목표 칸이 처음부터 보임, 강조 없음), `highlight` = `PracticeFlow.highlight`), 아래에 `GraffitiPadView`(실제 비율 설정). 안내표는 늘 펼친 상태이고 패드를 덮지 않는다. **구획은 화면 크기와 상관없이 늘 그 항목의 것만** 보인다(LLD 결정 D-67: 안내표는 길어서 어차피 스크롤한다).
- **`BoardFrame`:** 뷰의 터치를 가로채지 않고 지켜본다. 다른 손가락이 없을 때 누르면 `errored`를 끄고 그때의 글자열을 기억한 뒤 `PracticeFlow.onPress()`. 뗄 때는 뷰가 처리한 **뒤에** 판정을 `post`한다(엔진이 스스로 `post`한 일도 끝난 뒤). 탭 자판이 아니면 글자열이나 그 조합 부분이 바뀌었거나(그래피티 끝 획처럼 확정만 하는 동작, 0.28) 오류 진동이 있었을 때만 동작으로 센다(아무 일도 하지 않는 키·안내표 스크롤은 동작이 아님). `PracticeFlow.holding`일 때 시작한 터치(첫 손가락이 내려온 때 기준)는 뗄 때까지 통째로 소비해 자판에 주지 않는다(0.30).
- **폭·정렬(0.27, FSS#25, SRS FR-CMN-14 ⑥):** `BoardFrame`은 화면 폭(가용 폭)을 받아 그 화면 방향의 설정(`portraitWidth`·`landscapeWidth`)으로 `KeyboardWidth.place`(LLD-08 7.2, 짧은 변 = `displayMetrics`의 작은 쪽)를 구해 자식(연습 자판, 그래피티면 안내표 + 패드 묶음)을 **자판 폭 `span.keysWidth`**로 재고 **`span.keysLeft`**에 둔다(0.34, FSS#84: `span`은 자판 사각형이고 그 안 양쪽이 여유 칸). 재기 전에 자식에 `applySideMargin(span.margin)`을 불러 연습 자판(묶음 안의 패드 포함)이 여유 칸 폭을 받는다 — 테두리의 왼쪽·오른쪽이 실제 키보드와 같아 끝 키의 바깥쪽 획도 같은 기준이다(LLD-08 7.2). 여유 칸과 남는 자리는 틀의 자리이고 터치를 소비한다. **칠하기(0.35, FSS#85):** 틀은 배경을 두지 않고(`setWillNotDraw(false)` + `onDraw`) `onLayout`에서 정한 `plate` = `KeyboardPlate.rect(틀 폭, 틀 높이, 0, 0, span)`(틀에는 시스템 막대 여백이 없어 자판 사각형 × 틀 높이, LLD-08 7.3)만 `PlatePainter`로 키보드 배경색으로 칠한다 — 여유 칸은 키보드 배경색, 남는 자리는 연습 화면의 배경이다. 남는 자리의 터치는 그대로 틀이 소비한다(자판에 넘기지 않음, 연습 동작 아님. 연습 화면은 그 자리에 누를 것을 두지 않는다). 자판 밖(여유 칸 포함)에서 내려온 포인터는 `OffKeyboardPointers`(판정 = 자판 `keysLeft` ≤ x < `keysLeft + keysWidth`)로 걸러 자판에 가지 않고 `onPress`·`onAction`도 부르지 않는다(연습 동작이 아님). 설정은 화면을 열 때 한 번 읽은 값이다(2.3 처음). **띄우기(0.36, FSS#86, SRS FR-CMN-15 ⑭):** 틀은 `portraitFloat`·`landscapeFloat`를 읽지 않고 손잡이 띠를 두지 않는다 — 띄우기가 켜져 있어도 틀·칠하기·터치가 위와 같다(PR-34)

**화면(Compose):** 위에 제목, 주제 목록(이름·✓·어림 시간·한 줄 설명, [닫기]) / 설명([그만], [시작]) / 항목(주제 이름 n / N, `쓸 것: <목표> (<note>)`, 입력 표시 64sp + ✓ 초록·✗ 빨강(Material green 700·red 700), 쓰는 법, [그만]) / 끝("다 했어요", [주제 목록으로]). 아래에 연습 자판. 회전해도 다시 만들지 않는다(매니페스트 `configChanges`).
- **꺼진 모드 표시(0.25, FR-CMN-03f ⑦, SRS 부록 A.1):** 주제 목록은 설정 `flow`의 `enabledModes`로 `offInKeyboard`가 참인 주제(그래피티 둘)의 한 줄 설명 아래에 `practice_mode_off`("키보드에서 꺼져 있음", 작은 글자·`outline` 색)를 붙인다. 주제는 그대로 열고 할 수 있다(연습 자판은 앱 안의 화면).
- **맞힌 항목 보이기(0.30):** `LaunchedEffect(flow.holding)`이 켜지면 `RIGHT_HOLD_MS` 기다렸다 `advance()`. [그만]으로 그사이 나가면 `holding`이 꺼져 아무 일도 없다. 마지막 항목의 `markDone`은 홀드 뒤가 아니라 ✓ 때 부르므로 그사이 [그만]으로 나가도 주제 ✓는 남는다.
- 시험: PR-02~PR-08, PR-10, PR-13, PR-14, PR-16, PR-20~PR-23, PR-27~PR-29, 실기기 DV-11·DV-24·DV-31·DV-33.

### 2.4 항목 판정 `PracticeItemJudge` (FR-TUT-12, SRS 부록 A.3, 안드로이드 없음)

```kotlin
object PracticeItemJudge {
    fun text(item: PracticeItem, text: String): Verdict      // 탭 자판 항목
    fun commit(item: PracticeItem, committed: String, error: Boolean): Verdict   // 0.28: 그래피티 항목
    fun lastChar(s: String): String
}
```

- `text`: 글자열 = 목표 → RIGHT, 목표의 앞부분(빈 글자열 포함) → PENDING, 그 밖 → WRONG. ⌫는 판정 동작이 아니고, ⌫ 뒤의 글자열을 다시 보는 것이 "⌫로 고쳐 앞부분이 되면 ✗를 거둠"이다(오너 결정 A).
- `commit`(0.28, FSS#43, SRS 부록 A.3 "확정된 글자로"): `committed` = 확정된 글자열(조합 중인 부분은 넘기지 않음), 그 안의 스페이스는 뺀다(끝 동작). 오류 진동이 있었거나 목표의 앞부분이 아니면 WRONG, 목표와 같으면 RIGHT, 아니면 PENDING. 조합 중인 글자(기·ㄱㆍ·각)는 보지 않으므로 "고"에 ㄱ + ㅣ를 써도 ✗가 나지 않고, 스페이스나 다음 글자로 확정될 때 판정된다. 다음 글자의 자음이 앞 글자를 확정해도(가 + ㄸ) 확정된 글자열이 목표면 RIGHT다. 0.27까지의 `step`(동작마다 `steps`의 같은 차례와 비교)은 없앴다.
- 0.23까지의 1-1·1-2 특별 판정(누른 키만, 축·방향만)과 "✓이면 목표 글자로 바꿔 보임"은 없다(SRS TBD-17 해당 없음). 입력 표시는 늘 실제 글자라 ✓이면 그것이 곧 목표다.

### 2.5 첫 실행 `PracticeLaunchPolicy` (FR-TUT-01, 안드로이드 없음)

- `SettingsActivity.onCreate`에서 `onAppOpen(settings, markShown, openList)`: `practiceListShown`이 거짓이면 **먼저** `setPracticeListShown(true)`를 저장하고(D-34) `PracticeActivity`를 연다. 화면은 주제 목록으로 시작하고 연습은 시작하지 않으며 [닫기] 한 번으로 나간다(오너 결정 ②). 그 뒤에는 설정의 "입력 연습"으로만 연다(FR-TUT-06).
- 시험: PR-09.

## 3. 기준값 (HLD 7.2, SRS 1.3)

- **고정값이고 코드 상수**다: `ThresholdDefaults.VALUES`(`minCrossDp` = 8dp 하나, 0.37). `KeyboardService.thresholds`와 연습 자판이 같은 값을 쓴다. 저장 파일·측정·다시 읽기(옛 D-22 파일 시각 비교)는 없다.
- 0.36까지의 `guideDelayMs`·`posTolDp`(긋기 키 폭 × 0.4)·`longDp`·`keySizeWDp`·`keySizeHDp`는 긋기 자판·안내 팝업만 쓰던 값이라 지웠다(LLD-03 3.4).
- 시험: TH-10(0.24).

## 4. ~~ThresholdStore~~ (0.24 삭제, FSS#17)

기준값 저장 파일을 쓰지 않는다. 0.23까지 `filesDir`에 쓰던 `thresholds.json`(형식 1~6)은 **읽지 않고 지우지도 않는다**(LLD 결정 D-68: 쓰는 곳이 없고, 앱을 지우면 함께 지워진다. 남겨도 동작에 영향이 없다).

## 5. ~~기준값 JSON 형식, 내보내기·가져오기~~ (0.24 삭제, FSS#17 오너 결정 ①)

설정의 내보내기·가져오기·초기화 메뉴와 형식은 없다. 0.23까지의 형식 설명은 이력(git)에 남긴다.

## 6. SettingsStore와 ErrorLog

### 6.1 SettingsStore (Jetpack DataStore Preferences)

```kotlin
data class Settings(val lastMode: InputMode?,       // 0.37: showDirectionGuide·showNextChar·showCurrentChar·showStrokeTrail·swipeEnabled 삭제
                    val haptic: Boolean, val sound: Boolean, val rowHeightDp: Float,
                    val graffitiLetterRatio: Float, val practiceListShown: Boolean,
                    val practiceDone: Set<String> = emptySet(),
                    val graffitiEnabled: Boolean = true,      // 0.25, FR-SET-08
                    val portraitWidth: WidthSetting = WidthSetting.DEFAULT,    // 0.27, FSS#25 (LLD-08 7.2)
                    val landscapeWidth: WidthSetting = WidthSetting.DEFAULT,
                    val portraitFloat: FloatSetting = FloatSetting.DEFAULT,    // 0.36, FSS#86 (LLD-08 7.4)
                    val landscapeFloat: FloatSetting = FloatSetting.DEFAULT,
                    val wordSuggest: Boolean = false) {          // 0.41, FSS#73 FR-SET-11 (LLD-12 11절)
    val enabledModes: Set<InputMode>   // {DUBEOLSIK, QWERTY} ∪ 켜진 GRAFFITI (LLD-08 5절 applyEnabled에 넘김)
}
class SettingsStore(private val ds: DataStore<Preferences>) {
    val flow: Flow<Settings>
    fun loadBlocking(): Settings                    // runBlocking { flow.first() } — 서비스 시작 때 한 번(D-24)
    suspend fun setLastMode(m: InputMode); suspend fun update(f: (Settings) -> Settings)
    suspend fun setPracticeListShown(v: Boolean)     // FR-TUT-01, 2.5
    suspend fun markPracticeDone(id: String)          // 주제 목록의 ✓(2.3)
    suspend fun setFloatPosition(landscape: Boolean, fx: Float?, fy: Float?)   // 0.36: 준 축만 씀, 둘 다 null이면 쓰지 않음
}
// kbd.app.store (0.36, FSS#86 — 정의는 LLD-08 7.4)
data class FloatSetting(val on: Boolean, val fx: Float?, val fy: Float?) { companion object { val DEFAULT = FloatSetting(false, null, null) } }
object RowHeight { const val MIN_DP = 40f; const val MAX_DP = 64f; const val DEFAULT_DP = 48f
                   fun clamp(v: Float) = v.coerceIn(MIN_DP, MAX_DP) }
```

| 키 | 기본값 | 근거 |
|---|---|---|
| `last_mode` | 없음 | FR-CMN-10. 숫자류 입력창 안에서 바꾼 모드는 저장하지 않는다(FR-CMN-04b, LLD-08 6.1 `onModeKey`) |
| `haptic` | **true**(진동 켬) | FR-SET-03(DCR-14 결정) |
| `sound` | **false**(소리 끔) | FR-SET-03(DCR-14 결정) |
| `row_height_dp` | 48, 고를 수 있는 범위 40~64 | FR-SET-06, NFR-06, TBD-16(DCR-14 결정) |
| `graffiti_letter_ratio` | 2/3 (문자 2 : 숫자 1). 고를 수 있는 값은 1/2(1 : 1)·2/3(2 : 1)·3/4(3 : 1) 셋뿐 | FR-GRF-01, FR-SET-05(오너 결정 #108 A), GRAFFITI 6.3 |
| `tutor_auto_started` | false | FR-TUT-01: 첫 실행에 주제 목록을 보였는가(2.5). 값 이름은 `practiceListShown`, 키 이름은 옛 것 그대로라 옛 튜터를 이미 연 설치본은 목록을 다시 열지 않는다 |
| `practice_done` | 빈 집합 | 끝까지 한 주제 id(`upper`·`symbol`·`graffiti_ko`·`graffiti_en`), 주제 목록의 ✓(SRS 부록 A.1). 판정에 쓰지 않는다. 지금 없는 주제의 id(옛 `graffiti`·`swipe`)는 그대로 두고 무시한다(2.2) |
| `graffiti_enabled` (0.25) | **true** | FR-SET-08(오너 결정 2026-11-02, FSS#31): 그래피티를 키보드에서 쓰는가. 끄면 모드 키 순환에서 건너뜀(FR-CMN-03f, LLD-08 5절) |
| `key_portrait_dp`, `align_portrait` (0.27) | 없음(= 꽉 채움), `CENTER` | FR-CMN-14 ②③, FR-SET-09(FSS#25). 키 한 칸 폭(Float, dp)과 정렬 이름(`LEFT`·`CENTER`·`RIGHT`). 읽을 때 키 폭은 `KeyboardWidth.snap`(정수 dp, 32~160 안, D-33과 같은 생각). 세로 슬라이더 위 끝(꽉 채움)은 키를 지운다(없음 = 꽉 채움). 모르는 정렬 이름은 `CENTER` |
| `key_landscape_dp`, `align_landscape` (0.27) | 없음(= 세로와 같은 키 크기), `CENTER` | FR-CMN-14 ③, FR-SET-09. 없으면 `keyDp = null`이고 `KeyboardWidth.place`가 세로 키 크기(세로가 꽉 채움이면 화면 짧은 변 ÷ 10)를 쓴다. 가로 슬라이더 위 끝은 `KeyboardWidth.FULL`(양의 무한대, 숫자가 아닌 "꽉 채움" 표식)로 저장한다(방향·막대가 바뀌어도, 세로 키 크기를 바꿔도 꽉 채움, SRS FR-SET-09). `update`에서 `keyDp = null`이면 키를 지운다 |

| `float_portrait`, `float_x_portrait`, `float_y_portrait` (0.36) | false, 없음, 없음 | FR-CMN-15 ①⑤⑥, FR-SET-09(FSS#86). 띄우기(Boolean)와 띄운 자판의 자리 비율 fx·fy(Float, 0~1, 이동 영역의 가로·세로 범위에 대한 몫, LLD-08 7.4). 비율 키가 없으면 그 축은 한 번도 놓지 않은 것(가로 = 정렬 설정의 자리, 세로 = 아래 끝). 읽을 때 `FloatingKeyboard.ratio`: 0~1 밖은 가까운 끝, 숫자가 아닌 값(NaN)은 없음(SS-14). 비율은 **놓을 때만** `setFloatPosition`으로 쓰고(준 축만, null인 축은 그대로 둠, SS-13), 스위치는 `update`로 쓴다(`update`는 `FloatSetting` 셋을 그대로 쓰고 null 비율은 키를 지운다 — 설정 화면은 `on`만 바꾸고 비율은 읽은 그대로 넘기므로 지우지 않는다) |
| `float_landscape`, `float_x_landscape`, `float_y_landscape` (0.36) | false, 없음, 없음 | 〃 가로 화면. 세로와 따로 기억한다(FR-CMN-15 ⑤, SS-12) |
| `word_suggest` (0.41) | **false** | FR-SET-11(오너 결정 2026-11-24, FSS#73 결정 4): 영문 단어 후보 줄. 방향별로 두지 않음. 키가 없으면 끔(옛 설치본도 끔으로 시작). 시험 SS-16 |
- 저장된 `lastMode` 이름이 모르는 값이면 없음으로 본다(FR-CMN-10·10a ①): `InputMode.entries.firstOrNull { it.name == 이름 }`. 옛 버전이 쓴 `"SWIPE"`가 그 경우이고, `ModeController`는 저장 없음으로 시작한다(순서의 첫 모드 한글 두벌식, LLD-08 5절). `fixedStart`는 null이라(저장 없음) 시작 때 저장하지 않고, 사용자가 모드 키를 누르거나 켜진 모드가 바뀌어 `setLastMode`가 불릴 때 그 값이 덮어쓴다.
- **옮겨 오기(0.37, SRS FR-CMN-10a ②③, HLD 7.3 "남은 값을 지울지는 LLD", LLD 결정 D-69):** 옛 버전(SRS 0.85까지)이 남긴 키 `swipe_enabled`·`show_stroke_trail`·`show_direction_guide`·`show_next_char`·`show_current_char`는 **읽지 않고 쓰지 않으며 지우지도 않는다.** 코드에는 이 키의 상수가 없다. `decode`는 아는 키만 읽으므로 남은 값이 있어도 예외가 없고, `update`·`setLastMode`·`markPracticeDone`·`setFloatPosition`은 `DataStore.edit`로 아는 키만 바꾸므로 남은 값은 그대로 남는다. 지우지 않는 까닭: 쓰는 곳이 없어 동작에 영향이 없고, 지우려면 옛 키 이름과 한 번 지우는 코드를 계속 들고 있어야 하며, 앱 삭제 때 함께 지워진다(D-68 옛 기준값 파일과 같은 처리). 그 밖의 값(진동·소리, 줄 높이, 그래피티 켜기·영역 비율, 자판 폭·정렬, 띄우기와 자리, 첫 실행 표시, 해 본 표시)은 키 이름·형식이 그대로라 그대로 읽힌다. 시험 SS-15(옛 값이 든 저장소 읽기·쓰기), MC-40~MC-42(시작 모드), PR-36(해 본 표시).
- `graffiti_letter_ratio`는 Float 하나로 저장한다(`floatPreferencesKey`). 값은 패드 폭 가운데 **문자 영역의 몫**이다: 1 : 1 = 1/2, 2 : 1 = 2/3, 3 : 1 = 3/4(문자 : 숫자 = r : 1 − r). 설정 화면은 세 값만 쓴다(`GRAFFITI_RATIOS`, 7절). 읽을 때는 검사하지 않는다: 저장값이 없으면 기본값 2/3, 있으면 목록 밖 값이라도 그대로 `GraffitiPadGeometry`에 넘겨 그 몫으로 패드를 나누고, 설정 화면은 어느 선택지도 고르지 않은 상태(세 값과의 차가 모두 0.001 이상)로 보인다. 사용자가 하나를 고르면 그 값으로 덮어쓴다. 앱이 목록 밖 값을 쓰는 길은 없으므로(설정 화면이 유일한 쓰기) 이 경우는 저장 파일이 손상되거나 바깥에서 고친 때뿐이다.
- `row_height_dp`는 읽을 때 `RowHeight.clamp`로 40~64 안에 둔다(범위 밖 저장값은 가까운 끝값, D-33). 48dp 미만(40~47dp)도 사용자가 고른 값이면 그대로 쓴다(NFR-06은 기본 줄 높이 기준, TBD-16).
- 0.1의 `tutor_done`은 없앴다. 연습을 했는지는 키보드 동작을 바꾸지 않는다(안내 없음, FR-TUT-05).
- 켜진 모드 값이 바뀌면 키보드 서비스가 같은 `flow`로 받아 곧바로 반영한다(LLD-08 3.2). 키가 없으면 켬이다(옛 설치본도 지금 동작 그대로).
- 띄운 자판의 자리를 놓은 뒤 서비스는 쓴 비율을 제 `settings`에 먼저 넣고(LLD-08 7.4 "저장"), 같은 값이 `flow`로 돌아오면 바뀐 것이 없다고 보아 다시 놓지 않는다(FR-CMN-15 ⑨, HLD 5A "저장").
- 시험: SS-01~SS-05, SS-07(0.24), SS-08(0.25), SS-12~SS-14(0.36), SS-15(0.37).

### 6.2 ErrorLog

```kotlin
class ErrorLog(private val file: File, private val maxBytes: Int = 64 * 1024) {
    var enabled: Boolean                         // FieldInfo.noRecord(비밀번호·학습 금지 입력창)이면 false(FR-CMN-08 ①②, NFR-05)
    fun record(site: String, e: Throwable)
    fun readAll(): String                        // 시험·개발용(사용자 화면 없음)
}
```

#### `record(site, e)`
- `enabled == false`면 아무것도 하지 않는다(NFR-05).
- 한 줄 = `site` + `\t` + `e.javaClass.simpleName` + `\t` + 우리 패키지(`kbd.`) 안 첫 스택 프레임의 `클래스.메서드:줄` + `\n`. **예외 메시지·입력 글자·좌표·시각은 쓰지 않는다**(NFR-05 "오류 종류·위치(코드)만").
- 파일이 `maxBytes`를 넘으면 앞쪽 절반을 버린다(크기 제한 순환, HLD 7.3, D-26).
- 쓰기 실패는 삼킨다(기록이 입력기를 죽이지 않음, NFR-03).
- 시험: EL-01~EL-05.

## 7. SettingsActivity

| 항목 | 저장 | 근거 |
|---|---|---|
| **입력 모드**(0.25, 첫 묶음) | 체크 상자 셋, 이 순서(0.37, 모드 키 순환 순서와 같게): 한글(두벌식) · 영문(쿼티) · 그래피티(한 획 손글씨). 한글·영문은 체크된 채 흐리게(바꿀 수 없음) 오른쪽에 "늘 켜짐", 그래피티 → `graffiti_enabled`. 묶음 제목 아래 설명 "끈 모드는 모드 키로 넘길 때 건너뜁니다" | FR-SET-08, FR-CMN-03f |
| **단어 후보**(0.41, 입력 모드 바로 뒤 묶음) | `word_suggest`. 묶음 제목 "단어 후보"(`settings_section_suggest`) 아래 스위치 "영문 단어 후보"(`settings_word_suggest`, 기본 끔, 시험 태그 `word_suggest`)와 안내 한 줄 "영문 쿼티 자판 위에 단어 후보 한 줄을 둡니다. 켜면 키보드가 한 줄 높아집니다."(`settings_word_suggest_summary`) | FR-SET-11, FR-SUG-01 ③(LLD-12 11절, SE-01) |
| 진동·소리 | `haptic`, `sound`(기본 진동 켬·소리 끔) | FR-SET-03 |
| 입력 연습(0.24) | `PracticeActivity` 열기(설명 "영문 대문자 · 기호 · 그래피티를 골라서 짧게 연습"). 첫 실행의 주제 목록은 2.5 | FR-TUT-06, FR-SET-04 |
| 그래피티 영역 비율 | `graffiti_letter_ratio`. 라디오 단추 셋: 1 : 1 / 2 : 1(기본) / 3 : 1 → 1/2 / 2/3 / 3/4 저장(6.1) | FR-SET-05(오너 결정 #108 A), GRAFFITI 6.3 |
| 줄 높이 | `row_height_dp`(40~64dp, 기본 48dp) | FR-SET-06, TBD-16 |
| 세로·가로 화면 키 크기·정렬(0.27, 상자 0.29) | `key_portrait_dp`·`align_portrait`·`key_landscape_dp`·`align_landscape`(6.1). 줄 높이 바로 다음에 **상자 둘**(`KeyboardSizeBoxes`, 0.29, FSS#44): "세로 화면" 상자 = "키 크기"(슬라이더 32dp ~ `fullKeyDp(짧은 변)` 1dp 단계, 위 끝 = 꽉 채움 = 키 없음) + "정렬"(라디오 셋 한 줄: 왼손모드 · 중앙모드 · 오른손모드), "가로 화면" 상자 = "키 크기"(32dp ~ `fullKeyDp(긴 변)`, 위 끝 = `FULL`, 저장값이 없으면 세로의 키 크기 자리) + "정렬". 지금 화면 방향 상자는 제목 줄 오른쪽 끝에 "지금 화면"(강조색). 설정 화면은 회전하면 다시 만들어지므로 표시가 새 방향 상자로 옮겨 간다. 값 칸은 전체 폭 미리보기 = **자판 사각형 폭**(0.34, FSS#84: 여유 칸 포함 11 × 키 크기, `KeyboardWidth.RECT_UNITS`): "키 36dp · 전체 396dp", 꽉 채움이면 "꽉 채움 · 키 약 65dp · 711dp"(대략 가용 폭 ÷ 11). 문구 틀(`settings_key_value`·`settings_key_full`)은 그대로다. `fullKeyDp(대략 가용 폭)` = 가용 폭 / 11 올림(LLD-08 7.2. 360dp 화면 세로는 32~33dp). 가로 슬라이더의 저장값 없는 자리 = 세로의 키 크기, 세로가 꽉 채움이면 `round(짧은 변 / 11)`을 32 ~ 위 끝 안으로 자른 값(짧은 변이 352dp보다 작아도 32dp — 키보드의 하한과 같게). 0.33까지 저장된 키 크기는 그대로 읽어 그 숫자와 11배 폭을 보이고, 위 끝을 넘으면 위 끝("꽉 채움") 자리에 보인다(예: 360dp 화면에 저장된 36dp). 짧은·긴 변 = `displayMetrics`(옆 막대를 빼지 않은 대략값; 키보드는 정확한 폭을 셈). 슬라이더는 뗄 때 저장(줄 높이와 같음). 정렬은 그 방향이 꽉 채움(키 × 11 ≥ 대략 가용 폭)일 때 흐리게·고를 수 없음 | FR-SET-09, FR-CMN-14 |
| 세로·가로 화면 띄우기(0.36) | `float_portrait`·`float_landscape`(6.1). 방향 상자마다 정렬 바로 아래에 "띄우기" 스위치 한 줄(`FloatRow`, 기본 끔, 시험 태그 `float_portrait`·`float_landscape`)과 그 아래 안내 한 줄 "자판 위 손잡이를 길게 눌러 옮깁니다. 옮긴 뒤에는 정렬 대신 옮긴 자리를 씁니다."(`settings_float_summary`). 스위치는 그 방향의 `on`만 바꾸고 비율은 그대로 둔다(껐다 켜도 자리가 남음, FR-CMN-15 ⑥). 정렬은 띄우기와 상관없이 고를 수 있다(꽉 채움이면 흐린 것은 그대로, OB-07) | FR-SET-09, FR-CMN-15 ①⑥(FSS#86) |
| 입력기 켜기 안내 | 시스템 입력기 설정 화면 열기(`Settings.ACTION_INPUT_METHOD_SETTINGS`) | FR-CMN-01 |
| 버전(0.40, 맨 아래) | 저장 없음. 묶음 제목 "버전"(`settings_section_version`) 아래 읽기 전용 글 두 줄 = `BuildInfo.current()`(7.1, 시험 태그 `settings_version`). 누르는 동작 없음, "버전" 줄을 따로 두지 않음(묶음 제목이 항목 이름) | FR-SET-10, FSS#140 |

- 묶음 순서는 입력 모드 → 단어 후보(0.41) → 입력기 → 피드백 → 자판 → 입력 연습 → 버전(0.40: 버전은 늘 맨 아래. 0.37: "안내 표시" 묶음과 그 문구 `settings_section_display`·`settings_direction_guide`·`settings_next_char`·`settings_current_char`·`settings_stroke_trail`·`settings_mode_swipe` 삭제, FR-SET-02 삭제). 문구는 `strings_settings.xml`의 `settings_section_modes`·`settings_mode_*`·`settings_modes_summary`.
- 0.24: "튜터 다시 실행"은 "입력 연습"으로, 기준값 초기화·내보내기·가져오기는 삭제(FSS#17 오너 결정 ①, FR-TUT-07 삭제).
- 줄 높이는 40~64dp 범위에서 고른다(FR-SET-06, DCR-14 결정). 설정 화면에는 기준값 상태 안내를 두지 않는다(FR-TUT-05).
- 시험: 실기기 DV-11.


### 7.1 버전 표시 `BuildInfo` (0.40, FSS#140, SRS FR-SET-10, app `kbd.app.settings`, 안드로이드 없음)

- `BuildInfo.text(versionName, versionCode, buildType, gitHash, buildDate): String` — 순수 함수. 첫 줄 `"<versionName> (<versionCode>)"`, 둘째 줄은 `buildType == "release"`이면 `"릴리스"`, 아니면 `"개발"`·`gitHash`·`buildDate` 가운데 빈 것을 뺀 것을 `" · "`로 이은 것. 릴리스이면 해시·날짜가 주어져도 보이지 않는다.
- `BuildInfo.current()` = `text(BuildConfig.VERSION_NAME, VERSION_CODE, BUILD_TYPE, GIT_HASH, BUILD_DATE)`. `SettingsScreen`은 기본 인수로 이것을 받는다(시험은 고정 글을 넘김).
- 값 출처(`app/build.gradle.kts`, `buildFeatures.buildConfig = true`):
  - `GIT_HASH` = Gradle `ValueSource` `GitShortHash`: `git rev-parse --short=7 HEAD`. git이 없거나(실행 예외) 끝 값이 0이 아니거나 출력이 비면 `"unknown"`. 빌드는 실패하지 않는다.
  - `BUILD_DATE` = `ValueSource` `BuildDate`: 빌드하는 PC의 지역 날짜 `yyyy-MM-dd`. 시각은 넣지 않는다.
  - 두 값은 **debug 빌드 유형에만** 넣고 release는 빈 문자열이다. 그래서 release APK는 같은 소스면 날짜·체크아웃과 상관없이 같다. debug는 커밋이 바뀌거나 날이 바뀔 때만 달라진다.
  - 둘 다 `ValueSource`라 구성 캐시를 켜도 빌드마다 다시 읽힌다(값이 바뀌면 캐시 항목이 무효가 됨). 구성 시점에 한 번 읽은 값이 굳지 않는다.
- 시험: LLD-11 7.11 BI-01~BI-05.

## 8. 내 획 학습 (HLD 7.4, SRS FR-TUT-14~17, 0.39, FSS#96)

세부(대상 글자, 글자당 8획, 화면의 기본값)는 SRS TBD-30 ①~⑭의 잠정 값 그대로다(오너 확인 전). 2절의 "아무것도 재지 않는다·저장하지 않는다"는 연습 주제의 것이고, **획을 저장하는 곳은 이 절의 화면뿐이다.**

### 8.1 대상 글자와 저장 판정 `MyStrokes` (안드로이드 없음)

```kotlin
data class MyLetter(val set: SetName, val value: String, val label: String)   // value = 템플릿 output.value, label = 화면 글자(영문은 대문자)
enum class MyStrokeVerdict { SAVE, RULE_STROKE, NUMBER_AREA }
object MyStrokes {
    fun letters(templates: TemplateSet): List<MyLetter>        // 한글 자음 → 영문 순
    fun verdict(stroke: InkStroke): MyStrokeVerdict
    fun guideGroups(templates: TemplateSet, letter: MyLetter): List<GuideGroup>   // 그 글자의 안내표 칸만
}
```

- **대상 글자(FR-TUT-14 ①):** `KO_LETTER`에서 출력이 자음(`TemplateOutput.Jamo`)인 글자와 `EN_LETTER`에서 출력이 영문 한 글자(`TemplateOutput.Text`, a~z)인 글자를 템플릿 파일 순서로. 제품 템플릿에서 한글 자음 14(ㄱ~ㅎ), 영문 25(i는 템플릿이 없다)다. `SPACE_V`·`FINISH_J`(제어 획)와 숫자·기호 집합은 들지 않는다. 템플릿을 읽지 못했으면 빈 목록이고 화면은 안내 문구만 보인다.
- **저장 판정(FR-TUT-14 ④):** 숫자 영역에서 시작한 획(`stroke.area == NUMBER`) → `NUMBER_AREA`. `StrokeRules.tap` 또는 `StrokeRules.line`이 토큰을 내는 획(인식의 3.1 1·2번과 같은 함수) → `RULE_STROKE`. 그 밖 → `SAVE`. 모양이 목표와 달라 보여도 막지 않는다(충돌 검사 없음, TBD-30 ⑥).
- **안내표 칸:** `GuideCatalog.groups`에서 표시가 템플릿 하나이고 그 템플릿의 출력이 이 글자인 칸만 남긴다(ㅁ·ㅎ처럼 ①②가 있으면 둘 다. "시프트 + 자음" 칸은 표시가 둘이라 빠진다).
- 시험: MY-01~MY-03(LLD-11 7.10).

### 8.2 개인 획 저장소 `PersonalStrokeStore`·`PersonalStrokeBook`·`PersonalStrokeCodec` (app `kbd.app.store`)

```kotlin
class PersonalStrokeBook(val letters: Map<Pair<SetName, String>, List<PersonalStroke>>) {   // 바뀌지 않는 값. 글자마다 오래된 획이 앞
    fun add(set: SetName, value: String, points: List<Pair<Float, Float>>): PersonalStrokeBook   // MAX_PER_LETTER를 넘으면 앞에서 뺀다
    fun clear(set: SetName, value: String): PersonalStrokeBook
    fun count(set: SetName, value: String): Int
    val strokes: List<PersonalStroke>            // Recognizer.withPersonal에 넘기는 목록
    val taughtLetters: Int                       // 개인 획이 하나라도 있는 글자 수
    companion object { const val MAX_PER_LETTER = 8; val EMPTY: PersonalStrokeBook }
}
object PersonalStrokeCodec { fun encode(book: PersonalStrokeBook): String; fun decode(text: String): PersonalStrokeBook }   // decode: 형식 오류면 IllegalStateException
class PersonalStrokeStore(file: File, log: ErrorLog) {      // 메서드는 모두 synchronized
    val revision: Int                            // 쓰기(더하기·지우기)에 성공할 때마다 1 증가. 인식기가 다시 만들 때를 안다(LLD-05 11절)
    fun book(): PersonalStrokeBook               // 처음 부를 때 파일을 읽는다
    fun add(set: SetName, value: String, points: List<Pair<Float, Float>>): Boolean
    fun clear(set: SetName, value: String): Boolean
    fun clearAll(): Boolean                      // 반환: 파일에 썼는가
}
```

- **위치:** `Context.noBackupFilesDir`의 `personal-strokes.json`(앱 전용 내부 저장소. 이 폴더는 시스템 백업과 기기 간 옮기기에서 빠진다). 매니페스트의 `android:allowBackup="false"`도 그대로 둔다(SRS FR-TUT-15 ③). 내보내기·가져오기 기능은 없다. 키보드와 입력 연습은 프로세스에 하나뿐인 저장소 객체를 함께 쓴다(`AppStores.personalStrokes(context)`).
- **파일 형식(판 번호 1, UTF-8 JSON):**

```json
{ "version": 1,
  "letters": [
    { "set": "EN_LETTER", "value": "a", "strokes": [ [[12.5, 40.0], [13.25, 41.5]], [[…]] ] },
    { "set": "KO_LETTER", "value": "ㄱ", "strokes": [ [[…]] ] }
  ] }
```

  - `strokes`: 그 글자의 획 목록, **오래된 획이 앞**. 획 하나 = 패드에서 받은 원 표본 점 `[x, y]`의 열(dp, 32비트 값을 그대로 다시 읽히게 적는다). 시각은 저장하지 않는다(특징과 템플릿이 쓰지 않는다). 임베딩과 개인 템플릿은 저장하지 않고 인식기를 만들 때 계산한다(FR-TUT-15 ①).
  - 크기: 글자 39 × 8획 × 획당 점 수십 개 → 가득 차도 수백 kB 아래다.
- **읽을 때 버리는 것(오류가 아님):** `set`이 `KO_LETTER`·`EN_LETTER`가 아닌 글자, 점이 없는 획, 글자당 8획을 넘는 앞쪽 획. 지금 템플릿에 없는 글자의 획은 파일에 남겨 두고 인식기가 건너뛴다(LLD-05 3.6).
- **읽을 수 없는 파일(FR-TUT-15 ④):** 파일이 없으면 빈 목록이다. JSON이 아니거나, `version`이 1이 아니거나(나중 판의 파일 포함), 칸이 빠졌거나 형이 다르면 **빈 목록으로 보고** `ErrorLog`에 자리 이름과 예외 종류만 적는다(획 좌표·파일 내용은 적지 않는다, NFR-05). 그 파일은 읽을 때는 **건드리지 않고 둔다**. 다음에 학습 화면에서 저장하거나 지울 때, 새 내용으로 바꾸기 전에 같은 폴더의 `personal-strokes.json.bak`로 옮겨 둔다(`.bak`는 하나뿐이며 가장 최근의 읽을 수 없는 파일이 앞의 것을 덮는다. 앱이 `.bak`를 읽지는 않는다. 같은 `noBackupFilesDir` 안이라 기기 밖으로 나가지 않는다). `clearAll`도 먼저 읽어 같은 길을 탄다. 옮기기에 실패하면 그 쓰기 전체가 실패다(`false`, 파일 그대로).
- **깨지지 않게 쓰기:** 같은 폴더의 `personal-strokes.json.tmp`에 전부 쓰고 디스크에 내린(`FileOutputStream.fd.sync()`) 뒤 닫고, `Files.move(tmp, file, ATOMIC_MOVE, REPLACE_EXISTING)`로 바꿔 끼운다. 쓰다가 멈추면 앞의 파일이 그대로 남는다. 쓰기에 실패하면 메모리의 목록도 바꾸지 않고 `false`를 돌려주며(화면이 알린다) `ErrorLog`에 적는다. 남은 `.tmp`는 다음 쓰기가 덮는다.
- **쓰는 곳은 학습 화면뿐이다(FR-TUT-17 ①):** `add`·`clear`·`clearAll`을 부르는 코드는 화면의 상태·동작을 맡은 `MyStrokesModel`(`MyStrokes.kt`) 하나다. `KeyboardService`, `GraffitiPadView`, `GraffitiInputHandler`, 연습 주제(`PracticeInput`)는 `GraffitiRecognizers`를 거쳐 `book()`만 읽는다. 시험 MS-07(소스 검사), MS-08(그래피티 모드로 획을 넣어도 파일이 그대로).
- 쓰기는 손을 뗀 그 자리(메인 스레드)에서 한다(작은 파일 하나).
- 시험: MS-01~MS-09(LLD-11 7.10).

### 8.3 화면 `MyStrokesScreen` (app `kbd.app.practice`, FR-TUT-14·16)

`PracticeActivity`의 주제 목록에서 연습 주제들 **아래** 한 줄로 들어간다. `PracticeFlow`·`PracticeItemJudge`·`GraffitiState`의 해석·조합기를 쓰지 않는다(획이 글자로 입력되지 않고 ✓·✗도 없다).

```
주제 목록 ── [내 획 학습  ·  N글자] ──▶ 글자 목록 ──(글자)──▶ 쓰기 화면
                                        │  [전체 초기화] → 물음 → 모두 지움        │  [다시 학습] 그 글자 지우고 이 화면에 남음
                                        │  [그만] → 주제 목록                      │  [초기화] 그 글자 지우고 글자 목록으로
                                                                                   │  [글자 목록]
```

- **주제 줄:** 제목 "내 획 학습", 요약 "내 글씨를 그래피티 인식에 더하기". ✓ 대신 오른쪽에 "N글자"(개인 획이 있는 글자 수, 0이면 "0글자"). 그래피티 모드가 설정에서 꺼져 있으면 연습 주제처럼 "키보드에서 꺼져 있음"을 보이고 그대로 들어갈 수 있다(FR-TUT-14 ⑥).
- **글자 목록:** 안내 문구, "한글 자음"·"영문" 구획, 글자 칸마다 글자와 저장된 획 수("0"~"8"). 칸을 누르면 그 글자의 쓰기 화면. [전체 초기화]는 누르면 "저장한 내 획을 모두 지울까요? 기본 인식은 그대로예요." [지우기] [취소]를 한 번 묻는다. 지우기 쓰기가 실패하면 글자 목록의 안내 문구 아래에 "저장하지 못했어요."를 보인다(다른 동작의 쓰기 실패와 같은 문구).
- **쓰기 화면:** "쓸 글자: ㄱ", "저장된 획: 3 / 8", 결과 줄, 아래에 그 글자의 안내표 칸(`GraffitiGuidePanel`, 8.1 `guideGroups`, 닫기 단추 없음)과 실제 패드 뷰(`GraffitiPadView`). 패드의 언어 표시는 글자의 언어다(한글 자음 = "한", 영문 = "A"). 패드의 보조 줄 키와 구석 탭은 아무 일도 하지 않는다. 연습 자판과 같은 `BoardFrame` 안에 놓아 자판 폭·정렬이 실제와 같다(띄우기는 적용하지 않는다, FR-TUT-14 ⑦).
- **한 획(손을 뗄 때):** `GraffitiPadView.onInk`(LLD-05 8.3)로 획을 받아
  1. `MyStrokes.verdict` — `RULE_STROKE`·`NUMBER_AREA`면 저장하지 않고 문구만 보인다.
  2. `SAVE`면 **저장하기 전 인식기**로 `recognizer.score(획, 그 글자의 집합)`을 내어 결과 줄에 보인다(받아들임이면 그 글자, 아니면 "인식 안 됨". 대기 없음, 규칙은 1에서 이미 걸렀다).
  3. `store.add` → 4. `recognizers.warm()`으로 새 판의 인식기를 뒤에서 만들기 시작함(다음 획의 `get()`이 그것을 기다려 받는다. 저장 직후 메인 스레드를 막지 않는다) → 5. 획 수를 고쳐 보인다. 다시 학습·초기화·전체 초기화 뒤에도 4번을 한다. 확인 물음은 없다(TBD-30 ⑧).
- **문구(`strings_my_strokes.xml`, 잠정 — TBD-30):**

| 자리 | 문구 |
|---|---|
| 주제 줄 | 내 획 학습 / 내 글씨를 그래피티 인식에 더하기 / %d글자 |
| 글자 목록 안내 | 글자를 고르고 패드에 그 글자를 쓰면, 쓴 획이 이 기기에 저장되어 그 글자를 알아보는 데 쓰여요. 글자마다 8획까지 저장하고, 넘으면 가장 오래된 획부터 빠져요. 저장한 획은 기기 밖으로 나가지 않아요. |
| 구획 | 한글 자음 / 영문 |
| 단추 | 전체 초기화 / 그만 / 다시 학습 / 초기화 / 글자 목록 / 지우기 / 취소 |
| 전체 초기화 물음 | 저장한 내 획을 모두 지울까요? 기본 인식은 그대로예요. |
| 쓰기 화면 | 쓸 글자: %s / 저장된 획: %d / 8 / 패드의 문자 영역(왼쪽)에 이 글자를 써 주세요. |
| 저장함 | 저장했어요. 저장하기 전 인식: %s / 저장했어요. 저장하기 전 인식: 인식 안 됨 |
| 저장하지 않음 | 탭이나 직선 획은 저장하지 않아요. 이런 획은 글자보다 먼저 규칙으로 판정해요. / 숫자 영역에서 시작한 획은 저장하지 않아요. 문자 영역(왼쪽)에 써 주세요. |
| 지움 | 이 글자의 획을 지웠어요. 새로 써 주세요. |
| 저장 실패 | 저장하지 못했어요. |
| 글자 없음 | 그래피티 글자를 읽지 못해 학습할 수 없어요. |

- 화면의 상태와 동작(`MyStrokesModel`: 고른 화면·글자·문구·전체 초기화 물음, `onStroke`·`relearn`·`reset`·`answerClearAll`)은 Compose 상태라 안드로이드 없이 시험한다(MY-04).
- 시험: MY-04·MY-05, MV-01~MV-05(Robolectric, LLD-11 7.10), 실기 DV-40.

### 8.4 인식에 반영 (FR-TUT-17)

- 키보드와 연습 주제, 학습 화면 모두 `GraffitiRecognizers`(LLD-05 11절)에서 인식기를 받는다. 저장된 개인 획의 반영은 모든 입력창에서 같다(비밀번호·학습 금지 입력창 포함, FR-TUT-17 ②) — `FieldInfo`를 보지 않는다.
- 반영 시점: 학습 화면에는 저장·삭제 바로 뒤, 키보드에는 다음에 뜰 때(`onStartInputView`가 `warm()`), 이미 떠 있는 키보드에는 다음 획부터다.
