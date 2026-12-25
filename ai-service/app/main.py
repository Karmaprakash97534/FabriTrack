import hmac
import os
from datetime import date
from decimal import Decimal, ROUND_HALF_UP

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field
from typing import Literal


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


class CutDemand(BaseModel):
    length: Decimal = Field(gt=0, max_digits=12, decimal_places=3)
    quantity: int = Field(ge=1, le=1000)


class CuttingPlanRequest(BaseModel):
    unit: Literal["MM", "CM", "M", "IN", "FT"] = "MM"
    stock_length: Decimal = Field(gt=0, max_digits=12, decimal_places=3)
    kerf: Decimal = Field(ge=0, max_digits=8, decimal_places=3)
    cuts: list[CutDemand] = Field(min_length=1, max_length=500)





@app.post(
    "/internal/cutting-plan",
    tags=["decision-support"],
    dependencies=[Depends(verify_service_token)],
)
def optimize_cutting_plan(payload: CuttingPlanRequest) -> dict:
    """Build a deterministic first-fit-decreasing 1D cutting plan; no ERP records are changed."""
    requested: list[Decimal] = []
    for demand in payload.cuts:
        if demand.length > payload.stock_length:
            raise HTTPException(status_code=422, detail="A requested cut plus kerf exceeds stock length")
        if len(requested) + demand.quantity > 2000:
            raise HTTPException(status_code=422, detail="A maximum of 2000 individual cuts is supported")
        requested.extend([demand.length] * demand.quantity)

    # First-fit decreasing: a transparent heuristic, not a proof of a globally optimal solution.
    requested.sort(reverse=True)
    bars: list[dict] = []
    for cut_length in requested:
        placed = False
        for bar in bars:
            kerf_loss = payload.kerf if bar["pieces"] else Decimal("0")
            if bar["used"] + kerf_loss + cut_length <= payload.stock_length:
                bar["used"] += kerf_loss + cut_length
                bar["cut_length"] += cut_length
                bar["pieces"] += 1
                bar["cuts"].append(cut_length)
                placed = True
                break
        if not placed:
            bars.append({
                "used": cut_length, "cut_length": cut_length, "pieces": 1,
                "cuts": [cut_length],
            })

    patterns = []
    total_cut = Decimal("0")
    total_kerf = Decimal("0")
    total_remnant = Decimal("0")
    for index, bar in enumerate(bars, start=1):
        kerf_loss = payload.kerf * max(0, bar["pieces"] - 1)
        remnant = payload.stock_length - bar["used"]
        total_cut += bar["cut_length"]
        total_kerf += kerf_loss
        total_remnant += remnant
        patterns.append({
            "stock_bar": index,
            "pieces": bar["pieces"],
            "cut_lengths": [str(value) for value in bar["cuts"]],
            "cut_length_total": str(bar["cut_length"]),
            "kerf_loss": str(kerf_loss),
            "remnant": str(remnant),
        })

    total_stock = payload.stock_length * len(bars)
    utilization = ((total_cut / total_stock) * Decimal("100")) if total_stock else Decimal("0")
    return {
        "algorithm": "first-fit-decreasing",
        "optimality": "heuristic",
        "bars_used": len(bars),
        "pieces_requested": len(requested),
        "unit": payload.unit,
        "stock_length": str(payload.stock_length),
        "total_stock_length": str(total_stock),
        "total_cut_length": str(total_cut),
        "total_kerf_loss": str(total_kerf),
        "total_remnant": str(total_remnant),
        "material_utilization_pct": str(utilization.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)),
        "patterns": patterns,
        "note": "Planning suggestion only. Verify machine limits, grain direction, tolerances and remnant reuse before cutting.",
    }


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


class QualitySample(BaseModel):
    batch_reference: str = Field(min_length=1, max_length=80)
    inspected_quantity: Decimal = Field(gt=0, max_digits=14, decimal_places=3)
    rejected_quantity: Decimal = Field(ge=0, max_digits=14, decimal_places=3)


class QualityRiskRequest(BaseModel):
    product_code: str = Field(min_length=1, max_length=50)
    samples: list[QualitySample] = Field(min_length=1, max_length=100)


