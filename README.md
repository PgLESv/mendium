# Mendium

Correções e otimizações para servidores com muitos mods, sem mudar o funcionamento deles. Só o servidor precisa ter.

Baixe em *Releases* o jar do seu loader e da sua versão: `mendium-<loader>-<minecraft>-<versão do mod>.jar`.

| Correção (`config/mendium.properties`) | O que faz | 1.21.1 | 1.20.1 |
|---|---|---|---|
| `apoli_ponto_de_spawn` | Apoli/Origins só confere a cama de quem tem poder que muda o spawn. Antes, mods que perguntam o spawn (ex.: Anarchy RPG) carregavam o chunk da cama | Fabric | não |
| `reforco_zumbi` | Zumbi chamando reforço não carrega chunk na marra | sim | sim |
| `comparador_espera_chunk` | Spawner, vault e baú não esperam o chunk vizinho terminar de carregar | sim | sim |
| `cache_estruturas` | Guarda em `cache/mendium/` as estruturas antigas já convertidas | sim | não (sem ganho) |
| `ottyg_ticks_repetidos` | OTTYG Tick Fix 1.1.0 inteiro (filtro ao carregar e limpeza ao salvar) | sim | sim |
| `log` | Mostra no log o que foi corrigido | desligado | desligado |

Mudou o config: reinicie o servidor. Não use junto com o `ottyg-tick-fix` separado: ele já está aqui.

## Diferenças de comportamento

- Reforço de zumbi não nasce em chunk que ainda não carregou.
- Comparador em chunk que ainda está carregando não recebe aquele aviso (o jogo já faz isso com chunk descarregado).
- O resto devolve o mesmo resultado, só que sem travar.

## Compilar

JDK 21. `./gradlew build` gera os jars em `targets/<alvo>/build/libs/`.

Versão nova = uma pasta em `targets/` com `gradle.properties`; o que mudou no jogo vai em `src/mc<versão>/`.

## Lançar uma versão

```
git tag v0.2.0
git push origin v0.2.0
```

O GitHub Actions compila todos os alvos de `targets/`, confere os mixins e publica a release com um jar por alvo.
A versão do mod vem da tag. Alvo novo entra na release sozinho.

## Testar

- Fabric: `./gradlew :fabric-1.21.1:gametestJar`, e rode o servidor com esse jar, o mod, a Fabric API, o módulo
  `fabric-gametest-api-v1` e `-Dfabric-api.gametest`. Com uma correção desligada no config, o teste exige que a travada apareça.
- Forge/NeoForge: `./gradlew :neoforge-1.21.1:runAudit` falha se algum mixin não achar o alvo.
