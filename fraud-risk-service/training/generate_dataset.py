"""Create a synthetic, bootstrap fraud-risk training dataset for returns.

The ReturnRequest-shaped columns deliberately use the same names and enum
values as the Java service.  The remaining columns exist only to train and
label an offline fraud-risk model; they are not fields on ReturnRequest.
"""

from __future__ import annotations

from pathlib import Path

import numpy as np
import pandas as pd
from faker import Faker


RECORD_COUNT = 5_000
SEED = 20260922
OUTPUT_PATH = Path(__file__).parent / "data" / "returns_dataset.csv"

CATEGORIES = {
    "electronics": ("Wireless Headphones", 89.0, 0.26),
    "home": ("Ceramic Cookware Set", 64.0, 0.22),
    "apparel": ("Everyday Running Jacket", 48.0, 0.30),
    "beauty": ("Skin Care Starter Kit", 36.0, 0.20),
    "sports": ("Yoga Mat", 42.0, 0.24),
    "toys": ("Building Block Set", 31.0, 0.25),
}
REASONS = {
    "defective": ("The {item} stopped working after two uses.", 0.90),
    "wrong_item": ("Received {item}, but the order was for a different item.", 0.84),
    "not_as_described": ("The {item} differs from the listed size and material details.", 0.78),
    "damaged_in_transit": ("The {item} arrived with visible damage to the outer casing.", 0.88),
    "size_or_fit": ("The {item} does not fit as expected.", 0.60),
    "changed_mind": ("No longer needed.", 0.43),
    "other": ("Something is wrong with it.", 0.16),
}


def clipped_normal(rng: np.random.Generator, mean: float, scale: float, low: float, high: float) -> float:
    """Return a normally distributed value limited to plausible bounds."""
    return float(np.clip(rng.normal(mean, scale), low, high))


