package pad7;

// Per-document state. Player properties are seconds, Android result extras are ms.
public final class Progress {
    public int position = -1, duration = -1;
    public static int millis(Double seconds) {
        if (seconds == null || !Double.isFinite(seconds) || seconds < 0) return -1;
        return (int)Math.min(Integer.MAX_VALUE, Math.round(seconds * 1000));
    }
    public static int incoming(Object value) {
        if (!(value instanceof Number)) return -1;
        long ms = ((Number)value).longValue();
        return ms >= 0 && ms <= Integer.MAX_VALUE ? (int)ms : -1;
    }
    public synchronized void record(Double time, Double length, boolean closing) {
        int now = millis(time), total = millis(length);
        if (total > 0) duration = total;
        // Allow backwards seeks during playback. Ignore zero resets during teardown.
        if (now >= 0 && !(closing && now == 0 && position > 0))
            position = duration > 0 ? Math.min(duration, now) : now;
    }
}
