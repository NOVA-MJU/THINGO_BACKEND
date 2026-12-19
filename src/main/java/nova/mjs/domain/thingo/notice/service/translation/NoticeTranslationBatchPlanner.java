package nova.mjs.domain.thingo.notice.service.translation;

import nova.mjs.domain.thingo.notice.entity.Notice;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 공지별로 빠진 언어만 골라 AI_SEARCH 호출 단위로 묶는다.
 * 빠진 언어 조합이 같은 공지끼리 묶어 이미 있는 번역을 다시 요청하지 않는다.
 */
public final class NoticeTranslationBatchPlanner {

    private NoticeTranslationBatchPlanner() {}

    public record TranslationBatch(List<String> languages, List<Notice> notices) {}

    public static List<TranslationBatch> plan(
            List<Notice> candidateNotices,
            Map<Long, Set<String>> existingLanguagesByNoticeId,
            List<String> targetLanguages,
            int batchSize
    ) {
        Map<List<String>, List<Notice>> noticesByMissingLanguages = candidateNotices.stream()
                .collect(Collectors.groupingBy(
                        notice -> missingLanguages(targetLanguages, existingLanguagesByNoticeId.getOrDefault(notice.getId(), Set.of())),
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        return noticesByMissingLanguages.entrySet().stream()
                .filter(entry -> !entry.getKey().isEmpty())
                .flatMap(entry -> partition(entry.getValue(), batchSize).stream()
                        .map(notices -> new TranslationBatch(entry.getKey(), notices)))
                .toList();
    }

    private static List<String> missingLanguages(List<String> targetLanguages, Set<String> existingLanguages) {
        return targetLanguages.stream()
                .filter(language -> !existingLanguages.contains(language))
                .toList();
    }

    private static List<List<Notice>> partition(List<Notice> notices, int batchSize) {
        int batchCount = (notices.size() + batchSize - 1) / batchSize;
        return IntStream.range(0, batchCount)
                .mapToObj(batchIndex -> notices.subList(
                        batchIndex * batchSize,
                        Math.min(notices.size(), (batchIndex + 1) * batchSize)))
                .toList();
    }
}
