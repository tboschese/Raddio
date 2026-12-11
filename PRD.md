# Raddio — Product Requirements Document

**Versão:** 1.2 · 11/12/2026  
**Produto:** aplicativo Android de rádio pela internet  
**Status:** proposta de produto para implementação; protótipo navegável de referência já disponível.

> O protótipo define a direção visual e a experiência. Este documento define o que o produto deve resolver. O [SPEC.md](SPEC.md) detalha como transformar a proposta em um aplicativo Android.

## 1. Visão

O **Raddio** abre em **Descobrir**. A pessoa pode tocar a seleção editorial, escolher um estilo para ver as estações em alta ou entrar no mapa-múndi pelo globo violeta. O áudio vem diretamente da emissora escolhida.

A experiência é gratuita, sem conta e sem publicidade inserida pelo aplicativo. Favoritas e histórico ficam no aparelho. A programação continua sob responsabilidade de cada rádio.

## 2. Contexto e oportunidade

Muitos agregadores de rádio oferecem catálogos extensos, mas a experiência pode ser fragmentada por banners, solicitações de cadastro, listas pouco curadas, dificuldade em encontrar estilos específicos e falta de continuidade entre descoberta e reprodução.

O diretório reúne rádios do mundo inteiro. A curadoria editorial, os rankings por estilo e o mapa ajudam a escolher uma estação mesmo quando a pessoa ainda não conhece seu nome. O mini-player mantém a rádio acessível enquanto ela explora.

### Jobs to be done

| Cenário | Necessidade |
| --- | --- |
| Quero colocar uma rádio para tocar enquanto trabalho, estudo ou descanso. | Encontrar e iniciar uma boa emissora rapidamente, sem cadastro. |
| Estou com vontade de ouvir jazz, rock, eletrônica ou música brasileira. | Navegar pelo estilo e encontrar estações relevantes, por popularidade ou preferência. |
| Quero explorar a música de outro país. | Escolher um país no mapa e ouvir as rádios disponíveis por lá. |
| Encontrei uma rádio de que gostei. | Salvá-la e voltar a ela depois, mesmo após fechar o app. |
| Estou ouvindo e preciso bloquear o celular ou abrir outro aplicativo. | Continuar ouvindo, com controles de mídia do Android. |
| Quero experimentar algo novo sem ficar procurando. | Usar seleção editorial, próxima rádio ou descoberta aleatória. |

Esses cenários são hipóteses de uso para a primeira versão, não resultados de pesquisa com usuários.

## 3. Princípios não negociáveis

1. **Gratuito para ouvir.** Não há assinatura, paywall ou limite artificial de reprodução.
2. **Sem conta.** Nenhuma autenticação, tela de cadastro ou exigência de e-mail.
3. **Sem publicidade do app.** Nenhum banner, interstitial, anúncio antes do play, link afiliado ou SDK de monetização. Emissoras externas podem transmitir publicidade ou chamadas próprias; o Raddio não as altera nem promete remover esses anúncios.
4. **Local por padrão.** Favoritas, histórico, volume e preferências ficam no dispositivo. O produto não precisa de um servidor próprio nem de analytics de terceiros para operar.
5. **Descoberta primeiro.** O usuário consegue ouvir algo, trocar de estação e explorar um gênero ou país rapidamente.
6. **Usabilidade com uma mão.** Ouvir, pausar e salvar ficam em controles visíveis. O coração está em cada linha de estação. O mapa oferece escolha por nome. A estação e o estado da reprodução aparecem em texto.
7. **Honestidade dos dados.** Ranking é uma medida do diretório, não audiência em tempo real do Raddio. Mostrar a fonte e a data de atualização; não simular conexão, reprodução ou música atual.
8. **Liberdade e simplicidade operacional.** Usar catálogo público, mapas sem serviços pagos, reprodução direta de streams e componentes de código aberto quando adequado.

## 4. Público e posicionamento

- Ouvintes que usam rádio como companhia cotidiana e valorizam a facilidade de iniciar o áudio.
- Pessoas que exploram estilos, cenas musicais, cultura e países.
- Usuários que querem uma alternativa sem cadastro e publicidade adicional.

