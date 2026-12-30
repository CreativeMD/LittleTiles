package team.creative.littletiles.api.common.tool;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import team.creative.littletiles.client.tool.shaper.ShapeSelection;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupAbsolute;
import team.creative.littletiles.common.level.context.ILittleLevelContext;

public interface ILittlePlacerShape extends ILittlePlacer {
    
    public void set(ItemStack stack, LittleGroup group);
    
    public LittleGroupAbsolute build(Player player, Level level, ILittleLevelContext context, ShapeSelection selection, ItemStack stack);
    
    public void place(Player player, Level level, ILittleLevelContext context, LittleGroupAbsolute group, ItemStack stack);
    
    public void select(Player player, Level level, ILittleLevelContext context, ShapeSelection selection, ItemStack stack);
    
    public void clear(Player player, ItemStack stack);
    
    @OnlyIn(Dist.CLIENT)
    public void selectBlock(Player player, Level level, ILittleLevelContext context, BlockPos pos, ItemStack stack);
}
