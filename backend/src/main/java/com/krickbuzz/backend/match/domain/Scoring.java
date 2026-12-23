package com.krickbuzz.backend.match.domain;

/** Pure scoring rules shared by the simulator and persistence service. */
public final class Scoring {
    private Scoring() {}

    public record Delivery(int batterRuns, int wide, int noBall, int bye, int legBye,
                           int penalty, String wicketKind) {
        public Delivery {
            if (batterRuns < 0 || wide < 0 || noBall < 0 || bye < 0 || legBye < 0 || penalty < 0)
                throw new IllegalArgumentException("Runs cannot be negative");
            if (wide > 0 && noBall > 0) throw new IllegalArgumentException("Wide and no-ball cannot combine");
            if (wide > 0 && (batterRuns > 0 || bye > 0 || legBye > 0))
                throw new IllegalArgumentException("Wide runs cannot also be batter runs, byes or leg-byes");
            if (bye > 0 && legBye > 0) throw new IllegalArgumentException("Byes and leg-byes cannot combine");
            if (noBall > 0 && ("BOWLED".equals(wicketKind) || "CAUGHT".equals(wicketKind)
                    || "LBW".equals(wicketKind) || "STUMPED".equals(wicketKind)))
                throw new IllegalArgumentException("Bowler-credited wicket on a no-ball");
            if (wide > 0 && ("BOWLED".equals(wicketKind) || "CAUGHT".equals(wicketKind)
                    || "LBW".equals(wicketKind)))
                throw new IllegalArgumentException("Invalid wicket on a wide");
        }
        /** Wides and no-balls do not advance the legal-ball count. */
        public boolean legal() { return wide == 0 && noBall == 0; }
        /** Reports whether any dismissal occurred. */
        public boolean wicket() { return wicketKind != null; }
        /** Adds all batter and extra runs. */
        public int total() { return batterRuns + wide + noBall + bye + legBye + penalty; }
        /** Returns runs that swap strike on an odd count. */
        public int runningRuns() { return batterRuns + bye + legBye; }
        /** Returns runs charged to the bowler. */
        public int bowlerConceded() { return batterRuns + wide + noBall + penalty; }
        /** Counts only dismissal types credited to the bowler. */
        public boolean bowlerWicket() {
            return wicket() && (wicketKind.equals("BOWLED") || wicketKind.equals("CAUGHT")
                    || wicketKind.equals("LBW") || wicketKind.equals("STUMPED"));
        }
    }

    public record Score(int runs, int wickets, int legalBalls) {
        /** Applies one delivery to an immutable score snapshot. */
        public Score apply(Delivery ball) {
            return new Score(runs + ball.total(), wickets + (ball.wicket() ? 1 : 0),
                    legalBalls + (ball.legal() ? 1 : 0));
        }
        /** Returns the zero-based over containing the next ball. */
        public int over() { return legalBalls / 6; }
        /** Returns the next legal-ball position within the over. */
        public int nextBall() { return legalBalls % 6 + 1; }
        public String overs() { return over() + "." + legalBalls % 6; }
    }
}
