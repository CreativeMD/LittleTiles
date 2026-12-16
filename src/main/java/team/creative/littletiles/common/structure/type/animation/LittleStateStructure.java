package team.creative.littletiles.common.structure.type.animation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import team.creative.creativecore.client.sound.EntitySound;
import team.creative.creativecore.common.gui.GuiControl;
import team.creative.creativecore.common.util.math.vec.Vec1d;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.common.action.exception.LittleActionException;
import team.creative.littletiles.common.block.little.tile.parent.IStructureParentCollection;
import team.creative.littletiles.common.entity.animation.LittleAnimationEntity;
import team.creative.littletiles.common.grid.LittleGrid;
import team.creative.littletiles.common.math.vec.LittleVecAbsolute;
import team.creative.littletiles.common.packet.entity.EntityOriginChanged;
import team.creative.littletiles.common.packet.structure.StructureStartAnimationPacket;
import team.creative.littletiles.common.placement.Placement;
import team.creative.littletiles.common.structure.LittleStructure;
import team.creative.littletiles.common.structure.LittleStructureType;
import team.creative.littletiles.common.structure.animation.AnimationState;
import team.creative.littletiles.common.structure.animation.AnimationTimeline;
import team.creative.littletiles.common.structure.animation.AnimationTransition;
import team.creative.littletiles.common.structure.animation.PhysicalState;
import team.creative.littletiles.common.structure.animation.context.AnimationContext;
import team.creative.littletiles.common.structure.animation.curve.ValueCurve;
import team.creative.littletiles.common.structure.attribute.LittleAttributeBuilder;
import team.creative.littletiles.common.structure.directional.StructureDirectional;
import team.creative.littletiles.common.structure.exception.CorruptedConnectionException;
import team.creative.littletiles.common.structure.exception.NotEnoughSpaceForStructureException;
import team.creative.littletiles.common.structure.exception.NotYetConnectedException;
import team.creative.littletiles.common.structure.relative.StructureAbsolute;
import team.creative.littletiles.common.structure.relative.StructureRelative;
import team.creative.littletiles.common.structure.signal.SignalState;
import team.creative.littletiles.common.structure.signal.logic.SignalMode;

public abstract class LittleStateStructure<T extends AnimationState> extends LittleStructure implements AnimationContext {
    
    @StructureDirectional(saveKey = "s")
    private List<T> states = new ArrayList<>();
    private int currentState;
    private int aimedState = -1;
    private AnimationTimeline timeline;
    private PhysicalState physical;
    
    /** used to queue a block form change to the next tick */
    private boolean changeToBlockForm = false;
    
    @StructureDirectional(color = ColorUtils.RED)
    public StructureRelative center;
    
    public boolean stayAnimated = false;
    
    public LittleStateStructure(LittleStateStructureType type, IStructureParentCollection mainBlock) {
        super(type, mainBlock);
    }
    
    protected abstract AnimationTimeline generateTimeline(T start, T end);
    
    protected abstract ValueCurve<Vec1d> createEmptyCurve();
    
    protected abstract T getEmptyState();
    
    protected boolean startTransition(AnimationTransition transition) {
        return startTransition(transition.start, transition.end, transition.timeline);
    }
    
