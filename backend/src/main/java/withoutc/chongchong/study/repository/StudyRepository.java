package withoutc.chongchong.study.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import withoutc.chongchong.study.entity.Study;
import withoutc.chongchong.study.entity.StudyCategory;
import withoutc.chongchong.study.exception.StudyErrorCode;
import withoutc.chongchong.study.exception.StudyException;
import withoutc.chongchong.study.repository.projection.StudyRecommendationProjection;

@Repository
public interface StudyRepository extends JpaRepository<Study, Long> {
    default Study getByIdOrThrow(Long studyId) {
        return findById(studyId).orElseThrow(() -> new StudyException(StudyErrorCode.STUDY_NOT_FOUND));
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT study
            FROM Study study
            WHERE study.id = :studyId
            """
    )
    Optional<Study> findByIdForUpdate(@Param("studyId") Long studyId);

    default Study getByIdForUpdateOrThrow(Long studyId) {
        return findByIdForUpdate(studyId).orElseThrow(() -> new StudyException(StudyErrorCode.STUDY_NOT_FOUND));
    }

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT study FROM Study study WHERE study.id = :studyId")
    Optional<Study> findByIdForShare(@Param("studyId") Long studyId);

    default Study getByIdForShareOrThrow(Long studyId) {
        return findByIdForShare(studyId).orElseThrow(() -> new StudyException(StudyErrorCode.STUDY_NOT_FOUND));
    }

    @Query(value = "SELECT * FROM studies WHERE id = :studyId FOR UPDATE", nativeQuery = true)
    Optional<Study> findByIdForDelete(@Param("studyId") Long studyId);

    default Study getByIdForDeleteOrThrow(Long studyId) {
        return findByIdForDelete(studyId).orElseThrow(() -> new StudyException(StudyErrorCode.STUDY_NOT_FOUND));
    }

    @Query("""
            SELECT s
            FROM Study s
            WHERE s.isPublic = true
              AND (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = s.id) < :maxMemberCount
              AND (:cursor IS NULL
                   OR s.createdAt < :cursorCreatedAt
                   OR (s.createdAt = :cursorCreatedAt AND s.id < :cursor))
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Study> findByCursor(
            @Param("cursor") Long cursor,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("maxMemberCount") int maxMemberCount,
            Pageable pageable
    );

    @Query("""
            SELECT s
            FROM Study s
            WHERE s.isPublic = true
              AND LOCATE(LOWER(:keyword), LOWER(s.name)) > 0
              AND (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = s.id) < :maxMemberCount
              AND (:cursor IS NULL
                   OR s.createdAt < :cursorCreatedAt
                   OR (s.createdAt = :cursorCreatedAt AND s.id < :cursor))
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Study> searchByNameAndCursor(
            @Param("keyword") String keyword,
            @Param("cursor") Long cursor,
            @Param("cursorCreatedAt") LocalDateTime cursorCreatedAt,
            @Param("maxMemberCount") int maxMemberCount,
            Pageable pageable
    );

    @Query("""
            SELECT new withoutc.chongchong.study.repository.projection.StudyRecommendationProjection(
                candidate.study.id, COUNT(candidate.user.id))
            FROM StudyMember candidate
            WHERE candidate.study.isPublic = true
              AND candidate.user.id IN :peerIds
              AND candidate.study.id NOT IN :excludedStudyIds
            GROUP BY candidate.study.id
            HAVING (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = candidate.study.id)
                   < :maxMemberCount
            ORDER BY COUNT(candidate.user.id) DESC, candidate.study.id DESC
            """)
    List<StudyRecommendationProjection> findRecommendations(
            @Param("peerIds") Collection<Long> peerIds,
            @Param("excludedStudyIds") Collection<Long> excludedStudyIds,
            @Param("maxMemberCount") int maxMemberCount,
            Pageable pageable
    );

    @Query("""
            SELECT s.id
            FROM Study s
            WHERE s.isPublic = true
              AND s.id NOT IN :excludedStudyIds
              AND (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = s.id) < :maxMemberCount
            ORDER BY (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = s.id) DESC, s.id DESC
            """)
    List<Long> findPopularPublicStudyIds(
            @Param("excludedStudyIds") Collection<Long> excludedStudyIds,
            @Param("maxMemberCount") int maxMemberCount,
            Pageable pageable
    );

    @Query("""
            SELECT s.id
            FROM Study s
            WHERE s.isPublic = true
              AND s.category IN :categories
              AND s.id NOT IN :excludedStudyIds
              AND (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = s.id) < :maxMemberCount
            ORDER BY (SELECT COUNT(member) FROM StudyMember member WHERE member.study.id = s.id) DESC, s.id DESC
            """)
    List<Long> findPublicStudyIdsByCategories(
            @Param("categories") Collection<StudyCategory> categories,
            @Param("excludedStudyIds") Collection<Long> excludedStudyIds,
            @Param("maxMemberCount") int maxMemberCount,
            Pageable pageable
    );
}
