package com.tigtech.misslaura.catalog.domain;

/** Owned by catalog: scheduling implements it with the business-level defaults of the booking rules. */
public interface BusinessRulesSource {

    /** Complete defaults (every field except the default service is set). */
    RuleSet businessRules();
}
