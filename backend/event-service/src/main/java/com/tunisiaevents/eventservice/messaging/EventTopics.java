package com.tunisiaevents.eventservice.messaging;

public final class EventTopics {

    public static final String EVENT_APPROVED  = "event.approved";
    public static final String EVENT_REJECTED  = "event.rejected";
    public static final String EVENT_UPDATED   = "event.updated";
    public static final String EVENT_CANCELLED = "event.cancelled";
    public static final String REGISTRATION_CONFIRMED = "registration.confirmed";
    public static final String REGISTRATION_CANCELLED = "registration.cancelled";
    private EventTopics() {}
}