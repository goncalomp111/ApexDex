# ApexDex — Especificação da API REST

**Base URL via API Gateway:** `http://localhost:8080` (dispositivo físico USB com `adb reverse tcp:8080 tcp:8080`) ou `http://10.0.2.2:8080` (Emulador Android), detetado automaticamente pelo cliente.  
**Formato:** `application/json` (exceto upload de imagem/vídeo em `multipart/form-data`).  
**Autenticação:** `Authorization: Bearer <access_token>` nos endpoints protegidos.

---

## Resposta de Fallback do Gateway (Graceful Degradation)

Quando qualquer microsserviço estiver indisponível ou exceder o *timeout* (`2s` ligação / `5s` leitura), o Gateway Nginx responde com **`503 Service Unavailable`**:

```json
{
  "status": "degraded",
  "error": "service_unavailable",
  "service": "social-service",
  "message": "O serviço social-service encontra-se temporariamente indisponível. Tenta novamente em breve.",
  "fallback": true
}
```

---

## 1. `user-service` (Porta interna 8001 | Gateway `/api/auth/*`, `/api/users/*`)

### 1.1 `POST /api/auth/register`
Regista um novo utilizador e devolve token JWT.
- **Códigos HTTP:** `201 Created`, `409 Conflict` (username/email já registado), `422 Unprocessable Entity`.
- **Request:**
```json
{
  "username": "diogo_gt",
  "email": "diogo@apexdex.pt",
  "password": "Password123!",
  "full_name": "Diogo Almeida",
  "bio": "Apaixonado por serras portuguesas e Porsche GT.",
  "interests": ["ROAD_TRIP", "CAR_SPOTTING"]
}
```
- **Response (`201`):**
```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIs...",
  "token_type": "bearer",
  "user": {
    "id": 1,
    "username": "diogo_gt",
    "email": "diogo@apexdex.pt",
    "full_name": "Diogo Almeida",
    "bio": "Apaixonado por serras portuguesas e Porsche GT.",
    "avatar_url": null,
    "interests": ["ROAD_TRIP", "CAR_SPOTTING"],
    "followers_count": 0,
    "following_count": 0,
    "created_at": "2026-12-04T18:00:00Z"
  }
}
```

### 1.2 `POST /api/auth/login`
Autentica um utilizador por `username` (ou `email`) e `password`.
- **Códigos HTTP:** `200 OK`, `401 Unauthorized`.
- **Request:**
```json
{
  "username": "diogo_gt",
  "password": "Password123!"
}
```
- **Response (`200`):** Igual ao `201` de registo (`access_token`, `token_type`, `user`).

### 1.3 `GET /api/users/me`
Devolve o perfil do utilizador autenticado.
- **Headers:** `Authorization: Bearer <token>`
- **Códigos HTTP:** `200 OK`, `401 Unauthorized`.

### 1.4 `GET /api/users/{user_id}`
Devolve o perfil público de um utilizador. Se for enviado `Authorization: Bearer <token>`, inclui `is_following`.
- **Códigos HTTP:** `200 OK`, `404 Not Found`.

### 1.5 `GET /api/users?q=<query>`
Pesquisa utilizadores por `username`, `full_name` ou `bio` (case-insensitive).
- **Códigos HTTP:** `200 OK`.
- **Response (`200`):** Lista de objetos `UserPublic`.

### 1.6 `PUT /api/users/me`
Atualiza `full_name`, `bio`, `avatar_url`, `cover_url` e/ou `interests` do utilizador autenticado e devolve o perfil atualizado (`UserResponse`).
- **Headers:** `Authorization: Bearer <token>`
- **Request:**
```json
{
  "full_name": "Diogo Almeida",
  "bio": "Apaixonado por serras portuguesas e Porsche GT.",
  "cover_url": "/user-uploads/cover_1_abc.jpg",
  "interests": ["ROAD_TRIP", "CAR_SPOTTING", "SCENIC_SPOT"]
}
```
- **Códigos HTTP:** `200 OK`, `401 Unauthorized`, `422 Unprocessable Entity`.

### 1.6b `POST /api/users/me/cover` e `GET /user-uploads/{filename}`
Carrega uma nova imagem de capa (`JPG`, `PNG`, `WEBP`) via `multipart/form-data` (campo `file`) para o perfil do utilizador autenticado, persiste-a no volume isolado do `user-service` (`/user-uploads/...`, encaminhado pelo Gateway Nginx) e devolve o `UserResponse` atualizado com `cover_url`.
- **Headers:** `Authorization: Bearer <token>`
- **Códigos HTTP:** `200 OK`, `400 Bad Request` (formato inválido), `401 Unauthorized`.

