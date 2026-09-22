"""Request and response contracts for the fraud-risk scoring API."""

from datetime import date
from typing import Literal

from pydantic import BaseModel, Field


class ScoreRequest(BaseModel):
    """ReturnRequest data plus the enrichment values required for scoring."""

    orderId: str = Field(min_length=1)
    itemId: str = Field(min_length=1)
    itemName: str = Field(min_length=1)
    reason: str = Field(min_length=1)
    requestedAt: date
    stage: Literal["REQUESTED", "RECEIVED", "INSPECTED", "REFUND_APPROVED", "REFUNDED"]
    inspectionCondition: Literal["GOOD", "DAMAGED", "MISSING_PARTS"]
    disposition: Literal["RESALE", "REFURBISH", "DISPOSE"]
    refundStatus: Literal["PENDING", "APPROVED", "PAID", "FAILED"]
    amount: float = Field(gt=0)

    # Training/serving enrichment; these are not stored on ReturnRequest.
    customerId: str = Field(min_length=1)
    returnsByCustomerLast90Days: int = Field(ge=0)
    daysSinceDelivery: int = Field(ge=0)
    itemCategoryAvgAmount: float = Field(gt=0)
    reasonSpecificityScore: float = Field(ge=0, le=1)


class ScoreResponse(BaseModel):
    riskScore: float = Field(ge=0, le=100)
    riskBand: Literal["LOW", "MEDIUM", "HIGH"]
    topFactors: list[str] = Field(min_length=2, max_length=3)


class HealthResponse(BaseModel):
    status: Literal["ready", "not_ready"]
    modelVersion: str
    modelLoaded: bool
