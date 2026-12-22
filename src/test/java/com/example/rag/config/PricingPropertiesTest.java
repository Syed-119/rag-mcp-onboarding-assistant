package com.example.rag.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PricingPropertiesTest {

    @Test
    void pricesInputAndOutputTokensSeparately() {
        PricingProperties haiku = new PricingProperties(0.10, 0.50);

        assertThat(haiku.costUsd(31_365, 4_854)).isCloseTo(0.0056, within(0.00005));
    }

    @Test
    void costsNothingForNoTokens() {
        assertThat(new PricingProperties(0.10, 0.50).costUsd(0, 0)).isZero();
    }
}
