# ApexDex — Registo de Decisões Arquiteturais (ADRs)

## ADR-001: Escolha de FastAPI + Docker Compose para o Backend
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** O backend do ApexDex exige 5 microsserviços independentes com validação rigorosa de dados, upload de ficheiros, autenticação JWT e documentação automática, mantendo simplicidade de arranque local e académico.
- **Decisão:** Adotar **Python 3.12 + FastAPI + Pydantic v2 + SQLAlchemy 2.0**, empacotados individualmente em contentores Docker e orquestrados com **Docker Compose**.
- **Porquê:** FastAPI oferece validação automática de esquemas, suporte nativo a `async/await` (ideal para chamadas inter-serviços com `httpx`), geração automática de OpenAPI e excelente produtividade de desenvolvimento. Docker Compose garante que os 5 serviços e o Gateway arrancam num único comando de forma determinística.
- **Alternativas consideradas:**
  - *Spring Boot (Java/Kotlin):* Maior consumo de memória para 5 contentores simultâneos em máquinas de desenvolvimento e arranque mais lento.
  - *Node.js / Express:* Menor rigor nativo de tipagem e validação sem camadas adicionais equivalentes ao Pydantic.

---

## ADR-002: Bases de Dados SQLite Isoladas por Microsserviço
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** A arquitetura obriga a que cada um dos 5 microsserviços detenha os seus próprios dados sem partilha direta de tabelas entre serviços.
- **Decisão:** Utilizar uma instância/ficheiro **SQLite dedicado por microsserviço** (`user_service.db`, `content_service.db`, `social_service.db`, `analytics_service.db`, `notification_service.db`), persistido em volumes Docker separados.
- **Porquê:** O SQLite por serviço garante isolamento físico total (nenhum serviço consegue consultar tabelas de outro diretamente), zero sobrecarga de RAM face a 5 servidores PostgreSQL em paralelo e portabilidade total em ambiente académico, mantendo facilidade de migração futura via SQLAlchemy.
- **Alternativas consideradas:**
  - *5 instâncias PostgreSQL separadas:* Consumo excessivo de recursos em Docker local.
  - *1 instância PostgreSQL com 5 schemas:* Risco de violação acidental do isolamento por acesso cruzado entre schemas.

---

## ADR-003: API Gateway Nginx com Timeouts Curtos e Fallback JSON
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** A aplicação Android e os scripts de teste comunicam com 5 serviços diferentes e requerem tolerância a falhas parciais (*graceful degradation*).
- **Decisão:** Introduzir um **API Gateway Nginx** na porta `8080` que encaminha `/api/auth/`, `/api/users/`, `/api/contents/`, `/api/social/`, `/api/analytics/`, `/api/notifications/` e `/uploads/` para os contentores internos, com *timeouts* curtos (`2s` ligação, `5s` leitura) e blocos `error_page 502 503 504 =503` que devolvem JSON estruturado.
- **Porquê:** Simplifica a configuração do cliente Android (um único `BASE_URL`), oculta portas internas, centraliza limites de upload (`20M`) e garante respostas JSON consistentes mesmo quando um contentor cai, evitando HTML de erro do Nginx no parser Retrofit/Moshi/Kotlinx Serialization.
- **Alternativas consideradas:**
  - *Ligação direta da app às portas 8001–8005:* Obrigaria a 5 URLs base distintos no Android e não daria resposta JSON uniforme em caso de queda de serviço.
  - *Gateway em Python/FastAPI:* Introduziria latência extra no serviço de ficheiros estáticos e maior complexidade de manutenção face ao Nginx.

---

## ADR-004: Kotlin + Jetpack Compose + MVVM + Room (Offline-First) no Android
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** A aplicação mobile lida com telemetria contínua (GPS, acelerómetro), utilização em estradas com fraca cobertura móvel (serras, interiores) e exigência de uma interface fluida estilo Apple.
- **Decisão:** Adotar **100% Kotlin + Jetpack Compose** com arquitetura **MVVM + UDF** (`StateFlow`), persistência local em **Room**, preferências em **DataStore** e sincronização diferida com **WorkManager**.
- **Porquê:** Compose permite construir o Design System Apple Travel de forma declarativa com animações fluidas e alternância imediata entre Light/Dark Mode. O padrão *Offline-First* com Room como fonte de verdade assegura que percursos e avistamentos nunca se perdem em zonas sem rede móvel.
- **Alternativas consideradas:**
  - *XML Views + LiveData:* Tecnologia legada e maior verbosidade para UIs reativas e estados imutáveis.
  - *Acesso direto à rede sem cache Room:* Quebraria a experiência em estradas remotas e violaria o requisito de continuidade offline.

---

## ADR-005: Autenticação JWT Stateless Validada Localmente nos Microsserviços
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** Serviços como `content-service` e `social-service` precisam de identificar o utilizador autenticado sem depender da disponibilidade constante do `user-service`.
- **Decisão:** O `user-service` emite JWTs assinados com `HS256` contendo `sub` (`user_id`) e `username`; cada microsserviço verifica a assinatura JWT localmente usando `PyJWT` e a variável de ambiente `JWT_SECRET`.
- **Porquê:** Elimina chamadas de introspeção em cada pedido autenticado e reforça o isolamento e a resiliência: mesmo que o `user-service` esteja temporariamente indisponível, os utilizadores autenticados conseguem publicar conteúdos, avaliar e comentar.
- **Alternativas consideradas:**
  - *Endpoint `/auth/verify` síncrono no `user-service`:* Criaria um ponto único de falha para toda a plataforma.

---

## ADR-006: Estratégia Offline-First com Room como Fonte Única de Verdade (SSOT)
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** A aplicação precisa de apresentar imediatamente conteúdos, utilizadores e coleções mesmo sem cobertura móvel em estradas remotas e preparar uma fila de sincronização pendente para a Fase 3.
- **Decisão:** Utilizar **Room (`ApexDexDatabase`)** com DAOs que expõem `Flow<List<...>>` e `Flow<...?>` diretamente aos `Repository` (`ContentRepository`, `UserRepository`), separando as `Entity` do Room dos modelos de domínio (`ContentItem`, `UserProfile`) e DTOs de rede (`@Serializable`).
- **Porquê:** Os ecrãs reagem imediatamente ao estado em cache local enquanto o `Repository` atualiza os dados em `Dispatchers.IO` via Retrofit, garantindo zero bloqueios na *Main Thread* e continuidade offline transparente.
- **Alternativas consideradas:**
  - *Cache apenas em memória (`MutableStateFlow` no Repository):* Perderia todos os dados ao reiniciar a aplicação sem rede.
  - *Cache HTTP apenas do OkHttp:* Não permite consultas filtradas nem fila estruturada de `PendingUploadEntity`.

---

