# ApexDex — Rascunho Estruturado do Relatório Final

**Projeto Prático:** ApexDex — Rede Social de Road Trips com Telemetria ao Vivo & Pokédex de Carros/Motas  
**Entrega:** 15 de Dezembro de 2026  

---

## 1. Introdução e Enquadramento (Problema Mobile vs. Tradicional)

O **ApexDex** surge para responder a uma lacuna específica no ecossistema de aplicações para entusiastas de condução e motociclismo: combinar o registo físico de percursos em estrada (telemetria em tempo real) com uma componente social e de colecionismo automóvel (*Car & Moto Spotting* em formato "Pokédex").

Ao contrário de aplicações web ou de escritório tradicionais — onde o utilizador está sentado num ambiente estável, com energia ilimitada, ligação Wi-Fi constante e teclado físico —, uma aplicação móvel concebida para **road trips** enfrenta quatro desafios fundamentais da computação móvel:

1. **Intermitência de Conectividade:** Estradas de montanha (ex.: Serra da Estrela N339, Serra do Caldeirão na EN2) apresentam zonas frequentes sem rede móvel ou com latência elevada. Uma abordagem tradicional puramente *online-first* falharia ao tentar publicar ou consultar conteúdos durante o trajeto.
2. **Restrições Energéticas e de Execução em Segundo Plano:** A leitura contínua de GPS e acelerómetro consome bateria rapidamente e sofre limitações severas do sistema operativo (Android Doze/Background Execution Limits) quando o ecrã é bloqueado durante a condução.
3. **Heterogeneidade de Hardware e Permissões em Runtime:** Os sensores disponíveis variam entre dispositivos (ex.: ausência de `TYPE_LINEAR_ACCELERATION` dedicado ou negação das permissões `ACCESS_FINE_LOCATION`, `CAMERA` e `POST_NOTIFICATIONS` pelo utilizador).
4. **Resiliência Perante Falhas Parciais de Serviços:** Numa arquitetura distribuída, a indisponibilidade temporária de um serviço secundário (ex.: analítica ou notificações) nunca deve impedir a experiência principal no cliente móvel.

---

## 2. Arquitetura Distribuída de Microsserviços (Backend)

### 2.1 Topologia e Isolamento de Dados

O backend foi concebido segundo uma arquitetura de **5 microsserviços independentes** em **Python 3.12 + FastAPI + Pydantic v2 + SQLAlchemy 2.0**, orquestrados via **Docker Compose** atrás de um **API Gateway Nginx** na porta `8080`.

Cada microsserviço mantém a sua própria base de dados SQLite isolada em volume Docker dedicado (ADR-002), garantindo que não existe partilha direta de tabelas:

- **`user-service` (porta `8001` | `user_service.db` + `/app/data/uploads`):** Registo, autenticação JWT (`HS256` com palavras-passe cifradas via `bcrypt`), perfis público e privado com imagem de capa personalizável (`cover_url`, `POST /users/me/cover` servida via `/user-uploads/`), edição de perfil (`PUT /users/me`), pesquisa de utilizadores por `username`/`full_name`/`bio`, interesses por categoria e grafo de seguidores (`follows`).
- **`content-service` (porta `8002` | `content_service.db` + `/app/uploads`):** Publicação, edição (`PUT`/`PATCH /contents/{id}`) e remoção (`DELETE /contents/{id}`) com validação de autoria (`403`) de `ROAD_TRIP`, `CAR_SPOTTING`, `MOTO_SPOTTING` e `SCENIC_SPOT` nos modos `LIVE` e `LOCAL`, upload `multipart/form-data` e serviço estático de múltiplas fotografias e vídeo (`media_urls_json`, `video_url`, até `50MB`), endpoint multimodal de reconhecimento de veículos (`POST /contents/identify`) integrado com a **Google Gemini API (`gemini-3.5-flash-lite`)** e *fallback* gracioso para o catálogo Pokédex + OCR (`local_fallback`), notificação assíncrona `NEW_CONTENT` para seguidores, listagem filtrada/ordenada (`recent`, `rating`, `views`, `interactions`) e feed personalizado por relevância.
- **`social-service` (porta `8003` | `social_service.db`):** Avaliações inteiras de `0` a `5` estrelas com hidratação de `liked_by_me`, gostos (*likes*), comentários, listas personalizadas/garagens (`collections`), mensagens diretas (`MESSAGE`) e partilha interna de conteúdos (`SHARE`).
- **`analytics-service` (porta `8004` | `analytics_service.db`):** Contabilização de visualizações (`ContentView`), agregação em lote (`POST /analytics/views/summary`), métricas por conteúdo e agregação do painel do utilizador (`GET /analytics/users/{id}/dashboard`), incluindo **histograma exato de ratings (0–5)**, total de gostos, distância total em km e distribuição de veículos por raridade (`COMMON`, `RARE`, `EPIC`, `LEGENDARY`).
- **`notification-service` (porta `8005` | `notification_service.db`):** Persistência, listagem e marcação como lida de notificações geradas por eventos sociais e publicações (`FOLLOW`, `LIKE`, `COMMENT`, `RATE`, `SHARE`, `MESSAGE`, `NEW_CONTENT`).

