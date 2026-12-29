package org.tenonframework.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tenonframework.plugin.fixture.GreeterApi;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for plugin class-loading isolation, lifecycle, unload and rollback behavior.
 *
 * @author Tang
 */
class PluginManagerTest {

    private static final String PLUGIN_SOURCE = """
            package fixture;

            import org.tenonframework.plugin.PluginContext;
            import org.tenonframework.plugin.TenonPlugin;
            import org.tenonframework.plugin.fixture.GreeterApi;

            public final class DemoPlugin implements TenonPlugin, GreeterApi {
                private PluginContext context;
                private String hostValue = "";

                @Override
                public String id() {
                    return "__ID__";
                }

                @Override
                public String version() {
                    return "__VERSION__";
                }

                @Override
                public String description() {
                    return "demo plugin";
                }

                @Override
                public void start(PluginContext context) throws Exception {
                    this.context = context;
                    __START__
                }

                @Override
                public String greet(String name) {
                    __GREET__
                    return "__GREETING__:" + name + ":" + hostValue + ":"
                            + Thread.currentThread().getContextClassLoader().getClass().getSimpleName();
                }

                @Override
                public void stop() throws Exception {
                    __STOP__
                }
            }
            """;

    private static final String DRIVER_SOURCE = """
            package fixture;

            import java.sql.Connection;
            import java.sql.Driver;
            import java.sql.DriverPropertyInfo;
            import java.sql.SQLException;
            import java.util.Properties;
            import java.util.logging.Logger;

            public final class DummyDriver implements Driver {
                @Override
                public Connection connect(String url, Properties info) {
                    return null;
                }

                @Override
                public boolean acceptsURL(String url) {
                    return false;
                }

                @Override
                public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) {
                    return new DriverPropertyInfo[0];
                }

                @Override
                public int getMajorVersion() {
                    return 1;
                }

                @Override
                public int getMinorVersion() {
                    return 0;
                }

                @Override
                public boolean jdbcCompliant() {
                    return false;
                }

                @Override
                public Logger getParentLogger() {
                    return null;
                }
            }
            """;

    private static final String MARKER_SOURCE = """
            package org.tenonframework.plugin.fixture;

            public final class SharedMarker {
                public static String value() {
                    return "plugin";
                }
            }
            """;

    @TempDir
    Path temp;

    @Test
    void loadsStartsInvokesAndUnloadsPlugin() throws Exception {
        Path jar = pluginJar("demo.jar", "demo", "1.2.3", "hello",
                "context.registerController(\"controller-\" + id());\n        hostValue = context.getBean(String.class);",
                "", "");
        RecordingRegistrar registrar = new RecordingRegistrar();
        PluginManager manager = manager(registrar);
        ClassLoader originalTccl = Thread.currentThread().getContextClassLoader();
        try {
            PluginInfo info = manager.load(jar);

            assertEquals("demo", info.id());
            assertEquals("1.2.3", info.version());
            assertEquals("demo plugin", info.description());
            assertEquals(PluginState.RUNNING, info.state());
            assertEquals("fixture.DemoPlugin", info.className());
            assertEquals(PluginClassLoader.class.getName(), info.classLoader());
            assertEquals(1, info.controllerCount());
            assertEquals(List.of("controller-demo"), registrar.controllers.get("demo"));
            assertTrue(manager.isRunning("demo"));
            assertEquals(1, manager.list().size());

            String greeting = manager.withPlugin("demo", p -> ((GreeterApi) p).greet("Tenon"));
            assertEquals("hello:Tenon:host-service:PluginClassLoader", greeting);
            assertSame(originalTccl, Thread.currentThread().getContextClassLoader(),
                    "TCCL must be restored after withPlugin");

            assertThrows(ClassNotFoundException.class,
                    () -> Class.forName("fixture.DemoPlugin", false, getClass().getClassLoader()),
                    "plugin classes must not leak to the host class loader");

            PluginLeakReport report = manager.unload("demo");
            assertTrue(report.isClean(), report.toString());
            assertTrue(report.getThreads().isEmpty());
            assertTrue(registrar.unregistered.contains("demo"));
            assertFalse(manager.isRunning("demo"));
            assertTrue(manager.list().isEmpty());
            PluginException unknown = assertThrows(PluginException.class,
                    () -> manager.withPlugin("demo", p -> "x"));
            assertTrue(unknown.getMessage().contains("Unknown plugin"), unknown.getMessage());
            assertThrows(PluginException.class, () -> manager.unload("demo"));
        } finally {
            manager.close();
        }
    }

