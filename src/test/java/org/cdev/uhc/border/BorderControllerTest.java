package org.cdev.uhc.border;

import org.bukkit.WorldBorder;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BorderControllerTest {

    @Test
    void applyInitialCentersTheBorderAndSetsTheInitialSize() {
        RecordingBorder border = new RecordingBorder();
        BorderController controller = controller(border, new BorderConfig(4000, 100, 600));

        assertTrue(controller.applyInitial());

        assertEquals(List.of("setCenter(0.0,0.0)", "setSize(4000.0)"), border.calls);
    }

    @Test
    void startShrinkUsesFinalSizeAndDuration() {
        RecordingBorder border = new RecordingBorder();
        BorderController controller = controller(border, new BorderConfig(4000, 100, 600));

        assertTrue(controller.startShrink());

        assertEquals(List.of("changeSize(100.0,12000)"), border.calls);
    }

    @Test
    void missingWorldIsANoOp() {
        BorderController controller = new BorderController(
            () -> null,
            BorderConfig.defaults(),
            0,
            0
        );

        assertFalse(controller.applyInitial());
        assertFalse(controller.startShrink());
    }

    private static BorderController controller(RecordingBorder border, BorderConfig config) {
        return new BorderController(() -> border.proxy, config, 0, 0);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0.0;
        }
        if (type == float.class) {
            return 0.0f;
        }
        return null;
    }

    private static final class RecordingBorder {
        private final List<String> calls = new ArrayList<>();
        private final WorldBorder proxy = (WorldBorder) Proxy.newProxyInstance(
            WorldBorder.class.getClassLoader(),
            new Class<?>[]{WorldBorder.class},
            (instance, method, args) -> {
                switch (method.getName()) {
                    case "setCenter" -> {
                        calls.add("setCenter(" + args[0] + "," + args[1] + ")");
                        return null;
                    }
                    case "changeSize" -> {
                        calls.add("changeSize(" + args[0]
                            + (args.length > 1 ? "," + args[1] : "")
                            + ")");
                        return null;
                    }
                    case "setSize" -> {
                        calls.add("setSize(" + args[0] + ")");
                        return null;
                    }
                    default -> {
                        return defaultValue(method.getReturnType());
                    }
                }
            }
        );
    }
}
