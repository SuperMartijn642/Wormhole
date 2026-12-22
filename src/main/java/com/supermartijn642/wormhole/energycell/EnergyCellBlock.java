package com.supermartijn642.wormhole.energycell;

import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.portal.IEnergyCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 11/16/2020 by SuperMartijn642
 */
public class EnergyCellBlock extends PortalGroupBlock {

    public static final PropertyInteger ENERGY_LEVEL = PropertyInteger.create("energy_level", 0, 15);

    private final EnergyCellType type;

    public EnergyCellBlock(EnergyCellType type){
        super(type::getBlockEntityType);
        this.type = type;
        this.setDefaultState(this.getDefaultState().withProperty(ENERGY_LEVEL, 0));
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
        if(this.type == EnergyCellType.CREATIVE)
            ItemTooltips.description(info, "wormhole.creative_energy_cell.info");
        else{
            ItemTooltips.description(info, "wormhole.energy_cell.info");
            NBTTagCompound tag = stack.hasTagCompound() && stack.getTagCompound().hasKey("tileData", Constants.NBT.TAG_COMPOUND) ? stack.getTagCompound().getCompoundTag("tileData") : null;
            int energy = tag == null || tag.hasNoTags() ? 0 : tag.getInteger("energy");
            ItemTooltips.energy(info, energy, this.type.getCapacity());
        }
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"));
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state){
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World level, BlockPos pos){
        TileEntity entity = level.getTileEntity(pos);
        return entity instanceof IEnergyCellEntity ? PortalGroup.getSignalStrength(((IEnergyCellEntity)entity).getEnergyStored(false), ((IEnergyCellEntity)entity).getMaxEnergyStored(false)) : 0;
    }

    @Override
    protected BlockStateContainer createBlockState(){
        return new BlockStateContainer(this, ENERGY_LEVEL);
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(ENERGY_LEVEL);
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        return this.getDefaultState().withProperty(ENERGY_LEVEL, meta);
    }
}
