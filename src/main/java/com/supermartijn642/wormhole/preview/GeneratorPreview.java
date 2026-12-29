package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;

class GeneratorPreview extends WidgetBase {

    private static final int GAP = 4, BESIDE_GAP = 3;
    private static final int BESIDE_TEXT_WIDTH = 70;
    private static final int MAX_NAME_WIDTH = 66;

    private final GeneratorView view;

    public GeneratorPreview(PreviewContext values, boolean ender){
        this.view = new GeneratorView(values, ender);
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.view.markOutdated();
    }

    @Override
    public int getPreferredWidth(){
        return WormholePreviews.PREFERRED_WIDTH;
    }

    @Override
    public int getPreferredHeight(int width){
        return WormholePreviews.PREFERRED_HEIGHT;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.view.updateTexts(context.getText());
        Rect bounds = this.getBounds();
        if(WormholePreviews.hasTextBeside(bounds))
            this.renderInRow(context, bounds);
        else
            this.renderStacked(context, bounds);
    }

    private void renderInRow(DrawContext context, Rect bounds){
        int gridSize = Math.min(bounds.height(), bounds.width() * 3 / 10);
        int gridY = bounds.y() + (bounds.height() - gridSize) / 2;
        this.view.renderGrid(context, bounds.x(), gridY, gridSize);
        int storageX = bounds.x() + gridSize + BESIDE_GAP;
        this.view.renderStorage(context, storageX, gridY, gridSize);

        int iconSize = WormholePreviews.iconSize(Math.min(32, bounds.height() - WormholePreviews.SMALL_LINE_HEIGHT - 1));
        boolean twoLines = bounds.height() >= iconSize + 1 + 2 * WormholePreviews.SMALL_LINE_HEIGHT;
        int x = storageX + GeneratorView.STORAGE_WIDTH + BESIDE_GAP;
        int tileWidth = Math.max(iconSize, Math.min(MAX_NAME_WIDTH, (bounds.right() - x - BESIDE_TEXT_WIDTH - 2 * BESIDE_GAP) / 2));
        int tileY = bounds.y() + Math.max(0, bounds.height() - iconSize - 1 - (twoLines ? 2 : 1) * WormholePreviews.SMALL_LINE_HEIGHT) / 2;
        WormholePreviews.drawNamedIcon(context, this.view.generator, this.view.nameText, x, tileY, tileWidth, iconSize, twoLines);
        WormholePreviews.drawNamedIcon(context, this.view.energyCell, this.view.cellNameText, x + tileWidth + BESIDE_GAP, tileY, tileWidth, iconSize, twoLines);

        int textX = x + 2 * (tileWidth + BESIDE_GAP);
        this.renderTexts(context, textX, bounds.y(), bounds.right() - textX, bounds.height());
    }

    private void renderStacked(DrawContext context, Rect bounds){
        int iconSize = WormholePreviews.iconSize(Math.min(32, bounds.height() / 3));
        int tileWidth = bounds.width() / 2;
        WormholePreviews.drawNamedIcon(context, this.view.generator, this.view.nameText, bounds.x(), bounds.y(), tileWidth, iconSize, false);
        WormholePreviews.drawNamedIcon(context, this.view.energyCell, this.view.cellNameText, bounds.x() + tileWidth, bounds.y(), tileWidth, iconSize, false);

        int top = bounds.y() + iconSize + WormholePreviews.SMALL_LINE_HEIGHT + 2;
        int gridSize = Math.max(0, Math.min(bounds.bottom() - top, bounds.width() / 2));
        this.view.renderGrid(context, bounds.x(), top, gridSize);
        int storageX = bounds.x() + gridSize + GAP;
        this.view.renderStorage(context, storageX, top, gridSize);
        int textX = storageX + GeneratorView.STORAGE_WIDTH + GAP;
        this.renderTexts(context, textX, top, bounds.right() - textX, gridSize);
    }

    private void renderTexts(DrawContext context, int x, int y, int width, int height){
        int lineHeight = Math.min(11, height / 3);
        int textY = y + (height - 3 * lineHeight) / 2 + 1;
        WormholePreviews.drawText(context, this.view.capacityText, x, textY, width, 1, false, ThemeColour.AMBER.argb());
        WormholePreviews.drawText(context, this.view.fillText, x, textY + lineHeight, width, 1, false, ThemeColour.TEXT.argb());
        // Shorter words rather than smaller ones
        String fuelText = context.getText().width(this.view.fuelText) > width ? this.view.shortFuelText : this.view.fuelText;
        WormholePreviews.drawText(context, fuelText, x, textY + 2 * lineHeight, width, 1, false, ThemeColour.TEXT_MUTED.argb());
    }
}
