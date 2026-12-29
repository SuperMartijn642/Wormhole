package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

class TargetsPreview extends WidgetBase {

    private static final DyeColor[] COLORS = {DyeColor.BLUE, DyeColor.ORANGE, DyeColor.LIME, DyeColor.PURPLE, DyeColor.RED, DyeColor.CYAN, DyeColor.YELLOW, DyeColor.PINK};
    private static final int ROW_HEIGHT = 9, MIN_COLUMN_WIDTH = 56;
    private static final int ICON_GAP = 3, LIST_GAP = 6;

    private final PreviewContext values;
    private final ConfigValue<Integer> capacity;
    private final Item holder;
    private final String[] targetNames = new String[WormholeConfig.MAX_TARGET_CAPACITY];
    private String name, countText, moreText;
    private int lastCount, lastMore;

    public TargetsPreview(PreviewContext values, ConfigValue<Integer> capacity, Item holder){
        this.values = values;
        this.capacity = capacity;
        this.holder = holder;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        this.name = WormholePreviews.getName(this.holder);
        for(int i = 0; i < this.targetNames.length; i++)
            this.targetNames[i] = WormholePreviews.text(context.getText(), "targets.target", i + 1);
        this.lastCount = this.lastMore = 0;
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
        Rect bounds = this.getBounds();
        int count = this.values.get(this.capacity);
        // In a low preview the list is next to the item rather than below it, which leaves room for a large icon
        boolean beside = WormholePreviews.isLow(bounds) && WormholePreviews.hasTextBeside(bounds) && bounds.width() >= 4 * MIN_COLUMN_WIDTH;
        int iconSize = WormholePreviews.iconSize(beside ? bounds.height() : bounds.height() / 3);
        int textX = bounds.x() + iconSize + ICON_GAP;
        int textWidth = bounds.right() - textX;
        Rect list;
        if(beside){
            // The number of targets has to be known to get the width of its text
            this.updateCountText(context.getText(), count);
            textWidth = Math.min(bounds.width() / 3, Math.max(WormholePreviews.smallWidth(context.getText(), this.name), WormholePreviews.smallWidth(context.getText(), this.countText)));
            list = bounds.inset(iconSize + ICON_GAP + textWidth + LIST_GAP, 0, 0, 0);
        }else
            list = bounds.inset(0, iconSize + ICON_GAP, 0, 0);
        int columns = Math.max(1, list.width() / MIN_COLUMN_WIDTH), rows = Math.max(1, list.height() / ROW_HEIGHT);
        // The last place is for the number of remaining targets when not all of them fit
        int shown = count <= columns * rows ? count : columns * rows - 1;
        this.updateCountText(context.getText(), count);
        this.updateMoreText(context.getText(), count - shown);

        int textY = bounds.y() + (beside ? (bounds.height() - 16) / 2 : (iconSize - 16) / 2);
        context.item(this.holder, bounds.x(), beside ? bounds.y() + (bounds.height() - iconSize) / 2 : bounds.y(), iconSize);
        WormholePreviews.drawSmallText(context, this.name, textX, textY + 1, textWidth, false, ThemeColour.TEXT.argb());
        WormholePreviews.drawSmallText(context, this.countText, textX, textY + 9, textWidth, false, ThemeColour.AMBER.argb());

        int listY = list.y() + (beside ? Math.max(0, list.height() - Math.min(rows, count) * ROW_HEIGHT) / 2 : 0);
        int columnWidth = list.width() / columns;
        for(int i = 0; i < shown; i++){
            int x = list.x() + i / rows * columnWidth, y = listY + i % rows * ROW_HEIGHT;
            context.fill(x, y, columnWidth - 2, ROW_HEIGHT - 1, ThemeColour.CARD.argb());
            context.fill(x + 2, y + 2, 4, 4, 0xff000000 | CommonColors.TEXTURE_TINT_COLORS.pick(COLORS[i % COLORS.length]));
            WormholePreviews.drawSmallText(context, this.targetNames[i], x + 9, y + 1, columnWidth - 13, false, ThemeColour.TEXT.argb());
        }
        if(shown < count)
            WormholePreviews.drawSmallText(context, this.moreText, list.x() + shown / rows * columnWidth + 2, listY + shown % rows * ROW_HEIGHT + 1, columnWidth - 6, false, ThemeColour.TEXT_MUTED.argb());
    }

    private void updateCountText(TextMetrics metrics, int count){
        if(count != this.lastCount){
            this.lastCount = count;
            this.countText = WormholePreviews.text(metrics, count == 1 ? "targets.count.one" : "targets.count", count);
        }
    }

    private void updateMoreText(TextMetrics metrics, int more){
        if(more != this.lastMore){
            this.lastMore = more;
            this.moreText = metrics.translate(Message.translatable("wormhole.portal_display.more_targets", "+%s more", more));
        }
    }
}
