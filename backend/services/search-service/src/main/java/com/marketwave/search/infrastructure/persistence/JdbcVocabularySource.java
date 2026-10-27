package com.marketwave.search.infrastructure.persistence;

import com.marketwave.search.application.port.VocabularySource;
import com.marketwave.search.domain.query.Vocabulary.MakeModel;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcVocabularySource implements VocabularySource {

    private final JdbcClient jdbc;

    public JdbcVocabularySource(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<MakeModel> listedModels() {
        return jdbc.sql("""
                        SELECT DISTINCT brand_slug, brand_name, model_slug, model_name FROM ad_documents
                        WHERE live AND brand_slug IS NOT NULL AND model_slug IS NOT NULL
                        """)
                .query((rs, rowNum) -> new MakeModel(rs.getString("brand_slug"), rs.getString("brand_name"),
                        rs.getString("model_slug"), rs.getString("model_name")))
                .list();
    }
}
