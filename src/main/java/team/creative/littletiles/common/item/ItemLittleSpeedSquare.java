package team.creative.littletiles.common.item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import team.creative.creativecore.common.util.inventory.ContainerSlotView;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.creativecore.common.util.type.itr.FunctionIterator;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.tool.ILittlePlacerShape;
import team.creative.littletiles.api.common.tool.ILittleTool;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.client.action.LittleActionHandlerClient;
import team.creative.littletiles.client.tool.LittleTool;
import team.creative.littletiles.client.tool.LittleToolPlacerShape;
import team.creative.littletiles.client.tool.shaper.ShapeSelection;
import team.creative.littletiles.common.action.LittleAction;
import team.creative.littletiles.common.action.LittleActionPlace;
import team.creative.littletiles.common.action.LittleActionPlace.PlaceAction;
import team.creative.littletiles.common.block.little.tile.LittleTile;
import team.creative.littletiles.common.block.little.tile.LittleTileContext;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupAbsolute;
import team.creative.littletiles.common.block.little.tile.parent.IParentCollection;
import team.creative.littletiles.common.block.mc.BlockTile;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.gui.tool.GuiConfigure;
import team.creative.littletiles.common.gui.tool.GuiSpeedSquare;
import team.creative.littletiles.common.item.component.SpeedSquareComponent;
import team.creative.littletiles.common.item.component.SpeedSquareComponent.SpeedSquareStructureMode;
import team.creative.littletiles.common.item.tooltip.IItemTooltip;
import team.creative.littletiles.common.level.context.ILittleLevelContext;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.vec.LittleVec;
import team.creative.littletiles.common.math.vec.LittleVecGrid;
import team.creative.littletiles.common.packet.item.ContentShapePlacerPacket;
import team.creative.littletiles.common.placement.PlacementPreview;
import team.creative.littletiles.common.placement.selection.SelectionBuilder;
import team.creative.littletiles.common.placement.selection.SelectionParameters;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;
import team.creative.littletiles.common.structure.type.LittleFixedStructure;

public class ItemLittleSpeedSquare extends Item implements ILittlePlacerShape, IItemTooltip {
    
