package com.capsule.returnrefund.config;

import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;

/**
 * Seeds a couple of sample return requests when the app starts.
 *
 * Because H2 is in-memory, the database is empty on every restart. This gives
 * you data to show in the demo immediately (GET /api/returns will not be empty).
 * A CommandLineRunner bean simply runs once after startup.
 */
@Configuration
public class DataSeeder {

    @Bean
    public CommandLineRunner seedData(ReturnRequestRepository repository) {
        return args -> {
            // First sample return — already received at the warehouse.
            ReturnRequest r1 = new ReturnRequest();
            r1.setOrderId("ORD-1001");
            r1.setItemId("ITEM-1");
            r1.setItemName("Wireless Headphones");
            r1.setReason("defective");
            r1.setRequestedAt(LocalDate.now().minusDays(3));
            r1.setStage(ReturnStage.RECEIVED);
            r1.setAmount(59.99);

            // Second sample return — just requested.
            ReturnRequest r2 = new ReturnRequest();
            r2.setOrderId("ORD-1002");
            r2.setItemId("ITEM-7");
            r2.setItemName("Running Shoes");
            r2.setReason("wrong_size");
            r2.setRequestedAt(LocalDate.now().minusDays(1));
            r2.setStage(ReturnStage.REQUESTED);
            r2.setAmount(89.00);

            repository.save(r1);
            repository.save(r2);
        };
    }
}
