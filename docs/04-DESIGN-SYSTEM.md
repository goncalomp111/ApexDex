# ApexDex — Design System (Editorial Motorsport — Porcelain & Midnight)

## 1. Filosofia Visual

A identidade visual do ApexDex adota uma estética **editorial de automobilismo e viagens** de alto contraste, inspirada em revistas automóveis modernas, **Strava** (telemetria integrada) e **Porsche Track Precision** (tipografia técnica e números tabulares):

- **Superfícies Planas e Nítidas:** Zero gradientes lilases/roxos e zero sombras pesadas; hierarquia construída por espaço negativo, contraste tonal e divisórias finas (`0.5.dp`).
- **Zero Emojis na Interface:** Toda a iconografia utiliza exclusivamente vetores Material Icons (`Icons.Outlined.*` / `Icons.Rounded.*`) com `contentDescription` semântico e alinhamento vertical rigoroso.
- **Tema Padrão:** Light Mode em **Porcelain (`#F3F4F2`)** com superfícies/cartões brancos puros (`#FFFFFF`) e texto **Midnight (`#111820`)**.
- **Suporte Completo:** Dark Mode **Midnight (`#111820`)** com superfícies `#1A222D` / `#222C3A`, alternável no topo do `ProfileScreen` e persistido em `DataStore` (`LIGHT`, `DARK`, `SYSTEM`).

---

## 2. Tokens de Cores

### 2.1 Light Mode (Padrão — Porcelain & Midnight)

| Token Semântico | Código Hex | Utilização |
| :--- | :--- | :--- |
| `BackgroundPrimary` | `#F3F4F2` | **Porcelain** — fundo principal editorial |
| `SurfaceCard` | `#FFFFFF` | Cartões de publicação, barras e superfícies principais |
| `SurfaceSecondary` | `#EAECE9` | Cinza muito suave para faixas de telemetria e placeholders sem foto |
| `TextPrimary` | `#111820` | **Midnight** — títulos, valores de telemetria e texto principal |
| `TextSecondary` | `#5A6470` | Metadados, timestamps, legendas e labels técnicos |
| `BorderSubtle` | `#DFE2DD` | Divisórias finas (`0.5.dp`) e contornos subtis |
| `AccentPrimary` | `#075DB8` | **Apex Blue** — cor primária única para ações, separadores ativos e links |
| `AccentTelemetry` | `#E87532` | **Performance Orange** — indicadores de telemetria, pico G, estrelas e destaques ativos |
| `StatusSuccess` | `#16A34A` | Estado sincronizado, confirmação de ações |
| `StatusWarning` | `#E87532` | Avisos de rede/bateria e destaques de avaliação |
| `StatusError` | `#DC2626` | Erros de validação ou falha de ligação |

### 2.2 Dark Mode (Midnight Editorial)

| Token Semântico | Código Hex | Utilização |
| :--- | :--- | :--- |
| `BackgroundPrimary` | `#111820` | **Midnight** — fundo principal |
| `SurfaceCard` | `#1A222D` | Cartões e superfícies elevadas |
| `SurfaceSecondary` | `#222C3A` | Superfícies secundárias e faixas de telemetria |
| `TextPrimary` | `#F3F4F2` | Texto principal Porcelain |
| `TextSecondary` | `#9BA6B2` | Metadados e legendas |
| `BorderSubtle` | `#2B3645` | Divisórias finas (`0.5.dp`) |
| `AccentPrimary` | `#3B8CE5` | **Apex Blue** ajustado para contraste em Midnight |
| `AccentTelemetry` | `#F0884A` | **Performance Orange** ajustado para contraste em Midnight |

### 2.3 Indicadores de Raridade (Pokédex — Atribuição Exclusivamente Automática)

