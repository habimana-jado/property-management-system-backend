package rw.afriteck.pms.web.subscription;

/** The strip shown on every page while the subscription needs attention. level = info | warning | danger. */
public record SubscriptionBanner(String level, String key, long days, String date, boolean canOpen) {}
