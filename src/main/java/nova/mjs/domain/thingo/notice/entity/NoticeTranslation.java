package nova.mjs.domain.thingo.notice.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/**
 * 공지 제목의 언어별 번역 (크롤링 직후 AI_SEARCH가 생성)
 */
@Entity
@Table(
        name = "notice_translation",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_notice_translation_notice_lang",
                columnNames = {"notice_id", "lang"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoticeTranslation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 크롤러가 재게시·정리 과정에서 공지를 지우므로 번역도 DB에서 함께 지워지게 한다
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notice_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Notice notice;

    @Column(nullable = false, length = 8)
    private String lang;

    @Column(nullable = false, length = 1000)
    private String title;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static NoticeTranslation of(Notice notice, String lang, String title) {
        NoticeTranslation noticeTranslation = new NoticeTranslation();
        noticeTranslation.notice = notice;
        noticeTranslation.lang = lang;
        noticeTranslation.title = title;
        return noticeTranslation;
    }
}
