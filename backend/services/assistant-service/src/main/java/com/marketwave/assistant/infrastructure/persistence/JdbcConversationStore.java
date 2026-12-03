package com.marketwave.assistant.infrastructure.persistence;

import com.marketwave.assistant.application.port.ConversationStore;
import com.marketwave.assistant.domain.Card;
import com.marketwave.assistant.domain.Turn;
import com.marketwave.commons.core.id.UuidV7;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcConversationStore implements ConversationStore {

    private static final TypeReference<List<Card>> CARDS = new TypeReference<>() {
    };

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public JdbcConversationStore(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Conversation create(UUID userId, String visitorKey, String title, Instant now, Instant expiresAt) {
        UUID id = UuidV7.generate();
        jdbc.sql("""
                        INSERT INTO assistant_conversations (id, user_id, visitor_key, title, created_at, updated_at, expires_at)
                        VALUES (:id, :user, :visitor, :title, :now, :now, :expires)
                        """)
                .param("id", id).param("user", userId).param("visitor", userId == null ? visitorKey : null)
                .param("title", title).param("now", Timestamp.from(now)).param("expires", Timestamp.from(expiresAt))
                .update();
        return new Conversation(id, userId, userId == null ? visitorKey : null, title, now, now, expiresAt);
    }

    @Override
    public Optional<Conversation> find(UUID id) {
        return jdbc.sql("SELECT * FROM assistant_conversations WHERE id = :id").param("id", id)
                .query(JdbcConversationStore::conversation).optional();
    }

    @Override
    public UUID addQuestion(UUID conversationId, String text, Instant now) {
        return add(conversationId, Turn.Role.USER, text, List.of(), null, now);
    }

    @Override
    public UUID addAnswer(UUID conversationId, String text, List<Card> cards, Written written, Instant now) {
        return add(conversationId, Turn.Role.ASSISTANT, text, cards, written, now);
    }

    private UUID add(UUID conversationId, Turn.Role role, String text, List<Card> cards, Written written, Instant now) {
        UUID id = UuidV7.generate();
        jdbc.sql("""
                        INSERT INTO assistant_messages (id, conversation_id, role, content, cards, tools, model, prompt_tokens,
                                                        completion_tokens, offline, created_at)
                        VALUES (:id, :conversation, :role, :content, CAST(:cards AS jsonb), CAST(:tools AS text[]), :model,
                                :promptTokens, :completionTokens, :offline, :now)
                        """)
                .param("id", id).param("conversation", conversationId).param("role", role.name()).param("content", text)
                .param("cards", json.writerFor(CARDS).writeValueAsString(cards))
                .param("tools", written == null ? "{}" : "{" + String.join(",", written.tools()) + "}")
                .param("model", written == null ? null : written.model())
                .param("promptTokens", written == null ? null : written.promptTokens())
                .param("completionTokens", written == null ? null : written.completionTokens())
                .param("offline", written != null && written.offline())
                .param("now", Timestamp.from(now))
                .update();
        return id;
    }

    @Override
    public void touch(UUID conversationId, Instant now, Instant expiresAt) {
        jdbc.sql("UPDATE assistant_conversations SET updated_at = :now, expires_at = :expires WHERE id = :id")
                .param("id", conversationId).param("now", Timestamp.from(now)).param("expires", Timestamp.from(expiresAt))
                .update();
    }

    @Override
    public List<Turn> recentTurns(UUID conversationId, int limit) {
        List<Turn> newestFirst = jdbc.sql("""
                        SELECT role, content FROM assistant_messages WHERE conversation_id = :id
                        ORDER BY created_at DESC, id DESC LIMIT :limit
                        """)
                .param("id", conversationId).param("limit", limit)
                .query((rs, row) -> new Turn(Turn.Role.valueOf(rs.getString("role")), rs.getString("content")))
                .list();
        List<Turn> turns = new ArrayList<>(newestFirst);
        Collections.reverse(turns);
        return turns;
    }

    @Override
    public List<Conversation> forUser(UUID userId, int limit) {
        return jdbc.sql("""
                        SELECT * FROM assistant_conversations WHERE user_id = :user AND expires_at > now()
                        ORDER BY updated_at DESC LIMIT :limit
                        """)
                .param("user", userId).param("limit", limit)
                .query(JdbcConversationStore::conversation).list();
    }

    @Override
    public List<Message> messages(UUID conversationId) {
        return jdbc.sql("""
                        SELECT id, role, content, cards::text AS cards, created_at FROM assistant_messages
                        WHERE conversation_id = :id ORDER BY created_at, id
                        """)
                .param("id", conversationId)
                .query((rs, row) -> new Message(rs.getObject("id", UUID.class), Turn.Role.valueOf(rs.getString("role")),
                        rs.getString("content"), json.readValue(rs.getString("cards"), CARDS),
                        rs.getTimestamp("created_at").toInstant()))
                .list();
    }

    @Override
    public void delete(UUID conversationId) {
        jdbc.sql("DELETE FROM assistant_conversations WHERE id = :id").param("id", conversationId).update();
    }

    @Override
    public int purgeExpired(Instant now) {
        return jdbc.sql("DELETE FROM assistant_conversations WHERE expires_at <= :now").param("now", Timestamp.from(now))
                .update();
    }

    private static Conversation conversation(ResultSet rs, int row) throws SQLException {
        return new Conversation(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                rs.getString("visitor_key"), rs.getString("title"), rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant(), rs.getTimestamp("expires_at").toInstant());
    }
}
