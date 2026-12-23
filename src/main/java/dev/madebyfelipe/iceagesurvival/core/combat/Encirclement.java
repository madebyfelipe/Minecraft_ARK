package dev.madebyfelipe.iceagesurvival.core.combat;

/** Onde cada um do bando fica enquanto espera a vez: primeiro os flancos, depois as costas do alvo. */
public final class Encirclement {
    /** Ângulos a partir da frente do alvo, na ordem em que são ocupados. */
    private static final double[] SLOTS = {110.0, -110.0, 165.0, -165.0, 60.0, -60.0, 180.0};

    private Encirclement() {
    }

    /**
     * @param index     posição desta criatura na ordem do bando (0 = a primeira)
     * @param targetYaw para onde o alvo olha, em graus do Minecraft (0 = +Z, 90 = -X)
     * @return deslocamento {@code {dx, dz}} a partir do alvo
     */
    public static double[] offset(int index, double targetYaw, double radius) {
        double angle = Math.toRadians(targetYaw + SLOTS[Math.floorMod(index, SLOTS.length)]);
        return new double[] {-Math.sin(angle) * radius, Math.cos(angle) * radius};
    }
}
