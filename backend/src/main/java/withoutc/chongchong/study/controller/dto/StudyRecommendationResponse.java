package withoutc.chongchong.study.controller.dto;

import java.util.List;

public record StudyRecommendationResponse(
        List<StudySummaryResponse> studies
) {
}
