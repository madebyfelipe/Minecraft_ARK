# Paleontologia: por que cada espécie se comporta assim

Regra (Felipe, 2026-12-23): todo comportamento parte do que se sabe do animal real. Cada linha diz o que há de evidência,
o que é inferência e o que o jogo faz com isso. Onde o Dino Crisis 2 e a ciência discordam, está escrito.

**Como ler.** *Evidência*: osso, pegada, ninho, conteúdo do estômago ou modelo biomecânico publicado. *Inferência*:
parente próximo ou animal vivo de vida parecida. *Escolha*: decisão de jogo, sem apoio direto.

## Velocidade

Um bloco é um metro; o jogador anda a 4,3 m/s e corre a 5,6. O JSON da espécie declara `gait` (passo e corrida, em m/s) e
o código converte (`core/motion/Gait`). Ninguém ganha velocidade por estar em bando.

| Espécie | Passo | Corrida | De onde vem a corrida |
| --- | ---: | ---: | --- |
| Tyrannosaurus | 1,3 | 8,0 | Evidência: simulação de Sellers e Manning 2007 [1] |
| Allosaurus | 1,5 | 9,4 | Evidência: a mesma simulação [1]; a análise de 2010 dá 4,5 a 10,7 |
| Velociraptor | 1,4 | 10,8 | Evidência: a mesma simulação, animal de 20 kg [1] |
| Compsognathus | 0,9 | 11,0 | A simulação dá 17,8 [1], valor que os autores acham excepcional; escolha: 11 |
| Gallimimus | 1,7 | 14,0 | Evidência: estimativas publicadas de 42 a 56 km/h, com modelos que vão de 11 a mais de 50 [2] |
| Giganotosaurus | 1,5 | 9,0 | Inferência: porte do T-Rex, perto do Allosaurus |
| Utahraptor | 1,3 | 8,5 | Inferência: dromeossauro pesado, mais lento que o Velociraptor |
| Baryonyx | 1,3 | 7,5 | Inferência |
| Spinosaurus | 1,1 | 5,0 | Inferência: pernas curtas e osso denso, corpo de água |
| Ornitholestes | 1,1 | 9,5 | Inferência |
| Oviraptor | 1,2 | 8,5 | Inferência |
| Inostrancevia | 1,2 | 8,0 | Inferência: corrida curta |
| Triceratops | 1,2 | 7,0 | Corrida lenta calculada em 4,2 a 4,4 [3]; fontes populares chegam a 9,7 |
| Stegosaurus | 1,0 | 4,5 | Inferência: perna da frente curta |
| Ankylosaurus | 0,9 | 3,0 | Inferência: corpo baixo e blindado |
| Brontosaurus | 1,6 | 4,5 | Evidência: saurópodes em marcha a uns 2 m/s, no máximo o ritmo de um corredor lento [4] |
| Pteranodon (no chão) | 0,8 | 3,0 | Inferência |
| Quetzalcoatlus (no chão) | 1,5 | 6,0 | Inferência: andava bem de quatro [5] |

**O corpo pesa.** Um terópode de toneladas não gira no lugar: quanto mais largo, menos graus por tick, e ele freia para
virar (`core/motion/Turning`). Correr em volta de um T-Rex funciona; correr em linha reta, não. Inferência, da inércia.

## Força: a massa do corpo

Quem encara, quem foge e quem é presa de quem sai da massa real (`mass`, em toneladas, na ficha da espécie), elevada a
2/3, e do tamanho dos grupos. Antes saía da caixa de colisão, e um Estegossauro valia quatro Alossauros.

| Espécie | Toneladas | Origem |
| --- | ---: | --- |
| Tyrannosaurus | 7,0 | Evidência: cerca de 7 pelos dois métodos de medir [21] |
| Spinosaurus | 7,4 | Evidência: o máximo de Sereno e outros 2022 [22] |
| Allosaurus | 2,0 | Média de 1,7; o maior exemplar, 2,3 [23] |
| Stegosaurus | 3,0 | O esqueleto mais completo dá 1,6 [24]; escolha: um adulto grande |
| Ankylosaurus | 6,0 | De 4,8 a 8 [25] |
| Triceratops | 7,0 | De 6 a 8 [26] |
| Quetzalcoatlus | 0,225 | Entre 0,2 e 0,25 na maioria dos estudos recentes [27] |
| Utahraptor | 0,4 | Estimativas de 0,28 a 0,78; não achei o artigo original |
| Velociraptor | 0,07 | O real pesava uns 0,02; escolha: o do jogo é maior |
| Animais de hoje (galinha, coelho, vaca) | 0,002; 0,002; 0,6 | Peso comum do bicho adulto (`VanillaMass`) |
| Giganotosaurus, Brontosaurus, Baryonyx, Gallimimus, Oviraptor, Pteranodon, Inostrancevia, Ornitholestes, Compsognathus | 7,0; 16; 1,5; 0,45; 0,035; 0,035; 0,3; 0,013; 0,003 | Valores correntes na literatura, ainda sem fonte conferida aqui |

