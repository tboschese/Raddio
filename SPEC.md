# Raddio — Especificação de implementação Android

**Versão:** 1.2 · 11/12/2026  
**Complemento:** [PRD.md](PRD.md)  
**Artefato de referência:** `prototype/` (HTML/CSS/JS navegável, sem dependências ou backend).

Este documento é um contrato para a implementação posterior no Cursor. O protótipo é referência visual/de interação, **não** uma decisão de empacotar o produto final em WebView. A arquitetura abaixo é recomendada, não um código já implementado nesta entrega.

## 1. Instrução de partida para o agente de implementação

1. Leia PRD.md e este SPEC.md integralmente antes de criar código.
2. Abra `prototype/preview.html` para experimentar o Raddio no formato de celular. Em Descobrir, toque em Ouvir seleção, filtre Jazz e abra o globo. Confirme que a mesma rádio continua tocando.
3. Preserve o posicionamento visual, a hierarquia e os microfluxos; não substitua por Material Design genérico. Ajustes de ergonomia e acessibilidade do Android são desejáveis.
4. Implemente o aplicativo nativo Android por etapas verticais, prioritariamente funcionamento real (catálogo → escolha → áudio → favoritar), depois exploração e robustez.
5. Proponha ou registre qualquer desvio explícito do PRD, não adicione login, backend, paywall, anúncio, analytics SDK nem recursos fora da prioridade.
6. Não confunda a base congelada do protótipo com uma integração atualizada. Nenhuma indicação falsa de reprodução, disponibilidade, ranking ou música atual.

## 2. Arquitetura recomendada

### 2.1 Stack

- Kotlin, Android Studio/Gradle, Jetpack Compose com Material 3 como base de componentes (tema customizado Raddio).
- Navigation Compose para navegação e ViewModels por superfície; coroutines/Flow/StateFlow para estado.
- AndroidX Media3 (ExoPlayer, módulo HLS se necessário, MediaSessionService) para streams e controles do sistema.
- Room para favoritas, últimas escutas, metadados e cache indexado; DataStore para preferências simples, último identificador, volume e temporizador conforme necessário.
- Cliente HTTP (OkHttp ou equivalente) e serialização JSON tipada; injeção de dependência simples por composição/DI manual inicialmente. Hilt apenas se justificar.
- Kotlin/Compose Canvas para o mapa vetorial local e as artes geométricas das estações. O mapa funciona com os contornos incluídos no pacote e dispensa localização do aparelho.
- Gradle com version catalog e versões estáveis compatíveis verificadas na documentação no momento da implementação. Sem credenciais incorporadas. Build de debug e release assináveis independentemente.
- Proposta de compatibilidade inicial: Android 8.0/API 26 ou superior; avaliar contribuição de aparelhos antigos e target SDK exigido pela Play Store à data de publicação.

Não é necessário servidor próprio, banco remotos, autenticação, SDKs de publicidade, processamento de áudio no backend, CDN própria ou serviço de IA.

### 2.2 Componentes e responsabilidades

```text
app/
  core/model/           Station, Country, Genre, Filters, CatalogSource, PlayerState
  core/network/         RadioBrowserClient, MirrorProvider, DTOs, parsers
  core/database/        Room entities, DAOs, migrations
  core/design/          RaddioTheme, tokens, artes de estação, componentes reutilizáveis
  core/util/            normalização, URL safety, relógio/testabilidade
  data/catalog/         CatalogRepository, SearchRepository, CachePolicy
  data/library/         FavoritesRepository, RecentsRepository, PreferencesRepository
  feature/discover/     DiscoverScreen, DiscoverViewModel
  feature/genres/       GenresScreen, GenreRankScreen, filters
  feature/map/          AtlasScreen, CountryMap, CountryResults
  feature/search/       SearchScreen, SearchViewModel
  feature/library/      FavoritesScreen, RecentsScreen
  feature/player/       MiniPlayer, NowPlayingSheet, PlaybackController
  feature/about/        AboutSheet, informações de privacidade
  playback/            RadioPlaybackService, MediaSession, stream/error mapping
  assets/              mapa/geometrias, dados de contingência (se usados)
```

A estrutura pode ser separada em módulos Gradle se o tamanho justificar. Na primeira versão, uma única aplicação com pacotes bem definidos é suficiente.

**Fonte de verdade:** o repositório local (Room) controla biblioteca; o serviço controla sessão de áudio real; ViewModels controlam seleção/filtros; UI é declarativa e nunca instancia players por tela.

