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
}