O Raddio deve ser útil mesmo para quem não sabe o nome de uma emissora. Não exige que o usuário já tenha favoritos para começar.

## 5. Escopo da primeira versão (V1)

Prioridades: **P0** obrigatório para a primeira versão publicável; **P1** melhoria relevante após estabilizar P0; **P2** evolução futura, não necessária para iniciar a construção.

| ID | Capacidade | Prioridade | Resultado esperado |
| --- | --- | --- | --- |
| R-01 | Entrada direta | P0 | Abrir em Descobrir, sem onboarding obrigatório, cadastro ou permissão de localização. |
| R-02 | Descoberta | P0 | Abertura editorial com Ouvir seleção, atalho no globo para o mapa, cartões de gênero e ranking filtrável. |
| R-03 | Busca | P0 | Encontrar estação por nome; reconhecer país e estilo; apresentar resultados e estados vazios. |
| R-04 | Estilos | P0 | Exibir estilos reconhecíveis e listar estações do estilo selecionado. |
| R-05 | Top por estilo e país | P0 | Ordenar por cliques recentes do diretório, votos ou nome; combinar país e estilo. |
| R-06 | Atlas de rádios | P0 | Mapa-múndi interativo com seleção e destaque de países, zoom, busca/lista alternativa e emissoras do país. |
| R-07 | Reprodução de rádio | P0 | Abrir stream HTTPS, sinalizar conexão, tocar, pausar, retomar ao ponto ao vivo e trocar de rádio; erro com tentativa novamente. |
| R-08 | Mini-player e player ampliado | P0 | Controle persistente para pausar ou retomar. Identificação da emissora por nome, país, estilo e qualidade quando disponível. |
| R-09 | Favoritas | P0 | Salvar/remover estações sem conta; recuperar após reiniciar; funcionar mesmo se o catálogo estiver temporariamente indisponível. |
| R-10 | Reprodução em segundo plano | P0 | Continuar após bloquear a tela ou alternar de app; controles de mídia do Android e teclas de fones/Bluetooth. |
| R-11 | Histórico e retomada | P0 | Registrar emissoras que realmente tocaram, reabrir uma recente e lembrar a última sintonizada sem autoplay. |
| R-12 | Resiliência de catálogo | P0 | Cache local e fonte/data visíveis, paginação e falha recuperável; UI navegável sem catálogo online. |
| R-13 | Temporizador | P0 | Parar reprodução após 5, 15, 30, 45 ou 60 minutos; cancelar e manter funcionamento em background. |
| R-14 | Próxima e aleatória | P0 | Trocar entre estações da seleção/lista atual ou escolher estação aleatória válida. |
| R-15 | Acessibilidade | P0 | Controles com área de toque adequada, descrições acessíveis, fontes ajustáveis e alternativa ao mapa. |
| R-16 | Privacidade e sobre | P0 | Comunicar catálogo, dados locais, programação das emissoras e ausência de anúncios do app. |
| R-17 | Qualidade e idioma | P1 | Filtros opcionais de bitrate e idioma, preferência de consumo em rede móvel. |
| R-18 | Backup de favoritas | P1 | Exportar/importar coleção local em formato aberto, sem criar conta, com confirmação para substituir ou mesclar. |
| R-19 | Metadados da música atual | P1 | Mostrar artista/faixa apenas quando fornecidos pelo stream e com qualidade suficiente. |
| R-20 | Curadoria sem comerciais | P1 | Coleção separada de emissoras com declaração verificável de ausência de comerciais; não inferir pelo gênero ou pela fonte de metadados. |
| R-21 | Idiomas da interface | P1 | Internacionalização inicial em português e inglês, com nomes de estações no original. |
| R-22 | Favoritas organizadas | P2 | Coleções, agrupamento e reordenação manual, se a experiência justificar. |
| R-23 | Cast / Android Auto | P2 | Considerar após uma reprodução local sólida e validação das regras da plataforma. |

### O que fica fora da V1

Streaming sob demanda, downloads de músicas, gravação de rádio, podcasts, contas e sincronização na nuvem, chat/comentários, recomendações baseadas em perfil, publicidade, paywalls, hospedagem/retransmissão de áudio, IA obrigatória, mapa com geolocalização do aparelho, reprodução automática não solicitada e publicação em loja nesta etapa de protótipo.

