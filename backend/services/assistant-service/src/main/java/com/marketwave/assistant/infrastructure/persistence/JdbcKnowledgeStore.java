package com.marketwave.assistant.infrastructure.persistence;

import com.marketwave.assistant.application.port.KnowledgeStore;
import com.marketwave.assistant.domain.Article;
import com.marketwave.assistant.domain.Chunker;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The assistant's library in Postgres: full text (pieces with most of the question's words) and
 * pgvector (pieces close in meaning), ranked together by reciprocal rank.
 */
@Repository
public class JdbcKnowledgeStore implements KnowledgeStore {

    /** Matches by meaning further than this (cosine distance) are about something else. */
    static final double MAX_DISTANCE = 0.45;
    private static final int CANDIDATES = 20;

    /**
     * Pieces with at least half of the question's words (after stemming and dropping "the",
     * "how" and the like): "EV charging station in Colombo" finds the stations help, not every
     * piece that mentions Colombo. Most words first, then the usual rank.
     */
    private static final String WORDS = """
            question AS (
                SELECT lexemes,
                       to_tsquery('simple', array_to_string(ARRAY(SELECT quote_literal(l) FROM unnest(lexemes) l), ' | ')) AS query
                FROM (SELECT tsvector_to_array(to_tsvector('english', :question)) AS lexemes) asked
            ),
            words AS (
                SELECT id, row_number() OVER (ORDER BY hits DESC, score DESC) AS rank
                FROM (
                    SELECT c.id, ts_rank_cd(c.search_vector, q.query) AS score, cardinality(q.lexemes) AS asked,
                           (SELECT count(*) FROM unnest(q.lexemes) l
                             WHERE c.search_vector @@ to_tsquery('simple', quote_literal(l))) AS hits
                    FROM knowledge_chunks c, question q
                    WHERE cardinality(q.lexemes) > 0 AND c.search_vector @@ q.query
                ) scored
                WHERE hits * 2 >= asked
                ORDER BY rank LIMIT %d
            )""".formatted(CANDIDATES);

    private static final String MEANING = """
            meaning AS (
                SELECT id, row_number() OVER (ORDER BY embedding <=> CAST(:vector AS vector)) AS rank
                FROM knowledge_chunks
                WHERE embedding IS NOT NULL AND embedding_model = :model
                  AND embedding <=> CAST(:vector AS vector) < %s
                ORDER BY embedding <=> CAST(:vector AS vector) LIMIT %d
            )""".formatted(MAX_DISTANCE, CANDIDATES);

    private final JdbcClient jdbc;

    public JdbcKnowledgeStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public boolean replace(Article article, List<Chunker.Piece> pieces, Instant now) {
        Map<Integer, String> stored = new HashMap<>();
        jdbc.sql("SELECT chunk_index, content_hash FROM knowledge_chunks WHERE article_key = :key")
                .param("key", article.key())
                .query(rs -> {
                    stored.put(rs.getInt("chunk_index"), rs.getString("content_hash"));
                });
        boolean changed = false;
        for (int index = 0; index < pieces.size(); index++) {
            Chunker.Piece piece = pieces.get(index);
            String hash = sha256(piece.text());
            boolean same = hash.equals(stored.get(index));
            changed |= !same;
            jdbc.sql("""
                            INSERT INTO knowledge_chunks (source, article_key, title, href, heading, chunk_index, content,
                                                          content_hash, updated_at)
                            VALUES (:source, :key, :title, :href, :heading, :index, :content, :hash, :now)
                            ON CONFLICT (article_key, chunk_index) DO UPDATE SET
                                title = EXCLUDED.title, href = EXCLUDED.href, heading = EXCLUDED.heading,
                                content = EXCLUDED.content, content_hash = EXCLUDED.content_hash, updated_at = EXCLUDED.updated_at,
                                -- New words need a new vector.
                                embedding = CASE WHEN knowledge_chunks.content_hash = EXCLUDED.content_hash
                                                 THEN knowledge_chunks.embedding END,
                                embedding_model = CASE WHEN knowledge_chunks.content_hash = EXCLUDED.content_hash
                                                       THEN knowledge_chunks.embedding_model END
                            """)
                    .param("source", article.source().name()).param("key", article.key()).param("title", article.title())
                    .param("href", article.href()).param("heading", piece.heading()).param("index", index)
                    .param("content", piece.text()).param("hash", hash).param("now", Timestamp.from(now))
                    .update();
        }
        int removed = jdbc.sql("DELETE FROM knowledge_chunks WHERE article_key = :key AND chunk_index >= :count")
                .param("key", article.key()).param("count", pieces.size()).update();
        return changed || removed > 0;
    }

    @Override
    public void remove(String key) {
        jdbc.sql("DELETE FROM knowledge_chunks WHERE article_key = :key").param("key", key).update();
    }

    @Override
    public Set<String> keys(Article.Source source) {
        return new HashSet<>(jdbc.sql("SELECT DISTINCT article_key FROM knowledge_chunks WHERE source = :source")
                .param("source", source.name()).query(String.class).list());
    }

    @Override
    public List<Pending> unembedded(String model, int limit) {
        return jdbc.sql("""
                        SELECT id, content FROM knowledge_chunks
                        WHERE embedding IS NULL OR embedding_model IS DISTINCT FROM :model
                        ORDER BY id LIMIT :limit
                        """)
                .param("model", model).param("limit", limit)
                .query((rs, row) -> new Pending(rs.getLong("id"), rs.getString("content")))
                .list();
    }

    @Override
    public void saveVector(long id, float[] vector, String model) {
        jdbc.sql("UPDATE knowledge_chunks SET embedding = CAST(:vector AS vector), embedding_model = :model WHERE id = :id")
                .param("id", id).param("vector", literal(vector)).param("model", model)
                .update();
    }

    @Override
    public List<Match> search(String question, float[] vector, String model, int limit) {
        boolean meaning = vector != null && model != null;
        String candidates = meaning
                ? "WITH " + WORDS + ", " + MEANING + ", ranked AS (SELECT * FROM words UNION ALL SELECT * FROM meaning)"
                : "WITH " + WORDS + ", ranked AS (SELECT * FROM words)";
        var statement = jdbc.sql(candidates + """
                        , fused AS (SELECT id, sum(1.0 / (60 + rank)) AS score FROM ranked GROUP BY id),
                        best AS (
                            SELECT DISTINCT ON (c.article_key) c.title, c.href, c.heading, c.content, f.score
                            FROM fused f JOIN knowledge_chunks c ON c.id = f.id
                            ORDER BY c.article_key, f.score DESC
                        )
                        SELECT title, href, heading, content FROM best ORDER BY score DESC LIMIT :limit
                        """)
                .param("question", question).param("limit", limit);
        if (meaning) {
            statement = statement.param("vector", literal(vector)).param("model", model);
        }
        return statement.query((rs, row) -> new Match(rs.getString("title"), rs.getString("href"), rs.getString("heading"),
                rs.getString("content"))).list();
    }

    /** pgvector's text form, '[0.1,0.2,...]', for binding a vector as a parameter. */
    static String literal(float[] vector) {
        StringBuilder text = new StringBuilder(vector.length * 10).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(vector[i]);
        }
        return text.append(']').toString();
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
