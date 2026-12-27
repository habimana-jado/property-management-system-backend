package rw.afriteck.pms.subscription.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code pms.subscription}. */
@Getter
@Setter
@ConfigurationProperties(prefix = "pms.subscription")
public class SubscriptionProperties {

    /** Code of the plan a new hotel starts its trial on. */
    private String defaultPlan = "STANDARD";
    /** Days after the end of the trial or paid period during which everything still works (with warnings). */
    private int graceDays = 3;
    /** Days after the grace period during which people can look but not change anything. After that: payment page only. */
    private int readOnlyDays = 14;
    /** Where customers pay: shown on the subscription page. PLACEHOLDERS until the operator supplies the real details. */
    private String payNumber = "";
    private String payName = "";
    /** Free text shown under the payment details. */
    private String payNote = "";
    /** The reference customers put on their payment is this prefix plus the hotel code, for example PMS-LKS. */
    private String payReferencePrefix = "PMS";
}
