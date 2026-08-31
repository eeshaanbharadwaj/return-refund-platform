package com.capsule.returnrefund.config;

import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.InspectionCondition;
import com.capsule.returnrefund.model.Disposition;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;

/**
 * Seeds a couple of sample return requests when the app starts.
 *
 * With MongoDB as the sole persistence layer, the database remains available
 * across restarts and these seed values provide demo data for local testing.
 */
@Configuration
public class DataSeeder {

    @Bean
    public CommandLineRunner seedData(ReturnRequestRepository repository) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            ReturnRequest r1 = new ReturnRequest();
            r1.setOrderId("ORD-1001");
            r1.setItemId("ITEM-1");
            r1.setItemName("Wireless Headphones");
            r1.setReason("defective");
            r1.setRequestedAt(LocalDate.now().minusDays(3));
            r1.setStage(ReturnStage.RECEIVED);
            r1.setRefundStatus(RefundStatus.PENDING);
            r1.setAmount(59.99);

            // Second sample return — just requested.
            ReturnRequest r2 = new ReturnRequest();
            r2.setOrderId("ORD-1002");
            r2.setItemId("ITEM-7");
            r2.setItemName("Running Shoes");
            r2.setReason("wrong_size");
            r2.setRequestedAt(LocalDate.now().minusDays(1));
            r2.setStage(ReturnStage.REQUESTED);
            r2.setRefundStatus(RefundStatus.PENDING);
            r2.setAmount(89.00);

            // Third sample return — inspected and awaiting analyst decision.
            ReturnRequest r3 = new ReturnRequest();
            r3.setOrderId("ORD-1003");
            r3.setItemId("ITEM-12");
            r3.setItemName("Travel Backpack");
            r3.setReason("not_as_described");
            r3.setRequestedAt(LocalDate.now().minusDays(4));
            r3.setInspectedAt(LocalDate.now().minusDays(2));
            r3.setStage(ReturnStage.INSPECTED);
            r3.setInspectionCondition(InspectionCondition.GOOD);
            r3.setDisposition(Disposition.RESALE);
            r3.setRefundStatus(RefundStatus.PENDING);
            r3.setAmount(129.00);

            repository.save(r1);
            repository.save(r2);
            repository.save(r3);
        };
    }
}
