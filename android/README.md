# Raddio — desenvolvimento Android

Aplicativo nativo do P0. O protótipo em `prototype/` continua sendo a referência visual e não entra no app.

## Ambiente

- JDK 17
- Android SDK com plataforma 37.1. O caminho local fica em `local.properties` (`sdk.dir`). Também vale exportar `ANDROID_HOME` para o mesmo diretório, nesta máquina `~/Library/Android/sdk`.
- `minSdk` 26, `compileSdk` 37.1 (exigido pelas bibliotecas atuais) e `targetSdk` 36. `applicationId` `app.raddio` (só para build local; publicação em loja está fora desta etapa).

```bash
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

O build de release local usa a chave de debug de propósito, para gerar um APK sem segredo no repositório. Assinatura de loja fica para uma etapa posterior.

## O que o P0 faz

- Abre em Descobrir, em português, sem conta, anúncio ou localização.
- Catálogo ao vivo do Radio Browser, com cache e o snapshot CC0 de 26/08/2026 quando a rede falha. A data da fonte aparece na lista.
- Toca um stream HTTPS por vez, com pausa, troca, retry e retomada ao vivo. A sessão continua ao mudar de aba.
- Favoritas e recentes ficam no aparelho. Remover uma salva oferece desfazer. Falha de transmissão não entra no histórico.
- Mapa vetorial, busca, estilos, temporizador e a página Sobre.

## Testes

`testDebugUnitTest` cobre parser, gêneros, filtro Jazz+Brasil, busca, máquina de estados, temporizador, mapa e a integridade dos 7.707 registros.

O teste de UI `DiscoverOpenTest` precisa de um aparelho ou AVD. Nesta máquina há imagens `android-35` e `android-36` (arm64), mas nenhum AVD criado e nenhum aparelho conectado no momento da implementação.

```bash
avdmanager create avd -n raddio -k "system-images;android-35;google_apis;arm64-v8a" -d pixel_6
emulator -avd raddio -no-snapshot -no-boot-anim
./gradlew :app:connectedDebugAndroidTest
```

## Checklist de aparelho físico

Ainda não dá para fechar no emulador:

- TalkBack anuncia play, pausa, favorita, filtro e país.
- Fonte a 200% com o player rolando até o fim.
- Bloqueio de tela, notificação, fone, Bluetooth e chamada.
- Sessão de 60 minutos sem interrupção causada pelo app.
- Temporizador de 5 minutos com a tela bloqueada.
- As cinco tarefas com ouvintes descritas no PRD.
