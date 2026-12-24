package dev.madebyfelipe.iceagesurvival.core.biotech;

/**
 * Quanto do golpe de um dinossauro um escudo segura. O de madeira para um raptor; o de osso, feito como a gola do
 * Triceratops, também a pancada de um bicho do porte do Allosaurus. Nenhum para um T-Rex. Só contas (D10).
 */
public final class ShieldRule {
    public static final double WOOD = 7.0;
    public static final double BONE = 18.0;

    private ShieldRule() {
    }

    public static double held(double damage, boolean bone) {
        return Math.min(damage, bone ? BONE : WOOD);
    }
}
