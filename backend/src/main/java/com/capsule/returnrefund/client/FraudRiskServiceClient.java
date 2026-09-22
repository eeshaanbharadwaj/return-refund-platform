package com.capsule.returnrefund.client;

import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.RiskBand;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/** Synchronous, fail-safe client for the fraud-risk scoring service. */
@Component
public class FraudRiskServiceClient {

    private static final Logger log = LoggerFactory.getLogger(FraudRiskServiceClient.class);

    private final RestClient restClient;
    private final ReturnRequestRepository repository;
    private final String fraudRiskServiceUrl;

    public FraudRiskServiceClient(RestClient restClient,
                                  ReturnRequestRepository repository,
                                  @Value("${services.fraud-risk.url:http://localhost:8085/score}") String fraudRiskServiceUrl) {
        this.restClient = restClient;
        this.repository = repository;
        this.fraudRiskServiceUrl = fraudRiskServiceUrl;
    }

    /**
     * Scores a return inline with its stage transition. A score must never be
     * allowed to interrupt the return workflow, so every failure is converted
     * to the explicit UNSCORED result.
     */
    public RiskAssessment score(ReturnRequest returnRequest) {
        try {
            LocalDate requestedAt = returnRequest.getRequestedAt();
            int daysSinceDelivery = requestedAt == null ? 0
                    : (int) Math.max(0, ChronoUnit.DAYS.between(requestedAt, LocalDate.now()));
            long returnsByCustomerLast90Days = returnRequest.getOrderId() == null ? 0
                    : repository.countByOrderIdAndRequestedAtAfter(returnRequest.getOrderId(), LocalDate.now().minusDays(90));

            Map<String, Object> payload = Map.ofEntries(
                    Map.entry("orderId", valueOr(returnRequest.getOrderId(), "unknown")),
                    Map.entry("itemId", valueOr(returnRequest.getItemId(), "unknown")),
                    Map.entry("itemName", valueOr(returnRequest.getItemName(), "Unknown item")),
                    Map.entry("reason", valueOr(returnRequest.getReason(), "unspecified")),
                    Map.entry("requestedAt", requestedAt != null ? requestedAt.toString() : LocalDate.now().toString()),
                    Map.entry("stage", returnRequest.getStage() != null ? returnRequest.getStage().name() : "REQUESTED"),
                    Map.entry("inspectionCondition", returnRequest.getInspectionCondition() != null ? returnRequest.getInspectionCondition().name() : "GOOD"),
                    Map.entry("disposition", returnRequest.getDisposition() != null ? returnRequest.getDisposition().name() : "RESALE"),
                    Map.entry("refundStatus", returnRequest.getRefundStatus() != null ? returnRequest.getRefundStatus().name() : "PENDING"),
                    Map.entry("amount", returnRequest.getAmount() != null && returnRequest.getAmount() > 0 ? returnRequest.getAmount() : 0.01),
                    // There is no customer identifier yet; orderId is the available stable proxy.
                    Map.entry("customerId", valueOr(returnRequest.getOrderId(), "unknown")),
                    Map.entry("returnsByCustomerLast90Days", returnsByCustomerLast90Days),
                    Map.entry("daysSinceDelivery", daysSinceDelivery),
                    Map.entry("itemCategoryAvgAmount", returnRequest.getAmount() != null && returnRequest.getAmount() > 0 ? returnRequest.getAmount() : 0.01),
                    Map.entry("reasonSpecificityScore", reasonSpecificity(returnRequest.getReason()))
            );

            FraudRiskResponse response = restClient.post()
                    .uri(fraudRiskServiceUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(FraudRiskResponse.class);

            if (response == null || response.riskBand == null) {
                throw new IllegalStateException("Fraud Risk Service returned an empty score");
            }
            return new RiskAssessment(response.riskScore, RiskBand.valueOf(response.riskBand), response.topFactors);
        } catch (Exception ex) {
            log.warn("Fraud Risk Service at {} is offline or returned error: {}. Proceeding safely.",
                    fraudRiskServiceUrl, ex.getMessage());
            return RiskAssessment.unscored();
        }
    }

    private String valueOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private double reasonSpecificity(String reason) {
        if (reason == null || reason.isBlank()) {
            return 0.0;
        }
        return Math.min(1.0, reason.trim().length() / 40.0);
    }

    /** Public value returned to the return workflow. */
    public record RiskAssessment(Double riskScore, RiskBand riskBand, List<String> riskFactors) {
        public static RiskAssessment unscored() {
            return new RiskAssessment(null, RiskBand.UNSCORED, null);
        }
    }

    /** JSON contract returned by the fraud-risk service. */
    private static class FraudRiskResponse {
        private Double riskScore;
        private String riskBand;
        private List<String> topFactors;

        public Double getRiskScore() { return riskScore; }
        public void setRiskScore(Double riskScore) { this.riskScore = riskScore; }
        public String getRiskBand() { return riskBand; }
        public void setRiskBand(String riskBand) { this.riskBand = riskBand; }
        public List<String> getTopFactors() { return topFactors; }
        public void setTopFactors(List<String> topFactors) { this.topFactors = topFactors; }
    }
}
