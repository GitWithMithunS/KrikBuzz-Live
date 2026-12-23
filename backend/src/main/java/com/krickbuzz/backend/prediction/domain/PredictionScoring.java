package com.krickbuzz.backend.prediction.domain;

/** Pure bucket and adjacent-bucket scoring rules. */
public final class PredictionScoring {
    private PredictionScoring() {}

    /** Maps authoritative over runs to one of the three approved buckets. */
    public static String bucketFor(int runs) {
        if (runs < 0) throw new IllegalArgumentException("Over runs cannot be negative");
        return runs <= 5 ? "0-5" : runs <= 10 ? "6-10" : "11+";
    }

    /** Awards 10 exact, 3 adjacent, or 0 otherwise. */
    public static int points(String predicted, String actual) {
        int difference = Math.abs(index(predicted) - index(actual));
        return difference == 0 ? 10 : difference == 1 ? 3 : 0;
    }

    /** Accepts only the three public bucket labels. */
    public static boolean allowed(String bucket) {
        return "0-5".equals(bucket) || "6-10".equals(bucket) || "11+".equals(bucket);
    }

    /** Converts an approved bucket to its ordered position. */
    private static int index(String bucket) {
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> throw new IllegalArgumentException("Invalid prediction bucket");
        };
    }
}
