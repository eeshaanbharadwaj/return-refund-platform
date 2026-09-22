"""Shared input contract and deterministic feature engineering for fraud scoring.

Future serving code must import this module rather than duplicate feature names
or transformations. That keeps the model's training and inference inputs aligned.
"""

from __future__ import annotations

import numpy as np
import pandas as pd


# Fields the serving API must provide when requesting a fraud-risk score. The
# first and final fields originate from ReturnRequest; the middle fields are
# enrichment values calculated by the application/data layer.
RAW_INFERENCE_FEATURES = (
    "amount",
    "returnsByCustomerLast90Days",
    "daysSinceDelivery",
    "itemCategoryAvgAmount",
    "reasonSpecificityScore",
    "inspectionCondition",
)

# Exact, ordered columns passed to the fitted classifier after engineering.
MODEL_FEATURES = (
    "amount",
    "returnsByCustomerLast90Days",
    "daysSinceDelivery",
    "itemCategoryAvgAmount",
    "reasonSpecificityScore",
    "amountToCategoryAverageRatio",
    "deliveryTimingExtremeScore",
    "inspectionCondition_DAMAGED",
    "inspectionCondition_GOOD",
    "inspectionCondition_MISSING_PARTS",
)


def engineer_features(records: pd.DataFrame) -> pd.DataFrame:
    """Validate raw inputs and return the model matrix in ``MODEL_FEATURES`` order."""
    missing = set(RAW_INFERENCE_FEATURES).difference(records.columns)
    if missing:
        raise ValueError(f"Missing required fraud-risk input fields: {sorted(missing)}")

    raw = records.loc[:, RAW_INFERENCE_FEATURES].copy()
    numeric_features = list(RAW_INFERENCE_FEATURES[:-1])
    for column in numeric_features:
        raw[column] = pd.to_numeric(raw[column], errors="raise")

    if (raw["itemCategoryAvgAmount"] <= 0).any():
        raise ValueError("itemCategoryAvgAmount must be greater than zero")
    if raw[numeric_features].isna().any().any():
        raise ValueError("Fraud-risk input features cannot be null")

    condition = raw["inspectionCondition"].astype(str).str.upper()
    engineered = pd.DataFrame(
        {
            "amount": raw["amount"],
            "returnsByCustomerLast90Days": raw["returnsByCustomerLast90Days"],
            "daysSinceDelivery": raw["daysSinceDelivery"],
            "itemCategoryAvgAmount": raw["itemCategoryAvgAmount"],
            "reasonSpecificityScore": raw["reasonSpecificityScore"],
            "amountToCategoryAverageRatio": raw["amount"] / raw["itemCategoryAvgAmount"],
            "deliveryTimingExtremeScore": np.where(
                raw["daysSinceDelivery"] <= 2,
                1.0,
                np.where(raw["daysSinceDelivery"] > 45, np.minimum(1.0, (raw["daysSinceDelivery"] - 45) / 50), 0.0),
            ),
            "inspectionCondition_DAMAGED": (condition == "DAMAGED").astype(int),
            "inspectionCondition_GOOD": (condition == "GOOD").astype(int),
            "inspectionCondition_MISSING_PARTS": (condition == "MISSING_PARTS").astype(int),
        },
        index=records.index,
    )
    return engineered.loc[:, MODEL_FEATURES]
