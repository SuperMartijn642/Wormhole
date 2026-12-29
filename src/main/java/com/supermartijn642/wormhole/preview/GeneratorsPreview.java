package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.WormholeConfig;

import java.util.List;

class GeneratorsPreview extends WidgetBase {

    private static final int LINE_HEIGHT = 9, GAP = 8, STORAGE_GAP = 3;
    private static final int MIN_GRID_SIZE = 36, MIN_GRID_SIZE_WITH_CELL = 28;
    private static final int MIN_HEIGHT_WITH_CELL = 100, CELL_ICON_SIZE = 16, CELL_GAP = 3;

    private final PreviewContext values;
    private final GeneratorView[] views;
    private final List<List<ConfigValue<?>>> settings = List.of(
        List.of(WormholeConfig.coalGeneratorCapacity, WormholeConfig.coalGeneratorPower, WormholeConfig.coalGeneratorRange),
        List.of(WormholeConfig.enderGeneratorCapacity, WormholeConfig.enderGeneratorPower, WormholeConfig.enderGeneratorRange, WormholeConfig.enderGeneratorEnergyPerPearl)
    );

    public GeneratorsPreview(PreviewContext values){
        this.values = values;
        this.views = new GeneratorView[]{new GeneratorView(values, false), new GeneratorView(values, true)};
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        for(GeneratorView view : this.views)
            view.markOutdated();
    }

    @Override
    public int getPreferredWidth(){
        return WormholePreviews.PREFERRED_WIDTH;
    }

    @Override
    public int getPreferredHeight(int width){
        return WormholePreviews.PREFERRED_HEIGHT + CELL_ICON_SIZE;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        int width = (bounds.width() - GAP) / 2;
        boolean showCell = !WormholePreviews.hasTextBeside(bounds) && bounds.height() >= MIN_HEIGHT_WITH_CELL;
        ConfigValue<?> selected = this.values.getSelected();
        for(int i = 0; i < this.views.length; i++){
            GeneratorView view = this.views[i];
            view.updateTexts(context.getText());
            int x = bounds.x() + i * (width + GAP);
            context.pushAlpha(selected != null && this.settings.get(1 - i).contains(selected) ? WormholePreviews.FADED_ALPHA : 1);
            if(WormholePreviews.hasTextBeside(bounds))
                renderWithTextBeside(context, view, x, bounds.y(), width, bounds.height());
            else if(showCell)
                renderWithTextBelow(context, view, x, bounds.y(), width, bounds.height() - CELL_ICON_SIZE, true, MIN_GRID_SIZE_WITH_CELL);
            else
                renderWithTextBelow(context, view, x, bounds.y(), width, bounds.height(), bounds.height() >= 24 + 4 * LINE_HEIGHT + MIN_GRID_SIZE, MIN_GRID_SIZE);
            context.popAlpha();
            if(bounds.contains(mouseX, mouseY) && view.isOnCell(mouseX, mouseY))
                context.tooltip(List.of(Message.literal(view.cellNameText)), mouseX, mouseY);
        }
        if(showCell)
            renderCell(context, this.views[0], bounds);
    }

    private static void renderCell(DrawContext context, GeneratorView view, Rect bounds){
        int squareSpace = view.marksWithSquares() ? GeneratorView.SQUARE_SIZE + CELL_GAP : 0;
        int textWidth = Math.min(WormholePreviews.smallWidth(context.getText(), view.cellNameText), bounds.width() - squareSpace - CELL_ICON_SIZE - CELL_GAP);
        int x = bounds.x() + (bounds.width() - squareSpace - CELL_ICON_SIZE - CELL_GAP - textWidth) / 2, y = bounds.bottom() - CELL_ICON_SIZE;
        if(squareSpace > 0){
            GeneratorView.drawSquare(context, x + GeneratorView.SQUARE_SIZE / 2, y + CELL_ICON_SIZE / 2, ThemeColour.AMBER.argb());
            x += squareSpace;
        }
        context.item(view.energyCell, x, y, CELL_ICON_SIZE);
        WormholePreviews.drawSmallText(context, view.cellNameText, x + CELL_ICON_SIZE + CELL_GAP, y + 5, textWidth, false, ThemeColour.TEXT.argb());
    }

