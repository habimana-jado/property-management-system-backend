package rw.afriteck.pms.subscription.service;

import java.math.BigDecimal;
import java.util.UUID;

public record PlanView(UUID id, String code, String name, BigDecimal monthlyPrice, String currency, int trialDays, boolean active) {}
