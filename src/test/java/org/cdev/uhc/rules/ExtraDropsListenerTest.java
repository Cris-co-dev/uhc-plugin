package org.cdev.uhc.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExtraDropsListenerTest {

    @Test
    void calculatesAdditionalChanceToDoubleVanillaAppleProbability() {
        double vanillaChance = 0.005;

        assertEquals(
            (vanillaChance * 2 - vanillaChance) / (1 - vanillaChance),
            ExtraDropsListener.additionalAppleChance(vanillaChance, 2)
        );
        assertEquals(0, ExtraDropsListener.additionalAppleChance(vanillaChance, 1));
    }
}
