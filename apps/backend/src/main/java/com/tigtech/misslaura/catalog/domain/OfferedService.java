package com.tigtech.misslaura.catalog.domain;

/** A service as one group offers it: the catalog data with the price and deposit that group charges. */
public record OfferedService(ServiceView service, int priceCents, int depositCents) {

    /**
     * The same service as a known client gets it: her own price for it beats the group's and catalog's; her own
     * deposit for it, else her general deposit, else the group's deposit. The deposit is never more than the price.
     */
    public OfferedService forClient(Integer clientPriceCents, Integer clientServiceDepositCents, Integer clientDepositCents) {
        int price = PriceResolution.effectivePrice(priceCents, null, clientPriceCents);
        int deposit = PriceResolution.effectiveDeposit(depositCents, null, clientDepositCents, clientServiceDepositCents, price);
        return new OfferedService(service, price, deposit);
    }
}