O que sai disso, conferido em teste (`ConfrontationTableTest`): o T-Rex e o Tricerátopo se equivalem, e dois Tricerátopos
juntos o afastam; o Alossauro com fome enfrenta um Estegossauro sozinho, e saciado a cauda o põe para correr; quatro
Velociraptors não derrubam um Estegossauro adulto.

## Espécie por espécie

### Tyrannosaurus
- **Evidência:** o melhor olfato medido entre os dinossauros comparados, visão para a frente, mordida estimada em 35 a 57 kN; caudas de
  Edmontosaurus com mordida cicatrizada mostram que atacava presa viva; também comia carcaça [6][7].
- **No jogo:** fareja presa a 96 blocos, o maior raio de todos; a mordida passa por metade da armadura e derruba o
  escudo; come carcaça; anda só ou em casal. De barriga cheia, encara e avisa antes de atacar. Com fome, caça.
- **DC2:** lá ele persegue sem parar. Aqui desiste depois de 25 segundos: fôlego de animal grande.

### Giganotosaurus
- **Evidência:** dente de lâmina, de cortar. O parente Mapusaurus foi achado num leito com sete a nove indivíduos de idades
  diferentes e nenhum outro bicho [8].
- **No jogo:** a mordida faz sangrar; anda sozinho ou em dupla, às vezes adulto com jovem. Grupo por inferência do parente.

### Allosaurus
- **Evidência:** crânio que aguenta muito mais impacto do que a mordida fazia, daí a hipótese do golpe de machadinha
  (Rayfield 2001), contestada depois; abria a boca até uns 79° [9][10]. Vértebra de cauda com furo que casa com espinho de
  Stegosaurus, cicatrizado: brigaram, e o Allosaurus sobreviveu [11].
- **No jogo:** morde, corta e recua enquanto a presa sangra. Deixou de caçar em bando: a evidência é fraca. Só ou em casal.

### Velociraptor
- **Evidência:** olho de animal noturno (Schmitz e Motani 2011) [12]. O fóssil dos "dinossauros lutadores" mostra um deles
  agarrado a um Protoceratops. Caça em bando de lobo é contestada: os isótopos de um parente mostram jovens comendo outra
  coisa que os adultos, sinal de que ninguém os alimentava [13].
- **No jogo:** de dia dorme escondido, e passo sem agachar a até 7 blocos o acorda (correndo, 14). Com fome, caça a qualquer hora. Vários
  juntos são uma turba, não uma matilha: mordem, recuam e trocam de lugar.
- **DC2:** o animal real pesava uns 20 kg e tinha penas. O do jogo segue o modelo já aprovado: maior e de escamas. Também
  continua atacando quem vê, com fome ou sem. São as duas concessões ao Dino Crisis.

### Utahraptor
- **Evidência:** bloco de areia movediça com adulto e jovens juntos; corpo pesado, de emboscada.
- **No jogo:** grupos de dois a quatro, com jovens no meio; salta sobre a presa e corre menos que o Velociraptor.

### Spinosaurus e Baryonyx
- **Evidência:** osso denso, de quem afunda, e caça submersa em debate (Fabbri 2022) [14]. Baryonyx com escamas de peixe e
  osso de herbívoro jovem no estômago.
- **No jogo:** os dois vivem na beira, pescam e nadam bem. O Spinosaurus prefere peixe e, em terra, corre menos que o
  jogador: saia da água e ele fica para trás. Na água, ele nada mais depressa que uma pessoa.

### Inostrancevia
- **Evidência:** não é dinossauro. É um gorgonopsídeo do Permiano, uns 250 milhões de anos atrás, com caninos enormes. A corrida é inferência.
- **No jogo:** solitário, espreita, arranca por oito segundos e desiste.
- **DC2:** é de lá que ele vem, junto com os dinossauros; aqui o portal do tempo explica a mistura de eras.

### Ornitholestes e Compsognathus
- **Evidência:** o Compsognathus tinha um lagarto inteiro no estômago, engolido de uma vez [15].
- **No jogo:** o Ornitholestes, de olhos grandes, caça bicho miúdo à noite (inferência). O Compsognathus é diurno, foge de tudo e aparece quando
  há carcaça. Bando por escolha não tem fóssil que prove: aqui é gente demais atrás da mesma comida.

### Oviraptor
- **Evidência:** adultos fossilizados em cima dos próprios ovos, na posição de choco. Mandíbula forte; dieta provável de
  planta e bicho pequeno [16].
- **No jogo:** deixou de caçar o jogador. Sai do caminho e só investe quando se chega perto demais ou do filhote.
- **DC2:** o veneno cuspido é invenção de cinema. Saiu do jogo, com o antídoto.

### Triceratops
- **Evidência:** as lesões no escudo da cabeça combinam com chifre de outro Triceratops [17]. Adulto quase sempre é
  achado só; jovens, em grupo de pelo menos três [18].
- **No jogo:** adulto só ou em casal; os jovens andam em bandos de três a cinco. Encara de frente, com os chifres.

