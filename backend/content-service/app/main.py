import base64
import json
import logging
import os
import re
import shutil
import uuid
from pathlib import Path
from typing import Dict, List, Optional, Tuple
import httpx
from fastapi import BackgroundTasks, Depends, FastAPI, File, Form, HTTPException, Query, UploadFile, status
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from sqlalchemy import inspect, or_, text
from sqlalchemy.orm import Session
from .auth import TokenUser, get_current_user, get_optional_user
from .database import Base, engine, get_db
from .models import Content
from .schemas import (
    ContentCategory,
    ContentCreateRequest,
    ContentDeleteResponse,
    ContentListResponse,
    ContentResponse,
    ContentUpdateRequest,
    PersonalizedFeedItem,
    PersonalizedFeedResponse,
    RoutePointSchema,
    UploadResponse,
    VehicleIdentifyRequest,
    VehicleIdentifyResponse,
    VehicleRarity,
)

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("content-service")

Base.metadata.create_all(bind=engine)


def _ensure_media_columns() -> None:
    inspector = inspect(engine)
    if "contents" not in inspector.get_table_names():
        return
    existing = {col["name"] for col in inspector.get_columns("contents")}
    with engine.begin() as conn:
        if "media_urls_json" not in existing:
            conn.execute(text("ALTER TABLE contents ADD COLUMN media_urls_json TEXT"))
        if "video_url" not in existing:
            conn.execute(text("ALTER TABLE contents ADD COLUMN video_url VARCHAR(255)"))
        if "route_points_json" not in existing:
            conn.execute(text("ALTER TABLE contents ADD COLUMN route_points_json TEXT"))


_ensure_media_columns()

UPLOAD_DIR = Path(os.getenv("UPLOAD_DIR", "/app/uploads"))
UPLOAD_DIR.mkdir(parents=True, exist_ok=True)
IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp"}
VIDEO_EXTENSIONS = {".mp4", ".mov", ".webm", ".mkv"}
ALLOWED_EXTENSIONS = IMAGE_EXTENSIONS | VIDEO_EXTENSIONS

