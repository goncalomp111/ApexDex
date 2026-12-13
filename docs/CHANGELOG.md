# ApexDex — Registo de Alterações (CHANGELOG)

Todas as alterações relevantes do projeto são documentadas neste ficheiro por fase e data.

---

## [Fase 1] — 2026-12-04

### Documentação Inicial (`/docs`)
- Criada a estrutura completa de documentação viva em Português (PT-PT):
  - `docs/00-PROJECT-OVERVIEW.md`: Visão geral, requisitos funcionais/não-funcionais e matriz de rastreabilidade.
  - `docs/01-ARCHITECTURE-BACKEND.md`: Diagrama ASCII, descrição dos 5 microsserviços, isolamento e estratégia de *graceful degradation*.
  - `docs/02-API-SPECIFICATION.md`: Especificação REST completa via API Gateway (`/api/...`).
  - `docs/03-ARCHITECTURE-ANDROID.md`: Esqueleto MVVM + UDF + Room + WorkManager + ciclo de vida de sensores.
  - `docs/04-DESIGN-SYSTEM.md`: Tema visual Apple Travel (Light Mode padrão + Dark Mode), tokens de cores, tipografia e componentes base.
  - `docs/05-DECISIONS-LOG.md`: ADRs iniciais (ADR-001 a ADR-005).

### Infraestrutura Backend (`/backend`)
- Implementados os 5 microsserviços independentes em FastAPI + SQLAlchemy/SQLite dedicado + Pydantic:
  - `backend/user-service` (porta 8001)
  - `backend/content-service` (porta 8002)
  - `backend/social-service` (porta 8003)
  - `backend/analytics-service` (porta 8004)
  - `backend/notification-service` (porta 8005)
- Configurado o API Gateway Nginx (`backend/gateway/nginx.conf`) e orquestração em `backend/docker-compose.yml` (porta `8080`) com *timeouts* curtos e fallback JSON de *graceful degradation*.
- Criado o script `backend/seed.py` para povoamento inicial com 4 utilizadores, 8 conteúdos (Road Trips portuguesas + Car/Moto Spottings), avaliações 0–5, comentários, gostos, coleções/garagens, mensagens partilhadas e notificações.

### Verificação e Testes (2026-12-04)
- Stack completo construído e iniciado com `docker compose up --build -d` (todos os 6 contentores em estado `Up`).
- Script `backend/seed.py` executado com sucesso contra `http://localhost:8080`, incluindo upload de imagens PNG e serviço estático via `/uploads/...`.
- Validados todos os fluxos REST (autenticação, pesquisa, seguidores, feed personalizado, avaliações 0–5, likes, comentários, coleções, mensagens, dashboard analítico com histograma 0–5 e notificações) bem como o fallback JSON `503` do Gateway Nginx perante paragem controlada de um serviço.

---

## [Fase 2] — 2026-12-04

