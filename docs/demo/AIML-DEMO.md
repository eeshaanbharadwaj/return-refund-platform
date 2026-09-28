# AI/ML Module — AIML-DEMO

> **Service:** `fraud-risk-service` | **Goal:** Score every return request for fraud risk

---

## What It Does

Scores each return **0–100** so analysts review only high-risk cases — not every return manually.

---

## Model at a Glance

| | |
|---|---|
| **Algorithm** | XGBoost (250 trees, depth 3, lr 0.05) |
| **Dataset** | 5,000 synthetic return records |
| **Training split** | 80% train / 20% test |
| **Output** | Risk score + LOW / MEDIUM / HIGH band + top 3 factors |

**Inputs the model uses:**
`amount` · `returnsByCustomerLast90Days` · `daysSinceDelivery` · `reasonSpecificityScore` · `inspectionCondition` · `itemCategoryAvgAmount`

---

## Workflow

```mermaid
flowchart LR
    A[Customer Files Return] --> B[Backend]
    B --> C[fraud-risk-service /score]
    C --> D[Feature Engineering]
    D --> E[XGBoost Model]
    E --> F[Score + Band + Factors]
    F --> G[Analyst Dashboard Badge]
```

> If the service is down → returns process normally, no score, no blocked refund.

---

## Example

**Input →** Amount: 420 | Returns last 90 days: 9 | Days since delivery: 1 | Reason vague | Condition: DAMAGED

**Output →**
```json
{ "riskScore": 81.4, "riskBand": "HIGH", "topFactors": ["amount vs category avg", "high return frequency", "extreme timing"] }
```

---

## Performance

Tuned for **high Recall** — better to flag too many than miss real fraud. Metrics saved to `model/model_card.md` on every retrain.

---

## Business Value

| Who | Benefit |
|---|---|
| Analysts | Focus only on flagged cases |
| Finance | Catch suspicious refunds early |
| Developers | REST API — plug in anywhere |

---

## 60-Second Demo Script

**[0:00]** *"Return fraud costs money. This model scores every return the moment it's filed — no manual review needed for safe cases."*

**[0:15]** *"We trained XGBoost on 5,000 synthetic returns. Six inputs go in — amount, frequency, timing, category price, reason vagueness, item condition. Out comes a 0–100 score and a risk band."*

**[0:40]** *"Analysts see a colour badge — HIGH means investigate, LOW means approve. The model is a triage tool, not the decision-maker. If it goes down, refunds still process normally."*

---

*Full technical reference → [HOW-AI-WORKS.md](../ai-ml/HOW-AI-WORKS.md)*
