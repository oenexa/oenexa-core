package org.oenexa.common.constant;

public enum AmlPatternType {
    STRUCTURING("Structuring - Multiple transactions just below regulatory reporting thresholds"),
    LAYERING("Layering - Rapid succession of cross-account transfers to obscure origin"),
    SMURFING("Smurfing - Multiple small deposits aggregated from disparate sources"),
    RAPID_MOVEMENT("Rapid Movement - Inflow followed by immediate withdrawal"),
    UNUSUAL_VOLUME("Unusual Volume - Turnover exceeding account historical baseline"),
    SANCTION_MATCH("Sanctions Match - Direct or indirect hit against OFAC/UN/EU lists"),
    PEP_MATCH("PEP Match - Match against Politically Exposed Persons registry"),
    CIRCULAR_FLOW("Circular Flow - Rapid round-tripping of funds back to originator"),
    DORMANT_SPIKE("Dormant Spike - High-value velocity surge on historically dormant account");

    private final String description;

    AmlPatternType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
