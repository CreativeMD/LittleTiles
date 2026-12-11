package team.creative.littletiles.client.tool.mode;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.settings.KeyModifier;
import team.creative.creativecore.common.config.api.CreativeConfig;
import team.creative.creativecore.common.config.premade.KeyConfig;
import team.creative.creativecore.common.gui.GuiParent;
import team.creative.creativecore.common.gui.control.simple.GuiLabel;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.api.common.tool.ILittleShaper;
import team.creative.littletiles.client.render.overlay.OverlayRenderer.OverlayGuiLayer;
import team.creative.littletiles.client.render.overlay.PreviewRenderer;
import team.creative.littletiles.client.tool.LittleTool;
import team.creative.littletiles.client.tool.mode.BuildingModeTopBar.BuildingModeInfo;
import team.creative.littletiles.common.packet.item.ShapeConfigPacket;
import team.creative.littletiles.common.placement.shape.LittleShapeInstance;
import team.creative.littletiles.common.placement.shape.ShapeRegistry;

public class BuildingModeShape extends BuildingModeFeature implements BuildingModeInfo {
    
    private static final Minecraft MC = Minecraft.getInstance();
    
    @CreativeConfig
    public KeyConfig key;
    
    private String title;
    private LittleShapeInstance lastMode;
    
    @Nullable
    private GuiLabel label;
    
    public BuildingModeShape(String title, int key, KeyModifier modifier) {
        this.key = new KeyConfig(key, modifier);
        this.title = title;
    }
    
    protected void changedLabel(LittleShapeInstance shape) {
        if (label != null) {
            label.setTitle(Component.translatable(title, shape.translatable(), key.getTranslatedKeyMessage()));
            lastMode = shape;
        }
    }
    
    protected void changed(LittleShapeInstance shape) {
        changedLabel(shape);
        
        LittleTiles.NETWORK.sendToServer(new ShapeConfigPacket(shape));
    }
    
    @Override
    public void tick(PreviewRenderer renderer) {
        super.tick(renderer);
        var shape = ((ILittleShaper) tool(renderer).getItem()).getShape(tool(renderer));
        if (shape != null && shape != lastMode)
            changed(shape);
        
    }
    
    @Override
    public void createInfo(GuiParent parent) {
        parent.add(label = new GuiLabel(title));
        var stack = MC.player.getMainHandItem();
        changedLabel(((ILittleShaper) stack.getItem()).getShape(stack));
    }
    
    public void cycle(PreviewRenderer renderer) {
        var stack = MC.player.getMainHandItem();
        
        var shape = ((ILittleShaper) stack.getItem()).getShape(stack);
        
        boolean changed = false;
        var c = LittleTiles.CONFIG.building.shapeCycle;
        int cycleCount = 0;
        String current = shape.shape.getKey();
        while (cycleCount < c.checkedCount()) {
            current = renderer.isUsingSecondMode() ? c.previous(current) : c.next(current);
            var s = ShapeRegistry.get(current);
            if (s != null) {
                shape = shape.cycle(s);
                changed = true;
                break;
            }
        }
        
        if (changed) {
            stack.set(LittleTilesRegistry.SHAPE, shape);
            changed(shape);
        }
    }
    
    @Override
    public boolean keyPressed(PreviewRenderer renderer, int keyCode, int scanCode, int action, int modifiers) {
        if (this.key.matchesPress(keyCode, action)) {
            cycle(renderer);
            return true;
        }
        return super.keyPressed(renderer, keyCode, scanCode, action, modifiers);
    }
    
    @Override
    public void create(OverlayGuiLayer gui, LittleTool tool, List<BuildingModeFeature> allFeatures) {}
    
    @Override
    public void remove(OverlayGuiLayer gui) {}
}