@app.post(
    "/internal/quality-risk",
    tags=["decision-support"],
    dependencies=[Depends(verify_service_token)],
)
def analyze_quality_risk(payload: QualityRiskRequest) -> dict:
    """Score supplied inspection history; this is transparent rule-based guidance, not an ML diagnosis."""
    total_inspected = sum((sample.inspected_quantity for sample in payload.samples), Decimal("0"))
    total_rejected = sum((sample.rejected_quantity for sample in payload.samples), Decimal("0"))
    if any(sample.rejected_quantity > sample.inspected_quantity for sample in payload.samples):
        raise HTTPException(status_code=422, detail="Rejected quantity cannot exceed inspected quantity")

    rejection_rate = (total_rejected / total_inspected) * Decimal("100")
    sample_rates = [
        (sample.rejected_quantity / sample.inspected_quantity) * Decimal("100")
        for sample in payload.samples
    ]
    trend = "INSUFFICIENT_HISTORY"
    trend_delta = Decimal("0")
    if len(sample_rates) >= 2:
        midpoint = len(sample_rates) // 2
        previous = sample_rates[:midpoint]
        recent = sample_rates[midpoint:]
        previous_avg = sum(previous, Decimal("0")) / len(previous)
        recent_avg = sum(recent, Decimal("0")) / len(recent)
        trend_delta = recent_avg - previous_avg
        trend = "WORSENING" if trend_delta > Decimal("1") else (
            "IMPROVING" if trend_delta < Decimal("-1") else "STABLE"
        )

    score = min(Decimal("100"), rejection_rate * Decimal("5"))
    if trend == "WORSENING":
        score = min(Decimal("100"), score + Decimal("10"))
    score = score.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    risk_level = "HIGH" if score >= 25 else ("MEDIUM" if score >= 10 else "LOW")
    actions = []
    if rejection_rate > 0:
        actions.append("Review defect codes and isolate affected batches before release.")
    if trend == "WORSENING":
        actions.append("Escalate the recent deterioration to the quality supervisor.")
    if not actions:
        actions.append("Continue routine sampling and verify the next inspection batch.")
    return {
        "product_code": payload.product_code.strip(),
        "batch_count": len(payload.samples),
        "inspected_quantity": str(total_inspected),
        "rejected_quantity": str(total_rejected),
        "rejection_rate_pct": str(rejection_rate.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)),
        "trend": trend,
        "trend_delta_percentage_points": str(trend_delta.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)),
        "risk_score": str(score),
        "risk_level": risk_level,
        "recommended_actions": actions,
        "note": "Rule-based quality decision support only; verify defects physically. No QC or inventory records are changed.",
    }


class ProductionPlanOrder(BaseModel):
    order_id: int = Field(ge=1)
    order_number: str = Field(min_length=1, max_length=40)
    product_name: str = Field(min_length=1, max_length=160)
    due_date: date
    estimated_hours: Decimal = Field(gt=0, le=Decimal("10000"), max_digits=8, decimal_places=2)
    priority: int = Field(ge=1, le=5, default=3)


class ProductionPlanRequest(BaseModel):
    planning_date: date
    daily_capacity_hours: Decimal = Field(gt=0, le=Decimal("24"), max_digits=5, decimal_places=2)
    orders: list[ProductionPlanOrder] = Field(min_length=1, max_length=200)


@app.post(
    "/internal/production-plan",
    tags=["decision-support"],
    dependencies=[Depends(verify_service_token)],
)
def create_production_plan(payload: ProductionPlanRequest) -> dict:
    """Create a deterministic capacity-aware schedule; never changes ERP orders."""
    ids = [order.order_id for order in payload.orders]
    if len(ids) != len(set(ids)):
        raise HTTPException(status_code=422, detail="Production order IDs must be unique")

    # Earliest due date first; priority breaks ties, then shorter jobs.
    ordered = sorted(
        payload.orders,
        key=lambda order: (order.due_date, -order.priority, order.estimated_hours, order.order_id),
    )
    capacity = payload.daily_capacity_hours
    daily_loads: list[Decimal] = []
    results = []

    for order in ordered:
        remaining = order.estimated_hours
        start_day = len(daily_loads) + 1 if not daily_loads or daily_loads[-1] >= capacity else len(daily_loads)
        while remaining > 0:
            if not daily_loads or daily_loads[-1] >= capacity:
                daily_loads.append(Decimal("0"))
            available = capacity - daily_loads[-1]
            allocated = min(remaining, available)
            daily_loads[-1] += allocated
            remaining -= allocated
        finish_day = len(daily_loads)
        finish_date = payload.planning_date.fromordinal(payload.planning_date.toordinal() + finish_day - 1)
        days_until_due = (order.due_date - payload.planning_date).days
        late_days = max(0, finish_day - 1 - days_until_due)
        results.append({
            "order_id": order.order_id,
            "order_number": order.order_number.strip(),
            "product_name": order.product_name.strip(),
            "due_date": order.due_date.isoformat(),
            "priority": order.priority,
            "estimated_hours": str(order.estimated_hours),
            "start_day": start_day,
            "finish_day": finish_day,
            "planned_start_date": payload.planning_date.fromordinal(payload.planning_date.toordinal() + start_day - 1).isoformat(),
            "planned_finish_date": finish_date.isoformat(),
            "schedule_status": "AT_RISK" if late_days > 0 else "ON_TRACK",
            "late_by_days": late_days,
        })

    utilization = [
        str((load / capacity * Decimal("100")).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP))
        for load in daily_loads
    ]
    return {
        "algorithm": "earliest-due-date-priority-capacity",
        "order_count": len(results),
        "planning_date": payload.planning_date.isoformat(),
        "daily_capacity_hours": str(capacity),
        "days_required": len(daily_loads),
        "daily_utilization_pct": utilization,
        "schedule": results,
        "note": "Rule-based planning suggestion only. Confirm machine, material, labour and shift availability before releasing jobs. No ERP orders are changed.",
    }
