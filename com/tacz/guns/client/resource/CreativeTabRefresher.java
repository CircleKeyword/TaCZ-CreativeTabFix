package com.tacz.guns.client.resource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;

/**
 * v4: after TaCZ's client index reload finishes, retry briefly, re-run
 * ClientIndexManager.reload() while the gun index is still empty, and rebuild the
 * vanilla creative-tab cache once the index has entries.
 *
 * Fully reflective (no compile-time MC/Forge/TaCZ deps). Logs through log4j when
 * available so the lines land in logs/latest.log.
 */
public final class CreativeTabRefresher {

    private static final String TAG = "[CTF] ";
    private static final String LOGGER_NAME = "TaCZ-CreativeTabFix";

    private static volatile boolean busy;
    private static volatile boolean onClient;

    private CreativeTabRefresher() {
    }

    public static void schedule() {
        if (busy) {
            return;
        }
        busy = true;
        Thread worker = new Thread(CreativeTabRefresher::retryLoop, "tacz-creative-tab-refresh");
        worker.setDaemon(true);
        worker.start();
    }

    private static void retryLoop() {
        try {
            for (int round = 1; round <= 5; round++) {
                Thread.sleep(round == 1 ? 1000L : 2000L);
                final int r = round;
                onClientThread(() -> attempt(r));
                if (!indexEmpty()) {
                    log("done, gun index size = " + indexSize());
                    return;
                }
            }
            log("gave up, gun index still empty");
        } catch (Throwable t) {
            log("loop failed: " + t);
        } finally {
            busy = false;
        }
    }

    private static void attempt(int round) {
        if (onClient) {
            return;
        }
        onClient = true;
        try {
            int size = indexSize();
            log("round " + round + ": gun index size = " + size);
            if (size <= 0) {
                try {
                    Class<?> cim = Class.forName("com.tacz.guns.client.resource.ClientIndexManager");
                    cim.getMethod("reload").invoke(null);
                    log("round " + round + ": re-ran ClientIndexManager.reload(), size = " + indexSize());
                } catch (Throwable t) {
                    log("reload() threw: " + t);
                }
            }
            if (indexSize() > 0) {
                rebuildTabs();
            }
        } catch (Throwable t) {
            log("attempt failed: " + t);
        } finally {
            onClient = false;
        }
    }

    private static int indexSize() {
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            Object map = api.getMethod("getAllCommonGunIndex").invoke(null);
            return map instanceof Collection ? ((Collection<?>) map).size() : -1;
        } catch (Throwable t) {
            log("index probe failed: " + t);
            return -1;
        }
    }

    private static boolean indexEmpty() {
        return indexSize() <= 0;
    }

    private static void rebuildTabs() {
        try {
            Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft");
            Object minecraft = minecraftClass.getMethod("m_91087_").invoke(null);
            if (minecraft == null) {
                log("rebuild: no minecraft");
                return;
            }
            Object level = minecraftClass.getField("f_91073_").get(minecraft);
            Object player = minecraftClass.getField("f_91074_").get(minecraft);
            if (level == null || player == null) {
                log("rebuild: level/player null");
                return;
            }
            Object features = level.getClass().getMethod("m_246046_").invoke(level);
            boolean opTab = (Boolean) player.getClass().getMethod("m_20310_", int.class).invoke(player, 2);
            Object registry = level.getClass().getMethod("m_9598_").invoke(level);

            Class<?> featureFlagSet = Class.forName("net.minecraft.world.flag.FeatureFlagSet");
            Class<?> provider = Class.forName("net.minecraft.core.HolderLookup$Provider");
            Class<?> tabs = Class.forName("net.minecraft.world.item.CreativeModeTabs");
            Method rebuild = tabs.getMethod("m_269226_", featureFlagSet, boolean.class, provider);
            Object result = rebuild.invoke(null, features, opTab, registry);
            log("rebuild creative tabs ok: " + result);
        } catch (Throwable t) {
            log("rebuild failed: " + t);
        }
    }

    private static void onClientThread(Runnable task) {
        try {
            Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft");
            Object minecraft = minecraftClass.getMethod("m_91087_").invoke(null);
            if (minecraft == null) {
                return;
            }
            Method exec = findRunnableExecutor(minecraftClass);
            if (exec == null) {
                task.run();
                return;
            }
            exec.invoke(minecraft, task);
        } catch (Throwable t) {
            log("dispatch failed: " + t);
            try {
                task.run();
            } catch (Throwable ignored) {
                // ignore
            }
        }
    }

    private static Method findRunnableExecutor(Class<?> type) {
        for (Method m : type.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (p.length == 1 && p[0] == Runnable.class && m.getReturnType() == void.class) {
                return m;
            }
        }
        return null;
    }

    private static void log(String message) {
        try {
            Class<?> logManager = Class.forName("org.apache.logging.log4j.LogManager");
            Object logger = logManager.getMethod("getLogger", String.class).invoke(null, LOGGER_NAME);
            Class<?> loggerType = Class.forName("org.apache.logging.log4j.Logger");
            loggerType.getMethod("info", String.class).invoke(logger, message);
            return;
        } catch (Throwable ignored) {
            // fall through
        }
        System.out.println(TAG + message);
    }
}
