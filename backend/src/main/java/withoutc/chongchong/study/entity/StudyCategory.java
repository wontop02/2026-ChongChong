package withoutc.chongchong.study.entity;

/**
 * 스터디 분류이자 사용자 관심사. 스터디와 사용자가 같은 목록을 공유해 관심사 기반 추천에 사용한다.
 * IT에 치우치지 않도록 생활·취미 영역을 포함한다.
 */
public enum StudyCategory {
    LANGUAGE,       // 어학
    READING,        // 독서
    EXERCISE,       // 운동·건강
    IT,             // 코딩·IT
    CERTIFICATION,  // 자격증·시험
    CAREER,         // 취업·이직
    FINANCE,        // 재테크·경제
    SELF_DEV,       // 자기계발
    HOBBY,          // 취미·예술
    WRITING,        // 글쓰기
    COOKING,        // 요리
    ETC             // 기타
}
