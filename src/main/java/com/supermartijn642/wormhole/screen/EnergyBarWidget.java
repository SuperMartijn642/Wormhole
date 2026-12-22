package com.supermartijn642.wormhole.screen;

import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shows the stored energy as a bar with the amount below it. Clicking it switches between energy units.
 * <p>
 * Created 11/17/2020 by SuperMartijn642
 */
public class EnergyBarWidget extends AbstractButtonWidget {

    private final int barHeight;
    private final Supplier<Integer> energy, capacity;

    public EnergyBarWidget(int x, int y, int width, int barHeight, int height, Supplier<Integer> energy, Supplier<Integer> capacity){
        super(x, y, width, height, () -> EnergyFormat.cycleEnergyType(!Minecraft.getInstance().hasShiftDown()));
        this.barHeight = barHeight;
        this.energy = energy;
        this.capacity = capacity;
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        int energy = this.energy.get(), capacity = this.capacity.get();
        ScreenParts.bar(graphics, this.x, this.y, this.width, this.barHeight, capacity <= 0 ? 0 : (float)energy / capacity);
        ScreenParts.text(graphics, ScreenParts.storedEnergy(energy, capacity, this.width), this.x, this.y + this.height - 9, ScreenParts.DIM, this.width);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
        tooltips.accept(this.getNarrationMessage());
    }

    @Override
    public Component getNarrationMessage(){
        return TextComponents.string(EnergyFormat.formatCapacityWithUnit(this.energy.get(), this.capacity.get())).get();
    }
}
