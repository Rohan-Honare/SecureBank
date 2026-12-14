package com.securebank.fraud;

import com.securebank.entity.AccountStatus;

import java.math.BigDecimal;
import java.time.Instant;

/** Facts about one transfer. Rules read this and never touch money. */
public record FraudContext(BigDecimal amount,
                           AccountStatus sourceStatus,
                           AccountStatus destinationStatus,
                           BigDecimal sourceBalance,
                           BigDecimal sentToday,
                           BigDecimal customDailyLimit,
                           Instant beneficiaryVerifiedAt,
                           Instant requestedAt,
                           Activity activity) {

    public interface Activity {
        long transfersBetween(Instant after, Instant until);
        long failuresSince(Instant since);
    }
}
