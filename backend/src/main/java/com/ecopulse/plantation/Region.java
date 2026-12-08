package com.ecopulse.plantation;

/** docs/api-contract.md, Plantation advisor: {@code region}, with the label P1 returns. */
public enum Region {
    POTOHAR("Potohar (Islamabad, Rawalpindi)"),
    PUNJAB_PLAINS("Punjab Plains (Lahore, Faisalabad)"),
    SINDH("Sindh (Karachi, Hyderabad)"),
    KPK("Khyber Pakhtunkhwa"),
    BALOCHISTAN("Balochistan"),
    NORTHERN("Northern Areas");

    private final String label;

    Region(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
