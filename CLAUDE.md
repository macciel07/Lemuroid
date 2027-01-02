# Índigo: guia para continuar o projeto

Leia este arquivo antes de mexer no código. Ele guarda o que foi decidido, como tudo funciona e os erros que já custaram tempo.
Ao terminar uma versão, atualize aqui o que mudou (seções "Estado" e "Próximos passos") no mesmo push.

## O que é

Emulador pessoal para **um aparelho só: Galaxy Z Fold 6** (Snapdragon 8 Gen 3, arm64). Fork do Lemuroid, em Kotlin/Compose e C++.
Consoles: GB, GBC, GBA, DS e 3DS. Uso principal: jogar Pokémon.

## O que o dono do projeto quer

- Abrir e jogar: nada de configurar controles, transparência ou opções técnicas.
- Visual de console de verdade, começando pelo GBA roxo; botões que afundam e vibram; biblioteca imersiva.
- Aproveitar o dobrável em todas as posições.
- Coleção por ano de lançamento. Em cada par de Pokémon, o jogo principal vem primeiro (X antes de Y, Gold antes de Silver, HeartGold antes de SoulSilver).
- **Nada em nuvem.** O backup dos saves fica só no celular.
- Switch ficou de fora de propósito.
- Ele só usa o celular: a entrega é sempre o **link direto do APK**, com resposta curta em português. Ele manda prints rabiscados com o que quer mudar.
- Ele se incomoda com espera: junte as mudanças em uma compilação só.
- Não montar emulador de Android no GitHub Actions para tirar prints das telas; já atrasou muito. Testar a lógica fora do app e entregar o APK.
- Dizer com clareza o que não foi testado no aparelho.

## Compilar e entregar

- Não dá para compilar Android localmente. Cada push na `master` gera o APK no GitHub Actions (5 a 8 min) e publica a Release `v0.1.N`, com `indigo-0.1.N.apk`.
- `tools/wait-build.sh` espera a compilação e mostra os erros (precisa do `gh`). Depois confira se a última Release aponta para o seu commit:
  `gh api repos/macciel07/lemuroid/releases/latest --jq '.tag_name+" "+.target_commitish, .assets[].browser_download_url'`
- `[skip ci]` na mensagem do commit evita compilar. Mudança só em `.md` também não compila.
- **Nunca trocar `debug.keystore`**: sem essa chave, a atualização não instala por cima.
- Os motores vêm de `Swordfish90/LemuroidCores`, em commit fixo no workflow: gambatte, mgba, melonds, azahar. Motor novo precisa entrar no `sparse-checkout`, na conferência do APK do workflow e em `ConsoleKind`.
- Textos em inglês (`values`) e português (`values-pt-rBR`), sempre nos dois.

## Mapa do código

A = `lemuroid-app/src/main/java/com/swordfish/lemuroid/app/`, N = `libretrodroid/src/main/cpp/`

| Assunto | Onde |
|---|---|
| Consoles suportados, telas, rewind | `A/mobile/feature/look/ConsoleKind.kt` |
| Cor da carcaça, cor da imagem, velocidade do acelerar | `A/mobile/feature/look/Look.kt` |
| Posição de telas e botões (1 tela / 2 telas) | `A/mobile/feature/game/console/ConsoleLayout.kt`, `TwoScreenLayouts.kt` |
| Desenho da carcaça e dos botões, abertura | `ConsoleShell.kt`, `ConsoleControls.kt`, `ConsoleBoot.kt` (mesma pasta) |
| Menu de dentro do jogo | `A/mobile/feature/gamemenu/` |
| Biblioteca (palco, estante, capas, anos) | `A/mobile/feature/library/` |
| Página do jogo e tela de troca | `A/mobile/feature/gamepage/` |
| Leitura de saves de Pokémon e trocas | `A/shared/pokemon/` |
| Backup local, tempo jogado | `A/shared/backup/SaveBackup.kt`, `A/shared/game/PlayTime.kt` |
| Ajustes padrão de cada motor | `retrograde-app-shared/.../lib/library/GameSystem.kt` |
| Contornos do Pokémon XY/ORAS desligados | `A/shared/game/PictureFixes.kt` |
| Laço do jogo, som, ritmo | `N/libretrodroid.cpp`, `audio.cpp`, `framemeter.h` |
| Efeitos do 3DS em segundo plano | `N/backgroundshaders.cpp` |
| Leitura dos jogos | `N/vfs/vfs.cpp` |