POKEDEX_CATALOG = [
    # --- Carros (LEGENDARY / EPIC / RARE / COMMON) ---
    {"make": "Porsche", "model": "911 GT3 RS", "year": 2024, "category": "CAR_SPOTTING", "rarity": VehicleRarity.LEGENDARY,
     "identity_tokens": ["porsche", "gt3 rs", "gt3", "911 gt3", "gt2 rs", "carrera gt"]},
    {"make": "Porsche", "model": "911 Carrera", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["porsche", "911", "carrera", "taycan", "cayman", "boxster", "turbo s"]},
    {"make": "Ferrari", "model": "F40", "year": 1990, "category": "CAR_SPOTTING", "rarity": VehicleRarity.LEGENDARY,
     "identity_tokens": ["ferrari", "f40", "laferrari", "enzo", "sf90", "812", "488", "296", "f8", "pista"]},
    {"make": "Lamborghini", "model": "Huracán STO", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.LEGENDARY,
     "identity_tokens": ["lamborghini", "huracan", "huracán", "aventador", "revuelto", "gallardo", "sto", "svj"]},
    {"make": "McLaren", "model": "720S", "year": 2022, "category": "CAR_SPOTTING", "rarity": VehicleRarity.LEGENDARY,
     "identity_tokens": ["mclaren", "720s", "765lt", "p1", "senna", "570s", "600lt", "artura"]},
    {"make": "BMW", "model": "M3 Competition", "year": 2024, "category": "CAR_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["bmw m", "m3", "m4", "m2", "m5", "m8", "competition", "csl"]},
    {"make": "Mercedes-AMG", "model": "GT R", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["mercedes-amg", "amg", "c63", "e63", "a45", "gt r", "gtr pro", "sls", "mercedes"]},
    {"make": "Audi", "model": "RS6 Avant", "year": 2024, "category": "CAR_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["audi rs", "rs6", "rs3", "rs4", "rs5", "rs7", "r8", "quattro", "audi"]},
    {"make": "Nissan", "model": "GT-R Nismo", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["nissan", "gt-r", "gtr", "nismo", "skyline", "r34", "r35", "350z", "370z"]},
    {"make": "Toyota", "model": "GR Supra", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["toyota", "supra", "gr supra", "gr yaris", "gr86", "ae86", "celica"]},
    {"make": "Honda", "model": "Civic Type R", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["honda", "type r", "type-r", "civic", "s2000", "nsx", "integra", "vtec"]},
    {"make": "Mazda", "model": "MX-5 Miata", "year": 2022, "category": "CAR_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["mazda", "mx-5", "mx5", "miata", "rx-7", "rx7", "rx-8"]},
    {"make": "Ford", "model": "Mustang GT", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["ford", "mustang", "shelby", "gt500", "focus rs", "fiesta st"]},
    {"make": "Volkswagen", "model": "Golf GTI Clubsport", "year": 2023, "category": "CAR_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["volkswagen", "vw", "golf", "gti", "golf r", "scirocco", "clubsport"]},
    {"make": "Subaru", "model": "Impreza WRX STI", "year": 2021, "category": "CAR_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["subaru", "impreza", "wrx", "sti", "brz"]},
    {"make": "Renault", "model": "Clio RS", "year": 2021, "category": "CAR_SPOTTING", "rarity": VehicleRarity.COMMON,
     "identity_tokens": ["renault", "clio", "megane", "mégane", "alpine"]},
    {"make": "BMW", "model": "Série 3", "year": 2022, "category": "CAR_SPOTTING", "rarity": VehicleRarity.COMMON,
     "identity_tokens": ["bmw", "320d", "330i", "120d"]},
    # --- Motas (LEGENDARY / EPIC / RARE / COMMON) ---
    {"make": "Ducati", "model": "Panigale V4 R", "year": 2024, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.LEGENDARY,
     "identity_tokens": ["ducati", "panigale", "v4", "v4r", "v4s", "streetfighter", "multistrada", "monster"]},
    {"make": "MV Agusta", "model": "Superveloce 800", "year": 2023, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.LEGENDARY,
     "identity_tokens": ["mv agusta", "superveloce", "brutale", "f4", "dragster"]},
    {"make": "Yamaha", "model": "YZF-R1M", "year": 2024, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["yamaha", "r1", "r1m", "yzf-r1", "yzf", "r6", "r7"]},
    {"make": "BMW Motorrad", "model": "S 1000 RR", "year": 2024, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["bmw motorrad", "s1000rr", "s 1000 rr", "s1000", "m1000rr", "r1250gs", "gs 1250", "bmw"]},
    {"make": "Kawasaki", "model": "Ninja H2", "year": 2023, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["kawasaki", "ninja", "h2", "zx-10r", "zx10r", "zx-6r", "z900"]},
    {"make": "Aprilia", "model": "RSV4 Factory", "year": 2024, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["aprilia", "rsv4", "tuono", "rs 660", "rs660"]},
    {"make": "Yamaha", "model": "MT-07", "year": 2023, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["mt-07", "mt07", "mt-09", "mt09", "tracer", "tenere", "ténéré"]},
    {"make": "Triumph", "model": "Street Triple 765 RS", "year": 2023, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.RARE,
     "identity_tokens": ["triumph", "street triple", "speed triple", "daytona", "bonneville", "tiger"]},
    {"make": "Honda", "model": "CBR1000RR-R Fireblade", "year": 2023, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.EPIC,
     "identity_tokens": ["fireblade", "cbr1000", "cbr600", "cbr", "africa twin"]},
    {"make": "Honda", "model": "CB500F", "year": 2022, "category": "MOTO_SPOTTING", "rarity": VehicleRarity.COMMON,
     "identity_tokens": ["honda", "cb500", "cb650", "hornet", "pcx", "forza"]},
]


def _contains_token(text: str, token: str) -> bool:
    pattern = r"(?<![a-z0-9])" + re.escape(token.lower()) + r"(?![a-z0-9])"
    return re.search(pattern, text) is not None

SOCIAL_SERVICE_URL = os.getenv("SOCIAL_SERVICE_URL", "http://social-service:8003")
ANALYTICS_SERVICE_URL = os.getenv("ANALYTICS_SERVICE_URL", "http://analytics-service:8004")
USER_SERVICE_URL = os.getenv("USER_SERVICE_URL", "http://user-service:8001")
NOTIFICATION_SERVICE_URL = os.getenv("NOTIFICATION_SERVICE_URL", "http://notification-service:8005")
GEMINI_PLACEHOLDER = "SUBSTITUIR_PELA_TUA_GEMINI_API_KEY"
GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-3.5-flash-lite").strip() or "gemini-3.5-flash-lite"

app = FastAPI(title="ApexDex Content Service", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.mount("/uploads", StaticFiles(directory=str(UPLOAD_DIR)), name="uploads")


async def _fetch_social_stats(content_ids: List[int]) -> Tuple[Dict[int, dict], bool]:
    if not content_ids:
        return {}, False
    try:
        async with httpx.AsyncClient(timeout=2.0) as client:
            resp = await client.post(
                f"{SOCIAL_SERVICE_URL}/stats/contents/summary",
                json={"content_ids": content_ids},
            )
            resp.raise_for_status()
            data = resp.json()
            per_content = data.get("per_content", {})
            return {int(k): v for k, v in per_content.items()}, False
    except Exception as exc:
        logger.warning("Graceful degradation: social-service indisponível (%s)", exc)
        return {}, True


async def _fetch_view_counts(content_ids: List[int]) -> Tuple[Dict[int, int], bool]:
    if not content_ids:
        return {}, False
    try:
        async with httpx.AsyncClient(timeout=2.0) as client:
            resp = await client.post(
                f"{ANALYTICS_SERVICE_URL}/analytics/views/summary",
                json={"content_ids": content_ids},
            )
            resp.raise_for_status()
            data = resp.json()
            counts = data.get("views_by_content", {})
            return {int(k): int(v) for k, v in counts.items()}, False
    except Exception as exc:
        logger.warning("Graceful degradation: analytics-service indisponível (%s)", exc)
        return {}, True


def _parse_media_urls(raw_json: Optional[str], fallback_image: Optional[str]) -> List[str]:
    urls: List[str] = []
    if raw_json:
        try:
            parsed = json.loads(raw_json)
            if isinstance(parsed, list):
                urls = [str(u) for u in parsed if isinstance(u, str) and u.strip()]
        except Exception:
            urls = []
    if not urls and fallback_image:
        urls = [fallback_image]
    return urls


def _parse_route_points(raw_json: Optional[str]) -> List[RoutePointSchema]:
    if not raw_json:
        return []
    try:
        parsed = json.loads(raw_json)
        if not isinstance(parsed, list):
            return []
        result: List[RoutePointSchema] = []
        for item in parsed[:500]:
            if isinstance(item, dict) and "lat" in item and "lng" in item:
                result.append(RoutePointSchema(**item))
        return result
    except Exception:
        return []


def _serialize_route_points(
    raw_json: Optional[str],
    points: Optional[List[RoutePointSchema]],
) -> Optional[str]:
    if points:
        trimmed = points[:500]
        return json.dumps([p.model_dump(exclude_none=True) for p in trimmed])
    if raw_json and raw_json.strip():
        return raw_json.strip()
    return None


def _build_content_response(
    content: Content,
    social_stats: Dict[int, dict],
    view_counts: Dict[int, int],
) -> ContentResponse:
    stats = social_stats.get(content.id, {})
    media_urls = _parse_media_urls(content.media_urls_json, content.image_url)
    primary_image = content.image_url or (media_urls[0] if media_urls else None)
    parsed_route_points = _parse_route_points(content.route_points_json)
    return ContentResponse(
        id=content.id,
        author_id=content.author_id,
        author_username=content.author_username,
        title=content.title,
        description=content.description,
        category=content.category,
        capture_mode=content.capture_mode,
        image_url=primary_image,
        media_urls=media_urls,
        video_url=content.video_url,
        latitude=content.latitude,
        longitude=content.longitude,
        location_name=content.location_name,
        distance_km=content.distance_km or 0.0,
        avg_speed_kmh=content.avg_speed_kmh or 0.0,
        max_g_force=content.max_g_force or 0.0,
        road_smoothness=content.road_smoothness or 0.0,
        route_points_json=content.route_points_json,
        route_points=parsed_route_points,
        vehicle_make=content.vehicle_make,
        vehicle_model=content.vehicle_model,
        vehicle_year=content.vehicle_year,
        rarity=content.rarity,
        likes_count=int(stats.get("likes_count", 0)),
        comments_count=int(stats.get("comments_count", 0)),
        ratings_count=int(stats.get("ratings_count", 0)),
        avg_rating=float(stats.get("avg_rating", 0.0)),
        views_count=int(view_counts.get(content.id, 0)),
        created_at=content.created_at,
    )


async def _enrich_contents(contents: List[Content]) -> Tuple[List[ContentResponse], List[str]]:
    ids = [c.id for c in contents]
    social_stats, social_degraded = await _fetch_social_stats(ids)
    view_counts, analytics_degraded = await _fetch_view_counts(ids)

    degraded: List[str] = []
    if social_degraded:
        degraded.append("social-service")
    if analytics_degraded:
        degraded.append("analytics-service")

    enriched = [_build_content_response(c, social_stats, view_counts) for c in contents]
    return enriched, degraded


def _parse_csv_list(raw: Optional[str]) -> List[str]:
    if not raw:
        return []
    return [part.strip() for part in raw.split(",") if part.strip()]


@app.get("/health")
def health():
    return {"status": "ok", "service": "content-service"}


@app.post("/contents/upload", response_model=UploadResponse, status_code=status.HTTP_201_CREATED)
async def upload_image(
    file: UploadFile = File(...),
    _user: Optional[TokenUser] = Depends(get_optional_user),
):
    ext = Path(file.filename or "").suffix.lower()
    if ext not in ALLOWED_EXTENSIONS:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Formato de ficheiro inválido. Usa JPG, PNG, WEBP, MP4, MOV ou WEBM.",
        )

    safe_filename = f"{uuid.uuid4().hex}{ext}"
    dest = UPLOAD_DIR / safe_filename
    with dest.open("wb") as buffer:
        shutil.copyfileobj(file.file, buffer)

    media_type = "video" if ext in VIDEO_EXTENSIONS else "image"
    return UploadResponse(filename=safe_filename, image_url=f"/uploads/{safe_filename}", media_type=media_type)


def _get_valid_gemini_api_key() -> Optional[str]:
    raw = os.getenv("GEMINI_API_KEY", "").strip()
    if not raw or raw == GEMINI_PLACEHOLDER or raw.upper().startswith("SUBSTITUIR"):
        return None
    return raw


def _parse_text_list_field(raw: Optional[str]) -> List[str]:
    if not raw or not raw.strip():
        return []
    stripped = raw.strip()
    if stripped.startswith("["):
        try:
            parsed = json.loads(stripped)
            if isinstance(parsed, list):
                return [str(item).strip() for item in parsed if str(item).strip()]
        except Exception:
            pass
    parts = re.split(r"[\n,;]+", stripped)
    return [part.strip() for part in parts if part.strip()]


def _normalize_rarity(raw: Optional[str]) -> VehicleRarity:
    upper = (raw or "").strip().upper()
    if upper in ("COMMON", "RARE", "EPIC", "LEGENDARY"):
        return VehicleRarity(upper)
    return VehicleRarity.COMMON


async def _identify_vehicle_with_gemini(
    image_bytes: bytes,
    mime_type: str,
    target_category: str,
    ocr_tokens: List[str],
    hint_text: str,
) -> Optional[VehicleIdentifyResponse]:
    api_key = _get_valid_gemini_api_key()
    if not api_key:
        return None

    model_name = os.getenv("GEMINI_MODEL", GEMINI_MODEL).strip() or "gemini-3.5-flash-lite"
    endpoint = f"https://generativelanguage.googleapis.com/v1beta/models/{model_name}:generateContent"
    category_desc = "motociclo (MOTO_SPOTTING)" if target_category == "MOTO_SPOTTING" else "automóvel (CAR_SPOTTING)"
    extra_hints = []
    if ocr_tokens:
        extra_hints.append(f"Texto OCR auxiliar detetado na imagem: {', '.join(ocr_tokens[:8])}.")
    if hint_text:
        extra_hints.append(f"Pista textual do utilizador: {hint_text}.")
    extra_block = ("\n" + "\n".join(extra_hints)) if extra_hints else ""

    prompt = (
        f"És um especialista automóvel e de motociclismo para a app ApexDex (categoria esperada: {category_desc}). "
        "Analisa a imagem fornecida e identifica o veículo real visível na fotografia.\n"
        "Regras obrigatórias:\n"
        "1. Devolve APENAS um objeto JSON válido com exatamente estas chaves:\n"
        '   {"is_exact_match": bool, "brand": str, "model": str, "year": int | null, '
        '"rarity": "COMMON" | "RARE" | "EPIC" | "LEGENDARY", "confidence": float, "notes": str}\n'
        "2. Critérios de raridade consistentes:\n"
        "   - COMMON: utilitários, citadinos ou compactos de produção em massa (ex.: Renault Clio, VW Golf base, Honda CB500F).\n"
        "   - RARE: hot-hatches, desportivos de entrada ou clássicos acessíveis (ex.: Golf GTI, Civic Type R, Mazda MX-5, Mustang GT, Yamaha MT-07).\n"
        "   - EPIC: desportivos de alta performance e superbikes topo de gama (ex.: BMW M3/M4, Mercedes-AMG GT, Audi RS6, Nissan GT-R, Porsche 911 Carrera, Ducati Panigale V4, Yamaha R1M).\n"
        "   - LEGENDARY: supercarros, hipercarros, clássicos icónicos raros ou edições limitadas (ex.: Ferrari F40, Porsche 911 GT3 RS, Lamborghini Huracán STO, McLaren 720S, Ducati Panigale V4 R).\n"
        "3. Honestidade: se não houver um veículo claro na foto ou não conseguires identificar a marca/modelo com confiança razoável, "
        'define "is_exact_match": false, "brand": "", "model": "", "year": null e explica brevemente em português (PT-PT) no campo "notes".\n'
        '4. "confidence" deve estar entre 0.0 e 0.99; "year" deve ser o ano aproximado do modelo (ou null se incerto); '
        '"notes" deve ser uma nota curta (máx. 140 carateres) em Português (PT-PT).'
        f"{extra_block}"
    )

    body = {
        "contents": [
            {
                "parts": [
                    {"text": prompt},
                    {
                        "inline_data": {
                            "mime_type": mime_type,
                            "data": base64.b64encode(image_bytes).decode("ascii"),
                        }
                    },
                ]
            }
        ],
        "generationConfig": {
            "temperature": 0.15,
            "response_mime_type": "application/json",
        },
    }

    try:
        async with httpx.AsyncClient(timeout=15.0) as client:
            resp = await client.post(endpoint, params={"key": api_key}, json=body)
            if resp.status_code != 200:
                logger.warning(
                    "Graceful degradation: Gemini API devolveu HTTP %s (%s)",
                    resp.status_code,
                    resp.text[:240],
                )
                return None
            payload = resp.json()
            candidates = payload.get("candidates") or []
            if not candidates:
                return None
            parts = (candidates[0].get("content") or {}).get("parts") or []
            raw_text = "".join(str(p.get("text", "")) for p in parts).strip()
            if raw_text.startswith("```"):
                raw_text = re.sub(r"^```(?:json)?\s*", "", raw_text)
                raw_text = re.sub(r"\s*```$", "", raw_text)
            parsed = json.loads(raw_text)
            if not isinstance(parsed, dict):
                return None

            brand = str(parsed.get("brand") or "").strip() or None
            model = str(parsed.get("model") or "").strip() or None
            raw_year = parsed.get("year")
            year: Optional[int] = None
            if isinstance(raw_year, int) and 1900 <= raw_year <= 2030:
                year = raw_year
            elif isinstance(raw_year, str) and raw_year.strip().isdigit():
                y_val = int(raw_year.strip())
                if 1900 <= y_val <= 2030:
                    year = y_val

            rarity = _normalize_rarity(parsed.get("rarity"))
            try:
                confidence = max(0.0, min(0.99, round(float(parsed.get("confidence", 0.75)), 2)))
            except Exception:
                confidence = 0.75
            is_exact = bool(parsed.get("is_exact_match", False)) and bool(brand)
            notes = str(parsed.get("notes") or "").strip()[:220] or None
            type_label = "Motociclo" if target_category == "MOTO_SPOTTING" else "Automóvel"

            return VehicleIdentifyResponse(
                vehicle_make=brand if is_exact else None,
                vehicle_model=model if is_exact else None,
                vehicle_year=year if is_exact else None,
                brand=brand if is_exact else None,
                model=model if is_exact else None,
                year=year if is_exact else None,
                rarity=rarity,
                confidence=confidence,
                is_exact_match=is_exact,
                detected_type_label=type_label,
                ocr_text_detected=ocr_tokens[:6],
                matched_labels=[lbl for lbl in [brand, model] if lbl],
                notes=notes,
                source=model_name,
            )
    except Exception as exc:
        logger.warning("Graceful degradation: falha ao chamar Gemini API (%s)", exc)
        return None


@app.post("/contents/identify", response_model=VehicleIdentifyResponse)
async def identify_vehicle(
    image: Optional[UploadFile] = File(None),
    category: str = Form("CAR_SPOTTING"),
    ocr_text: Optional[str] = Form(None),
    hint: Optional[str] = Form(None),
    labels: Optional[str] = Form(None),
):
    target_category = (
        "MOTO_SPOTTING"
        if (category or "").strip().upper() == ContentCategory.MOTO_SPOTTING.value
        else "CAR_SPOTTING"
    )
    normalized_labels = [lbl.lower() for lbl in _parse_text_list_field(labels)]
    normalized_ocr = _parse_text_list_field(ocr_text)
    hint_text = (hint or "").strip()

    # 1. Tenta visão real com Google Gemini 3.5 Flash Lite quando existe imagem e chave válida
    gemini_configured = _get_valid_gemini_api_key() is not None
    if image is not None and gemini_configured:
        try:
            image_bytes = await image.read()
            if image_bytes and len(image_bytes) <= 10 * 1024 * 1024:
                mime_type = (image.content_type or "").strip().lower()
                if not mime_type.startswith("image/"):
                    ext = Path(image.filename or "").suffix.lower()
                    mime_type = {
                        ".png": "image/png",
                        ".webp": "image/webp",
                    }.get(ext, "image/jpeg")
                gemini_result = await _identify_vehicle_with_gemini(
                    image_bytes=image_bytes,
                    mime_type=mime_type,
                    target_category=target_category,
                    ocr_tokens=normalized_ocr,
                    hint_text=hint_text,
                )
                if gemini_result is not None:
                    return gemini_result
        except Exception as exc:
            logger.warning("Graceful degradation: erro ao ler imagem para Gemini (%s)", exc)

    # 2. Degradação Graciosa: catálogo Pokédex local + OCR/pistas (nunca devolve 500 nem inventa modelos)
    identity_corpus = " ".join(
        [tok.lower() for tok in normalized_ocr]
        + ([hint_text.lower()] if hint_text else [])
        + normalized_labels
    )
    visual_corpus = " ".join(normalized_labels)

    candidates = [item for item in POKEDEX_CATALOG if item["category"] == target_category]
    if not candidates:
        candidates = POKEDEX_CATALOG

    best_entry = None
    best_score = 0.0
    best_matches: List[str] = []

    for entry in candidates:
        score = 0.0
        matches: List[str] = []
        make_l = entry["make"].lower()
        model_l = entry["model"].lower()

        if _contains_token(identity_corpus, make_l):
            score += 6.0
            matches.append(entry["make"])
        if _contains_token(identity_corpus, model_l):
            score += 9.0
            matches.append(entry["model"])

        for tok in entry["identity_tokens"]:
            if _contains_token(identity_corpus, tok):
                weight = 6.0 if (" " in tok or len(tok) >= 4) else 4.5
                score += weight
                if tok not in [m.lower() for m in matches]:
                    matches.append(tok.upper() if len(tok) <= 4 else tok.title())

        if score > best_score:
            best_score = score
            best_entry = entry
            best_matches = matches

    # Regra de honestidade: só devolve marca/modelo concreto se houver correspondência real de identidade (OCR/pista)
    if best_entry is not None and best_score >= 4.5:
        confidence = min(0.95, round(0.72 + min(best_score, 15.0) * 0.015, 2))
        type_label = "Motociclo" if target_category == "MOTO_SPOTTING" else "Automóvel"
        return VehicleIdentifyResponse(
            vehicle_make=best_entry["make"],
            vehicle_model=best_entry["model"],
            vehicle_year=best_entry["year"],
            brand=best_entry["make"],
            model=best_entry["model"],
            year=best_entry["year"],
            rarity=best_entry["rarity"],
            confidence=confidence,
            is_exact_match=True,
            detected_type_label=type_label,
            ocr_text_detected=normalized_ocr[:6],
            matched_labels=best_matches[:5],
            notes="Identificado via fallback local (OCR/catálogo Pokédex).",
            source="local_fallback",
        )

    is_moto = target_category == "MOTO_SPOTTING" or any(
        _contains_token(visual_corpus, kw) for kw in ["motorcycle", "motorbike", "superbike", "scooter"]
    )
    if is_moto:
        if any(kw in visual_corpus for kw in ["racing", "superbike", "sportbike", "motorsport"]):
            detected_type = "Motociclo Desportivo"
            estimated_rarity = VehicleRarity.RARE
        else:
            detected_type = "Motociclo"
            estimated_rarity = VehicleRarity.COMMON
    else:
        if any(kw in visual_corpus for kw in ["supercar", "race car", "formula", "spoiler"]):
            detected_type = "Automóvel Superdesportivo"
            estimated_rarity = VehicleRarity.EPIC
        elif any(kw in visual_corpus for kw in ["sports car", "coupe", "convertible", "roadster", "classic", "vintage"]):
            detected_type = "Automóvel Desportivo"
            estimated_rarity = VehicleRarity.RARE
        else:
            detected_type = "Automóvel"
            estimated_rarity = VehicleRarity.COMMON

    fallback_note = (
        "Chave Gemini por configurar no servidor — confirma a marca/modelo abaixo."
        if not gemini_configured
        else "Modo fallback local ativo — confirma a marca/modelo no catálogo abaixo."
    )

    return VehicleIdentifyResponse(
        vehicle_make=None,
        vehicle_model=None,
        vehicle_year=None,
        brand=None,
        model=None,
        year=None,
        rarity=estimated_rarity,
        confidence=0.55,
        is_exact_match=False,
        detected_type_label=detected_type,
        ocr_text_detected=normalized_ocr[:6],
        matched_labels=normalized_labels[:4],
        notes=fallback_note,
        source="local_fallback",
    )


async def _notify_followers_new_content(
    author_id: int,
    author_username: str,
    content_id: int,
    title: str,
) -> None:
    try:
        async with httpx.AsyncClient(timeout=2.5) as client:
            f_resp = await client.get(f"{USER_SERVICE_URL}/users/{author_id}/followers")
            if f_resp.status_code != 200:
                return
            followers = f_resp.json()
            if not isinstance(followers, list):
                return
            for follower in followers:
                fid = follower.get("id")
                if not fid or int(fid) == author_id:
                    continue
                try:
                    await client.post(
                        f"{NOTIFICATION_SERVICE_URL}/notifications",
                        json={
                            "user_id": int(fid),
                            "actor_id": author_id,
                            "actor_username": author_username,
                            "type": "NEW_CONTENT",
                            "title": "Nova publicação",
                            "message": f"{author_username} publicou \"{title[:60]}\".",
                            "reference_id": content_id,
                        },
                    )
                except Exception as inner_exc:
                    logger.warning("Graceful degradation: falha ao notificar seguidor %s (%s)", fid, inner_exc)
    except Exception as exc:
        logger.warning("Graceful degradation: falha ao obter seguidores para notificação (%s)", exc)


@app.post("/contents", response_model=ContentResponse, status_code=status.HTTP_201_CREATED)
def create_content(
    payload: ContentCreateRequest,
    background_tasks: BackgroundTasks,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    clean_media = [u.strip() for u in payload.media_urls if u and u.strip()]
    primary_image = payload.image_url or (clean_media[0] if clean_media else None)
    if primary_image and primary_image not in clean_media:
        clean_media = [primary_image] + clean_media

    content = Content(
        author_id=current_user.id,
        author_username=current_user.username,
        title=payload.title.strip(),
        description=payload.description.strip(),
        category=payload.category.value,
        capture_mode=payload.capture_mode.value,
        image_url=primary_image,
        media_urls_json=json.dumps(clean_media) if clean_media else None,
        video_url=payload.video_url,
        latitude=payload.latitude,
        longitude=payload.longitude,
        location_name=payload.location_name,
        distance_km=payload.distance_km or 0.0,
        avg_speed_kmh=payload.avg_speed_kmh or 0.0,
        max_g_force=payload.max_g_force or 0.0,
        road_smoothness=payload.road_smoothness or 0.0,
        route_points_json=_serialize_route_points(payload.route_points_json, payload.route_points),
        vehicle_make=payload.vehicle_make,
        vehicle_model=payload.vehicle_model,
        vehicle_year=payload.vehicle_year,
        rarity=payload.rarity.value if payload.rarity else None,
    )
    db.add(content)
    db.commit()
    db.refresh(content)
    background_tasks.add_task(
        _notify_followers_new_content,
        current_user.id,
        current_user.username,
        content.id,
        content.title,
    )
    return _build_content_response(content, {}, {})


@app.get("/contents/feed/personalized", response_model=PersonalizedFeedResponse)
async def get_personalized_feed(
    interests: Optional[str] = Query(default=None, description="Categorias separadas por vírgula"),
    following_ids: Optional[str] = Query(default=None, description="IDs de utilizadores seguidos separados por vírgula"),
    limit: int = Query(default=20, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    current_user: Optional[TokenUser] = Depends(get_optional_user),
    db: Session = Depends(get_db),
):
    interest_set = {i.upper() for i in _parse_csv_list(interests)}
    following_set: set[int] = set()
    for raw_id in _parse_csv_list(following_ids):
        if raw_id.isdigit():
            following_set.add(int(raw_id))

    degraded: List[str] = []

    if current_user is not None and (not interest_set or not following_set):
        try:
            async with httpx.AsyncClient(timeout=2.0) as client:
                if not interest_set:
                    u_resp = await client.get(f"{USER_SERVICE_URL}/users/{current_user.id}")
                    if u_resp.status_code == 200:
                        interest_set = {str(x).upper() for x in u_resp.json().get("interests", [])}
                if not following_set:
                    f_resp = await client.get(f"{USER_SERVICE_URL}/users/{current_user.id}/following")
                    if f_resp.status_code == 200:
                        following_set = {int(u["id"]) for u in f_resp.json()}
        except Exception as exc:
            logger.warning("Graceful degradation: user-service indisponível no feed (%s)", exc)
            degraded.append("user-service")

    all_contents = db.query(Content).order_by(Content.created_at.desc()).all()
    enriched, downstream_degraded = await _enrich_contents(all_contents)
    degraded.extend(downstream_degraded)

    scored_items: List[PersonalizedFeedItem] = []
    for idx, item in enumerate(enriched):
        score = max(0.0, 10.0 - idx * 0.25)
        reasons: List[str] = []

        if item.author_id in following_set:
            score += 50.0
            reasons.append("following")
        if item.category.value in interest_set:
            score += 30.0
            reasons.append("interest")
        if item.avg_rating > 0:
            score += item.avg_rating * 3.0
        interactions = item.likes_count + item.comments_count + item.ratings_count
        score += min(interactions * 1.5, 20.0)

        scored_items.append(
            PersonalizedFeedItem(
                **item.model_dump(),
                relevance_score=round(score, 2),
                match_reasons=reasons if reasons else ["trending"],
            )
        )

    scored_items.sort(key=lambda x: (x.relevance_score, x.created_at), reverse=True)
    total = len(scored_items)
    sliced = scored_items[offset : offset + limit]
    return PersonalizedFeedResponse(
        items=sliced,
        total=total,
        degraded_services=list(dict.fromkeys(degraded)),
    )


@app.get("/contents", response_model=ContentListResponse)
async def list_contents(
    category: Optional[ContentCategory] = Query(default=None),
    q: Optional[str] = Query(default=None),
    sort_by: str = Query(default="recent", pattern="^(recent|rating|views|interactions)$"),
    user_id: Optional[int] = Query(default=None),
    enrich: bool = Query(default=True),
    limit: int = Query(default=20, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    db: Session = Depends(get_db),
):
    query = db.query(Content)
    if category is not None:
        query = query.filter(Content.category == category.value)
    if user_id is not None:
        query = query.filter(Content.author_id == user_id)
    if q and q.strip():
        term = f"%{q.strip()}%"
        query = query.filter(
            or_(
                Content.title.ilike(term),
                Content.description.ilike(term),
                Content.location_name.ilike(term),
                Content.vehicle_make.ilike(term),
                Content.vehicle_model.ilike(term),
            )
        )

    contents = query.order_by(Content.created_at.desc()).all()
    total = len(contents)
    if enrich:
        enriched, degraded = await _enrich_contents(contents)
    else:
        enriched = [_build_content_response(c, {}, {}) for c in contents]
        degraded = []

    if sort_by == "rating":
        enriched.sort(key=lambda x: (x.avg_rating, x.ratings_count, x.created_at), reverse=True)
    elif sort_by == "views":
        enriched.sort(key=lambda x: (x.views_count, x.created_at), reverse=True)
    elif sort_by == "interactions":
        enriched.sort(
            key=lambda x: (
                x.likes_count + x.comments_count + x.ratings_count,
                x.created_at,
            ),
            reverse=True,
        )

    sliced = enriched[offset : offset + limit]
    return ContentListResponse(items=sliced, total=total, degraded_services=degraded)


@app.get("/contents/{content_id}", response_model=ContentResponse)
async def get_content_detail(content_id: int, db: Session = Depends(get_db)):
    content = db.query(Content).filter(Content.id == content_id).first()
    if not content:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Conteúdo não encontrado.")

    enriched, _ = await _enrich_contents([content])
    return enriched[0]


async def _update_content_impl(
    content_id: int,
    payload: ContentUpdateRequest,
    current_user: TokenUser,
    db: Session,
) -> ContentResponse:
    content = db.query(Content).filter(Content.id == content_id).first()
    if not content:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Conteúdo não encontrado.")
    if content.author_id != current_user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Apenas o autor pode editar esta publicação.",
        )

    fields_set = payload.model_fields_set
    if "title" in fields_set and payload.title is not None:
        content.title = payload.title.strip()
    if "description" in fields_set and payload.description is not None:
        content.description = payload.description.strip()
    if "category" in fields_set and payload.category is not None:
        content.category = payload.category.value
    if "location_name" in fields_set:
        cleaned_loc = (payload.location_name or "").strip()
        content.location_name = cleaned_loc if cleaned_loc else None
    if "latitude" in fields_set:
        content.latitude = payload.latitude
    if "longitude" in fields_set:
        content.longitude = payload.longitude
    if "distance_km" in fields_set and payload.distance_km is not None:
        content.distance_km = payload.distance_km
    if "avg_speed_kmh" in fields_set and payload.avg_speed_kmh is not None:
        content.avg_speed_kmh = payload.avg_speed_kmh
    if "max_g_force" in fields_set and payload.max_g_force is not None:
        content.max_g_force = payload.max_g_force
    if "road_smoothness" in fields_set and payload.road_smoothness is not None:
        content.road_smoothness = payload.road_smoothness
    if "route_points" in fields_set or "route_points_json" in fields_set:
        content.route_points_json = _serialize_route_points(payload.route_points_json, payload.route_points)
    if "vehicle_make" in fields_set:
        cleaned_make = (payload.vehicle_make or "").strip()
        content.vehicle_make = cleaned_make if cleaned_make else None
    if "vehicle_model" in fields_set:
        cleaned_model = (payload.vehicle_model or "").strip()
        content.vehicle_model = cleaned_model if cleaned_model else None
    if "vehicle_year" in fields_set:
        content.vehicle_year = payload.vehicle_year
    if "rarity" in fields_set:
        content.rarity = payload.rarity.value if payload.rarity else None
    if "media_urls" in fields_set and payload.media_urls is not None:
        clean_media = [u.strip() for u in payload.media_urls if u and u.strip()]
        content.media_urls_json = json.dumps(clean_media) if clean_media else None
        content.image_url = payload.image_url or (clean_media[0] if clean_media else None)
    elif "image_url" in fields_set:
        content.image_url = payload.image_url
    if "video_url" in fields_set:
        content.video_url = payload.video_url

    db.commit()
    db.refresh(content)
    enriched, _ = await _enrich_contents([content])
    return enriched[0]


@app.put("/contents/{content_id}", response_model=ContentResponse)
async def update_content_put(
    content_id: int,
    payload: ContentUpdateRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    return await _update_content_impl(content_id, payload, current_user, db)


@app.patch("/contents/{content_id}", response_model=ContentResponse)
async def update_content_patch(
    content_id: int,
    payload: ContentUpdateRequest,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    return await _update_content_impl(content_id, payload, current_user, db)


@app.delete("/contents/{content_id}", response_model=ContentDeleteResponse)
def delete_content(
    content_id: int,
    current_user: TokenUser = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    content = db.query(Content).filter(Content.id == content_id).first()
    if not content:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Conteúdo não encontrado.")
    if content.author_id != current_user.id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Apenas o autor pode apagar esta publicação.",
        )

    db.delete(content)
    db.commit()
    return ContentDeleteResponse(deleted=True, id=content_id)
