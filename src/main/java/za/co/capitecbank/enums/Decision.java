package za.co.capitecbank.enums;

public enum Decision {
    PASS,  // LOW  risk — transaction goes through
    FLAG,  // MEDIUM risk — held for human review
    BLOCK  // HIGH risk — blocked and alert raised immediately
}
