# Extinction Protocol: plano de jogo

Levantamento de 2026-12-23, a pedido do Felipe: o que falta para o jogo ficar divertido, com progressão, comandos gostosos
e cara de Dino Crisis 2. Junta o que a pesquisa diz, o que o código faz hoje e o que vai mudar, em ordem.

Marcação: **[decidido]** o Felipe já escolheu; **[proposta]** é minha e entra se ele não vetar; **[pergunta]** depende dele.

---

## 1. O que hoje tira a graça

Conferido no código e nas capturas, não é impressão.

| Problema | Onde aparece |
| --- | --- |
| **Não há curva.** A submetralhadora, melhor arma fabricável, custa 7 ferros e 4 redstones. O primeiro posto militar entrega uma arma pesada e um rifle tranquilizante garantidos | receitas de `bench/armory`, `loot_tables/chests/military_outpost.json` |
| **Não há objetivo.** O mod não tem uma conquista, missão ou aviso do que fazer a seguir | não existe pasta `advancements` |
| **Matar não rende nada além de carne.** Sem recompensa, o certo é fugir de tudo | tabelas de saque das criaturas |
| **A arma não confirma o acerto.** Sem marca de acerto, sem tranco na imagem, sem aviso de abate | `FirearmHits`, `FirearmsClient` |
| **O gatilho engole cliques.** Clicar um instante antes da cadência liberar não faz nada | `FirearmItem.use` devolve `fail` no intervalo |
| **Botões fora do padrão.** Atira no botão direito, não existe mira e a recarga é no B | `FirearmItem.use`, `FirearmsClient.RELOAD` |
| **Não há defesa ativa.** Contra o bote só resta andar de lado | não existe esquiva |
| **Morrer é voltar ao ponto inicial do mundo** e atravessar a selva pelado | regra do vanilla |
| **A interface é a do jogo errado.** O eletrocardiograma é do primeiro Dino Crisis; no segundo a tela é quase limpa | `client/hud` ao lado das imagens do DC2 |
| **Texto e aviso do Minecraft por cima** ("New Recipes Unlocked!", tutorial de WASD) quebram o clima | capturas `hud-*.png` |

## 2. O que a pesquisa ensina, e a regra que sai disso

1. **No DC2, enfrentar compensa.** O ponto por abate, o combo por área e o bônus de sair ileso fazem o jogador querer a
   luta em vez de evitá-la [1][2][3]. O terminal é o alívio: salva, cura e vende, e aparece com frequência [2][3].
   *Regra: todo combate paga, e o lugar de gastar está sempre à vista.*
2. **Do que o DC2 foi criticado:** dinossauro fraco em fluxo constante, bicho que pula do mato sem aviso, vai e volta
   atrás de chave, combate repetitivo [1][2][3][4]. *Regra: menos bichos e mais perigosos, todo ataque anunciado, nada de
   buscar chave.*
3. **Do que o ARK foi criticado:** domar é a parte mais gostosa e a que mais desperdiça tempo; as primeiras 5 a 10 horas
   são sofridas e sem objetivo [5][6]. *Regra: captura em segundos de tensão, nunca em minutos de espera, e um objetivo
   claro desde o primeiro minuto.*
4. **O ritmo do Left 4 Dead:** a tensão sobe com o dano levado e os inimigos mortos por perto; no pico segura 3 a 5
   segundos, depois dá 30 a 45 segundos de respiro antes de subir de novo [7]. *Regra: medo precisa de pausa. O jogo mede
   a tensão e decide quando a selva cala.*
5. **Metas curtas dentro de metas longas:** dez tarefas de dez abates funcionam melhor que uma de cem, e o jogador
   precisa saber quanto falta [8][9]. *Regra: três metas na tela do terminal, sempre uma que se cumpre em 10 minutos.*
6. **Só número maior cansa.** Quem só ganha atributo enche barra; quem ganha opção nova joga diferente [9][10].
   *Regra: cada degrau dá uma ferramenta que muda o jeito de jogar, e só depois um número.*
