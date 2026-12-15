package com.createcrane;

import com.createcrane.net.Network;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class DashboardBlockEntity extends LinkedBlockEntity {
    public static final int KEY_FORWARD = 1, KEY_BACKWARD = 2, KEY_LEFT = 4, KEY_RIGHT = 8,
            KEY_THROTTLE_UP = 16, KEY_THROTTLE_DOWN = 32;
    private static final int TIMEOUT_TICKS = 20;
    private static final int STEER_STEP = 2;
    private static final int MAX_ROW = 16;

    @Nullable
    private UUID driver;
    private int keys;
    private long lastInput;
    /** -15 (full left) to 15 (full right). */
    private int steer;
    /** Throttle lever position, 0 to 15. Stays where it is left. */
    private int throttle;
    /** One bit per dashboard button. */
    private int buttons;
    /** Two bits of style per button. */
    private int buttonStyles;
    /** When a momentary push button springs back. */
    private final long[] releaseAt = new long[4];
    /** Keys passed on by whichever section of the row is being driven. */
    private int rowKeys;
    private long rowKeysTime;

    // client only
    private Vec3 lastWorldPos;
    private double speed;
    private float renderSteer, lastRenderSteer, renderThrottle, lastRenderThrottle;

    public DashboardBlockEntity(BlockPos pos, BlockState state) {
        super(CreateCrane.DASHBOARD_BE.get(), pos, state);
    }

    // ---------------------------------------------------------------- the row of joined sections

    /** This dashboard and every section joined to it, from the driver's left to right. */
    public List<DashboardBlockEntity> row() {
        List<DashboardBlockEntity> row = new ArrayList<>();
        row.add(this);
        Direction left = DashboardBlock.leftOf(getBlockState());
        walk(row, left, DashboardBlock.LEFT, true);
        walk(row, left.getOpposite(), DashboardBlock.RIGHT, false);
        return row;
    }

    private void walk(List<DashboardBlockEntity> row, Direction direction, BooleanProperty joined, boolean prepend) {
        DashboardBlockEntity current = this;
        for (int i = 0; i < MAX_ROW && current.getBlockState().getValue(joined); i++) {
            BlockPos next = current.worldPosition.relative(direction);
            if (!level.isLoaded(next) || !(level.getBlockEntity(next) instanceof DashboardBlockEntity neighbor))
                return;
            current = neighbor;
            row.add(prepend ? 0 : row.size(), current);
        }
    }

    // ---------------------------------------------------------------- driving

    public void startDriving(ServerPlayer player) {
        boolean controls = false;
        for (DashboardBlockEntity section : row()) {
            BlockState state = section.getBlockState();
            controls |= state.getValue(DashboardBlock.TOP) != TopPart.NONE || state.getValue(DashboardBlock.PEDALS);
            if (section.driver != null && !section.driver.equals(player.getUUID())) {
                player.displayClientMessage(Component.translatable("message.createcrane.busy"), true);
                return;
            }
        }
        if (!controls) {
            player.displayClientMessage(Component.translatable("message.createcrane.empty"), true);
            return;
        }
        driver = player.getUUID();
        keys = 0;
        lastInput = level.getGameTime();
        PacketDistributor.sendToPlayer(player, new Network.DriveState(worldPosition, true));
    }

    public void receiveInput(ServerPlayer player, int newKeys, boolean stop) {
        if (!player.getUUID().equals(driver))
            return;
        lastInput = level.getGameTime();
        if (stop)
            stopDriving();
        else
            keys = newKeys;
    }

    private void stopDriving() {
        if (driver != null && level.getPlayerByUUID(driver) instanceof ServerPlayer player)
            PacketDistributor.sendToPlayer(player, new Network.DriveState(worldPosition, false));
        driver = null;
        keys = 0;
    }

    public void serverTick() {
        if (driver != null) {
            Player player = level.getPlayerByUUID(driver);
            if (player == null || !player.isAlive() || player.isSpectator() || !isInReach(player)
                    || level.getGameTime() - lastInput > TIMEOUT_TICKS) {
                stopDriving();
            } else {
                for (DashboardBlockEntity section : row()) {
                    section.rowKeys = keys;
                    section.rowKeysTime = level.getGameTime();
                }
            }
        }

        int held = heldKeys();
        TopPart top = getBlockState().getValue(DashboardBlock.TOP);
        int target = 0;
        if (top == TopPart.WHEEL && (held & KEY_LEFT) != 0)
            target -= 15;
        if (top == TopPart.WHEEL && (held & KEY_RIGHT) != 0)
            target += 15;
        if (steer != target) {
            // Ramp so the front wheels turn smoothly; return to centre a bit faster.
            int step = target == 0 ? STEER_STEP + 1 : STEER_STEP;
            steer = steer < target ? Math.min(target, steer + step) : Math.max(target, steer - step);
            sync();
        }
        if (top == TopPart.THROTTLE && level.getGameTime() % 3 == 0) {
            if ((held & KEY_THROTTLE_UP) != 0)
                moveThrottle(1);
            if ((held & KEY_THROTTLE_DOWN) != 0)
                moveThrottle(-1);
        }

        for (int i = 0; i < 4; i++)
            if (isButtonOn(i) && getButtonStyle(i) == ButtonStyle.PUSH && level.getGameTime() >= releaseAt[i])
                clearButton(i);

        updateLinks();
        pruneTargets();
    }

    private int heldKeys() {
        return level.getGameTime() - rowKeysTime <= 2 ? rowKeys : 0;
    }

    /** Whether the part that sends this channel is mounted on this section. */
    @Override
    public boolean isActive(Channel channel) {
        BlockState state = getBlockState();
        return switch (channel) {
            case FORWARD, BACKWARD, BRAKE -> state.getValue(DashboardBlock.PEDALS);
            case LEFT, RIGHT -> state.getValue(DashboardBlock.TOP) == TopPart.WHEEL;
            case THROTTLE, IDLE -> state.getValue(DashboardBlock.TOP) == TopPart.THROTTLE;
            case BUTTON_1, BUTTON_2, BUTTON_3, BUTTON_4 ->
                    state.getValue(DashboardBlock.BUTTONS) > channel.ordinal() - Channel.BUTTON_1.ordinal();
            case SPEED, REVERSE -> false;
        };
    }

    @Override
    protected int strength(Channel channel) {
        int held = heldKeys();
        boolean forward = (held & KEY_FORWARD) != 0;
        boolean backward = (held & KEY_BACKWARD) != 0;
        return switch (channel) {
            case FORWARD -> forward && !backward ? 15 : 0;
            case BACKWARD -> backward && !forward ? 15 : 0;
            // On while neither pedal (or both) is held, including when parked.
            case BRAKE -> forward == backward ? 15 : 0;
            case LEFT -> Math.max(0, -steer);
            case RIGHT -> Math.max(0, steer);
            case THROTTLE -> throttle;
            case IDLE -> throttle == 0 ? 15 : 0;
            case BUTTON_1, BUTTON_2, BUTTON_3, BUTTON_4 ->
                    isButtonOn(channel.ordinal() - Channel.BUTTON_1.ordinal()) ? 15 : 0;
            case SPEED, REVERSE -> 0;
        };
    }

    // ---------------------------------------------------------------- buttons and throttle

    public void toggleButton(int index) {
        if (getButtonStyle(index) == ButtonStyle.PUSH) {
            buttons |= 1 << index;
            releaseAt[index] = level.getGameTime() + 10;
        } else {
            buttons ^= 1 << index;
        }
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f,
                isButtonOn(index) ? 0.7f : 0.55f);
        setChanged();
        sync();
    }

    public void clearButton(int index) {
        buttons &= ~(1 << index);
        setChanged();
        sync();
    }

    public ButtonStyle getButtonStyle(int index) {
        return ButtonStyle.values()[(buttonStyles >> (index * 2)) & 3];
    }

    public void setButtonStyle(int index, ButtonStyle style) {
        buttonStyles = (buttonStyles & ~(3 << (index * 2))) | (style.ordinal() << (index * 2));
        buttons &= ~(1 << index);
        setChanged();
        sync();
    }

    public boolean isButtonOn(int index) {
        return (buttons & (1 << index)) != 0;
    }

    public void moveThrottle(int amount) {
        int next = Math.max(0, Math.min(15, throttle + amount));
        if (next == throttle)
            return;
        throttle = next;
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.2f, 0.5f + next / 30f);
        setChanged();
        sync();
    }

    public int getThrottle() {
        return throttle;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Throttle", throttle);
        tag.putInt("Buttons", buttons);
        tag.putInt("ButtonStyles", buttonStyles);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        throttle = tag.getInt("Throttle");
        buttons = tag.getInt("Buttons");
        buttonStyles = tag.getInt("ButtonStyles");
        if (tag.contains("Steer"))
            steer = tag.getInt("Steer");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Steer", steer);
        return tag;
    }

    // ---------------------------------------------------------------- client

    public void clientTick() {
        // In a guide scene there is no vehicle to measure, only the animation to run.
        Vec3 now = level instanceof PonderLevel ? Vec3.atCenterOf(worldPosition)
                : SableCompanion.INSTANCE.projectOutOfSubLevel(level, Vec3.atCenterOf(worldPosition));
        if (lastWorldPos != null) {
            double current = now.distanceTo(lastWorldPos) * 20;
            speed = current > 500 ? 0 : speed * 0.7 + current * 0.3; // ignore teleports
            if (speed < 0.05)
                speed = 0;
        }
        lastWorldPos = now;
        lastRenderSteer = renderSteer;
        renderSteer += (steer - renderSteer) * 0.6f;
        lastRenderThrottle = renderThrottle;
        renderThrottle += (throttle - renderThrottle) * 0.4f;
    }

    /** Blocks per second. */
    public double getSpeed() {
        return speed;
    }

    public float getRenderSteer(float partialTick) {
        return lastRenderSteer + (renderSteer - lastRenderSteer) * partialTick;
    }

    public float getRenderThrottle(float partialTick) {
        return lastRenderThrottle + (renderThrottle - lastRenderThrottle) * partialTick;
    }
}
