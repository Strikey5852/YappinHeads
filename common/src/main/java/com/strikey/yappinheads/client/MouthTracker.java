package com.strikey.yappinheads.client;

import net.minecraft.util.Mth;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MouthTracker {
    private static final float NOISE_DB = -50f;
    private static final float MIN_LOUD_DB = -36f;
    private static final float MAX_LOUD_DB = -10f;
    private static final float MIN_RANGE_DB = 14f;
    private static final float HEADROOM_DB = 5f;
    private static final float ADAPT_FAST = 0.04f;
    private static final float ADAPT_SLOW = 0.003f;
    private static final long SILENCE_NANOS = 150_000_000L;
    private static final long FORGET_NANOS = 300_000_000_000L;

    private static final float FALL = 0.6f;
    private static final float ATTACK_BOOST = 0.3f;
    private static final float OPEN_HZ = 12f;
    private static final float CLOSE_HZ = 9f;
    private static final float DAMPING = 0.8f;

    private static final int FLAP_PX = 4;
    private static final float BODY_GAIN = 1.2f;
    private static final float BODY_RISE = 0.12f;
    private static final float BODY_FALL = 0.35f;
    private static final float BODY_CLOSE = 0.1f;

    private static final float SHOW_LEVEL = 0.06f;
    private static final float HIDE_LEVEL = 0.03f;
    private static final float HEIGHT_MARGIN = 0.65f;

    private static final long HOLD_NANOS = 200_000_000L;

    private static final long PACKET_NANOS = 20_000_000L;
    private static final int SYLLABLE_PACKETS = 9;
    // peak loudness of each syllable in the menu preview, 0 is a pause
    private static final float[] PREVIEW_DB = {-20, -26, -17, -23, 0, -28, -19, -15, -24, -21, 0, 0};

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    private static final State PREVIEW = new State();
    private static long previewPacket;

    private static final class State {
        // written from SVC's audio threads
        volatile float target;
        volatile long lastAudioNanos;

        float loud = -22f, quiet = -42f;
        float level;

        float pos, vel, body;
        int height;
        long lastUpdateNanos, lastOpenNanos;
    }

    public static void feed(UUID id, short[] pcm) {
        if (id == null || pcm == null || pcm.length == 0) return;
        feed(STATES.computeIfAbsent(id, k -> new State()), decibels(pcm));
    }

    private static void feed(State s, float db) {
        long now = System.nanoTime();
        float last = now - s.lastAudioNanos > SILENCE_NANOS ? 0f : s.level;
        float open = open(s, db);
        s.level = open > last ? open : Mth.lerp(FALL, last, open);
        s.target = Math.min(1f, s.level + ATTACK_BOOST * Math.max(0f, open - last));
        s.lastAudioNanos = now;
    }

    private static float decibels(short[] pcm) {
        double sum = 0;
        for (short v : pcm) sum += (double) v * v;
        double rms = Math.sqrt(sum / pcm.length) / 32768.0;
        return (float) (20.0 * Math.log10(rms));
    }

    private static float open(State s, float db) {
        if (db <= NOISE_DB) return 0f;
        s.loud = Mth.lerp(db > s.loud ? ADAPT_FAST : ADAPT_SLOW, s.loud, db);
        s.loud = Mth.clamp(s.loud, MIN_LOUD_DB, MAX_LOUD_DB);
        s.quiet = Mth.lerp(db < s.quiet ? ADAPT_FAST : ADAPT_SLOW, s.quiet, db);
        s.quiet = Mth.clamp(s.quiet, NOISE_DB, s.loud - MIN_RANGE_DB);
        float open = Mth.clamp((db - s.quiet) / (s.loud + HEADROOM_DB - s.quiet), 0f, 1f);
        return open * open * (3f - 2f * open);
    }

    public static int height(UUID id, int stretch) {
        State s = STATES.get(id);
        return s == null ? 0 : height(s, stretch);
    }

    public static int previewHeight(int stretch) {
        long packet = System.nanoTime() / PACKET_NANOS;
        if (Math.abs(packet - previewPacket) > 10) previewPacket = packet - 1;
        while (previewPacket < packet) feed(PREVIEW, previewDb(++previewPacket));
        return height(PREVIEW, stretch);
    }

    private static float previewDb(long packet) {
        int i = (int) Math.floorMod(packet, (long) PREVIEW_DB.length * SYLLABLE_PACKETS);
        float peak = PREVIEW_DB[i / SYLLABLE_PACKETS];
        if (peak == 0) return NOISE_DB;
        float t = (i % SYLLABLE_PACKETS + 0.5f) / SYLLABLE_PACKETS;
        return Mth.lerp(Mth.sin(t * Mth.PI), peak - 24f, peak);
    }

    private static int height(State s, int stretch) {
        float level = update(s);
        int flap = Math.min(stretch - 1, FLAP_PX);
        float body = Math.min(1f, s.body * BODY_GAIN) * (stretch - 1 - flap);
        float h = 1 + body + level * flap;
        boolean open = level >= HIDE_LEVEL || body >= 0.5f;
        if (open) s.lastOpenNanos = s.lastUpdateNanos;
        if (s.height == 0 && level < SHOW_LEVEL) return 0;
        if (!open) s.height = s.lastUpdateNanos - s.lastOpenNanos > HOLD_NANOS ? 0 : 1;
        else if (s.height == 0 || Math.abs(h - s.height) > HEIGHT_MARGIN) s.height = Math.round(h);
        return s.height;
    }

    private static float update(State s) {
        long now = System.nanoTime();
        if (now - s.lastAudioNanos > SILENCE_NANOS) s.target = 0f;

        float dt = s.lastUpdateNanos == 0 ? 0f : (now - s.lastUpdateNanos) / 1e9f;
        s.lastUpdateNanos = now;
        dt = Math.min(dt, 0.1f);

        float target = s.target;
        float time = target < HIDE_LEVEL ? BODY_CLOSE : target > s.body ? BODY_RISE : BODY_FALL;
        s.body += (target - s.body) * (1f - (float) Math.exp(-dt / time));
        // fixed substeps keep the spring stable at low frame rates
        while (dt > 0f) {
            float step = Math.min(dt, 1f / 240f);
            float omega = Mth.TWO_PI * (target > s.pos ? OPEN_HZ : CLOSE_HZ);
            s.vel += omega * (omega * (target - s.pos) - 2f * DAMPING * s.vel) * step;
            s.pos += s.vel * step;
            if (s.pos < 0f) { s.pos = 0f; s.vel = Math.max(s.vel, 0f); }
            if (s.pos > 1f) { s.pos = 1f; s.vel = Math.min(s.vel, 0f); }
            dt -= step;
        }
        return s.pos;
    }

    public static void tick() {
        long now = System.nanoTime();
        STATES.values().removeIf(s -> now - s.lastAudioNanos > FORGET_NANOS);
    }

    public static void clear() {
        STATES.clear();
    }
}
