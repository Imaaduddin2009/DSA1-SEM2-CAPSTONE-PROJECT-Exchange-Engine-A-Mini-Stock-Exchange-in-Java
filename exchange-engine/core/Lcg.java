package core;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic pseudo-random source: seed = (a * seed + c) mod m.
 * Same seed always replays the same sequence, on any machine.
 * All arithmetic is long; the largest product is 1664525 * (2^32 - 1) < 2^53, safely exact.
 */
public final class Lcg {
    public static final long A = 1664525L;
    public static final long C = 1013904223L;
    public static final long M = 4294967296L; // 2^32

    private long seed;

    /** Seeds are normalised into [0, M), so -5 and M-5 are the same seed. */
    public Lcg(long seed) {
        this.seed = Math.floorMod(seed, M);
    }

    /** Advances the generator and returns the new seed, which is also the output. */
    public long next() {
        seed = (A * seed + C) % M;
        return seed;
    }

    /** Current state without advancing. */
    public long state() {
        return seed;
    }

    /**
     * Uniform integer in [0, bound).
     * Rejection sampling drops the top few values that would make the modulo biased.
     */
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive: " + bound);
        }
        long limit = M - (M % bound);
        long value;
        do {
            value = next();
        } while (value >= limit);
        return (int) (value % bound);
    }

    /** Uniform integer in [lowInclusive, highInclusive]. */
    public int nextInt(int lowInclusive, int highInclusive) {
        if (highInclusive < lowInclusive) {
            throw new IllegalArgumentException("high < low: " + highInclusive + " < " + lowInclusive);
        }
        return lowInclusive + nextInt(highInclusive - lowInclusive + 1);
    }

    /** Builds a replayable list of engine commands: ~70% limit, ~20% market, ~10% cancel. */
    public static List<Command> randomCommands(Lcg rng, int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        List<Command> commands = new ArrayList<>(count);
        for (int id = 1; id <= count; id++) {
            int roll = rng.nextInt(100);
            // id 1 has nothing earlier to cancel, so it can never become a CANCEL.
            if (roll >= 90 && id > 1) {
                int target = 1 + rng.nextInt(id - 1);
                commands.add(Command.cancel(target));
            } else if (roll < 70) {
                Side side = randomSide(rng);
                int price = rng.nextInt(90, 110);
                int qty = rng.nextInt(1, 20);
                commands.add(Command.limit(id, side, price, qty));
            } else {
                Side side = randomSide(rng);
                int qty = rng.nextInt(1, 20);
                commands.add(Command.market(id, side, qty));
            }
        }
        return commands;
    }

    private static Side randomSide(Lcg rng) {
        return rng.nextInt(2) == 0 ? Side.BUY : Side.SELL;
    }
}