## ADR-007: Monitorização Reativa de Conectividade e Bateria (`ConnectivityObserver` & `BatteryMonitor`)
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** O sistema exige adaptabilidade à conectividade e recursos do dispositivo (ex.: avisos no UI, adaptação de amostragem de sensores e qualidade de upload).
- **Decisão:** Encapsular `ConnectivityManager.NetworkCallback` no `ConnectivityObserver` e `BatteryManager` + `BroadcastReceiver` no `BatteryMonitor`, expondo `StateFlow<NetworkStatus>` e `StateFlow<BatteryState>` imutáveis, registados no ciclo de vida da `Application`.
- **Porquê:** Permite que múltiplos `ViewModel`s e futuros serviços de telemetria observem mudanças de rede (Wi-Fi vs. dados móveis vs. offline) e bateria baixa (`< 20%` ou *Power Save Mode*) sem acoplar código Android nos `ViewModel`s.
- **Alternativas consideradas:**
  - *Verificar `ConnectivityManager` pontualmente em cada ecrã:* Duplicaria lógica Android em vários módulos e violaria o isolamento dos `ViewModel`s.

---

## ADR-008: Injeção de Dependências via `AppContainer` + Kotlinx Serialization
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** O projeto utiliza Kotlin `2.0.21`, Jetpack Compose BOM `2024.12.01`, KSP para Room e Gradle Kotlin DSL.
- **Decisão:** Utilizar **Kotlinx Serialization** com `retrofit2:converter-kotlinx-serialization` para DTOs de rede e um **`AppContainer`** explícito na `ApexDexApplication` combinado com `ViewModelProvider.Factory` no `AppNavGraph`.
- **Porquê:** Mantém compilação KSP rápida, zero reflexão em tempo de execução para JSON, total compatibilidade com Kotlin 2.0 e transparência arquitetural na construção de dependências sem sobrecarga de geração de código adicional.
- **Alternativas consideradas:**
  - *Hilt + Moshi/Gson:* Maior tempo de compilação por processamento de anotações extra e uso de reflexão/kapt em bibliotecas legadas.

---

## ADR-009: `RoadTripRecordingService` (ForegroundService) + `RoadTripRecordingCoordinator`
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** A gravação de Road Trips ao vivo combina leituras contínuas de GPS (`FusedLocationProviderClient`) e acelerómetro (`SensorManager`) que não podem ser interrompidas quando o ecrã roda ou a app passa para segundo plano.
- **Decisão:** Separar a execução em segundo plano no `RoadTripRecordingService` (`foregroundServiceType="location"` com `NotificationChannel` dedicado) da gestão de estado reativo no `RoadTripRecordingCoordinator` (`StateFlow<RecordingMetrics>` mantido no `AppContainer`).
- **Porquê:** Garante conformidade com as restrições de localização em segundo plano do Android 10–15, liberta todos os listeners no `onDestroy()` via `awaitClose`, e mantém o `PublishViewModel` 100% livre de imports de `Context`/`Service`.
- **Alternativas consideradas:**
  - *Recolha de sensores apenas no `ViewModel` ou Composable:* Perderia dados assim que o utilizador bloqueasse o ecrã ou mudasse de aplicação durante a condução.

---

## ADR-010: Permissões em Runtime no Ponto de Uso com *Rationale* e *Fallback* Manual
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** As permissões `ACCESS_FINE_LOCATION`, `CAMERA` e `POST_NOTIFICATIONS` podem ser negadas pelo utilizador em qualquer momento.
- **Decisão:** Solicitar cada permissão apenas quando o utilizador aciona a respetiva ação (iniciar Road Trip ao vivo, carimbar GPS ou tirar fotografia), apresentar `AlertDialog` explicativo se `shouldShowRequestPermissionRationale` for verdadeiro e ativar automaticamente fluxos alternativos funcionais em caso de recusa (introdução manual de distância/localização e seletor da galeria `PickVisualMedia`).
- **Porquê:** Cumpre as diretrizes de privacidade Android e garante *graceful degradation* completa sem bloqueios de ecrã.
- **Alternativas consideradas:**
  - *Pedir todas as permissões no arranque da app:* Piora a taxa de aceitação e viola boas práticas de UX.

---

## ADR-011: Compressão Adaptativa de Imagem e Fila Offline via `WorkManager`
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** Road trips em zonas montanhosas têm frequentemente rede celular fraca/intermitente ou bateria baixa, tornando o envio de fotografias em resolução total lento e dispendioso.
- **Decisão:** No `CameraAndFileHelper`, reduzir resolução máxima e qualidade JPEG consoante `ConnectivityObserver` e `BatteryMonitor` (`1600px @ 85%` em Wi-Fi vs. `1024px @ 68%` em dados móveis, modo poupança ou bateria `< 20%`). Se estiver offline ou falhar o envio, `ContentRepository` grava em `PendingUploadEntity` e agenda `PendingUploadWorker` (`WorkManager` com `NetworkType.CONNECTED`).
- **Porquê:** Otimiza consumo de dados/bateria e garante que nenhuma publicação criada em estrada sem rede se perde.
- **Alternativas consideradas:**
  - *Upload síncrono sem compressão nem fila:* Falharia em túneis/serras e consumiria dados móveis em excesso.

---

## ADR-012: Notificações Locais via `NotificationPollWorker` (`WorkManager`) e *Deep Links* `apexdex://`
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** O projeto académico corre localmente em Docker sem infraestrutura Firebase Cloud Messaging (FCM), mas exige notificações Android 13+ com navegação direta para o conteúdo ou mensagens ao tocar.
- **Decisão:** Utilizar `NotificationPollWorker` (`PeriodicWorkRequest` de 15 minutos + `OneTimeWorkRequest` no arranque) para consultar `GET /api/notifications/{userId}`, persistir o estado em Room (`NotificationEntity`) e disparar notificações via `ApexDexNotificationManager` (verificando `POST_NOTIFICATIONS` no Android 13+) com `PendingIntent` para `apexdex://content/{id}`, `apexdex://profile/{id}` ou `apexdex://messages`.
- **Porquê:** Funciona de forma determinística contra o `notification-service` local em Docker sem chaves externas FCM, respeita restrições de bateria do Android (`WorkManager`) e atualiza em tempo real o badge na UI via Room `Flow`.
- **Alternativas consideradas:**
  - *Firebase Cloud Messaging (FCM):* Exigiria projeto Google/Firebase ativo e `google-services.json`, inviável para testes locais isolados em avaliação.

---

