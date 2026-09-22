"""Train the bootstrap fraud-risk classifier from the Phase 1 dataset."""

from __future__ import annotations

from datetime import datetime, timezone
from pathlib import Path

import joblib
import pandas as pd
from sklearn.ensemble import GradientBoostingClassifier
from sklearn.metrics import confusion_matrix, f1_score, precision_score, recall_score
from sklearn.model_selection import train_test_split

from feature_schema import MODEL_FEATURES, RAW_INFERENCE_FEATURES, engineer_features


RANDOM_STATE = 42
TRAINING_DIR = Path(__file__).parent
DATASET_PATH = TRAINING_DIR / "data" / "returns_dataset.csv"
MODEL_DIR = TRAINING_DIR.parent / "model"
MODEL_PATH = MODEL_DIR / "model_v1.joblib"
MODEL_CARD_PATH = MODEL_DIR / "model_card.md"


def build_classifier():
    """Prefer XGBoost, but keep the bootstrap pipeline runnable without it."""
    try:
        from xgboost import XGBClassifier

        return (
            XGBClassifier(
                n_estimators=250,
                max_depth=3,
                learning_rate=0.05,
                subsample=0.85,
                colsample_bytree=0.85,
                eval_metric="logloss",
                random_state=RANDOM_STATE,
                n_jobs=1,
            ),
            "XGBoost XGBClassifier",
        )
    except ImportError:
        return (
            GradientBoostingClassifier(
                n_estimators=200,
                learning_rate=0.05,
                max_depth=3,
                random_state=RANDOM_STATE,
            ),
            "scikit-learn GradientBoostingClassifier (XGBoost unavailable)",
        )


def write_model_card(
    dataset: pd.DataFrame,
    algorithm: str,
    precision: float,
    recall: float,
    f1: float,
    matrix: list[list[int]],
) -> None:
    raw_features = "\n".join(f"- `{feature}`" for feature in RAW_INFERENCE_FEATURES)
    model_features = "\n".join(f"- `{feature}`" for feature in MODEL_FEATURES)
    MODEL_CARD_PATH.write_text(
        f"""# Fraud Risk Model Card — v1

## Training

- Training date (UTC): {datetime.now(timezone.utc).date().isoformat()}
- Dataset: `training/data/returns_dataset.csv`
- Dataset size: {len(dataset):,} rows
- Positive-label prevalence: {dataset['is_fraud_risk'].mean():.1%}
- Algorithm: {algorithm}
- Split: 80/20 stratified train/test split (`random_state={RANDOM_STATE}`)

## Serving input feature list

The serving API must provide these raw inputs; it then imports
`training/feature_schema.py` to apply the identical transformations.

{raw_features}

## Engineered model feature list

{model_features}

## Held-out test metrics

- Precision: {precision:.3f}
- Recall: {recall:.3f}
- F1: {f1:.3f}
- Confusion matrix (`[[true negatives, false positives], [false negatives, true positives]]`): `{matrix}`

## Known limitations

- The training data and labels are synthetic, so these metrics do not estimate production performance.
- There are no confirmed real-world fraud labels yet; the heuristic label can encode assumptions and bias.
- Feature enrichment quality (especially customer return history and reason specificity) will determine serving quality.
- This model is a triage signal for analyst review, not an autonomous refund decision.
""",
        encoding="utf-8",
    )


def main() -> None:
    if not DATASET_PATH.exists():
        raise FileNotFoundError(f"Dataset not found: {DATASET_PATH}. Run generate_dataset.py first.")

    dataset = pd.read_csv(DATASET_PATH)
    if "is_fraud_risk" not in dataset.columns:
        raise ValueError("Dataset must contain the is_fraud_risk label column")

    features = engineer_features(dataset)
    labels = dataset["is_fraud_risk"].astype(int)
    x_train, x_test, y_train, y_test = train_test_split(
        features,
        labels,
        test_size=0.20,
        stratify=labels,
        random_state=RANDOM_STATE,
    )

    model, algorithm = build_classifier()
    model.fit(x_train, y_train)
    predictions = model.predict(x_test)

    precision = precision_score(y_test, predictions, zero_division=0)
    recall = recall_score(y_test, predictions, zero_division=0)
    f1 = f1_score(y_test, predictions, zero_division=0)
    matrix = confusion_matrix(y_test, predictions, labels=[0, 1]).tolist()

    # Recall matters more than precision here: missing real abuse is costlier
    # than a false alarm that an analyst can dismiss in two seconds.
    print(f"Algorithm: {algorithm}")
    print(f"Precision: {precision:.3f}")
    print(f"Recall: {recall:.3f}")
    print(f"F1: {f1:.3f}")
    print("Confusion matrix [[TN, FP], [FN, TP]]:")
    print(matrix)

    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    joblib.dump(model, MODEL_PATH)
    write_model_card(dataset, algorithm, precision, recall, f1, matrix)
    print(f"Saved model to {MODEL_PATH}")
    print(f"Saved model card to {MODEL_CARD_PATH}")


if __name__ == "__main__":
    main()
