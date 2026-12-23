package dev.madebyfelipe.iceagesurvival.core.firearms;

/**
 * As armas de fogo (D58, rebalanceadas na D72). Lógica pura, sem Minecraft: o item pergunta aqui o dano, o ritmo, o pente
 * e a munição; a conversão para a vida das criaturas fica em {@link Ballistics}.
 *
 * <p>O dano está na escala do Dino Crisis 2, em que um raptor tem 800 de vida e um Alossauro 5000 com o couro segurando as
 * armas leves. A pistola, a submetralhadora e o canhão sólido fazem de perto o que fazem no DC2; as outras três saem dele,
 * porque o ritmo daqui é outro. Cada arma responde a uma pergunta diferente:
 * <ul>
 *   <li>PL-9: o que eu faço com o pouco que tenho? Precisa, barata, dois tiros no raptor.</li>
 *   <li>PL-12: ele já está em cima de mim. De perto, um tiro só; de longe, quase nada.</li>
 *   <li>PL-5: são três e eu preciso andar. A única que não atrasa quem mira, e gasta munição depressa.</li>
 *   <li>PL-60: vou segurar este lugar. Passa o couro, mas prende, demora a recarregar e a mata inteira ouve.</li>
 *   <li>PL-SC: célula rara, tiro lento de acertar, silencioso perto das outras.</li>
 *   <li>PL-AT: um tiro pensado, de longe, no bicho grande.</li>
 * </ul>
 */
public enum Firearm {
    HANDGUN(new Build("handgun", AmmoFamily.LIGHT_ROUNDS).damage(400, 260).reach(14, 48).rhythm(5, false)
            .magazine(15, 30).spread(0.4, 1.8).light()),
    /** O cone de chumbo pega mais de um bicho, e cada grão conta. */
    SHOTGUN(new Build("shotgun", AmmoFamily.SHELLS).damage(1200, 320).reach(5, 28).rhythm(18, false)
            .shells(8, 8, 9, 9).pellets(8).spread(3.2, 4.6).light()),
    SUBMACHINE_GUN(new Build("submachine_gun", AmmoFamily.LIGHT_ROUNDS).damage(200, 110).reach(14, 44).rhythm(2, true)
            .magazine(36, 45).spread(1.3, 3.4).light()),
    HEAVY_MACHINE_GUN(new Build("heavy_machine_gun", AmmoFamily.LIGHT_ROUNDS).damage(450, 330).reach(30, 72)
            .rhythm(3, true).magazine(100, 80).spread(1.1, 5.0)),
    /** Lança a esfera que destrói células por vibração. */
    SOLID_CANNON(new Build("solid_cannon", AmmoFamily.SOLID_CELLS).damage(1500, 1500).reach(48, 48).rhythm(22, false)
            .magazine(6, 50).spread(0.0, 0.0)),
    /**
     * Atravessa tudo o que está na linha. Não provoca a fúria (no DC2 ele mata sem enfurecer), mas o bicho já enfurecido
     * segura o tiro dele também.
     */
    ANTI_TANK_RIFLE(new Build("anti_tank_rifle", AmmoFamily.HEAVY_ROUNDS).damage(2000, 2000).reach(128, 128)
            .rhythm(44, false).magazine(5, 60).spread(0.0, 6.0).piercing());

    /** Em que altura da recarga o pente novo encaixa; o resto é puxar o ferrolho. */
    private static final double MAGAZINE_IN = 0.7;

    private final String id;
    private final AmmoFamily ammo;
    private final double damage;
    private final double farDamage;
    private final double fullRange;
    private final double range;
    private final int interval;
    private final boolean automatic;
    private final int magazine;
    private final int reloadTicks;
    private final int openTicks;
    private final int shellTicks;
    private final int closeTicks;
    private final int pellets;
    private final double aimedSpread;
    private final double hipSpread;
    private final boolean light;
    private final boolean piercing;

    Firearm(Build build) {
        id = build.id;
        ammo = build.ammo;
        damage = build.damage;
        farDamage = build.farDamage;
        fullRange = build.fullRange;
        range = build.range;
        interval = build.interval;
        automatic = build.automatic;
        magazine = build.magazine;
        reloadTicks = build.reloadTicks;
        openTicks = build.openTicks;
        shellTicks = build.shellTicks;
        closeTicks = build.closeTicks;
        pellets = build.pellets;
        aimedSpread = build.aimedSpread;
        hipSpread = build.hipSpread;
        light = build.light;
        piercing = build.piercing;
    }

    /** Os números de uma arma, pelo nome: a lista acima se lê sem contar vírgulas. */
    private static final class Build {
        private final String id;
        private final AmmoFamily ammo;
        private double damage;
        private double farDamage;
        private double fullRange;
        private double range;
        private int interval;
        private boolean automatic;
        private int magazine;
        private int reloadTicks;
        private int openTicks;
        private int shellTicks;
        private int closeTicks;
        private int pellets = 1;
        private double aimedSpread;
        private double hipSpread;
        private boolean light;
        private boolean piercing;

        private Build(String id, AmmoFamily ammo) {
            this.id = id;
            this.ammo = ammo;
        }

        /** Dano de um tiro inteiro: de perto e no fim do alcance. */
        private Build damage(double near, double far) {
            damage = near;
            farDamage = far;
            return this;
        }

        /** Até onde o dano é o de perto, e até onde o tiro vai (blocos). */
        private Build reach(double full, double limit) {
            fullRange = full;
            range = limit;
            return this;
        }