## ADR-013: Fallback Analítico Local e Interfaces de Repositório para Testabilidade
- **Data:** 2026-12-04
- **Estado:** Aceite
- **Contexto:** O `DashboardViewModel` depende do `analytics-service` (que por sua vez agrega dados do `content-service` e `social-service`), além de ser necessário testar os `ViewModel`s em JVM sem emulador nem dependências Android.
- **Decisão:** Extrair interfaces puras Kotlin para todos os repositórios (`ContentRepository`, `SocialRepository`, `AnalyticsRepository`, `AuthRepository`, `UserRepository`, `NotificationRepository`) e provedores de dispositivo (`NetworkStatusProvider`, `BatteryStatusProvider`, `LocationProvider`, `RecordingController`). No `DashboardViewModel`, se `AnalyticsRepository.getUserDashboard` falhar (`503` ou offline), calcular automaticamente métricas aproximadas a partir da cache Room local.
- **Porquê:** Permite testes unitários rápidos com *fakes* em memória (`FakeContentRepository`, `FakeSocialRepository`, `FakeAnalyticsRepository`) sem Mockito/Robolectric e garante disponibilidade contínua do Dashboard mesmo em falhas parciais do backend.
- **Alternativas consideradas:**
  - *Mocking de classes concretas com Robolectric/MockK:* Mais lento e frágil perante atualizações de bytecode do Kotlin 2.0.

---

## ADR-014: Redesign Visual Editorial Motorsport (Superfícies Planas, Fotos Edge-to-Edge e Formas Arquitetónicas)
- **Data:** 2026-12-11
- **Estado:** Aceite
- **Contexto:** A primeira versão da interface utilizava cartões com margens laterais e raios `20.dp`, chips em cápsula (`100.dp`), indicadores de barra inferior com cápsula tonal do Material 3 e símbolos unicode (`★`), criando uma estética genérica pouco diferenciada para uma plataforma de automobilismo e telemetria.
- **Decisão:** Refatorar toda a camada visual Compose (`ui/theme`, `ui/components`, `feature/*` e `AppNavGraph`) preservando 100% da arquitetura MVVM/UDF, ViewModels, Room e Retrofit:
  1. Paleta plana de alto contraste sem gradientes lilases/roxos (`#FFFFFF`/`#F5F6F8`/`#0F1115`/`#0057B8`/`#E04F16` em Light Mode; `#090A0C`/`#14161A`/`#242830`/`#F4F5F7` em Dark Mode OLED), incluindo override explícito dos *surface containers* do Material 3 para anular tintas lilases automáticas.
  2. `ContentCard` *edge-to-edge* (`100%` largura, `aspectRatio(4f/3f)` para rotas/miradouros e `4f/5f` para car/moto spotting) seguido de faixa integrada `ContentTelemetrySpecsStrip` de 3 colunas iguais com divisórias verticais (`1.dp`) e `HorizontalDivider(0.5.dp)`.
  3. Formas arquitetónicas (`8.dp` chips com contorno `1.dp`, `10.dp` botões/inputs, `12.dp` cartões interiores), zero botões em cápsula e `indicatorColor = Color.Transparent` na barra de navegação inferior.
  4. Zero emojis ou símbolos tipográficos de estrela (`★`) na UI, substituídos por vetores Material Icons Extended e números tabulares (`fontFeatureSettings = "tnum"`).
  5. `SkeletonPostPlaceholder` animado para carregamentos com lista vazia no `FeedScreen` e `ExploreScreen`, e consolidação do alternador Claro/Escuro no topo do `ProfileScreen`.
- **Porquê:** Eleva a legibilidade de fotografias e métricas de condução (estilo Instagram + Strava + Porsche Track Precision), elimina tremores numéricos em telemetria e confere identidade visual coerente de produto editorial.
- **Alternativas consideradas:**
  - *Manter cartões flutuantes com sombras e chips em pílula:* Reduzia a área útil das fotografias e mantinha aspeto genérico de template Material 3.

---

## ADR-015: Mosaico Fotográfico Assimétrico no `ExploreScreen` com `BoxWithConstraints`
- **Data:** 2026-12-11
- **Estado:** Aceite
- **Contexto:** O separador de Conteúdos no `ExploreScreen` replicava a lista vertical de `ContentCard` do Feed, limitando a densidade visual de descoberta rápida de rotas, carros e motas.
- **Decisão:** Substituir a lista vertical de `ContentCard` no separador de Conteúdos por um mosaico fotográfico assimétrico (`ExploreMosaicGrid`) em blocos de 3 itens (`chunked(3)`) com espaçamento `2.dp` e cantos `0.dp`, alternando blocos pares e ímpares e calculando `squareTileSize = (maxWidth - 2.dp) / 2f` e `blockHeight = squareTileSize * 2 + 2.dp` via `BoxWithConstraints`, acompanhado por `ExploreMosaicSkeletonGrid` em carregamento inicial.
- **Porquê:** `BoxWithConstraints` garante alinhamento exato ao pixel entre a coluna de 2 células quadradas empilhadas e a célula vertical adjacente sem riscos de medição intrínseca (`IntrinsicSize`) com `aspectRatio`, diferenciando claramente a experiência de descoberta visual (`Explorar`) do consumo editorial detalhado (`Feed`).
- **Alternativas consideradas:**
  - *`LazyVerticalStaggeredGrid` com alturas variáveis:* Produz desalinhamentos no fundo dos blocos e não impõe a simetria editorial de 2+1 / 1+2.
  - *`Row` com `IntrinsicSize.Min` + `aspectRatio(1f)`:* Pode sofrer divergências de arredondamento subpixel ou conflitos de medição intrínseca no Compose.

---

## ADR-016: Deteção Automática de Host (Emulador vs. Dispositivo Físico) e `windowInsets` na `NavigationBar`
- **Data:** 2026-12-11
- **Estado:** Aceite
- **Contexto:** Ao executar a app num telemóvel físico (Redmi Note 11S) via USB com `adb -d reverse tcp:8080 tcp:8080`, o host fixo `10.0.2.2:8080` falhava a ligação ao API Gateway e a altura fixa `.height(64.dp)` na `NavigationBar` sob `enableEdgeToEdge()` cortava a parte superior dos ícones devido aos *insets* da barra de navegação do sistema Android.
- **Decisão:**
  1. Em `NetworkModule.kt`, detetar automaticamente em tempo de execução se o dispositivo é emulador (`Build.FINGERPRINT`, `Build.MODEL`, `Build.HARDWARE`, `Build.PRODUCT`) para usar `http://10.0.2.2:8080` em emulador e `http://localhost:8080` em dispositivo físico, tanto no `API_BASE_URL` do Retrofit como em `resolveMediaUrl()`.
  2. Adicionar `res/xml/network_security_config.xml` referenciado no `AndroidManifest.xml` autorizando explicitamente tráfego HTTP *cleartext* para `localhost`, `127.0.0.1` e `10.0.2.2`.
  3. Remover `.height(64.dp)` da `NavigationBar` em `AppNavGraph.kt` e passar explicitamente `windowInsets = NavigationBarDefaults.windowInsets`.
- **Porquê:** Permite alternar de forma transparente entre emulador Android e telemóvel físico via `adb reverse` sem recompilações ou alterações manuais de IP, e garante respeito total pelos *window insets* de gestos ou botões de navegação em modo *edge-to-edge*.
- **Alternativas consideradas:**
  - *Definir `BuildConfig.BASE_URL` separado por flavor Gradle:* Obrigaria a manter duas variantes de build apenas para testar em emulador vs. USB físico.

