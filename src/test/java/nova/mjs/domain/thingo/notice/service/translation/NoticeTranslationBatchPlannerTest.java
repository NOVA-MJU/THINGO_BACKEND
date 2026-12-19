package nova.mjs.domain.thingo.notice.service.translation;

import nova.mjs.domain.thingo.notice.entity.Notice;
import nova.mjs.domain.thingo.notice.service.translation.NoticeTranslationBatchPlanner.TranslationBatch;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class NoticeTranslationBatchPlannerTest {

    private static final List<String> TARGET_LANGUAGES = List.of("en", "ja", "zh", "vi");

    private Notice notice(long id) {
        return Notice.builder().id(id).title("공지 " + id).build();
    }

    @Test
    @DisplayName("번역이 하나도 없는 공지는 4개 언어 전부를 요청한다")
    void requestsEveryLanguageForUntranslatedNotice() {
        List<TranslationBatch> batches = NoticeTranslationBatchPlanner.plan(
                List.of(notice(1L)), Map.of(), TARGET_LANGUAGES, 10);

        assertThat(batches).hasSize(1);
        assertThat(batches.get(0).languages()).containsExactly("en", "ja", "zh", "vi");
        assertThat(batches.get(0).notices()).extracting(Notice::getId).containsExactly(1L);
    }

    @Test
    @DisplayName("일부 언어만 빠진 공지는 빠진 언어만 따로 묶고, 모두 번역된 공지는 제외한다")
    void requestsOnlyMissingLanguagesAndSkipsCompleteNotices() {
        Map<Long, Set<String>> existingLanguagesByNoticeId = Map.of(
                2L, Set.of("en", "ja", "zh"),
                3L, Set.of("en", "ja", "zh", "vi")
        );

        List<TranslationBatch> batches = NoticeTranslationBatchPlanner.plan(
                List.of(notice(1L), notice(2L), notice(3L)), existingLanguagesByNoticeId, TARGET_LANGUAGES, 10);

        assertThat(batches).hasSize(2);
        assertThat(batches.get(0).languages()).containsExactly("en", "ja", "zh", "vi");
        assertThat(batches.get(0).notices()).extracting(Notice::getId).containsExactly(1L);
        assertThat(batches.get(1).languages()).containsExactly("vi");
        assertThat(batches.get(1).notices()).extracting(Notice::getId).containsExactly(2L);
    }

    @Test
    @DisplayName("같은 언어 조합은 batchSize 단위로 나누고 순서를 유지한다")
    void splitsIntoBatchesOfGivenSize() {
        List<Notice> notices = LongStream.rangeClosed(1, 23).mapToObj(this::notice).toList();

        List<TranslationBatch> batches = NoticeTranslationBatchPlanner.plan(notices, Map.of(), TARGET_LANGUAGES, 10);

        assertThat(batches).extracting(batch -> batch.notices().size()).containsExactly(10, 10, 3);
        assertThat(batches.get(2).notices()).extracting(Notice::getId).containsExactly(21L, 22L, 23L);
    }
}
