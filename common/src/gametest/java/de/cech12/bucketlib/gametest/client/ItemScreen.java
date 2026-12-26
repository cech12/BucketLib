package de.cech12.bucketlib.gametest.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shows enlarged item stacks in a grid on a plain background. Without stacks it shows the world unchanged.
 */
final class ItemScreen extends Screen {

    /** color behind the items, not used by any texture of the tests */
    static final int BACKGROUND = 0x00FF00;
    /** gui pixels per texture pixel */
    static final int SCALE = 3;

    private static final int COLUMNS = 6;
    private static final int CELL = 16 * SCALE + 4;

    /** number of frames that were prepared with this screen */
    final AtomicInteger frames = new AtomicInteger();
    private final ItemStack[] stacks;

    ItemScreen(ItemStack... stacks) {
        super(Component.literal("BucketLib client game test"));
        this.stacks = stacks;
    }

    /** @return left edge of a stack in gui pixels */
    static int left(int index) {
        return 2 + index % COLUMNS * CELL;
    }

    /** @return upper edge of a stack in gui pixels, below the toasts */
    static int top(int index) {
        return 40 + index / COLUMNS * CELL;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // no blur and no darkening
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.stacks.length > 0) {
            graphics.fill(0, 0, this.width, this.height, 0xFF000000 | BACKGROUND);
        }
        for (int i = 0; i < this.stacks.length; i++) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(left(i), top(i));
            graphics.pose().scale(SCALE, SCALE);
            graphics.item(this.stacks[i], 0, 0);
            graphics.pose().popMatrix();
        }
        this.frames.incrementAndGet();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

}
