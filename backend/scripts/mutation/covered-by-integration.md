# 통합 테스트가 이미 검증하는 변이

PIT는 속도 때문에 DB·스프링을 띄우는 통합 테스트(`@Tag("integration")`)를 빼고 잰다.
그래서 통합 테스트가 이미 검증하는 코드도 "실행 안 됨"으로 보일 수 있다.
AI는 이런 변이를 단위 테스트로 **중복해서 쓰지 말고** 여기에 기록한다.

기록은 주장일 뿐이므로, 통합 테스트까지 포함한 PIT로 정말 잡히는지 확인해서 "확인" 칸을 채운다. (PR CI가 아니라 로컬에서 필요할 때)

```bash
cd backend
./gradlew pitest -PpitWithIntegration \
  -PpitTargets='<대상 클래스>,<대상 클래스>$*' \
  -PpitTests='<표에 적힌 통합 테스트>,<그 클래스의 단위 테스트>'
```

| 위치 | 변이 | 이미 검증하는 테스트 | 확인 | 확인 방법 |
|---|---|---|---|---|
| auth.service.AuthTokenService:49 `issue()` | 반환값을 null로 | `AuthTokenServiceTest` "기존 사용자에게 Access Token과 Refresh Token을 발급하고 인증 세션을 저장한다" | ✅ 잡힘 | 통합 포함 PIT (11-17): `AuthTokenServiceTest`가 잡음 |
| auth.service.AuthTokenService:83 `createTokenPair()` | 반환값을 null로 | 위와 같음 | ✅ 잡힘 | 통합 포함 PIT (11-17): `AuthTokenServiceTest`가 잡음 |
| auth.service.AuthTokenService:64 `rotate()` | 세션 토큰 교체 호출 삭제 | `AuthTokenServiceRefreshTest` "회전이 끝난 이전 Refresh Token은 다시 사용할 수 없다" | ✅ 잡힘 | 통합 포함 PIT (11-17): `AuthTokenServiceRefreshTest`가 잡음 |
| auth.service.AuthTokenService:66 `rotate()` | 반환값을 null로 | `AuthTokenServiceRefreshTest` "유효한 Refresh Token을 새 Access Token과 Refresh Token으로 회전한다" | ✅ 잡힘 | 통합 포함 PIT (11-17): `AuthTokenServiceRefreshTest`가 잡음 |
| comment.service.CommentService:119 `update()` | 수정 권한 검사 삭제 | `AssignmentCommentApiTest` "과제·제출물 댓글 CRUD와 대상별 알림·위치 조회 및 작성자·리더 권한을 적용한다" | ✅ 잡힘 | 통합 포함 PIT (11-17): `AssignmentCommentApiTest`가 잡음 |
| comment.service.CommentService:120 `update()` | 댓글 수정 호출 삭제 | 위와 같음 | ✅ 잡힘 | 통합 포함 PIT (11-17): `AssignmentCommentApiTest`가 잡음 |
| comment.service.CommentService:131 `delete()` | 삭제 권한 검사 삭제 | 위와 같음 | ✅ 잡힘 | 통합 포함 PIT (11-17): `AssignmentCommentApiTest`가 잡음 |
| comment.service.CommentService:132 `delete()` | 댓글 삭제 호출 삭제 | 위와 같음 | ✅ 잡힘 | 통합 포함 PIT (11-17): `AssignmentCommentApiTest`가 잡음 |
| study.service.StudyService:105 `createStudy()` | 이미지 지정 호출 삭제 | `StudyImageAcceptanceTest` "업로드 완료 이미지 ID로 스터디를 생성하고 기본 정보와 목록에서 이미지를 조회한다" | | |
| study.service.StudyService:113 `createStudy()` | 반환값을 null로 | `StudyAcceptanceTest` "스터디 생성 요청을 보내면 201과 studyId를 반환하고 생성자를 리더로 등록한다" | | |
| study.service.StudyService:156,160 `getStudyInfo()` | 이미지 유무 조건 반전, 반환값을 null로 | `StudyAcceptanceTest` "스터디 정보 조회 요청을 보내면 스터디명·설명과 내 역할·이름을 반환한다", "스터디 기본 정보에 현재 이미지의 서명된 조회 URL을 반환한다" | | |
| study.service.StudyService:168,169,172 `getStudyDetail()` | 리더 조건 반전, 반환값을 null로 | `StudyAcceptanceTest` "리더가 스터디 상세 조회를 요청하면 공지·과제별 대상자 수와 완료 수를 반환한다", "멤버가 스터디 상세 조회를 요청하면 공지·과제 목록과 전체 개수를 반환한다" | | |
| study.service.StudyService:202,209,220 `getPublicStudies()` | 커서·검색어 조건 반전, 반환값을 null로 | `StudyAcceptanceTest` "공개 스터디 목록을 최신순으로 조회하고 응답 커서로 다음 페이지를 조회한다", "공개 스터디를 이름 부분 일치로 검색하고 최신순 커서로 다음 페이지를 조회한다" | | |
| study.service.StudyService:229,230,234 `getRecommendedStudies()` | 보충 조건 경계·반전, 보충 호출 삭제, 반환값을 null로 | `StudyAcceptanceTest` "함께 가입한 동료가 많은 공개 스터디를 우선 추천하고 내 스터디와 비공개 스터디는 제외한다", "가입한 스터디가 없는 사용자에게는 인원이 많은 공개 스터디를 인기순으로 추천한다" | | |
| study.service.StudyService:239,240,243,253 `findCoMembershipStudyIds()` | 빈 조건 반전, 빈 목록 반환 | 위와 같음 | | |
| study.service.StudyService:258 `backfillWithPopularStudies()` | 남은 개수 뺄셈을 덧셈으로 | `StudyAcceptanceTest` "가입한 스터디가 없는 사용자에게는 인원이 많은 공개 스터디를 인기순으로 추천한다" | | |
| study.service.StudyService:270,279,285 `createStudySummariesByIds()` | 빈 목록·누락 스터디 조건 반전, 빈 목록 반환 | 추천 인수 테스트 두 건 (위와 같음) | | |
| study.service.StudyService:306 `getInviteLink()` | 반환값을 null로 | `StudyAcceptanceTest` "스터디 초대 링크 조회 요청을 보내면 초대 링크를 반환한다" | | |
| study.service.StudyService:330 `createStudySummaries()` | 빈 목록 반환 | `StudyAcceptanceTest` "공개 스터디 목록을 최신순으로 조회하고 응답 커서로 다음 페이지를 조회한다" | | |
| study.service.StudyService:378 `makeLeaderStudyDetailResponse()` | 반환값을 null로 | `StudyAcceptanceTest` "리더가 스터디 상세 조회를 요청하면 공지·과제별 대상자 수와 완료 수를 반환한다" | | |
| study.service.StudyService:388,391,395,398 `makeMemberStudyDetailResponse()` | 개수 덧셈을 뺄셈으로, 람다·반환값을 null로 | `StudyAcceptanceTest` "멤버가 스터디 상세 조회를 요청하면 공지·과제 목록과 전체 개수를 반환한다" | | |
