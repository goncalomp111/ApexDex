# ApexDex — Arquitetura do Backend (Microsserviços)

## 1. Visão Geral da Topologia

O backend do ApexDex segue uma arquitetura orientada a microsserviços isolados, expostos através de um **API Gateway Nginx** na porta `8080`. Cada serviço corre no seu próprio contentor Docker baseado em Python 3.12 + FastAPI e persiste dados exclusivamente na sua própria base de dados SQLite em volume dedicado.

```text
                       +-----------------------------------+
                       |   Cliente Android / Web / Seed    |
                       +-----------------+-----------------+
                                         |
                                    HTTP :8080
                                         |
                       +-----------------v-----------------+
                       |       API Gateway (Nginx)         |
                       |  Timeouts curtos + JSON Fallback  |
                       +--+----+-------+-------+-------+---+
                          |    |       |       |       |
       /api/auth/*        |    |       |       |       |  /api/notifications/*
       /api/users/* ------+    |       |       |       +-------------------+
                               |       |       |                           |
         /api/contents/* ------+       |       +---------------+           |
         /uploads/*                    |                       |           |
                         /api/social/* |                       |           |
                                       v                       v           v
+--------------------+   +--------------------+   +--------------------+   +--------------------+   +--------------------+
|    user-service    |   |  content-service   |   |   social-service   |   | analytics-service  |   |notification-service|
|    Porta: 8001     |   |    Porta: 8002     |   |    Porta: 8003     |   |    Porta: 8004     |   |    Porta: 8005     |
+---------+----------+   +---------+----------+   +---------+----------+   +---------+----------+   +---------+----------+
          |                        |                        |                        |                        |
          v                        v                        v                        v                        v
   [(user_db.sqlite)]       [(content_db.sqlite)]    [(social_db.sqlite)]     [(analytics_db.sqlite)] [(notification_db.sqlite)]
                            + [/app/uploads]
```

### Comunicações Internas via REST (com *Timeout* Curto e *Graceful Degradation*)

```text
user-service -------(POST /notifications)---------------------> notification-service
social-service -----(POST /notifications)---------------------> notification-service
social-service -----(GET /contents/{id})----------------------> content-service
content-service ----(POST /stats/contents/summary)------------> social-service
content-service ----(POST /analytics/views/summary)-----------> analytics-service
content-service ----(GET /users/{id}, /following, /followers)-> user-service
content-service ----(POST /notifications [NEW_CONTENT])-------> notification-service
analytics-service --(GET /contents?user_id=...)---------------> content-service
analytics-service --(POST /stats/contents/summary)------------> social-service
```

---

## 2. Descrição dos 5 Microsserviços

| Serviço | Porta Interna | Base de Dados Isolada | Responsabilidade Principal |
| :--- | :---: | :--- | :--- |
| `user-service` | `8001` | `/app/data/user_service.db` + `/app/data/uploads` | Registo, login com JWT (`HS256`), perfis público e privado com capa (`cover_url`, `POST /users/me/cover`), edição de perfil (`PUT /users/me`), pesquisa por `username`/`full_name`/`bio`, interesses e grafo de seguidores (`follows`). |
| `content-service` | `8002` | `/app/data/content_service.db` + `/app/uploads` | Publicação, edição (`PUT`/`PATCH`) e remoção (`DELETE` com validação de autoria) de `ROAD_TRIP`, `CAR_SPOTTING`, `MOTO_SPOTTING` e `SCENIC_SPOT`; upload e serviço estático de imagens e vídeos (`media_urls_json`, `video_url`, até `50MB`); traçado GPS completo (`route_points_json` / `route_points`, até 500 pontos simplificados); reconhecimento visual de veículos via **Google Gemini API (`gemini-3.5-flash-lite`)** em `POST /contents/identify` (`multipart/form-data`) com degradação graciosa para catálogo Pokédex + OCR (`local_fallback`); notificação `NEW_CONTENT` em *background* para seguidores; listagem filtrada/ordenada e feed personalizado. |
| `social-service` | `8003` | `/app/data/social_service.db` | Avaliações inteiras (0–5 estrelas) com `liked_by_me`, gostos (*likes*), comentários, coleções/garagens personalizadas e mensagens/partilha interna de conteúdos (notificações `MESSAGE` e `SHARE`). |
| `analytics-service` | `8004` | `/app/data/analytics_service.db` | Registo de visualizações por conteúdo, agregação em lote (`POST /analytics/views/summary`), métricas por conteúdo e construção do dashboard do utilizador (incluindo histograma de ratings 0–5, gostos, km totais e Pokédex por raridade). |
| `notification-service` | `8005` | `/app/data/notification_service.db` | Criação, listagem e marcação de leitura de notificações geradas por eventos sociais e de publicação (`FOLLOW`, `LIKE`, `COMMENT`, `RATE`, `SHARE`, `MESSAGE`, `NEW_CONTENT`). |

