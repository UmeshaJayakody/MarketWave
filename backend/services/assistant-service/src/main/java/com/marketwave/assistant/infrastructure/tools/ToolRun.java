package com.marketwave.assistant.infrastructure.tools;

import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Card;
import org.springframework.ai.chat.model.ToolContext;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * One answer's lookups, handed to the tools through Spring AI's tool context (never shown to
 * the model): who is asking, where found things go (into the answer's stream, as cards), and
 * how many lookups are left. The cap ends a model that keeps calling tools.
 */
public final class ToolRun {

    public static final String KEY = "marketwave.tool-run";
    static final int MAX_LOOKUPS = 6;
    static final String ENOUGH = "You've looked things up enough for this question. Answer with what you have found.";

    private final Asker asker;
    private final Consumer<AnswerPart> out;
    private final AtomicInteger lookups = new AtomicInteger();

    public ToolRun(Asker asker, Consumer<AnswerPart> out) {
        this.asker = asker;
        this.out = out;
    }

    static ToolRun of(ToolContext context) {
        Object run = context == null ? null : context.getContext().get(KEY);
        if (run instanceof ToolRun toolRun) {
            return toolRun;
        }
        throw new IllegalStateException("Tools must be called with a ToolRun in their context");
    }

    /** Counts a lookup; false once the answer has used up its lookups. */
    boolean lookUp(String tool) {
        out.accept(new AnswerPart.Looked(tool));
        return lookups.incrementAndGet() <= MAX_LOOKUPS;
    }

    void found(Card card) {
        out.accept(new AnswerPart.Found(card));
    }

    Asker asker() {
        return asker;
    }

    String bearer() {
        return "Bearer " + asker.token();
    }
}
