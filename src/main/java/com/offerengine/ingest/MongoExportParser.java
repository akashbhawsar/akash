package com.offerengine.ingest;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Parses Mongo-shell style exports (Robo3T / mongo shell "pretty" output) into plain JSON objects.
 * Handles {@code NumberLong(..)}, {@code NumberInt(..)}, {@code NumberDecimal(..)}, {@code ObjectId("..")},
 * {@code ISODate("..")} and the {@code /* n *\/} record separators. The export may contain one or many
 * top-level arrays/objects. Source records are never modified on disk.
 */
public final class MongoExportParser {

    private static final Pattern RECORD_COMMENT = Pattern.compile("/\\*\\s*\\d+\\s*\\*/");
    private static final Pattern NUMBER_WRAPPER =
            Pattern.compile("(?:NumberLong|NumberInt|NumberDecimal)\\(\\s*\"?(-?[0-9.]+(?:[eE][-+]?[0-9]+)?)\"?\\s*\\)");
    private static final Pattern OBJECT_ID = Pattern.compile("ObjectId\\(\\s*\"([^\"]*)\"\\s*\\)");
    private static final Pattern ISO_DATE = Pattern.compile("ISODate\\(\\s*\"([^\"]*)\"\\s*\\)");

    private final ObjectMapper mapper;

    public MongoExportParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** Converts shell syntax to strict JSON text. Exposed for tests. */
    public static String normalise(String raw) {
        String t = RECORD_COMMENT.matcher(raw).replaceAll("");
        t = NUMBER_WRAPPER.matcher(t).replaceAll("$1");
        t = OBJECT_ID.matcher(t).replaceAll("\"$1\"");
        t = ISO_DATE.matcher(t).replaceAll("\"$1\"");
        return t;
    }

    public List<ObjectNode> parse(String raw) throws IOException {
        List<ObjectNode> out = new ArrayList<>();
        try (JsonParser p = mapper.getFactory().createParser(normalise(raw))) {
            JsonToken tok;
            while ((tok = p.nextToken()) != null) {
                if (tok == JsonToken.START_ARRAY || tok == JsonToken.START_OBJECT) {
                    JsonNode node = mapper.readTree(p);
                    if (node.isArray()) {
                        node.forEach(n -> { if (n.isObject()) out.add((ObjectNode) n); });
                    } else if (node.isObject()) {
                        out.add((ObjectNode) node);
                    }
                }
            }
        }
        return out;
    }
}