### 2.2 API Gateway, *Healthchecks* e Degradação Graciosa (*Graceful Degradation*)

O **Gateway Nginx** (`backend/gateway/nginx.conf`) centraliza os prefixos `/api/auth/`, `/api/users/`, `/api/contents/`, `/uploads/`, `/api/social/`, `/api/analytics/`, `/api/notifications/` e aliases `/api/v1/`, com limite de upload de `50MB`. Cada microsserviço declara ainda um `healthcheck` Docker nativo em `/health` no `docker-compose.yml`. Para evitar bloqueios no cliente mobile:

- Aplica *timeouts* curtos (`proxy_connect_timeout 2s`, `proxy_read_timeout 5s`).
- Interceta exclusivamente códigos `502`, `503` e `504` (`proxy_intercept_errors on`) devolvendo um payload JSON estruturado `503 Service Unavailable` (`status: "degraded"`, `fallback: true`), mantendo intactos os erros aplicacionais `4xx` da API FastAPI.
- Nas chamadas inter-serviços via `httpx` (ex.: `content-service` a consultar `social-service`/`analytics-service` ou a emitir notificações `NEW_CONTENT` em `BackgroundTasks`), a indisponibilidade de um serviço auxiliar é tratada com *fallback* seguro e sinalizada no campo `degraded_services`.

---

## 3. Arquitetura da Aplicação Android

### 3.1 Kotlin + Jetpack Compose + MVVM + Unidirectional Data Flow (UDF)

A interface da aplicação foi desenvolvida **100% em Kotlin e Jetpack Compose** (sem layouts XML), estruturada estritamente em camadas:

1. **Camada de UI (`ui/` e `feature/`):** *Composables* declarativos sem lógica de negócio (*state hoisting*), observando um `StateFlow<UiState>` imutável via `collectAsStateWithLifecycle()`.
2. **Camada de Apresentação (`*ViewModel`):** Expõe estado imutável e processa intenções do utilizador sem qualquer dependência de classes Android UI (`Context`, `View`, `Toast`), comunicando exclusivamente com interfaces de repositório e provedores de estado.
3. **Camada de Dados (`data/repository/`):** Implementa o padrão **Single Source of Truth (SSOT)** coordenando a base de dados local **Room v5** (`ApexDexDatabase`) e a API remota **Retrofit** (`ApexDexApiService`, com deteção automática de host `10.0.2.2:8080` em emulador vs. `localhost:8080` em telemóvel físico via `adb reverse`) com chamadas executadas em `Dispatchers.IO`.

### 3.2 Estratégia *Offline-First*, Rascunhos Locais e Sincronização com `WorkManager`

