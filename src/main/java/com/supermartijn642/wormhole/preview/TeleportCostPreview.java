package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.papyrus.api.screen.preview.Previews;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.portal.DistanceCostType;
import com.supermartijn642.wormhole.portal.PortalGroup;

import java.util.List;

class TeleportCostPreview extends ContainerWidget {

    private static final int[] RANGES = {1000, 10000, 100000};
    private static final int HEADER_HEIGHT = 17;

    private final PreviewContext values;
    private final WidgetBase rangeButton;
    private int range = 1;

    public TeleportCostPreview(PreviewContext values){
        super(new OverlayLayout());
        this.values = values;
        this.add(new Graph());
        this.rangeButton = (WidgetBase)this.add(Previews.button(() -> WormholePreviews.message("teleport.range", WormholePreviews.formatFraction(RANGES[this.range])), this::nextRange));
    }

    private void nextRange(){
        this.range = (this.range + 1) % RANGES.length;
        // The width of the button depends on its text
        this.relayout();
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        // The width of the button depends on the language
        this.relayout();
    }

    private static float getAlpha(boolean faded){
        return faded ? WormholePreviews.FADED_ALPHA : 1;
    }

    private boolean requiresPower(){
        return this.values.get(WormholeConfig.requirePower);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.rangeButton.setVisible(this.requiresPower());
        super.render(context, mouseX, mouseY);
    }

