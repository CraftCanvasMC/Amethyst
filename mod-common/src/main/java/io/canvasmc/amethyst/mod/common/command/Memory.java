package io.canvasmc.amethyst.mod.common.command;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import org.jspecify.annotations.Nullable;

public final class Memory {

    private Memory() {
    }

    public static long used() {
        final Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    @Nullable
    public static HotSpotDiagnosticMXBean hotSpot() {
        try {
            return ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        } catch (final RuntimeException | LinkageError _) {
            return null;
        }
    }

    public static boolean explicitGcDisabled() {
        final HotSpotDiagnosticMXBean bean = hotSpot();
        if (bean == null) {
            return false;
        }

        try {
            return Boolean.parseBoolean(bean.getVMOption("DisableExplicitGC").getValue());
        } catch (final IllegalArgumentException _) {
            return false;
        }
    }
}
