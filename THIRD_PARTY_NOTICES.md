# Dados e atribuições

## Radio Browser
A futura implementação do catálogo ao vivo deve utilizar a API pública: [documentação](https://docs.radio-browser.info/) / [diretório](https://www.radio-browser.info/).
Metadados inseridos pela comunidade podem estar imprecisos; a disponibilidade dos streams depende das emissoras.

## Catálogo de contingência incorporado
Fonte: [eyalev/verified-radio-streams](https://github.com/eyalev/verified-radio-streams), arquivo `stations/all.json`, snapshot gerado em 26/08/2026. Licença CC0 1.0. A fonte verificou os streams entre 23 e 24/08/2026; isso não é uma garantia de funcionamento hoje. O protótipo Raddio converteu o JSON para um array compacto, preservando nomes, país, endereço HTTPS, site, gênero, codec, bitrate, votos, cliques, região, idiomas e data da verificação. A base tem 7.707 registros em 188 países/territórios. Popularidade da base é histórica, não audiência atual.

O CC0 aplica-se aos metadados do diretório, **não** às transmissões, músicas, marcas ou demais conteúdos das emissoras. O Raddio não grava, retransmite, modifica nem hospeda o áudio: o player abre diretamente o endereço público informado. Uma publicação comercial ou distribuição pública do app requer análise dos termos de cada fonte e emissora quando aplicável, bem como das regras das lojas.

## Mapa
Natural Earth: dados geográficos em domínio público, redistribuídos pelo pacote [world-atlas 2.0.2](https://github.com/topojson/world-atlas). O protótipo converte o TopoJSON a uma projeção Equal Earth local. As fronteiras refletem a fonte cartográfica; são usadas somente para descoberta de rádios, não representam uma posição política. Os códigos numéricos e alfabéticos são códigos padronizados ISO 3166-1, com Kosovo representado por XK para busca.

Licença world-atlas (ISC):

Copyright 2013-2019 Michael Bostock

Permission to use, copy, modify, and/or distribute this software for any purpose
with or without fee is hereby granted, provided that the above copyright notice
and this permission notice appear in all copies.

THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES WITH
REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF MERCHANTABILITY AND
FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY SPECIAL, DIRECT,
INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES WHATSOEVER RESULTING FROM LOSS
OF USE, DATA OR PROFITS, WHETHER IN AN ACTION OF CONTRACT, NEGLIGENCE OR OTHER
TORTIOUS ACTION, ARISING OUT OF OR IN CONNECTION WITH THE USE OR PERFORMANCE OF
THIS SOFTWARE.
