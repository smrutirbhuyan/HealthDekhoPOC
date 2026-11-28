package com.healthdekho.insurance.product.entity;


public enum PremiumFrequency {
    MONTHLY(1),
    QUARTERLY(3),
    HALF_YEARLY(6),
    YEARLY(12);

    private final int intervalMonths;

    PremiumFrequency(int intervalMonths) {
        this.intervalMonths = intervalMonths;
    }

    public int intervalMonths() {
        return intervalMonths;
    }
}