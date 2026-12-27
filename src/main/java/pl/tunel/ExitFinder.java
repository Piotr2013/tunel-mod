package pl.tunel;

/** Dostaje po kolei przekroje i szuka poczatku skaly oraz wyjscia po drugiej stronie. */
public final class ExitFinder {
    public enum Result { SEARCHING, FOUND, NO_MOUNTAIN, TOO_LONG }

    static final int MAX_APPROACH = 32;
    static final int EXIT_RUN = 3;

    private final int maxLength;
    private int index;
    private int entry = -1;
    private int openRun;
    private int length;

    public ExitFinder(int maxLength) {
        this.maxLength = maxLength;
    }

    /** open = caly przekroj wolny, sky = nad przekrojem niebo (jaskinia nie jest wyjsciem). */
    public Result accept(boolean open, boolean sky) {
        int d = index++;
        if (entry < 0) {
            if (open) {
                return d + 1 >= MAX_APPROACH ? Result.NO_MOUNTAIN : Result.SEARCHING;
            }
            entry = d;
        }
        openRun = open && sky ? openRun + 1 : 0;
        if (openRun == EXIT_RUN) {
            length = d - EXIT_RUN + 1 - entry;
            return length > maxLength ? Result.TOO_LONG : Result.FOUND;
        }
        return d - entry + 1 >= maxLength + EXIT_RUN ? Result.TOO_LONG : Result.SEARCHING;
    }

    public int index() { return index; }
    public int entry() { return entry; }
    public int length() { return length; }
}
