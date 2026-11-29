# 도메인 스펙
## 모듈
domain:content-domain
## Domain Model
| Bounded Context | Name    | Type   | Aggregate Root? | Description                  |
|-----------------|---------|--------|-----------------|------------------------------|
| Content         | Doodle  | Entity | Y               | 회원이 특정 장소에서 올리는 글            |
| Content         | Mention | VO     | N               | 회원이 Doodle에 작성한 다른 회원(@회원ID) |
| Content         | Media   | VO     | N               | 회원의 컨텐츠에 이미지나 영상 정보          |
## Domain Model Specification
| Name    | Property          | Max Length | Type          | Description             |
|---------|-------------------|------------|---------------|-------------------------|
| Doodle  | guid              | 40         | String        | 고유아이디                   |
| Doodle  | writerGuid        | 40         | String        | 작성자 고유 아이디              |
| Doodle  | message           | 1000       | String        | 작성 글                    |
| Doodle  | mentions          |            | List<Mention> | 멘션들                     |
| Doodle  | medias            | 5          | List<Media>   | 작성 글에 포함된 이미지 혹은 동영상 링크 |
| Doodle  | latitude          |            | Double        | 작성 위치의 위도               |
| Doodle  | longitude         |            | Double        | 작성 위치의 경도               |
| Doodle  | wroteAt           |            | Timestamp     | 작성 위치기반의 작성일            |
| Mention | mentionedUserGuid | 40         | String        | 멘션된 사용자 고유 아이디          |
| Mention | mentionedAt       | 40         | Timestamp     | 멘션된 일시                  |
| Media   | type              |            | Enum          | Image, Video            |
| Media   | link              | 500        | String        | 미디어 링크                  |
| Media   | size              |            | Double        | 미디어 크기                  |
| Media   | length            |            | Int           | 미디어 재생시간                |
