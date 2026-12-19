package nova.mjs.domain.thingo.notice.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 공지 제목 번역 대상 언어. 앱과 AI_SEARCH가 같은 코드를 쓴다 (zh = 간체 중국어).
 */
@Getter
@RequiredArgsConstructor
public enum NoticeTranslationLanguage {

    EN("en"),
    JA("ja"),
    ZH("zh"),
    VI("vi");

    private final String code;

    public static List<String> codes() {
        return Arrays.stream(values())
                .map(NoticeTranslationLanguage::getCode)
                .toList();
    }

    /**
     * ko, 빈 값, 지원하지 않는 코드는 empty → 원문(한국어) 제목을 그대로 보여준다.
     */
    public static Optional<NoticeTranslationLanguage> fromCode(String code) {
        String normalizedCode = code == null ? "" : code.trim();
        return Arrays.stream(values())
                .filter(language -> language.code.equalsIgnoreCase(normalizedCode))
                .findFirst();
    }
}
