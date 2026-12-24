# Extinction Protocol: plano de jogo

Levantamento de 2026-12-23, a pedido do Felipe: o que falta para o jogo ficar divertido, com progressão, comandos gostosos
e cara de Dino Crisis 2. Junta o que a pesquisa diz, o que o código faz hoje e o que vai mudar, em ordem.

**O norte, nas palavras do Felipe:** "não quero arcade [...] o que eu gosto é da vibe da selva do Dino Crisis, com
estruturas futurísticas em alguns aspectos, misturado com a parada de ter animais realistas [...] é mais a pegada de tipo
ser caçado numa selva". Quando algo aqui brigar com isso, isso ganha. Sem ponto, sem combo, sem número pulando na tela.

**Decidido em 2026-12-23:** arma de fogo se compra no terminal; quem morre volta ao último terminal com o equipamento e
deixa metade das amostras no corpo; primeira pessoa, com tecla para a câmera por cima do ombro; projeto da árvore abre
estudando o bicho; monstro do Minecraft só embaixo da terra; no equilíbrio, **mais Extinction**: caçada, território, ruínas
e portal pesam mais que fazenda e automação.

Marcação: **[decidido]** o Felipe já escolheu; **[proposta]** é minha e entra se ele não vetar.

---

## 1. O que hoje tira a graça

Conferido no código e nas capturas, não é impressão.

| Problema | Onde aparece |
| --- | --- |
| **Não há curva.** A submetralhadora, melhor arma fabricável, custa 7 ferros e 4 redstones. O primeiro posto militar entrega uma arma pesada e um rifle tranquilizante garantidos | receitas de `bench/armory`, `loot_tables/chests/military_outpost.json` |
| **Não há objetivo.** O mod não tem uma conquista, missão ou aviso do que fazer a seguir | não existe pasta `advancements` |
| **O perigo não rende nada além de carne.** Chegar perto de um predador nunca compensa | tabelas de saque das criaturas |
| **O Minecraft sumiu do próprio jogo.** Nenhum bioma cretáceo tem monstro, nem embaixo da terra: não há pólvora para munição, linha para rede, nem pérola do End para chegar ao dragão | `worldgen/biome/*.json`, todos com `spawners` vazios |
| **A tela entrega o caçador.** O aviso "2 predators on your trail" e as setas na mira acabam com o medo | `ThreatHud` |
| **Você não tem cheiro nem faz barulho.** O predador só usa visão e distância; andar contra o vento ou agachado não vale nada na caçada | IA de caça |
| **O tiro não se sente no bicho.** O sangue não sai de onde a bala entrou e o ferimento não muda o jeito de andar | `FirearmHits`, `FirearmsClient` |
| **O gatilho engole cliques.** Clicar um instante antes da cadência liberar não faz nada | `FirearmItem.use` devolve `fail` no intervalo |
| **Botões fora do padrão.** Atira no botão direito, não existe mira e a recarga é no B | `FirearmItem.use`, `FirearmsClient.RELOAD` |
| **Não há defesa ativa.** Contra o bote só resta andar de lado | não existe esquiva |
| **Morrer é voltar ao ponto inicial do mundo** e atravessar a selva pelado (resolvido em D75) | regra do vanilla |
| **A interface é a do jogo errado.** O eletrocardiograma é do primeiro Dino Crisis; no segundo a tela é quase limpa | `client/hud` ao lado das imagens do DC2 |
| **Texto e aviso do Minecraft por cima** ("New Recipes Unlocked!", tutorial de WASD) quebram o clima | capturas `hud-*.png` |

## 2. O que a pesquisa ensina, e a regra que sai disso

1. **No DC2, enfrentar compensa e o terminal é o alívio:** salva, cura e vende, e aparece com frequência [2][3]. O placar
   que faz isso lá é arcade e fica de fora. *Regra: o que paga é o risco de chegar no corpo e tirar a amostra, e a luz de
   um terminal é o lugar seguro.*
2. **Do que o DC2 foi criticado:** dinossauro fraco em fluxo constante, bicho que pula do mato sem aviso, vai e volta
   atrás de chave, combate repetitivo [1][2][3][4]. *Regra: menos bichos e mais perigosos; quem presta atenção percebe o
   ataque antes; nada de buscar chave.*
