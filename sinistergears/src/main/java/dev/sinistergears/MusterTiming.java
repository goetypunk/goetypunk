package dev.sinistergears;

/** One schedule for both colours. Times are relative to the start of the
 * muster, not to the client-side appearance of the individual entity. */
public final class MusterTiming {
    public static final int LOCK=22, FINISH=28, DURATION=64;
    private MusterTiming() {}
    public static int delay(int square) {
        int f=Chess.file(square), wing=Math.min(f,7-f), rank=Chess.rank(square);
        // d/e, c/f, b/g, a/h for pawns, then both back ranks in reverse.
        return rank==1 || rank==6 ? 4*(3-wing) : 18+5*wing;
    }
}
