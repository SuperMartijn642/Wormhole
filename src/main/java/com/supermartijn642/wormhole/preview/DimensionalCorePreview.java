package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

class DimensionalCorePreview extends WidgetBase {

    private static final ResourceLocation CORE_ON = ResourceLocation.fromNamespaceAndPath("wormhole", "dimensional_core_on");
    private static final ResourceLocation CORE_OFF = ResourceLocation.fromNamespaceAndPath("wormhole", "dimensional_core_off");
    private static final ResourceLocation PORTAL = ResourceLocation.fromNamespaceAndPath("wormhole", "portal/new/portal_red");
    private static final ResourceLocation NETHERRACK = ResourceLocation.withDefaultNamespace("textures/block/netherrack.png");
    private static final int NETHER_TOP_COLOR = 0xff5c1512, NETHER_BOTTOM_COLOR = 0xff260707, CLOSED_COLOR = 0xff10131c;
    private static final int TRANSLUCENT_SURFACE_COLOR = 0x99ffffff;

    private static final int OUTER_PORTAL_SIZE = 4;
    private static final int MAX_BLOCK_SIZE = 16;
    private static final int TITLE_HEIGHT = 10, STATE_HEIGHT = 9;
    private static final int MAX_LOW_PORTAL_WIDTH = 64;

    private final PreviewContext values;
    private final ItemStack core = new ItemStack(Wormhole.dimensional_core);
    private String name, title, disabledText;
    private String withOpenText, withClosedText, withoutOpenText, withoutClosedText;

    public DimensionalCorePreview(PreviewContext values){
        this.values = values;
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        TextMetrics metrics = context.getText();
        this.name = WormholePreviews.getName(this.core);
        this.title = WormholePreviews.text(metrics, "core.title");
        this.disabledText = WormholePreviews.text(metrics, "core.disabled");
        this.withOpenText = WormholePreviews.text(metrics, "core.with.open");
        this.withClosedText = WormholePreviews.text(metrics, "core.with.closed");
        this.withoutOpenText = WormholePreviews.text(metrics, "core.without.open");
        this.withoutClosedText = WormholePreviews.text(metrics, "core.without.closed");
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
        boolean canTravel = this.values.get(WormholeConfig.allowInterdimensionalTravel);
        boolean opensWithout = canTravel && !this.values.get(WormholeConfig.requireDimensionalCore);
        String title = canTravel ? this.title : this.disabledText;
        int textColor = ThemeColour.TEXT.argb(), nameColor = ThemeColour.AMBER.argb();

        Rect bounds = this.getBounds();
        if(WormholePreviews.isLow(bounds)){
            int portalWidth = Math.min(MAX_LOW_PORTAL_WIDTH, bounds.width() / 3);
            this.renderPortals(context, bounds.x(), bounds.y(), portalWidth, bounds.height(), canTravel, opensWithout);
            int textX = bounds.x() + 2 * portalWidth + 4, textWidth = Math.max(0, bounds.right() - textX);
            int iconSize = WormholePreviews.iconSize(bounds.height() - TITLE_HEIGHT - STATE_HEIGHT);
            int y = bounds.y() + Math.max(0, bounds.height() - TITLE_HEIGHT - iconSize - STATE_HEIGHT) / 2;
            WormholePreviews.drawSmallText(context, title, textX, y + 1, textWidth, true, textColor);
            context.item(this.core, textX + (textWidth - iconSize) / 2, y + TITLE_HEIGHT, iconSize);
            WormholePreviews.drawSmallText(context, this.name, textX, y + TITLE_HEIGHT + iconSize + 1, textWidth, true, nameColor);
            return;
        }

        WormholePreviews.drawText(context, title, bounds.x(), bounds.y(), bounds.width(), 1, true, textColor);
        int iconSize = WormholePreviews.iconSize(bounds.height() / 4);
        int nameY = bounds.bottom() - iconSize;
        this.renderPortals(context, bounds.x(), bounds.y() + TITLE_HEIGHT, bounds.width() / 2, bounds.height() - TITLE_HEIGHT - iconSize - 2, canTravel, opensWithout);
        int nameWidth = Math.min(context.getText().width(this.name), bounds.width() - iconSize - 3);
        int nameX = bounds.x() + (bounds.width() - nameWidth - iconSize - 3) / 2;
        context.item(this.core, nameX, nameY, iconSize);
        WormholePreviews.drawText(context, this.name, nameX + iconSize + 3, nameY + (iconSize - 8) / 2, nameWidth, 1, false, nameColor);
    }

    private void renderPortals(DrawContext context, int x, int y, int portalWidth, int height, boolean opensWith, boolean opensWithout){
        int block = Math.max(1, Math.min(MAX_BLOCK_SIZE, Math.min((height - STATE_HEIGHT) / OUTER_PORTAL_SIZE, (portalWidth - 4) / OUTER_PORTAL_SIZE)));
        int offset = (portalWidth - OUTER_PORTAL_SIZE * block) / 2, textY = y + OUTER_PORTAL_SIZE * block + 2;
        renderPortal(context, x + offset, y, block, true, opensWith);
        renderPortal(context, x + portalWidth + offset, y, block, false, opensWithout);
        int openColor = ThemeColour.GREEN.argb(), closedColor = ThemeColour.TEXT_INVALID.argb();
        WormholePreviews.drawSmallText(context, opensWith ? this.withOpenText : this.withClosedText, x + 1, textY, portalWidth - 2, true, opensWith ? openColor : closedColor);
        WormholePreviews.drawSmallText(context, opensWithout ? this.withoutOpenText : this.withoutClosedText, x + portalWidth + 1, textY, portalWidth - 2, true, opensWithout ? openColor : closedColor);
    }

    private static void renderPortal(DrawContext context, int x, int y, int block, boolean hasCore, boolean open){
        int left = x + block, top = y + block, last = OUTER_PORTAL_SIZE - 1, right = x + last * block, bottom = y + last * block;
        if(open){
            context.fillGradient(left, top, right - left, bottom - top, NETHER_TOP_COLOR, NETHER_BOTTOM_COLOR);
            int ground = Math.max(1, block / 2);
            for(int i = 1; i < last; i++)
                context.texture(NETHERRACK, x + i * block, bottom - ground, block, ground, 0, 0, 16, 8, 16, 16);
            PreviewScene.renderSurface(context, PORTAL, block, left, top, right, bottom, TRANSLUCENT_SURFACE_COLOR);
        }else
            context.fill(left, top, right - left, bottom - top, CLOSED_COLOR);

        for(int i = 0; i < OUTER_PORTAL_SIZE; i++){
            context.blockTexture(PreviewScene.FRAME, x + i * block, y, block, block);
            boolean isCore = hasCore && i == 1;
            context.blockTexture(isCore ? open ? CORE_ON : CORE_OFF : PreviewScene.FRAME, x + i * block, bottom, block, block);
            if(i > 0 && i < last){
                context.blockTexture(PreviewScene.FRAME, x, y + i * block, block, block);
                context.blockTexture(PreviewScene.FRAME, right, y + i * block, block, block);
            }
        }
        if(hasCore)
            context.outline(left - 1, bottom - 1, block + 2, block + 2, ThemeColour.AMBER.argb());
    }
}