7. **Resposta do golpe:** pausa curta no impacto (uns 60 a 120 ms), tremor pequeno, som próprio para cada ação, efeito
   proporcional à força, e um botão para desligar [11][12]. Em excesso, irrita [12]. *Regra: o efeito cresce com o peso do
   bicho e da arma, e tudo tem ajuste.*
8. **Carnivores:** vento, cheiro e chamado são a caçada; a licença de caça vai abrindo bichos maiores [13][14]. *Regra: a
   paciência é outro jeito de vencer, com recompensa própria (troféu).*

## 3. O ciclo

| Escala | O que o jogador faz | O que o puxa de volta |
| --- | --- | --- |
| **30 segundos** | Nota o bicho → posiciona → atira ou esquiva → abate ou captura | o abate paga na hora, com o número na tela |
| **10 minutos** | Sai do terminal com três metas → limpa, captura ou caça → volta para gastar | munição acabando, meta quase pronta |
| **1 hora** | Sobe um nível de acesso → arma, equipamento ou vaga de esquadrão nova → alcança um lugar que antes matava | o próximo item aparece trancado na loja, com o que falta |
| **A campanha** | Descobre o que houve com a cidade e com o portal → base → Titanovenator → voltar ou ficar | os registros e o portal que ainda falha |

## 4. A progressão: cinco níveis de acesso **[proposta]**

Em vez de XP, o terminal lê a sua identificação militar. Cada nível se ganha **fazendo uma coisa nova**, nunca repetindo a
mesma, e cada um ensina uma mecânica do jogo.

| Acesso | Como se ganha | O que abre (jeito novo de jogar) | Onde você passa a aguentar ir |
| --- | --- | --- | --- |
| **1 · Desgarrado** | Começo: pistola, dois pentes, uma rede e o rastreador apontando para o terminal mais próximo | Terminal: cura, ponto de retorno, munição leve, rede leve | Margens de rio, campos de samambaia |
| **2 · Captor** | Capturar qualquer dinossauro | Escopeta, sedativo, rede de contenção, 1ª vaga do esquadrão, implante | Selva densa, de dia |
| **3 · Batedor** | Destruir um ninho numa zona infestada | Submetralhadora, 2ª vaga, montaria de combate, sensor no raptor | Selva à noite, brejo |
| **4 · Exterminador** | Abater ou capturar um grande predador | Metralhadora pesada, canhão sólido, placas de blindagem, 3ª vaga | Cidade em ruínas, território de T-Rex |
| **5 · Extinção** | Abrir o portal da cidade | Rifle antitanque, torre no Triceratops, acesso à base | Base e Titanovenator |

**Cada compra é uma escolha.** A moeda é a **amostra biológica** **[decidido]**: quanto mais perigoso o bicho, mais rende.
Capturar vivo rende mais que matar, para a doma nunca ser a opção pior. Valores de partida, para calibrar jogando:

| Rende | Amostras | | Custa | Amostras |
| --- | ---: | --- | --- | ---: |
| Compsognathus, Ornitholestes | 1 | | 32 munições leves | 4 |
| Velociraptor, Oviraptor, Pteranodon | 3 | | 8 cartuchos de escopeta | 5 |
| Utahraptor, Baryonyx, Inostrancevia | 8 | | Kit médico | 6 |
| Herbívoro grande | 5 | | Rede leve / de contenção | 3 / 15 |
| Allosaurus, Spinosaurus | 25 | | Escopeta | 40 |
| T-Rex, Giganotosaurus | 60 | | Submetralhadora | 90 |
| Captura | o dobro do abate | | Metralhadora pesada / canhão sólido | 220 / 260 |
| Ninho destruído | 40 | | Placas / torre | 120 / 300 |

**O que muda no que existe:** o saque dos postos deixa de dar arma pesada certa e passa a dar munição, amostras e peças.

