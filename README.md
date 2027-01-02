# Índigo

Emulador pessoal de Game Boy, Game Boy Color, GBA, DS e 3DS para o Galaxy Z Fold, em cima do [Lemuroid](https://github.com/Swordfish90/Lemuroid) (GPL-3.0, veja `COPYING`) com os motores Gambatte, mGBA, melonDS e Azahar.

## O que muda em relação ao Lemuroid

- Só GB, GBC, GBA, DS e 3DS (`ConsoleKind.kt`): a biblioteca ignora outros sistemas e o APK leva só esses motores (arm64).
- Duas telas: o motor desenha uma imagem alta, `ConsoleKind.parts` diz onde cortar e `TwoScreenLayouts.kt` onde pôr cada parte.
- Tela de jogo: `lemuroid-app/.../mobile/feature/game/console/`
  - `ConsoleLayout.kt`: posição de tudo nas quatro formas de segurar (COVER, CLASSIC, OPEN, CLAMSHELL). O jogo só usa múltiplos inteiros de 240x160.
  - `ConsoleShell.kt`: a carcaça desenhada; `ConsoleControls.kt`: os botões.
- Biblioteca: `lemuroid-app/.../mobile/feature/library/`.
- O nome interno dos pacotes continua `com.swordfish.lemuroid`, para facilitar trazer novidades do projeto original.

Detalhes, decisões e próximos passos: [CLAUDE.md](CLAUDE.md).

## Compilação

Cada push na `master` gera o APK no GitHub Actions e publica em Releases como `v0.1.N`.
Não trocar o `debug.keystore`: é a chave que assina o APK, e sem ela a atualização por cima não instala.

## Jogos compactados

Aceita zip e 7z, um jogo por arquivo. O jogo é descompactado no cache na primeira vez que abre.

## Datas de lançamento

`tools/release-dates.py` monta as tabelas de `lemuroid-app/src/main/assets/release-dates` a partir do
[libretro-database](https://github.com/libretro/libretro-database) (CC BY-SA 4.0), que inclui dados do GameTDB.
