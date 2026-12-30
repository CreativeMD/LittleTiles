package team.creative.littletiles.client.tool;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.spongepowered.include.com.google.common.base.Objects;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import team.creative.creativecore.common.gui.integration.ScreenEventListener;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.api.common.tool.ILittlePlacerShape;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.client.action.LittleActionHandlerClient;
import team.creative.littletiles.client.render.mc.MeshDataExtender;
import team.creative.littletiles.client.render.overlay.PreviewRenderer;
import team.creative.littletiles.client.tool.mode.BuildingModeFeature;
import team.creative.littletiles.client.tool.mode.BuildingModeFeatures;
import team.creative.littletiles.client.tool.shaper.ShapePosition;
import team.creative.littletiles.client.tool.shaper.ShapeSelection;
import team.creative.littletiles.common.block.little.tile.group.LittleGroupAbsolute;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.level.context.ILittleLevelContext;
import team.creative.littletiles.common.math.box.LittleBoxLevel;
import team.creative.littletiles.common.math.box.collection.LittleBoxes;
import team.creative.littletiles.common.math.measure.LittleMeasurement;
import team.creative.littletiles.common.math.measure.LittleMeasurementSimpleBox;
import team.creative.littletiles.common.packet.item.PlacerMatrixPacket;
import team.creative.littletiles.common.placement.PlacementHelper;

public class LittleToolPlacerShape extends LittleTool {
    
    public final ILittlePlacerShape shaper;
    private ILittleLevelContext context;
    private Level placeLevel;
    private ShapePosition first;
    private ShapePosition last;
    private LittleGrid lastGrid;
    
    private boolean marked;
    private int markedPosition;
    
    private boolean built = false;
    private ShapeSelection builtSelection;
    private CompletableFuture<PlacerShapeResult> worker;
    private PlacerShapeResult builtResult;
    
    private double lastMouseClicked;
    
    public LittleToolPlacerShape(ItemStack stack) {
        super(stack);
        this.shaper = (ILittlePlacerShape) stack.getItem();
    }
    
    @Override
    public List<BuildingModeFeature> buildingFeatures() {
        var list = super.buildingFeatures();
        list.add(BuildingModeFeatures.TOGGLE_PROPORTIONAL_SCALING);
        return list;
    }
    
    protected void removeCache() {
        built = false;
        if (worker != null)
            worker.whenComplete((x, y) -> {
                if (x != null)
                    x.close();
            }); // Make sure the buffers are closed either way
        worker = null;
        if (builtResult != null)
            builtResult.close();
        builtResult = null;
    }
    
    public void clearPositions() {
        marked = false;
        first = null;
        context = null;
        placeLevel = null;
        removeCache();
    }
    
    protected boolean hasPositionChanged() {
        if ((first != null ? 2 : 1) != builtSelection.size())
            return true;
        for (int i = 0; i < builtSelection.size(); i++)
            if (!((i == 0 && first != null) ? first : last).equals(builtSelection.get(i)))
                return true;
        return false;
    }
    
    protected List<ShapePosition> buildPositions() {
        List<ShapePosition> list = new ArrayList<>(2);
        if (first != null)
            list.add(first.copy());
        list.add(last.copy());
        return list;
    }
    
    public void buildCache(PreviewRenderer renderer, Level level, LittleGrid grid) {
        ShapeSelection sel = ShapeSelection.of(level, grid, buildPositions(), false);
        this.builtSelection = sel;
        worker = CompletableFuture.supplyAsync(() -> {
            var result = shaper.build(renderer.player(), level, context, sel, stack);
            var boxes = LittleBoxes.of(result);
            if (!boxes.isEmpty()) {
                var boxResult = renderer.buildBoxes(PreviewRenderer.EMPTY, boxes, false);
                return new PlacerShapeResult(result, result.pos, boxResult.buffer(), boxResult.data());
            }
            return new PlacerShapeResult(result, result.pos, null, null);
        }, Util.backgroundExecutor());
    }
    
    @Override
    protected void tickInternal(PreviewRenderer renderer) {
        var blockHit = renderer.blockHit();
        if (blockHit == null)
            return;
        var player = renderer.player();
        var grid = shaper.getPositionGrid(player, stack);
        boolean selecting = !shaper.hasTiles(stack);
        
        if (first == null || placeLevel == null) {
            context = renderer.blockHitContext();
            placeLevel = renderer.blockHitLevel();
        } else {
            var newContext = renderer.blockHitContext();
            if (!Objects.equal(context, newContext)) {
                // Transform block position to existing context
                Vec3 newLocation = context.toFakeWorld(newContext.toRealWorld(blockHit.getLocation()));
                BlockPos blockPos = BlockPos.containing(newLocation);
                if (blockHit.getType() == Type.MISS)
                    blockHit = BlockHitResult.miss(newLocation, blockHit.getDirection(), blockPos);
                else
                    blockHit = new BlockHitResult(newLocation, blockHit.getDirection(), blockPos, blockHit.isInside());
            }
        }
        
        if (blockHit != null && !marked)
            last = new ShapePosition(player, placeLevel, PlacementHelper.getPosition(placeLevel, blockHit, grid), blockHit, false, selecting);
        
        if (built && (selecting || lastGrid != grid || hasPositionChanged()))
            removeCache();
        
        if (!built) {
            if (!selecting && (last != null || marked))
                buildCache(renderer, placeLevel, grid);
            else {
                if (builtResult != null)
                    builtResult.close();
                builtResult = null;
            }
            built = true;
        }
        
        lastGrid = grid;
    }
    
    public void toggleMark() {
        if (marked) {
            markedPosition = -1;
            marked = false;
        } else {
            markedPosition = 1;
            marked = true;
        }
    }
    
