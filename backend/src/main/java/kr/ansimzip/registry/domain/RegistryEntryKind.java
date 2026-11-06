package kr.ansimzip.registry.domain;

import kr.ansimzip.registry.parser.RestrictionType;

/** API.md 6장 {@code registry_entry.kind}. 근저당 + {@link RestrictionType} 네 가지. */
public enum RegistryEntryKind {
    MORTGAGE,
    SEIZURE,
    PROVISIONAL_SEIZURE,
    AUCTION,
    LEASEHOLD_REGISTRATION;

    public static RegistryEntryKind of(RestrictionType type) {
        return valueOf(type.name());
    }

    public RestrictionType restrictionType() {
        return this == MORTGAGE ? null : RestrictionType.valueOf(name());
    }
}
