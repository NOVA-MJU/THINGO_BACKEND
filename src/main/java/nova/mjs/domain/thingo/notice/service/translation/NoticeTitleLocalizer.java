package nova.mjs.domain.thingo.notice.service.translation;

import lombok.RequiredArgsConstructor;
import nova.mjs.domain.thingo.notice.entity.Notice;
import nova.mjs.domain.thingo.notice.entity.NoticeTranslationLanguage;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository.TranslatedTitleView;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 목록 응답용 번역 제목 조회.
 * lang이 번역 대상 언어(en/ja/zh/vi)일 때만 한 번의 쿼리로 가져오고, 그 외(ko·빈 값·미지원)는 빈 맵을 돌려준다.
 */
@Component
@RequiredArgsConstructor
public class NoticeTitleLocalizer {

    private final NoticeTranslationRepository noticeTranslationRepository;

    public Map<Long, String> translatedTitlesByNoticeId(List<Notice> notices, String lang) {
        if (notices.isEmpty()) {
            return Map.of();
        }
        return NoticeTranslationLanguage.fromCode(lang)
                .map(language -> noticeTranslationRepository
                        .findTitlesByNoticeIdsAndLang(notices.stream().map(Notice::getId).toList(), language.getCode())
                        .stream()
                        .collect(Collectors.toMap(TranslatedTitleView::getNoticeId, TranslatedTitleView::getTitle)))
                .orElse(Map.of());
    }
}