## 5. Combate e resposta dos comandos **[proposta]**

Ordem do que mais muda a sensação para o que menos muda:

1. **Botões de jogo de tiro:** esquerdo atira, direito mira (aproxima, abre menos, anda mais devagar), R recarrega.
2. **O clique não se perde:** apertar até 150 ms antes da hora guarda o tiro.
3. **Marca de acerto:** risco branco no acerto, vermelho quando desequilibra, som seco próprio; no abate, o valor sobe na
   tela como o "300 PTS" do DC2.
4. **Esquiva** (toque duplo de lado, ou tecla): passo rápido de 3 blocos, com 0,3 s em que o bote não pega. Gasta fôlego;
   três seguidas cansam. É a resposta para o preparo do golpe, que já existe.
5. **Giro rápido de 180°**, marca da série, para fugir de quem vem por trás.
6. **Contra-ataque:** acertar o bicho na fase de preparo o derruba. O tempo certo vale mais que a arma cara.
7. **Peso:** a mira treme com o passo do T-Rex conforme a distância; pausa de 100 ms no corpo do bicho em golpe pesado;
   sangue na direção do tiro. Tudo com ajuste nas opções.
8. **Recarga que não prende:** correr ou trocar de arma cancela, e o que já entrou no pente fica.
9. **Segunda arma no mesmo botão** (DC2): facão que abre a mata e corta cipó, choque que paralisa, sinalizador que afasta.

## 6. Tensão: o diretor da selva **[proposta]**

Um medidor invisível por jogador, de 0 a 100. Sobe com dano levado, predador perto e abate próximo; cai quando nada o
ameaça. Ele **não inventa dinossauro do nada**, para não brigar com o comportamento realista: só decide *quando* os que já
estão por perto agem.

| Fase | O que a selva faz |
| --- | --- |
| **Respiro** (3 a 5 min; 40 s dentro de ninho) | O bando segue de longe. Pios, insetos, folhas |
| **Subida** | Os pássaros calam. Rastro fresco, vulto entre as samambaias, chamado respondido |
| **Pico** | O ataque. No máximo três atacantes ao mesmo tempo, os outros cercam |
| **Queda** | Quem sobrou recua. Volta o som ambiente, um registro ou terminal por perto |

Só zona infestada e cidade criam bichos, e sempre de uma saída visível: ninho, bueiro, portão rompido.

## 7. Para que serve cada dinossauro **[proposta]**

Domar só tem graça se cada um muda o que você consegue fazer. Um papel por espécie, tirado do que o animal real fazia:

| Espécie | No esquadrão ou montado |
| --- | --- |
| **Velociraptor** | Salta e prende a presa no chão; sensor nas costas mostra inimigos no mapa |
| **Utahraptor** | Montaria de emboscada: o bote alcança o que está em cima |
| **Allosaurus** | Morde e recua; em dupla, um segura a atenção do alvo e o outro corta |
| **T-Rex** | O rugido faz bicho menor largar a luta; a mordida atravessa blindagem |
| **Giganotosaurus** | Contra gigantes: cada corte sangra e soma |
| **Spinosaurus / Baryonyx** | Donos do rio: carregam você na água, mais rápido do que se nada; pescam sozinhos |
| **Inostrancevia** | Quase à prova de bala de frente; abre porta emperrada |
| **Triceratops** | Muro andante: leva a torre e segura a carga de frente |
| **Ankylosaurus** | Quebra rocha e parede; a clava aleija grandes predadores |
| **Stegosaurus** | Defesa de base: ninguém chega por trás |
| **Brontosaurus** | Base móvel: carga, plataforma e altura para atirar |
| **Gallimimus** | A fuga mais rápida em terra, com passageiro |
| **Pteranodon** | Reconhecimento: marca o que vê lá de cima |
| **Quetzalcoatlus** | Transporte do esquadrão pelo ar |
| **Ornitholestes** | Vigia noturno: avisa antes de você ouvir |
| **Oviraptor** | Farejador de ninhos e ovos |
| **Compsognathus** | Em bando, recolhe amostra e saque do chão |

