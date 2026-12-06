# 도메인 스펙: Notification

> 관련 요구사항: FR-NOTI-*, FR-DOODLE-08, FR-MOD-05

## 1. 모듈

| 항목 | 값 |
|------|-----|
| Gradle 모듈 | `domain:notification-domain` (신규) |
| 패키지 | `io.doubleu0714.footprint.domain.notification` |
| 성격 | 다른 컨텍스트의 이벤트를 구독만 한다. 다른 컨텍스트가 이 컨텍스트를 호출하지 않는다 |

## 2. 도메인 모델

| Name | Type | Aggregate Root | Description |
|------|------|:--------------:|-------------|
| Notification | Entity | Y | 수신자 한 명에게 가는 알림 1건(묶음 알림 포함) |
| NotificationSetting | Entity | Y | 회원별 알림 종류마다 푸시를 받을지 여부 |
| PushDevice | Entity | Y | 푸시 토큰(FCM/APNs) |

## 3. Notification

| Property | Type | 제약 | Description |
|----------|------|------|-------------|
| guid | String | UUID | — |
| recipientGuid | String | UUID | 수신자 |
| type | Enum | §4 | 종류 |
| actorGuids | List<String> | 1개 이상, 최근 순 최대 3명 보관 | 알림을 일으킨 회원들 |
| actorCount | Int | ≥ 1 | 묶인 전체 인원 |
| subject | TargetRef | — | 이동할 대상(Doodle, Comment, Member 등) |
| groupKey | String? | — | 묶음 키(예: `REACTION:LIKE:{doodleGuid}`) |
| payload | Map | — | 표시에 필요한 최소한의 정보(대략적 위치 등). **본문 텍스트는 넣지 않는다** |
| readAt | Instant? | — | 읽은 시각 |
| createdAt / updatedAt | Instant | — | 묶을 때 updatedAt을 갱신하고 목록 맨 위로 올린다 |

> payload에 Doodle 텍스트를 넣지 않는 이유: 잠금 화면 푸시로 내용이 드러나면 현장성 원칙이 깨진다. 푸시 문구는 "○○님이 회원님을 멘션했어요"처럼 템플릿으로 만든다.

## 4. 알림 종류와 생성 규칙

| type | 원인 이벤트 | 수신자 | 묶음 | 단계 |
|------|-------------|--------|:----:|:----:|
| MENTIONED | Mentioned | mentionedMemberGuid | × | MVP |
| COMMENTED | CommentCreated(parentGuid = null) | doodleWriterGuid | ○ (Doodle별) | MVP |
| REPLIED | CommentCreated(parentGuid ≠ null) | parentWriterGuid(+ Doodle 작성자 [OI-16]) | ○ (댓글별) | MVP |
| MODERATION | ModerationActionTaken(AUTO_HIDE 제외) | 대상 작성자 | × | MVP |
| REPORT_RESOLVED | ReportCase 종료 | 신고자들 | × | MVP |
| REACTED | ReactionAdded | Doodle 작성자 | ○ (Doodle·종류별) | P2 |
| FOLLOWED | Followed | followee | ○ (하루 단위) | P2 |
| DOODLE_RECEIVED | RecipientsAssigned | 각 수신자 | × | P2 |

### 4.1 보내지 않는 경우 (공통 필터)

1. 행위자가 수신자 본인이다.
2. 수신자와 행위자 사이에 어느 방향으로든 차단이 있다.
3. 수신자가 행위자를 뮤트했다(MODERATION, REPORT_RESOLVED는 예외).
4. 수신자가 대상 Doodle을 열람할 권한이 없다(예: PRIVATE Doodle에서 멘션). 현장 근접 여부는 보지 않는다.
5. 수신자가 탈퇴했거나 잠긴 상태다(MODERATION은 예외).

### 4.2 묶음 규칙

- 같은 `groupKey`로 읽지 않은 알림이 있으면 새로 만들지 않고 기존 알림의 `actorCount`를 늘린다.
- 푸시는 묶음마다 처음 한 번 보내고, 이후 `10분` 동안은 다시 보내지 않는다.

## 5. NotificationSetting / PushDevice

- NotificationSetting: `(memberGuid, type) → pushEnabled`. 기본값은 모두 켬. MODERATION과 REPORT_RESOLVED는 끌 수 없다.
- 푸시 동의(Consent PUSH)를 철회하면 모든 푸시를 멈추고 앱 내 알림만 쌓는다.
- PushDevice: `(memberGuid, deviceId) → channel, token, webPushKeys?, updatedAt`. 발송이 실패해 토큰이 무효라는 응답(APNs 410, FCM `UNREGISTERED`, Web Push 404/410)이 오면 지운다.

### 5.1 채널

| channel | 플랫폼 | 단계 | 비고 |
|---------|--------|:----:|------|
| APNS | iOS 앱 | MVP | |
| FCM | Android 앱 | MVP | |
| WEB_PUSH | PC·모바일 웹 | P2 | VAPID. **iOS Safari는 홈 화면에 추가한 PWA에서만 받을 수 있다(16.4 이상)** |
| IN_APP | 전체 | MVP | 알림함. 항상 쌓인다 |

- 한 회원이 여러 기기를 쓰면 모든 기기로 보낸다. 같은 알림이 PC와 휴대폰에 동시에 울리는 것을 줄이려면 최근 활동 기기를 우선하는 정책이 필요하다 [OI-24].
- 웹 푸시를 받을 수 없는 모바일 웹 사용자에게는 중요한 알림(DOODLE_RECEIVED, MODERATION)을 앱 설치 유도와 함께 알림함 배지로만 보여 준다.

## 6. 보관

- `POL-RET-05`가 지난 알림은 지운다.
- 원인 대상이 삭제되거나 숨겨지면 알림은 남겨 두되, 눌렀을 때 "볼 수 없는 콘텐츠입니다"를 보여 준다(알림을 일일이 찾아 지우는 비용을 피한다).
