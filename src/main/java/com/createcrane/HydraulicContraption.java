package com.createcrane;

import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.TranslatingContraption;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import org.apache.commons.lang3.tuple.Pair;

import java.util.Queue;

/**
 * Everything attached to a Hydraulic Anchor (with Super Glue or chassis, like any Create contraption).
 * The structure is measured from the anchor's fully retracted spot, so it can be picked up halfway out.
 */
public class HydraulicContraption extends TranslatingContraption {
    private Direction orientation = Direction.UP;
    private int initialExtension;
    private BlockPos cylinder = BlockPos.ZERO;

    public HydraulicContraption() {
    }

    public HydraulicContraption(Direction orientation, BlockPos cylinder, int initialExtension) {
        this.orientation = orientation;
        this.cylinder = cylinder;
        this.initialExtension = initialExtension;
    }

    @Override
    public ContraptionType getType() {
        return CraneContraptions.HYDRAULIC.value();
    }

    /** {@code pos} is the anchor block's fully retracted position. */
    @Override
    public boolean assemble(Level world, BlockPos pos) throws AssemblyException {
        bounds = new AABB(0, 0, 0, 0, 0, 0);
        if (!searchMovedStructure(world, pos, null))
            return false;
        startMoving(world);
        return true;
    }

    @Override
    protected boolean addToInitialFrontier(Level world, BlockPos pos, Direction direction, Queue<BlockPos> frontier)
            throws AssemblyException {
        frontier.clear();
        BlockPos start = pos.relative(orientation, initialExtension);
        if (!world.isLoaded(start))
            throw AssemblyException.unloadedChunk(start);
        frontier.add(start);
        return true;
    }

    @Override
    protected boolean isAnchoringBlockAt(BlockPos pos) {
        return pos.equals(cylinder);
    }

    @Override
    public void addBlock(Level level, BlockPos pos, Pair<StructureBlockInfo, BlockEntity> capture) {
        super.addBlock(level, pos.relative(orientation, -initialExtension), capture);
    }

    @Override
    public BlockPos toLocalPos(BlockPos globalPos) {
        return globalPos.subtract(anchor).relative(orientation, -initialExtension);
    }

    @Override
    public void readNBT(Level world, CompoundTag nbt, boolean spawnData) {
        super.readNBT(world, nbt, spawnData);
        initialExtension = nbt.getInt("InitialExtension");
        orientation = Direction.from3DDataValue(nbt.getInt("Orientation"));
    }

    @Override
    public CompoundTag writeNBT(HolderLookup.Provider registries, boolean spawnPacket) {
        CompoundTag tag = super.writeNBT(registries, spawnPacket);
        tag.putInt("InitialExtension", initialExtension);
        tag.putInt("Orientation", orientation.get3DDataValue());
        return tag;
    }
}