- **Leitura imediata:** Os ecrãs (`FeedScreen`, `ExploreScreen`, `ProfileScreen`, `CollectionDetailScreen`, `DashboardScreen`, `NotificationsScreen`) observam `Flow`s provenientes dos DAOs do Room (`ContentEntity`, `UserEntity`, `CollectionEntity`, `NotificationEntity`), apresentando os dados em cache mesmo sem internet enquanto disparam atualizações assíncronas.
- **Rascunhos locais (`DraftEntity` / `DraftDao`):** O utilizador pode guardar publicações incompletas offline no `PublishScreen` (incluindo fotos/vídeo locais copiados para `filesDir/media`, coordenadas e telemetria) e retomá-las ou eliminá-las no separador **Rascunhos** do `ProfileScreen`.
- **Fila blindada de publicações e ações sociais offline (`PendingUploadEntity` + `PendingSocialActionEntity` + `PendingUploadWorker`):** Publicações (com `routePointsJson`, métricas e anexos) e interações sociais (**likes, avaliações e comentários**) efetuadas sem rede são guardadas em Room (`PENDING_SYNC`) com resposta otimista local e sincronizadas automaticamente em 3 momentos: reconexão (`ConnectivityObserver`), arranque/refresh no `FeedViewModel` (ou botão *"Sincronizar agora"*) e `PendingUploadWorker` (*expedited* + periódico de 15 min). Ficheiros locais corrompidos/removidos são ignorados graciosamente sem bloquear metadados e `retryCount` impede ciclos infinitos em erros `4xx`.

### 3.3 Hardware Real, Sensores Dinâmicos, AI Scanner e Adaptabilidade

- **Monitor Unificado de Adaptação (`DeviceAdaptationMonitor`):** Combina `BatteryMonitor` e `ConnectivityObserver` num perfil reativo (`isEcoMode`, intervalos GPS, modo do acelerómetro e resolução máxima Coil `LocalImageTargetSizePx`: `640px` em Modo Eco vs. `1440px` normal), exibindo um banner discreto no topo do `ProfileScreen` quando ativo.
- **Localização (`LocationTracker`):** Utiliza `FusedLocationProviderClient` para carimbo GPS pontual (com opção **Limpar localização** no `PublishScreen` e botão **Abrir no GPS / Navegar** via `geo:` no `ContentDetailScreen`) e atualizações contínuas (`callbackFlow` + `flatMapLatest` sobre `isEcoMode`). Reajusta dinamicamente a prioridade/frequência mesmo durante uma gravação ativa (`PRIORITY_HIGH_ACCURACY` a `2s` vs. `PRIORITY_BALANCED_POWER_ACCURACY` a `6s` em Modo Eco).
- **Acelerómetro (`AccelerometerMonitor`):** Utiliza `SensorManager` com `Sensor.TYPE_LINEAR_ACCELERATION` (e *fallback* automático para `Sensor.TYPE_ACCELEROMETER` + filtro passa-alto `alpha = 0.8f`), reagindo igualmente via `flatMapLatest` ao Modo Eco (`SENSOR_DELAY_UI` vs. `SENSOR_DELAY_NORMAL`) para calcular força G instantânea, pico máximo e suavidade do piso (`Suave`, `Moderado`, `Irregular`), com `unregisterListener` garantido em `awaitClose`.
- **Gravação em Primeiro Plano (`RoadTripRecordingService`):** `ForegroundService` (`foregroundServiceType="location"`) com canal de notificação dedicado que mantém a recolha de telemetria ativa com o ecrã bloqueado e partilha o estado via `RoadTripRecordingCoordinator` (`StateFlow<RecordingMetrics>`).
- **Câmara, Enquadramento 3:4, Selo Técnico & AI Car & Moto Scanner (`CameraAndFileHelper`, `MediaFramingDialog`, `VehicleAiScanner`):** Suporta captura por `FileProvider` (`TakePicture`), seleção múltipla até 5 fotografias (`PickMultipleVisualMedia(5)`) e vídeo (`VideoOnly`), **enquadrador interativo `3:4`** (para fotos: *pinch-to-zoom* `1x..3.5x`, arrasto, `Crop`/`Fit` sobre `#111820`, rotação `90°`, regra dos terços e recorte JPEG real `1080×1440`; para vídeos: pré-visualização `3:4` com `Crop`/`Fit` persistido via `#fit=`), **selo minimalista opcional de telemetria/veículo** estampado na foto principal de forma não destrutiva (`applyTelemetryOverlay`), compressão JPEG adaptativa (`1600px @ 85%` em Wi-Fi vs. `1024px @ 68%` em rede celular/Eco), visualização em carrossel `HorizontalPager` + `VideoView` (`ContentMediaGallery`) e **reconhecimento visual de veículos via Google Gemini 3.5 Flash Lite** (`POST /api/contents/identify` em `multipart/form-data` com compressão `max 1024px @ 85%`), mantendo em paralelo **Google ML Kit Text Recognition OCR** (`16.0.1`) e **Image Labeling** (`17.0.9`) como pista auxiliar e *fallback* offline total (`local_fallback` com regra de honestidade sem modelos inventados).
- **Permissões no Ponto de Uso e *Fallbacks*:** `ACCESS_FINE_LOCATION`, `CAMERA` e `POST_NOTIFICATIONS` (com cartão contextual de ativação no `NotificationsScreen` no Android 13+) são pedidas apenas no ponto de uso com *rationale* e *fallbacks* funcionais.

