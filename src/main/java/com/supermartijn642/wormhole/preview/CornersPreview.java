package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.AnimationClock;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.papyrus.api.screen.preview.Previews;
import com.supermartijn642.wormhole.WormholeConfig;

class CornersPreview {

    private static final int PORTAL_SIZE = 3;
    private static final int CORNERS_TOGGLE_MILLIS = 1500;

    public static Widget create(PreviewContext values){
        PreviewScene scene = new PreviewScene();
        AnimatedValue corners = new AnimatedValue(1, 250, true);
        Widget preview = Previews.draw(WormholePreviews.PREFERRED_HEIGHT, (context, area) -> {
            AnimationClock clock = context.getClock();
            if(values.get(WormholeConfig.requireCorners))
                corners.set(1, clock);
            else if(clock.getMode() == AnimationMode.ON)
                corners.set(clock.getMillis() / CORNERS_TOGGLE_MILLIS % 2 == 0 ? 1 : 0, clock);
            else
                corners.jump(0.5f);
            scene.renderPortal(context, area, PORTAL_SIZE, PORTAL_SIZE, corners.get(clock));
        });
        return Previews.captioned(preview, () -> WormholePreviews.message(values.get(WormholeConfig.requireCorners) ? "corners.required" : "corners.optional"));
    }
}
