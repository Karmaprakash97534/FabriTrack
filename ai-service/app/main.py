import hmac
import os
from decimal import Decimal, ROUND_HALF_UP

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field


app = FastAPI(
    title="FabriTrack AI Service",
    version="0.3.0",
    description="Private decision-support service for FabriTrack. No ERP data is stored here.",
)


def verify_service_token(x_service_token: str | None = Header(default=None)) -> None:
    expected = os.getenv("FABRITRACK_AI_SERVICE_TOKEN", "")
    if not expected or not x_service_token or not hmac.compare_digest(x_service_token, expected):
        raise HTTPException(status_code=401, detail="Service authentication failed")


class StockItem(BaseModel):
    sku: str = Field(min_length=1, max_length=40)
    name: str = Field(min_length=1, max_length=140)
    unit: str = Field(min_length=1, max_length=20)
    current_stock: Decimal = Field(ge=0, max_digits=14, decimal_places=3)
    reorder_level: Decimal = Field(ge=0, max_digits=14, decimal_places=3)


class StockRiskRequest(BaseModel):
    items: list[StockItem] = Field(min_length=1, max_length=500)


class StockRiskResult(BaseModel):
    sku: str
    name: str
    unit: str
    current_stock: Decimal
    reorder_level: Decimal
    stock_status: str
    suggested_reorder_qty: Decimal


class StockRiskResponse(BaseModel):
    item_count: int
    low_stock_count: int
    results: list[StockRiskResult]
    note: str


@app.get("/internal/health", tags=["operations"], dependencies=[Depends(verify_service_token)])
def health() -> dict[str, str]:
    """Authenticated liveness endpoint; exposes no secrets or runtime configuration."""
    return {"status": "ok", "service": "fabritrack-ai"}


@app.post(
    "/internal/stock-risk",
    response_model=StockRiskResponse,
    tags=["decision-support"],
    dependencies=[Depends(verify_service_token)],
)
def analyze_stock_risk(payload: StockRiskRequest) -> StockRiskResponse:
    """Return deterministic reorder suggestions; never creates or changes ERP records."""
    results: list[StockRiskResult] = []
    for item in payload.items:
        shortage = max(Decimal("0"), item.reorder_level - item.current_stock)
        suggested = shortage.quantize(Decimal("0.001"), rounding=ROUND_HALF_UP)
        results.append(
            StockRiskResult(
                sku=item.sku.strip(),
                name=item.name.strip(),
                unit=item.unit.strip(),
                current_stock=item.current_stock,
                reorder_level=item.reorder_level,
                stock_status="LOW" if item.current_stock <= item.reorder_level else "OK",
                suggested_reorder_qty=suggested,
            )
        )

    low_count = sum(result.stock_status == "LOW" for result in results)
    return StockRiskResponse(
        item_count=len(results),
        low_stock_count=low_count,
        results=results,
        note="Rule-based decision support only. Review suggestions before creating a purchase order.",
    )