3. **Do que o ARK foi criticado:** domar é a parte mais gostosa e a que mais desperdiça tempo; as primeiras 5 a 10 horas
   são sofridas e sem objetivo [5][6]. *Regra: captura em segundos de tensão, nunca em minutos de espera, e um objetivo
   claro desde o primeiro minuto.*
4. **O caçador do Alien: Isolation não trapaceia:** o jogo sabe onde você está, mas só aponta a região; o bicho tem que te
   achar com os próprios sentidos. A busca começa larga e vai apertando em volta do último lugar suspeito, e quando a
   ameaça passa muito tempo por perto ele se afasta [15][16]. *Regra: predador nunca "sabe". Se achou você, foi por
   cheiro, som ou visão, e dava para ter evitado.*
   **No Rain World** o bicho tem a vida dele, sem rota fixa: procura comida, território e abrigo, e você está no meio da
   cadeia [17]. *Regra: o mundo anda sem você.*
   **O ritmo do Left 4 Dead:** a tensão sobe com o dano levado e os inimigos mortos por perto; no pico segura 3 a 5
   segundos, depois dá 30 a 45 segundos de respiro antes de subir de novo [7]. *Regra: medo precisa de pausa. O jogo mede
   a tensão e decide quando a selva cala.*
5. **Metas curtas dentro de metas longas:** dez tarefas de dez abates funcionam melhor que uma de cem, e o jogador
   precisa saber quanto falta [8][9]. *Regra: três metas na tela do terminal, sempre uma que se cumpre em 10 minutos.*
6. **Só número maior cansa.** Quem só ganha atributo enche barra; quem ganha opção nova joga diferente [9][10].
   *Regra: cada degrau dá uma ferramenta que muda o jeito de jogar, e só depois um número.*
7. **Resposta do golpe:** pausa curta no impacto (uns 60 a 120 ms), tremor pequeno, som próprio para cada ação, efeito
   proporcional à força, e um botão para desligar [11][12]. Em excesso, irrita [12]. *Regra: o efeito cresce com o peso do
   bicho e da arma, e tudo tem ajuste.*
8. **Carnivores:** vento, cheiro e chamado são a caçada; a licença de caça vai abrindo bichos maiores [13][14]. *Regra:
   vale para os dois lados. Você caça assim, e é caçado assim.*

## 3. O fluxo do jogo: três jogos que se alimentam **[decidido]**

O Felipe quer algo único, com ficção científica e liberdade, em que o Minecraft seja **parte do jogo e não só o motor**,
como no Cobblemon: lá a árvore de fruta vira bola, e o metal do Minecraft (cobre, ferro, ouro, diamante) decide a força
dela [19]. Aqui o jogador tem sempre três tipos de objetivo abertos, e cada um precisa do outro.

| | Objetivos | O que entrega para os outros |
| --- | --- | --- |
| **Minecraft** | Ferro, diamante, encantamento, Nether, dragão, construir, plantar, automatizar | O metal e a energia de todo projeto; o Nether e o End abrem os dois últimos níveis da árvore |
| **Extinction** | Estudar os 18 animais, abrir a árvore de biotecnologia, tomar território, descobrir o que houve com o portal | Itens que melhoram a mineração, a fazenda, a viagem e a luta contra o dragão |
| **Seu** | Base, rancho, criação e genética, esquadrão, troféus | O motivo de voltar todo dia |

**A regra do mapa: em cima é dos dinossauros, embaixo é do Minecraft.** A superfície não tem monstro à noite: o perigo do
escuro é o Velociraptor. Nas cavernas estão Creeper, aranha, esqueleto e Enderman. Descer é fugir de um medo para outro.

### O que cada atividade do Minecraft vira no Cretáceo
| Atividade | O que muda |
| --- | --- |
| **Minerar** | Minério novo no fundo, a **cronita**, que só existe perto do diamante e onde o tempo rasgou. O Ankylosaurus montado abre túnel |
| **Madeira** | Araucária dá **resina**. O Brontosaurus derruba e carrega |
| **Plantar** | **Fibra de cicadácea** no lugar da linha; o Triceratops ara; esterco aduba |
| **Criar bicho** | Não há vaca nem ovelha: o rancho é de dinossauro. Ovo, couro e carne saem dele |
| **Pescar** | O Baryonyx pesca sozinho |
| **Explorar** | Gallimimus em terra, Spinosaurus no rio, pterossauro no ar; estruturas do Minecraft e pedaços do futuro no caminho |
| **Encantar e poções** | Continuam. Arma de fogo e traje aceitam encantamento |
| **Nether** | Pó de blaze faz munição incendiária; a netherita entra na blindagem pesada |
| **End** | O dragão se enfrenta montado no Quetzalcoatlus. O olho do End estabiliza a cronita, e com ela o portal |

