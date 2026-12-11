# Raddio

Protótipo navegável de um aplicativo Android de rádios do mundo inteiro. A abertura **Sons sem fronteiras.** reúne o globo violeta, a seleção editorial e os estilos. O coração ao lado de cada rádio guarda a favorita no aparelho.

## Experimentar

Abra `prototype/preview.html` para a prévia de celular ou `prototype/index.html` para a interface responsiva. **Ouvir seleção** inicia o áudio. Tocar no globo abre o mapa e tocar em um estilo filtra o ranking.

- Em **Mapa**, toque no país ou use **Escolher país** para procurá-lo pelo nome.
- Em **Estilos**, combine gênero e país e escolha a ordenação.
- Em **Favoritas**, confira Salvas e Recentes. Remover de Salvas permite desfazer.
- Os streams são reais e dependem da rede e da emissora. O catálogo incorporado é de 26/08/2026 e contém 7.707 registros em 188 países e territórios. O Raddio é gratuito, dispensa conta e não insere publicidade. As emissoras controlam a própria programação.

## Implementar no Cursor

Abra esta pasta no Cursor. Os requisitos de produto, as decisões de interação e a referência navegável estão nestes arquivos.

- [PRD.md](PRD.md) reúne escopo, critérios de aceite e tarefas de validação com ouvintes.
- [SPEC.md](SPEC.md) define navegação, componentes de descoberta e estados do áudio, componentes, arquitetura Android, integração com o catálogo e testes.
- [prototype/index.html](prototype/index.html) contém a entrada do protótipo.
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) identifica as fontes e atribuições.

**Pedido inicial para o Cursor**

> Leia PRD.md e SPEC.md e abra prototype/preview.html. Implemente o primeiro fluxo em Kotlin e Jetpack Compose. Recrie Descobrir com o globo editorial, os cartões de estilos e o ranking. Permita iniciar e pausar uma transmissão real, salvar a estação na lista e recuperá-la ao reabrir o app. Mantenha a sessão de áudio ao explorar outro país ou estilo.

## Desenvolvimento Android

O app nativo fica em `android/`. Setup, build e o que ainda depende de aparelho físico estão em [android/README.md](android/README.md).

```bash
cd android && ./gradlew :app:assembleDebug :app:testDebugUnitTest
```

## Verificação

O pacote usa HTML, CSS e JavaScript, com catálogo e mapa locais. Execute `node tests/data.test.cjs` para conferir a integridade dos dados. A implementação Android com Media3, as escutas reais em aparelho físico, a avaliação com TalkBack e os testes com ouvintes fazem parte da etapa seguinte.
