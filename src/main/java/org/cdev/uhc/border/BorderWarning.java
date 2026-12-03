package org.cdev.uhc.border;

/**
 * Notice broadcast before the world border starts shrinking.
 */
public enum BorderWarning {

    FIVE_MINUTES(5 * 60),
    ONE_MINUTE(60),
    TEN_SECONDS(10);

    private final int secondsBefore;

    BorderWarning(int secondsBefore) {
        this.secondsBefore = secondsBefore;
    }

    /**
     * Returns how many seconds before the shrink this notice is sent.
     *
     * @return seconds before the border starts shrinking
     */
    public int secondsBefore() {
        return secondsBefore;
    }
}