---

## 3. Política de Isolamento e Comunicação

1. **Isolamento Estrito de Dados:** Cada microsserviço declara os seus próprios modelos SQLAlchemy ORM e liga-se exclusivamente ao seu ficheiro SQLite em volume Docker dedicado (`user_data`, `content_data`, `social_data`, `analytics_data`, `notification_data`). Nenhum contentor monta a base de dados de outro serviço.
2. **Autenticação JWT Descentralizada:** O `user-service` emite tokens JWT assinados com `HS256` (`sub` = `user_id`, `username`). Os restantes serviços validam o token localmente com a mesma chave partilhada (`JWT_SECRET`), evitando dependência síncrona do `user-service` em cada pedido autenticado.
3. **Comunicação Síncrona Leve via HTTPX:** Quando um serviço necessita de dados agregados de outro (por exemplo, o `analytics-service` a recolher conteúdos do `content-service` e estatísticas do `social-service`), realiza chamadas HTTP REST assíncronas com `httpx.AsyncClient` e *timeout* curto (`2.5s`).
4. **Endpoints de Agregação em Lote (*Batch*):** Para evitar o problema *N+1* entre microsserviços, o `social-service` expõe `POST /stats/contents/summary` e o `analytics-service` expõe `POST /analytics/views/summary`, permitindo enriquecer listagens do feed com uma única chamada por serviço.

---

## 4. Estratégia de *Graceful Degradation*

O sistema foi desenhado para continuar operacional mesmo perante falhas parciais de contentores:

1. **Camada do API Gateway (`backend/gateway/nginx.conf`):**
   - `client_max_body_size 50M` (suporte a múltiplas fotos e vídeos curtos), aliases `/api/v1/analytics/*` e `/api/v1/contents/*`.
   - `proxy_connect_timeout 2s`, `proxy_read_timeout 5s`, `proxy_send_timeout 5s` (e janela dedicada de `proxy_read_timeout 20s` / `proxy_send_timeout 15s` exclusivamente nas rotas `/api/contents/identify` e `/api/v1/contents/identify` para inferência de visão Gemini 3.5 Flash Lite).
   - `proxy_intercept_errors on` combinado exclusivamente com `error_page 502 503 504 =503 @fallback_<servico>`.
   - Erros aplicacionais (`400`, `401`, `403`, `404`, `409`, `422`) são encaminhados intactos ao cliente; indisponibilidade ou *timeout* do contentor devolve imediatamente `503 Service Unavailable` com um payload JSON padronizado (`status: "degraded"`, `service`, `fallback: true`).
2. **Camada Inter-Serviços & IA Externa:**
   - **Reconhecimento Automóvel Gemini 3.5 Flash Lite (`POST /contents/identify`):** Configurado por `GEMINI_API_KEY` e `GEMINI_MODEL=gemini-3.5-flash-lite` em `backend/.env` / `docker-compose.yml`. Se a chave não estiver configurada, a quota for excedida ou a chamada à API externa falhar/expirar (`timeout=15s`), o `content-service` nunca devolve `500` — degrada graciosamente para o catálogo Pokédex + OCR (`source = "local_fallback"`, sem inventar modelos aleatórios).
   - **Notificações não bloqueantes:** Se o `notification-service` ou `user-service` estiver offline, operações de `follow`, `like`, `comment`, `rate`, `share` e publicação de conteúdo (`NEW_CONTENT` em `BackgroundTasks`) são concluídas com sucesso e o erro auxiliar é registado apenas em log.
   - **Feed e Detalhe de Conteúdo:** Se o `social-service` ou `analytics-service` estiverem indisponíveis, o `content-service` devolve os conteúdos com contadores padrão (`0`) e ordenação de recurso por data (`recent`), assinalando `degraded_services` na resposta.
   - **Dashboard Analítico:** Se o `content-service` ou `social-service` falharem durante `GET /analytics/users/{user_id}/dashboard`, o `analytics-service` preenche o histograma e os contadores afetados com zeros seguros e lista os serviços indisponíveis no campo `degraded_services`.

---

## 5. Monitorização e *Healthchecks* Docker

Cada um dos 5 microsserviços em `backend/docker-compose.yml` declara um bloco `healthcheck` leve baseado em Python (`urllib.request.urlopen('http://localhost:800X/health', timeout=2)`) com `interval: 15s`, `timeout: 5s`, `retries: 3` e `start_period: 10s`, permitindo validar em tempo real o estado `(healthy)` de toda a pilha distribuída via `docker compose ps`.
