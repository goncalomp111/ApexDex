# ApexDex — Visão Geral do Projeto

## 1. Sumário Executivo

O **ApexDex** é uma plataforma móvel e distribuída que combina uma **rede social de Road Trips com telemetria ao vivo** e uma **Pokédex de Carros e Motas** (*Car & Moto Spotting*). Desenvolvido como projeto prático académico com entrega prevista para **15 de Dezembro de 2026**, o sistema permite aos entusiastas automóveis e motociclistas:

- Registar percursos em tempo real utilizando os sensores do smartphone (GPS e acelerómetro) para calcular distância, velocidade média, forças G máximas e suavidade da estrada.
- Capturar e catalogar avistamentos de automóveis e motociclos (*spotting*) com suporte a múltiplas fotografias, vídeo, identificação assistida por IA (*AI Car & Moto Scanner* via Google ML Kit + catálogo Pokédex), classificação de raridade (`COMMON`, `RARE`, `EPIC`, `LEGENDARY`) e pontos panorâmicos (*Scenic Spots*).
- Organizar veículos e rotas em listas personalizadas (*Garagens*), guardar rascunhos offline no dispositivo, interagir socialmente (avaliações de 0 a 5 estrelas, gostos, comentários, seguidores, edição de perfil e partilha direta por mensagens) e consultar um painel analítico detalhado.

---

## 2. Requisitos Funcionais (RF)

### 2.1 Gestão de Utilizadores e Grafo Social
- **RF-01 — Registo e Autenticação:** Permitir o registo de novos utilizadores (`username`, `email`, palavra-passe, nome completo, biografia e interesses) e autenticação via token JWT (`Bearer`).
- **RF-02 — Perfil de Utilizador:** Visualizar e editar o próprio perfil (`full_name`, `bio`, `interests` via `PUT /api/users/me`), consultar perfis públicos de outros utilizadores, contadores clicáveis de seguidores/a seguir e rascunhos locais.
- **RF-03 — Pesquisa e Interesses:** Pesquisar utilizadores por nome, *username* ou biografia (`GET /api/users?q=`) e atualizar as categorias de interesse do utilizador autenticado para personalizar o feed *"Para Ti"*.
- **RF-04 — Seguir / Deixar de Seguir:** Seguir e deixar de seguir outros utilizadores, consultando as respetivas listas interativas de seguidores e a seguir.

### 2.2 Publicação, Telemetria e Pokédex de Veículos
- **RF-05 — Captura e Upload de Conteúdo:** Suportar a publicação de quatro categorias (`ROAD_TRIP`, `CAR_SPOTTING`, `MOTO_SPOTTING`, `SCENIC_SPOT`) nos modos `LIVE` (telemetria em tempo real) ou `LOCAL` (importação/registo manual), com suporte a múltiplas fotografias (até 5), vídeo e rascunhos locais (`DraftEntity`).
- **RF-06 — Telemetria de Percurso:** Armazenar coordenadas geográficas, nome do local, distância percorrida (`distance_km`), velocidade média (`avg_speed_kmh`), força G máxima (`max_g_force`), suavidade do piso (`road_smoothness`) e lista de pontos da rota (`route_points_json`), com abertura direta em navegação GPS externa (`geo:`).
- **RF-07 — Catalogação de Veículos (Pokédex + AI Scanner):** Registar marca (`vehicle_make`), modelo (`vehicle_model`), ano (`vehicle_year`) e raridade (`COMMON`, `RARE`, `EPIC`, `LEGENDARY`), com deteção assistida por Google ML Kit Image Labeling on-device e catálogo Pokédex (`POST /api/contents/identify`).
- **RF-08 — Descoberta e Feed Personalizado:** Listar conteúdos com filtros por categoria, texto e autor, ordenação (`recent`, `rating`, `views`, `interactions`) e feed personalizado baseado em interesses e utilizadores seguidos.

### 2.3 Interação Social, Garagens e Mensagens
- **RF-09 — Avaliações (0 a 5 Estrelas):** Permitir atribuir e atualizar avaliações inteiras de `0` a `5` estrelas por conteúdo, calculando média e distribuição.
- **RF-10 — Gostos e Comentários:** Permitir alternar gosto (*like*) e publicar/consultar comentários num conteúdo.
- **RF-11 — Coleções / Garagens Personalizadas:** Criar coleções personalizadas e adicionar ou remover conteúdos das mesmas.
- **RF-12 — Partilha Interna e Mensagens:** Partilhar conteúdos diretamente com outros utilizadores e trocar mensagens organizadas em caixa de entrada e conversas (*threads*).

### 2.4 Analítica e Notificações
- **RF-13 — Contabilização de Visualizações:** Registar visualizações individuais por conteúdo.
- **RF-14 — Dashboard do Utilizador:** Apresentar totais de conteúdos, visualizações, comentários, gostos, média global de avaliações, histograma exato de avaliações (`0` a `5` estrelas), quilómetros totais percorridos e contagem de veículos por raridade.
- **RF-15 — Notificações:** Gerar, listar e marcar como lidas notificações associadas a novos seguidores (`FOLLOW`), gostos (`LIKE`), comentários (`COMMENT`), avaliações (`RATE`), partilhas (`SHARE`), mensagens diretas (`MESSAGE`) e novos conteúdos de utilizadores seguidos (`NEW_CONTENT`).

