/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2025 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.connection.StoredObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.model.Position3f;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class BreakingTracker extends StoredObject {

    private static final long HIT_SOUND_INTERVAL = TimeUnit.MILLISECONDS.toNanos(200);
    private static final long DESTROY_SOUND_INTERVAL = TimeUnit.MILLISECONDS.toNanos(250);
    private static final long LOCAL_DESTROY_SOUND_WINDOW = TimeUnit.SECONDS.toNanos(2);

    private final AtomicInteger idCounter = new AtomicInteger(1);

    private final Map<Position3f, BlockCrackingInfo> blockCrackingInfos = new ConcurrentHashMap<>();
    private final Map<BlockPosition, Long> hitSounds = new ConcurrentHashMap<>();
    private final Map<BlockPosition, DestroySound> destroySounds = new ConcurrentHashMap<>();

    public BreakingTracker(final UserConnection user) {
        super(user);
    }

    public void tick() {
        final long now = System.nanoTime();
        this.hitSounds.values().removeIf(time -> now - time >= HIT_SOUND_INTERVAL);
        this.destroySounds.values().removeIf(sound -> sound.expired(now));

        for (Map.Entry<Position3f, BlockCrackingInfo> entry : this.blockCrackingInfos.entrySet()) {
            final Position3f position3f = entry.getKey();
            final BlockCrackingInfo info = entry.getValue();

            // Clamped this to 0-10 instead of 0-9 because we don't want the animation to be stuck at stage 9 (we want it to stop after that).
            // We're doing this because breaking animation doesn't seem to actually be cleared from the client cache until StopBlockCracking is sent.
            final int progress = info.breakTime() <= 0 ? 10 : (int) Math.max(0, Math.min(10, ((System.currentTimeMillis() - info.startTime()) / (double) ((65535 / info.breakTime()) * 50)) * 10));
            if (progress != info.prevProgress()) {
                PacketFactory.sendJavaBlockDestroyProgress(user(), info.breakId(), new BlockPosition((int) position3f.x(), (int) position3f.y(), (int) position3f.z()), progress);
            }
            info.prevProgress(progress);
        }
    }

    public boolean shouldPlayHitSound(final BlockPosition position) {
        final long now = System.nanoTime();
        final DestroySound destroy = this.destroySounds.get(position);
        if (destroy != null && !destroy.expired(now)) {
            return false;
        }
        final Long lastSound = this.hitSounds.get(position);
        if (lastSound != null && now - lastSound < HIT_SOUND_INTERVAL) {
            return false;
        }
        this.hitSounds.put(position, now);
        return true;
    }

    public void recordLocalDestroySound(final BlockPosition position, final int blockState) {
        this.destroySounds.put(position, new DestroySound(blockState, DestroySoundSource.JAVA_CLIENT, System.nanoTime()));
    }

    public void blockReplaced(final BlockPosition position) {
        this.hitSounds.remove(position);
        this.destroySounds.remove(position);
    }

    public boolean shouldPlayDestroySound(final BlockPosition position, final int blockState, final boolean fromLevelEvent) {
        final long now = System.nanoTime();
        final DestroySoundSource source = fromLevelEvent ? DestroySoundSource.BEDROCK_EFFECT : DestroySoundSource.BEDROCK_SOUND;
        final DestroySound previous = this.destroySounds.get(position);
        if (previous != null && !previous.expired(now)) {
            if (previous.source() == DestroySoundSource.JAVA_CLIENT) {
                return false; // The Java client already played its predicted block break.
            }
            if (previous.source() != source && this.sameSoundGroup(previous.blockState(), blockState)) {
                // The same Bedrock destruction can arrive as an effect and as a separate sound.
                this.destroySounds.remove(position, previous);
                return false;
            }
        }
        this.destroySounds.put(position, new DestroySound(blockState, source, now));
        return true;
    }

    private boolean sameSoundGroup(final int first, final int second) {
        if (first == second) {
            return true;
        }
        final BlockStateRewriter blocks = this.user().get(BlockStateRewriter.class);
        final String group = blocks.soundGroup(first);
        return group != null && group.equals(blocks.soundGroup(second));
    }

    public void stopCracking(final Position3f position3f) {
        final Map.Entry<Position3f, BlockCrackingInfo> entry = this.crackingInfoFromPosition(position3f);
        if (entry == null) {
            return;
        }

        this.blockCrackingInfos.remove(entry.getKey());

        final BlockCrackingInfo info = entry.getValue();
        PacketFactory.sendJavaBlockDestroyProgress(user(), info.breakId(), new BlockPosition((int) position3f.x(), (int) position3f.y(), (int) position3f.z()), 10);
    }

    public void updateCrackingInfo(final Position3f position3f, final long breakTime, final boolean update) {
        final Map.Entry<Position3f, BlockCrackingInfo> entry = this.crackingInfoFromPosition(position3f);
        // The cracking animation won't start regardless of the "UpdateBlockCracking" info until the client actually receive "StartBlockCracking".
        if (entry == null && update) {
            return;
        }

        BlockCrackingInfo info = entry == null ? null : entry.getValue();
        if (info == null) {
            this.blockCrackingInfos.put(position3f, info = new BlockCrackingInfo(breakTime));

            // Lets the client know that we want to start cracking this block.
            PacketFactory.sendJavaBlockDestroyProgress(user(), info.breakId(), new BlockPosition((int) position3f.x(), (int) position3f.y(), (int) position3f.z()), 0);
        } else {
            info.breakTime(breakTime);

            // If the cracking animation has finished, we start over.
            if (info.prevProgress() >= 9) {
                info.startTime(System.currentTimeMillis());
                info.prevProgress(0);
                PacketFactory.sendJavaBlockDestroyProgress(user(), info.breakId(), new BlockPosition((int) position3f.x(), (int) position3f.y(), (int) position3f.z()), 0);
            }
        }
    }

    private Map.Entry<Position3f, BlockCrackingInfo> crackingInfoFromPosition(final Position3f position3f) {
        for (Map.Entry<Position3f, BlockCrackingInfo> entry : this.blockCrackingInfos.entrySet()) {
            final Position3f position3f1 = entry.getKey();
            if (position3f1.x() == position3f.x() && position3f1.y() == position3f.y() && position3f1.z() == position3f.z()) {
                return entry;
            }
        }

        return null;
    }

    private class BlockCrackingInfo {
        private final int breakId;
        private long breakTime;
        private long startTime;
        private int prevProgress = 0;

        BlockCrackingInfo(final long breakTime) {
            this.breakId = BreakingTracker.this.idCounter.getAndIncrement();
            this.breakTime = breakTime;
            this.startTime = System.currentTimeMillis();
        }

        public int breakId() {
            return this.breakId;
        }

        public int prevProgress() {
            return this.prevProgress;
        }

        public void prevProgress(final int prevProgress) {
            this.prevProgress = prevProgress;
        }

        public long breakTime() {
            return this.breakTime;
        }

        public void breakTime(final long time) {
            this.breakTime = time;
        }

        public long startTime() {
            return this.startTime;
        }

        public void startTime(final long time) {
            this.startTime = time;
        }
    }

    private enum DestroySoundSource {
        JAVA_CLIENT,
        BEDROCK_EFFECT,
        BEDROCK_SOUND
    }

    private record DestroySound(int blockState, DestroySoundSource source, long time) {

        boolean expired(final long now) {
            return now - this.time >= (this.source == DestroySoundSource.JAVA_CLIENT ? LOCAL_DESTROY_SOUND_WINDOW : DESTROY_SOUND_INTERVAL);
        }

    }

}