A raridade **não** é escolhida manualmente pelo utilizador e **nunca** aparece no cabeçalho dos posts ou em Rotas/Spots. É atribuída automaticamente pelo AI Scanner / backend (`POST /contents/identify`) apenas em `CAR_SPOTTING` e `MOTO_SPOTTING`, surgindo como etiqueta discreta na ficha técnica do veículo:

| Raridade | Cor Light | Cor Dark |
| :--- | :--- | :--- |
| `COMMON` | `#5A6470` (Ardósia neutra) | `#9BA6B2` |
| `RARE` | `#075DB8` (Apex Blue) | `#3B8CE5` |
| `EPIC` | `#B45309` (Âmbar Campeonato) | `#F59E0B` |
| `LEGENDARY` | `#E87532` (Performance Orange) | `#F0884A` |

---

## 3. Tipografia Editorial & Números Tabulares (`Type.kt`)

- **Display / Logótipo (`displaySmall`):** `30.sp`, `FontWeight.Bold`, *tracking* `-0.6.sp` (logótipo **APEXDEX** em `FontWeight.Black` com `letterSpacing = 3.sp`).
- **Headline (`headlineMedium`):** `22.sp`, `FontWeight.Bold`, *tracking* `-0.3.sp`.
- **Title (`titleMedium` / `titleSmall`):** `16.sp` / `14.sp`, `FontWeight.SemiBold`.
- **Body (`bodyMedium` / `bodySmall`):** `14.sp` / `13.sp`, `FontWeight.Normal`.
- **Labels Técnicos em Maiúsculas (`labelSmall` / `labelMedium`):** `10.sp` (`letterSpacing = 0.8.sp`) e `12.sp` (`letterSpacing = 0.4.sp`).
- **Números Tabulares (`fontFeatureSettings = "tnum"`):** Aplicado em `TabularMetricStyle`, `TelemetryValueStyle` (`14.sp`, Bold) e `KpiValueStyle` (`20.sp`, Bold) para que metros, quilómetros, velocidades, forças G, ratings e contadores tenham largura fixa sem oscilações visuais.

---

## 4. Formas Editoriais (`Shape.kt`) — Zero Caixas Aninhadas

- **Escala de Espaçamento:** `4, 8, 12, 16, 24, 32.dp`.
- **Raio dos Cantos (`ApexDexShapes`):**
  - `extraSmall`: `6.dp` (barras de histograma `4.dp`)
  - `small`: `8.dp` (etiquetas de categoria e chips de filtro)
  - `medium`: `12.dp` (fotografias, botões e campos `OutlinedTextField`)
  - `large`: `16.dp` (cartões editoriais e painéis)
  - `extraLarge`: `20.dp` (*bottom sheets* e diálogos)
- **Exceções Circulares (`CircleShape`):** Apenas avatares de iniciais (`32.dp`, `36.dp`, `44.dp`, `76.dp`) e pontos indicadores de estado/raridade (`6.dp`–`8.dp`).
- **Elevação & Contentores Planos:** `tonalElevation = 0.dp` em barras e ecrãs; secções inteiras, listas de utilizadores, rascunhos, KPIs e abas de navegação usam superfícies planas separadas por espaço negativo e `HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)`. Bordas ficam reservadas a inputs (`OutlinedTextField`), botões principais, chips compactos e grelha de especificações.
- **Legibilidade em `360dp` (Copy Minimalista):** Categorias curtas (**Rotas**, **Carros**, **Motas**, **Spots**), ordenação transparente e idêntica no Feed e Explorar (**Mais recentes**, **Melhor classificação**, **Mais interações**, **Mais vistos**) e botões concisos (**Editar**, **Dashboard**, **Rascunho**, **Publicar**) garantem zero truncamento.

---

## 5. Componentes Base Implementados (`com.apexdex.app.ui.components`)