---

## ADR-017: Correção de Precedência de Rotas no `analytics-service` e AI Car & Moto Scanner (ML Kit + Catálogo Pokédex)
- **Data:** 2026-12-11
- **Estado:** Aceite
- **Contexto:** O `content-service` recebia `422 Unprocessable Entity` ao chamar `POST /analytics/views/summary`, marcando falsamente `analytics-service` como degradado em todas as listas de conteúdos. Em paralelo, pretendia-se identificação automática de veículos offline/online sem depender de chaves API externas.
- **Decisão:**
  1. Reordenar `@app.post("/analytics/views/summary")` antes da rota dinâmica `@app.post("/analytics/views/{content_id}")` no `analytics-service`, e adicionar aliases `/api/v1/analytics/` e `/api/v1/contents/` no Gateway Nginx.
  2. Integrar Google ML Kit Image Labeling (`com.google.mlkit:image-labeling:17.0.9`) on-device (`VehicleAiScanner`) combinado com `POST /api/contents/identify` (`/api/v1/contents/identify`) no `content-service` e catálogo local de fallback offline.
- **Porquê:** Elimina 100% dos falsos avisos de degradação graciosa (que passam a ocorrer apenas quando o serviço falha realmente) e fornece classificação automóvel/motociclística de baixa latência, gratuita e funcional mesmo sem internet.
- **Alternativas consideradas:**
  - *Chamar APIs pagas de visão computacional na cloud:* Exigiria chaves externas e falharia em zonas sem cobertura móvel.

---

## ADR-018: Rascunhos Locais (Room v3), Multimédia (`HorizontalPager` + Vídeo) e `DeviceAdaptationMonitor`
- **Data:** 2026-12-11
- **Estado:** Aceite
- **Contexto:** Os utilizadores precisam de guardar publicações incompletas offline, anexar múltiplas fotografias ou vídeo e poupar bateria/dados móveis automaticamente.
- **Decisão:**
  1. Evoluir o `ApexDexDatabase` para a versão `3` com `DraftEntity`/`DraftDao` (e colunas `mediaUrlsCsv`/`videoUrl` em `ContentEntity`/`PendingUploadEntity`, além de migração automática SQLite no `content-service`).
  2. Criar `ContentMediaGallery` (`HorizontalPager` com indicador `1/N` e pontos + `VideoView` sob demanda) e `ShareToUserBottomSheet` (separando partilha nativa `Share` de envio interno `Send`).
  3. Criar `DeviceAdaptationMonitor` (combinando `BatteryMonitor` e `ConnectivityObserver`) para adaptar intervalos GPS (`6s` vs `2s`), taxa do acelerómetro (`SENSOR_DELAY_NORMAL` vs `SENSOR_DELAY_UI`) e resolução Coil (`640px` vs `1440px` via `LocalImageTargetSizePx`).
- **Porquê:** Cumpre integralmente os requisitos de disponibilidade offline, hardware/sensores móveis e adaptação dinâmica a bateria/rede mantendo a arquitetura MVVM + UDF desacoplada.
- **Alternativas consideradas:**
  - *Reproduzir vídeo automaticamente no feed:* Penalizaria fluidez de scroll, consumo de bateria e dados móveis.

---

## ADR-019: Fecho da Auditoria Técnica (Notificações `MESSAGE`/`NEW_CONTENT`, Persistência `liked_by_me`, `PUT /users/me`, Sensores Reativos e Healthchecks Docker)
- **Data:** 2026-12-11
- **Estado:** Aceite
- **Contexto:** Uma auditoria técnica ponta a ponta ao backend, app Android e documentação revelou lacunas pontuais face aos requisitos académicos: DMs sem conteúdo eram notificados como `SHARE` com `reference_id = null`, o estado visual de gosto no detalhe não era hidratado pelo servidor, não havia notificação `NEW_CONTENT` para seguidores após nova publicação, o perfil não tinha edição de `bio`/`full_name`/`interests`, a frequência dos sensores era lida apenas no arranque do fluxo, faltava pedido explícito de `POST_NOTIFICATIONS` no Android 13+ e os contentores Docker não tinham *healthcheck*.
- **Decisão:**
  1. **Notificações diferenciadas & Deep Links:** No `social-service`, emitir `type = "MESSAGE"` com `reference_id = sender_id` em mensagens diretas sem anexo (`apexdex://messages/{senderId}` -> `messages/{senderId}`) e `type = "SHARE"` com `reference_id = content_id` em partilhas; no `content-service`, notificar seguidores em `BackgroundTasks` com `type = "NEW_CONTENT"` (`reference_id = content_id`) e degradação graciosa.
  2. **Estado real de Like (`liked_by_me`):** Adicionar autenticação opcional a `GET /contents/{content_id}/ratings` devolvendo `liked_by_me: bool` para hidratar o `ContentDetailViewModel`.
  3. **Edição de Perfil & Navegação Social Completa:** Criar `PUT /users/me` e incluir `User.bio.ilike(term)` em `GET /users`; expor no `ProfileScreen` o `ModalBottomSheet` **Editar Perfil** (atualizando servidor + `SessionAndPreferencesManager.interests`) e listas clicáveis de **Seguidores** e **A Seguir**; adicionar KPI **Gostos** no `DashboardScreen` e ligar o botão `Send` do `ContentCard` ao `ShareToUserBottomSheet` em todos os ecrãs (`ProfileScreen`, `DashboardScreen`, `CollectionDetailScreen`).
  4. **Sensores Dinâmicos & Permissão Android 13+:** Usar `flatMapLatest` sobre `DeviceAdaptationMonitor.profile.map { it.isEcoMode }.distinctUntilChanged()` no `LocationTracker` e `AccelerometerMonitor`; adicionar banner contextual de ativação de `POST_NOTIFICATIONS` no `NotificationsScreen`.
  5. **Observabilidade Docker:** Adicionar blocos `healthcheck` Python (`urllib.request.urlopen` em `/health`) aos 5 microsserviços no `docker-compose.yml`.
- **Porquê:** Fecha 100% dos requisitos funcionais, não-funcionais e de arquitetura sem comprometer o isolamento de microsserviços nem os testes unitários existentes.
- **Alternativas consideradas:**
  - *Manter `isLikedLocally` apenas em memória local ou Room:* Ficaria dessincronizado após reinstalação ou login noutro dispositivo.
  - *Recriar um `ForegroundService` novo ao mudar o estado da bateria:* Desnecessário quando `flatMapLatest` reconfigura os `callbackFlow` de sensores de forma transparente e sem perder o trajeto em curso.

---

