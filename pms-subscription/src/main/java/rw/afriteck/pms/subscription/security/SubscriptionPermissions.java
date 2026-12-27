package rw.afriteck.pms.subscription.security;

public final class SubscriptionPermissions {
    private SubscriptionPermissions() {}

    public static final class Code {
        private Code() {}
        public static final String VIEW = "SUBSCRIPTION_VIEW";
    }

    public static final class Has {
        private Has() {}
        public static final String VIEW = "hasAuthority('" + Code.VIEW + "')";
    }
}
