package dev.kartografia.routing.bench;

import java.lang.management.ManagementFactory;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;

/** The machine and JVM a benchmark ran on; results are meaningless without it. */
public record Environment(String os, String cpu, int cores, long ramMb, long maxHeapMb, String jvm, String capturedOn) {

    public static Environment capture() {
        long ram = 0;
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            ram = os.getTotalMemorySize() / (1024 * 1024);
        }
        return new Environment(
                System.getProperty("os.name") + " " + System.getProperty("os.version") + " (" + System.getProperty("os.arch") + ")",
                cpuName(),
                Runtime.getRuntime().availableProcessors(),
                ram,
                Runtime.getRuntime().maxMemory() / (1024 * 1024),
                System.getProperty("java.vm.name") + " " + System.getProperty("java.version"),
                LocalDate.now().toString());
    }

    private static String cpuName() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                String name = run("powershell", "-NoProfile", "-Command", "(Get-CimInstance Win32_Processor | Select-Object -First 1).Name");
                if (!name.isBlank()) return name;
            } else if (os.contains("linux")) {
                String line = run("sh", "-c", "grep -m1 'model name' /proc/cpuinfo | cut -d: -f2");
                if (!line.isBlank()) return line;
            } else if (os.contains("mac")) {
                String name = run("sysctl", "-n", "machdep.cpu.brand_string");
                if (!name.isBlank()) return name;
            }
        } catch (Exception ignored) {
            // fall through to the generic description
        }
        String fromEnv = System.getenv("PROCESSOR_IDENTIFIER");
        return fromEnv != null && !fromEnv.isBlank() ? fromEnv : System.getProperty("os.arch") + " processor";
    }

    private static String run(String... command) throws Exception {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes()).trim();
        if (!p.waitFor(10, TimeUnit.SECONDS)) p.destroyForcibly();
        return out;
    }
}
