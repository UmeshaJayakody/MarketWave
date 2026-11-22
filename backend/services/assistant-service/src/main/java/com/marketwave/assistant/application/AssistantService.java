package com.marketwave.assistant.application;

import com.marketwave.assistant.application.AssistantViews.ConversationSummary;
import com.marketwave.assistant.application.AssistantViews.ConversationView;
import com.marketwave.assistant.application.AssistantViews.MessageView;
import com.marketwave.assistant.application.AssistantViews.StatusView;
import com.marketwave.assistant.application.port.AnswerModel;
import com.marketwave.assistant.application.port.AskLimits;
import com.marketwave.assistant.application.port.ConversationStore;
import com.marketwave.assistant.application.port.ConversationStore.Conversation;
import com.marketwave.assistant.application.port.KnowledgeStore;
import com.marketwave.assistant.application.port.Lookups;
import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.domain.Asker;
import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.domain.Topic;
import com.marketwave.assistant.domain.Turn;
import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.commons.core.error.NotFoundException;
import com.marketwave.commons.core.error.RateLimitedException;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Ask MarketWave. A question is checked (length, the asker's daily limit, whose chat it goes
 * into) before anything streams, so refusals are plain HTTP errors. Then the answer streams:
 * the model's words and what its tools found, saved with the chat when it ends. Without a model,
 * or past the day's budget, or when the model fails before saying anything, the answer is an
 * offline one: vehicles matching the words and the closest help, with no model involved.
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);
    private static final int TITLE_CHARS = 80;
    /** Earlier answers are read again in part: enough to follow the thread. */
    private static final int HISTORY_CHARS = 1_500;

    private final ConversationStore conversations;
    private final AnswerModel model;
    private final AskLimits limits;
    private final Lookups lookups;
    private final KnowledgeService knowledge;
    private final AssistantProperties properties;
    private final MeterRegistry meters;
    private final Clock clock;

    public AssistantService(ConversationStore conversations, AnswerModel model, AskLimits limits, Lookups lookups,
                            KnowledgeService knowledge, AssistantProperties properties, MeterRegistry meters, Clock clock) {
        this.conversations = conversations;
        this.model = model;
        this.limits = limits;
        this.lookups = lookups;
        this.knowledge = knowledge;
        this.properties = properties;
        this.meters = meters;
        this.clock = clock;
    }

    /** Checks the question now (throwing), then returns the answer's stream. */
    public Flux<ReplyEvent> ask(Asker asker, UUID conversationId, String rawQuestion) {
        String question = clean(rawQuestion);
        Conversation existing = conversationId == null ? null : owned(asker, conversationId);
        int perDay = perDay(asker);
        if (!limits.tryAsk(asker, perDay)) {
            meters.counter("marketwave.assistant.questions", "outcome", "limited").increment();
            throw new RateLimitedException("TOO_MANY_QUESTIONS", asker.isSignedIn()
                    ? "You've asked a lot of questions today. Ask again tomorrow; the search and guides are all here meanwhile."
                    : "You've asked a lot of questions today. Sign in for more, or ask again tomorrow.");
        }
        Instant now = clock.instant();
        Conversation conversation = existing != null ? existing
                : conversations.create(asker.userId(), asker.visitorKey(), title(question), now, expiry(asker, now));
        if (existing != null) {
            conversations.touch(existing.id(), now, expiry(asker, now));
        }
        List<Turn> history = conversations.recentTurns(conversation.id(), properties.historyTurns()).stream()
                .map(turn -> turn.text().length() > HISTORY_CHARS
                        ? new Turn(turn.role(), turn.text().substring(0, HISTORY_CHARS) + "…") : turn)
                .toList();
        conversations.addQuestion(conversation.id(), question, now);
        int remaining = Math.max(0, perDay - limits.askedToday(asker));

        Answer answer = new Answer();
        boolean useModel = model.available() && limits.spentToday() < properties.dailyTokenBudget();
        // A model that says nothing at all (it happens with small ones) gets the offline answer too.
        Flux<AnswerPart> parts = useModel
                ? model.answer(new AnswerModel.Prompt(Instructions.system(asker, today(), background(question)), history,
                                question, asker),
                        () -> offline(question, asker, answer))
                        .concatWith(Flux.defer(() -> answer.isEmpty() ? offline(question, asker, answer) : Flux.empty()))
                : offline(question, asker, answer);
        meters.counter("marketwave.assistant.questions", "outcome", useModel ? "model" : "offline").increment();

        UUID chat = conversation.id();
        return Flux.concat(
                        Mono.just(new ReplyEvent.Started(chat, conversation.title())),
                        parts.doOnNext(answer::add).handle((part, sink) -> {
                            switch (part) {
                                case AnswerPart.Text text -> sink.next(new ReplyEvent.Text(text.text()));
                                case AnswerPart.Found found -> sink.next(new ReplyEvent.Found(found.card()));
                                case AnswerPart.Looked ignored -> {
                                }
                                case AnswerPart.Usage ignored -> {
                                }
                            }
                        }),
                        Mono.fromCallable(() -> finish(chat, answer, remaining)).subscribeOn(Schedulers.boundedElastic()))
                .cast(ReplyEvent.class)
                .onErrorResume(error -> Mono.fromCallable(() -> failed(chat, answer, error))
                        .subscribeOn(Schedulers.boundedElastic()))
                .doOnCancel(() -> Schedulers.boundedElastic().schedule(() -> abandoned(chat, answer)));
    }

    public StatusView status(Asker asker) {
        int perDay = perDay(asker);
        boolean available = model.available() && limits.spentToday() < properties.dailyTokenBudget();
        return new StatusView(available, asker.isSignedIn(), perDay, Math.max(0, perDay - limits.askedToday(asker)));
    }

    public List<ConversationSummary> history(Asker asker) {
        if (!asker.isSignedIn()) {
            return List.of();
        }
        return conversations.forUser(asker.userId(), 30).stream()
                .map(c -> new ConversationSummary(c.id(), c.title(), c.updatedAt()))
                .toList();
    }

    public ConversationView conversation(Asker asker, UUID id) {
        Conversation conversation = owned(asker, id);
        return new ConversationView(conversation.id(), conversation.title(), conversations.messages(id).stream()
                .map(m -> new MessageView(m.id(), m.role().name(), m.text(), m.cards(), m.createdAt()))
                .toList());
    }

    public void delete(Asker asker, UUID id) {
        conversations.delete(owned(asker, id).id());
    }

    public int purgeExpired() {
        return conversations.purgeExpired(clock.instant());
    }

    // ── the answer ──────────────────────────────────────────────────────────────────────

    /** Everything said and found so far, for saving. */
    static final class Answer {
        final StringBuilder text = new StringBuilder();
        final List<Card> cards = new ArrayList<>();
        final Set<String> tools = new LinkedHashSet<>();
        final AtomicBoolean offline = new AtomicBoolean();
        final AtomicBoolean saved = new AtomicBoolean();
        int promptTokens;
        int completionTokens;

        synchronized void add(AnswerPart part) {
            switch (part) {
                case AnswerPart.Text text -> this.text.append(text.text());
                case AnswerPart.Found found -> cards.add(found.card());
                case AnswerPart.Looked looked -> tools.add(looked.tool());
                case AnswerPart.Usage usage -> {
                    promptTokens += usage.promptTokens();
                    completionTokens += usage.completionTokens();
                }
            }
        }

        synchronized String text() {
            return text.toString().strip();
        }

        /** Nothing said and nothing found. */
        synchronized boolean isEmpty() {
            return text.toString().isBlank() && cards.isEmpty();
        }

        synchronized List<Card> cards() {
            return List.copyOf(cards);
        }
    }

    private ReplyEvent finish(UUID chat, Answer answer, int remaining) {
        UUID messageId = save(chat, answer, answer.text());
        long tokens = (long) answer.promptTokens + answer.completionTokens;
        if (tokens > 0) {
            limits.spend(tokens);
            meters.counter("marketwave.assistant.tokens", "direction", "in").increment(answer.promptTokens);
            meters.counter("marketwave.assistant.tokens", "direction", "out").increment(answer.completionTokens);
        }
        answer.tools.forEach(tool -> meters.counter("marketwave.assistant.tools", "tool", tool).increment());
        return new ReplyEvent.Done(messageId, answer.offline.get(), remaining);
    }

    private ReplyEvent failed(UUID chat, Answer answer, Throwable error) {
        log.warn("The assistant's answer broke off: {}", error.toString());
        String said = answer.text();
        save(chat, answer, said.isEmpty() ? "(The answer couldn't be finished.)" : said + "\n\n(The answer was cut short.)");
        return new ReplyEvent.Failed("The answer was cut short. Please ask again.");
    }

    /** The visitor closed the chat mid-answer: keep what was said. */
    private void abandoned(UUID chat, Answer answer) {
        String said = answer.text();
        if (!said.isEmpty()) {
            save(chat, answer, said);
        }
    }

    private UUID save(UUID chat, Answer answer, String text) {
        if (!answer.saved.compareAndSet(false, true)) {
            return null;
        }
        String model = answer.offline.get() ? "offline" : this.model.id();
        return conversations.addAnswer(chat, text.isEmpty() ? "(No answer.)" : text, answer.cards(),
                new ConversationStore.Written(model, List.copyOf(answer.tools), answer.promptTokens, answer.completionTokens,
                        answer.offline.get()),
                clock.instant());
    }

    /**
     * No model, or it couldn't answer: what the question is plainly about, looked up directly
     * (charging stations near Colombo, vans under 25 million, your pre-orders), and the help when
     * it's a question for the help or nothing was found. Said plainly, so nobody mistakes it for
     * the assistant's own reply.
     */
    private Flux<AnswerPart> offline(String question, Asker asker, Answer answer) {
        return Flux.defer(() -> {
            answer.offline.set(true);
            Lookups.Found found;
            try {
                found = lookups.lookUp(question, asker);
            } catch (RuntimeException e) {
                log.debug("An offline lookup failed: {}", e.toString());
                found = new Lookups.Found(Topic.HELP, null, List.of());
            }
            List<KnowledgeStore.Match> help = found.cards().isEmpty() ? safely(() -> knowledge.search(question, 3)) : List.of();
            List<AnswerPart> parts = new ArrayList<>();
            if (!found.cards().isEmpty()) {
                parts.add(new AnswerPart.Text("I can't answer in my own words right now, so here are " + found.summary() + "."));
                found.cards().forEach(card -> parts.add(new AnswerPart.Found(card)));
            } else if (!help.isEmpty()) {
                KnowledgeStore.Match best = help.getFirst();
                String missed = found.summary() == null ? "" : "I couldn't find " + found.summary() + ". ";
                parts.add(new AnswerPart.Text(missed + "I can't answer in my own words right now; this is from ["
                                              + best.title() + "](" + best.href() + "):\n\n" + excerpt(best.content())));
                parts.add(new AnswerPart.Found(new Card.Reading(help.stream()
                        .map(m -> new Card.Link(m.title(), m.heading(), m.href())).distinct().toList())));
            } else {
                parts.add(new AnswerPart.Text(found.summary() == null
                        ? "I can't answer that right now, and nothing in MarketWave's help covers it. Try the vehicle search, "
                          + "or ask again a little later."
                        : "I couldn't find " + found.summary() + " just now. Try the search with fewer details, or ask again "
                          + "a little later."));
            }
            return Flux.fromIterable(parts);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /** The two help passages closest to the question, for the model to have at hand. */
    private List<KnowledgeStore.Match> background(String question) {
        return safely(() -> knowledge.search(question, 2));
    }

    private static <T> List<T> safely(Supplier<List<T>> lookup) {
        try {
            return lookup.get();
        } catch (RuntimeException e) {
            log.debug("An offline lookup failed: {}", e.toString());
            return List.of();
        }
    }

    /** A piece of help without its "Title: heading" first line, cut at about 600 characters. */
    static String excerpt(String content) {
        String body = content.contains("\n\n") ? content.substring(content.indexOf("\n\n") + 2) : content;
        return body.length() <= 600 ? body : body.substring(0, body.lastIndexOf(' ', 600)) + "…";
    }

    // ── checks ──────────────────────────────────────────────────────────────────────────

    private String clean(String raw) {
        String question = raw == null ? "" : raw.strip().replaceAll("[\\p{Cntrl}&&[^\n\t]]", "");
        if (question.isEmpty()) {
            throw new BadRequestException("EMPTY_QUESTION", "Ask a question first.");
        }
        if (question.length() > properties.maxQuestionChars()) {
            throw new BadRequestException("QUESTION_TOO_LONG",
                    "Keep it to " + properties.maxQuestionChars() + " characters.");
        }
        return question;
    }

    /** The chat, if it's the asker's and still kept; otherwise it doesn't exist for them. */
    private Conversation owned(Asker asker, UUID id) {
        return conversations.find(id)
                .filter(c -> c.expiresAt().isAfter(clock.instant()))
                .filter(c -> asker.isSignedIn()
                        ? asker.userId().equals(c.userId())
                        : c.userId() == null && asker.visitorKey() != null && asker.visitorKey().equals(c.visitorKey()))
                .orElseThrow(() -> new NotFoundException("Conversation", id));
    }

    private int perDay(Asker asker) {
        return asker.isSignedIn() ? properties.signedInPerDay() : properties.anonymousPerDay();
    }

    private Instant expiry(Asker asker, Instant now) {
        return now.plus(asker.isSignedIn() ? properties.keepSignedIn() : properties.keepAnonymous());
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.ofHoursMinutes(5, 30));
    }

    static String title(String question) {
        String line = question.lines().findFirst().orElse(question).strip();
        if (line.length() <= TITLE_CHARS) {
            return line;
        }
        int cut = line.lastIndexOf(' ', TITLE_CHARS);
        return line.substring(0, cut > 20 ? cut : TITLE_CHARS) + "…";
    }
}
