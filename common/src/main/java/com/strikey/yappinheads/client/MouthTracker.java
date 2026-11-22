package com.strikey.yappinheads.client;

import net.minecraft.util.Mth;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MouthTracker {
    private static final float OPEN_DB = -50f;
    private static final float FULL_OPEN_DB = -10f;
    private static final long SILENCE_NANOS = 150_000_000L;
    private static final long FORGET_NANOS = 5_000_000_000L;

    private static final float ENV_RISE = 0.45f;
    private static final float ENV_FALL = 0.2f;
    private static final float SPRING_HZ = 5f;
    private static final float DAMPING = 0.85f;

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private static final class State {
        // written from SVC's audio threads
        volatile float target;
        volatile long lastAudioNanos;

        float pos, vel;
        long lastUpdateNanos;
    }

    public static void feed(UUID id, short[] pcm) {
        if (id == null || pcm == null || pcm.length == 0) return;
        float open = loudnessToOpen(pcm);
        State s = STATES.computeIfAbsent(id, k -> new State());
        float t = s.target;
        s.target = t + (open - t) * (open > t ? ENV_RISE : ENV_FALL);
        s.lastAudioNanos = System.nanoTime();
    }

    private static float loudnessToOpen(short[] pcm) {
        double sum = 0;
        for (short v : pcm) sum += (double) v * v;
        double rms = Math.sqrt(sum / pcm.length) / 32768.0;
        if (rms <= 0) return 0f;
        double db = 20.0 * Math.log10(rms);
        return Mth.clamp((float) ((db - OPEN_DB) / (FULL_OPEN_DB - OPEN_DB)), 0f, 1f);
    }

    public static float getLevel(UUID id) {
        State s = STATES.get(id);
        if (s == null) return 0f;

        long now = System.nanoTime();
        if (now - s.lastAudioNanos > SILENCE_NANOS) s.target = 0f;

        float dt = s.lastUpdateNanos == 0 ? 0f : (now - s.lastUpdateNanos) / 1e9f;
        s.lastUpdateNanos = now;
        dt = Math.min(dt, 0.1f);

        float omega = Mth.TWO_PI * SPRING_HZ;
        float k = omega * omega;
        float c = 2f * DAMPING * omega;
        float target = s.target;
        // fixed substeps keep the spring stable at low frame rates
        while (dt > 0f) {
            float step = Math.min(dt, 1f / 240f);
            s.vel += (k * (target - s.pos) - c * s.vel) * step;
            s.pos += s.vel * step;
            dt -= step;
        }
        if (s.pos < 0f) { s.pos = 0f; s.vel = Math.max(s.vel, 0f); }
        if (s.pos > 1f) { s.pos = 1f; s.vel = Math.min(s.vel, 0f); }
        return s.pos;
    }

    public static void tick() {
        long now = System.nanoTime();
        STATES.values().removeIf(s -> s.pos < 0.001f && now - s.lastAudioNanos > FORGET_NANOS);
    }

    public static void clear() {
        STATES.clear();
    }
}
