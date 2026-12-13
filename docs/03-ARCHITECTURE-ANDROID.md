# ApexDex — Arquitetura Android (MVVM + UDF & Offline-First)

## 1. Princípios Estruturais

A aplicação Android foi desenvolvida 100% em **Kotlin** e **Jetpack Compose** (sem layouts XML), seguindo rigorosamente **MVVM + Unidirectional Data Flow (UDF)** e uma estratégia **Offline-First**:

```text
+-------------------------------------------------------------------+
|                   UI Layer (Jetpack Compose)                      |
|   Composables puros (recebem UiState + lambdas de eventos)        |
+---------------------------------+---------------------------------+
                                  | StateFlow<UiState>
                                  v
+-------------------------------------------------------------------+
|                    Presentation Layer (ViewModel)                 |
|   Sem imports Android UI | Expõe StateFlow imutável | Coroutines  |
+---------------------------------+---------------------------------+
                                  |
                                  v
+-------------------------------------------------------------------+
|                   Domain / Repository Layer                       |
|   Única fonte de verdade (SSOT): coordena Room + Retrofit         |
+----------------+----------------------------------+---------------+
                 |                                  |
                 v                                  v
+--------------------------------+   +------------------------------+
|  Local Data (Room + DataStore) |   | Remote Data (Retrofit + SSE) |
|  Cache, Offline Queue, Tema    |   | API Gateway (:8080/api/...)  |
+----------------+---------------+   +--------------+---------------+
                 ^                                  ^
                 |                                  |
                 +-------> WorkManager Sync <-------+
```

---

## 2. Organização Modular Implementada (Fase 15 — Atual)

