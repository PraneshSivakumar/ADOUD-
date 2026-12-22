package com.adoud.s3.rules;

public enum Severity {
    CRITICAL(40),
    HIGH(25),
    MEDIUM(15),
    LOW(8),
    INFORMATIONAL(0);

    private final int riskWeight;

    Severity(int riskWeight) {
        this.riskWeight = riskWeight;
    }

    public int getRiskWeight() {
        return riskWeight;
    }
}
