package com.cohortprep.trolyonthi.quizzes;

import static org.assertj.core.api.Assertions.*;

import com.cohortprep.trolyonthi.common.QuizGenerationException;
import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validation;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class QuizAiClientTest {
    @Test
    void allProvidersUseSchemaAndRejectMalformedResponses() throws Exception {
        var http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var mapper = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        var code = new AtomicInteger(200);
        var change = new AtomicReference<UnaryOperator<String>>(UnaryOperator.identity());
        String source = "Đây là một đoạn trích dẫn trong bài học.";
        http.createContext("/", exchange -> {
            var body = mapper.readTree(exchange.getRequestBody());
            String path = exchange.getRequestURI().getPath();
            int count = path.equals("/google") ? 5 : 10;
            boolean xai = path.equals("/xai");
            boolean valid = xai ? body.at("/text/format/type").asText().equals("json_schema")
                    && body.at("/text/format/strict").asBoolean()
                    && body.at("/input/1/content").asText().equals(source)
                    && body.path("model").asText().equals("grok-4.7")
                    && !body.path("store").asBoolean(true)
                    && "Bearer xai-test".equals(exchange.getRequestHeaders().getFirst("Authorization"))
                    : body.at("/response_format/json_schema/strict").asBoolean()
                    && body.at("/messages/1/content").asText().equals(source)
                    && body.get("model").asText().equals(path.equals("/google") ? "gemini-3.1-flash-lite" : "openai/gpt-oss-120b");
            var questions = IntStream.range(0, count).mapToObj(i -> new QuizDto.Question(
                    "Câu " + i, List.of("Một", "Hai", "Ba", "Bốn"), 1, "Giải thích", source)).toList();
            String content = change.get().apply(mapper.writeValueAsString(new QuizDto.Draft(questions)));
            byte[] response = mapper.writeValueAsBytes(xai
                    ? Map.of("status", "completed", "output", List.of(Map.of("type", "reasoning"),
                            Map.of("type", "message", "content", List.of(Map.of("type", "output_text", "text", content)))))
                    : Map.of("choices", List.of(Map.of("message", Map.of("content", content)))));
            exchange.sendResponseHeaders(valid ? code.get() : 400, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        http.start();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            URI base = URI.create("http://127.0.0.1:" + http.getAddress().getPort());
            var client = new QuizAiClient(mapper, factory.getValidator(), "test", "gsk_test", "xai-test",
                    base.resolve("/google"), base.resolve("/groq"), base.resolve("/xai"));
            var google = new QuizDto.Generate(1L, 1L, "gemini-3.1-flash-lite", 5, source);
            var groq = new QuizDto.Generate(1L, 1L, "openai/gpt-oss-120b", 10, source);
            var grok = new QuizDto.Generate(1L, 1L, "grok-4.7", 10, source);
            var mixed = new QuizAiClient(mapper, factory.getValidator(), "", "xai-test", "gsk_test");
            assertThat(mixed.models()).noneMatch(QuizDto.Model::available);
            for (var data : List.of(google, groq, grok)) {
                var draft = client.generate(data);
                assertThat(draft.questions()).hasSize(data.count());
                QuizService.validate(draft, source);
            }
            for (var corrupt : List.<UnaryOperator<String>>of(
                    json -> "{}",
                    json -> json + "{}",
                    json -> json.replace("\"questions\":", "\"extra\":1,\"questions\":"),
                    json -> json.replace("\"correctIndex\":1", "\"correctIndex\":2,\"correctIndex\":1"),
                    json -> json.replace("\"correctIndex\":1", "\"correctIndex\":4"),
                    json -> json.replace("\"correctIndex\":1", "\"correctIndex\":\"1\""),
                    json -> json.replace("\"correctIndex\":1", "\"answer\":1,\"correctIndex\":1"),
                    json -> json.replace(",\"Bốn\"", ""),
                    json -> json.replace("Giải thích", ""),
                    json -> json.replace(source, ""))) {
                change.set(corrupt);
                assertThatThrownBy(() -> client.generate(google)).isInstanceOf(QuizGenerationException.class);
                assertThatThrownBy(() -> client.generate(grok)).isInstanceOf(QuizGenerationException.class);
            }
            change.set(UnaryOperator.identity());
            var tenRequested = new QuizDto.Generate(1L, 1L, google.model(), 10, source);
            assertThatThrownBy(() -> client.generate(tenRequested)).isInstanceOf(QuizGenerationException.class);
            code.set(402);
            assertThatThrownBy(() -> client.generate(grok)).hasMessageContaining("số dư");
            code.set(429);
            assertThatThrownBy(() -> client.generate(groq)).isInstanceOf(TooManyRequestsException.class);
            code.set(200);
            assertThat(client.generate(groq).questions()).hasSize(10);
        } finally {
            http.stop(0);
        }
    }
}
