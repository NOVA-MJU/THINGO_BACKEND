package nova.mjs.domain.thingo.notice.repository;

import nova.mjs.domain.thingo.notice.entity.NoticeTranslation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface NoticeTranslationRepository extends JpaRepository<NoticeTranslation, Long> {

    interface TranslatedTitleView {
        Long getNoticeId();
        String getLang();
        String getTitle();
    }

    // 목록 한 페이지의 번역 제목을 한 번에 가져온다 (N+1 방지)
    @Query("""
        SELECT t.notice.id AS noticeId, t.lang AS lang, t.title AS title
        FROM NoticeTranslation t
        WHERE t.notice.id IN :noticeIds
          AND t.lang = :lang
    """)
    List<TranslatedTitleView> findTitlesByNoticeIdsAndLang(
            @Param("noticeIds") Collection<Long> noticeIds,
            @Param("lang") String lang
    );

    @Query("""
        SELECT t.notice.id AS noticeId, t.lang AS lang, t.title AS title
        FROM NoticeTranslation t
        WHERE t.notice.id IN :noticeIds
    """)
    List<TranslatedTitleView> findTitlesByNoticeIds(@Param("noticeIds") Collection<Long> noticeIds);
}