```mermaid
flowchart LR
  UI[Compose: Home / Mapa / Estilos / Biblioteca] --> VM[ViewModels / StateFlow]
  VM --> Repo[Catalog e Library Repositories]
  Repo --> DB[(Room + DataStore)]
  Repo --> RB[Radio Browser API HTTPS]
  VM --> PC[MediaController]
  PC --> PS[MediaSessionService + ExoPlayer]
  PS --> STREAM[Stream direto da emissora]
  PS --> PC
  PC --> VM
```

## 3. Identidade e componentes

A referência é a primeira direção visual do Raddio. **Descobrir** combina fundo escuro, tipografia de peso forte, o painel violeta **Sons sem fronteiras.**, a marca inclinada e os cartões coloridos de estilos. O globo é um atalho de navegação. Nomes e artes das estações abrem detalhes, enquanto play e coração executam ações independentes.

### 3.1 Cores, tipografia e recursos

| Elemento | Valor | Aplicação |
| --- | --- | --- |
| Fundo | `#101112` | Telas e cabeçalho |
| Superfície | `#191A1C` | Painéis e seletores |
| Divisória | `#2C2D30` | Separação entre grupos |
| Texto principal | `#F4F3EA` | Nomes e títulos em fundo escuro |
| Texto secundário | `#A1A1A2` | País, estilo e data |
| Verde-lima | `#C9FA52` | Marca, seleção, favorita e controles ativos |
| Painel editorial | `#BA9AEC` | Destaque com o globo violeta |
| Tinta do painel | `#17121E` | Título e texto sobre violeta |

Usar a arte `prototype/assets/globe.webp` e a marca `prototype/icon.svg`. O título do destaque tem duas linhas e a segunda é itálica. As capas das emissoras combinam iniciais e padrões determinísticos. A posição no ranking e os rótulos editoriais usam monoespaçada. Os pares de cores, os padrões e os espaçamentos de referência estão em `prototype/app.js` e `prototype/styles.css`.

As áreas de toque medem pelo menos 48 × 48 dp e permanecem independentes. A superfície tocável do play pode exceder o círculo desenhado. Usar sp para texto e dp para dimensões. Permitir quebra de nomes, aumento da fonte, conteúdo rolável, navegação inferior fora do teclado e margem para o mini-player.

### 3.2 Componentes e contratos

| Componente | Comportamento |
| --- | --- |
| Cabeçalho e abas | Marca à esquerda, busca à direita e quatro destinos com texto e ícone no celular. Descobrir, Mapa, Estilos e Favoritas preservam o estado ao alternar. |
| Destaque editorial | **Ouvir seleção** inicia a estação identificada pela curadoria. O controle oferece Cancelar durante a conexão, Pausar durante a reprodução e Tentar de novo em falha. A área do globo com o botão Mapa abre o atlas. |
| Cartões de estilo | Faixa horizontal no início e grade completa em Estilos. Cada cartão contém nome, contagem e padrão geométrico. O estado selecionado tem contorno, check e semântica acessível. |
| Ranking | Até sete rádios no início. Um cartão filtra a lista e o segundo toque no mesmo cartão limpa a seleção. Ver todos carrega Estilos conservando o filtro. Na tela completa, país, gênero e ordenação se combinam. |
| Linha de estação | Posição nos rankings por cliques ou votos, capa, nome, metadados, ação de áudio e favorita. O nome e a capa compartilham um alvo que abre detalhes. Ordenação alfabética dispensa número de posição. |
| Mapa | Contornos vetoriais com o país selecionado em verde-lima e nome por escrito. A busca de país inclui microestados e territórios. Há zoom, restauração e filtro por gênero. |
| Favoritas | Salvas e Recentes. Remover em Salvas oferece Desfazer e reposiciona o foco. O estado do coração se mantém consistente nas listas, no mini-player e no player. |
| Mini-player | Nome, arte, estado, expansão, play/pausa e coração acima das abas. Preserva a estação audível ao navegar. |
| Player ampliado | Arte central, estado real de conexão, nome, identificação, play e favorita visíveis. A fila determina Próxima e Aleatória. Volume, temporizador e dados técnicos aparecem abaixo. |
| Busca e estados vazios | Campo rotulado, sugestões, limpar e resultado por nome, país ou estilo. Oferecer ação contextual quando a consulta ou a coleção estiver vazia. |
| Sobre | Origem e data do catálogo, armazenamento das favoritas e programação das emissoras. |

### 3.3 Acessibilidade e uso com uma mão

Usar um nó de semântica por controle. No Compose, anunciar o cartão de estilo com nome, quantidade e estado selecionado. Informar o estado do coração, a estação associada a cada play e a aba ativa. Anunciar o resultado ao filtrar. A lista textual de países é a alternativa acessível às áreas pequenas do mapa.