### A árvore de biotecnologia
Nada de ponto por nível, como no engrama do ARK. **Cada animal ensina uma tecnologia, tirada do que o corpo dele faz de
verdade.** O jogador estuda o bicho (Analisador e amostras daquela espécie), o projeto abre, e ele fabrica na bancada com
o material do animal **mais** o metal do Minecraft. Quer blindagem? Alguém precisa resolver um Ankylosaurus.

É isso que dá motivo a cada caçada, e muitas dispensam matar: a amostra pode sair de um bicho capturado, dormindo ou de
carcaça que outro deixou.

| Animal | O que o corpo dele ensina | O que você fabrica |
| --- | --- | --- |
| **Compsognathus** | Come o que acha, vive em grupo | Coletor: recolhe itens em volta |
| **Ornitholestes** | Olho enorme, vida noturna | Visão noturna; lanterna vermelha que não denuncia |
| **Velociraptor** | Garra curva que prende | Faca de garra; gancho de escalada |
| **Oviraptor** | Choca e cuida do ninho | Incubadora; ovos eclodem melhor |
| **Gallimimus** | Tendão que guarda energia | Botas de corrida; cabo de captura mais forte |
| **Utahraptor** | Emboscada | Traje de folhagem; silenciador |
| **Baryonyx** | Focinho e garra de pescador | Arpão; rede automática |
| **Spinosaurus** | Focinho que sente pressão na água | **Rastreador de movimento** |
| **Pteranodon** | Membrana leve | Planador |
| **Quetzalcoatlus** | Osso oco, salto de decolagem | Sela de voo longo; carga aérea |
| **Triceratops** | Escudo ósseo | Escudo; suporte de torre |
| **Stegosaurus** | Espinhos que furam fundo | Munição de fragmentação; armadilha de espinho |
| **Ankylosaurus** | Osso dentro da pele | Placa composta para você e para eles; broca |
| **Brontosaurus** | Corpo que aguenta peso | Alforje grande; plataforma nas costas |
| **Allosaurus** | Dente que corta e solta | Munição que sangra |
| **Giganotosaurus** | Ferida que não fecha | Lâmina serrilhada; ponta de broca |
| **Inostrancevia** | Couro que segura bala | Traje pesado |
| **Tyrannosaurus** | Mordida que esmaga osso; o melhor faro | Munição que ignora blindagem; neutralizador de cheiro |

Alguns pares ligam por evidência (faro do T-Rex, sensores do Spinosaurus, osteodermo do Ankylosaurus); outros são
invenção a partir do jeito do bicho, e o Analisador vai dizer qual é qual.

**Cinco níveis, presos ao avanço no Minecraft:**

| Nível | Precisa de | Caçar | Sumir | Domar | Equipar o bicho | Base e fenda |
| --- | --- | --- | --- | --- | --- | --- |
| **I** | Ferro, cobre | Faca de garra, isca | Traje de folhagem | Rede leve, apito | Sela, alforje, arado | Paliçada, armadilha, receptor |
| **II** | Ouro, redstone | Silenciador, mira, munição que sangra | Rastreador, lanterna vermelha | Rede de contenção, implante, incubadora | Sela de combate, farol, coletor | Cerca elétrica, sirene, holofote |
| **III** | Diamante, cronita | Munição perfurante, fragmentação | Neutralizador de cheiro, visão noturna | 2ª e 3ª vaga do esquadrão, genética | Placas, broca, plataforma | Gerador, **terminal próprio**, torre sentinela |
| **IV** | Nether | Incendiária, granada de choque | Traje pesado | Sela de voo longo | Torre montada, blindagem de netherita | Âncora: segura a fenda aberta |
| **V** | End | Munição de cronita | Camuflagem ativa | Estase de bolso | Escudo de fase | Portal estável entre os seus terminais, e o da cidade |

