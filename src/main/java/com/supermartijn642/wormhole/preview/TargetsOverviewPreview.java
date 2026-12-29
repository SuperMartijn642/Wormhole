package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.world.item.ItemStack;

import java.util.List;

class TargetsOverviewPreview extends WidgetBase {

    private static final int NUMBER_HEIGHT = 12;
    private static final int TEXT_HEIGHT = 7;
    private static final int ONE_ROW_WIDTH = 170;

    private final PreviewContext values;
    private final List<ConfigValue<Integer>> capacities = List.of(
        WormholeConfig.basicDeviceTargetCount, WormholeConfig.advancedDeviceTargetCount,
        WormholeConfig.stabilizerTargetCapacity, WormholeConfig.basicTargetCellCapacity, WormholeConfig.advancedTargetCellCapacity
    );
    private final ItemStack[] holders = {
        new ItemStack(Wormhole.target_device), new ItemStack(Wormhole.advanced_target_device),
        new ItemStack(Wormhole.portal_stabilizer), new ItemStack(Wormhole.basic_target_cell), new ItemStack(Wormhole.advanced_target_cell)
    };
    private final int[] lastCounts = new int[this.holders.length];
    private final String[] countTexts = new String[this.holders.length];
    private String text;

    public TargetsOverviewPreview(PreviewContext values){
        this.values = values;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.text = WormholePreviews.text(context.getText(), "targets.overview");
    }

    @Override
    public int getPreferredWidth(){
        return WormholePreviews.PREFERRED_WIDTH;
    }

    @Override
    public int getPreferredHeight(int width){
        return width < ONE_ROW_WIDTH ? 2 * (32 + NUMBER_HEIGHT) + TEXT_HEIGHT : 32 + NUMBER_HEIGHT + TEXT_HEIGHT;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        Rect bounds = this.getBounds();
        int iconSize = WormholePreviews.iconSize(Math.min(bounds.width() / this.holders.length - 2, bounds.height() - NUMBER_HEIGHT - TEXT_HEIGHT));
        int largeIconSize = WormholePreviews.iconSize(Math.min(bounds.width() / 3 - 2, (bounds.height() - TEXT_HEIGHT) / 2 - NUMBER_HEIGHT));
        int rows = largeIconSize > iconSize ? 2 : 1;
        if(rows == 2)
            iconSize = largeIconSize;
        int rowHeight = iconSize + NUMBER_HEIGHT;
        int columns = rows == 2 ? 3 : this.holders.length, width = bounds.width() / columns;
        int top = bounds.y() + Math.max(0, bounds.height() - rows * rowHeight - TEXT_HEIGHT) / 2;

        ConfigValue<?> selected = this.values.getSelected();
        // The list can't be searched for null
        int highlighted = selected == null ? -1 : this.capacities.indexOf(selected);
        for(int i = 0; i < this.holders.length; i++){
            int count = this.values.get(this.capacities.get(i));
            if(count != this.lastCounts[i]){
                this.lastCounts[i] = count;
                this.countTexts[i] = Integer.toString(count);
            }
            int row = i / columns;
            int x = bounds.x() + i % columns * width + row * width / 2, y = top + row * rowHeight;
            context.pushAlpha(highlighted < 0 || i == highlighted ? 1 : WormholePreviews.FADED_ALPHA);
            context.item(this.holders[i], x + (width - iconSize) / 2, y, iconSize);
            WormholePreviews.drawText(context, this.countTexts[i], x, y + iconSize + 2, width, 1, true, ThemeColour.AMBER.argb());
            context.popAlpha();
            if(bounds.contains(mouseX, mouseY) && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + rowHeight)
                context.tooltip(List.of(Message.literal(WormholePreviews.getName(this.holders[i]))), mouseX, mouseY);
        }
        WormholePreviews.drawSmallText(context, this.text, bounds.x(), top + rows * rowHeight, bounds.width(), true, ThemeColour.TEXT_MUTED.argb());
    }
}
