package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class RedstonePortBlock extends PortalGroupBlock {

    public static final PropertyBool ON_PROPERTY = PropertyBool.create("on");

    public RedstonePortBlock(){
        // Blocks which can provide power aren't conductors, else a signal into one side would come out of the other sides
        super(BlockProperties.create(Material.IRON, MapColor.GRAY).sound(SoundType.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6), () -> Wormhole.redstone_port_tile);
        this.setDefaultState(this.getDefaultState().withProperty(ON_PROPERTY, false));
    }

    @Override
    protected InteractionFeedback interact(IBlockState state, World level, BlockPos pos, EntityPlayer player, EnumHand hand, EnumFacing hitSide, Vec3d hitLocation){
        if(!(level.getTileEntity(pos) instanceof RedstonePortBlockEntity))
            return InteractionFeedback.PASS;
        if(level.isRemote)
            WormholeClient.openRedstonePortScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public void neighborChanged(IBlockState state, World level, BlockPos pos, Block block, BlockPos neighborPos){
        if(level.isRemote)
            return;
        TileEntity entity = level.getTileEntity(pos);
        if(entity instanceof RedstonePortBlockEntity)
            ((RedstonePortBlockEntity)entity).updateReceivedSignal();
    }

    @Override
    public boolean canProvidePower(IBlockState state){
        return true;
    }

    @Override
    public int getWeakPower(IBlockState state, IBlockAccess level, BlockPos pos, EnumFacing direction){
        TileEntity entity = level.getTileEntity(pos);
        return entity instanceof RedstonePortBlockEntity ? ((RedstonePortBlockEntity)entity).getEmittedSignal() : 0;
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state){
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World level, BlockPos pos){
        TileEntity entity = level.getTileEntity(pos);
        return entity instanceof RedstonePortBlockEntity ? ((RedstonePortBlockEntity)entity).getGivenSignal() : 0;
    }

    @Override
    protected BlockStateContainer createBlockState(){
        return new BlockStateContainer(this, ON_PROPERTY);
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(ON_PROPERTY) ? 1 : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        return this.getDefaultState().withProperty(ON_PROPERTY, (meta & 1) == 1);
    }

    @Override
    public void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.redstone_port.info");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"), ItemTooltips.line("wormhole.redstone_port.usage.configure"));
    }
}