## ADR-020: Testes em Dispositivo Físico — Sync Offline Imediato, Ações Diretas no Feed, AI Scanner com OCR Honesto e UI Plana sem Caixas Aninhadas
- **Data:** 2026-12-12
- **Estado:** Aceite
- **Contexto:** Testes em utilização real num telemóvel físico (Redmi Note 11S, `360dp` de largura, MIUI/HyperOS) revelaram 5 pontos de melhoria: (1) o `WorkManager` padrão atrasava envios `PENDING_SYNC` em segundo plano; (2) tocar em Like/Comentar/Guardar no Feed abria o detalhe em vez de agir inline; (3) o ML Kit `image-labeling` devolvia etiquetas genéricas (`Car`/`Wheel`) levando a palpites incorretos de modelos; (4) excesso de `Surface` aninhados reduzia espaço útil e cortava rótulos em `360dp`; (5) faltava seleção múltipla de categorias e sincronização do separador *"Para Ti"* com os interesses do perfil.
- **Decisão:**
  1. **Sincronização Offline Imediata (`Mutex` + `Expedited`):** Centralizar o envio pendente em `ContentRepository.syncPendingUploadsNow()` (partilhado com `PendingUploadWorker`, agora `expedited` com `OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`), disparado automaticamente no `FeedViewModel` (arranque, refresh e reconexão `ConnectivityObserver`) e manualmente na faixa discreta *"N publicação pendente de envio · Sincronizar agora"*.
  2. **Ações Sociais Diretas no Feed:** Like otimista (`likedContentIds` hidratado via `liked_by_me`), `ModalBottomSheet` rápido de comentários e `ModalBottomSheet` de listas/garagens (incluindo criação de nova lista) diretamente sobre o `FeedScreen`.
  3. **AI Scanner com OCR (`mlkit:text-recognition:16.0.1`) & Regra de Honestidade:** Combinar OCR de emblemas/siglas (`GT3`, `M3`, `AMG`, `Type R`, `Panigale`, `R1`, etc.) + etiquetas visuais + pistas do utilizador com correspondência por fronteira de palavra (`\b`) no `content-service` e `VehicleAiScanner`. Sem emblema legível, nunca inventar um modelo aleatório: devolver apenas tipo visual + raridade estimada (`is_exact_match = false`) e expor campo pesquisável do catálogo Pokédex para confirmar e calcular a raridade oficial.
  4. **Flat Editorial UI & Multi-Select:** Remover `Surface` envolventes em `FeedScreen`, `ExploreScreen`, `DashboardScreen`, `ProfileScreen` e `PublishScreen`, substituindo por `HorizontalDivider(0.5.dp, outlineVariant)`; adotar rótulos curtos (**Rotas**, **Carros**, **Motas**, **Spots**) e seleção múltipla (`Set<ContentCategory>`) no Feed com *"Para Ti"* sincronizado automaticamente com `SessionAndPreferencesManager.interests`.
- **Porquê:** Maximiza fluidez e fiabilidade em hardware Android real, elimina falsos positivos da IA mantendo utilidade prática e confere clareza editorial em ecrãs compactos de `360dp`.
- **Alternativas consideradas:**
  - *Manter apenas `WorkManager` não-expedited:* Sujeito a restrições agressivas de bateria de fabricantes (MIUI/Xiaomi), deixando publicações retidas.
  - *Forçar sempre um palpite de modelo automóvel via `image-labeling`:* Gera fraca credibilidade quando a foto não tem emblema visível.

---

## ADR-021: Elevação Editorial (Porcelain/Midnight), Raridade Exclusivamente Automática, Precisão GPS (`Location.distanceBetween`) e Eliminação de Chamada Circular no `analytics-service`
- **Data:** 2026-12-12
- **Estado:** Aceite
- **Contexto:** Na Fase 1 de elevação de produto e correção de falhas funcionais, identificou-se que: (1) a raridade manual no `PublishScreen` e nos cabeçalhos dos posts poluía Rotas/Spots; (2) no `ContentDetailScreen` a avaliação em estrelas tinha alvos pequenos e o *feedback* era renderizado fora do ecrã sem atualização otimista; (3) a acumulação de distância GPS somava deriva parado e não filtrava pontos com `accuracy > 30m` nem formatava distâncias `< 1 km` em metros; (4) o `analytics-service` chamava `GET /contents?user_id=...` no `content-service` que por sua vez chamava de volta `POST /analytics/views/summary` no próprio `analytics-service`, introduzindo latência/timeouts desnecessários no Dashboard; (5) a identidade visual necessitava de uma paleta editorial mais quente e sofisticada (`Porcelain` + `Midnight` + `Apex Blue` + `Performance Orange`) e de um `ExploreScreen` em formato revista digital de 2 colunas com descoberta rápida.
- **Decisão:**
  1. **Raridade Exclusivamente Automática:** Remover o seletor manual de raridade no `PublishScreen` (`rarity = null` por defeito) e remover o `RarityBadge` de todos os cabeçalhos; atribuir raridade apenas via AI Scanner / `POST /contents/identify` em `CAR_SPOTTING`/`MOTO_SPOTTING` e exibi-la discretamente na ficha técnica do veículo.
  2. **Avaliação por Estrelas Fiável:** Substituir as 5 estrelas vazias no `ContentCard` pela média compacta (`★ 4.8` apenas se `ratingsCount > 0`) e implementar 5 `IconButton`s (`44.dp`) no `ContentDetailScreen` com atualização otimista em `ContentDetailViewModel.rateContent`, refresh da cache Room e confirmação via `Snackbar`.
  3. **Precisão GPS & Formatação m/km:** Filtrar pontos com `accuracy > 30f` em `LocationTracker` e `RoadTripRecordingCoordinator`, ignorar oscilações parado (`distanceMeters < 2.0f && speedMps < 0.5`), calcular distâncias com `Location.distanceBetween` (fallback Haversine em JVM) e formatar `< 1000 m` em metros (`450 m`) e `>= 1000 m` em km (`12,4 km`) via `DistanceFormatter.kt`.
  4. **Quebra de Ciclo `analytics-service` ↔ `content-service`:** Adicionar parâmetro `enrich=false` em `GET /contents` no `content-service`, usado pelo `analytics-service` em `GET /analytics/users/{id}/dashboard`, e melhorar a mensagem de fallback do Dashboard para linguagem clara ao utilizador final.
  5. **Identidade Editorial & Revista Digital:** Adotar **Porcelain (`#F3F4F2`)**, **Midnight (`#111820`)**, **Apex Blue (`#075DB8`)** e **Performance Orange (`#E87532`)**, reformular o `ContentCard` (ficha de revista automóvel, placeholder vetorial elegante sem foto, telemetria discreta) e o `ExploreScreen` (secção horizontal **Descoberta** + grelha editorial de **2 colunas**).
- **Porquê:** Eleva a fiabilidade funcional (avaliações, GPS real, dashboard rápido sem falsos modos locais) e dá coerência visual de revista automóvel moderna.
- **Alternativas consideradas:**
  - *Manter mosaico 3-em-bloco sem títulos no Explorar:* Sem títulos nem contexto de autor/localização dificultava distinguir rotas e carros sem abrir cada foto.

---

