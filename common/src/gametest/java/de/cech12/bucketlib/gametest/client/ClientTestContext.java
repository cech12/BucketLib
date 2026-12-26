package de.cech12.bucketlib.gametest.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Operations of the client game tests. The tests run in their own thread, everything that touches the game is
 * executed in the client or server thread.
 */
public final class ClientTestContext {

    private static final int TIMEOUT_SECONDS = 60;

    /** the running game */
    public final Minecraft minecraft;
    private String worldId;

    private final Path screenshots;
    private String testName;
    private int screenshotCount;

    ClientTestContext(Minecraft minecraft, Path screenshots) {
        this.minecraft = minecraft;
        this.screenshots = screenshots;
    }

    /** The screenshots of the test are stored with its name. */
    void startTest(String name) {
        this.testName = name.replace('/', '_');
        this.screenshotCount = 0;
    }

    /** Runs a task in the client thread and returns its result. */
    public <T> T get(Supplier<T> task) {
        return await(this.minecraft.submit(task), "task in the client thread");
    }

    /** Runs a task in the client thread and waits for it. */
    public void run(Runnable task) {
        this.get(() -> {
            task.run();
            return null;
        });
    }

    /** Waits until a condition is true (checked in the client thread). */
    public void waitFor(String description, BooleanSupplier condition) {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (!this.get(condition::getAsBoolean)) {
            if (System.nanoTime() > end) {
                throw new AssertionError("Timeout while waiting for: " + description);
            }
            sleep(20);
        }
    }

    /** Fails the test if the condition is false. */
    public void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /** Creates a flat world and joins it. */
    public void joinWorld() {
        this.worldId = "clientgametest-" + System.currentTimeMillis();
        this.run(() -> this.minecraft.createWorldOpenFlows().createFreshLevel(
                this.worldId,
                new LevelSettings(this.worldId, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT),
                new WorldOptions(0, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                this.minecraft.screen));
        this.waitFor("player joined the world", () -> this.minecraft.player != null && this.minecraft.level != null
                && this.minecraft.getSingleplayerServer() != null && this.serverPlayer() != null);
        this.waitFor("world is shown", () -> this.minecraft.screen == null && this.minecraft.getOverlay() == null);
    }

    /** Leaves the world and deletes it. */
    public void leaveWorld() {
        this.run(() -> this.minecraft.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
        this.waitFor("player left the world", () -> this.minecraft.player == null && this.minecraft.getSingleplayerServer() == null);
        try (LevelStorageSource.LevelStorageAccess access = this.minecraft.getLevelSource().createAccess(this.worldId)) {
            access.deleteLevel();
        } catch (java.io.IOException e) {
            throw new AssertionError("Cannot delete the test world", e);
        }
    }

    private ServerPlayer serverPlayer() {
        return this.minecraft.getSingleplayerServer().getPlayerList().getPlayer(this.minecraft.player.getUUID());
    }

    /** Runs a task with the player of the server in the server thread and waits for it. */
    public void runOnServer(Consumer<ServerPlayer> task) {
        ServerPlayer player = this.get(this::serverPlayer);
        await(this.minecraft.getSingleplayerServer().submit(() -> task.accept(player)), "task in the server thread");
    }

    /** Reloads all resources like F3+T and waits until the reload is finished. */
    public void reloadResources() {
        CompletableFuture<Void> reload = this.get(this.minecraft::reloadResourcePacks);
        await(reload, "resource reload");
        this.waitFor("loading overlay is gone", () -> this.minecraft.getOverlay() == null);
    }

    /**
     * Renders the stacks like in an inventory slot, but enlarged.
     *
     * @return the rendered pixels per stack
     */
    public List<RenderedItem> renderInGui(ItemStack... stacks) {
        try (NativeImage image = this.screenshot(stacks)) {
            List<RenderedItem> result = new ArrayList<>();
            for (int i = 0; i < stacks.length; i++) {
                result.add(RenderedItem.read(image, this.get(() -> this.minecraft.getWindow().getGuiScale()), ItemScreen.left(i), ItemScreen.top(i)));
            }
            return result;
        }
    }

    /** Takes a screenshot of the stacks, or of the world without stacks. The caller must close it. */
    public NativeImage screenshot(ItemStack... stacks) {
        ItemScreen screen = this.get(() -> {
            ItemScreen items = new ItemScreen(stacks);
            this.minecraft.setScreen(items);
            return items;
        });
        this.waitFor("test screen is rendered", () -> screen.frames.get() >= 3);
        CompletableFuture<NativeImage> future = new CompletableFuture<>();
        this.run(() -> {
            this.assertTrue(this.minecraft.screen == screen, "the test screen was closed by " + this.minecraft.screen);
            // the target still contains the last complete frame, that is also copied to the window
            Screenshot.takeScreenshot(this.minecraft.getMainRenderTarget(), future::complete);
        });
        NativeImage image = await(future, "screenshot");
        try {
            Files.createDirectories(this.screenshots);
            image.writeToFile(this.screenshots.resolve(this.testName + "-" + ++this.screenshotCount + ".png"));
        } catch (java.io.IOException e) {
            throw new AssertionError("Cannot write the screenshot", e);
        }
        return image;
    }

    private static <T> T await(CompletableFuture<T> future, String description) {
        try {
            return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new AssertionError(description + " failed: " + e.getCause(), e.getCause());
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("Timeout: " + description, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(description + " was interrupted", e);
        }
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("The test was interrupted", e);
        }
    }

}