        /** Ticks entre os tiros, e se segurar o botão atira sem parar. */
        private Build rhythm(int ticks, boolean holds) {
            interval = ticks;
            automatic = holds;
            return this;
        }

        private Build magazine(int rounds, int ticks) {
            magazine = rounds;
            reloadTicks = ticks;
            return this;
        }

        /** Carregada de um em um: abrir, cada cartucho, fechar (ticks). */
        private Build shells(int rounds, int open, int each, int close) {
            openTicks = open;
            shellTicks = each;
            closeTicks = close;
            return magazine(rounds, open + rounds * each + close);
        }

        private Build pellets(int count) {
            pellets = count;
            return this;
        }

        /** Desvio de cada raio, em graus: mirando e do quadril. */
        private Build spread(double aimed, double hip) {
            aimedSpread = aimed;
            hipSpread = hip;
            return this;
        }

        /** O couro do Alossauro segura a maior parte ({@link Ballistics#ARMORED_LIGHT_FACTOR}). */
        private Build light() {
            light = true;
            return this;
        }

        private Build piercing() {
            piercing = true;
            return this;
        }
    }

    /** O nome do item ({@code iceagesurvival:<id>}). */
    public String id() {
        return id;
    }

    public AmmoFamily ammo() {
        return ammo;
    }

    /** Dano de um tiro inteiro a esta distância, antes de qualquer resistência: cheio de perto, e cai até o fim do alcance. */
    public double dc2Damage(double distance) {
        if (distance <= fullRange) {
            return damage;
        }
        double far = Math.min(1.0, (distance - fullRange) / Math.max(1.0E-6, range - fullRange));
        return damage + (farDamage - damage) * far;
    }

    /** O mesmo quando só {@code hits} dos {@link #pellets()} grãos pegaram. */
    public double dc2Damage(double distance, int hits) {
        return dc2Damage(distance) * Math.max(0, Math.min(pellets, hits)) / pellets;
    }

    /** Até onde o dano é o de perto, em blocos. */
    public double fullRange() {
        return fullRange;
    }

    public double range() {
        return range;
    }

    /** Até onde o tiro se ouve, em blocos: é o convite para o predador mais perto. */
    public double loudness() {
        return switch (this) {
            case HANDGUN, SUBMACHINE_GUN -> 56.0;
            case SHOTGUN -> 72.0;
            case HEAVY_MACHINE_GUN -> 88.0;
            case SOLID_CANNON -> 48.0;
            case ANTI_TANK_RIFLE -> 112.0;
        };
    }

    public int interval() {
        return interval;
    }

    public boolean automatic() {
        return automatic;
    }

    public int magazine() {
        return magazine;
    }

    public int reloadTicks() {
        return reloadTicks;
    }

    public int pellets() {
        return pellets;
    }

    /** Desvio de cada raio, em graus. */
    public double spread(boolean aiming) {
        return aiming ? aimedSpread : hipSpread;
    }

    /** Quanto a visão fecha ao mirar: a fração do campo de visão. O antitanque tem luneta. */
    public double aimZoom() {
        return switch (this) {
            case SHOTGUN, SUBMACHINE_GUN -> 0.85;
            case HANDGUN, HEAVY_MACHINE_GUN, SOLID_CANNON -> 0.78;
            case ANTI_TANK_RIFLE -> 0.4;
        };
    }

    /** Fração da velocidade de quem anda mirando. */
    public double aimPace() {
        return switch (this) {
            case SUBMACHINE_GUN -> 0.95;
            case HANDGUN -> 0.8;
            case SHOTGUN -> 0.7;
            case SOLID_CANNON -> 0.5;
            case HEAVY_MACHINE_GUN -> 0.35;
            case ANTI_TANK_RIFLE -> 0.25;
        };
    }

    /** Carregada tiro a tiro: a recarga pode parar no meio e o que entrou, entrou. */
    public boolean loadsSingly() {
        return shellTicks > 0;
    }

    /** Ticks de recarga para completar {@code need} tiros. */
    public int reloadTicks(int need) {
        return loadsSingly() ? openTicks + need * shellTicks + closeTicks : reloadTicks;
    }

    /** Quantos dos {@code need} tiros já entraram, {@code elapsed} ticks depois de a recarga começar. */
    public int loaded(int elapsed, int need) {
        if (loadsSingly()) {
            return Math.max(0, Math.min(need, (elapsed - openTicks) / shellTicks));
        }
        return elapsed >= reloadTicks * MAGAZINE_IN ? need : 0;
    }

    /** Em que tick da recarga a bomba é puxada, depois do último de {@code need} cartuchos. */
    public int closesAt(int need) {
        return openTicks + need * shellTicks;
    }

    public boolean light() {
        return light;
    }

    /** Cada acerto conta para a fúria ({@link Rage}). */
    public boolean buildsRage() {
        return this != ANTI_TANK_RIFLE;
    }

    public boolean piercing() {
        return piercing;
    }

    /**
     * Quanto o tiro desequilibra em relação ao que fere ({@code core/combat/Reaction}). Com 1,8 a criatura cai com 44%
     * da vida; com 1,1, já quase morta: arma leve mata, arma pesada derruba.
     */
    public double postureFactor() {
        return switch (this) {
            case HANDGUN, SUBMACHINE_GUN -> 1.1;
            case HEAVY_MACHINE_GUN -> 1.35;
            case SHOTGUN -> 1.6;
            case SOLID_CANNON, ANTI_TANK_RIFLE -> 1.8;
        };
    }
}
