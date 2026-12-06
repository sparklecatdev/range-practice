package dev.range.practice;

final class UiMotion {
    private float from;
    private float to;
    private long start;
    private long duration;

    UiMotion(float value) {
        jump(value);
    }

    void jump(float value) {
        from = to = value;
        duration = 0;
    }

    void retarget(float value, long now, int milliseconds) {
        if (to == value) return;
        from = value(now);
        to = value;
        start = now;
        duration = milliseconds * 1_000_000L;
    }

    float value(long now) {
        if (duration == 0 || now - start >= duration) return to;
        float remaining = 1f - Math.max(0f, (now - start) / (float) duration);
        return to + (from - to) * remaining * remaining * remaining;
    }
}
