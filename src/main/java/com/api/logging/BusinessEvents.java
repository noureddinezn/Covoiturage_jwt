package com.api.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

public final class BusinessEvents {
    private static final Logger log = LoggerFactory.getLogger(BusinessEvents.class);

    private BusinessEvents() {
    }

    public static void record(String event, Long businessId, Long trajetId, int status) {
        Runnable writeEvent = () -> {
            String previousBusinessId = MDC.get("businessId");
            MDC.put("businessId", String.valueOf(businessId));
            try {
                log.info("business_event {} {} {}", keyValue("event", event),
                        keyValue("trajetId", trajetId), keyValue("httpStatus", Integer.toString(status)));
            } finally {
                if (previousBusinessId == null) {
                    MDC.remove("businessId");
                } else {
                    MDC.put("businessId", previousBusinessId);
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    writeEvent.run();
                }
            });
        } else {
            writeEvent.run();
        }
    }
}
