package com.marketwave.search.application.port;

import com.marketwave.search.domain.query.Vocabulary.MakeModel;

import java.util.List;

/** The makes and models that are listed now, which the query interpreter should recognise. */
public interface VocabularySource {

    List<MakeModel> listedModels();
}
