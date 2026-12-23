package com.krickbuzz.backend.match.domain;

public final class InningsRules {
    private InningsRules() {}

    /** Alternates T20 and ODI cycles under the stable demo match. */
    public static String format(int cycle) { return cycle % 2 == 1 ? "T20" : "ODI"; }

    /** Returns the legal-ball cap for a supported format. */
    public static int maxLegalBalls(String format) {
        return switch (format) {
            case "T20" -> 120;
            case "ODI" -> 300;
            default -> throw new IllegalArgumentException("Unsupported format: " + format);
        };
    }

    /** Detects all-out, over-cap, or a successful chase. */
    public static boolean ended(String format, int inningsNumber, Scoring.Score score, int firstInningsRuns) {
        return score.wickets() >= 10 || score.legalBalls() >= maxLegalBalls(format)
                || inningsNumber == 2 && score.runs() > firstInningsRuns;
    }

    /** Names the winning team or a tie from final scores. */
    public static String result(int firstInningsRuns, int secondInningsRuns, String firstTeam, String secondTeam) {
        if (secondInningsRuns > firstInningsRuns) return secondTeam + " won";
        if (secondInningsRuns < firstInningsRuns) return firstTeam + " won";
        return "Tie";
    }
}
