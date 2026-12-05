package withoutc.chongchong.user.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import withoutc.chongchong.study.entity.StudyCategory;
import withoutc.chongchong.user.entity.UserInterest;

@Repository
public interface UserInterestRepository extends JpaRepository<UserInterest, Long> {

    @Query("SELECT interest.category FROM UserInterest interest WHERE interest.user.id = :userId ORDER BY interest.id")
    List<StudyCategory> findCategoriesByUserId(@Param("userId") Long userId);

    void deleteAllByUserId(Long userId);
}