```text
android/app/src/main/java/com/apexdex/app/
├── MainActivity.kt                        # Single-Activity Edge-to-Edge, ThemeMode + Deep Links (apexdex://)
├── ApexDexApplication.kt                  # Application host: OSMdroid UserAgent/cache, NotificationChannel + NotificationPollWorker + PendingUploadWorker
├── AppContainer.kt                        # Injeção de dependências manual (Interfaces de Repositório + Hardware)
├── core/
│   ├── network/                           # ApexDexApiService (@Multipart POST contents/identify), NetworkModels (@Serializable), NetworkModule (auto 10.0.2.2 emulador vs localhost físico + timeout dedicado 20s para Gemini vision)
│   ├── database/                          # ApexDexDatabase (Room v5), Entities (PendingUploadEntity com retryCount/lastError, PendingSocialActionEntity, UserEntity.coverUrl, DraftEntity, mediaUrlsCsv, videoUrl), Daos (incl. PendingSocialActionDao, deleteById, getByIdOnce, DraftDao)
│   ├── datastore/                         # SessionAndPreferencesManager (JWT, Guest, ThemeMode LIGHT padrão, interesses)
│   ├── device/                            # ConnectivityObserver, BatteryMonitor, DeviceAdaptationMonitor (Eco Mode: sensores + Coil size)
│   ├── hardware/                          # LocationTracker (altitude + precisão <=30m + Location.distanceBetween), AccelerometerMonitor (flatMapLatest dinâmico), CameraAndFileHelper (compressão adaptativa, saveCroppedImage 3:4 Crop/Fit/rotação, applyTelemetryOverlay estilo Strava/Motorsport, MediaFitMode), VehicleAiScanner (compressão max 1024px JPEG 85% para envio Gemini + ML Kit OCR/Labeling em paralelo para pista auxiliar e fallback offline)
│   ├── util/                              # DistanceFormatter (metros < 1000 m, km PT >= 1000 m)
│   ├── notifications/                     # ApexDexNotificationManager (Android 13+ check + PendingIntent deep links content/profile/messages)
│   └── sync/                              # PendingUploadWorker (expedited + periódico 15 min sincronizando uploads e ações sociais offline) + NotificationPollWorker (WorkManager 15 min)
├── service/
│   ├── RoadTripRecordingCoordinator.kt    # RecordingController + StateFlow<RecordingMetrics> + lista ordenada de pontos GPS (alt, speedKmh, timestamp) com simplificação <= 500 pontos
│   └── RoadTripRecordingService.kt        # ForegroundService (location) com notificação em tempo real
├── data/
│   ├── model/DomainModels.kt              # Modelos imutáveis de domínio (incl. UserDashboard, AppNotification, RatingSummary.likedByMe)
│   └── repository/                        # Interfaces + Default* (Auth, Content com upload tolerante a ficheiros corrompidos, User, Social com fila offline PendingSocialAction, Analytics, Notification)
├── ui/
│   ├── theme/                             # ApexDexTheme, Color, Type (tnum), Shape (arquitetónico 8/10/12.dp, Light/Dark OLED)
│   └── components/                        # ContentCard (3:4 edge-to-edge + menu 3 pontinhos + ações sob a foto), PostOptionsBottomSheet (incl. Exportar GPX), RouteMapAndGpx (mapa geográfico real OSMdroid OpenStreetMap com polilinha Apex Blue, marcadores Partida/Chegada, zoom bounding box, Google Maps waypoints e GPX 1.1), CategoryDefaults, ContentMediaGallery (carrossel + vídeo respeitando #fit=crop/fit), MediaFramingDialog (PhotoFramingDialog 3:4 pinch/pan/Crop/Fit/90° + VideoFramingDialog 3:4), ShareToUserBottomSheet, SkeletonPostPlaceholder, CategoryFilterRow, StarRatingBar, RarityBadge, OfflineBanner, EmptyOrErrorState
├── feature/
│   ├── auth/                              # Boas-vindas editorial (APEXDEX), Login, Registo (interesses) e Modo Visitante
│   ├── feed/                              # Feed 3:4 edge-to-edge com PullToRefreshBox, re-tap no ícone Feed (scroll ao topo ou refresh), Snackbar fixo na base com ação "Entrar" para Visitantes, ordenação unificada (Mais recentes / Melhor classificação / Mais interações / Mais vistos) em "Para Ti" e "Explorar", pré-seleção automática das categorias favoritas em "Para Ti" (interesses do perfil/interações + botão Limpar), faixa pendentes, menu 3 pontinhos
│   ├── explore/                           # Pesquisa limpa no topo + ordenação unificada (Mais recentes / Melhor classificação / Mais interações / Mais vistos) + filtros só-ícones com Long Press (háptico) e botão Tune abrindo ModalBottomSheet de filtros avançados (distância, velocidade, pico G, rating, suavidade do piso Suave/Moderado/Irregular, localização, raridade, ano) + grelha 2 colunas 3:4
│   ├── profile/                           # PullToRefreshBox + atualização automática em tempo real ao entrar (analytics-service com fallback local), secção Dashboard Analítico ao vivo (publicações, vistos, gostos, comentários, média + histograma 1–5★), Snackbar fixo para Visitantes, banner de imagem de capa editável (POST /users/me/cover) + avatar sobreposto 76.dp, Garagem Digital panorâmica em destaque, filtro só-ícones + grelha 3 colunas 3:4 estilo Instagram/TikTok, aba Rascunhos
│   ├── dashboard/                         # DashboardScreen editorial Porcelain/Midnight com atualização automática ao abrir (6 KPIs tabulares, distância m/km, Histograma 0–5 Canvas, Pokédex, histórico)
│   ├── notifications/                     # NotificationsScreen (banner permissão Android 13+, listagem, leitura + navegação MESSAGE/NEW_CONTENT/content/profile)
│   ├── publish/                           # Criação e Edição (publish/edit/{contentId} via PUT /contents/{id}), resetForm() completo após Publicar e após Guardar Rascunho, seletor de categoria só-ícones, enquadrador interativo 3:4 para fotos (pinch/pan/rotação/Crop/Fit) e vídeos (Crop/Fit), selo técnico opcional na foto (Switch + preview ao vivo + render não destrutivo), fluxo adaptado por categoria (Ao Vivo/Dados Locais), AI Scanner multimodal (Gemini 3.5 Flash Lite com badge de origem + Modo Offline/Fallback OCR), pré-visualização compacta + Rascunho
│   ├── detail/                            # Detalhe editorial 3:4 edge-to-edge com Snackbar fixo de Visitante, registo automático de visualizações (POST /analytics/views/{id} -> Room ContentDao.updateViewsCount), mapa geográfico real OSMdroid (OpenStreetMap, polilinha Apex Blue #075DB8, marcadores Partida/Chegada, zoom bounding box), botão "Seguir Rota no GPS" com waypoints Google Maps, Exportar GPX, avaliação 1–5 estrelas, telemetria 2 colunas, comentários naturais
│   └── social/                            # MessagesScreen (Inbox + Nova Mensagem pesquisável + Thread com mini-cartões clicáveis de publicações)
└── navigation/
    └── AppNavGraph.kt                     # NavHost com barra inferior compacta 52.dp só-ícones (27.dp, windowInsets), re-tap Feed scroll/refresh, IDs primitivos e Deep Links
```

---

## 3. Regras de Fluxo de Dados e Navegação