## 6. Experiência e navegação

### 6.1 Descobrir e primeiro uso

A tela abre com **Sons sem fronteiras.**, a arte original do globo violeta e **Ouvir seleção**. O primeiro toque inicia SomaFM Groove Salad no protótipo. A reprodução exige uma ação explícita. O globo e o atalho **Mapa** abrem a escolha de país.

**Explore por estilo** traz cartões coloridos com o nome e a contagem de rádios. Tocar em Jazz, por exemplo, filtra o ranking **Em alta no mundo** ali mesmo. Tocar outra vez no cartão ou usar **Limpar filtro** devolve o ranking mundial. **Ver todos** abre Estilos com o gênero escolhido.

O ranking inicial mostra até sete rádios, com nome, país, estilo disponível, arte gráfica, play e coração. Um toque no coração salva a rádio mesmo antes de ouvi-la. Tocar no nome ou na arte abre o player e mantém qualquer transmissão atual.

### 6.2 Estilos e rankings

Os cartões mostram os doze estilos disponíveis. A pessoa também pode usar os seletores **Estilo**, **País** e **Ordenar por** antes dos resultados. País e estilo se combinam. A lista mostra a quantidade, a origem e a data do ranking. Uma rádio com várias tags mostra o estilo selecionado na sua linha. **Limpar filtros** restaura a lista geral.

A seleção inicial contempla Pop, Rock, Eletrônica, Jazz, Brasileira, Clássica, Hip-hop, Soul e R&B, Indie, Ambient, Anos 80/90 e Reggae. A posição no ranking reflete cliques do diretório ou votos registrados. A ordenação por nome usa A–Z e dispensa o número de posição.

### 6.3 Mapa-múndi

A pessoa pode tocar em uma área do mapa ou abrir **Escolher país** e digitar o nome, inclusive com teclado ou leitor de tela. A lista contém todos os países e territórios representados no catálogo. O país aparece por escrito e em destaque verde-lima no mapa. O resultado muda no mesmo lugar e mantém o filtro de estilo.

A interface em português abre com Brasil selecionado. A escolha é editorial e dispensa acesso à localização. O mapa permite ampliar, arrastar e restaurar. Uma região sem emissoras oferece outro país ou a retirada do filtro de estilo.

### 6.4 Buscar

**Buscar**, no cabeçalho, abre um campo para nome da estação, país ou estilo. A consulta aceita termos combinados como “Brasil jazz” e ignora diferenças de maiúsculas e acentos. Há sugestões antes de digitar, contagem de resultados, ação para limpar e orientação para busca vazia. O botão Voltar retorna à tela de origem.

### 6.5 Favoritas e Recentes

Um toque no coração salva a estação no aparelho. O controle muda para preenchido e anuncia a seleção. A aba **Favoritas** reúne **Salvas** e **Recentes**. Remover uma rádio na lista de salvas oferece **Desfazer**. Recentes só inclui estações que começaram a tocar. A coleção sobrevive à reabertura, enquanto os dados locais do app ou navegador estiverem disponíveis.

### 6.6 Player

O player distingue a estação que a pessoa está explorando daquela que está tocando. Durante a tentativa de conexão, o controle oferece **Cancelar**. Com a reprodução confirmada, passa a **Pausar**. Em falha, aparece **Tentar de novo**, com explicação no player ampliado.

O mini-player fica acima da navegação e oferece nome, estado, abrir player, favorita e controle de áudio. O player ampliado traz a mesma emissora, volume, temporizador, formato e bitrate quando conhecidos. **Próxima** e **Aleatória** usam a lista que originou a escuta, quando ela tem pelo menos duas estações. Fechar o player ou trocar de aba preserva a sessão de áudio.

### 6.7 Sobre, transparência e privacidade

Página ou sheet acessível sem criar conta. Descrever origem do catálogo, datas, atribuições cartográficas, limites de disponibilidade e o fato de que as estações podem incluir anúncios próprios. Explicar o que fica no aparelho e quais requisições são necessárias para ouvir.

## 7. Regras de produto

