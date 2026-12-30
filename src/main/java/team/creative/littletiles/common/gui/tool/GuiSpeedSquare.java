package team.creative.littletiles.common.gui.tool;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.PatchedDataComponentMap;
import team.creative.creativecore.common.gui.Align;
import team.creative.creativecore.common.gui.GuiParent;
import team.creative.creativecore.common.gui.VAlign;
import team.creative.creativecore.common.gui.control.collection.GuiComboBox;
import team.creative.creativecore.common.gui.control.parent.GuiLabeledControl;
import team.creative.creativecore.common.gui.control.simple.GuiCheckBox;
import team.creative.creativecore.common.gui.control.simple.GuiLabel;
import team.creative.creativecore.common.gui.control.simple.GuiStateButton;
import team.creative.creativecore.common.gui.event.GuiControlChangedEvent;
import team.creative.creativecore.common.gui.flow.GuiFlow;
import team.creative.creativecore.common.util.inventory.ContainerSlotView;
import team.creative.creativecore.common.util.text.TextBuilder;
import team.creative.creativecore.common.util.text.TextMapBuilder;
import team.creative.littletiles.LittleTilesRegistry;
import team.creative.littletiles.client.LittleTilesClient;
import team.creative.littletiles.common.gui.control.GuiDistanceControl;
import team.creative.littletiles.common.gui.control.GuiGridConfig;
import team.creative.littletiles.common.item.component.SpeedSquareComponent;
import team.creative.littletiles.common.item.component.SpeedSquareComponent.SpeedSquareStructureMode;
import team.creative.littletiles.common.placement.mode.PlacementMode;
import team.creative.littletiles.common.placement.setting.PlacementPlayerSetting;

public class GuiSpeedSquare extends GuiConfigureTool {
    
    public GuiSpeedSquare(ContainerSlotView view) {
        super("speed_square", 230, 200, view);
        flow = GuiFlow.STACK_Y;
        valign = VAlign.STRETCH;
        
        registerEventChanged(x -> {
            if (x.control.is("mode")) {
                GuiComboBox<PlacementMode> modeBox = (GuiComboBox<PlacementMode>) x.control;
                TextBuilder builder = new TextBuilder();
                if (modeBox.selected().canPlaceStructures())
                    builder.text("" + ChatFormatting.BOLD).translate("placement.mode.placestructure").text("" + ChatFormatting.WHITE).newLine();
                builder.translate(modeBox.selected().translatableKey() + ".tooltip");
                ((GuiLabel) get("text")).setTitle(builder.build());
                LittleTilesClient.placementMode(modeBox.selected());
            }
        });
    }
    
    @Override
    public void create() {
        if (!isClient())
            return;
        
        GuiParent upper = new GuiParent();
        add(upper);
        
        GuiParent left = new GuiParent(GuiFlow.STACK_Y).setAlign(Align.STRETCH);
        upper.add(left);
        var stack = tool.get();
        var config = stack.getOrDefault(LittleTilesRegistry.SPEED_SQUARE_CONFIG, SpeedSquareComponent.DEFAULT);
        
        left.add(new GuiCheckBox("cut", config.cut).setTranslate("gui.speed_square.cut"));
        left.add(new GuiLabeledControl("gui.speed_square.gap", new GuiDistanceControl("distance", config.grid, config.gap)));
        var mode = new GuiStateButton<SpeedSquareStructureMode>("s_mode", new TextMapBuilder<SpeedSquareStructureMode>().addComponent(SpeedSquareStructureMode.values(),
            SpeedSquareStructureMode::translatable));
        left.add(mode.setTooltip("gui.speed_square.structure_mode.tool"));
        mode.select(config.mode);
        left.add(new GuiCheckBox("fixed", config.cut).setTranslate("gui.speed_square.fixed"));
        
        left.add(new GuiCheckBox("includeVanilla", config.includeVanilla).setTranslate("selection.include.vanilla"));
        left.add(new GuiCheckBox("includeCB", config.includeVanilla).setTranslate("selection.include.cb"));
        left.add(new GuiCheckBox("remember_structure", config.rememberStructures).setTranslate("selection.include.structure"));
        
        left.add(new GuiGridConfig("grid", getPlayer(), PlacementPlayerSetting.grid(getPlayer()), LittleTilesClient::grid));
        
        GuiParent right = new GuiParent(GuiFlow.STACK_Y).setAlign(Align.STRETCH);
        upper.add(right);
        
        GuiComboBox<PlacementMode> modeBox = new GuiComboBox<>("mode", PlacementMode.map());
        modeBox.select(PlacementPlayerSetting.placementMode(getPlayer()));
        right.add(modeBox);
        right.add(new GuiLabel("text"));
        raiseEvent(new GuiControlChangedEvent(modeBox));
    }
    
    @Override
    public boolean saveConfiguration(PatchedDataComponentMap data) {
        boolean cut = get("cut", GuiCheckBox.class).value;
        GuiDistanceControl distance = get("distance");
        GuiStateButton<SpeedSquareStructureMode> mode = get("s_mode");
        boolean includeVanilla = get("includeVanilla", GuiCheckBox.class).value;
        boolean includeCB = get("includeCB", GuiCheckBox.class).value;
        boolean remember_structure = get("remember_structure", GuiCheckBox.class).value;
        data.set(LittleTilesRegistry.SPEED_SQUARE_CONFIG.value(), new SpeedSquareComponent(cut, distance.getDistance(), distance
                .getDistanceGrid().count, includeVanilla, includeCB, mode.selected(), remember_structure));
        return true;
    }
}
