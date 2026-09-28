# AI/ML Concepts & Interview Q&A Guide
**Project: CAP-19 Return/Refund Platform · Module: fraud-risk-service (XGBoost)**

---

## 5. What is Feature Engineering?

Raw data alone is not always immediately useful to a machine learning model. **Feature Engineering** is the process of transforming raw attributes into smarter, mathematically meaningful features that highlight fraud signals.

### Example:

* **Raw Data:**
  ```text
  Amount = ₹1,000
  Category Average = ₹200
  ```

* **Engineered Feature (Relative Ratio):**
  $$\text{Amount Ratio} = \frac{\text{Amount}}{\text{Category Avg}} = \frac{1000}{200} = 5\times$$

* **What the Model Learns:**
  > *"This returned item is 5× more expensive than typical returns in this category — higher risk."*

> [!NOTE]
> **Feature Engineering** is one of the most critical steps in machine learning. It converts domain knowledge into numerical patterns algorithms can leverage.

---

## 6. What is Training?

**Training** is the automated process of teaching the model to recognize patterns from historical data.

* **Dataset Observed:** 5,000 return records.
* **Learned Patterns:**
  ```text
  High Return Amount + High Frequency of Past Returns + Return Within 1–2 Days of Delivery
  = High Probability of Fraud
  ```
The algorithm adjusts its decision boundaries automatically based on mathematical optimization, rather than relying on hardcoded `if/else` rules.

---

## 7. What is Train / Test Split?

To evaluate real-world generalization, data is divided using an **80/20 Train/Test Split**:

| Dataset Split | Percentage | Record Count | Purpose |
|---|---|---|---|
| **Training Data** | 80% | 4,000 records | Used by the algorithm to learn feature weights and tree splits |
| **Testing Data** | 20% | 1,000 records | Held-out unseen data used to objectively evaluate accuracy & recall |

### Why is this needed?
To ensure the model has **generalized** rather than memorized the data (**overfitting**), proving it performs reliably on new, unseen customer returns.

---

## 8. What is XGBoost?

**XGBoost** stands for **eXtreme Gradient Boosting**. It is the production machine learning algorithm powering `fraud-risk-service`.

* **Industry Adoption:** Widely standard in banking, fintech, insurance fraud detection, and competitive data science (Kaggle).
* **Architecture:** An ensemble technique that sequentially builds decision trees, where each subsequent tree corrects the residual errors of the previous ones.

---

## 9. How Does XGBoost Work?

Rather than relying on one giant decision tree, XGBoost builds an ensemble of smaller trees where each tree tests specific thresholds:

* **Tree 1 asks:** `Amount > 500?`
* **Tree 2 asks:** `Returns in last 90 days > 5?`
* **Tree 3 asks:** `DaysSinceDelivery < 2?`

Each tree outputs a small score. The model combines the weighted votes across all **250 trees** to calculate the final risk output:

```text
Final Risk Score = 81.4 / 100 → HIGH Risk
```

---

## 10. What Do These Hyperparameters Mean?

| Parameter | Configured Value | Explanation & Purpose |
|---|---|---|
| **`n_estimators`** | `250` | **Number of Trees:** 250 sequential decision trees vote together. More trees enable deeper learning up to the point of convergence. |
| **`max_depth`** | `3` | **Tree Depth:** Each tree is restricted to at most 3 levels of questions (shallow trees). Prevents overfitting and keeps predictions simple and fast. |
| **`learning_rate`** | `0.05` | **Shrinkage Factor:** Scales the contribution of each new tree by 5%. Slower, conservative learning produces more stable models and prevents overshooting. |

### Decision Depth Illustration (`max_depth = 3`):
```text
Amount > 500?
├── YES
│   └── Returns > 5?
│       ├── YES → High Risk Weight
│       └── NO  → Moderate Risk Weight
└── NO  → Low Risk Weight
```

---

## 11. What Happens During Prediction?

When a customer submits a return request:

1. **Input Parameters Collected:**
   ```text
   Amount             : ₹420
   Returns in 90 Days : 9
   Days Since Delivery: 1
   Reason             : Vague / Other
   Condition          : Damaged
   ```
2. **Payload Dispatched:** Backend sends HTTP `POST` to `fraud-risk-service:8085/score`.
3. **Inference Execution:** Feature engineering runs, and XGBoost calculates:
   ```text
   Risk Score = 81.4 (out of 100)
   ```
