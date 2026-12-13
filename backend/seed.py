#!/usr/bin/env python3
"""
ApexDex — Script de povoamento inicial (Seed) via API Gateway (http://localhost:8080).

Execução:
    python3 backend/seed.py
"""

import json
import os
import struct
import time
import urllib.error
import urllib.request
import uuid
import zlib
from typing import Any, Dict, List, Optional, Tuple

BASE_URL = os.getenv("APEXDEX_API_URL", "http://localhost:8080")


def make_png_bytes(width: int, height: int, rgb: Tuple[int, int, int]) -> bytes:
    """Gera uma imagem PNG mínima válida com cor sólida para testes de upload."""
    r, g, b = rgb
    raw_row = b"\x00" + bytes([r, g, b]) * width
    raw_data = raw_row * height
    compressed = zlib.compress(raw_data)

    def chunk(chunk_type: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(chunk_type + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + chunk_type + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", ihdr)
        + chunk(b"IDAT", compressed)
        + chunk(b"IEND", b"")
    )


def api_request(
    method: str,
    path: str,
    payload: Optional[Dict[str, Any]] = None,
    token: Optional[str] = None,
) -> Tuple[int, Any]:
    url = f"{BASE_URL}{path}"
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"

    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            body = resp.read().decode("utf-8")
            return resp.status, json.loads(body) if body else {}
    except urllib.error.HTTPError as err:
        body = err.read().decode("utf-8")
        try:
            parsed = json.loads(body)
        except Exception:
            parsed = {"detail": body}
        return err.code, parsed


def upload_sample_image(filename: str, rgb: Tuple[int, int, int], token: str) -> Optional[str]:
    boundary = f"----ApexDexBoundary{uuid.uuid4().hex}"
    png_bytes = make_png_bytes(64, 48, rgb)
    body = (
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="file"; filename="{filename}"\r\n'
        f"Content-Type: image/png\r\n\r\n"
    ).encode("utf-8") + png_bytes + f"\r\n--{boundary}--\r\n".encode("utf-8")

    req = urllib.request.Request(
        f"{BASE_URL}/api/contents/upload",
        data=body,
        headers={
            "Content-Type": f"multipart/form-data; boundary={boundary}",
            "Authorization": f"Bearer {token}",
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            data = json.loads(resp.read().decode("utf-8"))
            return data.get("image_url")
    except Exception as exc:
        print(f"[AVISO] Falha no upload de {filename}: {exc}")
        return None


def wait_for_gateway(max_attempts: int = 20) -> None:
    for attempt in range(1, max_attempts + 1):
        try:
            status_code, _ = api_request("GET", "/api/health")
            if status_code == 200:
                print(f"[OK] API Gateway ativo em {BASE_URL}")
                return
        except Exception:
            pass
        print(f"A aguardar API Gateway ({attempt}/{max_attempts})...")
        time.sleep(1.5)
    raise RuntimeError(f"API Gateway indisponível em {BASE_URL}")


def main() -> None:
    wait_for_gateway()

    users_spec = [
        {
            "username": "diogo_gt",
            "email": "diogo@apexdex.pt",
            "password": "Password123!",
            "full_name": "Diogo Almeida",
            "bio": "Piloto amador de serras portuguesas e colecionador de Porsche GT.",
            "interests": ["ROAD_TRIP", "CAR_SPOTTING", "SCENIC_SPOT"],
        },
        {
            "username": "sofia_riders",
            "email": "sofia@apexdex.pt",
            "password": "Password123!",
            "full_name": "Sofia Martins",
            "bio": "Duas rodas, curvas no Douro e Ducati Panigale ao fim de semana.",
            "interests": ["MOTO_SPOTTING", "ROAD_TRIP"],
        },
        {
            "username": "marco_classics",
            "email": "marco@apexdex.pt",
            "password": "Password123!",
            "full_name": "Marco Ferreira",
            "bio": "Caçador de JDM e clássicos dos anos 90 por Lisboa e Sintra.",
            "interests": ["CAR_SPOTTING", "SCENIC_SPOT"],
        },
        {
            "username": "ana_routes",
            "email": "ana@apexdex.pt",
            "password": "Password123!",
            "full_name": "Ana Carvalho",
            "bio": "Exploradora de miradouros e estradas nacionais de Norte a Sul.",
            "interests": ["SCENIC_SPOT", "ROAD_TRIP"],
        },
    ]

    users: Dict[str, Dict[str, Any]] = {}
    for spec in users_spec:
        code, resp = api_request("POST", "/api/auth/register", spec)
        if code == 201:
            users[spec["username"]] = {"token": resp["access_token"], "user": resp["user"]}
            print(f"[USER] Registado: {spec['username']} (id={resp['user']['id']})")
        elif code == 409:
            l_code, l_resp = api_request(
                "POST",
                "/api/auth/login",
                {"username": spec["username"], "password": spec["password"]},
            )
            if l_code != 200:
                raise RuntimeError(f"Erro no login de {spec['username']}: {l_resp}")
            users[spec["username"]] = {"token": l_resp["access_token"], "user": l_resp["user"]}
            print(f"[USER] Já existia (login OK): {spec['username']} (id={l_resp['user']['id']})")
        else:
            raise RuntimeError(f"Erro ao registar {spec['username']} ({code}): {resp}")

    # Follows entre utilizadores
    follow_pairs = [
        ("diogo_gt", "sofia_riders"),
        ("diogo_gt", "marco_classics"),
        ("sofia_riders", "diogo_gt"),
        ("sofia_riders", "ana_routes"),
        ("marco_classics", "diogo_gt"),
        ("ana_routes", "diogo_gt"),
        ("ana_routes", "sofia_riders"),
    ]
    for follower, target in follow_pairs:
        target_id = users[target]["user"]["id"]
        api_request("POST", f"/api/users/{target_id}/follow", token=users[follower]["token"])

    # Verificar se já existem conteúdos seeded
    _, existing_contents = api_request("GET", "/api/contents?limit=50")
    if existing_contents.get("total", 0) >= 8:
        print(f"[INFO] Já existem {existing_contents['total']} conteúdos. A saltar criação duplicada.")
        return

    contents_spec = [
        {
            "author": "diogo_gt",
            "color": (0, 113, 227),
            "filename": "serra_estrela_n339.png",
            "data": {
                "title": "Subida da Serra da Estrela pela N339",
                "description": "Saída da Covilhã ao nascer do sol até à Torre. Asfalto impecável, curvas rápidas e zero trânsito.",
                "category": "ROAD_TRIP",
                "capture_mode": "LIVE",
                "latitude": 40.3219,
                "longitude": -7.6131,
                "location_name": "Serra da Estrela — Torre (N339)",
                "distance_km": 42.6,
                "avg_speed_kmh": 64.8,
                "max_g_force": 0.94,
                "road_smoothness": 89.0,
                "route_points_json": json.dumps([
                    {"lat": 40.2801, "lng": -7.5042, "speed": 56.0, "g": 0.42},
                    {"lat": 40.2985, "lng": -7.5410, "speed": 69.5, "g": 0.78},
                    {"lat": 40.3140, "lng": -7.5890, "speed": 63.0, "g": 0.94},
                    {"lat": 40.3219, "lng": -7.6131, "speed": 52.0, "g": 0.51},
                ]),
                "vehicle_make": "Porsche",
                "vehicle_model": "911 GT3",
                "vehicle_year": 2023,
                "rarity": "EPIC",
            },
        },
        {
            "author": "sofia_riders",
            "color": (255, 107, 53),
            "filename": "n222_douro.png",
            "data": {
                "title": "N222 Peso da Régua ao Pinhão — O Clássico do Douro",
                "description": "Considerada uma das melhores estradas de condução do mundo. Curvas fluidas junto ao rio Douro.",
                "category": "ROAD_TRIP",
                "capture_mode": "LIVE",
                "latitude": 41.1904,
                "longitude": -7.5446,
                "location_name": "Estrada Nacional 222, Pinhão",
                "distance_km": 27.4,
                "avg_speed_kmh": 59.2,
                "max_g_force": 1.05,
                "road_smoothness": 92.5,
                "route_points_json": json.dumps([
                    {"lat": 41.1631, "lng": -7.7873, "speed": 58.0, "g": 0.60},
                    {"lat": 41.1742, "lng": -7.6612, "speed": 65.0, "g": 1.05},
                    {"lat": 41.1904, "lng": -7.5446, "speed": 54.0, "g": 0.48},
                ]),
                "vehicle_make": "Ducati",
                "vehicle_model": "Panigale V4 S",
                "vehicle_year": 2024,
                "rarity": "EPIC",
            },
        },
        {
            "author": "diogo_gt",
            "color": (30, 30, 35),
            "filename": "porsche_gt3_cascais.png",
            "data": {
                "title": "Porsche 911 GT3 RS (992) em Cascais",
                "description": "Avistado junto à Boca do Inferno em configuração Shark Blue com pacote Weissach.",
                "category": "CAR_SPOTTING",
                "capture_mode": "LOCAL",
                "latitude": 38.6914,
                "longitude": -9.4310,
                "location_name": "Boca do Inferno, Cascais",
                "distance_km": 0.0,
                "avg_speed_kmh": 0.0,
                "max_g_force": 0.0,
                "road_smoothness": 0.0,
                "vehicle_make": "Porsche",
                "vehicle_model": "911 GT3 RS",
                "vehicle_year": 2024,
                "rarity": "LEGENDARY",
            },
        },
        {
            "author": "marco_classics",
            "color": (15, 76, 129),
            "filename": "skyline_r34_lisboa.png",
            "data": {
                "title": "Nissan Skyline GT-R R34 V-Spec II",
                "description": "Bayside Blue original num encontro matinal na Marina de Oeiras. Som inconfundível do RB26DETT.",
                "category": "CAR_SPOTTING",
                "capture_mode": "LOCAL",
                "latitude": 38.6766,
                "longitude": -9.3175,
                "location_name": "Marina de Oeiras, Lisboa",
                "distance_km": 0.0,
                "avg_speed_kmh": 0.0,
                "max_g_force": 0.0,
                "road_smoothness": 0.0,
                "vehicle_make": "Nissan",
                "vehicle_model": "Skyline GT-R R34",
                "vehicle_year": 2001,
                "rarity": "LEGENDARY",
            },
        },
        {
            "author": "sofia_riders",
            "color": (200, 35, 44),
            "filename": "ducati_v4_sintra.png",
            "data": {
                "title": "Ducati Panigale V4 R na Lagoa Azul",
                "description": "Paragem obrigatória na estrada da Lagoa Azul antes de subir para a Peninha.",
                "category": "MOTO_SPOTTING",
                "capture_mode": "LOCAL",
                "latitude": 38.7718,
                "longitude": -9.4103,
                "location_name": "Lagoa Azul, Sintra",
                "distance_km": 0.0,
                "avg_speed_kmh": 0.0,
                "max_g_force": 0.0,
                "road_smoothness": 0.0,
                "vehicle_make": "Ducati",
                "vehicle_model": "Panigale V4 R",
                "vehicle_year": 2023,
                "rarity": "RARE",
            },
        },
        {
            "author": "marco_classics",
            "color": (52, 199, 89),
            "filename": "mazda_mx5_arrabida.png",
            "data": {
                "title": "Mazda MX-5 NA Miata na Serra da Arrábida",
                "description": "Faróis escamoteáveis perfeitos ao pôr do sol sobre o Portinho da Arrábida.",
                "category": "CAR_SPOTTING",
                "capture_mode": "LOCAL",
                "latitude": 38.4810,
                "longitude": -8.9845,
                "location_name": "Serra da Arrábida, Setúbal",
                "distance_km": 18.5,
                "avg_speed_kmh": 48.0,
                "max_g_force": 0.72,
                "road_smoothness": 81.0,
                "vehicle_make": "Mazda",
                "vehicle_model": "MX-5 NA",
                "vehicle_year": 1993,
                "rarity": "COMMON",
            },
        },
        {
            "author": "ana_routes",
            "color": (175, 82, 222),
            "filename": "cabo_da_roca.png",
            "data": {
                "title": "Miradouro do Cabo da Roca pela N247",
                "description": "Chegada pela sinuosa N247 desde Colares até ao ponto mais ocidental da Europa continental.",
                "category": "SCENIC_SPOT",
                "capture_mode": "LIVE",
                "latitude": 38.7804,
                "longitude": -9.4989,
                "location_name": "Cabo da Roca, Sintra",
                "distance_km": 22.3,
                "avg_speed_kmh": 46.5,
                "max_g_force": 0.68,
                "road_smoothness": 79.5,
                "route_points_json": json.dumps([
                    {"lat": 38.7990, "lng": -9.4460, "speed": 48.0, "g": 0.55},
                    {"lat": 38.7804, "lng": -9.4989, "speed": 42.0, "g": 0.68},
                ]),
            },
        },
        {
            "author": "ana_routes",
            "color": (255, 159, 10),
            "filename": "n2_faro_almodovar.png",
            "data": {
                "title": "Troço Sul da Estrada Nacional 2 (Almodôvar → São Brás)",
                "description": "Mais de 300 curvas seguidas na Serra do Caldeirão, pavimento restaurado e vistas infinitas.",
                "category": "ROAD_TRIP",
                "capture_mode": "LIVE",
                "latitude": 37.2856,
                "longitude": -7.9514,
                "location_name": "Serra do Caldeirão, EN2",
                "distance_km": 68.4,
                "avg_speed_kmh": 61.0,
                "max_g_force": 0.88,
                "road_smoothness": 90.0,
                "route_points_json": json.dumps([
                    {"lat": 37.5108, "lng": -8.0603, "speed": 62.0, "g": 0.62},
                    {"lat": 37.3920, "lng": -7.9910, "speed": 64.0, "g": 0.88},
                    {"lat": 37.2856, "lng": -7.9514, "speed": 57.0, "g": 0.71},
                ]),
                "vehicle_make": "BMW",
                "vehicle_model": "R 1250 GS",
                "vehicle_year": 2023,
                "rarity": "RARE",
            },
        },
    ]

    created_ids: List[int] = []
    for item in contents_spec:
        author_token = users[item["author"]]["token"]
        img_url = upload_sample_image(item["filename"], item["color"], author_token)
        payload = dict(item["data"])
        if img_url:
            payload["image_url"] = img_url
        code, resp = api_request("POST", "/api/contents", payload, token=author_token)
        if code != 201:
            raise RuntimeError(f"Erro ao criar conteúdo '{payload['title']}': {resp}")
        created_ids.append(resp["id"])
        print(f"[CONTENT] #{resp['id']} ({resp['category']}): {resp['title']}")

    # Avaliações (0 a 5 estrelas para preencher o histograma completo)
    ratings_plan = [
        (created_ids[0], "sofia_riders", 5),
        (created_ids[0], "marco_classics", 5),
        (created_ids[0], "ana_routes", 4),
        (created_ids[1], "diogo_gt", 5),
        (created_ids[1], "ana_routes", 5),
        (created_ids[2], "sofia_riders", 5),
        (created_ids[2], "marco_classics", 4),
        (created_ids[2], "ana_routes", 3),
        (created_ids[3], "diogo_gt", 5),
        (created_ids[3], "sofia_riders", 4),
        (created_ids[4], "diogo_gt", 4),
        (created_ids[4], "marco_classics", 2),
        (created_ids[5], "diogo_gt", 1),
        (created_ids[5], "ana_routes", 0),
        (created_ids[6], "diogo_gt", 5),
        (created_ids[7], "sofia_riders", 5),
    ]
    for cid, uname, score in ratings_plan:
        api_request(
            "POST",
            f"/api/social/contents/{cid}/rate",
            {"score": score},
            token=users[uname]["token"],
        )

    # Likes
    likes_plan = [
        (created_ids[0], "sofia_riders"),
        (created_ids[0], "marco_classics"),
        (created_ids[0], "ana_routes"),
        (created_ids[1], "diogo_gt"),
        (created_ids[2], "sofia_riders"),
        (created_ids[2], "marco_classics"),
        (created_ids[3], "diogo_gt"),
        (created_ids[4], "diogo_gt"),
        (created_ids[6], "diogo_gt"),
        (created_ids[7], "sofia_riders"),
    ]
    for cid, uname in likes_plan:
        api_request("POST", f"/api/social/contents/{cid}/like", token=users[uname]["token"])

    # Comentários
    comments_plan = [
        (created_ids[0], "sofia_riders", "Fui lá na semana passada às 7h da manhã, asfalto perfeito!"),
        (created_ids[0], "marco_classics", "Esses 0.94 G nas curvas do Sabugueiro dizem tudo."),
        (created_ids[1], "diogo_gt", "A N222 nunca desilude, excelente registo de telemetria!"),
        (created_ids[2], "marco_classics", "Shark Blue com jantes douradas é simplesmente lendário."),
        (created_ids[3], "diogo_gt", "Um R34 V-Spec II original em Portugal é raridade absoluta."),
        (created_ids[7], "diogo_gt", "O troço do Caldeirão na EN2 é obrigatório fazer pelo menos uma vez por ano."),
    ]
    for cid, uname, text in comments_plan:
        api_request(
            "POST",
            f"/api/social/contents/{cid}/comments",
            {"text": text},
            token=users[uname]["token"],
        )

    # Coleções / Garagens personalizadas
    _, col1 = api_request(
        "POST",
        "/api/social/collections",
        {
            "name": "Garagem de Sonho PT",
            "description": "Os melhores supercarros e clássicos JDM avistados em Portugal.",
            "is_public": True,
        },
        token=users["diogo_gt"]["token"],
    )
    api_request(
        "POST",
        f"/api/social/collections/{col1['id']}/items",
        {"content_id": created_ids[2]},
        token=users["diogo_gt"]["token"],
    )
    api_request(
        "POST",
        f"/api/social/collections/{col1['id']}/items",
        {"content_id": created_ids[3]},
        token=users["diogo_gt"]["token"],
    )

    _, col2 = api_request(
        "POST",
        "/api/social/collections",
        {
            "name": "Rotas Épicas 2026",
            "description": "Lista pessoal de estradas nacionais e serras para o verão.",
            "is_public": True,
        },
        token=users["sofia_riders"]["token"],
    )
    api_request(
        "POST",
        f"/api/social/collections/{col2['id']}/items",
        {"content_id": created_ids[0]},
        token=users["sofia_riders"]["token"],
    )
    api_request(
        "POST",
        f"/api/social/collections/{col2['id']}/items",
        {"content_id": created_ids[1]},
        token=users["sofia_riders"]["token"],
    )
    api_request(
        "POST",
        f"/api/social/collections/{col2['id']}/items",
        {"content_id": created_ids[7]},
        token=users["sofia_riders"]["token"],
    )

    # Mensagens & partilhas internas
    api_request(
        "POST",
        "/api/social/messages/share",
        {
            "recipient_id": users["sofia_riders"]["user"]["id"],
            "content_id": created_ids[0],
            "message": "Sofia, olha este troço na Serra da Estrela! Vamos alinhar um passeio lá?",
        },
        token=users["diogo_gt"]["token"],
    )
    api_request(
        "POST",
        "/api/social/messages/share",
        {
            "recipient_id": users["diogo_gt"]["user"]["id"],
            "content_id": created_ids[1],
            "message": "Bora! E depois passamos pela N222 no Douro.",
        },
        token=users["sofia_riders"]["token"],
    )

    # Registar visualizações no analytics-service
    views_plan = [
        (created_ids[0], 6),
        (created_ids[1], 5),
        (created_ids[2], 8),
        (created_ids[3], 7),
        (created_ids[4], 3),
        (created_ids[5], 2),
        (created_ids[6], 4),
        (created_ids[7], 5),
    ]
    for cid, count in views_plan:
        for idx in range(count):
            viewer_uname = list(users.keys())[idx % len(users)]
            api_request(
                "POST",
                f"/api/analytics/views/{cid}",
                token=users[viewer_uname]["token"],
            )

    # Notificação de boas-vindas do sistema para diogo_gt
    api_request(
        "POST",
        "/api/notifications",
        {
            "user_id": users["diogo_gt"]["user"]["id"],
            "type": "SYSTEM",
            "title": "Bem-vindo ao ApexDex!",
            "message": "A tua garagem e telemetria ao vivo estão prontas para a próxima Road Trip.",
        },
    )

    print("[SUCESSO] Seed concluído com 4 utilizadores, 8 conteúdos, interações sociais, analytics e notificações.")


if __name__ == "__main__":
    main()
