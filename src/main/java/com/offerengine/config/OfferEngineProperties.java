package com.offerengine.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * All engine settings live under {@code offer-engine.*}. Nothing program-, tenant- or bank-specific
 * is hard-coded: program context is derived from the loaded offer export (or the real backend later).
 */
@ConfigurationProperties(prefix = "offer-engine")
public class OfferEngineProperties {

    private final Data data = new Data();
    private final Llm llm = new Llm();
    private final Backend backend = new Backend();
    private final Security security = new Security();
    /** Time zone used to turn business dates into START_DATE / END_DATE epoch millis. */
    private String timezone = "Asia/Kolkata";
    /** Pattern id -> lifecycle status (DISCOVERED, NEEDS_REVIEW, VERIFIED, DEPRECATED). */
    private Map<String, String> patternStatus = new LinkedHashMap<>();

    public Data getData() { return data; }
    public Llm getLlm() { return llm; }
    public Backend getBackend() { return backend; }
    public Security getSecurity() { return security; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public Map<String, String> getPatternStatus() { return patternStatus; }
    public void setPatternStatus(Map<String, String> patternStatus) { this.patternStatus = patternStatus; }

    public static class Data {
        /** Mongo-shell export of offers (e.g. Offers.txt). Empty = use bundled synthetic sample. */
        private String offersPath = "";
        /** Mongo-shell export of offer keywords (e.g. Keyword.txt). Empty = use bundled synthetic sample. */
        private String keywordsPath = "";
        public String getOffersPath() { return offersPath; }
        public void setOffersPath(String offersPath) { this.offersPath = offersPath; }
        public String getKeywordsPath() { return keywordsPath; }
        public void setKeywordsPath(String keywordsPath) { this.keywordsPath = keywordsPath; }
    }

    public static class Llm {
        /** When false (default) the deterministic rule-based parser is used. */
        private boolean enabled = false;
        private String model = "claude-opus-5-5";
        private long maxTokens = 4000;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public long getMaxTokens() { return maxTokens; }
        public void setMaxTokens(long maxTokens) { this.maxTokens = maxTokens; }
    }

    public static class Backend {
        /** stub (default, nothing leaves the engine) or http (calls the existing offer service). */
        private String mode = "stub";
        private String baseUrl = "";
        /** Placeholder paths: the real contract must be confirmed with the backend owner. */
        private String validatePath = "/offers/validate";
        private String createPath = "/offers";
        private int timeoutSeconds = 15;
        public String getMode() { return mode; }
        public void setMode(String mode) { this.mode = mode; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getValidatePath() { return validatePath; }
        public void setValidatePath(String validatePath) { this.validatePath = validatePath; }
        public String getCreatePath() { return createPath; }
        public void setCreatePath(String createPath) { this.createPath = createPath; }
        public int getTimeoutSeconds() { return timeoutSeconds; }
        public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    }

    public static class Security {
        /** Programs the caller may work on. Empty = all programs (development only). */
        private List<String> allowedPrograms = new ArrayList<>();
        /** Enforce maker-checker: the approver must differ from the draft creator. */
        private boolean makerChecker = true;
        public List<String> getAllowedPrograms() { return allowedPrograms; }
        public void setAllowedPrograms(List<String> allowedPrograms) { this.allowedPrograms = allowedPrograms; }
        public boolean isMakerChecker() { return makerChecker; }
        public void setMakerChecker(boolean makerChecker) { this.makerChecker = makerChecker; }
    }
}