### 1.7 `PUT /api/users/me/interests`
Atualiza apenas a lista de interesses do utilizador autenticado.
- **Headers:** `Authorization: Bearer <token>`
- **Request:**
```json
{
  "interests": ["ROAD_TRIP", "MOTO_SPOTTING", "SCENIC_SPOT"]
}
```
- **Códigos HTTP:** `200 OK`, `401 Unauthorized`, `422 Unprocessable Entity`.

### 1.8 `POST /api/users/{user_id}/follow` e `DELETE /api/users/{user_id}/follow`
Segue ou deixa de seguir o utilizador `{user_id}`. Ao seguir, envia notificação assíncrona ao `notification-service`.
- **Headers:** `Authorization: Bearer <token>`
- **Códigos HTTP:** `200 OK`, `400 Bad Request` (auto-follow), `404 Not Found`.
- **Response (`200`):**
```json
{
  "user_id": 2,
  "following": true,
  "followers_count": 3
}
```

### 1.9 `GET /api/users/{user_id}/followers` e `GET /api/users/{user_id}/following`
Devolve a lista de seguidores ou de utilizadores seguidos por `{user_id}`.
- **Códigos HTTP:** `200 OK`, `404 Not Found`.

---

## 2. `content-service` (Porta interna 8002 | Gateway `/api/contents/*`, `/uploads/*`)

### 2.1 `POST /api/contents/upload`
Faz upload de imagem (`JPG`, `PNG`, `WEBP`) ou vídeo (`MP4`, `MOV`, `WEBM`, `MKV`) via `multipart/form-data` (campo `file`, limite Gateway `50MB`) e devolve o URL estático servido em `/uploads/...` com `media_type` (`image` ou `video`).
- **Headers:** `Authorization: Bearer <token>` (opcional em testes internos, recomendado no cliente).
- **Códigos HTTP:** `201 Created`, `400 Bad Request` (formato inválido).
- **Response (`201`):**
```json
{
  "filename": "a1b2c3d4.jpg",
  "image_url": "/uploads/a1b2c3d4.jpg",
  "media_type": "image"
}
```

### 2.1b `POST /api/contents/identify` (e alias `POST /api/v1/contents/identify`)
Identifica automaticamente marca, modelo, ano aproximado e raridade Pokédex (`COMMON`, `RARE`, `EPIC`, `LEGENDARY`) através da **Google Gemini API (`gemini-3.5-flash-lite`)** com visão multimodal sobre a fotografia enviada em `multipart/form-data`, degradando graciosamente para o catálogo Pokédex + OCR local (`source = "local_fallback"`) caso `GEMINI_API_KEY` não esteja configurada, a quota seja excedida ou a rede externa falhe (nunca devolve `500` nem inventa modelos).
- **Content-Type:** `multipart/form-data`
- **Campos Form / File:**
  - `image` *(UploadFile, opcional)*: fotografia JPEG/PNG/WEBP comprimida (`max 1024px`, 85%).
  - `category` *(Form, padrão `CAR_SPOTTING`)*: `CAR_SPOTTING` ou `MOTO_SPOTTING`.
  - `ocr_text` *(Form, opcional)*: texto OCR auxiliar extraído via ML Kit (JSON array ou separado por linhas/vírgulas).
  - `hint` *(Form, opcional)*: pista textual do utilizador.
  - `labels` *(Form, opcional)*: etiquetas visuais auxiliares para fallback offline.
- **Response (`200` — Exemplo Gemini 3.5 Flash Lite):**
```json
{
  "vehicle_make": "Porsche",
  "vehicle_model": "911 GT3 RS",
  "vehicle_year": 2024,
  "brand": "Porsche",
  "model": "911 GT3 RS",
  "year": 2024,
  "rarity": "LEGENDARY",
  "confidence": 0.94,
  "is_exact_match": true,
  "detected_type_label": "Automóvel",
  "ocr_text_detected": ["GT3 RS"],
  "matched_labels": ["Porsche", "911 GT3 RS"],
  "notes": "Porsche 911 GT3 RS (992) identificado pela asa traseira DRS e entradas de ar no guarda-lamas.",
  "source": "gemini-3.5-flash-lite"
}
```
- **Response (`200` — Exemplo Degradação Graciosa `local_fallback`):**
```json
{
  "vehicle_make": null,
  "vehicle_model": null,
  "vehicle_year": null,
  "brand": null,
  "model": null,
  "year": null,
  "rarity": "COMMON",
  "confidence": 0.55,
  "is_exact_match": false,
  "detected_type_label": "Automóvel",
  "ocr_text_detected": [],
  "matched_labels": [],
  "notes": "Chave Gemini por configurar no servidor — confirma a marca/modelo abaixo.",
  "source": "local_fallback"
}
```

