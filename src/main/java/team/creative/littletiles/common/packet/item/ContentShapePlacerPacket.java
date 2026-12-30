package team.creative.littletiles.common.packet.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import team.creative.creativecore.common.network.CreativePacket;
import team.creative.littletiles.api.common.tool.ILittlePlacerShape;
import team.creative.littletiles.common.block.little.tile.group.LittleGroup;

public class ContentShapePlacerPacket extends CreativePacket {
    
    public LittleGroup group;
    
    public ContentShapePlacerPacket() {}
    
    public ContentShapePlacerPacket(LittleGroup group) {
        this.group = group;
    }
    
    @Override
    public void execute(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof ILittlePlacerShape shaper)
            shaper.set(stack, group);
    }
    
    @Override
    public void executeClient(Player player) {}
    
    @Override
    public void executeServer(ServerPlayer player) {}
    
}
