package io.github.cpearl0.afkpause.client;

import com.mojang.logging.LogUtils;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;

final class AfkHeapPolicy implements AutoCloseable {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String INTERVAL = "G1PeriodicGCInterval";
    private static final String AFK_INTERVAL_MS = "30000";
    private static final long MIB = 1024L * 1024L;
    private static final long SAMPLE_INTERVAL = TimeUnit.SECONDS.toNanos(5);
    private static final long BOOST_DURATION = TimeUnit.SECONDS.toNanos(90);
    private static final long RETRY_DELAY = TimeUnit.MINUTES.toNanos(2);

    private final HotSpotDiagnosticMXBean vm;
    private final MemoryMXBean memory;
    private final long targetBytes;
    private final String originalInterval;
    private long nextSample = System.nanoTime();
    private long boostStarted;
    private boolean boosted;
    private boolean disabled;

    private AfkHeapPolicy(HotSpotDiagnosticMXBean vm, long targetBytes, String originalInterval) {
        this.vm = vm;
        this.memory = ManagementFactory.getMemoryMXBean();
        this.targetBytes = targetBytes;
        this.originalInterval = originalInterval;
    }

    static AfkHeapPolicy create(int targetMiB) {
        if (targetMiB == 0) return null;

        try {
            var vm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            if (vm == null || !vm.getVMOption("UseG1GC").getValue().equals("true")
                    || !vm.getVMOption("G1PeriodicGCInvokesConcurrent").getValue().equals("true")) {
                LOGGER.info("AFK heap target requires G1 concurrent periodic collection");
                return null;
            }

            var interval = vm.getVMOption(INTERVAL);
            if (!interval.isWriteable()) {
                LOGGER.info("AFK heap target requires a writable {}", INTERVAL);
                return null;
            }
            long currentMillis = Long.parseLong(interval.getValue());
            if (currentMillis > 0 && currentMillis <= Long.parseLong(AFK_INTERVAL_MS)) return null;
            return new AfkHeapPolicy(vm, targetMiB * MIB, interval.getValue());
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("AFK heap target is unavailable", error);
            return null;
        }
    }

    void sample() {
        long now = System.nanoTime();
        if (disabled || now - nextSample < 0) return;
        nextSample = now + SAMPLE_INTERVAL;

        try {
            long used = memory.getHeapMemoryUsage().getUsed();
            if (boosted) {
                boolean expired = now - boostStarted >= BOOST_DURATION;
                if (used <= targetBytes - targetBytes / 10 || expired) {
                    restoreInterval();
                    if (expired) nextSample = now + RETRY_DELAY;
                }
            } else if (used >= targetBytes) {
                if (!vm.getVMOption(INTERVAL).getValue().equals(originalInterval)) {
                    disabled = true;
                    return;
                }
                vm.setVMOption(INTERVAL, AFK_INTERVAL_MS);
                boosted = true;
                boostStarted = now;
            }
        } catch (RuntimeException | LinkageError error) {
            disabled = true;
            LOGGER.warn("Could not adjust the AFK collection interval", error);
            close();
        }
    }

    @Override
    public void close() {
        try {
            restoreInterval();
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Could not restore the original G1 periodic collection interval", error);
        }
    }

    private void restoreInterval() {
        if (!boosted) return;
        if (vm.getVMOption(INTERVAL).getValue().equals(AFK_INTERVAL_MS)) {
            vm.setVMOption(INTERVAL, originalInterval);
        } else {
            disabled = true;
        }
        boosted = false;
    }
}