    @Test
    void unloadReleasesClassLoaderForGarbageCollection() throws Exception {
        Path jar = pluginJar("gc.jar", "gc", "1.0.0", "gc", "", "", "");
        PluginManager manager = manager(new RecordingRegistrar());
        manager.load(jar);
        WeakReference<ClassLoader> ref = captureLoader(manager, "gc");

        manager.unload("gc");

        for (int i = 0; i < 60 && ref.get() != null; i++) {
            System.gc();
            Thread.sleep(50L);
        }
        assertNull(ref.get(), "PluginClassLoader should be reclaimed after unload");
        manager.close();
    }

    @Test
    void reloadPicksUpReplacedJarWithNewVersion() throws Exception {
        Path jar = temp.resolve("reload.jar");
        Files.copy(pluginJar("reload-v1.jar", "reload", "1.0.0", "v1", "", "", ""), jar);
        PluginManager manager = manager(new RecordingRegistrar());
        try {
            PluginInfo first = manager.load(jar);
            assertEquals("1.0.0", first.version());
            assertEquals("v1:Tenon::PluginClassLoader",
                    manager.withPlugin("reload", p -> ((GreeterApi) p).greet("Tenon")));

            Path v2 = pluginJar("reload-v2.jar", "reload", "2.0.0", "v2", "", "", "");
            Files.copy(v2, jar, StandardCopyOption.REPLACE_EXISTING);

            PluginInfo second = manager.reload("reload");
            assertEquals("2.0.0", second.version());
            assertEquals("v2:Tenon::PluginClassLoader",
                    manager.withPlugin("reload", p -> ((GreeterApi) p).greet("Tenon")));
            assertTrue(manager.unload("reload").isClean());
        } finally {
            manager.close();
        }
    }

    @Test
    void rejectsDuplicateIdsAndInvalidJars() throws Exception {
        PluginManager manager = manager(new RecordingRegistrar());
        try {
            manager.load(pluginJar("dup1.jar", "dup", "1.0.0", "one", "", "", ""));
            PluginException duplicate = assertThrows(PluginException.class,
                    () -> manager.load(pluginJar("dup2.jar", "dup", "1.0.0", "two", "", "", "")));
            assertTrue(duplicate.getMessage().contains("already loaded"), duplicate.getMessage());
            assertTrue(manager.isRunning("dup"));

            Path empty = PluginFixtureBuilder.buildJar(temp.resolve("empty-build"), "empty.jar",
                    Map.of(), null, List.of());
            PluginException noProvider = assertThrows(PluginException.class, () -> manager.load(empty));
            assertTrue(noProvider.getMessage().contains("No TenonPlugin provider"),
                    noProvider.getMessage());

            assertThrows(PluginException.class, () -> manager.load(temp.resolve("missing.jar")));

            Path mismatch = pluginJar("mismatch.jar", "declared", "actual", "1.0.0", "x", "", "", "");
            PluginException mismatchError = assertThrows(PluginException.class,
                    () -> manager.load(mismatch));
            assertTrue(mismatchError.getMessage().contains("does not match"),
                    mismatchError.getMessage());

            Map<String, String> manifest = manifest("future", "1.0.0");
            manifest.put(PluginManager.MANIFEST_REQUIRES, "2.0");
            Path future = PluginFixtureBuilder.buildJar(temp.resolve("future-build"), "future.jar",
                    Map.of("fixture/DemoPlugin.java",
                            pluginSource("future", "1.0.0", "x", "", "", "")),
                    manifest, List.of("fixture.DemoPlugin"));
            PluginException requires = assertThrows(PluginException.class, () -> manager.load(future));
            assertTrue(requires.getMessage().contains("requires Tenon plugin API"),
                    requires.getMessage());
        } finally {
            manager.close();
        }
    }

    @Test
    void failedStartRollsBackCleanupControllersAndLoader() throws Exception {
        Path marker = temp.resolve("rollback-cleanup.txt");
        String escaped = marker.toString().replace("\\", "\\\\");
        String start = "context.registerController(\"c\");\n"
                + "        context.registerCleanup(new AutoCloseable() { public void close() throws Exception {"
                + " java.nio.file.Files.writeString(java.nio.file.Path.of(\"" + escaped
                + "\"), \"cleaned\"); } });\n"
                + "        throw new IllegalStateException(\"boom\");";
        Path jar = pluginJar("fail.jar", "fail", "1.0.0", "x", start, "", "");
        RecordingRegistrar registrar = new RecordingRegistrar();
        PluginManager manager = manager(registrar);
        try {
            PluginException error = assertThrows(PluginException.class, () -> manager.load(jar));
            assertTrue(error.getMessage().contains("boom"), error.getMessage());
            assertTrue(registrar.unregistered.contains("fail"));
            assertEquals("cleaned", Files.readString(marker));
            assertTrue(manager.list().isEmpty());
            assertFalse(manager.isRunning("fail"));
        } finally {
            manager.close();
        }
    }

