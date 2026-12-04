package com.offerengine.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.offerengine.catalog.OfferCatalog.text;

/** Derives per-program dropdown options from the program's existing offers. */
@Service
public class ProgramContextService {

    private static final Pattern ARRAY = Pattern.compile("^#array\\('([^']*)'\\)$");
    private static final Pattern PLACEHOLDER = Pattern.compile("^\\$\\{([A-Za-z0-9_]+)}$");
    static final String TXN_TYPE = "${TRANSACTION_TRANSACTIONTYPE}";
    static final String CARD_TYPE = "${TRANSACTION_RESOLVED_CARD_TYPE}";
    static final String COUNTRY = "${TRANSACTION_TRANSACTIONCOUNTRY}";
    static final String MCC = "${TRANSACTION_MERCANTCATEGORYCODE}";
    private static final Set<String> TEMPLATE_TYPES = Set.of("BASE", "PROMOTIONAL");

    private final OfferCatalog catalog;

    public ProgramContextService(OfferCatalog catalog) {
        this.catalog = catalog;
    }

    public List<ProgramSummary> programs() {
        Map<String, List<ObjectNode>> byProgram = catalog.offers().stream()
                .filter(o -> !text(o, "PROGRAM_ID").isEmpty())
                .collect(Collectors.groupingBy(o -> text(o, "PROGRAM_ID"), TreeMap::new, Collectors.toList()));
        return byProgram.entrySet().stream()
                .map(e -> new ProgramSummary(e.getKey(), e.getValue().size()))
                .sorted(Comparator.comparingInt(ProgramSummary::offerCount).reversed())
                .toList();
    }

    public record ProgramSummary(String programId, int offerCount) {}

    public Optional<ProgramOptions> options(String programId) {
        List<ObjectNode> offers = catalog.offers().stream()
                .filter(o -> programId.equals(text(o, "PROGRAM_ID")))
                .toList();
        if (offers.isEmpty()) return Optional.empty();
        List<ObjectNode> templ = offers.stream().filter(o -> TEMPLATE_TYPES.contains(text(o, "OFFER_TYPE"))).toList();

        Counter channels = new Counter(), cards = new Counter(), types = new Counter(), countries = new Counter(),
                lists = new Counter(), pointTypes = new Counter(), validity = new Counter(), tenants = new Counter();
        for (ObjectNode o : templ) {
            channels.add(text(o, "CHANNEL_TYPE"));
            pointTypes.add(text(o, "POINT_TYPE"));
            String crit = text(o, "POINT_VALIDITY_CRITERIA");
            if (!crit.isEmpty()) {
                validity.add("NONEXPIRY".equals(crit) ? "0|NONEXPIRY" : text(o, "POINT_VALIDITY").replaceAll("\\.0$", "") + "|" + crit);
            }
            tenants.add(text(o, "SPONSOR_TENANT_ID"));
            for (JsonNode c : conditions(o)) {
                String key = text(c, "key").trim(), value = text(c, "value").trim(), op = text(c, "conditionalOperator");
                if (key.equals(CARD_TYPE) && (op.startsWith("EQUAL"))) cards.add(value);
                if (key.equals(TXN_TYPE) && op.startsWith("EQUAL") && isCode(value)) types.add(value.toUpperCase(Locale.ROOT));
                if (key.equals(COUNTRY) && op.startsWith("EQUAL")) countries.add(value.toUpperCase(Locale.ROOT));
                Matcher am = ARRAY.matcher(key);
                if (am.matches() && value.startsWith(TXN_TYPE)) {
                    for (String t : am.group(1).split(",")) if (isCode(t.trim())) types.add(t.trim().toUpperCase(Locale.ROOT));
                }
                Matcher pm = PLACEHOLDER.matcher(key);
                if (pm.matches() && value.equals(MCC) && (op.equals("CONTAINS") || op.equals("DOES_NOT_CONTAIN"))) {
                    lists.add(pm.group(1));
                }
            }
        }
        return Optional.of(new ProgramOptions(programId, tenants.top().stream().findFirst().orElse(""), offers.size(),
                channels.top(), cards.top(), types.top(), countries.top(), lists.top(), pointTypes.top(), validity.top()));
    }

    /** Alphabetic codes such as POS/ECOM; numeric transaction codes are program-internal and not offered to ops. */
    private static boolean isCode(String v) {
        return v.matches("[A-Za-z][A-Za-z_]{1,30}") && !v.equalsIgnoreCase("NA");
    }

    static List<JsonNode> conditions(JsonNode offer) {
        List<JsonNode> out = new ArrayList<>();
        offer.path("RULES").forEach(r -> r.path("conditions").forEach(out::add));
        offer.path("CONDITION").forEach(out::add);
        return out;
    }

    /** Small frequency counter: values in descending order of use. */
    static final class Counter {
        private final Map<String, Integer> m = new HashMap<>();
        void add(String v) { if (v != null && !v.isBlank()) m.merge(v, 1, Integer::sum); }
        List<String> top() {
            return m.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .map(Map.Entry::getKey).collect(Collectors.toList());
        }
        @SuppressWarnings("unused") Function<String, Integer> count() { return k -> m.getOrDefault(k, 0); }
    }
}