## ADR-022: Elevação Editorial Fase 2 — Detalhe Tecnológico, Criação Adaptada por Categoria e Garagem Digital com Capas Reativas
- **Data:** 2026-12-12
- **Estado:** Aceite
- **Contexto:** Após a Fase 1 estabelecer a identidade visual Porcelain (`#F3F4F2`) & Midnight (`#111820`) no Feed e Explorar, os ecrãs `ContentDetailScreen`, `PublishScreen`, `ProfileScreen` e `DashboardScreen` ainda apresentavam layouts antigos (formulário único pouco diferenciado por categoria, painel de telemetria linear, coleções da garagem apenas com ícones sem miniatura fotográfica e ausência de pré-visualização antes de publicar).
- **Decisão:**
  1. **`ContentDetailScreen`:** Adotar blocos editoriais `surface` sobre Porcelain/Midnight, cabeçalho compacto (`36.dp`) + galeria `12.dp`, ficha técnica limpa de veículos, botão sólido `48.dp` em **Apex Blue** *"Abrir no GPS / Navegar"* para Rotas com coordenadas, painel de telemetria em grelha de **2 colunas** (`12.dp`, apenas métricas disponíveis, Pico G em *Performance Orange* e distância via `formatDistance`) e secção natural de comentários (`32.dp` avatar + divisórias `0.5.dp`).
  2. **`PublishScreen` Adaptado por Categoria:** Reorganizar o fluxo em torno da categoria escolhida (mantendo `Ao Vivo` / `Dados Locais`), com foco GPS/gravação pulsante (*Performance Orange* a gravar vs. *Apex Blue* para iniciar) em **Rotas**, pré-visualização ampla `4:3` (`12.dp`) + AI Scanner OCR + *Cilindrada / Notas* em **Carros/Motas**, preview `4:3` + localização em **Spots**, e um cartão compacto de **Pré-Visualização do Feed** antes de **Publicar** / **Guardar Rascunho**.
  3. **`ProfileViewModel` & `ProfileScreen` / `DashboardScreen`:** Combinar `contentRepository.observeAllContents()` no `ProfileViewModel` para resolver reativamente a capa fotográfica (`collectionCoverUrls`) de cada `GarageCollection` a partir da cache Room local sem chamadas HTTP extra; elevar o Cabeçalho do Condutor (avatar `68.dp`, nome + `@username`, métricas clicáveis), apresentar a **Garagem Digital** em cartões `12.dp` com miniatura `4:3` (respeitando `LocalImageTargetSizePx` em Modo Eco), adicionar ação rápida **Continuar** nos rascunhos e alinhar o `DashboardScreen` em bandas editoriais Porcelain/Midnight.
- **Porquê:** Fecha a coerência visual editorial em 100% da aplicação sem adicionar complexidade de rede, mantendo a separação estrita MVVM/UDF e zero regressões nos testes unitários.
- **Alternativas consideradas:**
  - *Criar um endpoint extra no `social-service` para devolver URLs de capa das coleções:* Violaría o isolamento de dados entre `social-service` e `content-service` ou obrigaria a chamadas HTTP em cascata, quando a cache local Room no cliente já conhece as imagens dos conteúdos.

---

## ADR-023: Gestão Completa de Posts (`PUT`/`DELETE` + Menu `...`), Capa de Perfil Isolada (`user-service`), Feed `3:4` Edge-to-Edge e Filtros Só-Ícones
- **Data:** 2026-12-12
- **Estado:** Aceite
- **Contexto:** Para concluir o ciclo de vida editorial das publicações e elevar a densidade fotográfica em estilo Instagram/TikTok, faltava: (1) permitir ao autor editar ou apagar publicações através de um menu contextual `...` (movendo a partilha externa para fora da barra principal de interações); (2) suportar imagem de capa personalizável no perfil mantendo o isolamento entre `user-service` e `content-service`; (3) uniformizar todas as 4 categorias no Feed com fotografias `3:4` edge-to-edge e drawables padrão substituíveis por JPG/PNG quando não há foto; (4) restringir o separador *"Para Ti"* estritamente a utilizadores seguidos e simplificar os filtros do Feed (sem `"Todos"`), Explorar, Perfil e Publicar (só ícones).
- **Decisão:**
  1. **CRUD de Publicações & Menu `...`:** Criar `PUT`/`PATCH /contents/{id}` e `DELETE /contents/{id}` no `content-service` com verificação estrita de autoria (`403 Forbidden`), integrados em `ContentRepository` (com remoção imediata da cache Room `ContentDao.deleteById`), rota `publish/edit/{contentId}` no `AppNavGraph` e componente reutilizável `PostOptionsBottomSheet` acionado por `Icons.Rounded.MoreVert` no cabeçalho do `ContentCard` e `ContentDetailScreen`.
  2. **Capa de Perfil no `user-service` (Room v4):** Adicionar `cover_url` ao modelo `User` (com migração automática `ALTER TABLE` no SQLite), endpoint multipart `POST /users/me/cover` guardado no volume próprio `/app/data/uploads` e servido via `/user-uploads/` no Gateway Nginx — preservando 100% do isolamento de microsserviços.
  3. **Feed `3:4` Edge-to-Edge, Drawables Padrão & "Para Ti" Seguidos:** Adotar `aspectRatio(3f / 4f)` edge-to-edge com barra de interações imediata abaixo da foto (`Gosto`, `Comentar`, `Enviar` à esquerda; `Rating` + `Bookmark` à direita), criar 4 drawables dedicados (`default_road_trip`, `default_car_spotting`, `default_moto_spotting`, `default_scenic_spot`) facilmente substituíveis por JPG/PNG, filtrar *"Para Ti"* apenas por `followingUserIds` (com CTA para Explorar se vazio) e remover o chip `"Todos"`.
  4. **Perfil Estilo Instagram/TikTok & Filtros Só-Ícones:** Introduzir grelha de **3 colunas (`3:4`)** no `ProfileScreen`, **Garagem Digital** panorâmica (`16:10`), remover a secção redundante "Descoberta" no `ExploreScreen` (mantendo grelha `3:4` de 2 colunas) e adotar seletores de categoria **só-ícones** em `ProfileScreen`, `ExploreScreen` e `PublishScreen`.
- **Porquê:** Elimina ruído visual, completa o ciclo CRUD de publicações com segurança no backend e mantém os microsserviços estritamente desacoplados.
- **Alternativas consideradas:**
  - *Reutilizar `/api/contents/upload` para imagens de capa de utilizador:* Misturaria ficheiros de perfil no volume do `content-service`, enfraquecendo o isolamento de dados por microsserviço.

---

