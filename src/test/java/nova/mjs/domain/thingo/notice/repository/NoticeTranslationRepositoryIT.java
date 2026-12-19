package nova.mjs.domain.thingo.notice.repository;

import nova.mjs.domain.thingo.ElasticSearch.indexing.publisher.SearchIndexPublisher;
import nova.mjs.domain.thingo.notice.entity.Notice;
import nova.mjs.domain.thingo.notice.entity.NoticeTranslation;
import nova.mjs.domain.thingo.notice.entity.NoticeTranslationLanguage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(excludeAutoConfiguration = {
        MongoAutoConfiguration.class,
        MongoDataAutoConfiguration.class,
        MongoRepositoriesAutoConfiguration.class,
        RedisAutoConfiguration.class,
        RedisRepositoriesAutoConfiguration.class,
        MailSenderAutoConfiguration.class,
        SecurityAutoConfiguration.class
})
@EnableAutoConfiguration
@TestPropertySource(properties = {
        "spring.jpa.database=h2",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.main.allow-bean-definition-overriding=true"
})
class NoticeTranslationRepositoryIT {

    @Autowired private NoticeRepository noticeRepository;
    @Autowired private NoticeTranslationRepository noticeTranslationRepository;
    @Autowired private TestEntityManager entityManager;

    /** JPA 엔티티 리스너가 요구하는 의존성 충족용 */
    @MockBean private SearchIndexPublisher searchIndexPublisher;

    private Notice persistNotice(String title, LocalDateTime date) {
        return entityManager.persistAndFlush(Notice.createNotice(title, null, date, "general", "https://www.mju.ac.kr/" + title, 0));
    }

    @Test
    @DisplayName("최근 공지 중 번역이 덜 된 공지만 최신순으로 고르고, 번역 조회는 언어별로 가져온다")
    void selectsRecentNoticesMissingTranslations() {
        LocalDateTime now = LocalDateTime.now();
        Notice untranslated = persistNotice("휴학 신청", now.minusDays(1));
        Notice partiallyTranslated = persistNotice("장학 안내", now.minusDays(2));
        Notice fullyTranslated = persistNotice("띵고 점검", now.minusDays(3));
        persistNotice("오래된 공지", now.minusDays(40));

        NoticeTranslationLanguage.codes().forEach(language ->
                entityManager.persist(NoticeTranslation.of(fullyTranslated, language, "translated " + language)));
        entityManager.persist(NoticeTranslation.of(partiallyTranslated, "en", "Scholarship"));
        entityManager.flush();
        entityManager.clear();

        List<Notice> pending = noticeRepository.findRecentNoticesMissingTranslations(
                now.minusDays(30), NoticeTranslationLanguage.codes(), 4L, PageRequest.of(0, 200));

        assertThat(pending).extracting(Notice::getTitle).containsExactly("휴학 신청", "장학 안내");
        assertThat(noticeTranslationRepository.findTitlesByNoticeIdsAndLang(
                List.of(untranslated.getId(), partiallyTranslated.getId(), fullyTranslated.getId()), "en"))
                .extracting(NoticeTranslationRepository.TranslatedTitleView::getTitle)
                .containsExactlyInAnyOrder("Scholarship", "translated en");
        assertThat(noticeTranslationRepository.findTitlesByNoticeIds(List.of(partiallyTranslated.getId())))
                .extracting(NoticeTranslationRepository.TranslatedTitleView::getLang)
                .containsExactly("en");
    }

    @Test
    @DisplayName("공지가 삭제되면 번역도 DB에서 함께 삭제된다 (크롤러 정리 쿼리)")
    void deletesTranslationsWithNotice() {
        Notice notice = persistNotice("삭제될 공지", LocalDateTime.now());
        entityManager.persistAndFlush(NoticeTranslation.of(notice, "en", "To be deleted"));
        entityManager.clear();

        noticeRepository.deleteRecentNotInLinks("general", LocalDateTime.now().minusDays(1), List.of("https://other"));

        assertThat(noticeTranslationRepository.count()).isZero();
    }
}
