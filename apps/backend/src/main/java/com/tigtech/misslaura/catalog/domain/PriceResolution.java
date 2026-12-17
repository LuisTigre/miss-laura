package com.tigtech.misslaura.catalog.domain;

/** Where a service's price comes from: the client's own price, else the group's price, else the catalog price. */
public final class PriceResolution {

    private PriceResolution() {
    }

    public static int effectivePrice(int catalogCents, Integer groupCents, Integer clientCents) {
        if (clientCents != null) {
            return clientCents;
        }
        return groupCents != null ? groupCents : catalogCents;
    }
}
