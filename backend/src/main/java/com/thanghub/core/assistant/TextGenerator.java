package com.thanghub.core.assistant;

import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaStopReason;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** One question to Claude, one text answer: what a business module may ask of the model without the chat. */
@Component
public class TextGenerator {
    /** The model could not give an answer: no key, a limit, a timeout, or a refusal. */
    public static class Unavailable extends RuntimeException {}

    private static final Duration TOTAL = Duration.ofSeconds(120);
    private static final Duration PER_ATTEMPT = Duration.ofSeconds(75);

    private final ClaudeClient claude;

    TextGenerator(ClaudeClient claude) {
        this.claude = claude;
    }

    public String generate(String system, String user) {
        return generate(system, null, user);
    }

    /** As above, with a PDF the model reads along with the question; the pages are billed as input tokens. */
    public String generate(String system, byte[] pdf, String user) {
        if (!claude.configured()) {
            throw new Unavailable();
        }
        try {
            var params = claude.request(system, List.of());
            if (pdf == null) {
                params.addUserMessage(user);
            } else {
                params.addUserMessageOfContentBlockParams(List.of(
                        com.anthropic.models.beta.messages.BetaContentBlockParam.ofDocument(
                                com.anthropic.models.beta.messages.BetaRequestDocumentBlock.builder()
                                        .base64Source(java.util.Base64.getEncoder().encodeToString(pdf)).build()),
                        com.anthropic.models.beta.messages.BetaContentBlockParam.ofText(user)));
            }
            BetaMessage message = claude.send(params.build(), TOTAL, PER_ATTEMPT);
            if (!BetaStopReason.END_TURN.equals(message.stopReason().orElse(null))) {
                throw new Unavailable();
            }
            return message.content().stream()
                    .map(BetaContentBlock::text)
                    .flatMap(Optional::stream)
                    .map(t -> t.text())
                    .collect(Collectors.joining("\n"))
                    .trim();
        } catch (ChatService.Unavailable e) {
            throw new Unavailable();
        }
    }
}
