package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.papyrus.api.screen.preview.Previews;
import com.supermartijn642.wormhole.WormholeConfig;

class LargestSizePreview {

    public static Widget create(PreviewContext values, boolean display){
        PreviewScene scene = new PreviewScene();
        Widget preview = Previews.draw(WormholePreviews.PREFERRED_HEIGHT, (context, area) -> {
            if(display)
                scene.renderDisplay(context, area, values.get(WormholeConfig.maxDisplaySize));
            else
                scene.renderPortal(context, area, getPortalWidth(values), getPortalHeight(values), values.get(WormholeConfig.requireCorners) ? 1 : 0);
        });
        return Previews.captioned(preview, () -> {
            int width = display ? values.get(WormholeConfig.maxDisplaySize) : getPortalWidth(values);
            int height = display ? width : getPortalHeight(values);
            return WormholePreviews.message(width * height == 1 ? "size.one" : "size", width, height);
        });
    }

    private static int getPortalWidth(PreviewContext values){
        return (int)Math.sqrt(values.get(WormholeConfig.maxPortalSize));
    }

    private static int getPortalHeight(PreviewContext values){
        int width = getPortalWidth(values);
        return Math.min(values.get(WormholeConfig.maxPortalSize) / width, width + 1);
    }
}
