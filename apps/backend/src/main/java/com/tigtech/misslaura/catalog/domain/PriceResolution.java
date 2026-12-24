package com.tigtech.misslaura.catalog.domain;

/**
 * Where a service's price and deposit come from. Price: the client's own price for the service, else the group's, else the
 * catalog's. Deposit: the client's own deposit for the service, else her general deposit, else the group's, else the catalog's.
 */
public final class PriceResolution {

    private PriceResolution() {
    }

    public static int effectivePrice(int catalogCents, Integer groupCents, Integer clientCents) {
        if (clientCents != null) {
            return clientCents;
        }
        return groupCents != null ? groupCents : catalogCents;
    }

    /** The deposit is never more than the price. */
    public static int effectiveDeposit(int catalogCents, Integer groupCents, Integer clientGeneralCents, Integer clientServiceCents, int priceCents) {
        int deposit = catalogCents;
        if (clientServiceCents != null) {
            deposit = clientServiceCents;
        } else if (clientGeneralCents != null) {
            deposit = clientGeneralCents;
        } else if (groupCents != null) {
            deposit = groupCents;
        }
        return Math.max(0, Math.min(deposit, priceCents));
    }
}
