# Índigo

Emulador pessoal de GBA para o Galaxy Z Fold, em cima do [Lemuroid](https://github.com/Swordfish90/Lemuroid) (GPL-3.0, veja `COPYING`) com o motor mGBA.

## O que muda em relação ao Lemuroid

- Só GBA: a biblioteca ignora outros sistemas e o APK leva só o mGBA (arm64).
- Tela de jogo: `lemuroid-app/.../mobile/feature/game/console/`
  - `ConsoleLayout.kt`: posição de tudo nas quatro formas de segurar (COVER, CLASSIC, OPEN, CLAMSHELL). O jogo só usa múltiplos inteiros de 240x160.
  - `ConsoleShell.kt`: a carcaça desenhada; `ConsoleControls.kt`: os botões.
- Biblioteca: `lemuroid-app/.../mobile/feature/library/`.
- O nome interno dos pacotes continua `com.swordfish.lemuroid`, para facilitar trazer novidades do projeto original.

## Compilação

Cada push na `master` gera o APK no GitHub Actions e publica em Releases como `v0.1.N`.
Não trocar o `debug.keystore`: é a chave que assina o APK, e sem ela a atualização por cima não instala.
