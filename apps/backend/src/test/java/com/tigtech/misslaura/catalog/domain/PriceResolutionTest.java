package com.tigtech.misslaura.catalog.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PriceResolutionTest {

    @Test
    void theCatalogPriceAppliesWithoutOverrides() {
        assertThat(PriceResolution.effectivePrice(45000, null, null)).isEqualTo(45000);
    }

    @Test
    void theGroupPriceBeatsTheCatalogPrice() {
        assertThat(PriceResolution.effectivePrice(45000, 40000, null)).isEqualTo(40000);
    }

    @Test
    void theClientPriceBeatsTheGroupAndCatalogPrice() {
        assertThat(PriceResolution.effectivePrice(45000, 40000, 35000)).isEqualTo(35000);
    }

    @Test
    void aFreePriceIsStillAnOverride() {
        assertThat(PriceResolution.effectivePrice(45000, 0, null)).isZero();
    }

    @Test
    void theDepositComesFromTheClientsServicePriceThenHerGeneralDepositThenTheGroupThenTheCatalog() {
        assertThat(PriceResolution.effectiveDeposit(10000, null, null, null, 45000)).isEqualTo(10000);
        assertThat(PriceResolution.effectiveDeposit(10000, 8000, null, null, 45000)).isEqualTo(8000);
        assertThat(PriceResolution.effectiveDeposit(10000, 8000, 5000, null, 45000)).isEqualTo(5000);
        assertThat(PriceResolution.effectiveDeposit(10000, 8000, 5000, 2000, 45000)).isEqualTo(2000);
    }

    @Test
    void aClientWithNoDepositOverridesAGroupDeposit() {
        assertThat(PriceResolution.effectiveDeposit(10000, 8000, 0, null, 45000)).isZero();
    }

    @Test
    void theDepositIsNeverMoreThanThePrice() {
        assertThat(PriceResolution.effectiveDeposit(10000, null, null, null, 6000)).isEqualTo(6000);
    }
}
