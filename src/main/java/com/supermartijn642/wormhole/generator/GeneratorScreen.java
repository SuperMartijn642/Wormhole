package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.widget.BlockEntityBaseContainerWidget;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.portal.IPortalGroupEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.screen.EnergyBarWidget;
import com.supermartijn642.wormhole.screen.ScreenParts;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Created 12/21/2020 by SuperMartijn642
 */
public class GeneratorScreen extends BlockEntityBaseContainerWidget<GeneratorBlockEntity,GeneratorContainer> {

    private static final int WIDTH = 184, HEIGHT = 196;
    private static final int LEFT = 11, TEXT_LEFT = LEFT + 52, TEXT_WIDTH = 110;

    private int mouseX, mouseY;

    public GeneratorScreen(){
        super(0, 0, WIDTH, HEIGHT, null, null);
    }

    @Override
    protected GeneratorBlockEntity getObject(GeneratorBlockEntity oldObject){
        return this.container.getBlockEntity();
    }

    @Override
    protected ITextComponent getNarrationMessage(GeneratorBlockEntity generator){
        return TextComponents.blockState(generator.getBlockState()).get();
    }

    @Override
    protected void addWidgets(GeneratorBlockEntity generator){
        this.addWidget(new EnergyBarWidget(TEXT_LEFT, 55, TEXT_WIDTH, 9, 21, () -> this.object.energy, () -> this.object.energyCapacity));
    }

    @Override
    protected void renderTooltips(int mouseX, int mouseY, GeneratorBlockEntity generator){
        ScreenParts.tooltips(mouseX, mouseY, (x, y) -> super.renderTooltips(x, y, generator));
    }

    @Override
    protected void renderBackground(int mouseX, int mouseY, GeneratorBlockEntity generator){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        // The generator stays lit when it is only briefly full, whilst its energy can arrive before its block state when it turns on
        boolean isBurning = generator.getBlockState().getValue(GeneratorBlock.LIT) || generator.getRemainingBurnTime() > 0 && !generator.isFull();
        ScreenParts.window(0, 0, WIDTH, HEIGHT, isBurning);
        ITextComponent power = TextComponents.string(EnergyFormat.formatEnergyPerTick(generator.getEnergyPerTick())).get();
        ScreenParts.title(0, 0, WIDTH, TextComponents.blockState(generator.getBlockState()).get(), WIDTH - 40 - ScreenParts.width(power));
        ScreenParts.textRight(power, WIDTH - 16, 13, ScreenParts.GOLD);

        // Fuel
        ScreenParts.sprite("inset", LEFT, 28, 46, 46);
        ScreenParts.sprite("slot", LEFT + 14, 33, 18, 18);
        ScreenParts.fuelBar(generator instanceof EnderGeneratorBlockEntity ? "ender" : "coal", LEFT + 4, 60, 38, generator.getProgress());
        ScreenParts.text(TextComponents.translation("wormhole.generator.screen.item_time", formatTime(generator.getRemainingBurnTime())).get(), TEXT_LEFT, 31, ScreenParts.TEXT, TEXT_WIDTH);
        if(!generator.getStack().isEmpty())
            ScreenParts.text(TextComponents.translation("wormhole.generator.screen.stack_time", formatTime(generator.getTotalRemainingBurnTime())).get(), TEXT_LEFT, 43, ScreenParts.DIM, TEXT_WIDTH);

        this.renderStatus(generator, isBurning);

        // Inventory
        for(int row = 0; row < 4; row++){
            for(int column = 0; column < 9; column++)
                ScreenParts.sprite("slot", LEFT + column * 18, 109 + row * 18 + (row == 3 ? 4 : 0), 18, 18);
        }

        super.renderBackground(mouseX, mouseY, generator);
    }

