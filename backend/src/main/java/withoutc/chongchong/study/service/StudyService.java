package withoutc.chongchong.study.service;

import static withoutc.chongchong.study.entity.Study.MAX_STUDY_MEMBER_COUNT;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import withoutc.chongchong.assignment.entity.Assignment;
import withoutc.chongchong.assignment.repository.AssignmentRepository;
import withoutc.chongchong.assignment.repository.AssignmentSubmissionRepository;
import withoutc.chongchong.assignment.repository.projection.LeaderAssignmentSummaryProjection;
import withoutc.chongchong.comment.repository.CommentRepository;
import withoutc.chongchong.file.entity.FileMetadata;
import withoutc.chongchong.file.service.FileUrlGenerator;
import withoutc.chongchong.global.pagination.CursorPageRequest;
import withoutc.chongchong.global.pagination.CursorPageResponse;
import withoutc.chongchong.notice.entity.Notice;
import withoutc.chongchong.notice.repository.NoticeRepository;
import withoutc.chongchong.notice.repository.projection.LeaderNoticeSummaryProjection;
import withoutc.chongchong.notification.service.NotificationService;
import withoutc.chongchong.study.controller.dto.LeaderStudyDetailResponse.LeaderAssignmentSummaryListResponse;
import withoutc.chongchong.study.controller.dto.LeaderStudyDetailResponse.LeaderAssignmentSummaryResponse;
import withoutc.chongchong.study.controller.dto.LeaderStudyDetailResponse.LeaderNoticeSummaryListResponse;
import withoutc.chongchong.study.controller.dto.LeaderStudyDetailResponse.LeaderNoticeSummaryResponse;
import withoutc.chongchong.study.controller.dto.LeaderStudyDetailResponse;
import withoutc.chongchong.study.controller.dto.MemberStudyDetailResponse.MemberAssignmentSummaryListResponse;
import withoutc.chongchong.study.controller.dto.MemberStudyDetailResponse.MemberAssignmentSummaryResponse;
import withoutc.chongchong.study.controller.dto.MemberStudyDetailResponse.MemberNoticeSummaryListResponse;
import withoutc.chongchong.study.controller.dto.MemberStudyDetailResponse.MemberNoticeSummaryResponse;
import withoutc.chongchong.study.controller.dto.MemberStudyDetailResponse;
import withoutc.chongchong.study.controller.dto.MyStudyListResponse.MyStudyResponse;
import withoutc.chongchong.study.controller.dto.MyStudyListResponse;
import withoutc.chongchong.study.controller.dto.StudyCreateRequest;
import withoutc.chongchong.study.controller.dto.StudyCreateResponse;
import withoutc.chongchong.study.controller.dto.StudyDetailResponse;
import withoutc.chongchong.study.controller.dto.StudyInfoResponse;
import withoutc.chongchong.study.controller.dto.StudyInviteLinkResponse;
import withoutc.chongchong.study.controller.dto.StudyListResponse;
import withoutc.chongchong.study.controller.dto.StudyRecommendationResponse;
import withoutc.chongchong.study.controller.dto.StudySummaryResponse;
import withoutc.chongchong.study.controller.dto.StudyUpdateRequest;
import withoutc.chongchong.study.entity.Study;
import withoutc.chongchong.study.entity.StudyCategory;
import withoutc.chongchong.study.entity.StudyMember;
import withoutc.chongchong.study.entity.StudyMemberRole;
import withoutc.chongchong.study.exception.StudyErrorCode;
import withoutc.chongchong.study.exception.StudyException;
import withoutc.chongchong.study.exception.StudyMemberErrorCode;
import withoutc.chongchong.study.exception.StudyMemberException;
import withoutc.chongchong.study.repository.StudyMemberRepository;
import withoutc.chongchong.study.repository.StudyRepository;
import withoutc.chongchong.study.repository.projection.StudyMemberCountProjection;
import withoutc.chongchong.study.repository.projection.StudyRecommendationProjection;
import withoutc.chongchong.study.token.StudyInviteTokenProvider;
import withoutc.chongchong.user.entity.User;
import withoutc.chongchong.user.repository.UserInterestRepository;
import withoutc.chongchong.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyService {

    static final int MAX_JOINED_STUDY_COUNT = 50;
    private static final int LEADER_NOTICE_VISIBLE_DAYS = 7;

    // NOT IN 절이 빈 컬렉션으로 실행되는 것을 막기 위한 센티널. 실제 스터디 ID는 양수이므로 어떤 스터디도 제외하지 않는다.
    private static final long NON_EXISTENT_STUDY_ID = -1L;

    private final StudyRepository studyRepository;
    private final StudyImageService studyImageService;
    private final FileUrlGenerator fileUrlGenerator;

    private final UserRepository userRepository;
    private final UserInterestRepository userInterestRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final NoticeRepository noticeRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository assignmentSubmissionRepository;
    private final NotificationService notificationService;
    private final CommentRepository commentRepository;
    private final Clock clock;

    private final StudyInviteLinkGenerator studyInviteLinkGenerator;
    private final StudyInviteTokenProvider studyInviteTokenProvider;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public StudyCreateResponse createStudy(Long userId, StudyCreateRequest request) {
        User user = userRepository.getByIdForUpdateOrThrow(userId);
        validateStudyCountLimit(userId);

        FileMetadata file = studyImageService.prepareForCreate(userId, request.imageFileId());

        Study study = Study.create(request.name(), request.description(), request.isPublic(), request.category());
        study.changeImage(file);
        study = studyRepository.save(study);

        StudyMember studyMember = StudyMember.create(study, user, user.getName(), user.getProfileImageUrl(),
                StudyMemberRole.LEADER);

        studyMemberRepository.save(studyMember);

        return StudyCreateResponse.from(study);
    }

    @Transactional
    public void updateStudy(Long userId, Long studyId, StudyUpdateRequest request) {
        Study study = studyRepository.getByIdForUpdateOrThrow(studyId);

        StudyMember studyMember = studyMemberRepository.getByStudyIdAndUserIdOrThrow(studyId, userId);
        validateLeaderRole(studyMember);

        FileMetadata file = study.getImageFile();
        if (request.hasImageFileId()) {
            file = studyImageService.prepareForUpdate(userId, study, request.imageFileId());
        }

        study.update(request.name(), request.description(), request.isPublic());
        study.changeCategory(request.category());
        study.changeImage(file);
    }

    @Transactional
    public void deleteStudy(Long userId, Long studyId) {
        Study study = studyRepository.getByIdForDeleteOrThrow(studyId);

        StudyMember studyMember = studyMemberRepository.getByStudyIdAndUserIdOrThrow(studyId, userId);
        validateLeaderRole(studyMember);

        noticeRepository.findAllByStudyIdForUpdate(studyId);
        assignmentRepository.findAllByStudyIdForUpdate(studyId);
        assignmentSubmissionRepository.findAllByStudyIdForUpdate(studyId);
        entityManager.clear();
        commentRepository.deleteAllByStudyId(studyId);
        studyImageService.prepareForDelete(study);
        notificationService.deleteNotificationsForStudy(studyId);
        studyRepository.delete(study);
    }

    public StudyInfoResponse getStudyInfo(Long userId, Long studyId) {
        Study study = studyRepository.getByIdOrThrow(studyId);

        StudyMember studyMember = studyMemberRepository.getByStudyIdAndUserIdOrThrow(studyId, userId);

        FileMetadata imageFile = study.getImageFile();
        String imageUrl = null;
        if (imageFile != null) {
            imageUrl = fileUrlGenerator.generateImageUrl(imageFile.getObjectKey(), imageFile.getContentType());
        }

        return new StudyInfoResponse(study.getName(), study.getDescription(), studyMember.getRole(),
                studyMember.getName(), study.isPublic(), imageUrl);
    }

    public StudyDetailResponse getStudyDetail(Long userId, Long studyId) {
        Study study = studyRepository.getByIdOrThrow(studyId);

        StudyMember studyMember = studyMemberRepository.getByStudyIdAndUserIdOrThrow(studyId, userId);
        if (studyMember.getRole() == StudyMemberRole.LEADER) {
            return makeLeaderStudyDetailResponse(study);
        }

        return makeMemberStudyDetailResponse(study, studyMember);
    }

    public MyStudyListResponse getMyStudies(Long userId) {
        List<StudyMember> studyMembers = studyMemberRepository.findAllByUserIdOrderByCreatedAtDesc(userId);

        LocalDateTime noticeCreatedAfter = LocalDateTime.now(clock).minusDays(LEADER_NOTICE_VISIBLE_DAYS);
        List<MyStudyResponse> responses = new ArrayList<>();
        for (StudyMember studyMember : studyMembers) {
            Study study = studyMember.getStudy();
            String imageUrl = getImageUrl(study);

            int memberCount = studyMemberRepository.countByStudyId(study.getId());
            int noticeCount = unReadNoticeCount(studyMember, study.getId(), noticeCreatedAfter);
            int assignmentCount = unFinishedAssignmentCount(studyMember, study.getId());

            responses.add(MyStudyResponse.from(study, studyMember.getRole(), memberCount, noticeCount, assignmentCount,
                    imageUrl));
        }

        return new MyStudyListResponse(responses.size(), responses);
    }

    public StudyListResponse getPublicStudies(Long userId, String keyword, Long cursor, int size) {
        CursorPageRequest pageRequest = CursorPageRequest.of(cursor, size);
        userRepository.getByIdOrThrow(userId);

        Pageable pageable = PageRequest.of(0, pageRequest.fetchSize());

        LocalDateTime cursorCreatedAt = null;
        if (pageRequest.cursor() != null) {
            Study cursorStudy = studyRepository.getByIdOrThrow(pageRequest.cursor());
            cursorCreatedAt = cursorStudy.getCreatedAt();
        }

        List<Study> studies;

        if (keyword == null) {
            studies = studyRepository.findByCursor(
                    pageRequest.cursor(), cursorCreatedAt, MAX_STUDY_MEMBER_COUNT, pageable);
        } else {
            studies = studyRepository.searchByNameAndCursor(
                    keyword, pageRequest.cursor(), cursorCreatedAt, MAX_STUDY_MEMBER_COUNT, pageable);
        }

        CursorPageResponse<Study> studyPage = CursorPageResponse.of(studies, pageRequest, Study::getId);
        List<StudySummaryResponse> studySummaries = createStudySummaries(studyPage.content());

        return new StudyListResponse(studyPage.nextCursor(), studyPage.hasNext(), studySummaries);
    }

    public StudyRecommendationResponse getRecommendedStudies(Long userId, int size) {
        userRepository.getByIdOrThrow(userId);

        List<Long> myStudyIds = studyMemberRepository.findStudyIdsByUserId(userId);
        List<Long> recommendedStudyIds = findCoMembershipStudyIds(userId, myStudyIds, size);

        if (recommendedStudyIds.size() < size) {
            addInterestBasedStudies(userId, myStudyIds, recommendedStudyIds, size);
        }
        if (recommendedStudyIds.size() < size) {
            backfillWithPopularStudies(myStudyIds, recommendedStudyIds, size);
        }

        List<StudySummaryResponse> studies = createStudySummariesByIds(recommendedStudyIds);
        return new StudyRecommendationResponse(studies);
    }

    // 사용자의 관심사와 카테고리가 겹치는 공개 스터디로 채운다. 가입 스터디·동료가 없는 신규 사용자의 개인화 지점이다.
    private void addInterestBasedStudies(
            Long userId, List<Long> myStudyIds, List<Long> recommendedStudyIds, int size) {
        List<StudyCategory> interests = userInterestRepository.findCategoriesByUserId(userId);
        if (interests.isEmpty()) {
            return;
        }
        int remaining = size - recommendedStudyIds.size();

        List<Long> excludedStudyIds = new ArrayList<>(myStudyIds);
        excludedStudyIds.addAll(recommendedStudyIds);
        excludedStudyIds.add(NON_EXISTENT_STUDY_ID);

        List<Long> interestStudyIds = studyRepository.findPublicStudyIdsByCategories(
                interests, excludedStudyIds, MAX_STUDY_MEMBER_COUNT, PageRequest.of(0, remaining));
        recommendedStudyIds.addAll(interestStudyIds);
    }

    // 나와 같은 스터디에 속한 동료(peer)들이 가입한 공개 스터디를, 겹치는 동료 수가 많은 순으로 추천한다.
    private List<Long> findCoMembershipStudyIds(Long userId, List<Long> myStudyIds, int size) {
        if (myStudyIds.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> peerIds = studyMemberRepository.findPeerUserIds(myStudyIds, userId);
        if (peerIds.isEmpty()) {
            return new ArrayList<>();
        }
        List<StudyRecommendationProjection> recommendations = studyRepository.findRecommendations(
                peerIds, myStudyIds, MAX_STUDY_MEMBER_COUNT, PageRequest.of(0, size));

        List<Long> studyIds = new ArrayList<>();
        for (StudyRecommendationProjection recommendation : recommendations) {
            studyIds.add(recommendation.studyId());
        }
        return studyIds;
    }

    // 추천 결과가 요청한 size보다 적으면(신규 사용자·동료 없음 포함) 인기순 공개 스터디로 채운다.
    private void backfillWithPopularStudies(List<Long> myStudyIds, List<Long> recommendedStudyIds, int size) {
        int remaining = size - recommendedStudyIds.size();

        List<Long> excludedStudyIds = new ArrayList<>(myStudyIds);
        excludedStudyIds.addAll(recommendedStudyIds);
        excludedStudyIds.add(NON_EXISTENT_STUDY_ID);

        List<Long> popularStudyIds = studyRepository.findPopularPublicStudyIds(
                excludedStudyIds, MAX_STUDY_MEMBER_COUNT, PageRequest.of(0, remaining));
        recommendedStudyIds.addAll(popularStudyIds);
    }

    private List<StudySummaryResponse> createStudySummariesByIds(List<Long> studyIds) {
        if (studyIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Study> studyById = studyRepository.findAllById(studyIds).stream()
                .collect(Collectors.toMap(Study::getId, Function.identity()));
        Map<Long, Integer> memberCountById = new HashMap<>();
        for (StudyMemberCountProjection memberCount : studyMemberRepository.countByStudyIds(studyIds)) {
            memberCountById.put(memberCount.studyId(), memberCount.count().intValue());
        }

        List<StudySummaryResponse> response = new ArrayList<>();
        for (Long studyId : studyIds) {
            Study study = studyById.get(studyId);
            if (study == null) {
                continue;
            }
            int memberCount = memberCountById.getOrDefault(studyId, 0);
            response.add(createStudySummary(study, memberCount));
        }
        return response;
    }

    public StudySummaryResponse getStudyJoinInfo(Long userId, Long studyId, String token) {
        userRepository.getByIdOrThrow(userId);
        Long resolvedStudyId = resolveStudyIdForJoinInfo(studyId, token);
        Study study = studyRepository.getByIdOrThrow(resolvedStudyId);
        if (!study.isPublic() && token == null) {
            throw new StudyException(StudyErrorCode.STUDY_NOT_PUBLIC);
        }

        int memberCount = studyMemberRepository.countByStudyId(resolvedStudyId);

        return createStudySummary(study, memberCount);
    }

    public StudyInviteLinkResponse getInviteLink(Long userId, Long studyId) {
        studyRepository.getByIdOrThrow(studyId);

        studyMemberRepository.getByStudyIdAndUserIdOrThrow(studyId, userId);

        return new StudyInviteLinkResponse(studyInviteLinkGenerator.generate(studyId));
    }

    private Long resolveStudyIdForJoinInfo(Long studyId, String token) {
        if (token == null) {
            if (studyId == null) {
                throw new StudyException(StudyErrorCode.INVALID_STUDY_ID);
            }
            return studyId;
        }

        Long invitedStudyId = studyInviteTokenProvider.verifyAndExtractStudyId(token);
        if (studyId != null && !studyId.equals(invitedStudyId)) {
            throw new StudyException(StudyErrorCode.INVALID_INVITE_TOKEN);
        }
        return invitedStudyId;
    }

    private List<StudySummaryResponse> createStudySummaries(List<Study> studies) {
        List<StudySummaryResponse> response = new ArrayList<>();
        for (Study study : studies) {
            int memberCount = studyMemberRepository.countByStudyId(study.getId());
            response.add(createStudySummary(study, memberCount));
        }
        return response;
    }

    private StudySummaryResponse createStudySummary(Study study, int memberCount) {
        String imageUrl = getImageUrl(study);

        return new StudySummaryResponse(study.getId(), study.getName(), study.getDescription(), imageUrl, memberCount);
    }

    private void validateStudyCountLimit(Long userId) {
        if (studyMemberRepository.countByUserId(userId) >= MAX_JOINED_STUDY_COUNT) {
            throw new StudyMemberException(StudyMemberErrorCode.JOINED_STUDY_LIMIT_EXCEEDED);
        }
    }

    private void validateLeaderRole(StudyMember studyMember) {
        if (studyMember.getRole() != StudyMemberRole.LEADER) {
            throw new StudyMemberException(StudyMemberErrorCode.NOT_STUDY_LEADER);
        }
    }

    private LeaderStudyDetailResponse makeLeaderStudyDetailResponse(Study study) {
        List<LeaderNoticeSummaryProjection> noticeProjections = noticeRepository.findIncompleteNoticeSummariesByStudyId(
                study.getId(), LocalDateTime.now(clock).minusDays(LEADER_NOTICE_VISIBLE_DAYS));
        List<LeaderAssignmentSummaryProjection> assignmentProjections = assignmentRepository.findIncompleteAssignmentSummariesByStudyId(
                study.getId());

        List<LeaderNoticeSummaryResponse> noticeResponses = new ArrayList<>();
        List<LeaderAssignmentSummaryResponse> assignmentResponses = new ArrayList<>();

        for (LeaderNoticeSummaryProjection projection : noticeProjections) {
            LeaderNoticeSummaryResponse response = new LeaderNoticeSummaryResponse(
                    projection.id(),
                    projection.title(),
                    (int) projection.memberCount(),
                    (int) projection.completeCount());
            noticeResponses.add(response);
        }

        for (LeaderAssignmentSummaryProjection projection : assignmentProjections) {
            LeaderAssignmentSummaryResponse response = new LeaderAssignmentSummaryResponse(
                    projection.id(),
                    projection.title(),
                    (int) projection.memberCount(),
                    (int) projection.completeCount());
            assignmentResponses.add(response);
        }

        return new LeaderStudyDetailResponse(LeaderNoticeSummaryListResponse.from(noticeResponses),
                LeaderAssignmentSummaryListResponse.from(assignmentResponses));
    }

    private MemberStudyDetailResponse makeMemberStudyDetailResponse(Study study, StudyMember studyMember) {
        List<Notice> notices = noticeRepository.findIncompleteNoticesByStudyIdAndMemberId(study.getId(),
                studyMember.getId());
        List<Assignment> assignments = assignmentRepository.findIncompleteAssignmentsByStudyIdAndMemberId(study.getId(),
                studyMember.getId());

        int totalCount = notices.size() + assignments.size();

        List<MemberNoticeSummaryResponse> noticeResponses = notices.stream()
                .map(notice -> new MemberNoticeSummaryResponse(notice.getId(), notice.getTitle()))
                .toList();

        List<MemberAssignmentSummaryResponse> assignmentResponses = assignments.stream()
                .map(assignment -> new MemberAssignmentSummaryResponse(assignment.getId(), assignment.getTitle()))
                .toList();

        return new MemberStudyDetailResponse(totalCount, MemberNoticeSummaryListResponse.from(noticeResponses),
                MemberAssignmentSummaryListResponse.from(assignmentResponses));
    }

    private int unReadNoticeCount(StudyMember studyMember, Long studyId, LocalDateTime noticeCreatedAfter) {
        if (studyMember.getRole() == StudyMemberRole.LEADER) {
            return (int) noticeRepository.countIncompleteNoticeByStudyId(studyId, noticeCreatedAfter);
        }
        return (int) noticeRepository.countIncompleteNoticeByStudyIdAndMemberId(studyId, studyMember.getId());
    }

    private int unFinishedAssignmentCount(StudyMember studyMember, Long studyId) {
        if (studyMember.getRole() == StudyMemberRole.LEADER) {
            return (int) assignmentRepository.countIncompleteAssignmentByStudyId(studyId);
        }
        return (int) assignmentRepository.countIncompleteAssignmentByStudyIdAndMemberId(studyId, studyMember.getId());
    }

    private String getImageUrl(Study study) {
        FileMetadata imageFile = study.getImageFile();

        String imageUrl = null;
        if (imageFile != null) {
            imageUrl = fileUrlGenerator.generateImageUrl(imageFile.getObjectKey(), imageFile.getContentType());
        }
        return imageUrl;
    }
}
