package nova.mjs.domain.thingo.notice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import nova.mjs.domain.thingo.notice.entity.Notice;

import java.time.LocalDateTime;

/**
 * 공지 응답 DTO
 *
 * - LIST  : 공지 목록 조회용 (가볍고 빠름)
 * - DETAIL: 공지 상세 조회용 (본문 포함)
 *
 * 설계 원칙:
 * 1. 목록 조회 시에는 content를 포함하지 않는다.
 * 2. 상세 조회 시에만 content를 포함한다.
 * 3. DTO 책임은 "응답 형태 정의"까지만 가진다.
 */
public class NoticeResponseDto {

    /**s
     * 공지 목록 조회용 DTO
     */
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Summary {

        private String title;          // 공지 제목 (lang 번역이 있으면 번역 제목)
        private LocalDateTime date;    // 공지 날짜
        private String category;       // 공지 카테고리
        private String link;           // 공지 링크
        private Integer viewCount;     // 공지 조회수

        // 번역 제목을 내려줄 때만 원문 제목을 담는다. 번역이 없으면 필드 자체를 생략해 기존 응답과 같게 유지한다
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String originalTitle;

        /**
         * Entity → 목록 DTO 변환
         */
        public static Summary fromEntity(Notice notice) {
            return fromEntity(notice, null);
        }

        /**
         * Entity → 목록 DTO 변환 (translatedTitle이 null이면 원문 제목 그대로)
         */
        public static Summary fromEntity(Notice notice, String translatedTitle) {
            boolean translated = translatedTitle != null;
            return Summary.builder()
                    .title(translated ? translatedTitle : notice.getTitle())
                    .originalTitle(translated ? notice.getTitle() : null)
                    .date(notice.getDate())
                    .category(notice.getCategory())
                    .link(notice.getLink())
                    .viewCount(notice.getViewCount())
                    .build();
        }
    }

    /**
     * 공지 상세 조회용 DTO
     */
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Detail {

        private String title;          // 공지 제목
        private LocalDateTime date;    // 공지 날짜
        private String category;       // 공지 카테고리
        private String link;           // 공지 링크
        private String content;        // 공지 본문 (HTML)

        /**
         * Entity → 상세 DTO 변환
         */
        public static Detail fromEntity(Notice notice) {
            return Detail.builder()
                    .title(notice.getTitle())
                    .date(notice.getDate())
                    .category(notice.getCategory())
                    .link(notice.getLink())
                    .content(notice.getContent())
                    .build();
        }
    }
}