- Uma rádio por vez. Deve ser impossível criar dois áudios simultâneos ao tocar rapidamente em estações diferentes.
- Pausar interrompe a conexão de áudio quando apropriado; retomar sintoniza a emissão atual, não um trecho antigo acumulado.
- Não favoritar automaticamente ao ouvir e não confundir favoritos locais com votos públicos.
- Nenhuma exclusão automática de favorita devido à falha de uma emissora. Manter os dados conhecidos e oferecer nova tentativa.
- Em caso de URL alterada, procurar a estação pelo identificador permanente do catálogo; usar o último endereço seguro conhecido quando for possível.
- O país padrão do mapa pode ser Brasil na interface pt-BR, mas não deve inferir a localização do aparelho.
- Não contar tentativas de play malsucedidas no histórico do usuário.
- Coleções editoriais não devem ser vendidas ou patrocinadas.
- Dados de ranking sem atualização conhecida nunca são apresentados como audiência atual.
- Não baixar áudio para armazenamento permanente nem tentar contornar geobloqueios/licenciamento de emissoras.

## 8. Critérios de aceite de ponta a ponta

| ID | Cenário | Aceite observável |
| --- | --- | --- |
| A-01 | Instalação/primeiro uso | Abre em Descobrir sem cadastro, sem anúncio e sem pedir localização; permite escolher rádio. |
| A-02 | Tocar rádio válida | Estado “Conectando”, depois “Tocando agora”; áudio real; mini-player aparece e controla reprodução. |
| A-03 | Troca rápida de estações | Só a seleção mais recente permanece em execução; callbacks anteriores não alteram a tela. |
| A-04 | Rádio indisponível | Falha/timeout em tempo limitado, mensagem compreensível e retry; não registra falsa escuta. |
| A-05 | Guardar favorita | Coração fica selecionado, aparece em Salvas e persiste após fechar/reabrir. Remover reflete em todas as telas. |
| A-06 | Filtrar Jazz + Brasil | Lista contém somente emissoras compatíveis do país, ordenadas conforme escolha, com fonte/data. |
| A-07 | Mapa | Tocar Brasil, Portugal ou Japão destaca a região e atualiza lista; zoom/reset e busca/lista de países operam. |
| A-08 | Busca | Pesquisar nome, gênero ou país retorna resultados coerentes; termo inexistente oferece orientação; filtro pode ser limpo. |
| A-09 | Background | Rádio continua ao bloquear tela e alternar app; pausa pelos controles do sistema funciona. Soltar fones trata interrupção com segurança. |
| A-10 | Timer | Escolher 5–60 min, bloquear a tela e confirmar parada ao atingir o horário; cancelamento funciona. |
| A-11 | API indisponível | Conteúdo armazenado continua navegável, favoritas intactas; atualização indisponível é indicada e há retry. |
| A-12 | Voltar/reabrir | App restaura estação/coleção local, sem autoplay; comportamento do botão voltar é consistente no player e telas. |
| A-13 | Acessibilidade | TalkBack anuncia botão de play, pausa, favorita, filtro e seleção; lista alternativa permite explorar países sem gestos no mapa. |
| A-14 | Sem monetização | Revisão de fluxos, dependências e solicitações de rede confirma que não há login, SDK de anúncio ou endpoints de rastreamento próprios. |
| A-15 | Integridade de ranking | Cliques, votos, contagens e estado do catálogo correspondem à fonte/cache; datas e unidades não são inventadas. |
| A-16 | Descoberta por estilo | Tocar em um cartão filtra o ranking. Ver todos mantém o gênero, Limpar filtro restaura o ranking mundial e o áudio continua durante a exploração. |
| A-17 | Ergonomia | O play e o coração de cada linha exigem um toque cada. A busca de país funciona sem gesto no mapa. A pessoa retorna a Estilos com os filtros aplicados. |
| A-18 | Recuperação | Remover em Salvas permite desfazer. Uma transmissão indisponível oferece nova tentativa e mantém a favorita. |

## 9. Indicadores de qualidade (metas propostas, não resultados já medidos)

