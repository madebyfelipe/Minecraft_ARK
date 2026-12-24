package dev.madebyfelipe.iceagesurvival.core.flora;

import java.util.random.RandomGenerator;

/**
 * O porte de cada árvore do Cretáceo. As alturas são em blocos e saem dos fósseis: um tronco de 1,8 m do Turoniano de Utah
 * era de uma árvore de uns 50 m, as metassequoias formavam dossel de 40 m, e uma araucária adulta passa dos 40.
 *
 * <p>Cada forma desenha tronco, galhos e tufos num {@link TreePlan}; quem decide a altura é o bioma. Sem classes do
 * Minecraft (D10).
 */
public enum TreeShape {
    /** Emergente: tronco limpo e reto, e lá em cima os galhos que se abrem e viram para o céu, como um candelabro. */
    ARAUCARIA {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 0.45, 1.75, 0.72, 0.71);
            int whorls = 3 + height / 16;
            double crown = height * 0.72;
            for (int i = 0; i < whorls; i++) {
                double t = i / (whorls - 1.0);
                double y = crown + (height - 1 - crown) * t;
                // Os de baixo são os mais compridos e chegam quase à altura dos de cima: o topo é reto.
                double length = Math.min(12.5, height * 0.27) * (1.0 - 0.58 * t);
                int arms = 7 - i / 2;
                double turn = brush.random.nextDouble() * Math.PI;
                for (int arm = 0; arm < arms; arm++) {
                    double azimuth = turn + Math.PI * 2 * arm / arms + brush.jitter(0.18);
                    double reach = length * (0.84 + brush.random.nextDouble() * 0.28);
                    // Sai deitado e termina apontando para cima: a taça.
                    Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), azimuth, Math.toRadians(-4 + 16 * t),
                            Math.toRadians(40), reach);
                    brush.tuft(tip.x, tip.y + 0.7, tip.z, 2.6, 1.25);
                }
            }
            brush.tuft(trunk.x(height), height + 1, trunk.z(height), 2.4, 1.4);
        }
    },
    /** A nova é um cone, com galho desde baixo. */
    YOUNG_ARAUCARIA {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 0.0, 0.5, 0.5, 0.5);
            for (double y = Math.max(2, height * 0.28); y < height - 1; y += 2.0) {
                double t = (height - y) / height;
                double length = 1.0 + 4.6 * t;
                double turn = brush.random.nextDouble() * Math.PI;
                for (int arm = 0; arm < 5; arm++) {
                    Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), turn + Math.PI * 2 * arm / 5, 0.1, 0.55, length);
                    brush.tuft(tip.x, tip.y + 0.3, tip.z, 1.45, 0.9);
                }
            }
            brush.tuft(trunk.x(height), height, trunk.z(height), 1.6, 1.8);
        }
    },
    /** O gigante: pé canelado, fuste que afina e uma torre de galhos em camadas até a ponta. */
    METASEQUOIA {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 0.4, 2.9, 1.5, 0.45);
            double base = height * 0.30;
            for (double y = base; y < height - 1.5; y += 1.7) {
                double t = (y - base) / (height - base);
                double length = (1.2 + Math.min(8.2, height * 0.17) * Math.pow(1 - t, 0.85)) * (0.82 + 0.3 * brush.random.nextDouble());
                int arms = t > 0.8 ? 3 : 4;
                double turn = y * 2.4;
                for (int arm = 0; arm < arms; arm++) {
                    double azimuth = turn + Math.PI * 2 * arm / arms + brush.jitter(0.25);
                    Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), azimuth, Math.toRadians(16), Math.toRadians(-14), length);
                    brush.tuft(tip.x, tip.y, tip.z, 1.9 + 0.5 * (1 - t), 1.0);
                    if (length > 4.5) {
                        Tip middle = tip.back(0.45);
                        brush.tuft(middle.x, middle.y + 0.2, middle.z, 2.1, 1.0);
                    }
                }
            }
            for (int y = height - 4; y <= height + 1; y++) {
                brush.tuft(trunk.x(y), y, trunk.z(y), 0.5 + (height + 1.5 - y) * 0.32, 0.9);
            }
        }
    },
    YOUNG_METASEQUOIA {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 0.0, 1.05, 0.5, 0.5);
            double base = Math.max(2, height * 0.2);
            for (double y = base; y < height; y += 1.5) {
                double t = (y - base) / (height - base);
                double length = 0.8 + Math.min(3.6, height * 0.24) * (1 - t);
                for (int arm = 0; arm < 4; arm++) {
                    Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), y * 2.4 + Math.PI * arm / 2, 0.2, -0.2, length);
                    brush.tuft(tip.x, tip.y, tip.z, 1.5, 0.9);
                }
            }
            brush.tuft(trunk.x(height), height, trunk.z(height), 0.9, 2.2);
        }
    },
    /** De pé na água: base inchada e canelada, copa achatada e rala no alto. */
    SWAMP_CYPRESS {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 0.9, 3.1, 0.75, 0.45);
            double base = height * 0.52;
            int arms = 9 + brush.random.nextInt(4);
            for (int arm = 0; arm < arms; arm++) {
                double t = arm / (arms - 1.0);
                double y = base + (height - 1 - base) * t;
                double length = 4.6 + 4.4 * (1 - Math.abs(t - 0.55)) + brush.jitter(1.2);
                Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), arm * 2.4 + brush.jitter(0.4), Math.toRadians(30),
                        Math.toRadians(4), length);
                brush.tuft(tip.x, tip.y + 0.3, tip.z, 3.0, 1.15);
                Tip middle = tip.back(0.4);
                brush.tuft(middle.x, middle.y + 0.5, middle.z, 2.2, 0.95);
            }
            brush.tuft(trunk.x(height), height, trunk.z(height), 3.0, 1.4);
        }
    },
    YOUNG_SWAMP_CYPRESS {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 0.6, 1.5, 0.5, 0.5);
            for (int arm = 0; arm < 6; arm++) {
                double y = height * 0.5 + (height * 0.48) * arm / 5.0;
                Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), arm * 2.4, 0.5, 0.05, 2.6 + brush.jitter(0.8));
                brush.tuft(tip.x, tip.y + 0.3, tip.z, 2.0, 1.0);
            }
            brush.tuft(trunk.x(height), height, trunk.z(height), 1.9, 1.2);
        }
    },
    /** Galhos que sobem em leque e copa oval, com brotos espetados para cima. */
    GINKGO {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk((int) (height * 0.86), 0.7, 1.3, 0.72, 0.5);
            int limbs = 6 + brush.random.nextInt(3);
            for (int limb = 0; limb < limbs; limb++) {
                double t = limb / (limbs - 1.0);
                double y = height * (0.30 + 0.42 * t);
                double length = height * (0.40 - 0.16 * t);
                double azimuth = limb * 2.4 + brush.jitter(0.35);
                Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), azimuth, Math.toRadians(28 + 12 * t), Math.toRadians(62),
                        length);
                brush.tuft(tip.x, tip.y, tip.z, 2.5, 2.0);
                Tip middle = tip.back(0.35);
                brush.tuft(middle.x, middle.y + 0.4, middle.z, 2.4, 1.7);
                Tip side = brush.branch(middle.x, middle.y, middle.z, azimuth + (limb % 2 == 0 ? 0.9 : -0.9), 0.35, 0.8,
                        length * 0.42);
                brush.tuft(side.x, side.y, side.z, 2.1, 1.6);
            }
            double end = height * 0.86;
            brush.tuft(trunk.x(end), end, trunk.z(end), 2.8, 2.6);
            brush.tuft(trunk.x(end), height - 0.5, trunk.z(end), 1.4, 1.8);
        }
    },
    YOUNG_GINKGO {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height - 1, 0.5, 0.5, 0.5, 0.5);
            for (int limb = 0; limb < 5; limb++) {
                double y = height * (0.4 + 0.1 * limb);
                Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), limb * 2.4, 0.6, 1.0, height * 0.26);
                brush.tuft(tip.x, tip.y, tip.z, 1.7, 1.4);
            }
            brush.tuft(trunk.x(height), height - 1, trunk.z(height), 1.7, 1.9);
        }
    },
    /** O dossel: sapopemas no pé, o tronco se divide em braços e a copa é um teto. */
    SYCAMORE {
        @Override
        void draw(Brush brush, int height) {
            int fork = (int) (height * 0.66);
            Trunk trunk = brush.trunk(fork, 0.9, 1.6, 0.75, 0.72);
            brush.buttresses(4 + brush.random.nextInt(2), 3 + height / 12);
            double turn = brush.random.nextDouble() * Math.PI;
            double spread = Math.min(12.0, height * 0.36);
            int limbs = 8 + brush.random.nextInt(3);
            for (int limb = 0; limb < limbs; limb++) {
                double t = limb / (limbs - 1.0);
                // Os braços de baixo saem longe e deitados; os de cima sobem e fecham a abóbada.
                double y = height * (0.44 + 0.22 * t);
                double azimuth = turn + limb * 2.4 + brush.jitter(0.25);
                double length = spread * (1.0 - 0.34 * t) * (0.9 + 0.2 * brush.random.nextDouble());
                Tip tip = brush.branch(trunk.x(y), y, trunk.z(y), azimuth, Math.toRadians(34 + 34 * t),
                        Math.toRadians(16 + 26 * t), length);
                brush.tuft(tip.x, tip.y + 0.8, tip.z, 3.5, 2.3);
                Tip from = tip.back(0.42);
                Tip twig = brush.branch(from.x, from.y, from.z, azimuth + (limb % 2 == 0 ? 0.95 : -0.95), Math.toRadians(40),
                        Math.toRadians(18), length * 0.5);
                brush.tuft(twig.x, twig.y + 0.7, twig.z, 3.1, 2.0);
            }
            Tip crown = brush.branch(trunk.x(fork), fork, trunk.z(fork), turn, Math.toRadians(80), Math.toRadians(72),
                    height - fork - 2);
            brush.tuft(crown.x, height - 2, crown.z, 4.6, 2.8);
        }
    },
    /** O sub-bosque: a mesma árvore à espera de uma clareira. */
    YOUNG_SYCAMORE {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height - 1, 0.9, 0.5, 0.5, 0.5);
            int limbs = 3 + brush.random.nextInt(2);
            for (int limb = 0; limb < limbs; limb++) {
                double y = height * (0.55 + 0.12 * limb);
                Tip tip = brush.branch(trunk.x(y), Math.min(y, height - 1), trunk.z(y), limb * 2.4 + brush.jitter(0.5), 0.6,
                        0.2, 2.2 + height * 0.1);
                brush.tuft(tip.x, tip.y + 0.4, tip.z, 2.1, 1.2);
            }
            brush.tuft(trunk.x(height), height - 0.5, trunk.z(height), 2.3, 1.4);
        }
    },
    /** O que sobra depois do fogo: um poste quebrado com tocos de galho. */
    SNAG {
        @Override
        void draw(Brush brush, int height) {
            Trunk trunk = brush.trunk(height, 1.4, height > 13 ? 1.6 : 1.05, height > 13 ? 0.72 : 0.5, 0.5);
            for (int stub = 0; stub < 2 + height / 5; stub++) {
                double y = height * (0.35 + 0.6 * brush.random.nextDouble());
                brush.branch(trunk.x(y), y, trunk.z(y), brush.random.nextDouble() * 6.28, 0.35, 0.9,
                        1.5 + brush.random.nextDouble() * 3.0);
            }
        }
    };

    abstract void draw(Brush brush, int height);

    /** Desenha uma árvore desta altura. O mesmo sorteio dá sempre a mesma árvore. */
    public TreePlan grow(int height, RandomGenerator random) {
        TreePlan plan = new TreePlan();
        draw(new Brush(plan, random), height);
        return plan.prune();
    }

    // ---- O pincel ----

    /** Por onde o tronco passa: ele quase nunca é um risco reto. */
    static final class Trunk {
        private final double center;
        private final double leanX;
        private final double leanZ;
        private final double sway;
        private final double phase;
        private final double height;

        Trunk(double center, double leanX, double leanZ, double sway, double phase, double height) {
            this.center = center;
            this.leanX = leanX;
            this.leanZ = leanZ;
            this.sway = sway;
            this.phase = phase;
            this.height = height;
        }

        double x(double y) {
            double t = Math.min(1.0, y / height);
            return center + leanX * t * t + sway * t * Math.sin(phase + t * 5.0);
        }

        double z(double y) {
            double t = Math.min(1.0, y / height);
            return center + leanZ * t * t + sway * t * Math.cos(phase + t * 4.0);
        }
    }

    /** A ponta de um galho, que lembra de onde ele veio. */
    record Tip(double x, double y, double z, double fromX, double fromY, double fromZ, double sag) {
        /** O ponto a {@code part} do caminho de volta para o tronco. */
        Tip back(double part) {
            double bow = 4 * part * (1 - part) * sag;
            return new Tip(x + (fromX - x) * part, y + (fromY - y) * part + bow, z + (fromZ - z) * part, fromX, fromY, fromZ,
                    0);
        }
    }

    static final class Brush {
        final TreePlan plan;
        final RandomGenerator random;

        Brush(TreePlan plan, RandomGenerator random) {
            this.plan = plan;
            this.random = random;
        }

        double jitter(double amount) {
            return (random.nextDouble() - 0.5) * 2.0 * amount;
        }

        /**
         * O fuste. {@code foot} é o raio no chão, {@code middle} o do meio e {@code end} o da ponta; 0,5 dá um bloco, 0,75
         * dá 2×2, 1,5 dá 3×3. {@code bend}: quanto pende. Base grossa ganha canelas.
         */
        Trunk trunk(int height, double bend, double foot, double middle, double end) {
            double lean = bend * height / 14.0;
            double azimuth = random.nextDouble() * Math.PI * 2;
            // Largura par não tem bloco no centro.
            double center = middle >= 0.6 && middle < 1.0 ? 1.0 : 0.5;
            Trunk trunk = new Trunk(center, Math.sin(azimuth) * lean, Math.cos(azimuth) * lean, bend * 0.8,
                    random.nextDouble() * 6.28, height);
            double lobes = random.nextDouble() * 6.28;
            double flare = Math.max(2.0, foot * 2.6);
            for (int y = 0; y <= height; y++) {
                double t = y / (double) height;
                double radius = t < 0.62 ? middle : middle + (end - middle) * (t - 0.62) / 0.38;
                double swell = Math.exp(-y / flare * 1.6);
                // Um fuste de 2×2 anda de bloco em bloco; no meio do caminho ele ficaria com um só.
                boolean square = radius >= 0.6 && radius < 1.0;
                double cx = square ? Math.round(trunk.x(y)) : trunk.x(y);
                double cz = square ? Math.round(trunk.z(y)) : trunk.z(y);
                int span = (int) Math.ceil(foot + 1.5);
                for (int x = (int) Math.floor(cx) - span; x <= Math.floor(cx) + span; x++) {
                    for (int z = (int) Math.floor(cz) - span; z <= Math.floor(cz) + span; z++) {
                        double dx = x + 0.5 - cx;
                        double dz = z + 0.5 - cz;
                        double ridge = foot > 1.4 ? 1.0 + 0.34 * Math.cos(Math.atan2(dz, dx) * 5 + lobes) : 1.0;
                        if (Math.sqrt(dx * dx + dz * dz) <= radius + (foot - middle) * swell * ridge) {
                            plan.log(x, y, z, TreePlan.LOG_Y);
                        }
                    }
                }
                // O miolo sempre existe, mesmo onde o tronco afina entre dois blocos.
                plan.log((int) Math.floor(cx), y, (int) Math.floor(cz), TreePlan.LOG_Y);
            }
            return trunk;
        }

        /** Sapopemas: tábuas de raiz em volta do pé. */
        void buttresses(int count, int reach) {
            double turn = random.nextDouble() * Math.PI;
            for (int i = 0; i < count; i++) {
                double azimuth = turn + Math.PI * 2 * i / count + jitter(0.2);
                int length = reach - random.nextInt(2);
                for (double r = 1.0; r <= length; r += 0.5) {
                    int x = (int) Math.floor(1.0 + Math.sin(azimuth) * r);
                    int z = (int) Math.floor(1.0 + Math.cos(azimuth) * r);
                    int tall = (int) Math.round((length - r) * (length - r) * 0.32 + 0.4);
                    for (int y = 0; y <= tall; y++) {
                        plan.log(x, y, z, TreePlan.WOOD);
                    }
                }
            }
        }

        /** Um galho que sai a {@code rise} radianos do horizonte e termina a {@code end}. */
        Tip branch(double x, double y, double z, double azimuth, double rise, double end, double length) {
            double startX = x;
            double startY = y;
            double startZ = z;
            double sin = Math.sin(azimuth);
            double cos = Math.cos(azimuth);
            int steps = (int) Math.ceil(length / 0.45);
            double half = 0;
            int lastX = (int) Math.floor(x);
            int lastY = (int) Math.floor(y);
            int lastZ = (int) Math.floor(z);
            for (int i = 0; i < steps; i++) {
                double t = (i + 0.5) / steps;
                double pitch = rise + (end - rise) * t;
                double flat = Math.cos(pitch) * length / steps;
                x += sin * flat;
                z += cos * flat;
                y += Math.sin(pitch) * length / steps;
                if (i == steps / 2) {
                    half = y;
                }
                int bx = (int) Math.floor(x);
                int by = (int) Math.floor(y);
                int bz = (int) Math.floor(z);
                byte part = Math.sin(pitch) > 0.75 ? TreePlan.LOG_Y : Math.abs(sin) > Math.abs(cos) ? TreePlan.LOG_X : TreePlan.LOG_Z;
                // Nunca só pela quina: um passo na diagonal ganha o bloco que liga.
                if (by != lastY && (bx != lastX || bz != lastZ)) {
                    plan.log(lastX, by, lastZ, TreePlan.WOOD);
                }
                if (bx != lastX && bz != lastZ) {
                    plan.log(bx, by, lastZ, TreePlan.WOOD);
                }
                plan.log(bx, by, bz, part);
                lastX = bx;
                lastY = by;
                lastZ = bz;
            }
            return new Tip(x, y, z, startX, startY, startZ, half - (startY + y) / 2);
        }

        /** Um tufo achatado de folhas, de beirada irregular. */
        void tuft(double x, double y, double z, double radius, double tall) {
            int span = (int) Math.ceil(radius + 0.5);
            int rise = (int) Math.ceil(tall + 0.5);
            int cx = (int) Math.floor(x);
            int cy = (int) Math.floor(y);
            int cz = (int) Math.floor(z);
            for (int dy = -rise; dy <= rise; dy++) {
                for (int dx = -span; dx <= span; dx++) {
                    for (int dz = -span; dz <= span; dz++) {
                        double px = (cx + dx + 0.5 - x) / radius;
                        // Embaixo a copa é mais reta que em cima.
                        double py = (cy + dy + 0.5 - y) / (dy < 0 ? tall * 0.7 : tall);
                        double pz = (cz + dz + 0.5 - z) / radius;
                        if (px * px + py * py + pz * pz <= 1.0 + jitter(0.24)) {
                            plan.leaf(cx + dx, cy + dy, cz + dz);
                        }
                    }
                }
            }
        }
    }
}
