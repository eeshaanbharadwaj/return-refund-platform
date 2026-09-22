# How AI Helps Flag Suspicious Returns

The fraud-risk-service helps the team spot return requests that may deserve an analyst's closer look. It does not decide whether a customer gets a refund; it gives each return a risk score so an analyst can focus attention where it may be most useful. This exists because return and refund fraud is a real cost centre in e-commerce.

## The Simple Picture

```mermaid
flowchart LR
    frontend[Frontend] --> backend[Backend]
    backend --> fraud[fraud-risk-service]
    fraud --> result[Backend / Frontend]
    model[Trained model file] --> fraud
```

## How a Request Flows

1. A customer creates a return request in the application.
2. The backend asks the fraud-risk-service to assess that return.
3. The service uses its trained model to give the return a risk score.
4. The score comes back to the backend and is made available to the frontend.
5. An analyst sees a coloured risk badge and can decide whether the return needs closer review.

## How the Model Was Trained

To teach the model what suspicious patterns can look like, synthetic data was generated to mimic realistic return behaviour, such as very frequent returns, vague return reasons, and high-value refund amounts. The model learned patterns from those examples and produces a risk score, rather than a hard yes-or-no answer. A higher score is a prompt for human review, not proof of fraud.

This is a portfolio/demo project, so the model is trained on synthetic data rather than real customer data.

## What Happens If the AI Service Is Down

The system is designed to fail safe: return and refund processing continues normally if the fraud-risk-service is unavailable, simply without a risk score. A model outage should never prevent a customer from receiving a refund.

## Where to Look in the Code

| What | File path |
|---|---|
| Dataset generator | [`fraud-risk-service/training/generate_dataset.py`](../../fraud-risk-service/training/generate_dataset.py) |
| Training script | [`fraud-risk-service/training/train_model.py`](../../fraud-risk-service/training/train_model.py) |
| FastAPI fraud-risk-service | [`fraud-risk-service/app/main.py`](../../fraud-risk-service/app/main.py) |
| `FraudRiskServiceClient.java` | [`backend/src/main/java/com/capsule/returnrefund/client/FraudRiskServiceClient.java`](../../backend/src/main/java/com/capsule/returnrefund/client/FraudRiskServiceClient.java) |
| Frontend risk badge component | [`frontend/src/features/analyst/components/PendingRefundsTable.tsx`](../../frontend/src/features/analyst/components/PendingRefundsTable.tsx) |