    @Test
    void unloadWaitsForInFlightCalls() throws Exception {
        String greet = "if (\"slow\".equals(name)) {\n"
                + "                try { Thread.sleep(400L); } catch (InterruptedException e) {"
                + " Thread.currentThread().interrupt(); }\n"
                + "            }";
        Path jar = pluginJar("slow.jar", "slow", "1.0.0", "slow", "", greet, "");
        PluginManager manager = manager(new RecordingRegistrar());
        try {
            manager.load(jar);
            AtomicReference<String> result = new AtomicReference<>();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            Thread caller = new Thread(() -> {
                try {
                    result.set(manager.withPlugin("slow", p -> ((GreeterApi) p).greet("slow")));
                } catch (Throwable t) {
                    failure.set(t);
                }
            }, "in-flight-caller");
            caller.start();
            long deadline = System.currentTimeMillis() + 3000L;
            while (manager.inFlightCalls("slow") == 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(10L);
            }
            assertEquals(1, manager.inFlightCalls("slow"));

            long start = System.nanoTime();
            PluginLeakReport report = manager.unload("slow");
            long elapsedMillis = (System.nanoTime() - start) / 1_000_000L;

            assertTrue(elapsedMillis >= 200L,
                    "unload should wait for in-flight calls, took " + elapsedMillis + "ms");
            caller.join(3000L);
            assertNull(failure.get());
            assertNotNull(result.get());
            assertTrue(result.get().startsWith("slow:slow:"), result.get());
            assertTrue(report.isClean(), report.toString());
        } finally {
            manager.close();
        }
    }

    @Test
    void reportsThreadsStillAliveAtUnload() throws Exception {
        String start = "Thread managed = context.newThreadFactory(\"worker\").newThread(() -> {\n"
                + "            while (true) {\n"
                + "                try { Thread.sleep(1000L); } catch (InterruptedException ignored) { }\n"
                + "            }\n"
                + "        });\n"
                + "        managed.start();\n"
                + "        Thread loose = new Thread(() -> { try { Thread.sleep(300L); }"
                + " catch (InterruptedException ignored) { } }, \"loose-thread\");\n"
                + "        loose.setDaemon(true);\n"
                + "        loose.start();";
        Path jar = pluginJar("leak.jar", "leak", "1.0.0", "leak", start, "", "");
        PluginManager manager = manager(new RecordingRegistrar());
        try {
            manager.load(jar);
            PluginLeakReport report = manager.unload("leak");
            assertFalse(report.isClean(), report.toString());
            assertTrue(report.getThreads().stream().anyMatch(n -> n.startsWith("leak-worker-")),
                    report.toString());
            assertTrue(report.getThreads().contains("loose-thread"), report.toString());
        } finally {
            Thread.sleep(400L);
            manager.close();
        }
    }

    @Test
    void deregistersTrackedJdbcDriversOnUnload() throws Exception {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("fixture/DemoPlugin.java", pluginSource("driver", "1.0.0", "driver",
                "context.registerDriver(new fixture.DummyDriver());", "", ""));
        sources.put("fixture/DummyDriver.java", DRIVER_SOURCE);
        Path jar = PluginFixtureBuilder.buildJar(temp.resolve("driver-build"), "driver.jar",
                sources, manifest("driver", "1.0.0"), List.of("fixture.DemoPlugin"));
        PluginManager manager = manager(new RecordingRegistrar());
        try {
            manager.load(jar);
            PluginLeakReport report = manager.unload("driver");
            assertTrue(report.isClean(), report.toString());
            assertTrue(report.getDeregisteredDrivers().contains("fixture.DummyDriver"),
                    report.toString());
        } finally {
            manager.close();
        }
    }

    @Test
    void childFirstPackagesPreferPluginBundledClass() throws Exception {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("fixture/DemoPlugin.java", pluginSource("marker", "1.0.0", "marker",
                "hostValue = org.tenonframework.plugin.fixture.SharedMarker.value();", "", ""));
        sources.put("org/tenonframework/plugin/fixture/SharedMarker.java", MARKER_SOURCE);
        Path jar = PluginFixtureBuilder.buildJar(temp.resolve("marker-build"), "marker.jar",
                sources, manifest("marker", "1.0.0"), List.of("fixture.DemoPlugin"));

        PluginManager parentFirst = manager(new RecordingRegistrar());
        PluginManager childFirst = PluginManager.builder()
                .parentClassLoader(getClass().getClassLoader())
                .childFirstPackages("org.tenonframework.plugin.fixture")
                .build();
        try {
            parentFirst.load(jar);
            assertTrue(parentFirst.withPlugin("marker", p -> ((GreeterApi) p).greet("x"))
                    .contains(":host:"), "parent-first must resolve the host copy");
            parentFirst.unload("marker");

            childFirst.load(jar);
            assertTrue(childFirst.withPlugin("marker", p -> ((GreeterApi) p).greet("x"))
                    .contains(":plugin:"), "child-first must resolve the plugin copy");
            childFirst.unload("marker");
        } finally {
            parentFirst.close();
            childFirst.close();
        }
    }