## 8. Interface de Dino Crisis 2

O que as telas do jogo mostram, e o que a nossa vira.

| Elemento | No DC2 | Aqui |
| --- | --- | --- |
| **Vida** | Linha fina com um degrau, verde a vermelha, rótulo VITALITY, no alto à direita | Igual. Sai o eletrocardiograma. Some quando está cheia e não há ameaça |
| **Arma** | Caixa escura translúcida, silhueta verde e o número, embaixo à esquerda | Igual, com o pente e a reserva |
| **Pontos** | "300 PTS" grande, branco, inclinado, sobre o abate | As amostras ganhas, do mesmo jeito |
| **Contagem** | Dígitos verdes finos no alto | Tempo de zona infestada e de portal |
| **Arma pesada** | "FIRE" vermelho e um cartucho enchendo | Canhão, antitanque e torre montada |
| **Terminal** | Tela azul, caixa cinza na parede com teclado | Bloco 3D igual e tela azul de abas: SALVAR, CURAR, LOJA, METAS, ESQUADRÃO |
| **Tela limpa** | Fora de combate não há quase nada | Fome, fôlego e barra de itens aparecem só quando mudam |
| **Nomes de lugar** | Área nomeada ao entrar | Nome do lugar em letra inclinada ao cruzar o limite |
| **Avisos do Minecraft** | não se aplica | Somem ou viram mensagem de rádio no mesmo estilo |
| **Morte, menu e pausa** | Preto, letra branca condensada | Telas próprias, com o nome novo do mod |

## 9. Lugares humanos na selva

Do mais comum ao único. Todos tomados por raiz, cerca torta com corrente enferrujada e luz piscando:

- **Terminal de estrada:** poste, caixa cinza e tela azul acesa. É o farol do jogador à noite. **[decidido]**
- **Acampamento caído:** barracas, sangue, um registro, munição pouca.
- **Comboio parado:** caminhões e contêineres para subir e atirar de cima.
- **Ponte e torre de rádio:** vista alta; ligar a torre mostra terminais e zonas no mapa.
- **Posto militar** (existe): reformar com terminal, catraca e sala trancada por nível de acesso.
- **Zona infestada:** construção com ninho dentro, casca de ovo no caminho, ossada na entrada. **[decidido]**
- **Laboratório:** luz verde, tanques quebrados, corredor estreito.
- **A cidade em ruínas,** com nome próprio, loja, prefeitura, hospital, silo e o portal; os três sobreviventes que
  negociam moram ali. **[decidido]**
- **Base do Titanovenator** (existe).

## 10. História em uma linha por ato

1. Uma cidade inteira foi trazida para o Cretáceo pelo portal, com gente dentro. Você chega no resgate, e a volta quebra.
2. Os registros mostram que o portal não abriu uma vez: abre em ciclos, e alguma coisa grande passou junto.
3. A bióloga descobre o que os militares criaram. O Titanovenator está contido, por enquanto.
4. Para abrir o portal é preciso a energia da contenção. Abrir a saída solta o bicho.

## 11. O que está errado e precisa de conserto

- Telas e manual ainda falam do frio e da lore antiga.
- Só o Velociraptor tem modelo nosso. As outras 17 espécies usam o de outros mods, e quatro delas o corpo de outro bicho:
  Inostrancevia (dente-de-sabre), Utahraptor (Deinonychus), Brontosaurus (Diplodocus) e Oviraptor (Citipati).
- A rede não aparece sobre o bicho preso.
- Os testes de caça na floresta e de caçar jogador com fome falham de vez em quando.
- Nome do mod: textos já dizem Extinction Protocol; arquivos e título ainda não.
- Nada foi sentido por um jogador de verdade: tudo que é "gostoso" aqui precisa do Felipe jogando.

