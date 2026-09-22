"""FastAPI serving application for the fraud-risk bootstrap model."""

from __future__ import annotations

import importlib.util
import os
from contextlib import asynccontextmanager
from pathlib import Path
from time import perf_counter
from typing import Any

import joblib
import numpy as np
import pandas as pd
from fastapi import FastAPI, HTTPException, Request, Response
from prometheus_client import CONTENT_TYPE_LATEST, Counter, Histogram, generate_latest

from app.schemas import HealthResponse, ScoreRequest, ScoreResponse


SERVICE_DIR = Path(__file__).resolve().parents[1]
FEATURE_SCHEMA_PATH = SERVICE_DIR / "training" / "feature_schema.py"
MODEL_VERSION = os.getenv("MODEL_VERSION", "v1")
MODEL_PATH = SERVICE_DIR / "model" / f"model_{MODEL_VERSION}.joblib"

PREDICTION_COUNT = Counter("fraud_risk_predictions_total", "Total successful fraud-risk predictions")
PREDICTION_LATENCY = Histogram(
    "fraud_risk_prediction_latency_seconds",
    "Time spent scoring a fraud-risk prediction",
)
PREDICTIONS_BY_BAND = Counter(
    "fraud_risk_predictions_by_band_total",
    "Successful fraud-risk predictions grouped by assigned risk band",
    ["risk_band"],
)

FACTOR_LABELS = {
    "amount": "refund amount",
    "returnsByCustomerLast90Days": "recent customer return count",
    "daysSinceDelivery": "days since delivery",
    "itemCategoryAvgAmount": "item-category average amount",
    "reasonSpecificityScore": "reason specificity",
    "amountToCategoryAverageRatio": "amount versus category average",
    "deliveryTimingExtremeScore": "extreme delivery timing",
    "inspectionCondition_DAMAGED": "damaged inspection condition",
    "inspectionCondition_GOOD": "good inspection condition",
    "inspectionCondition_MISSING_PARTS": "missing-parts inspection condition",
}


def load_feature_schema() -> Any:
    """Dynamically load the shared training/serving schema from its source file."""
    spec = importlib.util.spec_from_file_location("fraud_risk_feature_schema", FEATURE_SCHEMA_PATH)
    if spec is None or spec.loader is None:
        raise RuntimeError(f"Could not load feature schema from {FEATURE_SCHEMA_PATH}")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.model = None
    app.state.feature_schema = None
    app.state.load_error = None
    try:
        if not MODEL_PATH.exists():
            raise FileNotFoundError(f"Model file is missing: {MODEL_PATH}")
        app.state.feature_schema = load_feature_schema()
        app.state.model = joblib.load(MODEL_PATH)
        expected_features = len(app.state.feature_schema.MODEL_FEATURES)
        if getattr(app.state.model, "n_features_in_", expected_features) != expected_features:
            raise ValueError("Saved model feature count does not match feature_schema.py")
    except Exception as error:  # Keep health available to report a failed model load.
        app.state.load_error = str(error)
    yield


app = FastAPI(title="Fraud Risk Service", version=MODEL_VERSION, lifespan=lifespan)


def require_loaded_model(request: Request) -> tuple[Any, Any]:
    if request.app.state.model is None or request.app.state.feature_schema is None:
        raise HTTPException(status_code=503, detail=f"Model is not loaded: {request.app.state.load_error}")
    return request.app.state.model, request.app.state.feature_schema


def risk_band(score: float) -> str:
    if score < 30:
        return "LOW"
    if score < 65:
        return "MEDIUM"
    return "HIGH"


def top_factors(model: Any, feature_values: pd.DataFrame, feature_names: tuple[str, ...]) -> list[str]:
    """Return the three strongest signed per-prediction feature contributions."""
    values = feature_values.to_numpy(dtype=float)
    if hasattr(model, "get_booster"):
        # XGBoost's built-in pred_contribs is TreeSHAP-based and avoids adding a
        # heavyweight external SHAP dependency to this small serving service.
        import xgboost as xgb

        contributions = model.get_booster().predict(
            xgb.DMatrix(values, feature_names=list(feature_names)), pred_contribs=True
        )[0][:-1]
    else:
        importances = np.asarray(getattr(model, "feature_importances_", np.ones(len(feature_names))))
        baseline = np.maximum(np.abs(values).mean(axis=0), 1.0)
        contributions = importances * (values[0] / baseline)

    ranked_indexes = np.argsort(np.abs(contributions))[::-1][:3]
    return [
        f"{FACTOR_LABELS.get(feature_names[index], feature_names[index])} "
        f"({'increases' if contributions[index] >= 0 else 'reduces'} risk)"
        for index in ranked_indexes
    ]


@app.get("/health", response_model=HealthResponse)
def health(request: Request) -> HealthResponse:
    loaded = request.app.state.model is not None and request.app.state.feature_schema is not None
    if not loaded:
        raise HTTPException(status_code=503, detail={"status": "not_ready", "modelVersion": MODEL_VERSION, "modelLoaded": False})
    return HealthResponse(status="ready", modelVersion=MODEL_VERSION, modelLoaded=True)


@app.post("/score", response_model=ScoreResponse)
def score(payload: ScoreRequest, request: Request) -> ScoreResponse:
    started_at = perf_counter()
    model, feature_schema = require_loaded_model(request)
    # The shared schema deliberately selects only inference-safe enrichment
    # fields, not identifiers or operational ReturnRequest lifecycle fields.
    feature_values = feature_schema.engineer_features(pd.DataFrame([payload.model_dump(mode="json")]))
    probability = float(model.predict_proba(feature_values)[0][1])
    score_value = round(probability * 100, 2)
    band = risk_band(score_value)
    factors = top_factors(model, feature_values, feature_schema.MODEL_FEATURES)

    PREDICTION_COUNT.inc()
    PREDICTIONS_BY_BAND.labels(risk_band=band).inc()
    PREDICTION_LATENCY.observe(perf_counter() - started_at)
    return ScoreResponse(riskScore=score_value, riskBand=band, topFactors=factors)


@app.get("/metrics", include_in_schema=False)
def metrics() -> Response:
    return Response(content=generate_latest(), media_type=CONTENT_TYPE_LATEST)