---

## 3. Requisitos Não-Funcionais (RNF)

- **RNF-01 — Arquitetura em Microsserviços Isolados:** O backend é composto por 5 microsserviços independentes, cada um com a sua própria base de dados SQLite isolada, modelos Pydantic/SQLAlchemy próprios, *healthcheck* Docker nativo e API REST autónoma, sem partilha direta de tabelas.
- **RNF-02 — Arquitetura *Offline-First* (Cliente Android):** A aplicação Android mantém uma base de dados local Room (`ApexDexDatabase` v3) como fonte única de verdade (*Single Source of Truth*) para leitura imediata sem rede (conteúdos, perfis, garagens e notificações), rascunhos locais (`DraftEntity`) e fila de sincronização de publicações pendentes via `WorkManager` (`PendingUploadWorker`).
- **RNF-03 — Adaptabilidade à Conectividade e ao Dispositivo:** O sistema adapta dinamicamente (`DeviceAdaptationMonitor`) a taxa de amostragem de sensores GPS/acelerómetro (mesmo durante gravações ativas), a resolução de carregamento Coil e a compressão JPEG de imagens consoante o estado da rede (Wi-Fi vs. dados móveis vs. offline) e bateria (`< 20%` ou Modo Poupança).
- **RNF-04 — Degradação Graciosa (*Graceful Degradation*):**
  - No Gateway Nginx, falhas ou *timeouts* num microsserviço produzem respostas JSON estruturadas (`503 Service Unavailable`) sem comprometer os restantes serviços.
  - Nas comunicações inter-serviços (ex.: `analytics-service` ou `content-service`), a indisponibilidade de um serviço auxiliar resulta em respostas parciais sinalizadas (`degraded_services`) em vez de erros `500`.
  - Na app Android, a ausência de GPS/acelerómetro ou negação de permissões ativa modos alternativos (`LOCAL` / entrada manual) e o Dashboard calcula métricas a partir da cache Room caso o `analytics-service` esteja indisponível.
- **RNF-05 — Segurança e Privacidade:** Palavras-passe cifradas com *bcrypt*, autenticação *stateless* via JWT (`HS256`), pedidos de permissões perigosas apenas no ponto de uso com justificação (*rationale*) e ciclo de vida rigoroso de sensores.
- **RNF-06 — Experiência Visual Consistente:** Interface Kotlin + Jetpack Compose com identidade **Editorial Motorsport** (Instagram + Strava + Porsche Track Precision), Light Mode em branco puro (`#FFFFFF`) como padrão e suporte completo a Dark Mode OLED (`#090A0C`) persistido em `DataStore`.
- **RNF-07 — Portabilidade e Implantação Reproduzível:** Toda a infraestrutura backend é contentorizada com Docker e orquestrada via `docker-compose.yml` com *healthchecks* por serviço atrás de um único ponto de entrada (`http://localhost:8080`).

---

## 4. Mapa de Rastreabilidade (Requisito → Serviço / Módulo)

| Requisito | Microsserviço Backend | Módulo Android | Estado |
| :--- | :--- | :--- | :--- |
| RF-01, RF-02, RF-03, RF-04 | `user-service` (8001) | `feature/auth`, `feature/profile`, `feature/explore`, `data/repository/AuthRepository` & `UserRepository` | Concluído (100%) |
| RF-05, RF-06, RF-07, RF-08 | `content-service` (8002) | `feature/feed`, `feature/explore`, `feature/publish`, `core/hardware/*` (GPS, Acelerómetro, Câmara, ML Kit AI), `service/RoadTripRecordingService`, `data/repository/ContentRepository` | Concluído (100%) |
| RF-09, RF-10, RF-11, RF-12 | `social-service` (8003) | `feature/detail`, `feature/profile/CollectionDetailScreen`, `feature/social/MessagesScreen`, `ui/components/ShareToUserBottomSheet`, `data/repository/SocialRepository` | Concluído (100%) |
| RF-13, RF-14 | `analytics-service` (8004) | `feature/dashboard/DashboardScreen`, `feature/detail`, `data/repository/AnalyticsRepository` | Concluído (100%) |
| RF-15 | `notification-service` (8005) | `core/notifications/ApexDexNotificationManager`, `core/sync/NotificationPollWorker`, `feature/notifications/NotificationsScreen`, `data/repository/NotificationRepository` | Concluído (100%) |
| RNF-01, RNF-04, RNF-07 | `gateway` (Nginx 8080) + 5 contentores (`healthy`) | `core/network/*` (emulador + USB físico), fallbacks locais no `DashboardViewModel` e `PublishViewModel` | Concluído (100%) |
| RNF-02, RNF-03, RNF-05, RNF-06 | Autenticação JWT e Upload estático (`50MB`) | `core/database` (Room v3 + `DraftEntity`), `core/datastore`, `core/device` (`DeviceAdaptationMonitor`), `core/sync` (`WorkManager`), `ui/theme` (Editorial Motorsport Light/Dark OLED) | Concluído (100%) |