    private static void renderWithTextBeside(DrawContext context, GeneratorView view, int x, int y, int width, int height){
        int gridSize = Math.min(height, width * 2 / 5);
        int gridY = y + (height - gridSize) / 2;
        view.renderGrid(context, x, gridY, gridSize);
        view.renderStorage(context, x + gridSize + STORAGE_GAP, gridY, gridSize);
        int textX = x + gridSize + GeneratorView.STORAGE_WIDTH + 2 * STORAGE_GAP, textWidth = x + width - textX;

        boolean nameBelow = height >= 24 + 3 * LINE_HEIGHT;
        int iconSize = WormholePreviews.iconSize(Math.min(32, height - (nameBelow ? 3 : 2) * LINE_HEIGHT));
        if(!nameBelow){
            // A smaller icon rather than a name which is too small to read
            int space = view.nameText.lastIndexOf(' ');
            int longestLine = Math.max(WormholePreviews.smallWidth(context.getText(), view.nameText.substring(0, Math.max(0, space))), WormholePreviews.smallWidth(context.getText(), view.nameText.substring(space + 1)));
            if(longestLine > textWidth - iconSize - 2)
                iconSize = 16;
        }
        boolean showCapacity = nameBelow && height >= iconSize + 4 * LINE_HEIGHT;
        int lines = (nameBelow ? 1 : 0) + (showCapacity ? 3 : 2);
        int textY = y + Math.max(0, height - iconSize - lines * LINE_HEIGHT) / 2;
        context.item(view.generator, textX, textY, iconSize);
        textY += iconSize;
        if(nameBelow){
            WormholePreviews.drawSmallText(context, view.nameText, textX, textY + 1, textWidth, false, ThemeColour.TEXT.argb());
            textY += LINE_HEIGHT;
        }else
            WormholePreviews.drawName(context, view.nameText, textX + iconSize + 2, textY - iconSize / 2 - WormholePreviews.SMALL_LINE_HEIGHT, textWidth - iconSize - 2, false, true, ThemeColour.TEXT.argb());
        renderTexts(context, view, textX, textY + 1, textWidth, false, showCapacity);
    }

    private static void renderWithTextBelow(DrawContext context, GeneratorView view, int x, int y, int width, int height, boolean showCapacity, int minGridSize){
        int storageSpace = STORAGE_GAP + GeneratorView.STORAGE_WIDTH;
        int textHeight = (showCapacity ? 3 : 2) * LINE_HEIGHT;
        int iconSize = WormholePreviews.iconSize(Math.min(32, height - LINE_HEIGHT - textHeight - minGridSize));
        WormholePreviews.drawNamedIcon(context, view.generator, view.nameText, x, y, width, iconSize, false);

        int gridY = y + iconSize + LINE_HEIGHT;
        int gridSize = Math.max(0, Math.min(y + height - gridY - textHeight - 2, width - storageSpace));
        int gridX = x + (width - gridSize - storageSpace) / 2;
        view.renderGrid(context, gridX, gridY, gridSize);
        view.renderStorage(context, gridX + gridSize + STORAGE_GAP, gridY, gridSize);
        renderTexts(context, view, x, gridY + gridSize + 2, width, true, showCapacity);
    }

    private static void renderTexts(DrawContext context, GeneratorView view, int x, int y, int width, boolean centered, boolean showCapacity){
        if(showCapacity){
            WormholePreviews.drawSmallText(context, view.capacityText, x, y, width, centered, ThemeColour.AMBER.argb());
            y += LINE_HEIGHT;
        }
        int color = ThemeColour.TEXT_MUTED.argb();
        WormholePreviews.drawSmallText(context, view.fillText, x, y, width, centered, color);
        WormholePreviews.drawSmallText(context, view.shortFuelText, x, y + LINE_HEIGHT, width, centered, color);
    }
}