**Materiais novos, só dez:** fibra, resina, tendão, couro grosso, placa óssea, garra curva, dente serrilhado (já existe),
membrana, glândula e cronita. Três se processam na bancada: polímero (resina e carvão), liga óssea (placa e metal) e
circuito (cobre, ouro e redstone). Nada de graveto e lama.

**Arma de fogo continua se comprando no terminal** **[decidido]**; munição especial, silenciador, mira e pente são da
árvore.

### O que muda no mapa enquanto você joga
- **Dono de território.** Toda região tem o bando ou o grande predador que a marca. Tirou o dono, outro ocupa: some o
  T-Rex, descem os Allosaurus; somem os raptores, os Compsognathus se espalham. Um dinossauro seu de guarda marca o lugar,
  e bicho menor não entra.
- **Fenda.** De vez em quando o portal solta um pedaço do nosso tempo, **cortado reto como a estrada do diário**: meio
  laboratório, um comboio. Cai aceso e barulhento, com o melhor saque e os predadores que ouviram; depois apaga; depois
  vira ninho. É evento, não obrigação.
- **Rastro.** Luz, barulho e cheiro chamam. Base escondida na copa e fortaleza com cerca elétrica valem igual: a escolha é
  de quem constrói.
- **Terminal.** Existe em ruína, e a partir do nível III você **fabrica o seu** e põe na sua base.

### Um dia de jogo
Acorda na base, colhe fibra e dá de comer ao rancho. Falta diamante para o neutralizador de cheiro: desce com o
Ankylosaurus, luta com Creeper, acha cronita. Na volta o rio está quieto demais. Agacha, espera, e vê os raptores passarem
atrás de um Gallimimus. Segue o rastro, deixa que matem, espanta com um tiro e colhe a amostra que faltava para as botas.
Anoitece. A sirene da base toca.

| Escala | O que o jogador faz | O que o puxa de volta |
| --- | --- | --- |
| **30 segundos** | Ouve → para → descobre de onde vem → esconde, contorna ou atira primeiro | saber que tem alguma coisa ali |
| **10 minutos** | Uma meta do Minecraft e uma da caçada no mesmo passeio | a noite, a mochila, o cheiro de sangue |
| **1 hora** | Um projeto da árvore, que muda como a próxima hora vai ser | o projeto seguinte, com o que falta à vista |
| **A campanha** | Nether, dragão, cidade, portal, Titanovenator, na ordem que quiser até o portal | ir embora ou ficar; ficar continua sendo jogo |

## 4. Amostras e preços **[proposta]**

A moeda é a **amostra biológica** **[decidido]**: quanto mais perigoso o bicho, mais rende. Ela **não cai sozinha**: você
se agacha sobre o corpo e colhe com a seringa por alguns segundos, de costas para a mata, com o cheiro de sangue chamando
quem estiver por perto. Capturar vivo rende mais que matar, para a doma nunca ser a opção pior. Valores de partida, para
calibrar jogando:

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

O saque dos postos deixou de dar arma e passou a dar munição, amostras e peças **[feito, D75]**.

**O que também custa amostra** **[feito, D75]**: tratar-se no terminal (1 a cada 5 de vida, mais 1 por ferida aberta) e
refazer um animal seu que morreu, a partir do implante (uma vez e meia o que ele rende, ou o que o corpo dele pesa; no
mínimo 4). Assim a amostra tem três destinos que disputam entre si: arma, cura e bicho. A pistola custa 12, e o primeiro
terminal credita 15.

### O poder faz barulho **[decidido]**
O jogo pede medo e pede poder, e um mata o outro se o poder for de graça. A regra que junta os dois: **tudo que é forte
chama atenção.** Dinossauro grande domado tem cheiro, som e fome; arma pesada se ouve de longe. Eles resolvem o que está
na frente e atraem o que é maior. Por isso amostra, ninho e interior de ruína continuam sendo coisa de quem anda a pé e
quieto. A loja mostra o **Barulho** de cada arma ao lado do dano.

## 5. Combate e resposta dos comandos **[proposta]**

Ordem do que mais muda a sensação para o que menos muda:

1. **Botões de jogo de tiro:** esquerdo atira, direito mira (aproxima, abre menos, anda mais devagar), R recarrega.
2. **O clique não se perde:** apertar até 150 ms antes da hora guarda o tiro.
3. **O acerto se lê no bicho, não na tela:** sangue saindo do ponto e na direção do tiro, o corpo que falha a passada, o
   ganido. Ferido na perna, manca; fugindo ferido, deixa rastro de sangue que dá para seguir.
