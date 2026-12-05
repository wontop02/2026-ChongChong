package withoutc.chongchong.study;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import withoutc.chongchong.study.controller.dto.StudyRecommendationResponse;
import withoutc.chongchong.study.entity.Study;
import withoutc.chongchong.study.entity.StudyMember;
import withoutc.chongchong.study.entity.StudyMemberRole;
import withoutc.chongchong.study.repository.StudyMemberRepository;
import withoutc.chongchong.study.repository.StudyRepository;
import withoutc.chongchong.study.service.StudyService;
import withoutc.chongchong.support.TestDatabaseCleaner;
import withoutc.chongchong.support.TestS3PresignerConfiguration;
import withoutc.chongchong.user.entity.User;
import withoutc.chongchong.user.repository.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestS3PresignerConfiguration.class)
class StudyRecommendationQueryCountTest {

    private static final int RECOMMENDATION_SIZE = 10;

    @Autowired
    private StudyService studyService;
    @Autowired
    private StudyRepository studyRepository;
    @Autowired
    private StudyMemberRepository studyMemberRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TestDatabaseCleaner databaseCleaner;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void cleanDatabase() {
        databaseCleaner.clean();
    }

    @Test
    @DisplayName("추천 10개 응답 시 스터디 인원 수 조회가 N+1을 일으키지 않는다")
    void recommendationDoesNotCauseMemberCountNPlusOne() {
        User viewer = userRepository.saveAndFlush(User.create("조회 사용자", null));
        // 이미지 없는 공개 스터디 12개(각 1명) 준비. viewer는 가입 스터디·관심사가 없어 인기순으로 10개가 추천된다.
        for (int i = 0; i < 12; i++) {
            Study study = studyRepository.saveAndFlush(Study.create("스터디" + i, null, true));
            User leader = userRepository.saveAndFlush(User.create("리더" + i, null));
            studyMemberRepository.saveAndFlush(
                    StudyMember.create(study, leader, leader.getName(), null, StudyMemberRole.LEADER));
        }

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        StudyRecommendationResponse response = studyService.getRecommendedStudies(viewer.getId(), RECOMMENDATION_SIZE);

        long queryCount = statistics.getPrepareStatementCount();

        // 시간 측정: 워밍업 후 여러 번 평균. (H2 인메모리라 절대값은 작고 노이즈가 있어 참고용)
        for (int i = 0; i < 10; i++) {
            studyService.getRecommendedStudies(viewer.getId(), RECOMMENDATION_SIZE);
        }
        int iterations = 100;
        long startNanos = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            studyService.getRecommendedStudies(viewer.getId(), RECOMMENDATION_SIZE);
        }
        double avgMillis = (System.nanoTime() - startNanos) / 1_000_000.0 / iterations;

        System.out.printf(
                "=== RECOMMENDATION_MEASURE size=%d results=%d queries=%d avgMillis=%.4f%n",
                RECOMMENDATION_SIZE, response.studies().size(), queryCount, avgMillis);

        assertThat(response.studies()).hasSize(RECOMMENDATION_SIZE);
        assertThat(queryCount)
                .as("추천 쿼리 수는 결과 개수에 비례하면 안 된다(N+1이면 10개 응답에서 15회 이상)")
                .isLessThanOrEqualTo(7);
    }
}