## 12. O que eu não faria

- **XP e árvore de habilidade no jogador:** é enchimento de barra; o nível de acesso faz o serviço.
- **Domar com relógio, imprint ou alimentação por hora:** é a queixa número um do ARK.
- **Espécie nova agora:** as 18 atuais ainda não têm papel nem modelo à altura.
- **Missão de escolta e busca de chave:** o que envelheceu mal no próprio DC2.

## 13. Ordem de trabalho

1. **Comandos e resposta** (seção 5, itens 1 a 5) e **HUD do DC2** (seção 8): todo minuto de jogo melhora.
2. **Amostras, terminal, loja e níveis de acesso** (seções 4 e 8): nasce a progressão.
3. **Zona infestada e diretor de tensão** (seções 6 e 9).
4. **Esquadrão, montaria de combate e equipamento** (seção 7).
5. **Cidade, sobreviventes, portal e história** (seções 9 e 10).
6. **Caçada:** vento, rastro, troféu.
7. **Modelos,** intercalados com tudo: um por etapa, com imagem para o Felipe aprovar.

---

## Fontes

Páginas abertas e resumidas por um leitor automático, salvo onde diz *resumo de busca* (não abri a página). GameFAQs e
MobyGames recusaram o acesso; por isso não há preços nem textos exatos das telas do DC2.

1. [Dino Crisis 2, Wikipedia](https://en.wikipedia.org/wiki/Dino_Crisis_2)
2. [Dino Crisis 2 Review, Gaming History 101](https://gaminghistory101.com/2014/08/13/dino-crisis-2-review/)
3. [The Haunted Hoard: Dino Crisis 2, The Game Hoard](https://thegamehoard.com/2019/10/12/dino-crisis-2-ps1/)
4. [Dino Crisis 2, GameCritics](https://gamecritics.com/brad-gallaway/1458/)
5. [ARK: Survival Evolved review, PC Gamer](https://www.pcgamer.com/ark-survival-evolved-review) (resumo de busca)
6. [ARK review, Destructoid](https://www.destructoid.com/reviews/review-ark-survival-evolved/) (resumo de busca; de onde
   vem a frase das primeiras 5 a 10 horas o resumo não diz com certeza)
7. [The AI Systems of Left 4 Dead, Michael Booth](https://www.readkong.com/page/the-ai-systems-of-left-4-dead-michael-booth-valve-9664541)
   (transcrição dos slides; [original da Valve](https://cdn.fastly.steamstatic.com/apps/valve/2009/ai_systems_of_l4d_mike_booth.pdf))
8. [Short vs. Long-Term Progression, Game Developer](https://www.gamedeveloper.com/design/short-vs-long-term-progression-in-game-design)
9. [The Fundamentals of Game Progression, Game Developer](https://gamedeveloper.com/design/the-fundamentals-of-game-progression)
10. [Dissecting Progress, Game Developer](https://gamedeveloper.com/design/dissecting-progress)
11. [Screen shake and hit stop, DEV Community](https://dev.to/saltmire/godot-4-screen-shake-and-hit-stop-in-one-script-11eh)
    (resumo de busca; o número de 60 a 120 ms é regra prática de um autor)
12. [Squeezing more juice out of your game design, Game Developer](https://gamedeveloper.com/design/squeezing-more-juice-out-of-your-game-design-)
13. [Carnivores: Dinosaur Hunter, Kotaku](https://kotaku.com/games/carnivores-dinosaur-hunter) (resumo de busca)
14. [Carnivores review, GameSpot](https://www.gamespot.com/pc/action/carnivores/review.html) (resumo de busca)

As telas do DC2 foram estudadas em 16 capturas da página da loja Steam, que ficam fora do repositório. Tempo de
esquiva, tolerância do clique, preços e recompensas são números meus, de partida: a pesquisa não deu valores para eles.
