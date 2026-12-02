package org.cdev.uhc.spawn;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnColumnTest {

    @Test
    void safeColumnRequiresSolidDryFirmGroundWithClearHead() {
        assertTrue(column(true, false, false, true, true).isSafe());
        assertFalse(column(false, false, false, true, true).isSafe());
        assertFalse(column(true, true, false, true, true).isSafe());
        assertFalse(column(true, false, true, true, true).isSafe());
        assertFalse(column(true, false, false, false, true).isSafe());
        assertFalse(column(true, false, false, true, false).isSafe());
    }

    @Test
    void convertsSurfaceBlockToFeetPosition() {
        SpawnColumn column = new SpawnColumn(10, -20, 64, true, false, false, true, true);

        assertEquals(new SpawnPoint(10, 65, -20), column.toSpawnPoint());
    }

    @Test
    void squaredDistanceIgnoresYAndUsesHorizontalPlane() {
        SpawnPoint first = new SpawnPoint(0, 64, 0);
        SpawnPoint second = new SpawnPoint(3, 200, 4);

        assertEquals(25L, first.squaredDistanceXZ(second));
    }

    private static SpawnColumn column(
        boolean solid,
        boolean liquid,
        boolean hazardous,
        boolean solidBelow,
        boolean headClear
    ) {
        return new SpawnColumn(0, 0, 64, solid, liquid, hazardous, solidBelow, headClear);
    }
}