O jogo roda em outro processo (`:game`). O menu roda nesse mesmo processo, e a biblioteca no principal: os dois só conversam por arquivos e pelo resultado da Activity.

## Decisões que não são óbvias

**3DS (Azahar, OpenGL ES)**
- As travadas do Pokémon Sun não eram resolução. Cada combinação nova de efeitos era compilada com o jogo parado. `BackgroundShaders` troca funções do GL que o motor pede, compila em 2 threads e pula o desenho até ficar pronto. Ficam salvos em `saves/Azahar/shaders/indigo/`.
- O motor lê o jogo aos pedacinhos; a leitura direta com `pread64` evita várias chamadas por pedaço.
- Dois quadros por imagem só quando sobra tempo (`FrameMeter::recent`), senão o jogo dá trancos.
- O som tem reserva de 16 quadros (`PATIENT_LATENCY_SETTINGS`) e desacelera um pouco em vez de picotar.
- Sem rewind: o estado é pesado demais.
- Códigos "sem contorno" de Sun/Moon têm relatos de travar o jogo; não usar.
- A tela **Ajustes avançados** do menu mostra o diagnóstico: média, pior quadro, travadas, efeitos novos e faltando. Ideias ainda não tentadas: desligar `citra_shaders_accurate_mul` e usar Vulkan (o app só cria OpenGL).

**Imagem e telas**
- Motores de 2D só usam múltiplos inteiros. O 3DS usa escala livre e resolução 4x.
- DS e 3DS chegam como uma imagem alta só; `ConsoleKind.parts` corta.
- No 3DS com o Fold deitado, Start e Select ficam sob os botões A/B/X/Y para a tela de toque crescer.

**Capas**
- A coleção do libretro renomeia arquivos e o banco do app guarda nomes velhos. `assets/moved-covers.tsv` corrige; refazer com `tools/moved-covers.py`.
- Datas de lançamento: `tools/release-dates.py`.

**Trocas de Pokémon**
- Funcionam como um cabo: troca um do time de cada save, **só dentro da mesma geração, da 1ª à 5ª**. O 3DS é só leitura.
- Depois de uma troca, o estado automático dos dois jogos é apagado, porque traria o time antigo de volta. Por isso o jogo abre do último save feito no menu dele. A tela avisa antes, e a última troca pode ser desfeita enquanto os saves não mudarem.
- Saves danificados ou de jogos modificados são recusados na leitura.
- Recusados: ovo, Pokémon com carta, item que o outro jogo não tem, e formas que o outro jogo nunca viu.
- Só versões ocidentais na 1ª e 2ª geração.

## Testes que rodam fora do celular

- `tools/tests/pokemon/run.sh 3`: cria saves com o PKHeX, lê e troca com o código do app, e o PKHeX confere. O normal é "0 problemas" e 4 diferenças de leitura, todas de X/Y. `run.sh data` refaz `assets/pokemon/data.txt`.
- `tools/tests/native/run.sh`: efeitos em segundo plano e leitura direta.
- `python3 tools/tests/layout/one-screen.py` e `two-screens.py`: procuram botões sobrepostos. O aviso do DS em `classic` (folga pequena entre rewind, fast e start) já é conhecido.

Rode o teste do assunto em que mexeu antes de compilar.

## Estado (v0.1.26, 01/01/2027)

Pronto: cinco consoles, biblioteca por ano, página do jogo, menu novo, trocas da 1ª à 5ª geração, rewind, acelerar 2x a 4x, backup local diário, zip e 7z.

Falta a confirmação dele no aparelho:
- se o Pokémon Sun ficou liso e se o som do X/Y parou de picotar;
- se a página do jogo, a tela de troca e o menu novo aparecem bem no Fold;
- se os saves de DS e 3DS são achados pela página do jogo (o caminho foi deduzido do código).

## Próximos passos conversados

1. **Pokébank offline:** caixa dentro do app para guardar Pokémon e levar só para frente: 3ª → 4ª → 5ª → 6ª → 7ª, convertendo o formato como os jogos oficiais. Exige gravar nos saves de 3DS. Oferecido, sem resposta ainda.
2. **Mais consoles:** ele perguntou por PS2. O Lemuroid original já suporta PS1, PSP, N64, GameCube e PS2 (ARMSX2; precisa de BIOS do próprio dono). Ordem sugerida: PSP e PS1, depois GameCube, PS2 por último. Cada um precisa de controles, carcaça, capas e anos. Falta ele escolher quais, e se vêm antes do Pokébank.
