package team.creative.littletiles.common.item.component;

import java.util.function.IntFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import team.creative.littletiles.common.grid.LittleGrid;

public class SpeedSquareComponent {
    
    public static final Codec<SpeedSquareComponent> CODEC = RecordCodecBuilder.<SpeedSquareComponent>create(x -> x.group(Codec.BOOL.fieldOf("cut").forGetter(e -> e.cut), Codec.INT
            .fieldOf("gap").forGetter(e -> e.gap), Codec.INT.fieldOf("grid").forGetter(e -> e.grid.count), Codec.BOOL.fieldOf("v").forGetter(e -> e.includeVanilla), Codec.BOOL
                    .fieldOf("c").forGetter(e -> e.includeCB), SpeedSquareStructureMode.CODEC.fieldOf("mode").forGetter(e -> e.mode), Codec.BOOL.fieldOf("remember").forGetter(
                        e -> e.rememberStructures)).apply(x, SpeedSquareComponent::new));
    public static final StreamCodec<FriendlyByteBuf, SpeedSquareComponent> STREAM_CODEC = StreamCodec.of((buffer, s) -> {
        buffer.writeBoolean(s.cut);
        buffer.writeInt(s.gap);
        buffer.writeInt(s.grid.count);
        buffer.writeBoolean(s.includeVanilla);
        buffer.writeBoolean(s.includeCB);
        buffer.writeEnum(s.mode);
        buffer.writeBoolean(s.rememberStructures);
    }, (buffer) -> new SpeedSquareComponent(buffer.readBoolean(), buffer.readInt(), buffer.readInt(), buffer.readBoolean(), buffer.readBoolean(), buffer.readEnum(
        SpeedSquareStructureMode.class), buffer.readBoolean()));
    
    public static final SpeedSquareComponent DEFAULT = new SpeedSquareComponent(false, 0, LittleGrid.MIN.count, false, false, SpeedSquareStructureMode.NONE, true);
    
    public final LittleGrid grid;
    public final int gap;
    public final boolean cut;
    public final boolean includeVanilla;
    public final boolean includeCB;
    public final SpeedSquareStructureMode mode;
    public final boolean rememberStructures;
    
    public SpeedSquareComponent(boolean cut, int gap, int grid, boolean includeVanilla, boolean includeCB, SpeedSquareStructureMode mode, boolean rememberStructures) {
        this.cut = cut;
        this.gap = gap;
        this.grid = LittleGrid.get(grid);
        this.includeVanilla = includeVanilla;
        this.includeCB = includeCB;
        this.mode = mode;
        this.rememberStructures = rememberStructures;
    }
    
    @Override
    public int hashCode() {
        int flags = 0;
        if (cut)
            flags |= 1;
        if (includeVanilla)
            flags |= 1 << 1;
        if (includeCB)
            flags |= 1 << 2;
        if (mode == SpeedSquareStructureMode.EACH)
            flags |= 1 << 3;
        else if (mode == SpeedSquareStructureMode.ALL)
            flags |= 1 << 4;
        if (rememberStructures)
            flags |= 1 << 5;
        
        return flags;
    }
    
    @Override
    public boolean equals(Object obj) {
        if (obj instanceof SpeedSquareComponent c)
            return c.grid == grid && c.gap == gap && c.cut == cut && c.includeVanilla == includeVanilla && c.includeCB == includeCB && c.mode == mode && c.rememberStructures == rememberStructures;
        return false;
    }
    
    public static enum SpeedSquareStructureMode implements StringRepresentable {
        NONE,
        EACH,
        ALL;
        
        public static final Codec<SpeedSquareStructureMode> CODEC = StringRepresentable.fromEnum(SpeedSquareStructureMode::values);
        public static final IntFunction<SpeedSquareStructureMode> BY_ID = ByIdMap.continuous(SpeedSquareStructureMode::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        private final String name;
        
        SpeedSquareStructureMode() {
            this.name = name().toLowerCase();
        }
        
        @Override
        public String getSerializedName() {
            return name;
        }
        
        public Component translatable() {
            return Component.translatable("gui.speed_square.structure_mode." + name);
        }
    }
}
