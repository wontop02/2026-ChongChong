-- 스터디 분류(카테고리). 관심사 기반 추천에 사용한다.
-- 기존 스터디는 카테고리가 없으므로 nullable로 추가한다.

ALTER TABLE studies
    ADD COLUMN category VARCHAR(255);

ALTER TABLE studies
    ADD CONSTRAINT studies_category_check
        CHECK (category IN (
            'LANGUAGE', 'READING', 'EXERCISE', 'IT', 'CERTIFICATION', 'CAREER',
            'FINANCE', 'SELF_DEV', 'HOBBY', 'WRITING', 'COOKING', 'ETC'
        ));
