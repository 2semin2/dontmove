# 9단계 실제 검증 기록

실행일: 2026-12-17. 환경: Medium_Phone_API_37.0, Android 에뮬레이터, x86_64. 기준 Git 커밋: `4f77ed5`. 이번 접근성 수정·테스트·문서는 아직 커밋 전이다. 보고서에는 최종 커밋 후 실제 해시를 추가해야 한다.

## 증거와 검증 범위

- [기본 4개 검사 원본](verification/baseline/instrumentation.txt): `OK (4 tests)`.
- [기본 검사 Logcat](verification/baseline/logcat.txt).
- [추가 검사 원본](verification/extended/instrumentation.txt) 및 [Logcat](verification/extended/logcat.txt): `OK (2 tests)`. 기본 4개와 합쳐 서로 다른 기기 검사 6개가 모두 통과했다(4개 실행과 2개 실행으로 나누어 수행).
- [기기 테스트 코드](../app/src/androidTest/java/com/example/dontmove/GameVerificationTest.kt).
- [재현 스크립트](../tools/Run-GameExperiments.ps1): 실제 GameScreen 소스를 바꿔 빌드·설치·실행하고 finally에서 정상 소스와 APK를 복구한다.
- [복구 빌드 원본](verification/restored-build.txt).

기본 검사는 실제 터치 누름/해제, 게임 위치 정지, 앱 Lifecycle의 CREATED→RESUMED 전환, 일시정지 중 시간 유지, 카운트다운 값 보존, 새 게임 초기화, 적발·승리 결과와 메인 복귀를 검사했다. 승리 검사는 접근성의 '한 걸음 이동' 34회로 공통 판정 경로를 검사한 것이다. 사람이 길게 눌러 끝까지 플레이한 기록과 구분한다. 백그라운드 검사는 ActivityScenario로 생명주기를 전환했으며 실제 홈 버튼을 누른 수동 검사와 구분한다.

Compose 테스트 프레임 시간과 SystemClock 실제 시간을 함께 진행하는 환경이다. 아래 시간 간격은 이 에뮬레이터 검사에서의 관찰값이며 실제 폰의 성능 측정값이 아니다. 난수·테스트 부하·스크린샷 때문에 측정 구간도 완전히 동일하지 않다. 각 변형은 1회 관찰했다.

## 실험 1: LaunchedEffect key

**예상:** 타이머의 key를 `isRunning`에서 `Unit`으로 바꾸면 최초 구성 때 카운트다운 중이어서 조기 반환하고, 카운트다운이 끝나도 타이머를 시작하지 않을 것이다.

**방법:** 실제 GameScreen에서 타이머에 해당하는 첫 `LaunchedEffect(isRunning)`만 `LaunchedEffect(Unit)`으로 변경했다. 술래·이동의 key는 유지했다. 같은 `observeTimerAndPause` 검사로 게임 시작, 대기, 일시정지, 재개, 메인 복귀를 수행했다.

**결과:** 정상 제어군에서는 `DontMove_Timer: START` 2회(시작과 재개), 첫 일시정지 전 TICK 5회가 기록됐다. Unit 변형에서는 타이머 START와 TICK 모두 0회다. 술래 START·TURN 로그는 계속 나타났다. 화면 시간은 타이머로 갱신되지 않다가 일시정지 함수의 별도 계산으로 26으로 바뀌었다.

**해석:** key는 단순한 이름이 아니라 효과의 재실행 조건이다. `Unit` 효과는 최초 실행의 `if (!isRunning) return`에서 끝나며 이후 시작 조건을 감지하지 못한다. 관찰용 테스트가 통과한 것은 일시정지 중 값 유지 등을 검사했기 때문이고, 타이머가 정상이라는 뜻은 아니다. 타이머 결함은 로그와 화면 갱신으로 판별했다.

증거: [정상 로그](verification/control-1000/logcat.txt), [Unit 로그](verification/timer-key-unit/logcat.txt), 각 폴더의 `GameScreen.kt.snapshot.txt`, `instrumentation.txt`, `verification/playing.png`.

## 실험 2: delay 1000ms와 500ms

**예상:** 남은 시간을 매번 1 감소시키는 방식이 아니므로, delay를 절반으로 줄여도 게임 시간이 두 배 빨리 줄지는 않을 것이다. 같은 정수가 연속 표시되고 TICK 빈도가 증가할 것이다.

**방법:** 타이머의 `delay(minOf(1000L, leftMillis))`만 `delay(minOf(500L, leftMillis))`로 바꾸고 동일한 관찰용 테스트를 실행했다. deadline 계산은 변경하지 않았다.