## ADR-024: Barra Inferior Só-Ícones, Fila Social Offline (Room v5), Traçado GPS Exato com Mapa Vetorial/GPX e Filtros Avançados por Pressão Longa
- **Data:** 2026-12-12
- **Estado:** Aceite
- **Contexto:** Para concluir o polimento de navegação, resiliência offline em zonas sem rede, precisão de road trips gravadas e descoberta avançada no Explorar, eram necessários: (1) uma barra inferior mais fina apenas com ícones e comportamento *scroll-to-top / refresh* no re-toque do Feed; (2) blindagem da sincronização offline contra ficheiros locais corrompidos/removidos e extensão da fila offline a likes, ratings e comentários; (3) gravação e visualização do traçado GPS exato com navegação por waypoints e exportação GPX; (4) filtros avançados contextuais no Explorar sem poluir a barra superior.
- **Decisão:**
  1. **Barra Inferior Compacta (`52.dp` + `windowInsets`) & Re-Tap Feed:** Substituir os labels da barra inferior por 4 ícones `27.dp` respeitando `NavigationBarDefaults.windowInsets`, e associar `feedRetapTick` no `AppNavGraph` ao `LazyListState` + `PullToRefreshBox` no `FeedScreen` (scroll suave ao topo se deslocado, ou refresh automático se já no topo).
  2. **Blindagem Offline (Room v5):** Adicionar `retryCount`/`lastError` a `PendingUploadEntity`, envolver uploads de ficheiros individuais em `runCatching` (ignorando anexos corrompidos sem bloquear metadados), limitar ciclos infinitos em erros `4xx` permanentes, criar `PendingSocialActionEntity`/`PendingSocialActionDao` para enfileirar likes, avaliações e comentários offline com resposta otimista, e agendar `PendingUploadWorker.schedulePeriodic` (15 min) em complemento ao sync na reconexão e no refresh.
  3. **Traçado GPS Completo, Mapa Vetorial & GPX:** Gravar `lat`, `lng`, `alt`, `speedKmh`, `g` e `timestamp` em `RoadTripRecordingCoordinator` (simplificando para `<= 500` pontos preservando início/fim), expor `route_points` estruturado + `route_points_json` no `content-service`, desenhar mapa esquemático vetorial `Canvas` (`RouteVectorMapCard` com correção de latitude `cos(avgLat)`, linha *Apex Blue*, Partida/Chegada *Performance Orange* e escala), lançar Google Maps Directions com até 8 waypoints amostrados em **"Seguir Rota no GPS"** e exportar XML GPX 1.1 via `FileProvider` no menu `...`.
  4. **Filtros Avançados por Pressão Longa (`ExploreScreen`):** Usar `combinedClickable` com `HapticFeedbackType.LongPress` nos 4 ícones de categoria (e botão `Icons.Rounded.Tune`) para abrir um `ModalBottomSheet` contextual (Distância, Vel. Média, Pico G, Rating, Suavidade do Piso **Suave / Moderado / Irregular** alinhada ao acelerómetro e Localização para Rotas/Spots; Raridade, Rating e Ano mínimo para Carros/Motas) com ponto indicador `6.dp` em *Performance Orange* e botão *"Limpar filtros"*.
- **Porquê:** Maximiza a área útil fotográfica, elimina falhas silenciosas em viagens sem cobertura móvel e transforma o registo de road trips num produto reutilizável (seguimento real de estrada no GPS e exportação GPX padrão).
- **Alternativas consideradas:**
  - *Integrar Google Maps SDK com chave de faturação para desenhar a miniatura do trajeto:* Exigiria API key faturável e quebraria em modo offline, enquanto um mapa esquemático vetorial em `Canvas` funciona 100% offline, a 60 fps e com identidade visual editorial exata.

---

## ADR-025: Enquadrador Interativo 3:4 (Fotos e Vídeos), Selo de Telemetria Não Destrutivo e Sincronização Imediata de Visualizações em Room
- **Data:** 2026-12-13
- **Estado:** Aceite
- **Contexto:** Com o Feed e o Detalhe uniformizados na proporção vertical editorial `3:4`, fotografias e vídeos capturados em `4:3` ou `16:9` sofriam cortes automáticos imprevisíveis de veículos ou paisagens. Além disso, faltava uma opção editorial estilo Strava/Motorsport para estampar a telemetria/ficha do veículo diretamente na foto principal, e a chamada `POST /api/analytics/views/{contentId}` ao abrir o `ContentDetailScreen` descartava o `views_count` devolvido sem atualizar a cache local Room.
- **Decisão:**
  1. **Enquadrador Interativo 3:4 (`MediaFramingDialog.kt` + `CameraAndFileHelper.saveCroppedImage`):** Abrir automaticamente `PhotoFramingDialog` (pinch-to-zoom `1x..3.5x`, pan, `Crop` vs. `Fit` em fundo Midnight `#111820`, rotação `90°`, regra dos terços) após captura/seleção de foto e `VideoFramingDialog` após seleção de vídeo (além de botões **"Enquadrar 3:4"** na pré-visualização, miniaturas e linha de vídeo). Para fotos, renderiza um JPEG `1080×1440` real com correspondência matemática exata às transformações do preview.
  2. **Persistência de `videoFitMode` via Fragmento de URL (`#fit=crop` / `#fit=fit`):** Anexar `#fit=crop` ou `#fit=fit` ao caminho/URL do vídeo (removido antes de abrir `File` no upload e reposto no URL retornado; lido no `ContentMediaGallery.InlineVideoPlayerBox` para escalar o `VideoView` dentro de `.clipToBounds()`). Permite persistir o enquadramento do vídeo em rascunhos, fila offline e servidor sem alterar o esquema do `content-service`.
  3. **Selo Técnico Não Destrutivo (`CameraAndFileHelper.applyTelemetryOverlay`):** Exibir interruptor opcional **"Incluir selo técnico na foto"** no `PublishScreen` quando existem foto e métricas de rota ou dados de veículo, com pré-visualização Compose ao vivo na foto `3:4`. No momento de publicar, gera uma cópia temporária estampada (`apexdex_stamped_*.jpg`) passada via `submitPublish(overridePrimaryImagePath = ...)` sem sobrescrever o ficheiro original no estado do formulário (evitando dupla estampagem em caso de erro de validação ou edição posterior).
  4. **Registo Real e Sem Corrida de Visualizações (`ContentDetailViewModel`, `ContentRepository`, `ContentDao.updateViewsCount`):** Guardar imediatamente `res.viewsCount` em Room após `POST /analytics/views/{contentId}` (apenas quando `contentId > 0`, em modo *fire-and-forget* com degradação graciosa) e preservar `maxOf(existing.viewsCount, entity.viewsCount)` em `refreshContentDetail` para evitar regressões de corrida entre `content-service` e `analytics-service`.
- **Porquê:** Dá controlo editorial exato sobre a composição `3:4` de fotos e vídeos sem depender de bibliotecas nativas pesadas (FFmpeg), evita alterações destrutivas no backend para `videoFitMode` e garante contagem de visualizações fiável em tempo real.
- **Alternativas consideradas:**
  - *Recodificar fisicamente o ficheiro MP4 no telemóvel com FFmpeg/Media3 Transformer:* Aumentaria drasticamente o tamanho do APK e a latência de publicação, quando a reprodução proporcional `Crop`/`Fit` no player com metadado `#fit=` oferece resultado imediato e reversível.
  - *Aplicar o selo de telemetria permanentemente ao ligar o Switch:* Causaria dupla estampagem se o utilizador desligasse o interruptor ou alterasse métricas antes de publicar.

