package com.finance.view.component.stick;

public final class TdSequentialCalculator {
    private static final int SETUP_LENGTH = 9;
    private static final int COUNTDOWN_LENGTH = 13;

    private TdSequentialCalculator() {
    }

    public static Result calculate(float[] closes, float[] highs, float[] lows,
                                   int visibleCount) {
        if (closes == null || highs == null || lows == null
                || closes.length != highs.length || closes.length != lows.length) {
            throw new IllegalArgumentException("TD Sequential price arrays must have equal lengths");
        }
        int historyCount = closes.length;
        int resultCount = Math.min(Math.max(0, visibleCount), historyCount);
        int[] setupCounts = new int[resultCount];
        int[] countdownCounts = new int[resultCount];

        int setupDirection = 0;
        int setupRun = 0;
        int countdownDirection = 0;
        int countdownCount = 0;

        // Chart data is newest-first; process it oldest-first for sequential counts.
        for (int i = historyCount - 1; i >= 0; i--) {
            if (i + 4 >= historyCount) {
                setupDirection = 0;
                setupRun = 0;
            } else {
                int direction = closes[i] > closes[i + 4] ? 1
                        : closes[i] < closes[i + 4] ? -1 : 0;
                if (direction == 0) {
                    setupDirection = 0;
                    setupRun = 0;
                } else if (direction != setupDirection) {
                    setupDirection = direction;
                    setupRun = 1;
                } else {
                    setupRun++;
                }

                if (i < resultCount && setupRun > 0 && setupRun <= SETUP_LENGTH) {
                    setupCounts[i] = setupDirection * setupRun;
                }
                if (setupRun == SETUP_LENGTH) {
                    countdownDirection = setupDirection;
                    countdownCount = 0;
                }
            }

            if (countdownDirection != 0) {
                boolean qualifies = i + 2 < historyCount && (countdownDirection > 0
                        ? closes[i] >= highs[i + 2]
                        : closes[i] <= lows[i + 2]);
                if (qualifies) {
                    countdownCount++;
                    if (i < resultCount) {
                        countdownCounts[i] = countdownDirection * countdownCount;
                    }
                    if (countdownCount == COUNTDOWN_LENGTH) {
                        countdownDirection = 0;
                        countdownCount = 0;
                    }
                }
            }
        }
        return new Result(setupCounts, countdownCounts);
    }

    public static final class Result {
        public final int[] setupCounts;
        public final int[] countdownCounts;

        private Result(int[] setupCounts, int[] countdownCounts) {
            this.setupCounts = setupCounts;
            this.countdownCounts = countdownCounts;
        }
    }
}