    public ItemLittleSpeedSquare() {
        super(new Item.Properties().stacksTo(1));
    }
    
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }
    
    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return 0F;
    }
    
    @Override
    public GuiConfigure getConfigure(Player player, ContainerSlotView view, boolean secondary) {
        return new GuiSpeedSquare(view);
    }
    
    @Override
    @OnlyIn(Dist.CLIENT)
    public Object[] tooltipData(ItemStack stack) {
        var MC = Minecraft.getInstance();
        return new Object[] { MC.options.keyUse.getTranslatedKeyMessage(), MC.options.keyPickItem.getTranslatedKeyMessage(), MC.options.keyAttack
                .getTranslatedKeyMessage(), LittleTilesClient.KEY_MARK.getTranslatedKeyMessage(), LittleTilesClient.arrowKeysTooltip(), LittleTilesClient.KEY_MIRROR
                        .getTranslatedKeyMessage(), LittleTilesClient.KEY_CONFIGURE.getTranslatedKeyMessage(), LittleTilesClient.KEY_BUILDING_MODE.getTranslatedKeyMessage() };
    }
    
    @Override
    @OnlyIn(Dist.CLIENT)
    public LittleTool tool(ItemStack stack) {
        return new LittleToolPlacerShape(stack);
    }
    
    @Override
    public boolean hasTiles(ItemStack stack) {
        return ILittleTool.hasData(stack);
    }
    
    @Override
    public LittleGroup getTiles(ItemStack stack) {
        return LittleGroup.load(ILittleTool.getData(stack));
    }
    
    @Override
    public LittleGroup getLow(ItemStack stack) {
        return LittleGroup.loadLow(ILittleTool.getData(stack));
    }
    
    @Override
    public void set(ItemStack stack, LittleGroup group) {
        if (group.isEmpty())
            stack.remove(LittleTilesRegistry.DATA.value());
        else
            ILittleTool.setData(stack, LittleGroup.save(group));
    }
    
    @Override
    public boolean containsIngredients(ItemStack stack) {
        return false;
    }
    
    @Override
    public LittleGroupAbsolute build(Player player, Level level, ILittleLevelContext context, ShapeSelection selection, ItemStack stack) {
        var config = stack.getOrDefault(LittleTilesRegistry.SPEED_SQUARE_CONFIG, SpeedSquareComponent.DEFAULT);
        LittleGroup group = getTiles(stack);
        if (group.isEmpty())
            return new LittleGroupAbsolute(selection.pos);
        List<LittleGroup> children = new ArrayList<>();
        
        int gap = config.gap;
        if (gap > 0) {
            if (group.getGrid().count < config.grid.count)
                group.convertTo(config.grid);
            else
                gap = LittleGrid.convert(gap, config.grid, group.getGrid());
        }
        
        var box = selection.getOverallBox();
        var grid = selection.grid;
        var first = selection.getFirst();
        
        if (grid.count < group.getGrid().count) {
            box.convertTo(grid, group.getGrid());
            grid = group.getGrid();
        } else if (grid.count < group.getGrid().count) {
            gap = LittleGrid.convert(gap, group.getGrid(), grid);
            group.convertTo(grid);
        }
        
        first.minGrid(grid);
        
        LittleVec size = group.getSize();
        LittleVec min = group.getMinVec();
        
        boolean dX = first.box().box.minX == box.minX;
        boolean dY = first.box().box.minY == box.minY;
        boolean dZ = first.box().box.minZ == box.minZ;
        
        LittleVec offset = new LittleVec(0, 0, 0);
        
        int x = dX ? box.minX : box.maxX;
        while (dX ? x < box.maxX : x > box.minX) {
            int rX = dX ? box.maxX - x : x - box.minX;
            boolean sX = size.x <= rX;
            if (!config.cut && !sX)
                break;
            
            offset.x = (dX ? x : x - size.x) - min.x;
            
            int y = dY ? box.minY : box.maxY;
            while (dY ? y < box.maxY : y > box.minY) {
                int rY = dY ? box.maxY - y : y - box.minY;
                boolean sY = size.y <= rY;
                if (!config.cut && !sY)
                    break;
                
                offset.y = (dY ? y : y - size.y) - min.y;
                
                int z = dZ ? box.minZ : box.maxZ;
                while (dZ ? z < box.maxZ : z > box.minZ) {
                    int rZ = dZ ? box.maxZ - z : z - box.minZ;
                    boolean sZ = size.z <= rZ;
                    if (!config.cut && !sZ)
                        break;
                    
                    offset.z = (dZ ? z : z - size.z) - min.z;
                    
                    List<LittleBox> cutting;
                    if (sX && sY && sZ)
                        cutting = null;
                    else {
                        LittleBox cutter = new LittleBox(0, 0, 0, size.x, size.y, size.z);
                        if (dX)
                            cutter.maxX = rX;
                        else
                            cutter.minX = size.x - rX;
                        if (dY)
                            cutter.maxY = rY;
                        else
                            cutter.minY = size.y - rY;
                        if (dZ)
                            cutter.maxZ = rZ;
                        else
                            cutter.minZ = size.z - rZ;
                        cutter.add(min);
                        cutting = Arrays.asList(cutter);
                    }
                    
                    LittleGroup toAdd;
                    if (config.mode != SpeedSquareStructureMode.NONE && !group.hasStructure())
                        toAdd = group.copy();
                    else if (!config.rememberStructures && group.hasStructure()) {
                        toAdd = new LittleGroup((CompoundTag) null, Collections.EMPTY_LIST);
                        for (LittleTile tile : group.allTiles())
                            toAdd.addTileFast(group.getGrid(), tile.copy());
                    } else
                        toAdd = group.copy();
                    
                    if (cutting != null)
                        toAdd = toAdd.copyInclude(cutting);
                    
                    if (toAdd != null && !group.hasStructure()) {
                        if (config.mode == SpeedSquareStructureMode.EACH)
                            LittleGroup.overwriteStructure(LittleFixedStructure.createStructureData(), toAdd);
                        else if (config.mode == SpeedSquareStructureMode.ALL) {
                            if (children.isEmpty())
                                LittleGroup.overwriteStructure(LittleFixedStructure.createStructureData(), toAdd);
                            else {
                                toAdd.move(new LittleVecGrid(offset.copy(), grid));
                                var all = children.getFirst();
                                all.addAll(grid, toAdd);
                                for (LittleGroup c : toAdd.children.all())
                                    children.add(c);
                                toAdd = null;
                            }
                        }
                    }
                    
                    if (toAdd != null) {
                        toAdd.move(new LittleVecGrid(offset.copy(), grid));
                        children.add(toAdd);
                    }
                    
                    if (dZ)
                        z += Math.min(rZ, size.z) + gap;
                    else
                        z -= Math.min(rZ, size.z) + gap;
                }
                
                if (dY)
                    y += Math.min(rY, size.y) + gap;
                else
                    y -= Math.min(rY, size.y) + gap;
            }
            
            if (dX)
                x += Math.min(rX, size.x) + gap;
            else
                x -= Math.min(rX, size.x) + gap;
        }
        return new LittleGroupAbsolute(selection.pos, new LittleGroup((CompoundTag) null, children));
    }
    
    @Override
    public void select(Player player, Level level, ILittleLevelContext context, ShapeSelection selection, ItemStack stack) {
        var config = stack.getOrDefault(LittleTilesRegistry.SPEED_SQUARE_CONFIG, SpeedSquareComponent.DEFAULT);
        SelectionBuilder builder = new SelectionBuilder();
        builder.addBoxes(level, selection.buildBoxes());
        var packet = new ContentShapePlacerPacket(builder.build(new SelectionParameters(config.includeVanilla, config.includeCB, true, false)));
        packet.execute(player);
        LittleTiles.NETWORK.sendToServer(packet);
    }
    
    @Override
    public void place(Player player, Level level, ILittleLevelContext context, LittleGroupAbsolute group, ItemStack stack) {
        if (LittleTilesClient.INTERACTION.start(true)) {
            LittleTilesClient.ACTION_HANDLER.execute(new LittleActionPlace(PlaceAction.ABSOLUTE, PlacementPreview.absolute(level, LittleTilesClient.ACTION_HANDLER.setting
                    .placementMode(), group)));
        }
    }
    
    @Override
    public void clear(Player player, ItemStack stack) {
        var packet = new ContentShapePlacerPacket(new LittleGroup());
        packet.execute(player);
        LittleTiles.NETWORK.sendToServer(packet);
    }
    
    @Override
    @OnlyIn(Dist.CLIENT)
    public void selectBlock(Player player, Level level, ILittleLevelContext context, BlockPos pos, ItemStack stack) {
        BlockState state = level.getBlockState(pos);
        LittleGroup group = null;
        if (state.getBlock() instanceof BlockTile) {
            var focused = LittleTileContext.selectFocused(level, pos, player);
            
            if (!focused.isComplete())
                return;
            
            if (focused.parent.isStructure()) {
                if (LittleActionHandlerClient.isUsingSecondMode())
                    try {
                        group = focused.parent.getStructure().getPreviews(pos);
                    } catch (CorruptedConnectionException | NotYetConnectedException e) {
                        return;
                    }
                else
                    try {
                        group = focused.parent.getStructure().findTopStructure().getPreviews(pos);
                    } catch (CorruptedConnectionException | NotYetConnectedException e) {
                        return;
                    }
            } else {
                var be = BlockTile.loadBE(level, pos);
                group = new LittleGroup();
                if (LittleActionHandlerClient.isUsingSecondMode())
                    for (IParentCollection collection : be.groups())
                        group.addAll(be.getGrid(), new FunctionIterator<>(collection, x -> x.copy()));
                else
                    group.addTile(be.getGrid(), focused.tile.copy());
            }
        } else if (LittleAction.isBlockValid(state)) {
            group = new LittleGroup();
            group.addTile(LittleGrid.MIN, new LittleTile(state, ColorUtils.WHITE, LittleGrid.MIN.box()));
        }
        
        if (group != null) {
            var packet = new ContentShapePlacerPacket(group);
            packet.execute(player);
            LittleTiles.NETWORK.sendToServer(packet);
        }
    }
    
}
