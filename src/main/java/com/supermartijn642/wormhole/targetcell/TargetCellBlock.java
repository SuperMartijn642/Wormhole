package com.supermartijn642.wormhole.targetcell;

import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.portal.ITargetCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import com.supermartijn642.wormhole.portal.TargetList;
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
public class TargetCellBlock extends PortalGroupBlock {

    public static final PropertyInteger VISUAL_TARGETS;

    static{
        int maxCapacity = 0;
        for(TargetCellType type : TargetCellType.values()){
            if(type.getVisualCapacity() > maxCapacity)
                maxCapacity = type.getVisualCapacity();
        }
        VISUAL_TARGETS = PropertyInteger.create("targets", 0, maxCapacity);
    }

    private final TargetCellType type;

    public TargetCellBlock(TargetCellType type){
        super(type::getBlockEntityType);
        this.type = type;
        this.setDefaultState(this.getDefaultState().withProperty(VISUAL_TARGETS, 0));
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.target_cell.info");

        NBTTagCompound tag = stack.hasTagCompound() && stack.getTagCompound().hasKey("tileData", Constants.NBT.TAG_COMPOUND) ? stack.getTagCompound().getCompoundTag("tileData") : null;
        int targetCapacity = this.type.getCapacity();
        ItemTooltips.targets(info, TargetList.getTargetCount(tag, targetCapacity), targetCapacity);

        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"));
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state){
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World level, BlockPos pos){
        TileEntity entity = level.getTileEntity(pos);
        return entity instanceof ITargetCellEntity ? PortalGroup.getSignalStrength(((ITargetCellEntity)entity).getNonNullTargetCount(), ((ITargetCellEntity)entity).getTargetCapacity()) : 0;
    }

    @Override
    protected BlockStateContainer createBlockState(){
        return new BlockStateContainer(this, VISUAL_TARGETS);
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(VISUAL_TARGETS);
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        return this.getDefaultState().withProperty(VISUAL_TARGETS, meta);
    }
}
