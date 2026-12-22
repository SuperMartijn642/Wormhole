package com.supermartijn642.wormhole.portaldisplay;

/**
 * Divides a screen into cells for the target list. All sizes are in pixels, a block has 16 of them.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class DisplayListLayout {

    private static final float MIN_ROW_HEIGHT = 5, MAX_ROW_HEIGHT = 12;
    private static final float MIN_COLUMN_WIDTH = 32;

    /**
     * Space between the edge of the screen and the cells
     */
    public final float padding;
    public final int columns, rows;
    public final float columnWidth, rowHeight;
    /**
     * Number of entries which get their own cell, when that isn't all of them the last cell is for the number of remaining entries
     */
    public final int shownEntries;
    /**
     * Number of rows above the entries
     */
    private final int headerRows;

    /**
     * @param width     width of the screen in blocks
     * @param height    height of the screen in blocks
     * @param count     number of entries in the list
     * @param hasHeader whether there is a row above the entries
     */
    public DisplayListLayout(int width, int height, int count, boolean hasHeader){
        this.headerRows = hasHeader ? 1 : 0;
        this.padding = width == 1 || height == 1 ? 3 : 4;
        float availableWidth = width * 16 - 2 * this.padding, availableHeight = height * 16 - 2 * this.padding;
        float maxRowHeight = Math.max(MAX_ROW_HEIGHT, 2 * height);
        int maxColumns = Math.max(1, (int)(availableWidth / MIN_COLUMN_WIDTH));

        // Use the number of columns which gives the largest text
        int columns = 0, rows = 0;
        float largestSize = 0;
        for(int i = 1; i <= maxColumns; i++){
            int neededRows = Math.max(1, (count + i - 1) / i);
            float rowHeight = Math.min(maxRowHeight, availableHeight / (neededRows + this.headerRows));
            float size = Math.min(rowHeight, availableWidth / i / 8);
            if(rowHeight >= MIN_ROW_HEIGHT && size > largestSize){
                columns = i;
                rows = neededRows;
                largestSize = size;
            }
        }
        boolean fits = columns > 0;
        if(!fits){
            columns = maxColumns;
            rows = Math.max(1, (int)(availableHeight / MIN_ROW_HEIGHT) - this.headerRows);
        }

        this.columns = columns;
        this.rows = rows;
        this.columnWidth = availableWidth / columns;
        this.rowHeight = Math.min(maxRowHeight, availableHeight / (rows + this.headerRows));
        this.shownEntries = fits ? count : columns * rows - 1;
    }

    public float getX(int index){
        return this.padding + index / this.rows * this.columnWidth;
    }

    public float getY(int index){
        return this.padding + (index % this.rows + this.headerRows) * this.rowHeight;
    }

    /**
     * @return the index of the entry at the given position, or {@code -1} if there is none
     */
    public int getEntryAt(double x, double y){
        int column = (int)Math.floor((x - this.padding) / this.columnWidth);
        int row = (int)Math.floor((y - this.padding) / this.rowHeight) - this.headerRows;
        if(column < 0 || column >= this.columns || row < 0 || row >= this.rows)
            return -1;
        int index = column * this.rows + row;
        return index < this.shownEntries ? index : -1;
    }
}