1. **Unidirectional Data Flow (UDF):**
   - Cada ecrã possui um `data class` imutável de `UiState` (ex.: `FeedUiState`, `ProfileUiState`, `DashboardUiState`) exposto via `StateFlow`.
   - Os `ViewModel`s nunca importam `android.content.Context`, `View`, `Toast` ou instâncias Room/Retrofit diretas; dependem apenas de interfaces de `Repository` e provedores de estado (`NetworkStatusProvider`, `BatteryStatusProvider`, `DeviceAdaptationProvider`), executando I/O em `Dispatchers.IO`.
2. **Navegação por IDs Primitivos:**
   - Rotas do `NavHost` passam apenas IDs primitivos (`contentDetail/{contentId}`, `profile/{userId}`, `messages/{otherUserId}`, `dashboard/{userId}`, `collectionDetail/{collectionId}`, `publish/draft/{draftId}`, `publish/edit/{contentId}`). Os dados completos são observados reativamente a partir do `Repository` (Room).
3. **Escopo Offline-First & `WorkManager`:**
   - **Leitura imediata em cache (Room v5):** Os repositórios expõem `Flow<T>` diretamente dos DAOs (`ContentDao`, `UserDao`, `CollectionDao`, `NotificationDao`), garantindo acesso imediato ao feed, perfis (com `coverUrl`), garagens e notificações mesmo sem cobertura móvel enquanto disparam atualização assíncrona via Retrofit.
   - **Rascunhos locais (`DraftEntity`):** O utilizador pode guardar publicações incompletas localmente (incluindo URIs locais de fotos/vídeo copiados para `filesDir/media`, telemetria e dados do veículo) e retomá-las ou eliminá-las no separador **Rascunhos** do `ProfileScreen`.
   - **Fila blindada de publicações offline (`PendingUploadEntity` + `syncPendingUploadsNow()` + `PendingUploadWorker`):** Novas publicações criadas sem rede ou perante falha `5xx` são guardadas localmente com estado `PENDING_SYNC` (incluindo `routePointsJson`, métricas e múltiplos anexos). Durante o envio, ficheiros locais corrompidos/removidos são ignorados graciosamente sem bloquear os metadados, e `retryCount` limita ciclos infinitos em erros permanentes. A sincronização corre em 3 momentos: reconexão (`ConnectivityObserver`), arranque/refresh no `FeedViewModel` (e botão *"Sincronizar agora"*) e `PendingUploadWorker` (*expedited* + periódico de 15 minutos).
   - **Fila offline de ações sociais (`PendingSocialActionEntity` + `PendingSocialActionDao`):** Likes, avaliações e comentários feitos sem rede são enfileirados em Room com resposta otimista local e sincronizados automaticamente junto com os uploads pendentes assim que o servidor volta a responder.

---

## 4. Gestão de Ciclo de Vida, Sensores e Permissões

1. **Sensores e Localização (`SensorManager` + `FusedLocationProviderClient`):**
   - Para sessões de **Road Trip em modo `LIVE`**, a recolha corre num **`ForegroundService`** dedicado (`RoadTripRecordingService`, `foregroundServiceType="location"`) com notificação persistente de métricas em tempo real e coordenação via `RoadTripRecordingCoordinator`, garantindo continuidade com o ecrã bloqueado e libertação de listeners em `awaitClose`/`onDestroy()`.
   - **Adaptação dinâmica em tempo real:** Tanto `LocationTracker` como `AccelerometerMonitor` observam `DeviceAdaptationMonitor.profile` via `flatMapLatest`, reajustando automaticamente a amostragem mesmo a meio de uma gravação ativa caso a bateria baixe de `20%`, o Modo Poupança seja ativado ou a rede mude para dados móveis (`PRIORITY_HIGH_ACCURACY` a `2s` + `SENSOR_DELAY_UI` em modo normal vs. `PRIORITY_BALANCED_POWER_ACCURACY` a `6s` + `SENSOR_DELAY_NORMAL` em Modo Eco).
2. **Permissões Perigosas no Ponto de Uso:**
   - `ACCESS_FINE_LOCATION`: pedida apenas ao iniciar uma Road Trip `LIVE` ou ao carimbar coordenadas de um avistamento; caso negada, o utilizador mantém modo `LOCAL` e introdução manual (*graceful degradation*).
   - `CAMERA`: pedida apenas ao abrir a câmara no `PublishScreen`; caso negada, mantém-se disponível o seletor da galeria (`PickMultipleVisualMedia` / `PickVisualMedia`).
   - `POST_NOTIFICATIONS` (Android 13+): solicitada explicitamente através de cartão contextual no topo do `NotificationsScreen` (e verificada defensivamente no `ApexDexNotificationManager` e `RoadTripRecordingService`).
