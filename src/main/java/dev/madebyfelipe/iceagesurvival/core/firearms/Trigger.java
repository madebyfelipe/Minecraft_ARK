package dev.madebyfelipe.iceagesurvival.core.firearms;

/**
 * O gatilho na mão de um jogador. Um toque dado um instante antes de a arma estar pronta não se perde: fica guardado
 * por {@link #BUFFER} ticks e sai assim que ela puder atirar. O cliente e o servidor rodam a mesma conta.
 */
public final class Trigger {
    /** 150 ms: o bastante para o toque adiantado valer, curto demais para parecer que a arma atirou sozinha. */
    public static final int BUFFER = 3;

    private boolean down;
    private long clickUntil = Long.MIN_VALUE;

    public void press(long now) {
        down = true;
        clickUntil = now + BUFFER;
    }

    public void release() {
        down = false;
    }

    /** Trocou de arma, morreu ou abriu uma tela: nada do que foi apertado antes vale. */
    public void reset() {
        down = false;
        clickUntil = Long.MIN_VALUE;
    }

    public boolean down() {
        return down;
    }

    /** Se há um toque guardado esperando a arma. */
    public boolean waiting(long now) {
        return now <= clickUntil;
    }

    /**
     * Se a arma atira neste tick. Um toque dá um tiro, mesmo na automática e mesmo já solto; segurar só repete na
     * automática.
     *
     * @param ready a arma pode atirar agora
     */
    public boolean pull(long now, boolean automatic, boolean ready) {
        if (!ready || !waiting(now) && !(automatic && down)) {
            return false;
        }
        clickUntil = Long.MIN_VALUE;
        return true;
    }
}
