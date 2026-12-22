package com.dcardenasl.apireference.user;

/** The optional filters of {@code listUsers} (Annex A.6); a null field does not filter. */
public record UserFilter(Role role, Boolean active) {}
