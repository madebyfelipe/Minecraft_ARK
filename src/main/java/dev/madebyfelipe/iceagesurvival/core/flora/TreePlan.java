package dev.madebyfelipe.iceagesurvival.core.flora;

import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;

/**
 * Uma árvore no papel: onde vai cada pedaço de tronco e cada folha, contando do pé (0, 0, 0). O mundo só a copia
 * ({@code world/gen/GiantTreeFeature}). Sem classes do Minecraft (D10).
 */
public final class TreePlan {
    /** Pedaços. O tronco deitado muda de eixo; {@link #WOOD} tem casca em toda volta (nó, galho inclinado, raiz). */
    public static final byte NONE = 0;
    public static final byte LOG_X = 1;
    public static final byte LOG_Y = 2;
    public static final byte LOG_Z = 3;
    public static final byte WOOD = 4;
    /** Folha: {@code LEAF + distância} até o tronco mais perto (1 a 6). */
    public static final byte LEAF = 10;
    /** A folha a mais passos que isto de um tronco apodrece; não a colocamos. */
    public static final int REACH = 6;
    /** Até onde uma árvore pode ir para os lados: a geração só deixa escrever nos chunks vizinhos. */
    public static final int SPREAD = 15;

    private static final int BIAS = 512;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private final Long2ByteOpenHashMap cells = new Long2ByteOpenHashMap(4096);
    private int top;

    static long key(int x, int y, int z) {
        return ((long) (x + BIAS) << 40) | ((long) (y + BIAS) << 20) | (z + BIAS);
    }

    static int x(long key) {
        return (int) (key >> 40) - BIAS;
    }

    static int y(long key) {
        return (int) (key >> 20 & 0xFFFFF) - BIAS;
    }

    static int z(long key) {
        return (int) (key & 0xFFFFF) - BIAS;
    }

    public byte at(int x, int y, int z) {
        return cells.get(key(x, y, z));
    }

    public int size() {
        return cells.size();
    }

    /** Altura do bloco mais alto. */
    public int top() {
        return top;
    }

    void log(int x, int y, int z, byte part) {
        if (Math.abs(x) > SPREAD || Math.abs(z) > SPREAD) {
            return;
        }
        long key = key(x, y, z);
        byte there = cells.get(key);
        // Onde um galho sai do tronco, fica o tronco.
        if (there == NONE || there >= LEAF) {
            cells.put(key, part);
            top = Math.max(top, y);
        }
    }

    void leaf(int x, int y, int z) {
        if (Math.abs(x) <= SPREAD && Math.abs(z) <= SPREAD && cells.putIfAbsent(key(x, y, z), LEAF) == NONE) {
            top = Math.max(top, y);
        }
    }

    /** Mede a distância de cada folha até o tronco e tira as que ficariam soltas. */
    TreePlan prune() {
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        Long2ByteOpenHashMap distance = new Long2ByteOpenHashMap(cells.size());
        distance.defaultReturnValue((byte) 127);
        for (Long2ByteMap.Entry cell : cells.long2ByteEntrySet()) {
            if (cell.getByteValue() < LEAF) {
                distance.put(cell.getLongKey(), (byte) 0);
                queue.enqueue(cell.getLongKey());
            }
        }
        while (!queue.isEmpty()) {
            long key = queue.dequeueLong();
            byte next = (byte) (distance.get(key) + 1);
            if (next > REACH) {
                continue;
            }
            for (int[] side : SIDES) {
                long near = key(x(key) + side[0], y(key) + side[1], z(key) + side[2]);
                if (cells.get(near) >= LEAF && distance.get(near) > next) {
                    distance.put(near, next);
                    queue.enqueue(near);
                }
            }
        }
        LongArrayList loose = new LongArrayList();
        top = 0;
        for (Long2ByteMap.Entry cell : cells.long2ByteEntrySet()) {
            byte steps = distance.get(cell.getLongKey());
            if (steps > REACH) {
                loose.add(cell.getLongKey());
                continue;
            }
            top = Math.max(top, y(cell.getLongKey()));
            if (cell.getByteValue() >= LEAF) {
                cell.setValue((byte) (LEAF + steps));
            }
        }
        loose.forEach(cells::remove);
        return this;
    }

    @FunctionalInterface
    public interface Visitor {
        void visit(int x, int y, int z, byte part);
    }

    /** Passa por todos os pedaços: primeiro o tronco, depois as folhas. */
    public void forEach(Visitor visitor) {
        for (int pass = 0; pass < 2; pass++) {
            for (Long2ByteMap.Entry cell : cells.long2ByteEntrySet()) {
                if (cell.getByteValue() < LEAF == (pass == 0)) {
                    long key = cell.getLongKey();
                    visitor.visit(x(key), y(key), z(key), cell.getByteValue());
                }
            }
        }
    }
}
