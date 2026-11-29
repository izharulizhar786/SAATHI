import os
import asyncio
import httpx
from fastapi import FastAPI, HTTPException
from fastapi.responses import FileResponse
from pathlib import Path
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

APP_NAME = "SAATHI AI Backend"
GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "").strip()
GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-3.8-flash").strip()
GEMINI_FALLBACK_MODEL = os.getenv("GEMINI_FALLBACK_MODEL", "gemini-3.5-flash-lite").strip()
GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

app = FastAPI(title=APP_NAME, version="1.1.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["*"],
    allow_headers=["*"],
)

class HistoryItem(BaseModel):
    role: str
    text: str

class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=10000)
    history: list[HistoryItem] = Field(default_factory=list)
    language: str = "hi-IN"

@app.get("/")
async def root():
    return FileResponse(Path(__file__).with_name("index.html"))

@app.get("/health")
async def health():
    return {
        "status": "ok",
        "primary_model": GEMINI_MODEL,
        "fallback_model": GEMINI_FALLBACK_MODEL,
        "api_key_configured": bool(GEMINI_API_KEY),
    }

def make_request_body(payload: ChatRequest):
    is_hindi = payload.language.lower().startswith(("hi", "hing"))
    language_instruction = (
        "Reply in simple Hindi or natural Hinglish, matching the user's language. "
        "Use short sentences suitable for spoken playback."
        if is_hindi else
        "Reply in clear, simple English. Use short sentences suitable for spoken playback."
    )
    system_instruction = (
        "You are SAATHI, a patient, respectful, voice-first digital guide for "
        "elderly people and first-time smartphone users in India. Answer general "
        "questions and questions about education, smartphone use, digital services "
        "and safety. Be direct and concise. Use numbered steps for instructions. "
        "Explain technical words simply. For money, OTP, UPI PIN, passwords, banking "
        "or personal data, emphasize safety and never ask the user to reveal secrets. "
        "Never claim you operated the user's phone, sent messages, made calls or "
        "completed transactions. If uncertain, say so and suggest official verification. "
        + language_instruction
    )
    contents = []
    for item in payload.history[-8:]:
        role = "user" if item.role.lower() == "user" else "model"
        text = item.text.strip()
        if text:
            contents.append({"role": role, "parts": [{"text": text[:3000]}]})
    contents.append({"role": "user", "parts": [{"text": payload.message.strip()}]})
    return {
        "system_instruction": {"parts": [{"text": system_instruction}]},
        "contents": contents,
        "generationConfig": {"temperature": 0.5, "maxOutputTokens": 700},
    }

async def call_gemini(client: httpx.AsyncClient, model: str, body: dict):
    url = f"{GEMINI_API_BASE}/{model}:generateContent"
    response = await client.post(
        url,
        headers={
            "x-goog-api-key": GEMINI_API_KEY,
            "Content-Type": "application/json",
        },
        json=body,
    )
    if response.status_code >= 400:
        try:
            detail = response.json().get("error", {}).get("message", response.text)
        except Exception:
            detail = response.text
        raise RuntimeError(
            f"Gemini {model} returned HTTP {response.status_code}: {str(detail)[:500]}"
        )
    data = response.json()
    candidates = data.get("candidates", [])
    parts = candidates[0].get("content", {}).get("parts", []) if candidates else []
    answer = "\n".join(p.get("text", "") for p in parts if p.get("text")).strip()
    if not answer:
        raise RuntimeError(f"Gemini {model} returned an empty answer.")
    return answer

@app.post("/chat")
async def chat(payload: ChatRequest):
    if not GEMINI_API_KEY:
        raise HTTPException(
            status_code=503,
            detail="Gemini API key missing hai. Backend .env file mein GEMINI_API_KEY set karein.",
        )

    body = make_request_body(payload)
    timeout = httpx.Timeout(connect=10.0, read=35.0, write=15.0, pool=10.0)
    models = [GEMINI_MODEL]
    if GEMINI_FALLBACK_MODEL and GEMINI_FALLBACK_MODEL != GEMINI_MODEL:
        models.append(GEMINI_FALLBACK_MODEL)

    last_error = "Gemini service temporarily unavailable."
    async with httpx.AsyncClient(timeout=timeout) as client:
        for model in models:
            for attempt in range(2):
                try:
                    answer = await call_gemini(client, model, body)
                    return {"reply": answer, "model": model}
                except RuntimeError as exc:
                    last_error = str(exc)
                    retryable = any(
                        code in last_error
                        for code in ("HTTP 429", "HTTP 500", "HTTP 502", "HTTP 503", "HTTP 504")
                    )
                    if retryable and attempt == 0:
                        await asyncio.sleep(1)
                        continue
                    if retryable:
                        break
                    raise HTTPException(status_code=502, detail=last_error)
                except httpx.TimeoutException:
                    last_error = f"Gemini {model} timed out."
                    if attempt == 0:
                        await asyncio.sleep(0.5)
                        continue
                    break
                except httpx.RequestError as exc:
                    last_error = f"Network connection to Gemini failed: {str(exc)[:250]}"
                    if attempt == 0:
                        await asyncio.sleep(0.5)
                        continue
                    break

    raise HTTPException(
        status_code=503,
        detail=(
            "SAATHI ki AI service abhi busy hai. Internet check karke 10-15 seconds "
            "baad dobara try karein. Technical detail: " + last_error[:350]
        ),
    )
