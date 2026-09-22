# Fraud Risk Model Card — v1

## Training

- Training date (UTC): 2026-09-22
- Dataset: `training/data/returns_dataset.csv`
- Dataset size: 5,000 rows
- Positive-label prevalence: 16.0%
- Algorithm: XGBoost XGBClassifier
- Split: 80/20 stratified train/test split (`random_state=42`)

## Serving input feature list

The serving API must provide these raw inputs; it then imports
`training/feature_schema.py` to apply the identical transformations.

- `amount`
- `returnsByCustomerLast90Days`
- `daysSinceDelivery`
- `itemCategoryAvgAmount`
- `reasonSpecificityScore`
- `inspectionCondition`

## Engineered model feature list

- `amount`
- `returnsByCustomerLast90Days`
- `daysSinceDelivery`
- `itemCategoryAvgAmount`
- `reasonSpecificityScore`
- `amountToCategoryAverageRatio`
- `deliveryTimingExtremeScore`
- `inspectionCondition_DAMAGED`
- `inspectionCondition_GOOD`
- `inspectionCondition_MISSING_PARTS`

## Held-out test metrics

- Precision: 0.400
- Recall: 0.025
- F1: 0.047
- Confusion matrix (`[[true negatives, false positives], [false negatives, true positives]]`): `[[834, 6], [156, 4]]`

## Known limitations

- The training data and labels are synthetic, so these metrics do not estimate production performance.
- There are no confirmed real-world fraud labels yet; the heuristic label can encode assumptions and bias.
- Feature enrichment quality (especially customer return history and reason specificity) will determine serving quality.
- This model is a triage signal for analyst review, not an autonomous refund decision.