    @Test
    void loadAllLoadsDirectoryInOrderAndSkipsBrokenJars() throws Exception {
        Path dir = Files.createDirectories(temp.resolve("plugins"));
        Files.copy(pluginJar("alpha.jar", "alpha", "1.0.0", "a", "", "", ""), dir.resolve("a.jar"));
        Files.copy(pluginJar("broken.jar", "broken", "1.0.0", "b", "", "", ""), dir.resolve("b.jar"));
        Files.copy(pluginJar("gamma.jar", "gamma", "1.0.0", "g", "", "", ""), dir.resolve("c.jar"));
        // Overwrite the middle jar with a jar that has no provider so loadAll must skip it.
        Files.copy(PluginFixtureBuilder.buildJar(temp.resolve("broken-build"), "no-provider.jar",
                Map.of(), null, List.of()), dir.resolve("b.jar"), StandardCopyOption.REPLACE_EXISTING);

        PluginManager manager = PluginManager.builder()
                .parentClassLoader(getClass().getClassLoader())
                .pluginsDirectory(dir)
                .build();
        try {
            assertEquals(dir.toAbsolutePath().normalize(), manager.getPluginsDirectory());
            assertEquals(2, manager.loadAll());
            List<String> ids = new ArrayList<>();
            for (PluginInfo info : manager.list()) {
                ids.add(info.id());
            }
            assertEquals(List.of("alpha", "gamma"), ids);
            manager.close();
            assertTrue(manager.list().isEmpty());
        } finally {
            manager.close();
        }
    }

    private PluginManager manager(RecordingRegistrar registrar) {
        return PluginManager.builder()
                .parentClassLoader(getClass().getClassLoader())
                .hostServices(type -> type == String.class ? "host-service" : null)
                .controllerRegistrar(registrar)
                .unloadTimeoutMillis(5000L)
                .build();
    }

    private Path pluginJar(String jarName, String id, String version, String greeting, String start,
                           String greet, String stop) throws IOException {
        return pluginJar(jarName, id, id, version, greeting, start, greet, stop);
    }

    private Path pluginJar(String jarName, String manifestId, String id, String version,
                           String greeting, String start, String greet, String stop)
            throws IOException {
        String source = pluginSource(id, version, greeting, start, greet, stop);
        return PluginFixtureBuilder.buildJar(jarNameWorkDir(jarName), jarName,
                Map.of("fixture/DemoPlugin.java", source), manifest(manifestId, version),
                List.of("fixture.DemoPlugin"));
    }

    private Path jarNameWorkDir(String jarName) {
        return temp.resolve("build-" + jarName.replace(".jar", "") + "-" + System.nanoTime());
    }

    private static String pluginSource(String id, String version, String greeting, String start,
                                       String greet, String stop) {
        return PLUGIN_SOURCE
                .replace("__ID__", id)
                .replace("__VERSION__", version)
                .replace("__GREETING__", greeting)
                .replace("__START__", start)
                .replace("__GREET__", greet)
                .replace("__STOP__", stop);
    }

    private static Map<String, String> manifest(String id, String version) {
        Map<String, String> attributes = new LinkedHashMap<>();
        if (id != null) {
            attributes.put(PluginManager.MANIFEST_ID, id);
        }
        if (version != null) {
            attributes.put(PluginManager.MANIFEST_VERSION, version);
        }
        attributes.put(PluginManager.MANIFEST_REQUIRES, "1.0");
        return attributes;
    }

    private static WeakReference<ClassLoader> captureLoader(PluginManager manager, String id) {
        AtomicReference<WeakReference<ClassLoader>> ref = new AtomicReference<>();
        manager.withPlugin(id, plugin -> {
            ref.set(new WeakReference<>(plugin.getClass().getClassLoader()));
            return null;
        });
        return ref.get();
    }

    private static final class RecordingRegistrar implements PluginControllerRegistrar {

        private final List<String> unregistered = new CopyOnWriteArrayList<>();
        private final Map<String, List<Object>> controllers = new ConcurrentHashMap<>();

        @Override
        public void register(String pluginId, List<Object> controllers) {
            this.controllers.computeIfAbsent(pluginId, key -> new CopyOnWriteArrayList<>())
                    .addAll(controllers);
        }

        @Override
        public void unregister(String pluginId) {
            unregistered.add(pluginId);
            controllers.remove(pluginId);
        }
    }
}
