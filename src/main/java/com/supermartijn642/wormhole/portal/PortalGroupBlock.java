package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.wormhole.WormholeClient;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.material.MaterialColor;
import net.minecraft.world.phys.Vec3;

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
        this(BlockProperties.create(Material.METAL, MaterialColor.COLOR_GRAY).sound(SoundType.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6).noOcclusion(), blockEntityType);
    }

    @Override
    protected InteractionFeedback interact(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, Direction hitSide, Vec3 hitLocation){
        // Any block of a finished portal opens the portal's screen
        BlockEntity entity = level.getBlockEntity(pos);
        if(!(entity instanceof PortalGroupBlockEntity) || !((PortalGroupBlockEntity)entity).hasGroup()){
            // A finished frame may only be missing its stabilizer
            if(!level.isClientSide() && hand == InteractionHand.MAIN_HAND && player.getItemInHand(hand).isEmpty()){
                FrameProblem problem = FrameProblem.findMissingStabilizer(level, pos);
                if(problem != null)
                    problem.show((ServerPlayer)player);
            }
            return InteractionFeedback.PASS;
        }
        if(level.isClientSide())
            WormholeClient.openPortalScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public BlockEntity createNewBlockEntity(BlockPos pos, BlockState state){
        return this.blockEntityType.get().create(pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving){
        if(state.getBlock() != newState.getBlock()){
            BlockEntity entity = level.getBlockEntity(pos);
            if(entity instanceof IPortalGroupEntity)
                ((IPortalGroupEntity)entity).onBreak();
            level.removeBlockEntity(pos);
        }
    }
}
