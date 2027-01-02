package io.canvasmc.amethyst.environment;

import com.sun.management.OperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

// host reads for the environment modules, every one falls back instead of throwing
public final class HostProbe {

    static final String OS = System.getProperty("os.name", "unknown");
    static final boolean IS_LINUX = OS.toLowerCase(Locale.ROOT).contains("linux");
    static final boolean IS_MAC = OS.toLowerCase(Locale.ROOT).contains("mac");

    private static final Path CPU_INFO = Path.of("/proc/cpuinfo");
    private static final Path MEM_INFO = Path.of("/proc/meminfo");
    private static final Pattern SPACE_COLON_SPACE = Pattern.compile("\\s+:\\s");
    private static final Pattern MEM_INFO_VALUE = Pattern.compile("^(\\w+):\\s*(\\d+) kB$");
    private static final OperatingSystemMXBean OS_BEAN =
        (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();

    private HostProbe() {
    }

    public static String cpuModel() {
        for (final String line : lines(CPU_INFO)) {
            final String[] split = SPACE_COLON_SPACE.split(line);
            if (split.length > 1 && (split[0].equals("model name") || split[0].equals("Processor"))) {
                return split[1];
            }
        }

        if (OS.toLowerCase(Locale.ROOT).contains("windows")) {
            final String name = exec("powershell", "-NoProfile", "-Command", "(Get-CimInstance Win32_Processor).Name");
            if (name != null && !name.isBlank()) {
                return name.lines().findFirst().orElse("").trim();
            }
        }

        if (IS_MAC) {
            final String name = exec("sysctl", "-n", "machdep.cpu.brand_string");
            if (name != null) {
                return name;
            }
        }

        return "";
    }

    public static long totalMemory() {
        for (final String line : lines(MEM_INFO)) {
            final Matcher matcher = MEM_INFO_VALUE.matcher(line);
            if (matcher.matches() && matcher.group(1).equals("MemTotal")) {
                return Long.parseLong(matcher.group(2)) * 1024L;
            }
        }

        return OS_BEAN.getTotalMemorySize();
    }

    public static long availableMemory() {
        boolean present = false;
        long free = 0L;
        long buffers = 0L;
        long cached = 0L;
        long reclaimable = 0L;
        for (final String line : lines(MEM_INFO)) {
            final Matcher matcher = MEM_INFO_VALUE.matcher(line);
            if (!matcher.matches()) {
                continue;
            }

            present = true;
            final long value = Long.parseLong(matcher.group(2)) * 1024L;
            switch (matcher.group(1)) {
                case "MemAvailable" -> {
                    return value;
                }
                case "MemFree" -> free = value;
                case "Buffers" -> buffers = value;
                case "Cached" -> cached = value;
                case "SReclaimable" -> reclaimable = value;
                default -> { }
            }
        }

        return present ? free + buffers + cached + reclaimable : OS_BEAN.getFreeMemorySize();
    }

    static double maxFrequencyMhz() {
        final Path frequency = Path.of("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq");
        return IS_LINUX ? parse(firstLine(frequency), 0L) / 1000.0 : 0.0;
    }

    static String distribution() {
        if (IS_LINUX) {
            return lines(Path.of("/etc/os-release")).stream()
                .filter((line) -> line.startsWith("PRETTY_NAME="))
                .map((line) -> line.substring("PRETTY_NAME=".length()).replace("\"", ""))
                .findFirst()
                .orElse(OS);
        }

        if (!IS_MAC) {
            return OS;
        }

        final String version = exec("sw_vers", "-productVersion");
        return version == null ? OS : "macOS " + version;
    }

    static List<String> lines(final Path path) {
        try {
            return Files.isReadable(path) ? Files.readAllLines(path) : List.of();
        } catch (final IOException _) {
            return List.of();
        }
    }

    @Nullable
    static String firstLine(final Path path) {
        final List<String> lines = lines(path);
        return lines.isEmpty() ? null : lines.getFirst();
    }

    static long parse(
        @Nullable
        final String value,
        final long fallback
    ) {
        try {
            return value == null ? fallback : Long.parseLong(value.trim());
        } catch (final NumberFormatException _) {
            return fallback;
        }
    }

    @Nullable
    static String exec(final String... command) {
        try {
            final Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            if (!process.waitFor(2L, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return null;
            }

            return new String(process.getInputStream().readAllBytes()).trim();
        } catch (final IOException _) {
            return null;
        } catch (final InterruptedException _) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
