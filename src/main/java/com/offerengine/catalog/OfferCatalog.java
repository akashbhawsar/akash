package com.offerengine.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.offerengine.config.OfferEngineProperties;
import com.offerengine.ingest.MongoExportParser;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Read-only view of the existing offers and the keyword catalogue.
 * Loads the real Mongo exports from configured paths; falls back to the bundled synthetic sample
 * (clearly flagged) so the app runs without any customer data.
 */
@Component
public class OfferCatalog {
    private static final Logger log = LoggerFactory.getLogger(OfferCatalog.class);

    private final OfferEngineProperties props;
    private final MongoExportParser parser;
    private List<ObjectNode> offers = List.of();
    private final Map<String, ObjectNode> offersById = new LinkedHashMap<>();
    private final Map<String, ObjectNode> keywords = new LinkedHashMap<>();
    private boolean sampleData;

    public OfferCatalog(OfferEngineProperties props, ObjectMapper mapper) {
        this.props = props;
        this.parser = new MongoExportParser(mapper);
    }

    @PostConstruct
    public void load() throws IOException {
        String offersPath = props.getData().getOffersPath();
        String keywordsPath = props.getData().getKeywordsPath();
        boolean real = !offersPath.isBlank() && Files.exists(Path.of(offersPath))
                && !keywordsPath.isBlank() && Files.exists(Path.of(keywordsPath));
        if (real) {
            load(Files.readString(Path.of(offersPath)), Files.readString(Path.of(keywordsPath)));
            sampleData = false;
            log.info("Loaded {} offers and {} keywords from configured exports", offers.size(), keywords.size());
        } else {
            load(resource("sample-data/offers-sample.txt"), resource("sample-data/keywords-sample.txt"));
            sampleData = true;
            log.warn("Offer/keyword exports not configured or not found; using SYNTHETIC SAMPLE data ({} offers)", offers.size());
        }
    }

    /** Visible for tests. */
    public void load(String offersText, String keywordsText) throws IOException {
        offers = List.copyOf(parser.parse(offersText));
        offersById.clear();
        for (ObjectNode o : offers) {
            offersById.put(text(o, "_id"), o);
        }
        keywords.clear();
        for (ObjectNode k : parser.parse(keywordsText)) {
            String name = text(k, "KEYWORD");
            if (!name.isEmpty()) keywords.putIfAbsent(name.toUpperCase(Locale.ROOT), k);
        }
    }

    private static String resource(String path) throws IOException {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static String text(JsonNode n, String field) {
        JsonNode v = n == null ? null : n.get(field);
        return v == null || v.isNull() ? "" : v.asText();
    }

    public List<ObjectNode> offers() { return offers; }
    public Optional<ObjectNode> offer(String id) { return Optional.ofNullable(offersById.get(id)); }
    public boolean isSampleData() { return sampleData; }
    public int keywordCount() { return keywords.size(); }

    /** Engine lookup is case-insensitive ({@code findByKeywordIgnoreCase}). */
    public Optional<ObjectNode> keyword(String name) {
        return Optional.ofNullable(keywords.get(name.toUpperCase(Locale.ROOT)));
    }

    public Collection<ObjectNode> keywords() { return keywords.values(); }

    public boolean isVirtual(String keyword) {
        return keyword(keyword).map(k -> k.path("VIRTUAL").asBoolean(false)).orElse(false);
    }

    public String service(String keyword) {
        return keyword(keyword).map(k -> text(k, "SERVICE")).orElse("");
    }
}
