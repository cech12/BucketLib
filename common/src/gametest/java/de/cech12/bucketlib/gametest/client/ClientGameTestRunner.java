package de.cech12.bucketlib.gametest.client;

import de.cech12.bucketlib.api.BucketLib;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.sounds.SoundSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Runs the client game tests in a real game client and closes the game afterward. Vanilla has no client game tests and
 * only Fabric offers an API for them, so this small runner is used to run the same tests on every loader.
 * <p>
 * The tests only run if the system property {@value #REPORT_PROPERTY} is set (Gradle task runClientGameTest). The exit
 * code is 0 if all tests passed.
 */
public final class ClientGameTestRunner {

    /** System property with the path of the JUnit report. */
    public static final String REPORT_PROPERTY = "bucketlibtest.clientgametest.report";

    /** tests that failed as expected because of a known issue, with the issue */
    private static final Map<String, String> knownIssues = new LinkedHashMap<>();

    private ClientGameTestRunner() {}

    /** Starts the tests in the background if they are requested. Called once by every loader while the client starts. */
    public static void start() {
        String report = System.getProperty(REPORT_PROPERTY);
        if (report == null) {
            return;
        }
        Thread runner = new Thread(() -> System.exit(runAll(Path.of(report)) ? 0 : 1), "client game tests");
        runner.setDaemon(true);
        runner.start();
    }

    private static boolean runAll(Path report) {
        Map<String, Throwable> failures = new LinkedHashMap<>();
        Map<String, Double> seconds = new LinkedHashMap<>();
        try {
            Files.deleteIfExists(report);
            ClientTestContext context = prepareGame(report.resolveSibling("clientgametest-screenshots"));
            // the tags of the fluids only exist in a world
            context.joinWorld();
            runTests(context, BucketRenderingTests.tests(), failures, seconds);
            context.leaveWorld();
        } catch (Exception | AssertionError e) {
            BucketLib.LOG.error("The client game tests were aborted", e);
            failures.put("setup", e);
            seconds.put("setup", 0D);
        }
        BucketLib.LOG.info("{} client game tests finished, {} known issues: {}, {} failed: {}",
                seconds.size(), knownIssues.size(), knownIssues.keySet(), failures.size(), failures.keySet());
        try {
            writeReport(report, seconds, failures);
        } catch (IOException e) {
            BucketLib.LOG.error("Cannot write the report {}", report, e);
            return false;
        }
        return failures.isEmpty();
    }

    private static ClientTestContext prepareGame(Path screenshots) {
        while (Minecraft.getInstance() == null) {
            ClientTestContext.sleep(100);
        }
        ClientTestContext context = new ClientTestContext(Minecraft.getInstance(), screenshots);
        context.waitFor("game is loaded", () -> context.minecraft.isGameLoadFinished()
                && context.minecraft.gui.overlay() == null && context.minecraft.gui.screen() != null);
        context.run(() -> {
            // the tests must also run in a window without focus
            context.minecraft.options.pauseOnLostFocus = false;
            context.minecraft.options.onboardAccessibility = false;
            context.minecraft.options.narrator().set(NarratorStatus.OFF);
            context.minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);
        });
        return context;
    }

    private static void runTests(ClientTestContext context, Map<String, Consumer<ClientTestContext>> tests,
                                 Map<String, Throwable> failures, Map<String, Double> seconds) {
        tests.forEach((name, test) -> {
            String issue = BucketRenderingTests.knownIssues().get(name);
            long start = System.nanoTime();
            try {
                context.startTest(name);
                test.accept(context);
                if (issue != null) {
                    throw new IllegalStateException("Known issue seems to be fixed (" + issue + "). Remove it from BucketRenderingTests.knownIssues() and TESTING.md.");
                }
                BucketLib.LOG.info("Client game test passed: {}", name);
            } catch (Exception | AssertionError e) {
                if (issue != null && e instanceof AssertionError) {
                    BucketLib.LOG.warn("Known issue still present: {} ({}): {}", name, issue, e.getMessage());
                    knownIssues.put(name, issue);
                } else {
                    BucketLib.LOG.error("Client game test FAILED: {}", name, e);
                    failures.put(name, e);
                }
            }
            seconds.put(name, (System.nanoTime() - start) / 1e9);
        });
    }

    /** Same format as the reports of the vanilla game test server. */
    private static void writeReport(Path report, Map<String, Double> seconds, Map<String, Throwable> failures) throws IOException {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<testsuite name=\"client\">\n");
        seconds.forEach((name, time) -> {
            xml.append("  <testcase classname=\"client\" name=\"").append(name).append("\" time=\"").append(time).append("\">");
            if (knownIssues.containsKey(name)) {
                xml.append("<skipped message=\"").append(escape(knownIssues.get(name))).append("\"/>");
            }
            Throwable failure = failures.get(name);
            if (failure != null) {
                xml.append("<failure message=\"").append(escape(String.valueOf(failure.getMessage()))).append("\"/>");
            }
            xml.append("</testcase>\n");
        });
        Files.createDirectories(report.getParent());
        Files.writeString(report, xml.append("</testsuite>\n"), StandardCharsets.UTF_8);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("\n", " ");
    }

}
