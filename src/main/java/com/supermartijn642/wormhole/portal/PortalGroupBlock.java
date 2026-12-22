package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.wormhole.WormholeClient;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
public class PortalGroupBlock extends BaseBlock implements EntityHoldingBlock {

    private final Supplier<BaseBlockEntityType<?>> blockEntityType;

    public PortalGroupBlock(BlockProperties properties, Supplier<BaseBlockEntityType<?>> blockEntityType){
        super(true, properties);
        this.blockEntityType = blockEntityType;
    }

    public PortalGroupBlock(Supplier<BaseBlockEntityType<?>> blockEntityType){
        this(BlockProperties.create(Material.IRON, MapColor.GRAY).sound(SoundType.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6).noOcclusion(), blockEntityType);
    }

    @Override
    protected InteractionFeedback interact(IBlockState state, World level, BlockPos pos, EntityPlayer player, EnumHand hand, EnumFacing hitSide, Vec3d hitLocation){
        // Any block of a finished portal opens the portal's screen
        TileEntity entity = level.getTileEntity(pos);
        if(!(entity instanceof PortalGroupBlockEntity) || !((PortalGroupBlockEntity)entity).hasGroup()){
            // A finished frame may only be missing its stabilizer
            if(!level.isRemote && hand == EnumHand.MAIN_HAND && player.getHeldItem(hand).isEmpty()){
                FrameProblem problem = FrameProblem.findMissingStabilizer(level, pos);
                if(problem != null)
                    problem.show((EntityPlayerMP)player);
            }
            return InteractionFeedback.PASS;
        }
        if(level.isRemote)
            WormholeClient.openPortalScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public TileEntity createNewBlockEntity(){
        return this.blockEntityType.get().createBlockEntity();
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World level, BlockPos pos, EntityPlayer player, boolean willHarvest){
        // The block stays until its drops have been collected, they take the data from the block entity
        return willHarvest || super.removedByPlayer(state, level, pos, player, willHarvest);
    }

    @Override
    public void harvestBlock(World level, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity entity, ItemStack tool){
        super.harvestBlock(level, player, pos, state, entity, tool);
        level.setBlockToAir(pos);
    }

    @Override
    public void breakBlock(World level, BlockPos pos, IBlockState state){
        TileEntity entity = level.getTileEntity(pos);
        if(entity instanceof IPortalGroupEntity)
            ((IPortalGroupEntity)entity).onBreak();
        level.removeTileEntity(pos);
    }
}
