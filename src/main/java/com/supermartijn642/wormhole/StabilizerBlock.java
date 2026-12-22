package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.IEnergyCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import com.supermartijn642.wormhole.portal.TargetList;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class StabilizerBlock extends PortalGroupBlock {

    public static final PropertyBool ON_PROPERTY = PropertyBool.create("on");

    public StabilizerBlock(){
        super(() -> Wormhole.stabilizer_tile);
        this.setDefaultState(this.getDefaultState().withProperty(ON_PROPERTY, false));
    }

    @Override
    protected InteractionFeedback interact(IBlockState state, World level, BlockPos pos, EntityPlayer player, EnumHand hand, EnumFacing hitSide, Vec3d hitLocation){
        TileEntity entity = level.getTileEntity(pos);
        if(entity instanceof StabilizerBlockEntity && !((StabilizerBlockEntity)entity).hasGroup()){
            if(!level.isRemote)
                ((StabilizerBlockEntity)entity).formPortal(player);
            return InteractionFeedback.SUCCESS;
        }
        return super.interact(state, level, pos, player, hand, hitSide, hitLocation);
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
        return new BlockStateContainer(this, ON_PROPERTY);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.portal_stabilizer.info");

        NBTTagCompound tag = stack.hasTagCompound() && stack.getTagCompound().hasKey("tileData", Constants.NBT.TAG_COMPOUND) ? stack.getTagCompound().getCompoundTag("tileData") : null;
        int energy = tag == null || tag.hasNoTags() ? 0 : tag.getInteger("energy");
        ItemTooltips.energy(info, energy, WormholeConfig.stabilizerEnergyCapacity.get());
        int targetCapacity = WormholeConfig.stabilizerTargetCapacity.get();
        ItemTooltips.targets(info, TargetList.getTargetCount(tag, targetCapacity), targetCapacity);

        ItemTooltips.usage(info, ItemTooltips.line("wormhole.portal_stabilizer.usage.form"), ItemTooltips.line("wormhole.portal_stabilizer.usage.dye"));
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(ON_PROPERTY) ? 1 : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        return this.getDefaultState().withProperty(ON_PROPERTY, meta == 1);
    }
}
