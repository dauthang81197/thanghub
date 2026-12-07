package com.thanghub.core.assistant;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.RequestOptions;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaFallbacksParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaTool;
import com.anthropic.models.beta.messages.MessageCreateParams;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Claude through the official SDK. Logs never carry content, amounts or queries. */
@Component
class ClaudeClient {
    private static final Logger LOG = LoggerFactory.getLogger(ClaudeClient.class);
    /** Models that accept server-side {@code fallbacks: "default"}; others answer 400 to it. */
    private static final Set<String> WITH_FALLBACK = Set.of("claude-sonnet-5-5", "claude-opus-5-5");

    private final AnthropicClient client;
    private final String model;
    private final Duration timeout;

    ClaudeClient(@Value("${app.assistant.api-key:}") String apiKey,
            @Value("${app.assistant.model:claude-sonnet-5-5}") String model,
            @Value("${app.assistant.base-url:https://api.anthropic.com}") String baseUrl,
            @Value("${app.assistant.timeout:28s}") Duration timeout) {
        this.model = model;
        this.timeout = timeout;
        this.client = apiKey.isBlank() ? null
                : AnthropicOkHttpClient.builder().apiKey(apiKey).baseUrl(baseUrl).maxRetries(0).build(); // retried here, inside the time limit
    }

    boolean configured() {
        return client != null;
    }

    /** The parts every request of a conversation shares; the caller appends the messages. */
    MessageCreateParams.Builder request(String system, List<AssistantTool> tools) {
        MessageCreateParams.Builder params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(system)
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build());
        tools.forEach(t -> params.addTool(definition(t)));
        if (WITH_FALLBACK.contains(model)) {
            params.addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01).fallbacks(BetaFallbacksParam.ofDefault());
        }
        return params;
    }

    /** One request, retried once if the failure may pass. Both attempts together stay within {@code remaining}. */
    BetaMessage send(MessageCreateParams params, Duration remaining) {
        return send(params, remaining, timeout);
    }

    /** As above, with a longer limit for each attempt, for answers that take a while to write. */
    BetaMessage send(MessageCreateParams params, Duration remaining, Duration perAttempt) {
        long end = System.nanoTime() + remaining.toNanos();
        for (int attempt = 0; attempt < 2; attempt++) {
            Duration left = Duration.ofNanos(end - System.nanoTime());
            if (left.toMillis() <= 0) {
                break;
            }
            Duration limit = left.compareTo(perAttempt) < 0 ? left : perAttempt;
            try {
                BetaMessage message = client.beta().messages()
                        .create(params, RequestOptions.builder().timeout(limit).build());
                // Token counts only, to watch what a message costs.
                LOG.info("Claude used {} input and {} output tokens", message.usage().inputTokens(),
                        message.usage().outputTokens());
                return message;
            } catch (AnthropicServiceException e) {
                LOG.warn("Claude request failed with status {}", e.statusCode());
                if (e.statusCode() != 429 && e.statusCode() < 500) {
                    break;
                }
            } catch (AnthropicException e) {
                LOG.warn("Claude request failed: {}", e.getClass().getSimpleName());
            }
        }
        throw new ChatService.Unavailable();
    }

    private static BetaTool definition(AssistantTool tool) {
        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new java.util.ArrayList<>();
        for (AssistantTool.Param p : tool.params()) {
            String name = p.name().replace("*", "");
            properties.put(name, Map.of("type", "string", "description", p.description()));
            if (p.name().endsWith("*")) {
                required.add(name);
            }
        }
        BetaTool.InputSchema.Properties.Builder schema = BetaTool.InputSchema.Properties.builder();
        properties.forEach((name, value) -> schema.putAdditionalProperty(name, JsonValue.from(value)));
        return BetaTool.builder()
                .name(tool.name())
                .description(tool.description())
                .inputSchema(BetaTool.InputSchema.builder().properties(schema.build()).required(required).build())
                .build();
    }
}