### Fundação Android (`/android`)
- Criado o projeto Android nativo em Kotlin + Gradle Kotlin DSL (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`) com Jetpack Compose BOM, Material 3, Navigation Compose, Room (KSP), DataStore Preferences, Retrofit + OkHttp + Kotlinx Serialization, Coil, Coroutines/Flow, Google Play Services Location e WorkManager.
- Configurado `AndroidManifest.xml` com permissões (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `CAMERA`, `POST_NOTIFICATIONS`) e `FileProvider` (`res/xml/file_paths.xml`).
- Implementados os pacotes base em `com.apexdex.app`:
  - `core/network`: Cliente Retrofit para `http://10.0.2.2:8080/api/`, `AuthInterceptor` JWT, *timeouts* curtos (`4s`/`6s`) e DTOs `@Serializable`.
  - `core/database`: `ApexDexDatabase` (Room) com `ContentEntity`, `UserEntity`, `CollectionEntity`, `PendingUploadEntity` e DAOs reativos (`Flow`).
  - `core/datastore`: `SessionAndPreferencesManager` para JWT, sessão, modo visitante e preferência de tema (`LIGHT` padrão / `DARK` / `SYSTEM`).
  - `core/device`: `ConnectivityObserver` (`StateFlow<NetworkStatus>`) e `BatteryMonitor` (`StateFlow<BatteryState>`).
  - `ui/theme` e `ui/components`: Design System Apple Travel completo (`ApexDexTheme`) e componentes reutilizáveis sem estado (`OfflineBanner`, `ContentCard`, `CategoryFilterRow`, `StarRatingBar`, `RarityBadge`, `EmptyOrErrorState`).

### Módulos Funcionais MVVM + UDF (`/android`)
- **`feature/auth`:** Boas-vindas estilo editorial Apple com Login, Registo (seleção de interesses) e acesso imediato "Explorar como Visitante".
- **`feature/feed`:** Feed com indicador adaptativo/offline, alternador de tema Claro/Escuro, feed por popularidade + banner de convite para Visitantes, alternador "Para Ti" vs. "Explorar" para registados, filtros por categoria e ordenação (`recent`, `rating`, `views`, `interactions`).
- **`feature/explore`:** Pesquisa em tempo real com separadores **Conteúdos** e **Utilizadores** (por `username` ou `bio`).
- **`feature/profile`:** Perfis público e próprio (`profile/{userId}`), contadores de seguidores/a seguir, botão **Seguir / A Seguir** e lista de publicações do utilizador.
- **`navigation`:** `AppNavGraph` com `BottomNavigationBar` minimalista (4 separadores: `Feed`, `Explorar`, `Publicar`, `Perfil`), rotas com IDs primitivos (`contentDetail/{contentId}`, `profile/{userId}`) e ecrã de detalhe/placeholder de publicação.

### Compilação e Documentação (2026-12-04)
- Compilado com sucesso via `./gradlew assembleDebug` (`BUILD SUCCESSFUL`, APK gerado em `android/app/build/outputs/apk/debug/app-debug.apk`).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-006` a `ADR-008`) e `docs/CHANGELOG.md`.

---

## [Fase 3] — 2026-12-04

### Hardware, Sensores e Foreground Service (`/android`)
- **`core/hardware/LocationTracker.kt`:** Integração `FusedLocationProviderClient` para localização única e contínua (`Flow<LocationPoint>`) com adaptação automática de prioridade/intervalo segundo `BatteryMonitor` (`HIGH_ACCURACY` vs. `BALANCED_POWER_ACCURACY`).
- **`core/hardware/AccelerometerMonitor.kt`:** Leitura via `SensorManager` (`TYPE_LINEAR_ACCELERATION` com *fallback* `TYPE_ACCELEROMETER` + filtro passa-alto), cálculo de força G atual/pico e índice de suavidade do piso (`Suave`, `Moderado`, `Irregular`), com `unregisterListener` garantido em `awaitClose`.
- **`core/hardware/CameraAndFileHelper.kt`:** Geração de URIs seguros via `FileProvider` (`TakePicture`), seleção via `PickVisualMedia` e compressão JPEG adaptativa conforme estado da rede (`ConnectivityObserver`) e bateria (`BatteryMonitor`).
- **`service/RoadTripRecordingService.kt` & `RoadTripRecordingCoordinator.kt`:** `ForegroundService` (`foregroundServiceType="location"`) com `NotificationChannel` e notificação em tempo real (tempo, distância, pico G) e estado `StateFlow<RecordingMetrics>` independente da UI.
- **`core/sync/PendingUploadWorker.kt`:** Worker `WorkManager` (`NetworkType.CONNECTED`) para sincronização automática de rascunhos offline em `PendingUploadEntity`.

### Módulos `publish`, `detail` Completo & `social` (`/android`)
- **`feature/publish`:** Substituído o placeholder por `PublishViewModel` e `PublishScreen` completos (modos `LIVE`/`LOCAL`, 4 categorias, gravação ao vivo com *rationale* e *fallback* manual, câmara/galeria + carimbo GPS, campos Pokédex e fila offline).
- **`data/repository/SocialRepository.kt`:** Implementado suporte completo ao `social-service` (ratings 0–5, likes, comentários, coleções/garagens com cache Room, partilha interna e mensagens).
- **`feature/detail`:** `ContentDetailViewModel` e `ContentDetailScreen` atualizados com registo não bloqueante de visualizações, cartões de telemetria/ficha técnica, seletor 0–5 estrelas, likes, comentários, `ModalBottomSheet` **"Guardar na Garagem"**, seletor **"Enviar a Utilizador"** e partilha nativa (`Intent.ACTION_SEND`).
- **`feature/social` & `feature/profile`:** Criado `MessagesScreen` (`inbox` e `messages/{otherUserId}`) e adicionados atalhos no perfil para caixa de entrada e envio de mensagem direta.
- **`navigation/AppNavGraph.kt` & `AndroidManifest.xml`:** Ligadas todas as novas rotas e declarado `RoadTripRecordingService`.

### Compilação e Documentação (2026-12-04)
- Compilado com sucesso via `./gradlew assembleDebug` (`BUILD SUCCESSFUL` sem erros).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/05-DECISIONS-LOG.md` (`ADR-009` a `ADR-011`) e `docs/CHANGELOG.md`.

---

## [Fase 4 — Final] — 2026-12-04

### Dashboard Analítico & Coleções/Garagens (`/android`)
- **`data/repository/AnalyticsRepository.kt` & `feature/dashboard/`:** Implementados `AnalyticsRepository`, `DashboardViewModel` e `DashboardScreen` consumindo `GET /api/analytics/users/{userId}/dashboard`, com cartões KPI, histograma animado de ratings `0–5★` em `Canvas`, distribuição Pokédex por raridade, histórico de publicações e *Graceful Degradation* para estatísticas locais Room (`"Estatísticas em modo local (serviço analítico indisponível)"`).
- **`feature/profile/CollectionDetailViewModel.kt` & `CollectionDetailScreen.kt`:** Adicionada navegação direta do perfil para `collectionDetail/{collectionId}` e `dashboard/{userId}` com listagem e remoção de itens das garagens personalizadas.

### Notificações Android 13+, Deep Links & Sincronização Periódica (`/android`)
- **`core/notifications/ApexDexNotificationManager.kt`:** Registo do canal `apexdex_social_updates`, verificação de `POST_NOTIFICATIONS` no Android 13+ com degradação silenciosa e *PendingIntent* com *deep links* (`apexdex://content/{id}`, `apexdex://profile/{id}`, `apexdex://messages`, `apexdex://notifications`).
- **`core/sync/NotificationPollWorker.kt` & `core/database/`:** Room atualizado para versão `2` com `NotificationEntity` e `NotificationDao`; `NotificationPollWorker` agendado periodicamente a cada 15 minutos e no arranque da app.
- **`feature/notifications/NotificationsScreen.kt` & `NotificationsViewModel.kt`:** Ecrã de notificações com marcação como lida (`PATCH /api/notifications/{id}/read`) e badges de não lidas no topo do `FeedScreen` e `ProfileScreen`.

### Testes Automatizados & Documentação Final
- Criados repositórios *fake* em `src/test/java/com/apexdex/app/fakes/` (`FakeContentRepository`, `FakeSocialRepository`, `FakeAnalyticsRepository`, `FakeTestSupport`).
- Criados testes unitários `FeedViewModelTest` (2 testes), `PublishViewModelTest` (2 testes) e `DashboardViewModelTest` (2 testes), além do teste Compose `ApexDexUiTest` em `src/androidTest/`.
- Executado `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug`: **`BUILD SUCCESSFUL`**, 6/6 testes unitários aprovados (0 falhas, 0 ignorados) e APK + `androidTest` compilados sem erros.
- Atualizados `docs/00-PROJECT-OVERVIEW.md` (rastreabilidade 100%), `docs/03-ARCHITECTURE-ANDROID.md`, `docs/05-DECISIONS-LOG.md` (`ADR-012`, `ADR-013`) e `docs/CHANGELOG.md`; criados `docs/06-REPORT-DRAFT.md` e `docs/07-DEMO-SCRIPT.md`.

---

## [Fase 5 — Redesign Visual Editorial Motorsport] — 2026-12-11

### Design System & Componentes (`ui/theme`, `ui/components`)
- **Paleta Plana de Alto Contraste (`Color.kt`, `Theme.kt`):** Light Mode em branco puro (`#FFFFFF`, secundário `#F5F6F8`, divisórias `#E5E7EB`, texto `#0F1115`/`#5C6470`, **Azul Motorsport `#0057B8`**, **Laranja Apex `#E04F16`**) e Dark Mode OLED (`#090A0C`, superfícies `#14161A`, divisórias `#242830`, texto `#F4F5F7`/`#9AA1AC`). Eliminados tons lilás/roxo (incluindo *surface containers* do Material 3 e raridade `EPIC`).
- **Formas Arquitetónicas (`Shape.kt`):** Substituídos todos os raios em cápsula (`100.dp`) por cantos técnicos (`8.dp` chips com contorno `1.dp`, `10.dp` botões e campos de texto, `12.dp` cartões interiores).
- **Tipografia Editorial & Números Tabulares (`Type.kt`):** Configurado `fontFeatureSettings = "tnum"` em `TabularMetricStyle`, `TelemetryValueStyle` e `KpiValueStyle`, com *letterSpacing* refinado em títulos e labels técnicos em maiúsculas.
- **`ContentCard.kt` Edge-to-Edge:** Removidas margens laterais e elevação; cada publicação ocupa `100%` da largura separada por `HorizontalDivider(0.5.dp)`, com cabeçalho (`52.dp`, `InitialsAvatar` `32.dp`, localização e categoria/data), foto de ponta a ponta (`4:3` rotas/miradouros, `4:5` spotting), faixa integrada `ContentTelemetrySpecsStrip` de 3 colunas iguais com divisórias verticais (`1.dp`) e barra de ações vetoriais com `StarRatingBar`.
- **`SkeletonPostPlaceholder.kt`:** Criados *skeleton placeholders* pulsantes neutros para carregamentos com lista vazia.
- **Zero Emojis / Símbolos Estrela:** Substituídos todos os símbolos `★` e emojis por vetores Material Icons (`Icons.Outlined.*` / `Icons.Rounded.*`) com `contentDescription` adequado.

### Polimento de Ecrãs & Navegação (`feature/*`, `navigation/AppNavGraph.kt`)
- **`AuthScreen.kt`:** Fundo editorial limpo, logótipo tipográfico **APEXDEX** com subtítulo técnico, inputs de `10.dp` e botões sólidos de alto contraste (`Iniciar Sessão`, `Criar Conta`, `Continuar como Visitante`).
- **`FeedScreen.kt`:** TopBar minimalista com **ApexDex** à esquerda e apenas **Notificações** (com ponto indicador discreto `8.dp`) e **Mensagens** à direita; alternador Light/Dark consolidado no topo do `ProfileScreen`; *skeletons* durante carregamento inicial.
- **`AppNavGraph.kt`:** `NavigationBar` compacta (`64.dp`, `tonalElevation = 0.dp`, `indicatorColor = Color.Transparent`) destacando ícone preenchido e label ativo na cor primária.
- **`ExploreScreen.kt`, `ContentDetailScreen.kt`, `DashboardScreen.kt`, `ProfileScreen.kt`, `PublishScreen.kt`, `CollectionDetailScreen.kt`, `NotificationsScreen.kt`, `MessagesScreen.kt`:** Alinhados 100% com a linguagem visual editorial, *edge-to-edge* e formas arquitetónicas.

### Validação & Documentação
- Atualizado `ApexDexUiTest.kt` para os novos rótulos editoriais do `AuthScreen`.
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (100% dos testes unitários aprovados, APK debug e `androidTest` compilados sem erros).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-014`) e `docs/CHANGELOG.md`.

### Mosaico Fotográfico Assimétrico no `ExploreScreen` (2026-12-11)
- **`ExploreScreen.kt`:** Substituída a lista vertical de `ContentCard` no separador **Conteúdos** pelo mosaico assimétrico estilo Instagram Explore (`ExploreMosaicGrid`, `ExploreMosaicTile` e `ExploreMosaicSkeletonGrid`):
  - Blocos de 3 itens (`contents.chunked(3)`) com espaçamento de `2.dp` e alternância par/ímpar (2 quadradas + 1 vertical vs. 1 vertical + 2 quadradas) com alinhamento pixel-perfect via `BoxWithConstraints`, além de *fallback* limpo para 1 (`4:3`) ou 2 (`1:1`) itens finais.
  - Células fotográficas *edge-to-edge* (`0.dp`) com `AsyncImage` (`ContentScale.Crop`), indicador vetorial branco `16.dp` em círculo `24.dp` semitransparente no canto superior direito (`Route`, `DirectionsCar`, `TwoWheeler`, `Landscape`) e abertura direta do detalhe ao tocar.
  - *Skeleton loading* em 2 blocos assimétricos pulsantes neutros quando `isLoading && contents.isEmpty()`.
  - Barra de pesquisa, chips de categoria, ordenação e separador **Utilizadores** preservados intactos.
- Executado `.\gradlew.bat --no-daemon compileDebugKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** sem erros.
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-015`) e `docs/CHANGELOG.md`.

### Correções para Dispositivo Físico USB & Edge-to-Edge Insets (2026-12-11)
- **`core/network/NetworkModule.kt`:** Adicionada deteção automática de emulador vs. dispositivo físico (`Build.FINGERPRINT`, `Build.MODEL`, `Build.HARDWARE`, `Build.PRODUCT`) usando `http://10.0.2.2:8080` em emulador e `http://localhost:8080` em dispositivo físico (`adb reverse tcp:8080 tcp:8080`), aplicada ao `API_BASE_URL` do Retrofit e ao `resolveMediaUrl()` (com normalização de URLs locais).
- **`res/xml/network_security_config.xml` & `AndroidManifest.xml`:** Adicionada configuração explícita de segurança de rede autorizando tráfego HTTP *cleartext* para `localhost`, `127.0.0.1` e `10.0.2.2`.
- **`navigation/AppNavGraph.kt`:** Removida a altura fixa `.height(64.dp)` da `NavigationBar` e aplicado `windowInsets = NavigationBarDefaults.windowInsets` para respeitar os botões/gestos do sistema sem cortar os ícones.
- Executado `.\gradlew.bat --no-daemon compileDebugKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** sem erros.
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/05-DECISIONS-LOG.md` (`ADR-016`) e `docs/CHANGELOG.md`.

---

## [Fase 6 — Correção Analytics, Rascunhos, Multimédia, AI Scanner & Adaptação Eco] — 2026-12-11

### Backend (`analytics-service`, `content-service`, `gateway`)
- **Correção `analytics-service`:** Reordenada a rota `POST /analytics/views/summary` acima de `POST /analytics/views/{content_id}`, eliminando o erro `422 Unprocessable Entity` que gerava falsos avisos de degradação graciosa no `FeedScreen` e `ExploreScreen`.
- **`content-service` Multimédia & AI Pokédex:** Adicionadas colunas `media_urls_json` e `video_url` (com migração automática SQLite), suporte a upload de vídeos (`.mp4`, `.mov`, `.webm`, `.mkv`, limite Gateway `50M`), e novo endpoint `POST /contents/identify` (exposto em `/api/contents/identify` e `/api/v1/contents/identify`) com catálogo Pokédex interno de carros e motas.
- **Verificação Docker ao vivo:** Serviços reconstruídos (`docker compose up --build -d`) e validados com `degraded_services: []` e resposta `200 OK` em `/api/contents`, `/api/analytics/users/1/dashboard` e `/api/v1/contents/identify`.

### Funcionalidades Android (`/android`)
- **Usabilidade GPS, Partilha & Mensagens:**
  - Botão **Limpar localização** (`Icons.Rounded.Close`) no `PublishScreen`.
  - Botão **Abrir no GPS / Navegar** (`Icons.Rounded.Navigation`, `geo:` Intent + fallback) para `ROAD_TRIP` com coordenadas no `ContentDetailScreen`.
  - Separação clara entre **Partilha Externa** (`Icons.Rounded.Share` -> `Intent.ACTION_SEND`) e **Enviar por Mensagem** (`Icons.AutoMirrored.Rounded.Send` -> `ShareToUserBottomSheet` pesquisável com nota opcional e `Snackbar`) no `ContentCard`, `FeedScreen` e `ContentDetailScreen`.
  - **Nova Mensagem** (`Icons.Rounded.EditNote`) pesquisável no `MessagesScreen` + mini-cartões visuais clicáveis (`SharedContentMiniCard`) para publicações partilhadas nas bolhas de chat.
- **Rascunhos Locais (`Room v3`):** Criados `DraftEntity`, `DraftDao` e `LocalDraft`, botão **Guardar Rascunho** no `PublishScreen`, rota `publish/draft/{draftId}` e separador **Rascunhos (N)** no `ProfileScreen` (abrir para editar/publicar ou eliminar).
- **Múltiplas Fotos & Vídeo:** Seleção múltipla (`PickMultipleVisualMedia(5)`) e vídeo (`VideoOnly`) com miniaturas removíveis no `PublishScreen`; novo componente `ContentMediaGallery` (`HorizontalPager` com contador `1/N` e pontos + `VideoView` com `MediaController`).
- **AI Car & Moto Scanner:** Adicionado Google ML Kit Image Labeling (`com.google.mlkit:image-labeling:17.0.9`) em `VehicleAiScanner`, botão **Identificar Veículo (IA)**, cartão de sugestão com confiança e botão **Aplicar Dados** (com fallback offline).
- **Adaptação por Bateria e Conectividade:** Criado `DeviceAdaptationMonitor` adaptando automaticamente frequência de GPS/Acelerómetro e resolução de carregamento Coil (`LocalImageTargetSizePx`), com banner discreto de **Modo Eco Ativo** no topo do `ProfileScreen`.
- **Validação & Testes:** Adicionados testes unitários em `PublishViewModelTest` para `clearLocation`, `saveDraft` e `identifyVehicleWithAi`/`applyAiSuggestion`; executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (8/8 testes unitários aprovados, `androidTest` e APK debug compilados sem erros).
- Atualizados `docs/02-API-SPECIFICATION.md`, `docs/03-ARCHITECTURE-ANDROID.md`, `docs/05-DECISIONS-LOG.md` (`ADR-017`, `ADR-018`) e `docs/CHANGELOG.md`.

---

## [Fase 7 — Correções da Auditoria Técnica & Sincronização Completa] — 2026-12-11

### Backend (`user-service`, `content-service`, `social-service`, `docker-compose.yml`)
- **Notificações diferenciadas (`social-service`, `content-service`):**
  - `POST /api/social/messages/share` emite agora `type = "MESSAGE"` com `reference_id = sender_id` em mensagens diretas sem conteúdo anexo, mantendo `type = "SHARE"` com `reference_id = content_id` quando existe publicação partilhada; mensagem de avaliação limpa (`{score}/5` em vez de `★`).
  - `POST /api/contents` passa a notificar em *background* (`BackgroundTasks`) todos os seguidores do autor (`GET /users/{id}/followers` -> `POST /notifications` com `type = "NEW_CONTENT"` e `reference_id = content.id`), com degradação graciosa caso `user-service` ou `notification-service` estejam indisponíveis.
- **Persistência real do Like (`social-service`):** `GET /api/social/contents/{id}/ratings` (com JWT opcional via `get_optional_user`) e `POST /rate` incluem agora o campo `liked_by_me: bool` calculado a partir da tabela `ContentLike`.
- **Edição de Perfil & Pesquisa em Biografia (`user-service`):** Adicionado `PUT /api/users/me` (`full_name`, `bio`, `interests`) e incluído `User.bio.ilike(term)` no filtro `GET /api/users?q=`.
- **Healthchecks Docker (`backend/docker-compose.yml`):** Adicionados blocos `healthcheck` leves em Python (`urllib.request.urlopen` contra `/health`) nos 5 microsserviços; reconstruídos via `docker compose up -d --build` e validados todos em estado `(healthy)`.

### Aplicação Android (`/android`)
- **Deep Links & Notificações Android 13+:** `ApexDexNotificationManager` e `NotificationsScreen` encaminham `MESSAGE` para `messages/{senderId}` (`apexdex://messages/{senderId}`), `NEW_CONTENT` para `contentDetail/{contentId}` com ícone `Icons.Rounded.Explore`, e apresentam banner contextual no topo do `NotificationsScreen` para solicitar `POST_NOTIFICATIONS` no Android 13+.
- **Hidratação `liked_by_me`:** `RatingsSummaryDto`, `RatingSummary`, `EntityMappers` e `ContentDetailViewModel` hidratam o estado real de gosto vindo do servidor.
- **Edição de Perfil, Listas de Seguidores/A Seguir, KPI de Gostos & Envio por DM Universal:**
  - `ProfileScreen` / `ProfileViewModel` / `UserRepository`: adicionado `ModalBottomSheet` **Editar Perfil** (`full_name`, `bio` e chips de interesses que atualizam servidor + `SessionAndPreferencesManager.interests`) e contadores clicáveis **Seguidores** / **A Seguir** com navegação direta para cada perfil.
  - `DashboardScreen`: adicionado `KpiCard` **GOSTOS** (`state.totalLikes`).
  - `ProfileScreen`, `DashboardScreen`, `CollectionDetailScreen` e `AppNavGraph`: ligado o botão avião de papel (`onSendMessageClick`) do `ContentCard` diretamente ao `ShareToUserBottomSheet` com `Snackbar` de confirmação.
- **Sensores Dinâmicos (`LocationTracker`, `AccelerometerMonitor`):** Migrados para `flatMapLatest` sobre `DeviceAdaptationMonitor.profile.map { it.isEcoMode }.distinctUntilChanged()`, reajustando automaticamente a cadência de GPS e acelerómetro mesmo durante uma gravação em curso.

### Validação & Sincronização Completa (`/docs`)
- **Backend ao vivo:** Validados todos os 5 microsserviços em estado `(healthy)` (`docker ps`) e testados com sucesso `POST /api/auth/login`, `GET /api/users?q=serra` (correspondência em `bio`), `PUT /api/users/me`, `GET /api/social/contents/1/ratings` (`liked_by_me`) e `GET /api/analytics/users/1/dashboard` (`degraded_services: []`).
- **Build & Testes Android:** Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (100% dos testes unitários aprovados, `androidTest` e APK debug compilados sem erros).
- **Documentação sincronizada:** Atualizados integralmente todos os documentos em `/docs` (`00-PROJECT-OVERVIEW.md`, `01-ARCHITECTURE-BACKEND.md`, `02-API-SPECIFICATION.md`, `03-ARCHITECTURE-ANDROID.md`, `04-DESIGN-SYSTEM.md`, `05-DECISIONS-LOG.md` com `ADR-019`, `06-REPORT-DRAFT.md`, `07-DEMO-SCRIPT.md` e `CHANGELOG.md`).

---

## [Fase 8 — Polimento em Dispositivo Físico (Redmi Note 11S): Sync Imediato, Feed Interativo, OCR Honesto & UI Plana] — 2026-12-12

### Sincronização Offline Imediata (`ContentRepository`, `PendingUploadWorker`, `FeedViewModel`, `FeedScreen`)
- Criado `ContentRepository.syncPendingUploadsNow()` protegido por `Mutex` (partilhado com `PendingUploadWorker`, atualizado para `OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`), validando existência de ficheiros locais, MIME types corretos e limites de `title`/`description` mesmo em publicações sem multimédia.
- `FeedViewModel` dispara automaticamente `syncPendingUploadsNow()` no arranque, no `refresh()` e sempre que o `ConnectivityObserver` volta a ficar online.
- Adicionada faixa fina discreta no topo do `FeedScreen` (`"N publicação pendente de envio"` + botão **"Sincronizar agora"**) quando `pendingUploadsCount > 0`.

### Ações Sociais Diretas no Feed, Multi-Seleção & "Para Ti" Ligado aos Interesses
- **Like, Comentar e Guardar sem sair do Feed:** `FeedViewModel` e `FeedScreen` suportam agora Like otimista (`likedContentIds` hidratado via `liked_by_me`), `ModalBottomSheet` rápido de **Comentários** e `ModalBottomSheet` de **Listas/Garagens** (com marcação/desmarcação e criação de lista personalizada) diretamente sobre o Feed, com ícone `Bookmark` preenchido no `ContentCard`.
- **Filtro Multi-Categoria & "Para Ti":** `CategoryFilterRow` e `FeedViewModel` passaram para seleção múltipla (`Set<ContentCategory>`), com *"Todos"* a limpar a seleção e o separador **"Para Ti"** sincronizado automaticamente com `SessionAndPreferencesManager.interests`.
- **Copy Minimalista:** Rótulos curtos **Rotas**, **Carros**, **Motas**, **Spots** (`ContentCategory`) e **Recentes**, **Rating**, **Vistos**, **Popular** (`SortOption`).

### AI Car & Moto Scanner Real (ML Kit OCR + Regra de Honestidade)
- Adicionado **Google ML Kit Text Recognition** (`com.google.mlkit:text-recognition:16.0.1`) em `android/app/build.gradle.kts` e `VehicleAiScanner.kt` (lendo siglas/emblemas como `GT3`, `M3`, `AMG`, `Type R`, `Panigale`, `R1` em paralelo com `ImageLabeling`).
- Atualizado `POST /api/v1/contents/identify` em `backend/content-service` (catálogo expandido com Porsche, Ferrari, Lamborghini, McLaren, BMW M, Mercedes-AMG, Audi RS, Nissan GT-R, Toyota Supra, Honda Civic Type R, Mazda MX-5, Ford Mustang, Ducati, Yamaha, Kawasaki, BMW Motorrad, etc.) com correspondência por fronteira de palavra e **regra de honestidade**: sem emblema legível devolve `is_exact_match = false` e apenas tipo visual + raridade estimada, sem inventar modelos aleatórios, apresentando um seletor pesquisável no `PublishScreen` para confirmar a marca/modelo e calcular a raridade oficial.

### Design Plano sem "Caixas dentro de Caixas" & Zero Texto Cortado (`360dp`)
- Removidos contentores `Surface` aninhados em `FeedScreen`, `ExploreScreen`, `DashboardScreen`, `ProfileScreen` e `PublishScreen`, substituídos por divisórias suaves `HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)`, abas planas com sublinhado primário, listas planas de utilizadores/rascunhos e grelha plana de 6 KPIs.
- Ajustados rótulos e *paddings* em botões, chips e campos numéricos (`Editar`, `Dashboard`, `Rascunho`, `Publicar`, `Dist. km`, `Vel. km/h`) para eliminar truncamento em ecrãs `360dp`.

### Validação & Documentação
- Reconstruído `apexdex-content-service` (`docker compose up -d --build content-service`) e validado ao vivo (`POST /api/v1/contents/identify`: OCR exato `Porsche 911 GT3 RS` + *fallback* honesto `is_exact_match=False` -> `"Automóvel Desportivo"`).
- Adicionados novos testes unitários em `FeedViewModelTest` (multi-seleção + *"Para Ti"* com interesses) e `PublishViewModelTest` (regra de honestidade da IA).
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (10/10 testes unitários aprovados, `androidTest` e APK debug compilados sem erros).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-020`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.

---

## [Fase 9 — Elevação Editorial (Porcelain/Midnight), Raridade Automática, Estrelas, GPS Preciso & Revista Digital] — 2026-12-12

### Correções Funcionais Obrigatórias (Backend & Android)
- **Raridade Exclusivamente Automática (`PublishViewModel`, `PublishScreen`, `ContentCard`, `ContentDetailScreen`):** Removido completamente o seletor manual de raridade no `PublishScreen` (`rarity = null` por defeito) e removido o badge de raridade de todos os cabeçalhos; a raridade é atribuída apenas pelo AI Scanner / `POST /contents/identify` em `CAR_SPOTTING` e `MOTO_SPOTTING`, aparecendo de forma discreta na ficha técnica do veículo.
- **Avaliação por Estrelas Fiável (`ContentDetailViewModel`, `ContentDetailScreen`, `ContentCard`):** Corrigido o fluxo de avaliação no ecrã de detalhe com 5 `IconButton`s de `44.dp` (`1..5`), atualização otimista imediata, refresh da cache Room e `Snackbar` de confirmação/erro; no `ContentCard` do Feed, substituídas as 5 estrelas vazias pela média compacta (`★ 4.8`) apenas quando existem avaliações.
- **Precisão GPS & Formatação Metros/km (`LocationTracker`, `RoadTripRecordingCoordinator`, `RoadTripRecordingService`, `DistanceFormatter`):** Adicionado filtro de precisão (`accuracy > 30f`) e filtro de oscilações parado (`distanceMeters < 2.0f && speedMps < 0.5`), cálculo com `Location.distanceBetween(...)` (fallback Haversine em JVM) e formatação precisa (`450 m` abaixo de `1000 m`, `12,4 km` a partir de `1000 m`) em toda a UI e notificação ao vivo.
- **Dashboard Analítico sem Chamada Circular (`backend/content-service`, `backend/analytics-service`, `DashboardViewModel`):** Adicionado `enrich=false` em `GET /contents` quando chamado internamente pelo `analytics-service`, quebrando o ciclo `analytics-service -> content-service -> analytics-service` (latência validada ao vivo em `~88 ms` com `degraded_services: []`) e melhorado o aviso de fallback offline/local para linguagem clara ao utilizador final.

### Nova Identidade Editorial & Reformulação Feed + Explorar
- **Paleta Porcelain & Midnight (`Color.kt`, `Theme.kt`, `Shape.kt`):** Light Mode com fundo **Porcelain (`#F3F4F2`)**, cartões brancos (`#FFFFFF`), texto **Midnight (`#111820`)**, cor primária única **Apex Blue (`#075DB8`)** e **Performance Orange (`#E87532`)** exclusivamente para telemetria/destaques; Dark Mode **Midnight (`#111820`)** com superfícies `#1A222D` / `#222C3A`; cantos consistentes (`8.dp` etiquetas, `12.dp` imagens/inputs/botões, `16.dp` cartões).
- **Feed Editorial (`FeedScreen`, `ContentCard`, `ContentMediaGallery`):** Cartões brancos limpos sobre fundo Porcelain, fotografia `4:3` com cantos `12.dp` e pequena etiqueta discreta da categoria no canto superior esquerdo (ou cartão compacto `104.dp` com silhueta vetorial minimalista quando sem foto), apresentação de revista automóvel (Marca/Modelo + Ano + raridade discreta se identificada) para veículos e faixa compacta de telemetria (`m`/`km`) para Rotas.
- **Explorar como Revista Digital (`ExploreScreen`, `ExploreViewModel`):** Secção horizontal rápida **Descoberta** (*Estradas para descobrir*, *Miradouros populares*, *Carros em destaque*, *Motas da comunidade*) com filtros instantâneos e grelha editorial harmoniosa de **2 colunas** (`ExploreMagazineCard` + *skeleton loading* em 2 colunas).

### Validação & Documentação
- Reconstruídos `apexdex-content-service` e `apexdex-analytics-service` (`docker compose up -d --build`) e validados `/api/analytics/users/1/dashboard` e `/api/v1/analytics/users/1/dashboard` (`~88 ms`, `degraded_services: []`).
- Criado [DistanceAndGpsTest.kt](file:///c:/Users/gonca/Desktop/apexdex/android/app/src/test/java/com/apexdex/app/DistanceAndGpsTest.kt) validando formatação `m`/`km` e filtragem de baixa precisão e deriva GPS parado.
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (12/12 testes unitários aprovados, `androidTest` e APK debug compilados sem erros).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-021`) e `docs/CHANGELOG.md`.

---

## [Fase 10 — Elevação Editorial Fase 2: Detalhe, Criação por Categoria & Perfil/Garagem Digital] — 2026-12-12

### Detalhes da Publicação (`ContentDetailScreen.kt`)
- **Hierarquia Editorial Porcelain/Midnight:** Blocos de conteúdo sobre superfícies puras (`#FFFFFF` / `#1A222D`) separados por espaço negativo (`10.dp`) e divisórias finas (`0.5.dp`).
- **Cabeçalho & Galeria:** Cabeçalho compacto do autor (`36.dp`, localização e etiqueta de categoria, sem badge de raridade) seguido de galeria de fotos/vídeo com cantos `12.dp` (ou faixa compacta com silhueta vetorial quando sem foto).
- **Ficha Técnica, Avaliação & Navegação GPS:** Ficha técnica limpa de Carros/Motas (Marca, Modelo, Ano + raridade discreta apenas se atribuída pela IA/backend); secção de avaliação interativa `1–5` estrelas (`44.dp`), média em destaque e visualizações; botão sólido `48.dp` em **Apex Blue** **"Abrir no GPS / Navegar"** para Rotas com coordenadas + linha limpa de 4 ações (**Gosto**, **Guardar**, **Enviar**, **Partilhar**).
- **Painel de Telemetria Tecnológico (2 Colunas) & Comentários Naturais:** Grelha limpa de 2 colunas (`12.dp`) mostrando apenas métricas disponíveis (**Distância** `m`/`km`, **Vel. Média**, **Pico G** em *Performance Orange* e **Suavidade do Piso**), seguida de lista natural de comentários (`32.dp` avatar, autor, data e texto) com barra de envio fixa na base.

### Criação Adaptada por Categoria (`PublishScreen.kt`)
- **Seletor Limpo & Fluxo Dinâmico:** Alternador **Ao Vivo** / **Dados Locais** com sublinhado *Apex Blue* + chips de categoria (**Rotas**, **Carros**, **Motas**, **Spots**):
  - **Rotas:** Indicador visual de sinal GPS (ativo/à espera), botão `48.dp` **Iniciar Gravação** em *Apex Blue*, estado pulsante **A GRAVAR TELEMETRIA** em *Performance Orange* com controlos Pausar/Retomar/Terminar, telemetria em tempo real (`m`/`km`, velocidade, Pico G, suavidade) e anexo opcional de fotos/vídeo.
  - **Carros / Motas:** Pré-visualização ampla `4:3` (`12.dp`) logo após selecionar/tirar foto, botão **"Identificar Veículo (IA)"** com OCR honesto e catálogo pesquisável, campos organizados (Marca, Modelo, Ano e *Cilindrada / Notas* para Motas) sem seletor manual de raridade.
  - **Spots:** Pré-visualização `4:3` (`12.dp`), nome do miradouro/spot, carimbo GPS com botão limpar e descrição.
- **Pré-Visualização Compacta:** Cartão resumo editorial antes dos botões finais **Guardar Rascunho** e **Publicar** (*Apex Blue*, `48.dp`) mostrando como a publicação aparecerá no Feed.

### Perfil, Garagem Digital & Dashboard (`ProfileViewModel.kt`, `ProfileScreen.kt`, `DashboardScreen.kt`)
- **Cabeçalho do Condutor:** Avatar `68.dp`, nome completo + `@username`, biografia, chips de interesses, métricas clicáveis (**Publicações**, **Seguidores**, **A Seguir**), botão **Editar Perfil** e atalho destacado para o **Dashboard**, além do indicador discreto **Modo Eco** quando ativo.
- **Garagem Digital com Capas Fotográficas:** `ProfileViewModel` combina `contentRepository.observeAllContents()` para resolver reativamente a capa fotográfica (`collectionCoverUrls`) de cada coleção a partir da cache Room; cartões `12.dp` com miniatura `4:3` (adaptada a `LocalImageTargetSizePx`) ou ícone editorial quando vazia.
- **Abas Planas & Dashboard Editorial:** Abas **Publicações** / **Rascunhos** com sublinhado *Apex Blue* e ação rápida **Continuar** em cada rascunho; `DashboardScreen` alinhado em bandas editoriais Porcelain/Midnight com KPIs tabulares, histograma `0–5`, Pokédex e histórico de publicações.

### Validação & Documentação
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (12/12 testes unitários aprovados, `androidTest` e APK debug compilados sem erros).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-022`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.

---

## [Fase 11 — Edição/Remoção de Posts (`...`), Capa de Perfil, Feed `3:4` Edge-to-Edge, Perfil Grelha 3 Colunas & Filtros Só-Ícones] — 2026-12-12

### Backend (`content-service`, `user-service`, `gateway`)
- **CRUD Completo de Publicações (`backend/content-service`):** Adicionados endpoints autenticados `PUT /contents/{content_id}`, `PATCH /contents/{content_id}` e `DELETE /contents/{content_id}` com validação estrita de autoria (`403 Forbidden` se `author_id != current_user.id`).
- **Imagem de Capa no Perfil (`backend/user-service`, `gateway/nginx.conf`):** Adicionada coluna `cover_url` ao modelo `User` (com migração automática SQLite `_ensure_user_columns()`), suporte a `cover_url`/`avatar_url` em `PUT /users/me`, novo endpoint multipart `POST /users/me/cover` (com `python-multipart==0.0.19` e volume próprio `/app/data/uploads`) e encaminhamento estático `/user-uploads/` no Gateway Nginx.
- **Validação Docker ao vivo:** Reconstruídos `apexdex-user-service` e `apexdex-content-service` e reiniciado `apexdex-gateway`; todos os 5 microsserviços confirmados em estado `(healthy)` e validados ao vivo `POST /api/auth/login` (`cover_url`), `POST /api/contents` (`201`), `PUT /api/contents/{id}` (`200`) e `DELETE /api/contents/{id}` (`200`).

### Aplicação Android (`/android`)
- **Menu 3 Pontinhos (`...`) & Edição/Remoção (`PostOptionsBottomSheet.kt`, `ContentCard.kt`, `ContentDetailScreen.kt`, `PublishViewModel.kt`, `AppNavGraph.kt`):**
  - Adicionado botão `Icons.Rounded.MoreVert` no cabeçalho dos posts (`ContentCard` e `ContentDetailScreen`), abrindo `PostOptionsBottomSheet` com *Editar publicação* (rota `publish/edit/{contentId}` -> `PUT`), *Apagar publicação* (diálogo de confirmação + remoção imediata da cache Room), *Partilhar externamente* (`Intent.ACTION_SEND`), *Copiar link / detalhes* e *Ver perfil do autor*.
  - Removido o ícone de partilha externa da barra de ações do `ContentCard` e do canto superior direito da TopBar do `ContentDetailScreen`.
- **Feed `3:4` Edge-to-Edge, Drawables Padrão & "Para Ti" Seguidos (`ContentCard.kt`, `CategoryDefaults.kt`, `FeedViewModel.kt`, `FeedScreen.kt`, `CategoryFilterRow.kt`):**
  - Alterada a proporção das fotografias no Feed e Detalhe para `3:4` edge-to-edge (`100%` largura), com barra de interações imediatamente abaixo da foto (`Gosto`, `Comentar`, `Enviar` à esquerda; `Rating` + `Bookmark` à direita).
  - Criados 4 drawables padrão dedicados por categoria (`default_road_trip`, `default_car_spotting`, `default_moto_spotting`, `default_scenic_spot` em `res/drawable/`), substituíveis diretamente por ficheiros JPG/PNG reais.
  - Restringido o separador **"Para Ti"** exclusivamente a utilizadores seguidos (`following`), com estado vazio convidando a descobrir utilizadores no Explorar; removido o chip `"Todos"` do `CategoryFilterRow` (nenhum chip ativo = todas as categorias).
- **Perfil Estilo Instagram/TikTok + Capa (`ProfileViewModel.kt`, `ProfileScreen.kt`, Room v4):**
  - Banner de imagem de capa editável (`136.dp`) atrás/acima do avatar circular (`76.dp`), estatísticas simétricas, **Garagem Digital** panorâmica (`16:10`) em destaque, filtro de categoria **só-ícones** multi-seleção e grelha de publicações em **3 colunas (`3:4`)** com mini-indicador de categoria.
- **Explorar & Publicar com Filtros Só-Ícones (`ExploreViewModel.kt`, `ExploreScreen.kt`, `PublishScreen.kt`):**
  - Removida a secção duplicada "Descoberta" no `ExploreScreen`, mantendo barra de pesquisa no topo, linha única de filtros **só-ícones** multi-seleção e grelha visual de 2 colunas em `3:4`.
  - Atualizado o seletor de categoria no `PublishScreen` para 4 botões **só-ícones** sem rótulos de texto e modo completo de edição (`Editar Publicação` / `Guardar Alterações`).

### Validação & Documentação
- Atualizado `FeedViewModelTest.kt` para o novo fluxo *"Para Ti"* (apenas seguidos) e remoção de publicações (`deleteContent`).
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`**.
- Atualizados `docs/02-API-SPECIFICATION.md`, `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-023`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.

---

## [Fase 12 — Barra Inferior Só-Ícones, Blindagem Offline (Room v5), Traçado GPS + Mapa Vetorial/GPX & Filtros Avançados Long-Press] — 2026-12-12

### 1. Barra Inferior Compacta Só-Ícones & Feed Scroll-to-Top / Refresh (`AppNavGraph.kt`, `FeedScreen.kt`)
- Removidos todos os rótulos de texto da barra de navegação inferior (`52.dp` compacta + `NavigationBarDefaults.windowInsets`) mantendo apenas os 4 ícones (`27.dp`: Feed, Explorar, Publicar, Perfil).
- Envolvido o `LazyColumn` do `FeedScreen` em `PullToRefreshBox`; tocar novamente no ícone **Feed** quando já no ecrã Feed faz scroll suave até ao topo (`animateScrollToItem(0)`) ou dispara refresh automático caso já esteja no topo.

### 2. Blindagem da Sincronização Offline & Fila Social (Room v5)
- Evoluído `ApexDexDatabase` para a versão `5` com `PendingSocialActionEntity` / `PendingSocialActionDao` (enfileirando **likes, avaliações e comentários** efetuados sem rede com resposta otimista local) e campos `retryCount`/`lastError` + estado `PENDING_SYNC` em `PendingUploadEntity`.
- `ContentRepository.syncPendingUploadsNow()` ignora graciosamente ficheiros locais corrompidos/removidos sem bloquear os metadados da publicação e evita ciclos infinitos perante erros `4xx` permanentes ou `retryCount >= 5`.
- `PendingUploadWorker` sincroniza agora tanto uploads como ações sociais pendentes, agendado em modo *expedited* e periódico (15 min) via `ApexDexApplication`, além de disparar na reconexão (`ConnectivityObserver`) e no arranque/refresh do `FeedViewModel`.

### 3. Tracker Exato do Caminho GPS, Mapa Vetorial, Waypoints & Exportação GPX
- **Android (`LocationTracker.kt`, `RoadTripRecordingCoordinator.kt`):** Adicionados `altitudeMeters` e `timestamp` a cada ponto GPS gravado, com simplificação `simplifyRoutePoints` preservando início/fim quando excede `500` pontos.
- **Backend (`backend/content-service`):** Adicionado `RoutePointSchema`, suporte a `route_points` estruturado + `route_points_json` em criação/edição/detalhe e migração SQLite automática `_ensure_media_columns()`.
- **Visualização & Navegação (`RouteMapAndGpx.kt`, `ContentDetailScreen.kt`, `PostOptionsBottomSheet.kt`):**
  - Desenho de mapa esquemático vetorial de alta precisão (`RouteVectorMapCard` em `Canvas` com traçado *Apex Blue*, Partida/Chegada *Performance Orange* e barra de escala métrica).
  - Botão **"Seguir Rota no GPS"** abre o Google Maps Directions com até 8 waypoints amostrados do percurso (`https://www.google.com/maps/dir/?api=1&origin=...&destination=...&waypoints=...&travelmode=driving`).
  - Adicionada opção **"Exportar ficheiro GPX"** no menu `...` (gerando GPX 1.1 válido partilhado via `FileProvider` em `res/xml/file_paths.xml`).

### 4. Filtros Avançados por Pressão Longa (`Long Press`) no Explorar (`ExploreViewModel.kt`, `ExploreScreen.kt`)
- Adicionado suporte a `combinedClickable` com `HapticFeedbackType.LongPress` nos 4 ícones de categoria e botão discreto `Icons.Rounded.Tune` abrindo `ExploreAdvancedFilterSheet`:
  - **Rotas / Spots:** intervalo de Distância (`0..200+ km`), Vel. Média mínima, Pico G mínimo, Classificação mínima (`0–5`), Suavidade do Piso (*Todos*, *Suave* `>=80`, *Moderado* `50..79`, *Irregular* `<50`, alinhado ao acelerómetro) e pesquisa por Localização.
  - **Carros / Motas:** chips de Raridade, Classificação mínima e Ano mínimo.
- Indicadores de `6.dp` em **Performance Orange** nos ícones com filtros ativos e botão **"Limpar filtros"**.

### Validação & Documentação
- Reconstruído `apexdex-content-service` (`docker compose up -d --build content-service`) e validado `healthy` com `route_points` na resposta da API.
- Expandido `DistanceAndGpsTest.kt` (simplificação `> 500` pontos + geração GPX 1.1) e executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`**.
- Atualizados `docs/01-ARCHITECTURE-BACKEND.md`, `docs/02-API-SPECIFICATION.md`, `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-024`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.

---

## [Fase 13 — Enquadrador Interativo 3:4 (Fotos & Vídeos), Selo Técnico na Foto & Registo Automático de Visualizações] — 2026-12-13

### 1. Enquadrador Interativo `3:4` para Fotos e Vídeos (`MediaFramingDialog.kt`, `CameraAndFileHelper.kt`, `PublishScreen.kt`, `ContentMediaGallery.kt`)
- **Fotos (`PhotoFramingDialog` + `CameraAndFileHelper.saveCroppedImage`):**
  - Abre automaticamente após tirar ou selecionar fotografias (e reabre via botão **"Enquadrar 3:4"** na pré-visualização `3:4` ou ao tocar nas miniaturas).
  - Moldura fixa `3:4` (`12.dp`) sobre fundo Midnight `#111820` com linhas guia da regra dos terços, gestos *pinch-to-zoom* (`1x..3.5x`) e arrasto (`detectTransformGestures`), alternador **Preencher 3:4 (`Crop`)** vs. **Ajustar inteiro (`Fit`)**, botão **Rodar 90°**, **Repor** e **Aplicar Enquadramento** (gera e guarda recorte JPEG real `1080×1440` substituindo o ficheiro na publicação/rascunho).
- **Vídeos (`VideoFramingDialog` + `ContentMediaGallery.kt`):**
  - Abre automaticamente após anexar vídeo (e reabre via **"Enquadrar 3:4"** na faixa do vídeo), com pré-visualização `3:4` em loop silencioso e escolha entre **Preencher 3:4 (`Crop`)** e **Vídeo inteiro (`Fit`)**.
  - O modo escolhido (`videoFitMode`) persiste via fragmento `#fit=crop` / `#fit=fit` em rascunhos, fila offline e uploads remotos, sendo respeitado na reprodução em `ContentMediaGallery.InlineVideoPlayerBox`.

### 2. Selo Minimalista de Telemetria na Foto (`CameraAndFileHelper.applyTelemetryOverlay`, `PublishViewModel.kt`, `PublishScreen.kt`)
- Adicionado interruptor discreto **"Incluir selo técnico na foto"** no `PublishScreen` quando há foto selecionada e métricas de rota (`50,4 km · 86 km/h · 0,84 G`) ou dados do veículo (`Marca Modelo · Ano`).
- Exibe pré-visualização ao vivo na foto `3:4` e, ao publicar, gera de forma não destrutiva uma cópia estampada com barra gradiente subtil, risco *Performance Orange* (`#E87532`), tipografia tabular e assinatura `APEXDEX`.

### 3. Registo Real de Visualizações ao Abrir Publicação (`ContentDetailViewModel.kt`, `ContentRepository.kt`, `AnalyticsRepository.kt`, `Daos.kt`)
- `ContentDetailViewModel` dispara `recordViewNonBlocking(contentId)` (`POST /api/analytics/views/{contentId}`) de forma assíncrona com degradação graciosa sempre que `contentId > 0`.
- `ContentRepository` persiste imediatamente o `viewsCount` devolvido em Room (`ContentDao.updateViewsCount`) e preserva `maxOf(existing.viewsCount, entity.viewsCount)` em `refreshContentDetail`, atualizando em tempo real o contador exibido no Detalhe e no Dashboard.

### Validação & Documentação
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`** (100% dos testes unitários aprovados, `androidTest` e APK debug compilados sem erros).
- Atualizados `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-025`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.

---

## [Fase 14 — Reconhecimento Automóvel Real com Google Gemini 2.5 Flash & Auditoria Final Zero-Mocks] — 2026-12-13

### 1. Integração Google Gemini API (`gemini-2.5-flash`) no `content-service` & Gateway
- **Configuração de Ambiente (`backend/.env.example`, `backend/.env`, `backend/docker-compose.yml`):** Adicionadas variáveis `GEMINI_API_KEY=${GEMINI_API_KEY:-SUBSTITUIR_PELA_TUA_GEMINI_API_KEY}` e `GEMINI_MODEL=${GEMINI_MODEL:-gemini-2.5-flash}` no serviço `content-service`.
- **Endpoint Multipart Real (`backend/content-service/app/main.py` & `schemas.py`):**
  - Atualizado `POST /contents/identify` para `multipart/form-data` recebendo `image` (`UploadFile`), `category`, `ocr_text`, `hint` e `labels`.
  - Quando `image` é recebido e `GEMINI_API_KEY` é válida, invoca `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent` via `httpx` assíncrono com a foto em Base64 (`inline_data`) e `response_mime_type: "application/json"`, aplicando critérios consistentes de raridade (`COMMON`, `RARE`, `EPIC`, `LEGENDARY`).
  - **Degradação Graciosa:** Sem chave configurada, em excesso de quota ou perante falha/timeout, devolve `200 OK` via fallback Pokédex/OCR com `source = "local_fallback"` e `is_exact_match = false` quando incerto (nunca devolve `500` nem inventa modelos).
- **API Gateway (`backend/gateway/nginx.conf`):** Adicionadas rotas dedicadas `/api/contents/identify` e `/api/v1/contents/identify` com `proxy_read_timeout 20s` e `proxy_send_timeout 15s`, preservando `5s` nos restantes serviços.

### 2. Upload Multipart da Fotografia no Android (`NetworkModule.kt`, `ApexDexApiService.kt`, `VehicleAiScanner.kt`, `ContentRepository.kt`, `PublishViewModel.kt`, `PublishScreen.kt`)
- `VehicleAiScanner.prepareImageForUpload` comprime a foto (`max 1024px`, JPEG 85%) em paralelo com o ML Kit OCR (`coroutineScope`) e envia-a em `MultipartBody.Part` (`image`) para `POST /api/contents/identify` (com timeout estendido `20s` no OkHttp exclusivamente para `/contents/identify`).
- Atualizado o cartão do Scanner IA no `PublishScreen.kt` para identificar explicitamente a origem (**GEMINI 2.5 FLASH** vs. **MODO OFFLINE / FALLBACK**), exibir confiança `%`, marca, modelo, ano, raridade e notas, com ação **"Aplicar Dados"** ou pesquisa manual no catálogo Pokédex.

### 3. Auditoria Zero-Mocks, Validação Docker & Gradle
- Auditado todo o código de produção (`backend/` e `android/app/src/main/java/`) confirmando **zero** mocks, stubs, `TODO`s ou respostas fictícias nas funcionalidades do enunciado.
- Reconstruído `apexdex-content-service` (`docker compose up -d --build content-service`) e reiniciado `apexdex-gateway`; todos os 5 microsserviços confirmados `(healthy)` e validado ao vivo `POST /api/contents/identify` e `POST /api/v1/contents/identify` (`200 OK`, degradação graciosa confirmada).
- Executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`**.
- Atualizados `docs/01-ARCHITECTURE-BACKEND.md`, `docs/02-API-SPECIFICATION.md`, `docs/03-ARCHITECTURE-ANDROID.md`, `docs/05-DECISIONS-LOG.md` (`ADR-026`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.

---

## [Fase 15 — Ajustes Finais de UX, Mapa Geográfico Real (`osmdroid`), Dashboard ao Vivo no Perfil & `gemini-3.5-flash-lite`] — 2026-12-13

### 1. Aviso de Visitante Fixo na Base (`FeedScreen.kt`, `ContentDetailScreen.kt`, `ProfileScreen.kt`)
- Substituídos os banners de convite ao topo das listas (que ficavam fora do ecrã durante o scroll) por um **`Snackbar` fixo na base** com botão de ação **"Entrar"** que navega diretamente para autenticação a partir de qualquer posição de scroll.

### 2. Ordenação Unificada & Pré-seleção de Favoritos no "Para Ti" (`DomainModels.kt`, `FeedViewModel.kt`, `FeedScreen.kt`, `ExploreViewModel.kt`, `ExploreScreen.kt`)
- Renomeadas todas as opções de `SortOption` de forma transparente e idêntica no Feed ("Para Ti" e "Explorar") e no Explorar: **Mais recentes**, **Melhor classificação**, **Mais interações** (`likesCount + commentsCount`) e **Mais vistos**.
- Adicionado o seletor de ordenação também ao separador **"Para Ti"** no `FeedScreen`.
- Pré-seleção automática das categorias favoritas no **"Para Ti"** a partir de `session.interests` (com inferência a partir de interações/publicações se os interesses estiverem vazios) e ação rápida **"Limpar"** para alternar livremente.

### 3. Limpeza Completa de Formulário em Publicar (`PublishViewModel.kt`)
- Adicionada a função `resetForm(...)` executada imediatamente após **Publicar** (online, offline ou edição) e após **Guardar como Rascunho**, limpando fotos/vídeos, marca, modelo, ano, raridade, título, descrição, localização, telemetria e resultado do Scanner IA.

### 4. Mapa Geográfico Real OpenStreetMap (`osmdroid-android:6.1.18`)
- Adicionada a dependência `org.osmdroid:osmdroid-android:6.1.18` em `android/app/build.gradle.kts` e configurado o `UserAgent` e cache em `cacheDir/osmdroid` no `ApexDexApplication.kt`.
- Substituído o mapa esquemático abstrato em `RouteMapAndGpx.kt` e `ContentDetailScreen.kt` por um `MapView` OpenStreetMap interativo com polilinha em **Apex Blue (`#075DB8`)**, marcadores **Partida** e **Chegada**, zoom automático à *bounding box* da rota, proteção de gestos dentro do scroll, gestão de ciclo de vida via `DisposableEffect` e botões **"Seguir Rota no GPS"** + **"GPX"**.

### 5. Dashboard Analítico em Tempo Real no Perfil (`ProfileViewModel.kt`, `ProfileScreen.kt`, `DashboardScreen.kt`, `AppNavGraph.kt`)
- Injetado `AnalyticsRepository` no `ProfileViewModel`, adicionado `LaunchedEffect(Unit) { viewModel.refresh() }` + `PullToRefreshBox` no `ProfileScreen` (e `LaunchedEffect(Unit)` no `DashboardRoute`) e incluída a secção **Dashboard Analítico** ao vivo no Perfil (publicações, vistos, gostos, comentários, média e **histograma de ratings 1–5 estrelas** com vetores) com *fallback* local automático offline.

### 6. Atualização para `gemini-3.5-flash-lite`
- Atualizadas todas as referências, defaults e etiquetas de UI para `gemini-3.5-flash-lite` em `PublishScreen.kt`, `backend/.env.example`, `backend/.env` (preservando a chave), `backend/docker-compose.yml`, `backend/content-service/app/main.py` e `/docs`.

### Validação & Documentação
- Reconstruído `apexdex-content-service` no Docker (`docker compose up -d --build content-service`).
- Expandidos `FeedViewModelTest.kt` e `PublishViewModelTest.kt`; executado `.\gradlew.bat --no-daemon testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` com JDK 21: **`BUILD SUCCESSFUL`**.
- Atualizados `docs/01-ARCHITECTURE-BACKEND.md`, `docs/02-API-SPECIFICATION.md`, `docs/03-ARCHITECTURE-ANDROID.md`, `docs/04-DESIGN-SYSTEM.md`, `docs/05-DECISIONS-LOG.md` (`ADR-027`), `docs/06-REPORT-DRAFT.md` e `docs/CHANGELOG.md`.