    private static class OverlayLayout implements Layout {

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return WormholePreviews.PREFERRED_WIDTH;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return WormholePreviews.PREFERRED_WIDTH;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return WormholePreviews.PREFERRED_HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            // The children are added one by one
            if(children.size() < 2)
                return;
            children.get(0).setBounds(area);
            int buttonWidth = Math.min(area.width(), children.get(1).getPreferredWidth());
            children.get(1).setBounds(new Rect(area.right() - buttonWidth, area.y(), buttonWidth, HEADER_HEIGHT - 1));
        }
    }

    private class Graph extends WidgetBase {

        private static final int COST_HEIGHT = 11, SMALL_LINE_HEIGHT = 8;
        private static final int BESIDE_TEXT_WIDTH = 116;
        private static final int LABEL_HEIGHT = 7, LABEL_POSITIONS = 9, MAX_LABELS = 3;
        private static final int LEGEND_LINE_WIDTH = 8, LEGEND_GAP = 6;
        private static final int AREA_COLOR = 0x4093dbff;
        private static final int CURVE_COLUMN_STEP = 2;
        // Drawn in parts of a pixel, so the top of the area follows the curve
        private static final int AREA_STEPS_PER_PIXEL = 4;

        private final Curve edited = new Curve(), saved = new Curve();
        private final AnimatedValue animatedTopCost = new AnimatedValue(0, 200, false);
        private float topCost;
        private boolean otherDimensions;
        private float curveAlpha = 1, dimensionAlpha = 1;
        private boolean showSavedCurve, showSavedDimension;
        private Rect plot = Rect.EMPTY, textArea = Rect.EMPTY;
        private double markerFraction = 0.1;
        private boolean dragging = false;

        private final int[] labelX = new int[MAX_LABELS], labelY = new int[MAX_LABELS], labelWidth = new int[MAX_LABELS];
        private int labels;
        private boolean showLegend;

        private boolean outdated = true;
        private int lastDistance, lastCost, lastDimensionCost, lastCapacity;
        private String costText, dimensionCostText, perCellText;
        private String sameDimensionText, otherDimensionText, savedText, freeText;

        @Override
        public void attach(ScreenContext context){
            super.attach(context);
            this.outdated = true;
            this.freeText = WormholePreviews.text(context.getText(), "teleport.free");
        }

        @Override
        public void detach(){
            super.detach();
            this.dragging = false;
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
        protected void onBoundsChanged(Rect oldBounds){
            Rect bounds = this.getBounds();
            if(WormholePreviews.hasTextBeside(bounds)){
                int textWidth = Math.min(BESIDE_TEXT_WIDTH, bounds.width() / 2);
                this.plot = bounds.inset(0, 0, textWidth + 4, 0);
                this.textArea = bounds.inset(bounds.width() - textWidth, HEADER_HEIGHT, 0, 0);
            }else{
                int textHeight = COST_HEIGHT + 2 * SMALL_LINE_HEIGHT;
                this.plot = bounds.inset(0, HEADER_HEIGHT, 0, textHeight);
                this.textArea = bounds.inset(0, bounds.height() - textHeight, 0, 0);
            }
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY){
            if(!TeleportCostPreview.this.requiresPower()){
                Rect bounds = this.getBounds();
                WormholePreviews.drawText(context, this.freeText, bounds.x(), bounds.y() + (bounds.height() - 8) / 2, bounds.width(), 1, true, ThemeColour.TEXT.argb());
                return;
            }
            Rect plot = this.plot;
            if(plot.width() < 2 || plot.height() < 2)
                return;
            this.otherDimensions = TeleportCostPreview.this.values.get(WormholeConfig.allowInterdimensionalTravel);
            this.updateCurves();
            this.updateTexts(context.getText());
            // The saved costs aren't known when power wasn't required yet
            boolean hasSavedCosts = WormholeConfig.requirePower.get();
            this.showSavedCurve = hasSavedCosts && !this.edited.hasSameCurve(this.saved);
            this.showSavedDimension = hasSavedCosts && this.otherDimensions && this.edited.dimensionTeleportCost != this.saved.dimensionTeleportCost;
            this.updateScale(context);
            ConfigValue<?> selected = TeleportCostPreview.this.values.getSelected();
            this.curveAlpha = getAlpha(this.otherDimensions && selected == WormholeConfig.dimensionPowerDrain);
            this.dimensionAlpha = getAlpha(selected == WormholeConfig.distanceCostType || selected == WormholeConfig.distancePowerDrain);

            context.pushClip(plot);
            context.fill(plot.x(), plot.y(), plot.width(), plot.height(), ThemeColour.CARD.argb());
            context.pushAlpha(this.curveAlpha);
            this.renderArea(context);
            if(this.showSavedCurve)
                this.renderCurve(context, this.saved, ThemeColour.TEXT_MUTED.argb());
            context.popAlpha();
            context.pushAlpha(this.dimensionAlpha);
            if(this.showSavedDimension)
                context.fill(plot.x(), this.getDimensionLineY(this.saved), plot.width(), 1, ThemeColour.TEXT_MUTED.argb());
            if(this.otherDimensions)
                context.fill(plot.x(), this.getDimensionLineY(this.edited), plot.width(), 1, ThemeColour.AMBER.argb());
            context.popAlpha();
            context.pushAlpha(this.curveAlpha);
            this.renderCurve(context, this.edited, ThemeColour.CYAN.argb());
            int markerX = plot.x() + this.getMarkerColumn(), markerY = this.getMarkerY();
            context.fill(markerX, markerY, 1, plot.bottom() - markerY, 0x80ffffff);
            context.fill(markerX - 1, markerY - 1, 3, 3, ThemeColour.TEXT.argb());
            context.popAlpha();
            this.renderLabels(context);
            context.popClip();
            if(this.isFocused() && this.getContext().isKeyboardFocus())
                context.outline(plot.x(), plot.y(), plot.width(), plot.height(), ThemeColour.CYAN.argb());

            this.renderTexts(context);
        }

        private void updateScale(DrawContext context){
            double highest = Math.max(1, this.edited.getHighestCost(this.otherDimensions));
            if(this.showSavedCurve || this.showSavedDimension)
                highest = Math.max(highest, this.saved.getHighestCost(this.otherDimensions));
            float target = (float)(highest * 1.15);
            if(this.animatedTopCost.getTarget() == 0)
                this.animatedTopCost.jump(target);
            else
                this.animatedTopCost.set(target, context.getClock());
            this.topCost = this.animatedTopCost.get(context.getClock());
        }

        private void renderArea(DrawContext context){
            context.pushTransform();
            context.translate(this.plot.x(), this.plot.y());
            context.scale(1, 1f / AREA_STEPS_PER_PIXEL);
            int bottom = this.plot.height() * AREA_STEPS_PER_PIXEL;
            for(int i = 0; i < this.edited.costs.length; i++){
                int y = Math.round((this.toScreenY(this.edited.costs[i]) - this.plot.y()) * AREA_STEPS_PER_PIXEL);
                context.fill(i, y, 1, bottom - y, AREA_COLOR);
            }
            context.popTransform();
        }

        private void renderCurve(DrawContext context, Curve curve, int color){
            int last = curve.costs.length - 1;
            float previousY = this.toScreenY(curve.costs[0]);
            for(int i = 0; i < last; i += CURVE_COLUMN_STEP){
                int next = Math.min(last, i + CURVE_COLUMN_STEP);
                float y = this.toScreenY(curve.costs[next]);
                context.line(this.plot.x() + i, previousY, this.plot.x() + (next == last ? last + 1 : next), y, 1, color);
                previousY = y;
            }
        }

        private void renderTexts(DrawContext context){
            Rect area = this.textArea;
            TextMetrics metrics = context.getText();
            if(WormholePreviews.hasTextBeside(this.getBounds())){
                int lineHeight = Math.min(10, area.height() / 4), y = area.y() + 1;
                context.pushAlpha(this.curveAlpha);
                WormholePreviews.drawSmallText(context, this.costText, area.x(), y, area.width(), false, ThemeColour.CYAN.argb());
                y += lineHeight;
                if(this.fitsPerCellText(metrics, area.width())){
                    WormholePreviews.drawSmallText(context, this.perCellText, area.x(), y, area.width(), false, ThemeColour.TEXT_MUTED.argb());
                    y += lineHeight;
                }
                context.popAlpha();
                if(this.otherDimensions){
                    context.pushAlpha(this.dimensionAlpha);
                    WormholePreviews.drawSmallText(context, this.dimensionCostText, area.x(), y, area.width(), false, ThemeColour.AMBER.argb());
                    context.popAlpha();
                    y += lineHeight;
                }
                if(this.showLegend)
                    this.renderLegend(context, area.x(), y);
                return;
            }

            context.pushAlpha(this.curveAlpha);
            WormholePreviews.drawText(context, this.costText, area.x(), area.y() + 2, area.width(), 1, true, ThemeColour.CYAN.argb());
            int legendWidth = this.showLegend ? LEGEND_LINE_WIDTH + 2 + WormholePreviews.smallWidth(metrics, this.savedText) : 0;
            int space = this.showLegend ? area.width() - legendWidth - LEGEND_GAP : area.width();
            int perCellWidth = this.fitsPerCellText(metrics, space) ? Math.min(space, WormholePreviews.smallWidth(metrics, this.perCellText)) : 0;
            int gap = this.showLegend && perCellWidth > 0 ? LEGEND_GAP : 0;
            int x = area.x() + (area.width() - perCellWidth - gap - legendWidth) / 2, y = area.y() + COST_HEIGHT + 1;
            WormholePreviews.drawSmallText(context, this.perCellText, x, y, perCellWidth, false, ThemeColour.TEXT_MUTED.argb());
            context.popAlpha();
            if(this.showLegend)
                this.renderLegend(context, x + perCellWidth + gap, y);
            if(this.otherDimensions){
                context.pushAlpha(this.dimensionAlpha);
                WormholePreviews.drawSmallText(context, this.dimensionCostText, area.x(), y + SMALL_LINE_HEIGHT, area.width(), true, ThemeColour.AMBER.argb());
                context.popAlpha();
            }
        }

        private boolean fitsPerCellText(TextMetrics metrics, int width){
            return this.lastCost <= this.lastCapacity || WormholePreviews.smallWidth(metrics, this.perCellText) <= width;
        }

        private void renderLegend(DrawContext context, int x, int y){
            context.fill(x, y + 2, LEGEND_LINE_WIDTH, 1, ThemeColour.TEXT_MUTED.argb());
            WormholePreviews.drawSmallText(context, this.savedText, x + LEGEND_LINE_WIDTH + 2, y, WormholePreviews.smallWidth(context.getText(), this.savedText), false, ThemeColour.TEXT_MUTED.argb());
        }

        private void renderLabels(DrawContext context){
            this.labels = 0;
            // The saved lines go first, as the costs in the texts have the colors of the other lines
            int savedColor = ThemeColour.TEXT_MUTED.argb();
            boolean hasSavedLabel = this.showSavedCurve && this.tryRenderLabel(context, this.savedText, this.saved, false, savedColor)
                || this.showSavedDimension && this.tryRenderLabel(context, this.savedText, this.saved, true, savedColor);
            this.showLegend = (this.showSavedCurve || this.showSavedDimension) && !hasSavedLabel;
            if(this.otherDimensions){
                context.pushAlpha(this.dimensionAlpha);
                this.tryRenderLabel(context, this.otherDimensionText, this.edited, true, ThemeColour.AMBER.argb());
                context.popAlpha();
            }
            context.pushAlpha(this.curveAlpha);
            this.tryRenderLabel(context, this.sameDimensionText, this.edited, false, ThemeColour.CYAN.argb());
            context.popAlpha();
        }

        private boolean tryRenderLabel(DrawContext context, String text, Curve curve, boolean dimensionLine, int color){
            int width = WormholePreviews.smallWidth(context.getText(), text);
            int space = this.plot.width() - width - 4;
            if(space < 0)
                return false;
            for(int i = 0; i < 2 * LABEL_POSITIONS; i++){
                boolean above = i < LABEL_POSITIONS;
                int column = 2 + space - space * (i % LABEL_POSITIONS) / (LABEL_POSITIONS - 1);
                // Costs go up with the distance, so the curve is highest at the end of the label
                float lineY = this.getLineY(curve, dimensionLine, above ? column + width : column);
                int y = above ? (int)Math.floor(lineY) - LABEL_HEIGHT - 1 : (int)Math.ceil(lineY) + 2;
                if(!this.isFree(column, y, width) || curve == this.edited && this.isUnderSavedLine(dimensionLine, column, y, width))
                    continue;
                WormholePreviews.drawSmallText(context, text, this.plot.x() + column, y, width, false, color);
                this.labelX[this.labels] = column;
                this.labelY[this.labels] = y;
                this.labelWidth[this.labels] = width;
                this.labels++;
                return true;
            }
            return false;
        }

        private boolean isFree(int column, int y, int width){
            if(y <= this.plot.y() || y + LABEL_HEIGHT > this.plot.bottom())
                return false;
            int markerColumn = this.getMarkerColumn();
            if(markerColumn >= column - 2 && markerColumn <= column + width + 1 && y + LABEL_HEIGHT > this.getMarkerY() - 2)
                return false;
            if(this.touchesCurve(this.edited, column, y, width) || this.showSavedCurve && this.touchesCurve(this.saved, column, y, width))
                return false;
            if(this.otherDimensions && this.touchesDimensionLine(this.edited, y) || this.showSavedDimension && this.touchesDimensionLine(this.saved, y))
                return false;
            for(int i = 0; i < this.labels; i++){
                if(column < this.labelX[i] + this.labelWidth[i] + 2 && this.labelX[i] < column + width + 2 && y < this.labelY[i] + LABEL_HEIGHT && this.labelY[i] < y + LABEL_HEIGHT)
                    return false;
            }
            return true;
        }

        private boolean touchesCurve(Curve curve, int column, int y, int width){
            return y < this.toScreenY(curve.costs[column]) + 1 && y + LABEL_HEIGHT > this.toScreenY(curve.costs[column + width]) - 1;
        }

        private boolean touchesDimensionLine(Curve curve, int y){
            int lineY = this.getDimensionLineY(curve);
            return y < lineY + 1 && y + LABEL_HEIGHT > lineY;
        }

        // A label directly under a saved line would look like the label of that line
        private boolean isUnderSavedLine(boolean dimensionLine, int column, int y, int width){
            for(int i = 0; i < 3; i++){
                int lineColumn = column + width * i / 2;
                float lineY = this.getLineY(this.edited, dimensionLine, lineColumn);
                if(this.showSavedCurve && isDirectlyUnder(y, this.getLineY(this.saved, false, lineColumn), lineY)
                    || this.showSavedDimension && isDirectlyUnder(y, this.getLineY(this.saved, true, lineColumn), lineY))
                    return true;
            }
            return false;
        }

        private static boolean isDirectlyUnder(int labelY, float savedLineY, float ownLineY){
            return savedLineY <= labelY && labelY - savedLineY < LABEL_HEIGHT && (ownLineY > labelY || ownLineY < savedLineY);
        }

        private float toScreenY(double cost){
            return this.plot.bottom() - 1 - (float)(cost / this.topCost * (this.plot.height() - 1));
        }

        private float getLineY(Curve curve, boolean dimensionLine, int column){
            return dimensionLine ? this.getDimensionLineY(curve) : this.toScreenY(curve.costs[column]);
        }

        private int getDimensionLineY(Curve curve){
            return Math.round(this.toScreenY(curve.dimensionTeleportCost));
        }

        private int getMarkerColumn(){
            return (int)Math.round(this.markerFraction * (this.plot.width() - 1));
        }

        private int getMarkerY(){
            return Math.round(this.toScreenY(this.edited.costs[this.getMarkerColumn()]));
        }

        private int getMarkerDistance(){
            return Math.max(1, (int)Math.round(this.markerFraction * RANGES[TeleportCostPreview.this.range]));
        }

        private void updateCurves(){
            PreviewContext values = TeleportCostPreview.this.values;
            int range = RANGES[TeleportCostPreview.this.range];
            this.edited.update(
                values.get(WormholeConfig.travelPowerDrain), values.get(WormholeConfig.distanceCostType), values.get(WormholeConfig.distancePowerDrain),
                values.get(WormholeConfig.dimensionPowerDrain), range, this.plot.width()
            );
            this.saved.update(
                WormholeConfig.travelPowerDrain.get(), WormholeConfig.distanceCostType.get(), WormholeConfig.distancePowerDrain.get(),
                WormholeConfig.dimensionPowerDrain.get(), range, this.plot.width()
            );
        }

        private void updateTexts(TextMetrics metrics){
            int distance = this.getMarkerDistance(), cost = this.edited.getCost(distance), dimensionCost = this.edited.dimensionTeleportCost;
            int capacity = TeleportCostPreview.this.values.get(WormholeConfig.basicEnergyCellCapacity);
            if(!this.outdated && distance == this.lastDistance && cost == this.lastCost && dimensionCost == this.lastDimensionCost && capacity == this.lastCapacity)
                return;

            if(this.outdated){
                this.sameDimensionText = WormholePreviews.text(metrics, "teleport.same_dimension");
                this.otherDimensionText = WormholePreviews.text(metrics, "teleport.other_dimension");
                this.savedText = WormholePreviews.text(metrics, "teleport.saved");
            }
            this.outdated = false;
            this.lastDistance = distance;
            this.lastCost = cost;
            this.lastDimensionCost = dimensionCost;
            this.lastCapacity = capacity;
            this.costText = WormholePreviews.text(metrics, distance == 1 ? "teleport.cost.one" : "teleport.cost", WormholePreviews.formatNumber(metrics, distance), WormholePreviews.formatEnergy(metrics, cost));
            this.dimensionCostText = WormholePreviews.text(metrics, "teleport.other_dimension_cost", WormholePreviews.formatEnergy(metrics, dimensionCost));
            if(cost == 0)
                this.perCellText = this.freeText;
            else if(cost > capacity)
                this.perCellText = WormholePreviews.text(metrics, "teleport.more_than_cell");
            else
                this.perCellText = WormholePreviews.text(metrics, capacity / cost == 1 ? "teleport.per_cell.one" : "teleport.per_cell", WormholePreviews.formatNumber(metrics, capacity / cost));
        }

        private void setMarker(double fraction){
            this.markerFraction = Math.min(Math.max(fraction, 0), 1);
        }

        private void moveMarkerTo(double mouseX){
            this.setMarker((mouseX - this.plot.x()) / Math.max(1, this.plot.width() - 1));
        }

        @Override
        public boolean isFocusable(){
            return TeleportCostPreview.this.requiresPower();
        }

        @Override
        public boolean mouseClicked(MouseInput input, boolean doubleClick){
            if(!input.isLeft() || !TeleportCostPreview.this.requiresPower() || !this.plot.contains(input.x(), input.y()))
                return false;
            this.dragging = true;
            this.moveMarkerTo(input.x());
            return true;
        }

        @Override
        public boolean mouseDragged(MouseInput input, double dragX, double dragY){
            if(!this.dragging)
                return false;
            this.moveMarkerTo(input.x());
            return true;
        }

        @Override
        public boolean mouseReleased(MouseInput input){
            if(!this.dragging)
                return false;
            this.dragging = false;
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
            // Keeps the preview in place while dragging
            return this.dragging;
        }

        @Override
        public boolean keyPressed(KeyInput input){
            if(!TeleportCostPreview.this.requiresPower())
                return false;
            if(input.is(Keys.LEFT))
                this.setMarker(this.markerFraction - 0.01);
            else if(input.is(Keys.RIGHT))
                this.setMarker(this.markerFraction + 0.01);
            else if(input.is(Keys.PAGE_DOWN))
                this.setMarker(this.markerFraction - 0.1);
            else if(input.is(Keys.PAGE_UP))
                this.setMarker(this.markerFraction + 0.1);
            else if(input.is(Keys.HOME))
                this.setMarker(0);
            else if(input.is(Keys.END))
                this.setMarker(1);
            else
                return false;
            this.updateCurves();
            this.updateTexts(this.getContext().getText());
            this.getContext().narrate(this);
            return true;
        }

        @Override
        public void narrate(Narration narration){
            String title = WormholePreviews.text(this.getContext().getText(), "teleport.title");
            if(!TeleportCostPreview.this.requiresPower()){
                narration.title(Message.literal(title + ", " + this.freeText));
                return;
            }
            if(this.costText != null)
                title += ", " + this.costText + (this.otherDimensions ? ", " + this.dimensionCostText : "");
            narration.title(Message.literal(title));
            narration.usage(WormholePreviews.message("teleport.usage"));
        }
    }

    private static class Curve {

        private int travelCost, dimensionCost;
        private DistanceCostType type;
        private double distanceCost;
        private int range;
        // Not rounded, so the curve is smooth
        private double[] costs = new double[0];
        private int dimensionTeleportCost;

        public void update(int travelCost, DistanceCostType type, double distanceCost, int dimensionCost, int range, int width){
            if(travelCost == this.travelCost && type == this.type && distanceCost == this.distanceCost && dimensionCost == this.dimensionCost && range == this.range && width == this.costs.length)
                return;
            this.travelCost = travelCost;
            this.type = type;
            this.distanceCost = distanceCost;
            this.dimensionCost = dimensionCost;
            this.range = range;
            if(width != this.costs.length)
                this.costs = new double[width];
            for(int i = 0; i < width; i++)
                this.costs[i] = Math.min(Integer.MAX_VALUE, travelCost + PortalGroup.getDistanceCost((double)range * i / (width - 1), type, distanceCost));
            this.dimensionTeleportCost = PortalGroup.getDimensionTeleportCost(travelCost, dimensionCost);
        }

        public int getCost(double distance){
            return PortalGroup.getTeleportCost(distance, this.travelCost, this.type, this.distanceCost);
        }

        public double getHighestCost(boolean includeOtherDimensions){
            double highest = this.costs[this.costs.length - 1];
            return includeOtherDimensions ? Math.max(highest, this.dimensionTeleportCost) : highest;
        }

        public boolean hasSameCurve(Curve other){
            return this.travelCost == other.travelCost && this.distanceCost == other.distanceCost && (this.type == other.type || this.distanceCost == 0);
        }
    }
}
