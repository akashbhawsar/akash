package com.offerengine.catalog;

import java.util.List;

/**
 * Choices ops may pick for one program. Every value was observed in that program's existing offers;
 * nothing is invented. {@code offerCount} tells how much evidence there is.
 */
public record ProgramOptions(
        String programId,
        String sponsorTenantId,
        int offerCount,
        List<String> channels,
        List<String> cardTypes,
        List<String> transactionTypes,
        List<String> countries,
        List<String> merchantCategoryLists,
        List<String> pointTypes,
        List<String> validityOptions) {
}
