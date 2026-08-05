-- Ads indexed before semantic search have no embedding text (the projection writes it as
-- events arrive). Fill it from what the read model has, so the embedding job can give them
-- vectors now. The seller's description is not stored here: the ad's next event writes the
-- full text, which differs, so the ad is embedded again with it.
UPDATE ad_documents SET embedding_input = concat(
        manufacture_year::text, ' ', brand_name, ' ', model_name,
        ', ' || lower(body_type_name),
        ', ' || replace(lower(fuel_type), '_', ' '),
        ', ' || replace(lower(transmission), '_', ' '),
        ', ' || replace(lower(condition), '_', ' '),
        '. ', title, '.',
        ' ' || category_name || '.',
        CASE WHEN cardinality(features) > 0
             THEN ' Features: ' || replace(lower(array_to_string(features, ', ')), '_', ' ') || '.' END)
WHERE live AND embedding_input IS NULL AND title IS NOT NULL;