Ao abrir um painel, mover o foco para o painel e mantê-lo ali. Fechar com o controle explícito ou com Voltar restaura o foco no acionador, ou no item restante mais próximo se ele tiver sido removido. Validar fontes a 100% e 200%, contraste de texto normal de pelo menos 4,5:1 e controles com forma, texto ou estado semântico além da cor.

## 4. Navegação e contratos de estado

| Superfície | Estado que deve preservar |
| --- | --- |
| Descobrir | Gênero selecionado, posição da lista e rádio da seleção editorial. A navegação preserva a sessão de áudio. |
| Mapa | País, gênero, ordenação, zoom e origem da rolagem. |
| Estilos | Gênero, país, ordenação e posição na lista. |
| Buscar | Termo, resultados e destino de retorno. |
| Favoritas | Aba Salvas ou Recentes e posição. |
| Sessão de áudio | Estação ativa, fila de origem, estado, volume e temporizador compartilhados por todas as telas. |

- A seleção editorial usa identidades estáveis de estação. Caso uma rádio deixe de estar disponível na curadoria, resolver a entrada para uma estação válida. Apresentar os nomes dos países em pt-BR.
- Ouvir seleção captura a fila editorial. O play de uma linha captura os resultados da lista que originou a ação. A troca de tela ou de filtro preserva a sessão audível.
- Alterar filtro recalcula apenas a consulta correspondente. Entrar e voltar a uma aba restaura sua escolha. **Ver todos** parte do filtro rápido atual.
- Voltar fecha primeiro o painel, depois retorna à tela anterior. Navegação, abertura do player e escolha de país preservam o áudio.
- Se o serviço estiver ativo, seu estado prevalece ao recriar a interface. Uma abertura com apenas a última estação salva começa pausada.
- Usar `LazyColumn` com chaves estáveis e paginação para a lista. Preservar a visibilidade dos controles acima da navegação em todos os tamanhos de texto.

## 5. Modelos de domínio / persistência

Modelos conceituais Kotlin (nomes adaptáveis; tipos nullable onde a fonte pode não informar):

```kotlin
data class Station(
    val id: String,                // UUID Radio Browser; fallback estável local
    val source: StationSource,     // RADIO_BROWSER ou SNAPSHOT
    val name: String,
    val streamUrl: String,
    val resolvedUrl: String?,
    val homepage: String?,
    val faviconUrl: String?,
    val countryCode: String?,
    val region: String?,
    val rawTags: Set<String>,
    val genreKeys: Set<GenreKey>,
    val languages: Set<String>,
    val codec: String?,
    val bitrateKbps: Int?,
    val hls: Boolean?,
    val lastCheckOk: Boolean?,
    val lastCheckedAt: Instant?,
    val votes: Long?,
    val clicks24h: Long?,
    val clickTrend: Long?,
    val fetchedAt: Instant?,
    val isStale: Boolean
)

data class StationFilters(
    val query: String = "",
    val countryCode: String? = null,
    val genre: GenreKey? = null,
    val sort: Sort = Sort.CLICKS,
    val minBitrateKbps: Int? = null, // P1
    val language: String? = null    // P1
)

enum class Sort { CLICKS, VOTES, NAME }

data class CatalogResult(
    val stations: List<Station>,
    val source: CatalogSource, // LIVE, CACHE, SNAPSHOT
    val updatedAt: Instant?,
    val nextPage: String?,
    val loadState: LoadState
)
```

### Room

| Tabela | Campos principais / regra |
| --- | --- |
| stations | `stationId` PK, metadados tipados, `fetchedAt`, última URL resolvida segura. Índices por país, nome normalizado, popularidade, origem. |
| station_genres | chave composta (stationId, genre), índice genre. Não classificar desconhecido automaticamente. |
| query_cache | chave canônica dos filtros + ordem + página; resultado/ordem e fetchedAt, metadados de paginação. |
| favorites | `stationId` PK, `addedAt`, snapshot mínimo (nome, país, URL segura, codec e estilo disponível) para mostrar mesmo que a estação não esteja no cache. |
| recents | `stationId` PK ou unique; `lastPlayedAt`, informação mínima. Limite inicial 60 últimas estações; atualização ao ouvir novamente. |
| country_cache | countryCode PK, contagem da API/estimativa de cache marcada, updatedAt. |

Separar dados pessoais locais (favoritas/recents) do cache descartável. Limpar cache jamais remove coleção ou histórico. Migrations testadas; não usar fallback de migração destrutiva no banco de favoritas.

