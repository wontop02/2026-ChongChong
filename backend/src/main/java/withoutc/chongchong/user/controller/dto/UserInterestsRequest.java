package withoutc.chongchong.user.controller.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import withoutc.chongchong.study.entity.StudyCategory;

public record UserInterestsRequest(
        @NotNull(message = "관심사 목록은 필수입니다.")
        List<StudyCategory> categories
) {
}