def make_dataset(record_count: int = RECORD_COUNT, seed: int = SEED) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    fake = Faker()
    fake.seed_instance(seed)
    category_names = list(CATEGORIES)
    reason_names = list(REASONS)

    # Reusing customers lets repeat-return and repeat-condition patterns emerge.
    customer_count = 1_100
    customer_ids = [f"CUST-{number:05d}" for number in range(1, customer_count + 1)]
    frequent_customers = set(rng.choice(customer_ids, size=120, replace=False))
    customer_issue_history = {customer_id: [] for customer_id in customer_ids}
    rows: list[dict[str, object]] = []

    # Generate in chronological order so a customer's prior inspection history
    # is meaningful. The final output is shuffled to avoid an artificial order.
    start_date = pd.Timestamp("2025-09-22")
    event_dates = sorted(start_date + pd.Timedelta(days=int(day)) for day in rng.integers(0, 366, record_count))

    for index, requested_at in enumerate(event_dates, start=1):
        customer_id = str(rng.choice(customer_ids))
        is_frequent = customer_id in frequent_customers
        returns_last_90 = int(
            min(
                18,
                rng.poisson(5.0 if is_frequent else 1.15)
                + (1 if is_frequent and rng.random() < 0.55 else 0),
            )
        )

        category = str(rng.choice(category_names))
        item_base, category_average, amount_variability = CATEGORIES[category]
        # A minority of returns have unusually expensive claimed refund amounts.
        price_multiplier = rng.lognormal(mean=0.0, sigma=amount_variability)
        if rng.random() < (0.12 if is_frequent else 0.045):
            price_multiplier *= rng.uniform(1.65, 3.4)
        amount = round(float(np.clip(category_average * price_multiplier, 5.0, 1_500.0)), 2)

        reason_key = str(rng.choice(reason_names, p=[0.16, 0.10, 0.19, 0.16, 0.18, 0.13, 0.08]))
        reason_template, base_specificity = REASONS[reason_key]
        reason_specificity = clipped_normal(rng, base_specificity, 0.13, 0.0, 1.0)
        item_name = f"{fake.color_name()} {item_base}"
        reason = reason_template.format(item=item_name)
        if reason_specificity < 0.28:
            reason = str(rng.choice(["It is not right.", "Please process this return.", "Problem with item."]))

        # Most genuine returns are within a normal post-delivery window. A tail
        # at either extreme intentionally contributes to risk, not certainty.
        delivery_mode = rng.choice(["normal", "very_early", "very_late"], p=[0.79, 0.10, 0.11])
        if delivery_mode == "very_early":
            days_since_delivery = int(rng.integers(0, 3))
        elif delivery_mode == "very_late":
            days_since_delivery = int(rng.integers(46, 121))
        else:
            days_since_delivery = int(rng.integers(3, 46))

        prior_issue_dates = customer_issue_history[customer_id]
        prior_repeated_issues = sum(date >= requested_at - pd.Timedelta(days=180) for date in prior_issue_dates)
        issue_condition_probability = min(0.72, 0.12 + 0.11 * prior_repeated_issues + (0.08 if is_frequent else 0.0))
        if rng.random() < issue_condition_probability:
            inspection_condition = str(rng.choice(["DAMAGED", "MISSING_PARTS"], p=[0.72, 0.28]))
            customer_issue_history[customer_id].append(requested_at)
        else:
            inspection_condition = "GOOD"

        stage = str(rng.choice(["REQUESTED", "RECEIVED", "INSPECTED", "REFUND_APPROVED", "REFUNDED"], p=[0.10, 0.13, 0.22, 0.18, 0.37]))
        disposition = (
            "RESALE" if inspection_condition == "GOOD" else str(rng.choice(["REFURBISH", "DISPOSE"], p=[0.55, 0.45]))
        )
        refund_status = str(rng.choice(["PENDING", "APPROVED", "PAID", "FAILED"], p=[0.15, 0.22, 0.56, 0.07]))

        high_return_score = min(1.0, returns_last_90 / 9)
        amount_outlier_score = min(1.0, max(0.0, amount / category_average - 1.0) / 1.5)
        timing_extreme_score = 1.0 if days_since_delivery <= 2 else min(1.0, (days_since_delivery - 45) / 50) if days_since_delivery > 45 else 0.0
        vague_reason_score = 1.0 - reason_specificity
        # A current damaged/missing-parts inspection becomes meaningful when it
        # repeats an earlier issue for this same customer. Existing history also
        # remains a (noisy) signal on later returns.
        current_issue = inspection_condition in {"DAMAGED", "MISSING_PARTS"}
        repeated_issue_score = min(1.0, max(0, prior_repeated_issues + int(current_issue) - 1) / 3)
        heuristic_score = (
            0.27 * high_return_score
            + 0.24 * amount_outlier_score
            + 0.18 * timing_extreme_score
            + 0.16 * vague_reason_score
            + 0.15 * repeated_issue_score
        )

        # Hidden context/noise makes this a probabilistic label: some ordinary
        # returns are flagged and some risky-looking returns are not.
        hidden_context = rng.normal(0.0, 0.12) + (0.10 if rng.random() < 0.045 else 0.0) - (0.12 if rng.random() < 0.055 else 0.0)
        fraud_probability = float(np.clip(0.025 + 0.76 * heuristic_score + hidden_context, 0.01, 0.92))
        is_fraud_risk = int(rng.random() < fraud_probability)

        rows.append(
            {
                # ReturnRequest fields
                "orderId": f"ORD-{100000 + index}",
                "itemId": f"ITEM-{category[:3].upper()}-{int(rng.integers(1000, 10000))}",
                "itemName": item_name,
                "reason": reason,
                "requestedAt": requested_at.date().isoformat(),
                "stage": stage,
                "inspectionCondition": inspection_condition,
                "disposition": disposition,
                "refundStatus": refund_status,
                "amount": amount,
                # Training/labeling-only features
                "customerId": customer_id,
                "returnsByCustomerLast90Days": returns_last_90,
                "daysSinceDelivery": days_since_delivery,
                "itemCategoryAvgAmount": round(category_average, 2),
                "reasonSpecificityScore": round(reason_specificity, 3),
                "is_fraud_risk": is_fraud_risk,
            }
        )

    return pd.DataFrame(rows).sample(frac=1, random_state=seed).reset_index(drop=True)


def main() -> None:
    dataset = make_dataset()
    OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    dataset.to_csv(OUTPUT_PATH, index=False)
    print(f"Wrote {len(dataset):,} rows to {OUTPUT_PATH}")
    print(f"Fraud-risk prevalence: {dataset['is_fraud_risk'].mean():.1%}")


if __name__ == "__main__":
    main()
