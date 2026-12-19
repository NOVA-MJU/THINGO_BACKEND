package nova.mjs.domain.thingo.notice.service.translation;

import nova.mjs.domain.thingo.notice.entity.Notice;
import nova.mjs.domain.thingo.notice.entity.NoticeTranslation;
import nova.mjs.domain.thingo.notice.repository.NoticeRepository;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository.TranslatedTitleView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClientRequestException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NoticeTranslationServiceTest {

    @Mock private NoticeRepository noticeRepository;
    @Mock private NoticeTranslationRepository noticeTranslationRepository;
    @Mock private AiSearchTranslationClient aiSearchTranslationClient;

    private NoticeTranslationService service(boolean enabled) {
        NoticeTranslationService service =
                new NoticeTranslationService(noticeRepository, noticeTranslationRepository, aiSearchTranslationClient);
        ReflectionTestUtils.setField(service, "enabled", enabled);
        return service;
    }

    private Notice notice(long id, String title) {
        return Notice.builder().id(id).title(title).build();
    }

    private TranslatedTitleView existing(long noticeId, String lang) {
        TranslatedTitleView view = mock(TranslatedTitleView.class);
        given(view.getNoticeId()).willReturn(noticeId);
        given(view.getLang()).willReturn(lang);
        return view;
    }

    private Map<String, String> translations(String en, String ja, String zh, String vi) {
        Map<String, String> translationByLanguage = new HashMap<>();
        translationByLanguage.put("en", en);
        translationByLanguage.put("ja", ja);
        translationByLanguage.put("zh", zh);
        translationByLanguage.put("vi", vi);
        return translationByLanguage;
    }

    @Test
    @DisplayName("null·빈 번역은 버리고 나머지만 저장한다")
    void savesOnlyNonNullTranslations() {
        Notice scholarshipNotice = notice(1L, "2026학년도 장학 안내");
        given(noticeRepository.findRecentNoticesMissingTranslations(any(), anyList(), anyLong(), any()))
                .willReturn(List.of(scholarshipNotice));
        given(noticeTranslationRepository.findTitlesByNoticeIds(List.of(1L))).willReturn(List.of());
        given(aiSearchTranslationClient.translate(List.of("2026학년도 장학 안내"), List.of("en", "ja", "zh", "vi")))
                .willReturn(List.of(translations("2026 Scholarship Notice", null, "2026学年奖学金通知", " ")));

        service(true).translatePendingTitles();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NoticeTranslation>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(noticeTranslationRepository).saveAll(savedCaptor.capture());
        assertThat(savedCaptor.getValue())
                .extracting(NoticeTranslation::getLang, NoticeTranslation::getTitle)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("en", "2026 Scholarship Notice"),
                        org.assertj.core.groups.Tuple.tuple("zh", "2026学年奖学金通知"));
    }

    @Test
    @DisplayName("이미 번역된 언어는 다시 요청하지 않는다")
    void requestsOnlyMissingLanguages() {
        Notice maintenanceNotice = notice(2L, "띵고 서비스 점검");
        given(noticeRepository.findRecentNoticesMissingTranslations(any(), anyList(), anyLong(), any()))
                .willReturn(List.of(maintenanceNotice));
        List<TranslatedTitleView> existingTranslations =
                List.of(existing(2L, "en"), existing(2L, "ja"), existing(2L, "zh"));
        given(noticeTranslationRepository.findTitlesByNoticeIds(List.of(2L))).willReturn(existingTranslations);
        given(aiSearchTranslationClient.translate(List.of("띵고 서비스 점검"), List.of("vi")))
                .willReturn(List.of(Map.of("vi", "Bảo trì dịch vụ Thingo")));

        service(true).translatePendingTitles();

        verify(aiSearchTranslationClient).translate(List.of("띵고 서비스 점검"), List.of("vi"));
    }

    @Test
    @DisplayName("AI_SEARCH 호출 실패는 예외로 올려 스케줄러가 로그만 남기게 하고 아무것도 저장하지 않는다")
    void propagatesClientFailureWithoutSaving() {
        given(noticeRepository.findRecentNoticesMissingTranslations(any(), anyList(), anyLong(), any()))
                .willReturn(List.of(notice(3L, "휴학 신청 안내")));
        given(noticeTranslationRepository.findTitlesByNoticeIds(List.of(3L))).willReturn(List.of());
        given(aiSearchTranslationClient.translate(anyList(), eq(List.of("en", "ja", "zh", "vi"))))
                .willThrow(mock(WebClientRequestException.class));

        assertThatThrownBy(() -> service(true).translatePendingTitles())
                .isInstanceOf(WebClientRequestException.class);
        verify(noticeTranslationRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("thingo.translation.enabled=false면 아무것도 조회하거나 호출하지 않는다")
    void doesNothingWhenDisabled() {
        service(false).translatePendingTitles();

        verifyNoInteractions(noticeRepository, noticeTranslationRepository, aiSearchTranslationClient);
    }
}