### 2.2 `GET /uploads/{filename}`
Serve ficheiros de imagem estáticos carregados no `content-service`.
- **Códigos HTTP:** `200 OK`, `404 Not Found`.

### 2.3 `POST /api/contents`
Publica uma nova Road Trip, Car/Moto Spotting ou Scenic Spot.
- **Headers:** `Authorization: Bearer <token>`
- **Categorias válidas:** `ROAD_TRIP`, `CAR_SPOTTING`, `MOTO_SPOTTING`, `SCENIC_SPOT`
- **Modos de captura:** `LIVE`, `LOCAL`
- **Raridades válidas (opcional):** `COMMON`, `RARE`, `EPIC`, `LEGENDARY`
- **Request:**
```json
{
  "title": "Subida da Serra da Estrela pela N339",
  "description": "Asfalto perfeito desde a Covilhã até à Torre ao nascer do sol.",
  "category": "ROAD_TRIP",
  "capture_mode": "LIVE",
  "image_url": "/uploads/serra_estrela.jpg",
  "media_urls": ["/uploads/serra_estrela.jpg", "/uploads/serra_estrela_2.jpg"],
  "video_url": "/uploads/serra_estrela_clip.mp4",
  "latitude": 40.3219,
  "longitude": -7.6131,
  "location_name": "Serra da Estrela, Torre",
  "distance_km": 42.6,
  "avg_speed_kmh": 64.5,
  "max_g_force": 0.92,
  "road_smoothness": 88.5,
  "route_points_json": "[{\"lat\":40.2801,\"lng\":-7.5042,\"alt\":1210.0,\"speedKmh\":58.0,\"g\":0.45,\"timestamp\":1733335500000},{\"lat\":40.3219,\"lng\":-7.6131,\"alt\":1993.0,\"speedKmh\":68.0,\"g\":0.92,\"timestamp\":1733336100000}]",
  "route_points": [
    {"lat": 40.2801, "lng": -7.5042, "alt": 1210.0, "speedKmh": 58.0, "g": 0.45, "timestamp": 1733335500000},
    {"lat": 40.3219, "lng": -7.6131, "alt": 1993.0, "speedKmh": 68.0, "g": 0.92, "timestamp": 1733336100000}
  ],
  "vehicle_make": "Porsche",
  "vehicle_model": "911 GT3",
  "vehicle_year": 2023,
  "rarity": "EPIC"
}
```
- **Response (`201`):** Objeto `ContentDetail` completo com `id`, `author_id`, `author_username`, contadores iniciais e timestamps. Em *background* (`BackgroundTasks`), consulta os seguidores do autor no `user-service` e emite notificações `NEW_CONTENT` (`reference_id = id`) no `notification-service` com *graceful degradation*.

### 2.4 `GET /api/contents`
Lista conteúdos com filtros e ordenação dinâmica.
- **Query Params:**
  - `category`: `ROAD_TRIP | CAR_SPOTTING | MOTO_SPOTTING | SCENIC_SPOT`
  - `q`: texto de pesquisa (título, descrição, localização, marca, modelo)
  - `user_id`: filtrar por autor
  - `sort_by`: `recent` (padrão) | `rating` | `views` | `interactions`
  - `limit` (padrão `20`), `offset` (padrão `0`)
- **Códigos HTTP:** `200 OK`.
- **Response (`200`):**
```json
{
  "items": [
    {
      "id": 1,
      "author_id": 1,
      "author_username": "diogo_gt",
      "title": "Subida da Serra da Estrela pela N339",
      "category": "ROAD_TRIP",
      "capture_mode": "LIVE",
      "location_name": "Serra da Estrela, Torre",
      "distance_km": 42.6,
      "max_g_force": 0.92,
      "vehicle_make": "Porsche",
      "vehicle_model": "911 GT3",
      "rarity": "EPIC",
      "likes_count": 3,
      "comments_count": 2,
      "ratings_count": 3,
      "avg_rating": 4.67,
      "views_count": 5,
      "created_at": "2026-12-04T18:05:00Z"
    }
  ],
  "total": 8,
  "degraded_services": []
}
```

