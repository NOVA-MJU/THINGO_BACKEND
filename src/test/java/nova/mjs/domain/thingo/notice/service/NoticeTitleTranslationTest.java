package nova.mjs.domain.thingo.notice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import nova.mjs.domain.thingo.notice.dto.NoticeResponseDto;
import nova.mjs.domain.thingo.notice.entity.Notice;
import nova.mjs.domain.thingo.notice.repository.NoticeRepository;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository;
import nova.mjs.domain.thingo.notice.repository.NoticeTranslationRepository.TranslatedTitleView;
import nova.mjs.domain.thingo.notice.service.translation.NoticeTitleLocalizer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * lang 파라미터에 따른 공지 목록 제목 치환
 */
@ExtendWith(MockitoExtension.class)
class NoticeTitleTranslationTest {

    @Mock private NoticeRepository noticeRepository;
    @Mock private NoticeTranslationRepository noticeTranslationRepository;

    private final Pageable hotPageable = PageRequest.of(0, 7);
    private final Notice scholarshipNotice = Notice.builder()
            .id(1L).title("2026학년도 장학 안내").date(LocalDateTime.of(2026, 12, 18, 0, 0))
            .category("scholarship").link("https://www.mju.ac.kr/1").viewCount(10).build();
    private final Notice maintenanceNotice = Notice.builder()
            .id(2L).title("띵고 서비스 점검").date(LocalDateTime.of(2026, 12, 17, 0, 0))
            .category("general").link("https://www.mju.ac.kr/2").viewCount(5).build();

    private NoticeService service() {
        return new NoticeService(noticeRepository, new NoticeTitleLocalizer(noticeTranslationRepository));
    }

    private TranslatedTitleView translated(long noticeId, String title) {
        TranslatedTitleView view = mock(TranslatedTitleView.class);
        given(view.getNoticeId()).willReturn(noticeId);
        given(view.getTitle()).willReturn(title);
        return view;
    }

    @Test
    @DisplayName("lang=en이면 번역이 있는 공지만 제목을 바꾸고 원문을 originalTitle에 담는다")
    void replacesTitleWhenTranslationExists() {
        given(noticeRepository.findHotNoticesWithinWeek(any(), eq(hotPageable)))
                .willReturn(List.of(scholarshipNotice, maintenanceNotice));
        List<TranslatedTitleView> englishTitles = List.of(translated(1L, "2026 Scholarship Notice"));
        given(noticeTranslationRepository.findTitlesByNoticeIdsAndLang(List.of(1L, 2L), "en")).willReturn(englishTitles);

        List<NoticeResponseDto.Summary> summaries = service().getHotNotices(hotPageable, "en");

        assertThat(summaries).extracting(NoticeResponseDto.Summary::getTitle, NoticeResponseDto.Summary::getOriginalTitle)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("2026 Scholarship Notice", "2026학년도 장학 안내"),
                        org.assertj.core.groups.Tuple.tuple("띵고 서비스 점검", null));
        verify(noticeTranslationRepository, times(1)).findTitlesByNoticeIdsAndLang(any(), any());
    }

    @Test
    @DisplayName("lang이 없거나 ko·미지원 값이면 번역을 조회하지 않고 원문 그대로 내려준다")
    void keepsOriginalTitleForKoreanOrUnknownLanguage() {
        given(noticeRepository.findHotNoticesWithinWeek(any(), eq(hotPageable))).willReturn(List.of(scholarshipNotice));

        List<String> passthroughLanguages = java.util.Arrays.asList(null, "ko", "fr", "");
        List<List<NoticeResponseDto.Summary>> responses = passthroughLanguages.stream()
                .map(language -> service().getHotNotices(hotPageable, language))
                .toList();

        assertThat(responses).allSatisfy(summaries -> assertThat(summaries)
                .extracting(NoticeResponseDto.Summary::getTitle, NoticeResponseDto.Summary::getOriginalTitle)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("2026학년도 장학 안내", null)));
        verifyNoInteractions(noticeTranslationRepository);
    }

    @Test
    @DisplayName("목록 API도 한 페이지 번역을 한 번에 조회해 치환한다 (대소문자 무시)")
    void replacesTitlesInPagedList() {
        Pageable listPageable = PageRequest.of(0, 15, org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC, "date"));
        given(noticeRepository.findByCategory("general", listPageable))
                .willReturn(new PageImpl<>(List.of(maintenanceNotice), listPageable, 1));
        List<TranslatedTitleView> japaneseTitles = List.of(translated(2L, "Thingoサービス点検"));
        given(noticeTranslationRepository.findTitlesByNoticeIdsAndLang(List.of(2L), "ja")).willReturn(japaneseTitles);

        List<NoticeResponseDto.Summary> summaries =
                service().getNotices("general", null, 0, 15, "desc", "JA").getContent();

        assertThat(summaries).extracting(NoticeResponseDto.Summary::getTitle, NoticeResponseDto.Summary::getOriginalTitle)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Thingoサービス点検", "띵고 서비스 점검"));
    }

    @Test
    @DisplayName("번역이 없으면 JSON에 originalTitle 키 자체가 없어 기존 응답과 같다")
    void omitsOriginalTitleFromJsonWhenNotTranslated() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

        String untranslatedJson = objectMapper.writeValueAsString(NoticeResponseDto.Summary.fromEntity(scholarshipNotice));
        String translatedJson = objectMapper.writeValueAsString(
                NoticeResponseDto.Summary.fromEntity(scholarshipNotice, "2026 Scholarship Notice"));

        assertThat(untranslatedJson).doesNotContain("originalTitle");
        assertThat(translatedJson).contains("\"originalTitle\":\"2026학년도 장학 안내\"");
    }
}