**Identidade:** priorizar stationuuid entregado pela API. Para snapshot sem UUID, gerar `snapshot:sha256(countryCode|URL normalizada)`. Ao localizar correspondente no catálogo ao vivo, conciliar por UUID/URL segura e país, preservando favorita e histórico. Não juntar emissoras distintas apenas porque o nome coincide. Redirecionamentos e URLs alternativas podem ser armazenados sem mutar identidade.

**Preferências (DataStore):** volume (0–1 ou volume de mídia do aparelho, decidir um controle consistente), idioma, última estação, ordem/filtros opcionais, restore do timer, opt-in futuro. Nenhum e-mail, conta, identificador publicitário ou fingerprint.

## 6. Catálogo online e resiliência

### 6.1 Fonte

Radio Browser: API comunitária gratuita sem garantia de disponibilidade. Consultar [documentação oficial](https://docs.radio-browser.info/) para os endpoints e servidor, sem prometer SLA.

- Descobrir mirrors com DNS `all.api.radio-browser.info` e resolução reversa dos endereços quando viável. Se o cliente não puder resolver dessa forma, usar o endpoint documentado `/json/servers` partindo de mirror conhecido. Manter lista HTTPS validada e rotacionar em falha; não enviar requests indiscriminadamente para todos os hosts.
- Header descritivo `User-Agent: Raddio/<appVersion>`; respostas JSON. Sem chaves, autenticação ou dispositivo/usuário no header.
- Timeout de catálogo proposto: conexão 4–5 s, resposta 8–10 s, 1 failover em erros transitórios; backoff com jitter ao falhar. Respeitar 429/Retry-After.
- Rede só a partir do repositório, cancelar buscas obsoletas, concorrência limitada, sem atualizar a cada recomposição UI.

Exemplos de consulta (host ilustrativo documentado; validar mirror ativo em execução):

```http
GET https://de1.api.radio-browser.info/json/stations/search?hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=40&offset=0
GET https://de1.api.radio-browser.info/json/stations/search?tag=jazz&countrycode=BR&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=40&offset=0
GET https://de1.api.radio-browser.info/json/stations/search?name=groove%20salad&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=40&offset=0
GET https://de1.api.radio-browser.info/json/countrycodes?hidebroken=true
```

Use query builder/encoding, não concatenar entradas do usuário. Parâmetros `order=votes`, `reverse=true` para votos; `order=name`, `reverse=false` para A–Z. A API também aceita `bitrateMin`, `language`, `tagExact` e `tagList`; o último exige **todos** os tags, não OR.

### 6.2 Mapeamento DTO → domínio

| Radio Browser | Raddio |
| --- | --- |
| stationuuid | id |
| name | name (trim, preservar idioma original) |
| url / url_resolved | streamUrl / resolvedUrl; preferir URL resolvida válida HTTPS |
| countrycode / state | countryCode / region; ISO-3166-1 alpha-2 quando disponível |
| tags / languagecodes | rawTags / languages; separar CSV, normalizar |
| codec / bitrate / hls | codec / bitrate esperado em kbps / HLS; 0 ou ausente = desconhecido. Conferir unidade com amostras da API (documentação do filtro usa kbps). |
| lastcheckok / lastchecktime_iso8601 | status de verificação do diretório e data; não prova de reprodução no aparelho |
| clickcount | cliques registrados nas 24 h anteriores à coleta |
| votes | votos acumulados informados pelo servidor |
| clicktrend | variação de cliques; opcional |

Dados comunitários podem estar errados. Descartar registros sem nome ou URL segura utilizável; códigos de país desconhecidos não quebram a tela. Validação de campos não deve derrubar a página inteira por um registro inválido. Não confiar em URL/favicon ou tags como código; validar tamanho e formato.

### 6.3 Ranking e gêneros

Taxonomia inicial e aliases, com correspondência por token/tag normalizado; exemplos (expansível):

| Chave | Rótulo | Tags indicativas |
| --- | --- | --- |
| pop | Pop | pop, top-40, pop-music, hits |
| rock | Rock | rock, classic-rock, hard-rock, alternative-rock, metal |
| electronic | Eletrônica | electronic, dance, house, techno, trance, edm |
| jazz | Jazz | jazz, smooth-jazz, bebop, swing |
| brazil | Brasileira | mpb, bossa-nova, samba, sertanejo, forro, pagode, axe |
| classical | Clássica | classical, classical-music, opera, baroque, orchestral |
| hiphop | Hip-hop | hip-hop, rap, trap |
| soul | Soul e R&B | soul, rnb, r&b, funk, motown |
| indie | Indie | indie, alternative, shoegaze |
| ambient | Ambient | ambient, chillout, lounge, downtempo |
| retro | Anos 80/90 | 80s, 90s, 1980s, 1990s |
| reggae | Reggae | reggae, dub, ska, dancehall |

Normalizar case/acentos e separadores; mapear tags de forma não destrutiva. Gênero Brasileira é estilo, não país automaticamente. Estações podem pertencer a múltiplos gêneros. “Rádio” ou “Estilo não informado” quando sem classificação.

- Popularidade global/de gênero/país usa `clickcount desc`; desempate por `votes desc`, nome, id.
- Votos: `votes desc`, cliques, nome/id; nome A–Z com Collator do locale pt-BR, sem alterar o nome exibido.
- Para aliases OR, fazer buscas limitadas por tag principal e aliases relevantes; combinar/deduplicar resultados por id, aplicar filtro de país AND, ordenar de forma consistente. Respeitar orçamento de requests (ex. 2–3 aliases ativos por fase; usar cache indexado para os demais); não dizer que uma lista parcial é um ranking exaustivo.
- Página inicial 40 resultados, carregar mais via offset/paging; preservar o scroll, deduplicar páginas caso classificação mude, não disparar chamadas sem limite.
- Fonte/data no ranking: “Cliques nas últimas 24 h do catálogo · atualizado hh:mm/dd-mm”. Snapshot: “Ranking do catálogo de dd/mm/aaaa”. Nunca chamar cliques de pessoas ouvindo simultaneamente.

### 6.4 Busca e filtros

- Sem query: sugestões locais de estilos/países e descobertas.
- Debounce 300 ms; 2 caracteres para consulta remota, cancelar a anterior quando mudar parâmetros.
- Buscar nome online e cruzar com busca local (nome, país, estilo, região). Reconhecer alias/nome de país e gênero conhecidos e transformá-los em chips filtráveis. Quando houver termos restantes, usar termo no filtro de nome. Exemplo: “jazz Brasil” → gênero Jazz + país BR.
- País e estilo combinam em AND; ordenação independe. Não misturar resultados de filtros distintos.
- Estados: inicial, carregando, dados, sem dados, offline com dados, erro sem dados. “Nenhuma estação encontrada” é diferente de “Não foi possível atualizar”.
- Se a API retornar vazio de forma válida, mostrar vazio; se falhar, usar cache/snapshot quando apropriado e identificar fonte.

### 6.5 Cache

Estratégia stale-while-revalidate:
1. Primeiro frame utiliza cache local/snapshot com etiqueta da última origem.
2. Consulta API se cache ausente/expirado ou usuário solicitar refresh.
3. Substitui resultados da **mesma chave de consulta** com transação, preserva favoritas e histórico.
4. Em erro, mantém cache e informa “Não foi possível atualizar · mostrando catálogo de ...”.
5. Páginas não consultadas podem ser respondidas por fallback local quando existirem; deixar claro o recorte.

TTL inicial sugerido: ranking e busca 15 min; países/tags 24 h; metadados de estações 7 dias. Limite LRU proporcional (por exemplo 30 mil registros e/ ou 50 MB de cache, medir). Favoritas e últimas estações retidas fora do LRU. Sem sincronização full-catalog em cada abertura. Sem pré-carregar áudio.

O protótipo incorpora o dataset de 26/08/2026 (CC0) e o mapa em arquivos JS. Para produção, usar um snapshot licenciado e atualizado como seed opcional, **não** apresentar suas verificações antigas como atuais. Converter para formato/DB adequado e versionado; preservar origem.

## 7. Reprodução de áudio

### 7.1 Serviço

- Uma única instância do ExoPlayer dentro de `MediaSessionService`, UI conectada via MediaController. Respeitar permissões e regras Android de foreground service tipo mediaPlayback; consultar documentação atual.
- Playback HTTP(S) direto com preferência estrita por HTTPS no P0; recusar redirecionamentos para cleartext/inseguros ou esquemas estranhos, não contornar TLS. Não criar proxy nem re-hospedar streaming.
- Suporte prioritário MP3/AAC e HLS por Media3; validar OGG/Opus/FLAC de acordo com suporte do aparelho e stream. Usar `hls`/URL resolvida e MIME quando confiável. Detectar incompatibilidade de formato.
- Ao selecionar estação: verificar URL válida; usar resolvedUrl segura; se inválida ou falha transitória e houver URL segura alternativa, tentar com limite. Se o identificador for online e dados antigos, atualizar metadados pelo UUID antes de novo retry quando apropriado. Sem bloquear primeiro play de uma favorita válida só porque API indisponível.
- AudioFocus, áudio em fones/Bluetooth, ACTION_AUDIO_BECOMING_NOISY, notificações de mídia com play/pause, encerramento da sessão quando não for necessária. Sem autoplay na inicialização ou reconexão não solicitada.
- Manter stream em background enquanto tocando; usuário pode parar pelos controles do sistema. Testar comportamento ao remover tarefa, bloquear tela e retornar.

### 7.2 Máquina de estados

```text
Idle
  └─ Play(stationId) → Connecting(requestId, stationId)
Connecting
  ├─ playerReady + isPlaying → Playing
  ├─ timeout / falha terminal → Error
  └─ Pause / Stop → Paused ou Idle
Playing
  ├─ buffering → Buffering
  ├─ Pause → Paused
  ├─ áudio focus perdido / fone retirado → Paused
  ├─ mudança de estação → Connecting(novo requestId)
  ├─ fim do timer → Paused
  └─ falha terminal → Error
Buffering
  ├─ isPlaying → Playing
  ├─ timeout → Error
  └─ Pause / Stop → Paused ou Idle
Paused
  └─ Play → Connecting (sintonizar live novamente)
Error
  ├─ Retry → Connecting
  └─ outra estação → Connecting
```

- Cada comando possui `requestId` monotônico ou token equivalente, e eventos de player anterior são ignorados.
- Mostrar “Conectando…” um frame após ação. “Tocando agora” somente com `isPlaying`/estado confirmado. Loading nunca mostra histórico falso.
- Timeout inicial sugerido 20–25 s (parâmetro testável). Em buffering, timeout limitado e até 1–2 tentativas com backoff para falha transitória. Janela total não deve ficar infinita.
- Pausar libera conexão/recurso de rádio conforme Media3 (stop/clear quando fizer sentido); retomar volta à emissão ao vivo. Sem barra de seek do conteúdo.
- Erros mapeados: rede indisponível, emissora fora do ar, timeout, formato incompatível, redirecionamento/URL inválida, restrição externa. Mensagem no idioma; retry explícito. Nunca trocar de estação silenciosamente em erro.
- Volume: definir se slider do produto controla volume interno do player ou volume de mídia do sistema (não duplicar/confundir); teclas físicas sempre funcionam.
- Próxima: usa lista/seleção registrada no momento da reprodução, segue ordem e pode circular (indicar). Aleatória: escolha de outra estação válida no mesmo contexto; se conjunto insuficiente, catálogo geral; não usa número inexistente.
- Timer usa deadline monotônico enquanto serviço está vivo; 5/15/30/45/60 min, desligado; cancelar/reconfigurar. Em expiração, parar áudio e atualizar estado mesmo em background. Se o processo foi encerrado e prazo passou, não tocar.

### 7.3 Histórico, click counter e metadados

- Inserir `recent` uma única vez quando o estado atingir Playing em uma sintonização distinta; atualizar timestamp ao ouvir novamente, não a cada buffer.
- A API Radio Browser solicita o contador `GET /json/url/<stationuuid>` durante início de reprodução. Após uma sintonização efetiva, chamar de forma best-effort uma vez por início; não bloquear áudio nem repetidamente durante buffers/retries. Não enviar identificador de usuário, dispositivo ou favoritos. A API/servidor de áudio naturalmente recebe IP/requisição; explicar isso em Sobre/privacidade. Revisar termos e eventual opção de não contribuir antes da publicação. Nunca usar clique como voto/favorita.
- Metadata ICY/stream (P1): exibir artista/faixa somente quando disponível, filtrada e confiável. Sem inventar informações, raspagem ou chamadas pagas.

## 8. Mapa e geografia

- Fonte: Natural Earth em domínio público, distribuída pelo World Atlas 2.0.2 (ISC). Arquivo `prototype/assets/map-data.js`: 177 áreas com código alpha-2 e paths SVG projetados Equal Earth em viewBox 0 0 1000 500. Polígonos que cruzam o antimeridiano são divididos para manter toque e contorno do lado correto do mapa.
- Em Compose: converter paths em objetos cacheados (PathParser), desenhar Canvas com transformação de escala/pan; shape hit-testing no sistema do mapa, não bounding box isolada. Alternativa: raster de hit test ou geometria simplificada com point-in-polygon; evitar recalcular topologia por gesto.
- Seleção: código de 2 letras normalizado; áreas que compartilham código podem destacar juntas; território sem estações apresenta vazio e seletor. Não associar país por posição aproximada ou GPS.
- Zoom 1×–6× com +/-/reset; pan com arraste ao ampliar, limites do mapa; preferência por gesto pinch se acessível. Cancelar clique ao arrastar. Recentrar de forma previsível.
- Seletor/busca de país com todos os códigos registrados no catálogo, incluindo microestados/ilhas. Nomes localizados com Locale + código; fallback para nome do diretório.
- A cor de país representa seleção/disponibilidade de catálogo conhecida, não audiência em tempo real. Exibir contagem quando realmente conhecida. Atribuir fonte cartográfica; fronteiras seguem a fonte e não representam uma posição política.
- Verificar Brasil, Portugal, Estados Unidos, Suíça, Japão, país pequeno selecionado pela busca e país sem rádio.

## 9. Performance, segurança e privacidade

### Performance

- Inicialização com dados cacheados, sem fetch bloqueando primeiro frame; lazy lists/grids e chaves estáveis.
- Decodificar uma vez a geometria do atlas fora da thread de interface e reutilizar os contornos em todas as telas.
- Representar cada estação por nome e dados do catálogo. O carregamento de uma lista dispensa solicitações de imagens por estação.
- Sem polling agressivo para estado de reprodução; coletar StateFlows/MediaController; cancelar tarefas ao sair.
- Medir consumo memória, bateria e rede; áudio em serviço apenas enquanto necessário. Não baixar catálogo integral em cada consulta.

### Segurança

- HTTPS para API e streams; validar host, esquema, tamanho, redirecionamentos e campos; sem trust-all certificates ou permissões amplas de cleartext. Não carregar páginas externas dentro de WebView privilegiada.
- Tratar registros como dados não confiáveis; escapes quando necessário, sem executar HTML/JS vindo da fonte. Não injetar dados na UI como código.
- Permissões mínimas: INTERNET, ACCESS_NETWORK_STATE quando justificado, foreground media e permissões necessárias à plataforma; não pedir localização, câmera, contatos ou arquivos no primeiro uso.
- Segredos/chaves de assinatura fora do Git. Sem dados pessoais em logs/crash reports. Separar credenciais de release/local.
- Export/import (P1) por seletor de arquivos do sistema, tamanho limitado, formato versionado e validação; sem deserialização de código; confirmar substituição.

### Transparência / privacidade

Não há login, conta, SDK de publicidade, tracking próprio, pagamento ou perfis. Favoritas e escutas são locais; requisições de catálogo e áudio chegam ao diretório/emissora. Divulgar a finalidade, origem dos dados, limitações, forma de apagar/exportar biblioteca; revisão de política de backup do Android (desabilitar cloud backup da biblioteca se promessa local estrita). Não prometer que terceiros nunca fazem registro de requisições.

Antes de publicar, revisar termos do Radio Browser, uso direto das emissoras, direitos de arte/marcas/conteúdo, aviso de dados e requisitos atuais da loja. O app não retira anúncios do conteúdo de estações nem oferece bypass de restrições regionais.

## 10. Plano de implementação — fluxo vertical

| Fase | Entrega | Gate |
| --- | --- | --- |
| 0 | Projeto Android, tema/tokens, navegação e modelos; fixtures do protótipo para testes. | Build debug, interface Android refletindo direção visual; sem telas de login/banner. |
| 1 | Room, cliente Radio Browser, mirrors, consultas, snapshot/cache, estados de erro. | Dados reais e testes de API/mock; fallback funciona sem rede; fontes/datas corretas. |
| 2 | Media3, serviço, play/pause, troca rápida, erros, mini/full player. | Testar streams reais em aparelho; segundo plano e controles do Android; não registrar falha como escuta. |
| 3 | Descoberta, gêneros/rankings, busca e filtros combinados, mapa. | Aceites A-01, A-06, A-07, A-08, A-15; mapa acessível e rápido. |
| 4 | Favoritas, recentes, timer, políticas locais, About. | Persistência/migrations, A-05, A-10, A-11, A-12, A-14. |
| 5 | Polimento e hardening: acessibilidade, edge-to-edge, dark theme, timeout, offline, QA físico. | Matriz de testes e critérios P0 aprovados. |

Não implementar P1/P2 antes de P0 estar estável. Cada fase deve terminar com build instalável e teste demonstrável; commits pequenos, sem mexer no protótipo salvo ajuste explicitamente aprovado.

## 11. Matriz de testes para Cursor

### Unitários (mock de APIs / player / relógio)

- Parser de DTO: faltantes, tags, países inválidos, zero bitrate, URLs inseguras, estações HLS, deduplicação por id.
- Normalização PT-BR, aliases de gênero, combinação de filtros, ordenação/cliques e empate; cache fresco/expirado e vazio válido vs falha.
- Mirrors: 200, timeout, 429, 5xx, fallback; requests cancelados; paginação sem duplicata.
- Favoritas: adicionar/remover idempotente, persistir após refresh/cache eviction, migrar snapshot→UUID e não perder favorita em falha.
- Máquina de estados: loading→playing; timeout→error; troca rápida ignora callbacks antigos; pause, retry, buffering; histórico somente playing.
- Timer com relógio virtual + background; troca de rádio conserva deadline; cancelar não pausa.
- Parse/projeção de mapa/hit tests com geometria cacheada; zoom/pan limites.

### UI automatizada (Compose test)

- Primeiro uso sem conta, navegação, busca com teclado/termo inexistente, filtro jazz + Brasil, lista repaginada.
- Mapa: selecionar país no path e seletor, zoom/reset, estado sem dados, TalkBack/semântica.
- Player e mini: tocar, loading, pausa simulada por FakePlaybackController, erro/retry, favorito visível em aba; botão voltar fecha sheet.
- Ordenação e data de ranking; cache/offline com fonte; estado vazio de favoritas.
- Screenshots de regressão nas dimensões mobile de referência 393×852 dp e menor 360dp, fontes grandes, landscape/tablet.
- Nenhum estado controlado por timer fictício de play; fixtures/fakes marcados como testes.

- Com A tocando, abrir os detalhes de B e salvar B. Conferir que o mini-player continua exibindo A. Tocar em Ouvir rádio na ficha de B e confirmar a troca.
- Verificar toque de 48 × 48 dp no play, coração, lupa, cartões de estilo, abas e zoom. Em fonte a 200%, abrir o player e verificar acesso a todos os controles por rolagem vertical.
- Escolher Mônaco pela busca textual do mapa. Em Estilos, selecionar Brasil e Jazz, abrir Buscar e voltar, conferindo filtros. Remover na lista Salvas e usar Desfazer.
- A rodada de tarefas moderadas com ouvintes está descrita no PRD. Registrar resultados de TalkBack em aparelho real separadamente das verificações automatizadas no navegador.

### QA real em Android

- APIs 26 (se mantido min), 30, 33 e target moderno; emulador e pelo menos um aparelho físico.
- Streams HTTPS reais em MP3/AAC/HLS de diferentes hosts, países e bitrates. Não prometer funcionamento universal; registrar amostra/data e razões de falha.
- Wi-Fi, 4G/5G, troca de rede, offline/reconexão, firewall, stream interrompido, TLS, codec não suportado.
- Bloqueio de tela, notificação e controls, audio focus, chamadas/interrupção, retirar fones, Bluetooth, background por 60 min, timer em background.
- Reinstanciar Activity e process death; atualizar versão com migração; não iniciar reprodução automaticamente.
- Acessibilidade TalkBack, escala de fonte, contraste, área de toque e navegação com gestos.
- Revisar requests/deps/permissões para confirmar ausência de ads, login e coleta própria. Verificar licenças.

## 12. Pronto para release (Definition of Done)

- A-01 a A-15 do PRD aprovados e documentados; quaisquer exceções explícitas aceitas pelo responsável.
- Design confere com o protótipo em telas principais, com adaptações Android documentadas.
- Integração ao vivo com catálogo, cache/erro e playback real testados em aparelho.
- Build de release, target SDK e requisitos da loja conferidos, sem segredos, sem permissões extras e sem dependências pagas.
- Atribuições, termos e política de dados revisados antes da distribuição pública.
- Testes automatizados de domínio, catálogo, player, persistência e UI em CI; checklist QA física.
- README de desenvolvimento com setup, build, testes, configuração e limitações; PRD/SPEC atualizados quando decisões mudarem.

## 13. Referências técnicas

- [Radio Browser — API oficial](https://docs.radio-browser.info/) (station fields, search, mirrors, click counter).
- [Android Media3 — Reprodução em background com MediaSessionService](https://developer.android.com/media/media3/session/background-playback).
- [Android Media3 — Player ExoPlayer](https://developer.android.com/media/implement/playback-app).
- [Natural Earth — Dados geográficos](https://www.naturalearthdata.com/).
- [World Atlas TopoJSON](https://github.com/topojson/world-atlas).
- [Catálogo de contingência CC0](https://github.com/eyalev/verified-radio-streams).

Ver [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) para fontes e licenças dos arquivos do protótipo. A implementação posterior deve revisar versões atuais de bibliotecas, SDK e termos.
