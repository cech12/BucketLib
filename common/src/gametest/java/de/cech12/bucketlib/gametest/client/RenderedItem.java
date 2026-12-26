package de.cech12.bucketlib.gametest.client;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * The 16x16 pixels of an item that was rendered in the gui.
 *
 * @param pixels rendered colors (RGB) by row and column
 */
public record RenderedItem(int[][] pixels) {

    /** width and height of the item textures */
    public static final int SIZE = 16;

    static RenderedItem read(NativeImage image, int guiScale, int left, int top) {
        int[][] pixels = new int[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                // center of the enlarged texture pixel
                int imageX = (int) ((left + (x + 0.5) * ItemScreen.SCALE) * guiScale);
                int imageY = (int) ((top + (y + 0.5) * ItemScreen.SCALE) * guiScale);
                pixels[y][x] = image.getPixel(imageX, imageY) & 0xFFFFFF;
            }
        }
        return new RenderedItem(pixels);
    }

    /** @return true if the item is not drawn at this position */
    public boolean isTransparent(int x, int y) {
        return this.pixels[y][x] == ItemScreen.BACKGROUND;
    }

    /** @return the rendered item upside down (rotated by 180 degrees) */
    public RenderedItem rotated() {
        int[][] rotated = new int[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                rotated[y][x] = this.pixels[SIZE - 1 - y][SIZE - 1 - x];
            }
        }
        return new RenderedItem(rotated);
    }

    /** @return rows with one color per pixel, to be printed by a failed test */
    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        for (int[] row : this.pixels) {
            text.append('\n');
            for (int color : row) {
                text.append(color == ItemScreen.BACKGROUND ? "......" : String.format("%06x", color)).append(' ');
            }
        }
        return text.toString();
    }

}
