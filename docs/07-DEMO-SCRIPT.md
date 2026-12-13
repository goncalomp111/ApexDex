# ApexDex — Guião de Vídeo de Demonstração (4–5 Minutos)

**Objetivo:** Demonstrar de forma fluida e técnica todos os requisitos funcionais e não-funcionais do ApexDex em funcionamento real (Backend Docker + Emulador Android).  
**Duração Alvo:** 4 minutos e 30 segundos (máximo 5 minutos).

---

## Preparação Antes de Gravar

1. Arrancar o backend e garantir os dados iniciais:
   ```bash
   cd backend && docker compose up -d && python3 ./seed.py
   ```
2. Abrir o Emulador Android (API 34/35) com a app **ApexDex** instalada e abrir o painel **Extended Controls → Location** do emulador para simular coordenadas GPS portuguesas (ex.: Serra da Estrela `40.3219, -7.6131`).
3. Ter um terminal visível num segundo monitor ou janela dividida para demonstrar o *Graceful Degradation* com `docker compose stop analytics-service`.

---

## Cronograma Minuto a Minuto

### [00:00 – 00:35] Introdução & Infraestrutura Distribuída
- **Terminal / Diagrama:** Mostrar `docker compose ps` com os 6 contentores ativos (`gateway` na porta `8080` + os 5 microsserviços em estado `(healthy)`) e referir brevemente o isolamento de bases de dados SQLite e documentação viva em `/docs`.
- **Narração-chave:** *"O ApexDex combina uma rede social de road trips com telemetria ao vivo e uma Pokédex de carros e motas, suportada por 5 microsserviços isolados atrás de um API Gateway Nginx."*

### [00:35 – 01:15] Boas-Vindas, Modo Visitante & Tema Claro/Escuro
- **App Android (`AuthScreen`):** Mostrar o ecrã editorial inicial com o logótipo **APEXDEX** e as 3 opções (*Iniciar Sessão*, *Criar Conta* e *Continuar como Visitante*).
- Tocar em **"Continuar como Visitante"**:
  - Mostrar o `FeedScreen` *edge-to-edge* ordenado por popularidade e o banner discreto de convite ao registo.
  - Tentar tocar em **"Para Ti"** para demonstrar o bloqueio elegante com convite a criar conta.

### [01:15 – 02:05] Login, Feed Personalizado, Mosaico Explorar & Perfis
- Iniciar sessão com o utilizador `diogo_gt` (`Password123!`).
- Mostrar a troca entre **"Para Ti"** e **"Explorar"**, filtros horizontais (`Road Trips`, `Carros`, `Motas`, `Miradouros`) e ordenação (`Melhor Rating`, `Mais Vistos`).
- Ir a **Explorar**: destacar o **Mosaico Fotográfico Assimétrico** estilo Instagram Explore, pesquisar `"Porsche"` nos Conteúdos e mudar para **Utilizadores**, pesquisar `"Douro"` (correspondência na bio de `sofia_riders`), abrir o perfil de `sofia_riders`, consultar **Seguidores / A Seguir** e alternar **Seguir / A Seguir**.
- No próprio **Perfil**, alternar entre **Light Mode** e **Dark Mode OLED** no topo e abrir rapidamente **"Editar Perfil"** (nome, biografia e interesses).

### [02:05 – 03:05] Hardware Real: Road Trip Ao Vivo, AI Car Scanner & Rascunhos
- Ir ao separador **Publicar**:
  1. **Road Trip Ao Vivo (`LIVE`):** Tocar em **"Iniciar Gravação"**, mostrar o pedido de permissão `ACCESS_FINE_LOCATION` no ponto de uso e a notificação persistente do `RoadTripRecordingService` (*ForegroundService*) na barra de estado. Simular movimento no painel GPS (ou sensores virtuais) para ver distância, velocidade e pico G atualizarem, terminar gravação e mostrar também o botão **"Limpar localização"** (`X`).
  2. **Pokédex Spotting + AI Scanner:** Selecionar `CAR_SPOTTING`, adicionar uma ou mais fotos (**"Foto"** / **"Fotos (até 5)"**) ou **"Vídeo"**, tocar em **"Identificar Veículo (IA)"** (Google ML Kit on-device + catálogo Pokédex) e **"Aplicar Dados"**, e mostrar a opção **"Guardar Rascunho"** (acessível no separador **Rascunhos** do Perfil) antes de publicar.

### [03:05 – 03:55] Social Completo, GPS, Garagens, Mensagens & Dashboard
- Abrir o detalhe de uma Road Trip ou Spotting (`ContentDetailScreen`):
  - Mostrar o carrossel multimédia, o botão **"Abrir no GPS / Navegar"** (`geo:`), atribuir rating **5 estrelas** (`0–5`), clicar em **Like** (persistido via `liked_by_me`) e escrever um comentário.
  - Tocar em **"Garagem"** (`ModalBottomSheet`), criar uma lista personalizada (ex.: *"Favoritos 2026"*) e guardar.
  - Mostrar a separação entre **Partilha Externa** (`Share`) e **Enviar por Mensagem** (ícone avião de papel -> `ShareToUserBottomSheet`) enviando para `sofia_riders`; abrir **Mensagens** (no topo do Feed) para mostrar **Nova Mensagem** e o mini-cartão clicável na conversa, e abrir **Notificações** (mostrando a notificação recebida e o cartão de ativação Android 13+).
- No **Perfil**, abrir **"Dashboard"**:
  - Destacar os 6 KPIs tabulares (incluindo **Gostos** e **Distância**), o **Histograma de Ratings (0–5 estrelas)** animado, o progresso da Pokédex por raridade e as **Garagens/Coleções**.

### [03:55 – 04:35] Offline-First, Modo Eco & Graceful Degradation
- **Teste Offline:** Ativar **Modo Avião**. Mostrar o `OfflineBanner`, publicar um Spotting rápido — mostrar *"Guardado offline — será publicado automaticamente quando houver ligação"*. Desligar o Modo Avião para o `PendingUploadWorker` (`WorkManager`) sincronizar.
- **Teste Graceful Degradation (Backend):** No terminal, executar `docker compose stop analytics-service`. Abrir o **Dashboard Analítico** e mostrar que o ecrã continua operacional com o aviso *"Estatísticas em modo local (serviço analítico indisponível)"* calculado a partir da cache Room. Reiniciar o contentor (`docker compose start analytics-service`) e encerrar o vídeo.