### Stegosaurus
- **Evidência:** a vértebra furada de Allosaurus; a cauda batia com força de sobra para isso [11].
- **No jogo:** não foge do Allosaurus. Vira a cauda e golpeia: os espinhos furam e a ferida sangra.

### Ankylosaurus
- **Evidência:** a clava grande gerava força para quebrar osso. Se era para defesa, para duelo entre eles ou para os dois,
  não se sabe [19].
- **No jogo:** solitário e lento; vira a clava e quebra a perna de quem chega por trás.

### Brontosaurus
- **Evidência:** pegadas de manada em marcha; jazigos só de jovens sugerem que eles andavam separados dos adultos [4][20].
- **No jogo:** manadas de adultos e, separados, bandos de jovens. A cauda varre quem insiste em ficar perto.

### Gallimimus
- **Evidência:** jazigo com vários indivíduos, mas o grupo é debatido; dieta em aberto [2].
- **No jogo:** bandos de três a sete, com jovens; a defesa é notar cedo e correr. É o mais rápido do mundo.

### Pteranodon e Quetzalcoatlus
- **Evidência:** Pteranodon com peixe na garganta; voadores eram sobretudo diurnos [12]. O Quetzalcoatlus caçava a pé, como
  uma cegonha, longe do mar (Witton e Naish 2008) [5].
- **No jogo:** o Pteranodon vive em colônia na costa e pesca de dia. O Quetzalcoatlus anda pelo campo e engole presa miúda.

## Fontes

1. Sellers e Manning 2007, *Estimating dinosaur maximum running speeds using evolutionary robotics* — https://pmc.ncbi.nlm.nih.gov/articles/PMC2279215
2. Gallimimus — https://nhm.ac.uk/discover/dino-directory/gallimimus.html e https://www.discoverwildlife.com/animal-facts/dinosaurs/fastest-dinosaurs
3. Comprimento da perna e velocidade em dinossauros não terópodes — https://pmc.ncbi.nlm.nih.gov/articles/PMC2948032/table/pone-0013120-t004
4. Locomoção de saurópodes — https://www.amnh.org/exhibitions/the-world-s-largest-dinosaurs/outside-mamenchisaurus/locomotion
5. Witton e Naish 2008 — https://pmc.ncbi.nlm.nih.gov/articles/PMC2386974
6. Alimentação do Tyrannosaurus — https://en.wikipedia.org/wiki/Feeding_behavior_of_Tyrannosaurus
7. Tyrannosauridae — https://ucmp.berkeley.edu/taxa/verts/dinosauria/tyrannosauridae.php
8. Mapusaurus — https://en.wikipedia.org/wiki/Mapusaurus
9. Rayfield e outros 2001 — https://www.nature.com/articles/416387a
10. Abertura da boca do Allosaurus — https://www.nationalgeographic.com/science/article/allosaurus-had-an-amazing-gape
11. A cauda do Stegosaurus — https://www.smithsonianmag.com/science-nature/watch-out-for-that-thagomizer-98891562/
12. Schmitz e Motani 2011 — https://ui.adsabs.harvard.edu/abs/2011Sci...332..705S/abstract
13. Raptores em bando — https://www.wpr.org/animals/raptors-may-have-hunted-packs-hollywood-just-not-real-life
14. Espinossaurídeos — https://www.nhm.ac.uk/discover/news/2022/march/spinosaurus-baryonyx-may-have-hunted-fish-underwater.html
15. O lagarto do Compsognathus — https://atlasobscura.com/articles/found-new-species-lizard-dinosaur-stomach
16. Citipati e Oviraptor — https://en.wikipedia.org/wiki/Citipati e https://link.springer.com/10.1038/s42003-024-06137-1
17. Feridas do Triceratops — https://www.nationalgeographic.com/science/article/old-wounds-show-that-triceratops-used-its-horns-for-combat
18. Triceratops jovens em grupo — https://www.sciencedaily.com/releases/2009/03/090324081431.htm
19. Arbour 2009 — https://pmc.ncbi.nlm.nih.gov/articles/PMC2726940
20. Jovens saurópodes separados — https://www.smithsonianmag.com/science-nature/the-sauropod-kids-table-40497410/
21. Peso dos dinossauros, Campione e Evans 2020 — https://www.eurekalert.org/news-releases/805507 e https://pubmed.ncbi.nlm.nih.gov/32869488
22. Spinosaurus, Sereno e outros 2022 — https://pmc.ncbi.nlm.nih.gov/articles/PMC9711522
23. Allosaurus — https://gbif.org/species/113437477
24. O Stegosaurus mais completo — https://www.nhm.ac.uk/discover/news/2015/march/weight-of-the-worlds-most-complete-stegosaurus-revealed.html
25. Ankylosaurus — https://en.wikipedia.org/wiki/Ankylosaurus
26. Triceratops — https://www.nationalgeographic.com/animals/facts/triceratops-horridus
27. Quetzalcoatlus — https://en.wikipedia.org/wiki/Quetzalcoatlus