    private void renderStatus(GeneratorBlockEntity generator, boolean isBurning){
        Set<PortalGroup> portals = new LinkedHashSet<>();
        for(BlockPos pos : generator.getChargingPortalBlocks()){
            TileEntity entity = generator.getWorld().getTileEntity(pos);
            if(entity instanceof IPortalGroupEntity && ((IPortalGroupEntity)entity).hasGroup())
                portals.add(((IPortalGroupEntity)entity).getGroup());
        }
        Set<BlockPos> blocks = generator.getChargingEnergyBlocks();
        int targets = portals.size() + blocks.size();

        ITextComponent status, details = null;
        if(!isBurning && generator.isFull())
            status = TextComponents.translation(targets == 0 ? "wormhole.generator.screen.nothing_to_charge" : "wormhole.generator.screen.full").get();
        else if(!isBurning)
            status = TextComponents.translation("wormhole.generator.screen.no_fuel").get();
        else if(targets == 0)
            status = TextComponents.translation("wormhole.generator.screen.nothing_to_charge").get();
        else{
            ITextComponent target = portals.isEmpty() ?
                blockName(generator.getWorld().getBlockState(blocks.iterator().next())) :
                portals.iterator().next().getDisplayName();
            status = TextComponents.translation("wormhole.generator.screen.charging", target).get();
            if(targets == 2)
                details = TextComponents.translation("wormhole.generator.screen.charging.other").get();
            else if(targets > 2)
                details = TextComponents.translation("wormhole.generator.screen.charging.others", targets - 1).get();
        }

        ScreenParts.sprite("plate", LEFT, 79, WIDTH - 2 * LEFT, 26);
        ScreenParts.lamp(isBurning ? "green" : "off", LEFT + 4, 84);
        ScreenParts.text(status, LEFT + 13, 83, ScreenParts.TEXT, 145);
        if(details != null)
            ScreenParts.text(details, LEFT + 13, 94, ScreenParts.DIM, 145);
    }

    /**
     * The name of the item of the block, as blocks of other mods can have a different name for each of their states.
     */
    private static ITextComponent blockName(IBlockState state){
        Item item = Item.getItemFromBlock(state.getBlock());
        if(item == Items.AIR)
            return TextComponents.string(state.getBlock().getLocalizedName()).get();
        return TextComponents.itemStack(new ItemStack(item, 1, state.getBlock().damageDropped(state))).get();
    }

    @Override
    protected void getTooltips(Consumer<ITextComponent> tooltips, GeneratorBlockEntity generator){
        super.getTooltips(tooltips, generator);
        if(this.isMouseIn(LEFT + 4, 60, 38, 7)){
            tooltips.accept(fuelTooltip("wormhole.generator.screen.item_energy", generator, generator.getRemainingBurnTime()));
            if(!generator.getStack().isEmpty())
                tooltips.accept(fuelTooltip("wormhole.generator.screen.stack_energy", generator, generator.getTotalRemainingBurnTime()));
        }else if(this.isMouseIn(LEFT, 79, WIDTH - 2 * LEFT, 26))
            tooltips.accept(TextComponents.translation("wormhole.generator.info.range", ItemTooltips.gold(Integer.toString(generator.getEnergyRange()))).get());
    }

    private static ITextComponent fuelTooltip(String translationKey, GeneratorBlockEntity generator, int ticks){
        return TextComponents.translation(translationKey, ItemTooltips.gold(formatTime(ticks)), ItemTooltips.gold(formatEnergy(generator, ticks))).get();
    }

    private boolean isMouseIn(int x, int y, int width, int height){
        return this.mouseX >= x && this.mouseX < x + width && this.mouseY >= y && this.mouseY < y + height;
    }

    /**
     * Adds the energy which can be generated from an item when it is in the screen of a generator.
     */
    public static void addItemTooltip(ItemStack stack, Consumer<ITextComponent> tooltips){
        EntityPlayer player = ClientUtils.getPlayer();
        if(player == null || !(player.openContainer instanceof GeneratorContainer))
            return;
        GeneratorBlockEntity generator = ((GeneratorContainer)player.openContainer).getBlockEntity();
        int burnTime = ((GeneratorContainer)player.openContainer).getBurnTime(stack);
        if(generator == null || burnTime <= 0)
            return;
        ITextComponent energy = ItemTooltips.gold(formatEnergy(generator, burnTime));
        if(stack.getCount() == 1)
            tooltips.accept(TextComponents.translation("wormhole.generator.screen.fuel", energy).color(TextFormatting.GRAY).get());
        else
            tooltips.accept(TextComponents.translation("wormhole.generator.screen.fuel.stack", energy, ItemTooltips.gold(formatEnergy(generator, (long)burnTime * stack.getCount()))).color(TextFormatting.GRAY).get());
    }

    private static String formatEnergy(GeneratorBlockEntity generator, long ticks){
        return EnergyFormat.formatEnergyWithUnit((int)Math.min(Integer.MAX_VALUE, ticks * generator.getEnergyPerTick()));
    }

    private static String formatTime(int ticks){
        // Round up, so the time only reaches zero when the fuel is gone
        int seconds = (ticks + 19) / 20;
        if(seconds >= 3600)
            return String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