4. **Band Classification:** Converted to **`HIGH Risk`** (`score >= 70`).

---

## 12. What Are Top Factors (Explainability / XAI)?

Business analysts and warehouse managers do not trust "black-box" predictions. The service returns the top contributing factors alongside the numeric score:

### API Response Payload:
```json
{
  "riskScore": 81.4,
  "riskBand": "HIGH",
  "topFactors": [
    "amount vs category avg",
    "high return frequency",
    "extreme timing"
  ]
}
```

### Explanation for Business Analysts:
1. **Amount vs Category Avg:** Item price is significantly higher than category normal.
2. **High Return Frequency:** Customer has 9 return requests in the past 90 days.
3. **Extreme Timing:** Return requested within 24 hours of delivery.

---

## 13. What is Recall & Why is it Prioritized?

**Recall** measures the percentage of actual fraud cases successfully identified by the model.

$$\text{Recall} = \frac{\text{True Positives (Correctly Flagged Frauds)}}{\text{Total Actual Frauds}}$$

### Practical Example:
* Suppose there are **100 actual fraudulent returns**.
* The model detects **95 of them** (5 slip through).
* **Recall = 95%**.

> [!IMPORTANT]
> **Why High Recall in Fraud Detection?**  
> Missing an actual fraud case costs direct financial loss to the business. Flagging a safe return merely routes it for quick analyst verification. Therefore, **high recall is strictly preferred over high precision in fraud detection.**

---

## 14. Why Not Auto-Reject Refunds?

The platform intentionally does **NOT** auto-reject customer refunds.

* A **`HIGH Risk`** prediction means: **"Flag for manual analyst investigation."**
* It does **NOT** mean: *"Automatically decline the customer."*
* A human operations analyst reviews the evidence and makes the final approval or rejection.

> [!TIP]
> This pattern represents **Human-in-the-Loop (Responsible AI)**, preventing false rejections from damaging customer trust.

---

## 15. What Happens if the AI Service Fails?

The architecture incorporates strict **fail-safe graceful degradation**:

```text
fraud-risk-service is DOWN
          │
          ▼
Backend FraudRiskServiceClient catches exception
          │
          ▼
Fallback: assigns riskBand = "UNSCORED" (score = -1)
          │
          ▼
Return request saves & lifecycle continues uninterrupted
```

* No customer returns are blocked.
* No refunds are halted.
* The outage is tracked as a **P2 (High)** incident in ServiceNow (rather than P1) because business continuity remains intact.

---

## End-to-End System Flow

```mermaid
flowchart TD
    A[Customer Submits Return] --> B[Spring Boot Backend API]
    B --> C[HTTP POST /score\nfraud-risk-service:8085]
    C --> D[Feature Engineering\nCalculates Ratios & Aggregates]
    D --> E[XGBoost Model\n250 Decision Trees]
    E --> F[Risk Score: 0 to 100]
    F --> G{Threshold Evaluation}
    G -->|< 30| H[LOW Risk]
    G -->|30 to 69| I[MEDIUM Risk]
    G -->|>= 70| J[HIGH Risk]
    H & I & J --> K[Operations & Analyst Dashboard]

    classDef proc fill:#eff6ff,stroke:#3b82f6,color:#1e3a8a;
    classDef high fill:#fef2f2,stroke:#ef4444,color:#7f1d1d;
    classDef med fill:#fffbeb,stroke:#f59e0b,color:#78350f;
    classDef low fill:#f0fdf4,stroke:#22c55e,color:#14532d;

    class A,B,C,D,E,F proc;
    class H low;
    class I med;
    class J high;
    class K proc;
```

---

## 30-Second Interview Elevator Pitch

> *"We implemented a fraud-risk-service using XGBoost, trained on 5,000 synthetic return records with an 80/20 train-test split. The model evaluates key features including return amount relative to category averages, customer return frequency over 90 days, delivery-to-return timing, item condition, and reason specificity.*
>
> *It outputs a risk score from 0 to 100 mapped to LOW, MEDIUM, or HIGH risk bands, along with top contributing factors for explainability. We optimized specifically for high recall so potential fraudulent patterns are not missed. Importantly, the model acts as a decision-support tool for analysts rather than an auto-rejection engine, backed by a fail-safe fallback that allows return processing to proceed smoothly even if the scoring service is unavailable."*
