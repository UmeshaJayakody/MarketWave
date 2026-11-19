package com.marketwave.assistant.infrastructure.ai;

import com.marketwave.assistant.application.AssistantProperties;
import com.marketwave.assistant.application.port.AnswerModel;
import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.domain.Turn;
import com.marketwave.assistant.infrastructure.tools.AccountTools;
import com.marketwave.assistant.infrastructure.tools.MarketplaceTools;
import com.marketwave.assistant.infrastructure.tools.ToolRun;
import com.marketwave.commons.ai.AiGuard;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * The answer from whichever chat model is configured, with MarketWave's tools: the model's
 * words as they stream, and what its tools find merged in as they find it. Behind the AI guard
 * ("assistant.answer"): turned away, failing or silent before its first word, the answer is the
 * offline one instead.
 */
public class SpringAiAnswerModel implements AnswerModel {

    private final ChatClient client;
    private final AiGuard guard;
    private final MarketplaceTools marketplace;
    private final AccountTools account;
    private final String id;
    private final Duration idle;
    private final Duration total;

    public SpringAiAnswerModel(ChatClient client, AiGuard guard, MarketplaceTools marketplace, AccountTools account,
                               String id, AssistantProperties properties) {
        this.client = client;
        this.guard = guard;
        this.marketplace = marketplace;
        this.account = account;
        this.id = id;
        this.idle = properties.idle();
        this.total = properties.total();
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public Flux<AnswerPart> answer(Prompt prompt, Supplier<Flux<AnswerPart>> offline) {
        return guard.stream("assistant.answer", idle, total, () -> {
            // Tools run on the model's threads: what they find goes through a sink into the same stream.
            Sinks.Many<AnswerPart> found = Sinks.many().unicast().onBackpressureBuffer();
            ToolRun run = new ToolRun(prompt.asker(),
                    part -> found.emitNext(part, Sinks.EmitFailureHandler.busyLooping(Duration.ofMillis(200))));
            Object[] tools = prompt.asker().isSignedIn() ? new Object[]{marketplace, account} : new Object[]{marketplace};
            AtomicReference<Usage> usage = new AtomicReference<>();
            Flux<AnswerPart> words = client.prompt()
                    .system(prompt.system())
                    .messages(history(prompt.history()))
                    .user(prompt.question())
                    .tools(tools)
                    .toolContext(Map.of(ToolRun.KEY, run))
                    .stream()
                    .chatResponse()
                    .<AnswerPart>handle((response, sink) -> {
                        remember(usage, response);
                        String text = text(response);
                        if (text != null && !text.isEmpty()) {
                            sink.next(new AnswerPart.Text(text));
                        }
                    })
                    .concatWith(Mono.fromSupplier(() -> usage(usage.get())).flatMap(Mono::justOrEmpty))
                    .doFinally(signal -> found.tryEmitComplete());
            return Flux.merge(words, found.asFlux());
        }, offline);
    }

    private static List<Message> history(List<Turn> turns) {
        return turns.stream()
                .<Message>map(turn -> turn.role() == Turn.Role.USER ? new UserMessage(turn.text()) : new AssistantMessage(turn.text()))
                .toList();
    }

    private static String text(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return null;
        }
        return response.getResult().getOutput().getText();
    }

    /** Models report usage on some chunks (often only the last, often cumulative): keep the latest. */
    private static void remember(AtomicReference<Usage> usage, ChatResponse response) {
        if (response != null && response.getMetadata() != null) {
            Usage reported = response.getMetadata().getUsage();
            if (reported != null && reported.getTotalTokens() != null && reported.getTotalTokens() > 0) {
                usage.set(reported);
            }
        }
    }

    private static AnswerPart usage(Usage usage) {
        if (usage == null) {
            return null;
        }
        return new AnswerPart.Usage(usage.getPromptTokens() == null ? 0 : usage.getPromptTokens(),
                usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens());
    }
}
