package com.supermartijn642.wormhole.energycell;

import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.portal.IEnergyCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 11/16/2020 by SuperMartijn642
 */
public class EnergyCellBlock extends PortalGroupBlock {

    public static final IntegerProperty ENERGY_LEVEL = IntegerProperty.create("energy_level", 0, 15);

    private final EnergyCellType type;

    public EnergyCellBlock(EnergyCellType type){
        super(type::getBlockEntityType);
        this.type = type;
        this.registerDefaultState(this.defaultBlockState().setValue(ENERGY_LEVEL, 0));
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockReader level, Consumer<ITextComponent> info, boolean advanced){
        if(this.type == EnergyCellType.CREATIVE)
            ItemTooltips.description(info, "wormhole.creative_energy_cell.info");
        else{
            ItemTooltips.description(info, "wormhole.energy_cell.info");
            CompoundNBT tag = stack.hasTag() && stack.getTag().contains("tileData", Constants.NBT.TAG_COMPOUND) ? stack.getTag().getCompound("tileData") : null;
            int energy = tag == null || tag.isEmpty() ? 0 : tag.getInt("energy");
            ItemTooltips.energy(info, energy, this.type.getCapacity());
        }
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"));
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state){
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, World level, BlockPos pos){
        TileEntity entity = level.getBlockEntity(pos);
        return entity instanceof IEnergyCellEntity ? PortalGroup.getSignalStrength(((IEnergyCellEntity)entity).getEnergyStored(false), ((IEnergyCellEntity)entity).getMaxEnergyStored(false)) : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block,BlockState> builder){
        builder.add(ENERGY_LEVEL);
    }
}