---

## ADR-026: Reconhecimento Visual Real com Google Gemini 2.5 Flash no `content-service` (Multipart + Chave no Servidor) & Auditoria Zero-Mocks
- **Data:** 2026-12-13
- **Estado:** Aceite
- **Contexto:** O reconhecimento automóvel dependia anteriormente apenas de ML Kit Image Labeling/OCR on-device e correspondência no catálogo local Pokédex, o que falhava sempre que o emblema traseiro do carro/mota não estava legível na fotografia. Era necessário integrar visão multimodal real (`gemini-2.5-flash`) sem expor a chave API no APK Android e garantindo degradação graciosa total em Modo Avião ou sem chave configurada.
- **Decisão:**
  1. **Proxy Seguro no `content-service` (`GEMINI_API_KEY` em `backend/.env`):** Configurar `GEMINI_API_KEY` e `GEMINI_MODEL=gemini-2.5-flash` apenas no backend (`docker-compose.yml` + `backend/.env` / `backend/.env.example`), nunca no cliente Android.
  2. **Endpoint Multipart `POST /contents/identify` + JSON Estruturado:** Receber a foto comprimida (`max 1024px`, JPEG 85% preparada em `VehicleAiScanner.prepareImageForUpload`) em `multipart/form-data` com `category`, `ocr_text` e `hint` (ML Kit OCR corre em paralelo como pista auxiliar). Enviar a imagem em Base64 (`inline_data`) à REST API `generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent` com `response_mime_type: "application/json"` e critérios explícitos de raridade (`COMMON`/`RARE`/`EPIC`/`LEGENDARY`).
  3. **Timeouts Dedicados & Degradação Graciosa:** Estender `proxy_read_timeout` para `20s` exclusivamente em `/api/(v1/)?contents/identify` no `nginx.conf` e o read timeout do OkHttp para `20s` no `NetworkModule` mantendo `5s`/`6s` nos restantes endpoints. Se a chave ainda for placeholder, a quota exceder ou a chamada falhar, degradar limpo para `source = "local_fallback"` (`200 OK`, sem inventar modelos) e sinalizar explicitamente **"GEMINI 2.5 FLASH"** vs. **"MODO OFFLINE / FALLBACK"** no `PublishScreen`.
  4. **Auditoria Zero-Mocks:** Verificado todo o código de produção (`backend/` e `android/app/src/main/java/`) confirmando ausência total de mocks, stubs, `TODO`s ou respostas fictícias.
- **Porquê:** Combina visão automóvel de última geração com segurança de credenciais (zero segredos no APK), resposta rápida (`~1s` com compressão `1024px`) e funcionamento 100% resiliente offline.
- **Alternativas consideradas:**
  - *Chamar a Gemini API diretamente a partir da app Android:* Exporia a `GEMINI_API_KEY` no binário compilado (`BuildConfig`/APK) e quebraria a centralização da lógica de negócio nos microsserviços.

---

## ADR-027: Mapa Geográfico Real (`osmdroid`), UX de Visitantes com `Snackbar` Fixo, Ordenação Unificada, Limpeza de Formulário (`resetForm`), Dashboard ao Vivo no Perfil e `gemini-3.5-flash-lite`
- **Data:** 2026-12-13
- **Estado:** Aceite
- **Contexto:** Na revisão final de polimento pré-entrega, foram identificados 7 ajustes de experiência e consistência: (1) avisos para Visitantes apareciam no topo da lista e ficavam fora do ecrã ao fazer scroll; (2) o seletor de ordenação só existia no separador Explorar e usava rótulos diferentes ("Populares" vs "Popular"); (3) o separador "Para Ti" não pré-selecionava automaticamente os interesses/categorias favoritas do utilizador; (4) após guardar rascunho o formulário de publicação mantinha os dados preenchidos; (5) o mapa de rotas usava um esquema vetorial abstrato em vez de mapa geográfico real; (6) o Perfil não recarregava automaticamente o resumo analítico ao entrar/puxar; (7) o modelo Gemini padrão foi atualizado para `gemini-3.5-flash-lite`.
- **Decisão:**
  1. **Mapa Geográfico Real com OSMdroid (`org.osmdroid:osmdroid-android:6.1.18`):** Configurar `Configuration.getInstance()` (`userAgentValue = packageName` e cache em `cacheDir/osmdroid`) em `ApexDexApplication` e substituir o esquema `Canvas` em `RouteMapAndGpx.kt` por um `MapView` OpenStreetMap interativo (polilinha `#075DB8`, marcadores **Partida** / **Chegada**, zoom automático à *bounding box*, proteção contra roubo de gestos pelo `verticalScroll` e gestão de ciclo de vida via `DisposableEffect`), acompanhado dos botões **"Seguir Rota no GPS"** e **"GPX"**.
  2. **`Snackbar` Fixo de Visitante:** Substituir os banners no topo do scroll em `FeedScreen`, `ContentDetailScreen` e `ProfileScreen` por `Snackbar` fixo na base com ação **"Entrar"**, garantindo visibilidade em qualquer posição do scroll.
  3. **Ordenação Transparente & Pré-seleção de Favoritos:** Uniformizar `SortOption` em **Mais recentes**, **Melhor classificação**, **Mais interações** (`likesCount + commentsCount`) e **Mais vistos** no Feed ("Para Ti" e "Explorar") e no Explorar; no "Para Ti", pré-selecionar automaticamente `session.interests` (ou categorias de interações/posts que existam no feed seguido) com botão discreto **"Limpar"**.
  4. **`PublishViewModel.resetForm()` & Dashboard ao Vivo no Perfil:** Limpar integralmente o estado do formulário após **Publicar** e após **Guardar Rascunho**; injetar `AnalyticsRepository` no `ProfileViewModel`, adicionar `LaunchedEffect(Unit) { viewModel.refresh() }` + `PullToRefreshBox` no `ProfileScreen` e exibir resumo analítico ao vivo (KPIs + histograma 1–5 estrelas) com *fallback* local automático.
  5. **Modelo `gemini-3.5-flash-lite`:** Atualizar defaults no `content-service`, `docker-compose.yml`, `.env.example`, etiquetas de UI e documentação.
- **Porquê:** Eleva o realismo geográfico das road trips sem exigir chaves faturáveis do Google Maps SDK, elimina fricções de navegação/estado em testes reais e garante métricas em tempo real no Perfil.
- **Alternativas consideradas:**
  - *Google Maps SDK para Android:* Requer chave API associada a conta de faturação GCP, enquanto o OSMdroid utiliza OpenStreetMap nativo sem chaves externas e com cache local automática de *tiles*.