### 3.4 Notificações Android 13+, Social & *Deep Links*

O `NotificationPollWorker` consulta periodicamente (15 minutos) e no arranque da app o `notification-service`, atualizando a cache Room e o indicador visual no `FeedScreen` e `ProfileScreen`. Para novos eventos não lidos (`FOLLOW`, `LIKE`, `COMMENT`, `RATE`, `SHARE`, `MESSAGE`, `NEW_CONTENT`), o `ApexDexNotificationManager` verifica `POST_NOTIFICATIONS` no Android 13+ e emite notificações locais com *deep links* (`apexdex://content/{id}`, `apexdex://profile/{id}`, `apexdex://messages/{userId}`, `apexdex://notifications`). No domínio social, a interface separa partilha nativa (`Share` -> `Intent.ACTION_SEND`) de envio interno por mensagem (`Send` -> `ShareToUserBottomSheet` em todos os feeds/listas), disponibiliza **Nova Mensagem** pesquisável e mini-cartões clicáveis nas conversas, bem como edição de perfil e consulta direta das listas de **Seguidores** e **A Seguir**.

---

## 4. Design System (Editorial Motorsport — Porcelain & Midnight)

O tema visual (`ApexDexTheme`) adota superfícies planas de alto contraste, zero gradientes lilases/roxos e zero emojis na interface (100% vetores Material Icons Extended):