    @Override
    public boolean onLeftClick(PreviewRenderer renderer, Level level, BlockHitResult result) {
        boolean doubleClick = Blaze3D.getTime() - lastMouseClicked < ScreenEventListener.DOUBLE_CLICK_TIME;
        lastMouseClicked = Blaze3D.getTime();
        
        if (doubleClick) {
            shaper.clear(renderer.player(), stack);
            removeCache();
        }
        
        if (marked) {
            int index = renderer.select(context, buildPositions());
            if (index != -1)
                markedPosition = index;
            return true;
        }
        
        return true;
    }
    
    @Override
    public boolean onRightClick(PreviewRenderer renderer, Level level, BlockHitResult hit) {
        var player = renderer.player();
        
        if (LittleActionHandlerClient.isUsingSecondMode()) {
            clearPositions();
            return true;
        }
        
        if (first != null) {
            if (shaper.hasTiles(stack)) {
                LittleGroupAbsolute group;
                var result = getPlaceResult();
                if (result != null) // If result is already available take it otherwise built it once more
                    group = result.group();
                else
                    group = shaper.build(player, placeLevel, context, ShapeSelection.of(placeLevel, shaper.getPositionGrid(player, stack), buildPositions(), false), stack);
                shaper.place(player, placeLevel, context, group, stack);
                
            } else
                shaper.select(player, placeLevel, context, getSelection(renderer), stack);
            
            clearPositions();
            
            return true;
        } else if (hit != null) {
            first = last.copy();
            return true;
        }
        return false;
    }
    
    public PlacerShapeResult getPlaceResult() {
        if (worker != null) {
            try {
                var temp = worker.get(10, TimeUnit.MILLISECONDS);
                if (builtResult != null)
                    builtResult.close();
                builtResult = temp;
                worker = null;
            } catch (InterruptedException | ExecutionException e) {
                worker = null;
            } catch (TimeoutException e) {}
        }
        return builtResult;
    }
    
    public ShapeSelection getSelection(PreviewRenderer renderer) {
        return ShapeSelection.of(placeLevel, shaper.getPositionGrid(renderer.player(), stack), buildPositions(), false);
    }
    
    @Override
    protected void renderInternal(PreviewRenderer renderer, PoseStack pose, Vec3 cam, boolean lines) {
        if (context == null)
            return;
        
        if (marked && lines && first != null)
            renderer.renderPositions(pose, context, first.getPos(), cam, buildPositions(), x -> markedPosition == x);
        
        boolean selecting = !shaper.hasTiles(stack);
        if (selecting != lines || (!selecting && !built))
            return;
        
        MeshData mesh;
        BlockPos pos;
        
        var result = selecting ? null : getPlaceResult();
        
        if (result != null && result.data() != null) {
            mesh = result.data();
            pos = result.pos();
        } else {
            var selection = selecting ? getSelection(renderer) : builtSelection;
            var builder = renderer.createTesselatorBuilder(lines);
            renderer.buildBox(pose, selection.getOverallBox().getRenderingBox(selection.grid), builder, 255, lines);
            mesh = builder.build();
            pos = selection.pos;
        }
        
        if (mesh != null)
            renderer.wrapPreviewRender(context, pos, cam, lines, () -> BufferUploader.drawWithShader(mesh));
        
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.applyModelViewMatrix();
    }
    
    @Override
    public boolean onMouseWheelClickBlock(PreviewRenderer renderer, Level level, BlockHitResult result) {
        shaper.selectBlock(renderer.player(), level, renderer.blockHitContext(), result.getBlockPos(), stack);
        return true;
    }
    
    @Override
    public boolean toolKeyPressed(PreviewRenderer renderer, KeyMapping key) {
        if (super.toolKeyPressed(renderer, key))
            return true;
        
        if (key == LittleTilesClient.KEY_MARK) {
            toggleMark();
            return true;
        }
        
        if (marked) {
            if (first != null && marked) {
                var facing = LittleTilesClient.facingFromKeybind(renderer.player(), key);
                if (facing != null) {
                    (markedPosition == 0 ? first : last).move(lastGrid, facing);
                    return true;
                }
            }
        } else if (shaper.hasTiles(stack)) {
            var matrix = LittleTilesClient.fromKeybind(renderer.player(), key);
            if (matrix != null) {
                PlacerMatrixPacket packet = new PlacerMatrixPacket(matrix);
                packet.execute(renderer.player());
                LittleTiles.NETWORK.sendToServer(packet);
                removeCache();
                return true;
            }
        }
        return false;
    }
    
    @Override
    public List<LittleMeasurement> measurements(PreviewRenderer renderer) {
        if (shaper.hasTiles(stack)) {
            if (!built)
                return Collections.EMPTY_LIST;
            var selection = builtSelection;
            return Arrays.asList(new LittleMeasurementSimpleBox(new LittleBoxLevel(context, selection.pos, selection.getOverallBox(), selection.grid)));
        }
        var selection = getSelection(renderer);
        return Arrays.asList(new LittleMeasurementSimpleBox(new LittleBoxLevel(context, selection.pos, selection.getOverallBox(), selection.grid)));
    }
    
    @Override
    public void remove() {
        super.remove();
        clearPositions();
    }
    
    public static record PlacerShapeResult(LittleGroupAbsolute group, BlockPos pos, ByteBufferBuilder buffer, MeshData data) {
        
        public void close() {
            if (data instanceof MeshDataExtender m) {
                m.keepAlive(false);
                data.close();
            }
            if (buffer != null)
                buffer.close();
        }
        
    }
    
}