1. **`ContentCard` (3:4 Edge-to-Edge & Menu `...`):** Superfície branca (`#FFFFFF`) sobre fundo Porcelain (`#F3F4F2`) — ou `#1A222D` sobre Midnight (`#111820`). Apresenta cabeçalho compacto (`32.dp`, localização, data e menu **3 pontinhos `MoreVert`** -> `PostOptionsBottomSheet` com Editar/Apagar para autor, Partilha Externa, Copiar Link/Detalhes e Ver Perfil), fotografia dominante **`3:4` edge-to-edge** (ou drawable padrão dedicado por categoria `default_road_trip`, `default_car_spotting`, `default_moto_spotting`, `default_scenic_spot` quando sem foto), barra de interações **imediatamente abaixo da imagem** (**Gosto**, **Comentar**, **Enviar por mensagem** à esquerda; **Média de Avaliação** + **Guardar `Bookmark`** à direita da classificação) e legenda/ficha técnica/telemetria por baixo.
2. **`ContentMediaGallery` & `CategoryDefaults`:** Carrossel horizontal `HorizontalPager` em proporção `3:4` edge-to-edge com etiqueta discreta da categoria, indicador `1/N`, reprodução de vídeo (`VideoView` + `MediaController` respeitando exatamente o modo `#fit=crop` ou `#fit=fit` escolhido no enquadrador sobre fundo Midnight `#111820`) e mapeamento único de drawables padrão substituíveis por JPG/PNG em `res/drawable/`.
3. **`MediaFramingDialog` (`PhotoFramingDialog` & `VideoFramingDialog`) + Selo Técnico na Foto:** Enquadrador interativo de ecrã inteiro em Midnight `#111820` com moldura fixa `3:4` (`12.dp`) e linhas guia da regra dos terços; para fotos oferece *pinch-to-zoom* (`1x..3.5x`), arrasto, alternância **Preencher 3:4 (`Crop`)** vs. **Ajustar inteiro (`Fit`)** e **Rodar 90°** com recorte JPEG real (`1080x1440`); para vídeos oferece pré-visualização `3:4` em loop silencioso com **Preencher 3:4** vs. **Vídeo inteiro**. No `PublishScreen`, o interruptor opcional **"Incluir selo técnico na foto"** renderiza uma barra gradiente subtil na base da foto `3:4` com risco *Performance Orange* (`#E87532`), telemetria tabular (`50,4 km · 86 km/h · 0,84 G` ou `Marca Modelo · Ano`) e assinatura `APEXDEX`.
3. **`PostOptionsBottomSheet` & `ShareToUserBottomSheet`:** Folhas modais reutilizáveis que separam opções de gestão/partilha externa/cópia do post (menu `...`) do envio interno por mensagem direta (avião de papel).
4. **Mapa Geográfico Real (`osmdroid`), Navegação por Waypoints & GPX (`RouteMapAndGpx.kt`, `ContentDetailScreen`):** TopBar limpa sem botão de partilha redundante; menu `...` no cabeçalho do post; galeria `3:4` edge-to-edge; mapa geográfico interativo real OpenStreetMap (`MapView` OSMdroid `4:3`, `12.dp`) com polilinha em *Apex Blue* (`#075DB8`), marcadores **Partida** e **Chegada**, zoom automático à *bounding box*, e botões **"Seguir Rota no GPS"** (Google Maps waypoints) + **"GPX"**; painel de telemetria 2 colunas (`m`/`km`, *Pico G* em *Performance Orange*), `Snackbar` fixo na base para avisos de Visitante e comentários naturais (`32.dp`).
6. **`PublishScreen` (Criação/Edição, Enquadramento 3:4 & Selo Técnico):** Alternador **Ao Vivo** / **Dados Locais** (oculto em modo edição `publish/edit/{contentId}`), seletor de categoria com **4 botões só-ícones** sem texto, pré-visualização dominante **`3:4`** com botão **"Enquadrar 3:4"** (abertura automática após captura/seleção de foto ou vídeo e reabertura nas miniaturas), interruptor discreto **"Incluir selo técnico na foto"** com prévia ao vivo, fluxo adaptado por categoria e pré-visualização compacta do Feed.
7. **Perfil Estilo Instagram/TikTok, Dashboard ao Vivo & Garagem Digital (`ProfileScreen`, `DashboardScreen`):** Pull-to-refresh e recarregamento automático ao entrar no ecrã; secção **Dashboard Analítico** ao vivo diretamente no perfil (KPIs + histograma 1–5 estrelas em vetores, com *fallback* offline); banner de **imagem de capa** (`136.dp`) editável atrás/acima do avatar circular (`76.dp`), estatísticas simétricas (**Publicações**, **Seguidores**, **A Seguir**), **Garagem Digital** destacada em cartões panorâmicos (`16:10`) com capas fotográficas reais, filtro de categorias **só-ícones** multi-seleção e **grelha de 3 colunas (`3:4`)** com mini-indicador vetorial de categoria, além da aba **Rascunhos**.
7. **`SkeletonPostPlaceholder`:** Placeholders com animação pulsante neutra (sem lilás) apresentados no `FeedScreen` enquanto os dados carregam com lista vazia.
8. **`CategoryFilterRow` (Sem "Todos" + Modo Só-Ícones):** No **Feed**, exibe 4 chips **ícone + nome** (`Rotas`, `Carros`, `Motas`, `Spots`) sem chip `"Todos"` (nenhum selecionado = todas as categorias). No **Explorar** e no **Perfil**, usa `iconsOnly = true` (4 botões só-ícones com seleção múltipla).
9. **`RarityBadge` & `InitialsAvatar`:** Indicador técnico discreto de raridade (apenas na ficha técnica de veículos identificados) e avatar tipográfico de iniciais.
10. **`StarRatingBar` & Avaliação no Detalhe:** No Feed mostra-se apenas a média compacta junto ao botão Guardar; no `ContentDetailScreen`, 5 estrelas interativas (`44.dp`) com atualização otimista e `Snackbar`.
11. **`OfflineBanner` & `EmptyOrErrorState`:** Avisos adaptativos de rede/bateria/degradação (`10.dp`) e estados vazios recuperáveis (incluindo convite para o Explorar quando o separador "Para Ti" não tem seguidos).
12. **`ExploreScreen` (Filtros Só-Ícones + Pressão Longa + `Tune` + Grelha 2 Colunas `3:4`):** Barra de pesquisa no topo, separadores **Conteúdos** / **Utilizadores** + ordenação, linha única de filtros **só-ícones** onde toque curto alterna seleção múltipla e **pressão longa (`Long Press` com feedback háptico)** ou o botão `Icons.Rounded.Tune` abre o `ModalBottomSheet` de filtros avançados (distância, vel. média, pico G, rating, suavidade do piso **Suave / Moderado / Irregular**, localização, raridade, ano), com pontos indicadores `6.dp` em *Performance Orange* e botão *"Limpar filtros"*.
13. **Barra Inferior Compacta Só-Ícones (`AppNavGraph.kt`) & Pull-to-Refresh (`FeedScreen.kt`):** Barra inferior fina (`52.dp` + `NavigationBarDefaults.windowInsets`) apenas com 4 ícones (`27.dp`, sem rótulos de texto). Tocar novamente no ícone **Feed** faz scroll animado ao topo (`animateScrollToItem(0)`) ou dispara refresh (`PullToRefreshBox`) quando já no topo.
14. **Folhas Modais Arquitetónicas (`ModalBottomSheet`):** Usadas no `FeedScreen` (Comentários rápidos, Listas e Menu `...`), `ExploreScreen` (Filtros Avançados contextuais), `ProfileScreen` (Editar Perfil + Imagem de Capa, listas de Seguidores / A Seguir), `ContentDetailScreen` (Menu `...` com GPX e Guardar na Garagem) e `MessagesScreen` (Nova Mensagem pesquisável).