    protected boolean startTransition(int start, int end, @Nullable AnimationTimeline timeline) {
        if (isChanging())
            return false;
        
        if (start != currentState) {
            LittleTiles.LOGGER.error("Tried to trigger transition, but start does not match. Expected: {} got: {} ", start, currentState);
            return false;
        }
        
        if (end < 0 || end > states.size()) {
            LittleTiles.LOGGER.error("Tried to trigger transition, but end does not match. State {} does not exist. There are only {} states in total ", end, states.size());
            return false;
        }
        
        if (timeline == null)
            timeline = generateTimeline(states.get(start), states.get(end));
        
        if (timeline == null) {
            LittleTiles.LOGGER.error("Transition from {} to {} cannot be done, it does not exist.", start, end);
            return false;
        }
        
        try {
            LittleStateStructure structure = this;
            LittleAnimationEntity animation = null;
            if ((!states.get(end).isAligned() || !states.get(start).equals(states.get(end)) || !timeline.isAligned()) && !isAnimated()) {
                animation = changeToEntityForm();
                structure = (LittleStateStructure) animation.getStructure();
            }
            
            structure.aimedState = end;
            structure.timeline = timeline;
            structure.timeline.start(states.get(start), states.get(end), this::createEmptyCurve);
            structure.physical = states.get(start).copy();
            structure.getInput(0).updateState(SignalState.TRUE);
            
            if (animation != null) {
                animation.getOrigin().set(structure.physical.offX(), structure.physical.offY(), structure.physical.offZ(), structure.physical.rotX(), structure.physical.rotY(),
                    structure.physical.rotZ());
                animation.getOrigin().tick(); // Make sure last pos is set as well
            }
            
            LittleTiles.NETWORK.sendToClient(new StructureStartAnimationPacket(structure.getStructureLocation(), structure.timeline.copy()), structure.getStructureLevel(),
                structure.getStructurePos()); // Needs to send a copy, because before the packet is send the timeline might have ticked already, causing skipped ticks on client side
            
            structure.queueForNextTick();
            return true;
        } catch (LittleActionException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    @Override
    public LittleAnimationEntity changeToEntityForm() throws LittleActionException {
        changeToBlockForm = false; // Make sure the removed structure does not change to block form anymore
        return super.changeToEntityForm();
    }
    
    @Override
    public boolean queuedTick() {
        if (mainBlock.isRemoved())
            return false;
        
        if (changeToBlockForm) {
            changeToBlockForm = false;
            try {
                changeToBlockForm();
            } catch (LittleActionException e) {
                if (!(e instanceof NotEnoughSpaceForStructureException))
                    e.printStackTrace();
            }
            return false;
        }
        
        if (timeline == null) {
            if (!isClient() && !states.get(currentState).isAligned() && !isAnimated())
                try {
                    LittleAnimationEntity animation = changeToEntityForm();
                    if (animation != null) {
                        animation.physic.ignoreCollision(() -> animation.physic.set(states.get(currentState)));
                        LittleTiles.NETWORK.sendToClientTracking(new EntityOriginChanged(animation), animation);
                    }
                } catch (LittleActionException e) {
                    e.printStackTrace();
                }
            return false;
        }
        
        LittleAnimationEntity animation = getAnimationEntity();
        boolean done = timeline.tick(physical, this);
        if (animation != null)
            animation.physic.set(physical);
        
        if (isClient()) {
            if (done) {
                timeline = null;
                aimedState = -1;
                physical = null;
            }
            return timeline != null;
        }
        
        if (done)
            endTransition();
        
        return isChanging() || changeToBlockForm;
    }
    
    protected abstract boolean shouldStayAnimatedAfterTransitionEnd();
    
    protected void endTransition() {
        currentState = aimedState;
        aimedState = -1;
        timeline.end();
        timeline = null;
        physical = null;
        T state = current();
        getInput(0).updateState(SignalState.FALSE);
        if (!shouldStayAnimatedAfterTransitionEnd() && !stayAnimated && state.shouldGoBackToBlockform() && state.isAligned())
            changeToBlockForm = true;
        else
            updateStructure();
    }
    
    @Override
    public StructureAbsolute createAnimationCenter(BlockPos pos, LittleGrid grid) {
        return new StructureAbsolute(new LittleVecAbsolute(pos, grid), center);
    }
    
    public boolean canRightClick() {
        return !isChanging() && !getOutput(1).getState().any();
    }
    
    public boolean hasState(int index) {
        return index >= 0 && index < states.size();
    }
    
    public T current() {
        if (currentState >= 0 || currentState < states.size())
            return states.get(currentState);
        return getEmptyState();
    }
    
    public int currentIndex() {
        return currentState;
    }
    
    public boolean isChanging() {
        return aimedState != -1;
    }
    
    @OnlyIn(Dist.CLIENT)
    public void setClientTimeline(AnimationTimeline timeline) {
        this.timeline = timeline;
        this.physical = new PhysicalState();
        timeline.setStateAtTick(0, physical, null, false);
        var animation = getAnimationEntity();
        if (animation != null) {
            animation.getOrigin().set(physical.offX(), physical.offY(), physical.offZ(), physical.rotX(), physical.rotY(), physical.rotZ());
            animation.getOrigin().tick(); // Make sure last pos is set as well
        }
        
        queueForNextTick();
    }
    
    @Override
    protected void loadExtra(CompoundTag nbt, HolderLookup.Provider provider) {
        currentState = nbt.getInt("cS");
        //if (currentState < 0 || currentState >= states.size())
        //throw new RuntimeException("Invalid state structure! State " + currentState + " not found. Only got " + states.size() + " states");
        
        aimedState = nbt.getInt("aS");
        if (aimedState >= states.size())
            throw new RuntimeException("Invalid state structure! Aimed State " + aimedState + " not found. Only got " + states.size() + " states");
        
        if (nbt.contains("timeline"))
            timeline = new AnimationTimeline(nbt.getCompound("timeline"));
        else
            timeline = null;
        
        if (nbt.contains("cP"))
            physical = new PhysicalState(nbt.getCompound("cP"));
        else
            physical = null;
        
        this.stayAnimated = nbt.getBoolean("stay");
        this.changeToBlockForm = nbt.getBoolean("block");
    }
    
    @Override
    public void postLoad() {
        if (isChanging())
            queueForNextTick();
    }
    
    @Override
    protected void saveExtra(CompoundTag nbt, HolderLookup.Provider provider) {
        nbt.putInt("cS", currentState);
        nbt.putInt("aS", aimedState);
        
        if (timeline != null)
            nbt.put("timeline", timeline.save());
        
        if (physical != null)
            nbt.put("cP", physical.save());
        
        if (stayAnimated)
            nbt.putBoolean("stay", stayAnimated);
        else
            nbt.remove("stay");
        
        if (changeToBlockForm)
            nbt.putBoolean("block", true);
        else
            nbt.remove("block");
    }
    
    public T getState(String name) {
        for (int i = 0; i < states.size(); i++)
            if (states.get(i).name.equals(name))
                return states.get(i);
        return null;
    }
    
    public int indexOfState(String name) {
        for (int i = 0; i < states.size(); i++)
            if (states.get(i).name.equals(name))
                return i;
        return -1;
    }
    
    public int putState(T state) {
        for (int i = 0; i < states.size(); i++)
            if (states.get(i).name.equals(state.name)) {
                states.set(i, state);
                return i;
            }
        states.add(state);
        return states.size() - 1;
    }
    
    @Override
    public boolean isClient() {
        return super.isClient();
    }
    
    @Override
    public boolean isGui() {
        return false;
    }
    
    @Override
    public AnimationContext getChild(int id) {
        try {
            LittleStructure structure = children.getChild(id).getStructure();
            if (structure instanceof AnimationContext context)
                return context;
        } catch (CorruptedConnectionException | NotYetConnectedException e) {}
        return null;
    }
    
    @Override
    public LittleStructure getChildStructure(int id) {
        try {
            return children.getChild(id).getStructure();
        } catch (CorruptedConnectionException | NotYetConnectedException e) {}
        return null;
    }
    
    @Override
    public void play(SoundEvent event, float volume, float pitch) {
        if (isClient())
            playClient(event, volume, pitch);
    }
    
    @OnlyIn(Dist.CLIENT)
    private void playClient(SoundEvent event, float volume, float pitch) {
        var entity = getAnimationEntity();
        if (entity != null)
            GuiControl.playSound(new EntitySound(event, getAnimationEntity(), volume, pitch, SoundSource.BLOCKS));
        else
            getStructureLevel().playLocalSound(getStructurePos(), event, SoundSource.BLOCKS, volume, pitch, false);
    }
    
    @Override
    public void finishedPlacement(Placement placement) {
        super.finishedPlacement(placement);
        if (!isClient() && !states.get(currentState).isAligned())
            queueForNextTick();
    }
    
    public static class LittleStateStructureType extends LittleStructureType {
        
        public <T extends LittleStateStructure> LittleStateStructureType(String id, Class<T> structureClass, BiFunction<? extends LittleStateStructureType, IStructureParentCollection, T> factory, LittleAttributeBuilder attribute, int bandwidth, SignalMode mode) {
            super(id, structureClass, factory, attribute);
            addOutput("state", bandwidth, mode);
            addOutput("locked", 1, SignalMode.TOGGLE);
            addInput("changing", 1);
        }
        
    }
    
}