**결과:** 첫 일시정지 전 정상군은 TICK 5회, 500ms 변형은 9회였다. 두 경우 모두 최초 30에서 마지막 26으로 줄었다. 정상군 TICK 시각은 12:46:13.951~18.553(평균 간격 약 1151ms), 500ms군은 12:46:33.924~38.397(평균 약 559ms)이다. 500ms군에서 `30,30,29,29,28,28,27,27,26`이 기록됐다.

**해석:** delay는 갱신 빈도를 바꾼다. 실제 남은 시간은 `deadlineMillis - elapsedRealtime()`으로 결정되어 호출 횟수만으로 줄지 않는다. 이 게임에서는 초 단위 표시이므로 정상 1000ms를 유지했다.

증거: [1000ms 로그](verification/control-1000/logcat.txt), [500ms 로그](verification/timer-500/logcat.txt), 두 폴더의 소스 스냅샷과 실행 원본.

## 코루틴 취소 증명

정상 제어군에서 12:46:18.846 PAUSE → 18.905 Timer CANCELLED/END → 12:46:21.050 RESUME → 21.091 Timer START가 기록됐다. 이 정지 구간에는 타이머 TICK과 술래 TURN이 없다. 화면 이탈 후 12:46:23.310 SCREEN_DISPOSED → 23.321 Timer·Seeker CANCELLED/END가 기록됐다. 이후 관찰 종료까지 TICK·TURN이 없다. 전체 앱 수명 동안 항상 정지한다는 뜻이 아니라 기록된 구간의 증명이다.

카운트다운·이동·백그라운드 정지는 기본 로그에서 각 PAUSE, CANCELLED, END와 대응하는 PASS 메시지를 확인한다. 추가 반복 검사의 로그에서는 각 정지·재개 구간의 START/END 개수를 따로 확인한다.

## 실제 발견과 수정

### 1. 이동 버튼의 접근성 텍스트와 클릭 동작 분리

증상: 최초 실행에서 '길게 눌러 이동하기' 텍스트 노드를 찾았지만 OnClick이 없어 접근성 입력 검사가 실패했다.

조사·원인: 텍스트는 하위 노드, Role.Button/OnClick은 상위 Surface의 semantics에 있었다. 처음 작성한 AI 코드가 텍스트와 동작을 한 노드로 묶지 않았다.

해결: GameScreen의 이동 컨트롤을 `.semantics(mergeDescendants = true)`로 수정했다. 이후 같은 입력으로 적발·승리 검사가 통과했다. 최초 실패와 수정 후 결과를 비교할 수 있다.

증거: [최초 실패](verification/initial-failures/instrumentation.txt), [수정 후 4개 통과](verification/baseline/instrumentation.txt). 관련 커밋은 이번 변경을 커밋한 뒤 기입한다.

### 2. 카운트다운 정지 검사의 잘못된 선택자

증상: 카운트다운 일시정지 검사에서 '시작까지' 또는 '준비' 텍스트가 없다는 오류가 났다.

조사·원인: 제품은 일시정지 시 안내·버튼 문구를 '일시정지'로 바꾸는데, 테스트가 변경 전 문구를 계속 찾았다. 실제 카운트다운이 진행된다는 증거가 아니었다.

해결: 정지 전 숫자를 저장하고, 1.8초 대기 후 재개 직후 숫자와 비교하도록 수정했다. 이후 검사 통과. 이는 테스트 코드 문제이며 게임 로직의 버그로 보고하지 않는다.

증거: [실패 원본](verification/initial-failures/second-run.txt), [수정 후 통과](verification/baseline/instrumentation.txt), 테스트의 `countdownPauseAndRestart`. 관련 커밋은 이번 변경을 커밋한 뒤 기입한다.

## 남은 범위

실제 휴대폰의 홈 버튼·전화·잠금·프로세스 종료 복원, 여러 화면 크기·글꼴 배율, 사람이 직접 수행하는 반복 플레이는 별도 확인이 필요하다. remember 기반 상태는 프로세스 종료 후 저장·복원 기능을 제공하지 않는다. 보고서에는 이를 검증 완료로 쓰지 않는다.

스크린샷은 `baseline/verification`의 playing, paused, background-paused, caught, win과 extended/timeout을 사용한다. 실험 폴더에서 해당 실행으로 새로 만든 것은 playing·paused이며, 다른 이름의 이미지는 기기 폴더에서 함께 복사된 이전 검사 이미지이므로 해당 변형의 증거로 쓰지 않는다.
추가 로그에서 타이머 START는 12:47:42.687, TIMEOUT은 12:48:12.755로 약 30.068초 뒤였다. 반복 정지·재개 검사 구간에는 Timer START/END 각각 4회(최초 1회+재개 3회)가 짝을 이루고, 이전 END 뒤에 다음 START가 기록됐다. 관련 원본은 extended/logcat.txt다.