- **Time to first radio:** tempo entre abrir o app e conseguir iniciar uma seleção. Alvo de teste: mediana de até 10 s em rede normal incluindo a inicialização do stream, separado do tempo externo da emissora.
- **Tempo até interface interativa:** alvo inicial até 2 s em aparelho Android intermediário com catálogo local, medido em build de produção.
- **Sucesso de sintonia:** taxa de reprodução iniciada entre tentativas com conjuntos de estações verificadas; medir falha por rede, codec, indisponibilidade e aplicação separadamente. Meta inicial de QA: pelo menos 9 de 10 streams de teste conhecidos e compatíveis, em condições normais.
- **Continuidade:** teste de reprodução em background por 60 minutos sem interrupção originada no app, quando a emissora e rede se mantiverem disponíveis.
- **Sucesso de tarefa:** em testes com pessoas, encontrar rádio por estilo, país e salvar uma favorita sem ajuda. Avaliar tempo, compreensão e erros.
- **Sem regressão de dados:** 100% dos favoritos mantidos em testes de reinício/atualização do app.

Não introduzir telemetria obrigatória para medir estes indicadores. Usar testes automatizados, sessões de QA e pesquisas voluntárias; qualquer medição agregada em produção exige decisão explícita de privacidade.

### Validação de usabilidade com ouvintes

Roteiro proposto para cinco pessoas, com aparelho Android em mãos. Observar o primeiro toque, intervenções do moderador, trocas acidentais de áudio e conclusão de cada tarefa. Separar o tempo para encontrar o controle do tempo de conexão da emissora.

| Tarefa dada à pessoa | O que observar |
| --- | --- |
| “Abra o app e coloque a seleção para tocar.” | Primeiro toque em Ouvir, estado de conexão compreendido. |
| “Guarde essa rádio. Feche e abra o app e toque nela de novo.” | Encontra o coração, reconhece a confirmação e recupera a estação em Favoritas. |
| “Encontre uma rádio de jazz no Brasil.” | Consegue combinar país e estilo e interpretar o ranking. |
| “Escolha Mônaco no mapa.” | Encontra a busca por nome mesmo sem localizar o território pelo desenho. |
| “Enquanto ouve, veja outra emissora e depois pause a que está tocando.” | Distingue a estação em foco da estação audível e usa o mini-player. |

Meta exploratória para a primeira rodada: pelo menos quatro das cinco pessoas por tarefa sem ajuda. Registrar onde cada participante hesita. Os resultados com ouvintes e a avaliação com TalkBack em aparelho físico ficam para a rodada de pesquisa.

## 10. Dependências, riscos e próximos passos

| Dependência / risco | Tratamento |
| --- | --- |
| API pública pode ficar indisponível ou mudar. | Mirrors, cache persistente, consultas paginadas, fallback local e atualização controlada. |
| Stream pode cair, ter anúncios próprios ou bloquear região. | Conectar diretamente, respeitar bloqueios, informar limites, timeout/retry. |
| Tags e localidades são comunitárias e podem estar erradas. | Normalizar taxonomia, manter origem e não inventar metadados; separar curadoria de classificação automática. |
| Custo operacional | Não depender de backend, mapas pagos, identidade ou serviços de analytics. Validar custos e termos de distribuição antes de publicar. |
| Áudio em Android e políticas das lojas | Implementar sessão/serviço de mídia segundo documentação atual; testar aparelho real, áudio focus e interrupções. |
| Direitos de conteúdo e marcas | Não hospedar/redistribuir áudio; usar identidade gráfica própria no protótipo e validar termos da fonte/emissoras antes de distribuição pública. |

### Data e protótipo

O protótipo usa um snapshot CC0 de metadados de 26/08/2026, contendo 7.707 registros HTTPS distribuídos por 188 países/territórios, com verificação realizada pela fonte em agosto de 2026. Não equivale a 7.707 transmissões ativas hoje. O mapa incorporado tem 177 geometrias, com busca alternativa para demais países do catálogo. O protótipo não implementa atualização ao vivo do diretório nem é uma aplicação Android de produção.

A primeira versão de produto deve integrar o Radio Browser em tempo real com cache e utilizar o protótipo como referência visual e comportamental.

**Fontes:** [Radio Browser API](https://docs.radio-browser.info/), [snapshot CC0](https://github.com/eyalev/verified-radio-streams), [Natural Earth](https://www.naturalearthdata.com/) e [World Atlas](https://github.com/topojson/world-atlas).
