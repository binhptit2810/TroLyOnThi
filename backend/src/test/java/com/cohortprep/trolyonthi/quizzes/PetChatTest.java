package com.cohortprep.trolyonthi.quizzes;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import com.cohortprep.trolyonthi.pets.PetDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validator;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class PetChatTest {
    @Test
    void providerProtocolHistoryAndThrottling() throws Exception {
        var mapper = new ObjectMapper();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var calls = new AtomicInteger();
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            var body = mapper.readTree(exchange.getRequestBody());
            boolean xai = body.has("input");
            var messages = body.path(xai ? "input" : "messages");
            boolean valid = messages.size() == 4 && messages.get(1).path("content").asText().equals("Câu trước")
                    && messages.get(2).path("role").asText().equals("assistant")
                    && messages.get(3).path("content").asText().contains("Khóa chính")
                    && !body.has("response_format") && (!xai || !body.path("store").asBoolean(true));
            var response = mapper.writeValueAsBytes(xai
                    ? Map.of("status", "completed", "output", List.of(Map.of("type", "message", "content",
                            List.of(Map.of("type", "output_text", "text", "Chào bạn")))))
                    : Map.of("choices", List.of(Map.of("message", Map.of("content", "Chào bạn")))));
            exchange.sendResponseHeaders(valid ? 200 : 400, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var url = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            var client = new QuizAiClient(mapper, mock(Validator.class), "test", "gsk_test", "xai-test", url, url, url);
            var service = new QuizService(null, null, client, mock(AiQuota.class));
            for (var model : client.models()) {
                var chat = new PetDto.Chat(model.id(), "Ví dụ?", 1L, 2L,
                        List.of(new PetDto.Turn("Câu trước", "Trả lời trước")), null);
                assertThat(service.chat(3L, chat, "Khóa chính", List.of())).isEqualTo("Chào bạn");
            }
            assertThat(calls.get()).isEqualTo(3);
            var chat = new PetDto.Chat(client.models().getFirst().id(), "Hỏi", null, null, List.of(), null);
            // A failing provider also consumes quota, without locking subsequent calls.
            // The fixed minute window can roll over once while this test runs.
            int failed = 0;
            while (failed < 11) {
                try {
                    service.chat(7L, chat, "", List.of());
                    fail("Provider should reject missing history");
                } catch (com.cohortprep.trolyonthi.common.QuizGenerationException ex) {
                    failed++;
                } catch (TooManyRequestsException ex) {
                    break;
                }
            }
            assertThat(failed).isBetween(5, 10);
        } finally {
            server.stop(0);
        }
    }
}
