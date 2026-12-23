package dev.madebyfelipe.iceagesurvival.core.combat;

/**
 * Um golpe de uma criatura. Todo golpe tem três tempos: o preparo, que avisa quem está na frente; o golpe em si, que
 * só acerta quem ainda estiver no alcance e no arco; e a recuperação, a brecha de quem escapou.
 *
 * <p>Distâncias são de borda a borda entre as caixas de colisão, em blocos; tempos em ticks.
 *
 * @param id        nome do golpe; é também o da animação, nos modelos que a têm
 * @param shape     como o golpe acerta
 * @param minRange  mais perto que isto, o golpe não é escolhido (o bote precisa de espaço)
 * @param reach     alcance: mais longe que isto, não é escolhido
 * @param arc       abertura do golpe, em graus, em torno da frente do corpo
 * @param windup    ticks de preparo
 * @param active    ticks em que o golpe pode acertar
 * @param recovery  ticks parada depois do golpe
 * @param cooldown  ticks até o mesmo golpe voltar a ser escolhido, contados do fim da recuperação
 * @param damage    multiplicador do ataque da criatura
 * @param speed     impulso horizontal, em blocos/tick
 * @param lift      impulso vertical, em blocos/tick
 * @param knockback empurrão em quem é atingido
 * @param knockdown derruba quem é do porte da criatura para baixo
 * @param weight    peso no sorteio entre os golpes possíveis
 */
public record StrikeMove(String id, Shape shape, double minRange, double reach, double arc, int windup, int active,
                         int recovery, int cooldown, double damage, double speed, double lift, double knockback,
                         boolean knockdown, double weight) {
    public enum Shape {
        /** Mordida ou garra: acerta à frente, no instante do golpe. */
        BITE,
        /** Bote: salta sobre o alvo e acerta em quem encostar durante o salto. */
        LUNGE,
        /** Varredura da cauda ou do corpo: acerta todos em volta, dentro do arco, e empurra. */
        SWEEP
    }

    public StrikeMove {
        if (windup < 0 || active < 1 || recovery < 0 || cooldown < 0) {
            throw new IllegalArgumentException("Tempos inválidos no golpe " + id);
        }
        if (reach < minRange) {
            throw new IllegalArgumentException("Alcance menor que a distância mínima no golpe " + id);
        }
    }

    public int totalTicks() {
        return windup + active + recovery;
    }

    public boolean inRange(double gap) {
        return gap >= minRange && gap <= reach;
    }

    /** Se um ponto a {@code degrees} da frente do corpo está dentro do arco. */
    public boolean inArc(double degrees) {
        double off = Math.abs(((degrees % 360.0) + 540.0) % 360.0 - 180.0);
        return off <= arc / 2.0;
    }
}
