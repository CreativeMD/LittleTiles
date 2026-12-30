package team.creative.littletiles.common.structure.type;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.LittleStructureType;
import team.creative.littletiles.common.structure.registry.LittleStructureRegistry;

public class LittleFixedStructure extends LittleStructure {
    
    public static CompoundTag createStructureData() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString("id", LittleStructureRegistry.REGISTRY.getDefault().id);
        return nbt;
    }
    
    public LittleFixedStructure(LittleStructureType type, IStructureParentCollection mainBlock) {
        super(type, mainBlock);
    }
    
    @Override
    protected void loadExtra(CompoundTag nbt, HolderLookup.Provider provider) {}
    
    @Override
    protected void saveExtra(CompoundTag nbt, HolderLookup.Provider provider) {}
}
