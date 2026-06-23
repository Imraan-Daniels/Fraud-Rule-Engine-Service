package za.co.capitecbank.enums;

public enum RiskLevel {
    LOW,    // score  0 – 50  → PASS
    MEDIUM, // score 51 – 89  → FLAG
    HIGH    // score 90 – 170 → BLOCK
}