4. **Esquiva** (toque duplo de lado, ou tecla): passo rápido de 3 blocos, com 0,3 s em que o bote não pega. Gasta fôlego;
   três seguidas cansam. É a resposta para o preparo do golpe, que já existe.
5. **Giro rápido de 180°**, marca da série, para fugir de quem vem por trás.
6. **O tiro na hora do bote** derruba o bicho no ar. O sangue-frio vale mais que a arma cara.
7. **Peso:** a mira treme com o passo do T-Rex conforme a distância; pausa de 100 ms no corpo do bicho em golpe pesado;
   tudo com ajuste nas opções.
8. **Recarga que não prende:** correr ou trocar de arma cancela, e o que já entrou no pente fica.
9. **Segunda arma no mesmo botão** (DC2): facão que abre a mata e corta cipó, choque que paralisa, sinalizador que afasta.

## 6. Ser caçado **[proposta]**

O coração do jogo. O predador procura você com os sentidos do animal real, e você tem como enganar cada um.

| Sentido | O que entrega você | O que você faz |
| --- | --- | --- |
| **Faro** | O cheiro desce com o vento, num cone; sangue, carne crua e ferida alcançam bem mais longe | Andar contra o vento; atravessar água apaga o rastro; esterco e lama cobrem o cheiro |
| **Ouvido** | Correr, quebrar bloco, tiro. A selva fica quieta com o tiro, e os grandes vêm ver | Agachar; faca e besta; usar o barulho para atrair |
| **Visão** | Movimento em campo aberto, lanterna à noite | Ficar parado na samambaia alta, atrás de tronco |
| **Memória** | Ele vai até onde viu, ouviu ou cheirou você por último, e procura em volta | Sair dali em silêncio |

**Como você sabe que está sendo caçado, sem nada na tela:** os insetos e pássaros calam; um pio de aviso; galho
quebrando do lado; pegada fresca por cima da sua; o vulto entre as folhas que some quando você olha. O **rastreador** de
mão mostra movimento, mas precisa ficar na mão no lugar da arma.

**Raptor caça em grupo de verdade:** um se mostra de frente, os outros chegam pelo lado. O T-Rex anuncia com o chão. O
Utahraptor espera em cima do caminho.

**O ritmo do medo.** Um medidor invisível, de 0 a 100, sobe com dano, perseguição e sangue, e cai na calma. Ele não cria
dinossauro do nada, para não brigar com o comportamento realista: só decide quando os que já estão por perto agem.

| Fase | O que a selva faz |
| --- | --- |
| **Respiro** (3 a 5 min) | O bando segue de longe, sem atacar |
| **Subida** | Silêncio, rastro fresco, vulto, chamado respondido |
| **Pico** | O ataque. No máximo três ao mesmo tempo, os outros cercam |
| **Queda** | Quem sobrou recua e lambe a ferida. Os sons voltam |

**Zona infestada** é o território de um bando, com ninho: tem um número certo de animais, e eles defendem o ninho como
bicho, não em onda infinita. Limpou, ficou limpo até outro bando ocupar.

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
| **Perigo** | Nada avisa | Some o aviso de predador e as setas; ficam só como opção de acessibilidade |
| **Contagem** | Dígitos verdes finos no alto | Tempo de zona infestada e de portal |
| **Arma pesada** | "FIRE" vermelho e um cartucho enchendo | Canhão, antitanque e torre montada |
| **Terminal** | Tela azul, caixa cinza na parede com teclado | Bloco 3D e tela azul no mesmo espírito, com abas: SALVAR, CURAR, LOJA, METAS, ESQUADRÃO |
| **Tela limpa** | Fora de combate não há quase nada | Fome, fôlego e barra de itens aparecem só quando mudam |
| **Nomes de lugar** | Área nomeada ao entrar | Nome do lugar em letra inclinada ao cruzar o limite |
| **Avisos do Minecraft** | não se aplica | Somem ou viram mensagem de rádio no mesmo estilo |
| **Morte, menu e pausa** | Preto, letra branca condensada | Telas próprias, com o nome novo do mod |

## 9. Lugares humanos na selva

Do mais comum ao único. Todos tomados por raiz, cerca torta com corrente enferrujada e luz piscando:

