package team.creative.littletiles.common.config;

import team.creative.creativecore.common.config.api.CreativeConfig;
import team.creative.creativecore.common.config.holder.ConfigHolderDynamic;
import team.creative.creativecore.common.config.premade.CheckedList;
import team.creative.littletiles.common.placement.shape.ShapeRegistry;

public class LittleConfigBuilding {
    
    @CreativeConfig
    public CheckedList shapeCycle = new CheckedList(() -> ShapeRegistry.REGISTRY.names(), x -> ShapeRegistry.REGISTRY.get(x).translatable(), "pixel", "box", "cylinder", "sphere");
    
    @CreativeConfig
    public ConfigHolderDynamic buildingMode;
    
    @CreativeConfig
    public boolean invertStickToGrid = false;
    
    @CreativeConfig
    public int maxSavedActions = 32;
    
    @CreativeConfig
    public boolean useALTForEverything = false;
    
    @CreativeConfig
    public boolean useAltWhenFlying = true;
    
    @CreativeConfig
    public int lowResolutionBoxCount = 2000;
    
}
