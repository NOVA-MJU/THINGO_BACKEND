package nova.mjs.domain.thingo.notice.service.translation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nova.mjs.domain.thingo.notice.entity.Notice;
import nova.mjs.domain.thingo.notice.entity.NoticeTranslation;
import nova.mjs.domain.thingo.notice.entity.NoticeTranslationLanguage;
import nova.mjs.domain.thingo.notice.repository.NoticeRepository;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository;
import nova.mjs.domain.thingo.notice.service.translation.NoticeTranslationBatchPlanner.TranslationBatch;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * 최근 공지 중 번역이 빠진 제목을 AI_SEARCH로 번역해 저장한다 (공지 크롤링 직후 스케줄러에서 호출).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeTranslationService {

    private static final int RECENT_DAYS = 30;
    private static final int MAX_TITLES_PER_RUN = 200;
    // AI_SEARCH의 Gemini 호출 상한이 10초라 4개 언어 출력이 그 안에 끝나는 크기로 둔다
    private static final int TITLES_PER_REQUEST = 10;
    private static final int MAX_TITLE_LENGTH = 1000;

    private final NoticeRepository noticeRepository;
    private final NoticeTranslationRepository noticeTranslationRepository;
    private final AiSearchTranslationClient aiSearchTranslationClient;

    @Value("${thingo.translation.enabled:true}")
    private boolean enabled;

    /**
     * AI_SEARCH 호출이 실패하면 예외를 그대로 던져 이번 실행을 멈춘다.
     * 이미 저장된 배치는 유지되고 남은 공지는 다음 크롤링 때 다시 대상이 된다.
     */
    public void translatePendingTitles() {
        if (!enabled) {
            return;
        }

        List<String> targetLanguages = NoticeTranslationLanguage.codes();
        List<Notice> candidateNotices = noticeRepository.findRecentNoticesMissingTranslations(
                LocalDateTime.now().minusDays(RECENT_DAYS),
                targetLanguages,
                targetLanguages.size(),
                PageRequest.of(0, MAX_TITLES_PER_RUN)
        );
        if (candidateNotices.isEmpty()) {
            return;
        }

        List<TranslationBatch> batches = NoticeTranslationBatchPlanner.plan(
                candidateNotices,
                existingLanguagesByNoticeId(candidateNotices),
                targetLanguages,
                TITLES_PER_REQUEST
        );
        int savedCount = batches.stream()
                .mapToInt(this::translateAndSave)
                .sum();

        log.info("[MJS][NOTICE][TRANSLATION] candidates={} requests={} saved={}",
                candidateNotices.size(), batches.size(), savedCount);
    }

    private Map<Long, Set<String>> existingLanguagesByNoticeId(List<Notice> notices) {
        List<Long> noticeIds = notices.stream().map(Notice::getId).toList();
        return noticeTranslationRepository.findTitlesByNoticeIds(noticeIds).stream()
                .collect(Collectors.groupingBy(
                        NoticeTranslationRepository.TranslatedTitleView::getNoticeId,
                        Collectors.mapping(NoticeTranslationRepository.TranslatedTitleView::getLang, Collectors.toSet())
                ));
    }

    private int translateAndSave(TranslationBatch batch) {
        List<String> titles = batch.notices().stream().map(Notice::getTitle).toList();
        List<Map<String, String>> translations = aiSearchTranslationClient.translate(titles, batch.languages());

        List<NoticeTranslation> newTranslations = IntStream.range(0, Math.min(batch.notices().size(), translations.size()))
                .boxed()
                .flatMap(position -> toEntities(batch.notices().get(position), translations.get(position), batch.languages()))
                .toList();
        noticeTranslationRepository.saveAll(newTranslations);
        return newTranslations.size();
    }

    private Stream<NoticeTranslation> toEntities(Notice notice, Map<String, String> translatedTitleByLanguage, List<String> languages) {
        if (translatedTitleByLanguage == null) {
            return Stream.empty();
        }
        return languages.stream()
                .filter(language -> isStorable(translatedTitleByLanguage.get(language)))
                .map(language -> NoticeTranslation.of(notice, language, translatedTitleByLanguage.get(language).trim()));
    }

    private static boolean isStorable(String translatedTitle) {
        return translatedTitle != null && !translatedTitle.isBlank() && translatedTitle.trim().length() <= MAX_TITLE_LENGTH;
    }
}
