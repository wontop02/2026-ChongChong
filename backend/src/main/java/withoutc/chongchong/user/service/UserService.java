package withoutc.chongchong.user.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import withoutc.chongchong.assignment.repository.AssignmentRepository;
import withoutc.chongchong.assignment.repository.AssignmentSubmissionRepository;
import withoutc.chongchong.comment.repository.CommentRepository;
import withoutc.chongchong.file.entity.FileMetadata;
import withoutc.chongchong.notice.repository.NoticeRepository;
import withoutc.chongchong.notification.service.NotificationService;
import withoutc.chongchong.study.entity.StudyCategory;
import withoutc.chongchong.study.entity.StudyMember;
import withoutc.chongchong.study.entity.StudyMemberRole;
import withoutc.chongchong.study.repository.StudyMemberRepository;
import withoutc.chongchong.user.controller.dto.UserInterestsRequest;
import withoutc.chongchong.user.controller.dto.UserInterestsResponse;
import withoutc.chongchong.user.controller.dto.UserProfileImageUpdateRequest;
import withoutc.chongchong.user.controller.dto.UserProfileNameUpdateRequest;
import withoutc.chongchong.user.controller.dto.UserProfileResponse;
import withoutc.chongchong.user.entity.User;
import withoutc.chongchong.user.entity.UserInterest;
import withoutc.chongchong.user.exception.UserErrorCode;
import withoutc.chongchong.user.exception.UserException;
import withoutc.chongchong.user.repository.UserInterestRepository;
import withoutc.chongchong.user.repository.UserRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final UserInterestRepository userInterestRepository;
    private final StudyMemberRepository studyMemberRepository;
    private final NotificationService notificationService;
    private final NoticeRepository noticeRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository assignmentSubmissionRepository;
    private final CommentRepository commentRepository;
    private final UserProfileImageUrlResolver profileImageUrlResolver;
    private final UserProfileImageService profileImageService;

    @Transactional
    public void withdraw(Long userId) {
        User user = userRepository.getByIdForUpdateOrThrow(userId);
        if (studyMemberRepository.existsByUserIdAndRole(userId, StudyMemberRole.LEADER)) {
            throw new UserException(UserErrorCode.STUDY_LEADER_WITHDRAWAL_BLOCKED);
        }

        noticeRepository.findAllByCommentAuthorUserIdForUpdate(userId);
        assignmentRepository.findAllAffectedByUserIdForUpdate(userId);
        assignmentSubmissionRepository.findAllByUserIdForUpdate(userId);
        commentRepository.deleteAllForUserSubmissions(userId);
        notificationService.deleteNotificationsForUser(userId);
        userRepository.delete(user);
    }

    public UserInterestsResponse getMyInterests(Long userId) {
        userRepository.getByIdOrThrow(userId);
        return new UserInterestsResponse(userInterestRepository.findCategoriesByUserId(userId));
    }

    @Transactional
    public UserInterestsResponse replaceMyInterests(Long userId, UserInterestsRequest request) {
        User user = userRepository.getByIdForUpdateOrThrow(userId);

        userInterestRepository.deleteAllByUserId(userId);
        userInterestRepository.flush();

        List<StudyCategory> categories = request.categories().stream().distinct().toList();
        List<UserInterest> interests = categories.stream()
                .map(category -> UserInterest.create(user, category))
                .toList();
        userInterestRepository.saveAll(interests);

        return new UserInterestsResponse(categories);
    }

    public UserProfileResponse getMyProfile(Long userId) {
        User user = userRepository.getByIdOrThrow(userId);
        String profileImageUrl = profileImageUrlResolver.resolve(user);
        return UserProfileResponse.from(user.getName(), profileImageUrl);
    }

    @Transactional
    public UserProfileResponse updateMyProfileName(Long userId, UserProfileNameUpdateRequest request) {
        User user = userRepository.getByIdForUpdateOrThrow(userId);
        String newName = request.name();
        user.updateName(newName);
        List<StudyMember> studyMembers = studyMemberRepository.findAllByUserId(userId);
        studyMembers.forEach(studyMember -> studyMember.syncNameFromUser(newName));

        String profileImageUrl = profileImageUrlResolver.resolve(user);
        return UserProfileResponse.from(user.getName(), profileImageUrl);
    }

    @Transactional
    public UserProfileResponse updateMyProfileImage(Long userId, UserProfileImageUpdateRequest request) {
        User user = userRepository.getByIdForUpdateOrThrow(userId);
        FileMetadata file = profileImageService.prepareForUpdate(user, request.fileId());
        user.changeProfileImage(file);

        String profileImageUrl = profileImageUrlResolver.resolve(user);
        return UserProfileResponse.from(user.getName(), profileImageUrl);
    }

    @Transactional
    public void resetMyProfileImage(Long userId) {
        User user = userRepository.getByIdForUpdateOrThrow(userId);
        profileImageService.prepareForReset(user);
        user.resetProfileImage();
    }
}