- **Posto de estrada:** laje, luz verde, caixa cinza e tela azul acesa. É o farol do jogador à noite, e o mundo começa
  num deles. **[feito, D75]**
- **Acampamento caído:** barracas, sangue, um registro, munição pouca.
- **Comboio parado:** caminhões e contêineres para subir e atirar de cima.
- **Ponte e torre de rádio:** vista alta; ligar a torre mostra terminais e zonas no mapa.
- **Posto militar** (existe): reformar com terminal, catraca e sala trancada sem energia.
- **Zona infestada:** construção com ninho dentro, casca de ovo no caminho, ossada na entrada. **[decidido]**
- **Laboratório** futurista: luz verde, tanques quebrados, portas de aço que ainda abrem sozinhas.
- **A cidade em ruínas,** com nome próprio, loja, prefeitura, hospital, silo e o portal; os três sobreviventes que
  negociam moram ali. **[decidido]**
- **Base do Titanovenator** (existe).

## 10. História em uma linha por ato

1. Uma cidade inteira foi arrancada do nosso tempo pelo portal, com gente dentro. Você chega no resgate, e a volta quebra.
2. As fendas não pararam. Cada pedaço que cai traz um registro, e juntos eles contam o que o projeto tentou esconder.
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

- **Ponto de engrama por nível de personagem:** é enchimento de barra. A árvore abre com o que você estudou.
- **Ferramenta de pedra, graveto e lama:** a pegada primitiva é justamente o que não é para ser.
- **Domar com relógio, imprint ou alimentação por hora:** é a queixa número um do ARK.
- **Espécie nova agora:** as 18 atuais ainda não têm papel nem modelo à altura.
- **Missão de escolta e busca de chave:** o que envelheceu mal no próprio DC2.

- **Pontos, combo, placar, onda infinita:** o Felipe não quer arcade.

## 13. Ordem de trabalho

1. **Devolver o Minecraft ao mundo:** monstros nas cavernas, superfície só de dinossauro, materiais que faltavam.
2. **Comandos e tela** (seções 5 e 8): botões, mira, clique que não se perde, esquiva, câmera do ombro, tela limpa.
3. **Ser caçado** (seção 6): vento e faro, ouvido, memória, sons da selva, ritmo do medo. É a alma do jogo.
4. **Materiais, amostras e árvore de biotecnologia** (seção 3), níveis I e II primeiro, na tela do Analisador.
5. **Terminal, loja e morte** (seções 4 e 8).
6. **Territórios, ninho e fenda** (seção 3).
7. **Ruínas, cidade, sobreviventes, portal e história** (seções 9 e 10).
8. **Rastro no chão, troféu:** o outro lado da caçada.
9. **Esquadrão, montaria e equipamento** (seção 7), que são os níveis II a IV da árvore.
10. **Modelos,** intercalados com tudo: um por etapa, com imagem para o Felipe aprovar.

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

15. [The Perfect Organism: the AI of Alien Isolation, Game Developer](https://www.gamedeveloper.com/design/the-perfect-organism-the-ai-of-alien-isolation)
16. [Revisiting the AI of Alien Isolation, Game Developer](https://www.gamedeveloper.com/design/revisiting-the-ai-of-alien-isolation)
17. [Crafting the ecosystem of Rain World, Game Developer](https://gamedeveloper.com/design/crafting-the-complex-chaotic-ecosystem-of-i-rain-world-i-)
18. [Paleokin, Steam](https://store.steampowered.com/app/2751070/Paleokin/), o jogo que o Felipe citou: mundo infinito, assentamento, estações,
    doma. Serve de referência de liberdade, não de tom.

19. [How to Make Pokeballs in Cobblemon, Poke Legends](https://poke-legends.com/blog/how-to-make-pokeballs-cobblemon/) e
    [Cobblemon Crafting Recipes](https://poke-legends.com/blog/cobblemon-crafting-recipes/) (resumos de busca)
20. [Engram, ARK Wiki](https://ark.wiki.gg/wiki/Engram) (resumo de busca): ponto por nível gasto em receita

As telas do DC2 foram estudadas em 16 capturas da página da loja Steam, que ficam fora do repositório. Tempo de
esquiva, tolerância do clique, preços e recompensas são números meus, de partida: a pesquisa não deu valores para eles.
