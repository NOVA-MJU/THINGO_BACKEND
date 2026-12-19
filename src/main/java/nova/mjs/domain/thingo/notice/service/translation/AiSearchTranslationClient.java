package nova.mjs.domain.thingo.notice.service.translation;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * AI_SEARCH POST /internal/translate 호출.
 * 같은 서버 loopback 요청만 허용되는 내부 API라 인증 헤더가 없다.
 */
@Component
public class AiSearchTranslationClient {

    // AI_SEARCH가 Gemini lite → fallback 순으로 각각 최대 10초씩 시도하므로 여유를 둔다
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60);

    private final WebClient aiSearchClient;

    public AiSearchTranslationClient(@Qualifier("aiSearchClient") WebClient aiSearchClient) {
        this.aiSearchClient = aiSearchClient;
    }

    /**
     * @return texts와 같은 순서의 언어별 번역 (검증 실패 언어는 null)
     */
    public List<Map<String, String>> translate(List<String> texts, List<String> targetLanguages) {
        TranslateResponse response = aiSearchClient.post()
                .uri("/internal/translate")
                .bodyValue(new TranslateRequest(texts, targetLanguages))
                .retrieve()
                .bodyToMono(TranslateResponse.class)
                .block(REQUEST_TIMEOUT);
        return response == null || response.translations() == null ? List.of() : response.translations();
    }

    record TranslateRequest(List<String> texts, List<String> targets) {}

    record TranslateResponse(List<Map<String, String>> translations) {}
}
