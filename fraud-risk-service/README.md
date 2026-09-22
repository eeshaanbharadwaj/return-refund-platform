# Fraud Risk Service

`training/generate_dataset.py` creates a deterministic, synthetic bootstrap dataset for an offline return-fraud-risk model. Run it through the one-off Docker Compose tools profile:

```bash
docker compose --profile tools build fraud-risk-training
docker compose --profile tools run --rm fraud-risk-training
```

The mounted output directory receives 5,000 rows at `training/data/returns_dataset.csv`. The `fraud-risk-training` service is profile-gated, so it is excluded from a normal `docker compose up`. Its image and `tools` profile are also intended for future scripts in `training/`, such as Phase 2's `train_model.py`.

To train the Phase 2 bootstrap model after generating the dataset, run:

```bash
docker compose --profile tools run --rm fraud-risk-training python train_model.py
```

This writes `model/model_v1.joblib` and `model/model_card.md` on the host.

The CSV's `orderId`, `itemId`, `itemName`, `reason`, `requestedAt`, `stage`, `inspectionCondition`, `disposition`, `refundStatus`, and `amount` columns map directly to `backend/src/main/java/com/capsule/returnrefund/model/ReturnRequest.java`. Enum values match the Java model. `customerId`, `returnsByCustomerLast90Days`, `daysSinceDelivery`, `itemCategoryAvgAmount`, and `reasonSpecificityScore` are synthetic training/labeling features only; they do not belong to `ReturnRequest`. `is_fraud_risk` is the generated binary target.

Labels use a noisy weighted heuristic over repeat returns, amount outliers, delivery-time extremes, vague reasons, and repeated damaged/missing-parts inspections. This is useful for bootstrapping pipeline development, not for production fraud decisions or measuring real-world model performance.
