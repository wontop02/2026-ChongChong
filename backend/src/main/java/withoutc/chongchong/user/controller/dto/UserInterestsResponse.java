package withoutc.chongchong.user.controller.dto;

import java.util.List;
import withoutc.chongchong.study.entity.StudyCategory;

public record UserInterestsResponse(
        List<StudyCategory> categories
) {
}
