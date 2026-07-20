"""LAN-accessible API for analyzing a JPEG food image."""

from __future__ import annotations

import base64
import json
import logging
import os
import time
import uuid
from contextlib import asynccontextmanager
from typing import Literal

from dotenv import load_dotenv
from fastapi import FastAPI, File, HTTPException, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from openai import AsyncOpenAI, OpenAIError
from pydantic import BaseModel, Field

load_dotenv()

logger = logging.getLogger("food_server")
logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")

MAX_IMAGE_BYTES = 10 * 1024 * 1024


class FoodResult(BaseModel):
    isFood: Literal[True]
    status: Literal["success"]
    foodName: str = Field(min_length=1, max_length=100)
    recipe: str = Field(min_length=1, max_length=500)
    ttsText: str = Field(min_length=1, max_length=500)


class NotFoodResult(BaseModel):
    isFood: Literal[False]
    status: Literal["not_food"]


class FailedResult(BaseModel):
    isFood: Literal[False]
    status: Literal["failed"]


class PingResult(BaseModel):
    status: Literal["ok"]


PROMPT = """Analyze this image. Return JSON only, with no Markdown.
Decide whether the primary subject is food.
If it is not food or you cannot identify food, return: {\"isFood\": false, \"status\": \"not_food\"}.
If it is food, return exactly these fields:
{\"isFood\": true, \"status\": \"success\", \"foodName\": \"...\", \"recipe\": \"...\", \"ttsText\": \"...\"}
Write foodName, recipe, and ttsText in Korean. recipe must be a concise cooking/serving guide of at most 500 characters. ttsText must be natural Korean suitable for speech and at most 500 characters."""


def _client() -> AsyncOpenAI:
    api_key = os.getenv("OPENAI_API_KEY")
    if not api_key:
        raise RuntimeError("OPENAI_API_KEY is not configured")
    return AsyncOpenAI(api_key=api_key)


def _parse_model_result(content: str | None) -> FoodResult | NotFoodResult:
    if not content:
        raise ValueError("empty model response")
    parsed = json.loads(content)
    if parsed.get("isFood") is False and parsed.get("status") == "not_food":
        # Reject fields outside the documented not-food response.
        if set(parsed) != {"isFood", "status"}:
            raise ValueError("unexpected fields in not-food response")
        return NotFoodResult.model_validate(parsed)
    return FoodResult.model_validate(parsed)


@asynccontextmanager
async def lifespan(_: FastAPI):
    yield


app = FastAPI(title="Food Analysis Server", version="1.0.0", lifespan=lifespan)

origins = [origin.strip() for origin in os.getenv("CORS_ALLOW_ORIGINS", "").split(",") if origin.strip()]
if origins:
    app.add_middleware(
        CORSMiddleware,
        allow_origins=origins,
        allow_credentials=False,
        allow_methods=["POST"],
        allow_headers=["Content-Type", "Accept"],
    )


@app.get("/ping", response_model=PingResult)
async def ping() -> PingResult:
    """Simple unauthenticated health check for local and LAN connectivity tests."""
    return PingResult(status="ok")


@app.middleware("http")
async def access_log(request: Request, call_next):
    request_id = str(uuid.uuid4())
    started = time.perf_counter()
    response = await call_next(request)
    logger.info("request_id=%s method=%s path=%s status=%s elapsed_ms=%d", request_id, request.method, request.url.path, response.status_code, (time.perf_counter() - started) * 1000)
    return response


@app.post("/v1/food/analyze", response_model=FoodResult | NotFoodResult)
async def analyze_food(image: UploadFile = File(...)) -> FoodResult | NotFoodResult | JSONResponse:
    if image.content_type != "image/jpeg":
        raise HTTPException(status_code=415, detail="Only image/jpeg uploads are supported")

    image_bytes = await image.read(MAX_IMAGE_BYTES + 1)
    if not image_bytes:
        raise HTTPException(status_code=400, detail="Image file is empty")
    if len(image_bytes) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image file exceeds 10 MB")
    if not image_bytes.startswith(b"\xff\xd8\xff"):
        raise HTTPException(status_code=400, detail="File is not a valid JPEG")

    try:
        completion = await _client().chat.completions.create(
            model=os.getenv("OPENAI_MODEL", "gpt-4o-mini"),
            response_format={"type": "json_object"},
            messages=[
                {"role": "system", "content": "You are a precise food-image classifier."},
                {"role": "user", "content": [
                    {"type": "text", "text": PROMPT},
                    {"type": "image_url", "image_url": {"url": "data:image/jpeg;base64," + base64.b64encode(image_bytes).decode("ascii")}},
                ]},
            ],
        )
        return _parse_model_result(completion.choices[0].message.content)
    except (OpenAIError, RuntimeError, ValueError, KeyError, IndexError, json.JSONDecodeError):
        logger.error("food analysis failed")
        return JSONResponse(status_code=500, content=FailedResult(isFood=False, status="failed").model_dump())
    finally:
        await image.close()