### 2.5 `GET /api/contents/feed/personalized`
Devolve um feed ordenado por relevância para o utilizador com base em interesses e autores seguidos.
- **Query Params:** `interests` (ex.: `ROAD_TRIP,CAR_SPOTTING`), `following_ids` (ex.: `1,2`), `limit`, `offset`.
- **Códigos HTTP:** `200 OK`.

### 2.6 `GET /api/contents/{id}`
Devolve os detalhes completos de um conteúdo (incluindo `route_points_json`, lista estruturada `route_points` até 500 pontos GPS e estatísticas agregadas).
- **Códigos HTTP:** `200 OK`, `404 Not Found`.

### 2.7 `PUT /api/contents/{id}` e `PATCH /api/contents/{id}`
Edita uma publicação existente (título, descrição, categoria, localização/GPS, marca, modelo, ano, métricas e anexos). Valida estritamente que `content.author_id == current_user.id`.
- **Headers:** `Authorization: Bearer <token>`
- **Códigos HTTP:** `200 OK`, `401 Unauthorized`, `403 Forbidden` (não é o autor), `404 Not Found`.

### 2.8 `DELETE /api/contents/{id}`
Remove permanentemente uma publicação existente. Valida estritamente que `content.author_id == current_user.id`.
- **Headers:** `Authorization: Bearer <token>`
- **Response (`200`):** `{ "deleted": true, "id": 10 }`
- **Códigos HTTP:** `200 OK`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found`.

---

## 3. `social-service` (Porta interna 8003 | Gateway `/api/social/*`)

### 3.1 `POST /api/social/contents/{id}/rate`
Cria ou atualiza a avaliação (0 a 5 estrelas) do utilizador autenticado.
- **Headers:** `Authorization: Bearer <token>`
- **Request:** `{ "score": 5 }` (inteiro `0 <= score <= 5`)
- **Códigos HTTP:** `200 OK`, `422 Unprocessable Entity`.

### 3.2 `GET /api/social/contents/{id}/ratings`
Obtém a média, total, histograma `0..5`, lista de avaliações e o estado `liked_by_me` para o utilizador autenticado (via header `Authorization: Bearer <token>` opcional).
- **Códigos HTTP:** `200 OK`.
- **Response (`200`):**
```json
{
  "content_id": 1,
  "avg_rating": 4.67,
  "total_ratings": 3,
  "liked_by_me": true,
  "histogram": {"0": 0, "1": 0, "2": 0, "3": 0, "4": 1, "5": 2},
  "ratings": [...]
}
```

### 3.3 `POST /api/social/contents/{id}/like`
Alterna o estado de gosto (*like*) do utilizador autenticado sobre o conteúdo `{id}`.
- **Headers:** `Authorization: Bearer <token>`
- **Response (`200`):** `{ "content_id": 1, "liked": true, "likes_count": 4 }`

### 3.4 `GET /api/social/contents/{id}/comments` e `POST /api/social/contents/{id}/comments`
Lista ou cria um comentário num conteúdo.
- **POST Headers:** `Authorization: Bearer <token>`
- **POST Request:** `{ "text": "Curvas incríveis após o Sabugueiro!" }`
- **Códigos HTTP:** `200 OK` (GET), `201 Created` (POST).

### 3.5 Coleções / Garagens Personalizadas
- `GET /api/social/users/{user_id}/collections`: Lista as coleções de um utilizador com respetivos `content_ids`.
- `POST /api/social/collections` (JWT): Cria coleção `{ "name": "Garagem de Sonho", "description": "Os melhores supercarros avistados.", "is_public": true }`.
- `POST /api/social/collections/{collection_id}/items` (JWT): Adiciona `{ "content_id": 3 }`.
- `DELETE /api/social/collections/{collection_id}/items/{content_id}` (JWT): Remove o conteúdo da coleção.

### 3.6 Partilha Interna e Mensagens
- `POST /api/social/messages/share` (JWT): Envia mensagem direta (`content_id = null`, gerando notificação `MESSAGE` com `reference_id = sender_id`) e/ou partilha conteúdo (`content_id != null`, gerando notificação `SHARE` com `reference_id = content_id`):
  ```json
  {
    "recipient_id": 2,
    "content_id": 1,
    "message": "Tens mesmo de experimentar este troço da N339!"
  }
  ```
- `GET /api/social/messages/inbox` (JWT): Lista conversas ativas agrupadas por `other_user_id` com última mensagem.
- `GET /api/social/messages/thread/{other_user_id}` (JWT): Lista todas as mensagens trocadas com `{other_user_id}` por ordem cronológica.

---

## 4. `analytics-service` (Porta interna 8004 | Gateway `/api/analytics/*`)

### 4.1 `POST /api/analytics/views/{content_id}`
Regista uma visualização no conteúdo `{content_id}`. Aceita JWT opcional para associar `viewer_user_id`.
- **Códigos HTTP:** `201 Created`.
- **Response (`201`):** `{ "content_id": 1, "views_count": 12 }`

### 4.2 `GET /api/analytics/contents/{content_id}`
Devolve métricas detalhadas de um conteúdo (visualizações locais + dados sociais agregados).
- **Códigos HTTP:** `200 OK`.

### 4.3 `GET /api/analytics/users/{user_id}/dashboard`
Devolve o painel completo de métricas do utilizador `{user_id}` agregando `content-service`, `social-service` e `analytics-service`.
- **Códigos HTTP:** `200 OK`.
- **Response (`200`):**
```json
{
  "user_id": 1,
  "total_contents": 3,
  "total_views": 18,
  "total_comments": 5,
  "total_likes": 9,
  "avg_rating": 4.5,
  "total_ratings": 6,
  "rating_histogram": {
    "0": 0,
    "1": 0,
    "2": 0,
    "3": 1,
    "4": 1,
    "5": 4
  },
  "total_distance_km": 131.6,
  "pokedex_by_rarity": {
    "COMMON": 0,
    "RARE": 1,
    "EPIC": 1,
    "LEGENDARY": 1
  },
  "contents_by_category": {
    "ROAD_TRIP": 1,
    "CAR_SPOTTING": 2,
    "MOTO_SPOTTING": 0,
    "SCENIC_SPOT": 0
  },
  "degraded_services": []
}
```

---

## 5. `notification-service` (Porta interna 8005 | Gateway `/api/notifications/*`)

### 5.1 `POST /api/notifications`
Cria uma nova notificação (chamado internamente por outros serviços ou diretamente). Tipos suportados: `FOLLOW`, `LIKE`, `COMMENT`, `RATE`, `SHARE`, `MESSAGE`, `NEW_CONTENT`.
- **Request:**
```json
{
  "user_id": 1,
  "actor_id": 2,
  "actor_username": "sofia_riders",
  "type": "LIKE",
  "title": "Novo gosto",
  "message": "sofia_riders gostou da tua publicação.",
  "reference_id": 1
}
```
- **Códigos HTTP:** `201 Created`.

### 5.2 `GET /api/notifications/{user_id}`
Lista todas as notificações de `{user_id}` (mais recentes primeiro) e o total de não lidas.
- **Códigos HTTP:** `200 OK`.
- **Response (`200`):**
```json
{
  "user_id": 1,
  "unread_count": 2,
  "notifications": [
    {
      "id": 1,
      "user_id": 1,
      "actor_id": 2,
      "actor_username": "sofia_riders",
      "type": "LIKE",
      "title": "Novo gosto",
      "message": "sofia_riders gostou da tua publicação.",
      "reference_id": 1,
      "is_read": false,
      "created_at": "2026-12-04T18:10:00Z"
    }
  ]
}
```

### 5.3 `PATCH /api/notifications/{id}/read`
Marca a notificação `{id}` como lida (`is_read = true`).
- **Headers:** `Authorization: Bearer <token>` (opcional; quando presente valida pertença ao utilizador autenticado).
- **Códigos HTTP:** `200 OK`, `403 Forbidden`, `404 Not Found`.

---

## 6. Healthchecks e Endpoints Internos de Agregação

- `GET /api/health` (Gateway): Devolve `{"status": "ok", "service": "api-gateway"}`.
- `GET /health` (em cada microsserviço na rede Docker interna): Devolve `{"status": "ok", "service": "<nome-do-servico>"}`.
- `POST /stats/contents/summary` (`social-service`, interno): Recebe `{"content_ids": [1, 2, ...]}` e devolve métricas por conteúdo e histograma global `0..5`.
- `POST /analytics/views/summary` (`analytics-service`, interno): Recebe `{"content_ids": [1, 2, ...]}` e devolve `views_by_content` em lote.