- **Light Mode (padrão):** Fundo **Porcelain (`#F3F4F2`)**, cartões/blocos editoriais em branco puro `#FFFFFF`, superfícies secundárias `#EAECE9`, divisórias `0.5.dp` em `#DFE2DD`, texto **Midnight (`#111820`)** / `#5A6470`, cor primária única **Apex Blue (`#075DB8`)** e **Performance Orange (`#E87532`)** exclusivamente para telemetria/performance e destaques ativos.
- **Dark Mode:** Fundo **Midnight (`#111820`)**, superfícies elevadas `#1A222D` / `#222C3A`, divisórias `#2B3645`, texto `#F3F4F2`/`#9BA6B2`, alternável no topo do `ProfileScreen` e persistido em `DataStore`.
- **Hierarquia Editorial em Todos os Ecrãs:** Cantos consistentes (`8.dp` etiquetas/chips, `12.dp` fotografias/botões/inputs, `16.dp` cartões), separação por espaço negativo Porcelain e divisórias `0.5.dp` (zero caixas aninhadas) e números tabulares (`fontFeatureSettings = "tnum"`). Inclui:
  - **Feed (`FeedScreen`, `ContentCard`):** Fotografia dominante `3:4` edge-to-edge (ou drawable padrão dedicado por categoria quando sem foto), `Snackbar` fixo na base com ação **"Entrar"** para Visitantes em qualquer posição de scroll, menu **3 pontinhos (`...`)** no cabeçalho, barra de interações imediata abaixo da imagem (`Gosto`, `Comentar`, `Enviar` à esquerda; `Rating` + `Guardar` à direita), ordenação transparente (**Mais recentes**, **Melhor classificação**, **Mais interações**, **Mais vistos**) idêntica em *"Para Ti"* e *"Explorar"*, e pré-seleção automática das categorias favoritas no *"Para Ti"* (com botão *Limpar*).
  - **Explorar (`ExploreScreen`):** Barra de pesquisa no topo, ordenação transparente idêntica ao Feed, linha única de filtros **só-ícones** (toque curto multi-seleção; **pressão longa** com feedback háptico ou ícone `Tune` abrindo filtros avançados de Distância, Vel. Média, Pico G, Rating, Suavidade do Piso **Suave/Moderado/Irregular**, Localização, Raridade e Ano) e grelha editorial de **2 colunas (`3:4`)**.
  - **Detalhe (`ContentDetailScreen`):** Galeria `3:4` edge-to-edge (respeitando enquadramento `Crop`/`Fit` de vídeo), `Snackbar` fixo para Visitantes, registo automático e não bloqueante de visualizações (`POST /api/analytics/views/{id}` -> Room), menu `...` no cabeçalho, **mapa geográfico real OpenStreetMap (`osmdroid`)** com polilinha *Apex Blue* (`#075DB8`), marcadores **Partida**/**Chegada** e zoom automático à *bounding box*, avaliação interativa `1–5` estrelas, botões **"Seguir Rota no GPS"** (waypoints Google Maps) e **"Exportar GPX"**, painel de telemetria em grelha de 2 colunas e comentários naturais.
  - **Criação & Edição (`PublishScreen`):** Suporte a criação e edição (`PUT /contents/{id}`), limpeza integral `resetForm()` após publicar ou guardar rascunho, seletor de categoria **só-ícones**, **enquadrador interativo `3:4`** automático para fotos e vídeos, **selo técnico opcional na foto** com pré-visualização ao vivo, formulário adaptado por categoria e **Pré-Visualização Compacta**.
  - **Perfil & Garagem Digital (`ProfileScreen`, `DashboardScreen`):** `PullToRefreshBox` + atualização automática em tempo real ao entrar no ecrã (`analytics-service` com *fallback* local), **Dashboard Analítico ao vivo** diretamente no perfil (KPIs + histograma 1–5 estrelas), banner de imagem de capa editável (`POST /users/me/cover`) atrás do avatar (`76.dp`), estatísticas simétricas, **Garagem Digital** destacada em cartões panorâmicos (`16:10`), filtro **só-ícones** + **grelha de 3 colunas (`3:4`)** estilo Instagram/TikTok e aba **Rascunhos**.

---

## 5. Estratégia de Testes e Validação

1. **Validação Backend End-to-End:** Testes ao vivo contra os 6 contentores Docker (`gateway` + 5 microsserviços em estado `healthy`) povoados por `backend/seed.py`, confirmando persistência isolada, upload de imagens/vídeos, `PUT /api/users/me`, pesquisa em `bio`, `liked_by_me`, `POST /api/contents/identify` (OCR exato e fallback honesto), histograma `0–5` no dashboard (`degraded_services: []`) e resposta JSON `503` do Gateway na paragem controlada de um serviço.
2. **Testes Unitários em JVM (`src/test`):** Repositórios *fake* em memória (`FakeContentRepository`, `FakeSocialRepository`, `FakeAnalyticsRepository`) sobre interfaces puras, validando:
   - `FeedViewModelTest` (4 testes): ordenação por popularidade e restrições de Visitante, seleção múltipla de categorias, ordenação, pré-seleção automática dos interesses do perfil no separador *"Para Ti"* (com limpeza e ordenação), e remoção de publicações.
   - `PublishViewModelTest` (5 testes): gravação ao vivo (`LIVE`), fila offline (`PendingUploadEntity`), limpeza de GPS, rascunhos locais com limpeza integral `resetForm()`, identificação exata do AI Scanner e regra de honestidade sem modelos inventados perante etiquetas genéricas.
   - `DashboardViewModelTest` (2 testes): mapeamento do histograma `0–5` estrelas e *graceful degradation* com cálculo local a partir da cache Room quando o `analytics-service` falha.
   - `DistanceAndGpsTest` (3 testes): formatação `m`/`km` (`DistanceFormatter`), filtragem de baixa precisão (`accuracy > 30f`) e deriva GPS parado, simplificação de traçado `> 500` pontos preservando extremos e geração de XML GPX 1.1 válido.
3. **Teste de UI Jetpack Compose (`src/androidTest`):** `ApexDexUiTest` com `createComposeRule()` verificando a renderização editorial do `AuthScreen`, transição para Modo Visitante e abertura do formulário de Login.
4. **Compilação Gradle:** Projeto validado com `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` (JDK 21).
