package dev.madebyfelipe.iceagesurvival.client.dex;

import dev.madebyfelipe.iceagesurvival.biotech.Project;
import dev.madebyfelipe.iceagesurvival.client.HudShapes;
import dev.madebyfelipe.iceagesurvival.client.TechStyle;
import dev.madebyfelipe.iceagesurvival.core.biotech.ResearchLine;
import dev.madebyfelipe.iceagesurvival.defense.bench.BenchRecipe;
import dev.madebyfelipe.iceagesurvival.defense.bench.Benches;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/**
 * A aba PROJETOS do Analisador: a árvore de biotecnologia. À esquerda, uma fileira por linha de pesquisa e uma coluna por
 * nível; à direita, o projeto escolhido, com o animal que o ensina (sombra, se ainda não foi analisado), quanto falta
 * estudar, a explicação e o que a bancada pede. O escolhido fica lembrado entre uma abertura e outra.
 */
final class ProjectBoard {
    private enum State { OPEN, STUDYING, UNKNOWN }

    private record Node(ResourceLocation id, Project project, int x, int y) {
        boolean holds(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + NODE && mouseY >= y && mouseY < y + NODE;
        }

        State state() {
            if (DinoFileClient.isOpen(project)) {
                return State.OPEN;
            }
            return known() || DinoFileClient.progress(project) > 0 ? State.STUDYING : State.UNKNOWN;
        }

        /** Se quem ensina já é conhecido: a espécie está na DINO FILE, ou são os registros militares. */
        boolean known() {
            return project.species().map(species -> DinoFileClient.isRegistered(species.toString())).orElse(true);
        }
    }

    private static final int NODE = 20;
    private static final int NODE_GAP = 3;
    private static final int COLUMN_PAD = 7;
    private static final int HEAD = 13;
    private static final int LABEL = 9;
    private static final int MAX_ROW = 36;
    private static final int VIEW_HEIGHT = 62;
    private static final int LINE = 10;
    private static final int DIM = 0xB0061218;
    private static final int OPEN_FILL = 0xFF0C2C34;
    private static final int STUDY_FILL = 0xFF1C1808;
    private static final int LOCKED = 0xFF4E6370;

    @Nullable
    private static ResourceLocation chosen;

    private final Font font;
    private final int left;
    private final int top;
    private final int right;
    private final int bottom;
    private final List<Node> nodes = new ArrayList<>();
    /** Onde cada nível começa, e onde o último acaba. */
    private final Map<Integer, Integer> columns = new TreeMap<>();
    private final int boardRight;
    private final int rowHeight;
    private int scroll;
    private int contentHeight;

    ProjectBoard(Font font, RegistryAccess registries, int left, int top, int right, int bottom) {
        this.font = font;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        rowHeight = Math.min(MAX_ROW, (bottom - top - HEAD) / ResearchLine.values().length);

        List<Map.Entry<ResourceLocation, Project>> all = Project.all(registries);
        Map<Integer, Integer> widest = new TreeMap<>();
        Map<String, Integer> cells = new java.util.HashMap<>();
        for (Map.Entry<ResourceLocation, Project> entry : all) {
            int inCell = cells.merge(entry.getValue().line() + ":" + entry.getValue().level(), 1, Integer::sum);
            widest.merge(entry.getValue().level(), inCell, Math::max);
        }
        int x = left;
        for (Map.Entry<Integer, Integer> level : widest.entrySet()) {
            columns.put(level.getKey(), x);
            int width = level.getValue() * (NODE + NODE_GAP) - NODE_GAP + COLUMN_PAD * 2;
            x += Math.max(width, font.width(levelName(level.getKey())) + 8);
        }
        boardRight = x;
        cells.clear();
        for (Map.Entry<ResourceLocation, Project> entry : all) {
            Project project = entry.getValue();
            int position = cells.merge(project.line() + ":" + project.level(), 1, Integer::sum) - 1;
            nodes.add(new Node(entry.getKey(), project, columns.get(project.level()) + COLUMN_PAD
                    + position * (NODE + NODE_GAP), rowTop(project.line()) + LABEL + 1));
        }
        if (selected() == null && !nodes.isEmpty()) {
            chosen = nodes.get(0).id();
        }
    }

    /** Da próxima vez que a aba abrir, é este o escolhido. */
    static void remember(ResourceLocation project) {
        chosen = project;
    }

    private int rowTop(ResearchLine line) {
        return top + HEAD + line.ordinal() * rowHeight;
    }

    @Nullable
    private Node selected() {
        return nodes.stream().filter(node -> node.id().equals(chosen)).findFirst().orElse(null);
    }

    private static String levelName(int level) {
        return Component.translatable("iceagesurvival.project.level", Component.translatable("enchantment.level." + level))
                .getString().toUpperCase(Locale.ROOT);
    }

    /** Quantos já abriram e quantos existem, para o rodapé. */
    Component count() {
        long open = nodes.stream().filter(node -> node.state() == State.OPEN).count();
        return Component.translatable("iceagesurvival.project.count", open, nodes.size());
    }

    // ---- Entrada ----

    boolean click(double mouseX, double mouseY) {
        for (Node node : nodes) {
            if (node.holds(mouseX, mouseY)) {
                choose(node);
                return true;
            }
        }
        return false;
    }

    void scroll(double delta) {
        scroll -= (int) Math.signum(delta) * LINE * 2;
    }

    /** As setas andam para o nó mais perto naquele lado. */
    boolean key(int keyCode) {
        int dx = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
        int dy = keyCode == GLFW.GLFW_KEY_UP ? -1 : keyCode == GLFW.GLFW_KEY_DOWN ? 1 : 0;
        Node from = selected();
        if (dx == 0 && dy == 0 || from == null) {
            return false;
        }
        Node best = null;
        int bestScore = Integer.MAX_VALUE;
        for (Node node : nodes) {
            int ahead = (node.x() - from.x()) * dx + (node.y() - from.y()) * dy;
            int aside = Math.abs((node.x() - from.x()) * dy) + Math.abs((node.y() - from.y()) * dx);
            if (ahead > 0 && (dx == 0 || aside == 0) && ahead * (dy != 0 ? 4 : 1) + aside < bestScore) {
                best = node;
                bestScore = ahead * (dy != 0 ? 4 : 1) + aside;
            }
        }
        if (best != null) {
            choose(best);
        }
        return true;
    }

    private void choose(Node node) {
        chosen = node.id();
        scroll = 0;
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), 1.8F, 0.4F));
    }

    // ---- Desenho ----

    void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        drawBoard(graphics, mouseX, mouseY);
        Node node = selected();
        if (node != null) {
            drawDetail(graphics, node, boardRight + 8);
        }
        for (Node hovered : nodes) {
            if (hovered.holds(mouseX, mouseY)) {
                graphics.renderComponentTooltip(font, List.of(Component.translatable(Project.key(hovered.id())),
                        status(hovered).copy().withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
            }
        }
    }

    private void drawBoard(GuiGraphics graphics, int mouseX, int mouseY) {
        int boardBottom = top + HEAD + rowHeight * ResearchLine.values().length;
        graphics.fill(left, top, boardRight, boardBottom, 0x60040D12);
        TechStyle.border(graphics, left - 1, top - 1, boardRight + 1, boardBottom + 1, HudShapes.fade(TechStyle.METAL, 0.7F));
        graphics.fill(left, top, boardRight, top + HEAD - 1, TechStyle.METAL_DARK);
        List<Integer> starts = new ArrayList<>(columns.values());
        starts.add(boardRight);
        int column = 0;
        for (int level : columns.keySet()) {
            int from = starts.get(column);
            int to = starts.get(++column);
            graphics.drawString(font, levelName(level), (from + to - font.width(levelName(level))) / 2, top + 2,
                    TechStyle.AMBER, false);
            if (to < boardRight) {
                for (int y = top + HEAD; y < boardBottom; y += 4) {
                    graphics.fill(to, y, to + 1, y + 2, TechStyle.SLOT_EDGE);
                }
            }
        }
        for (ResearchLine line : ResearchLine.values()) {
            int y = rowTop(line);
            if (line.ordinal() > 0) {
                graphics.fill(left + 1, y - 1, boardRight - 1, y, HudShapes.fade(TechStyle.METAL, 0.35F));
            }
            graphics.drawString(font, Component.translatable("iceagesurvival.project.line." + line.id()).getString()
                    .toUpperCase(Locale.ROOT), left + 4, y + 1, TechStyle.ACCENT, false);
            // O trilho que liga os projetos da linha; aceso até onde já se abriu.
            Node before = null;
            for (Node node : nodes) {
                if (node.project().line() != line) {
                    continue;
                }
                int from = before == null ? left + 1 : before.x() + NODE;
                int middle = node.y() + NODE / 2;
                boolean lit = node.state() == State.OPEN && (before == null || before.state() == State.OPEN);
                graphics.fill(from, middle, node.x(), middle + 1, lit ? TechStyle.ACCENT : TechStyle.SLOT_EDGE);
                before = node;
            }
        }
        for (Node node : nodes) {
            drawNode(graphics, node, node.holds(mouseX, mouseY));
        }
    }

    private void drawNode(GuiGraphics graphics, Node node, boolean hovered) {
        int x = node.x();
        int y = node.y();
        State state = node.state();
        boolean picked = node.id().equals(chosen);
        int edge = switch (state) {
            case OPEN -> TechStyle.ACCENT;
            case STUDYING -> HudShapes.fade(TechStyle.AMBER, 0.75F);
            case UNKNOWN -> TechStyle.SLOT_EDGE;
        };
        graphics.fill(x, y, x + NODE, y + NODE, hovered || picked ? TechStyle.BRIGHT : edge);
        graphics.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, state == State.OPEN ? OPEN_FILL
                : state == State.STUDYING ? STUDY_FILL : TechStyle.SLOT);
        graphics.renderItem(new ItemStack(node.project().icon()), x + 2, y + 2);
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        if (state != State.OPEN) {
            graphics.fill(x + 1, y + 1, x + NODE - 1, y + NODE - 1, state == State.UNKNOWN ? DIM : 0x70061218);
        }
        if (state == State.UNKNOWN) {
            graphics.drawString(font, "?", x + 8, y + 6, TechStyle.SUBTLE, true);
        } else if (state == State.STUDYING) {
            // Um tracinho por ponto de estudo que o projeto pede.
            int needed = node.project().study();
            int have = DinoFileClient.progress(node.project());
            int width = NODE - 4;
            for (int point = 0; point < needed; point++) {
                int from = x + 2 + width * point / needed;
                int to = x + 2 + width * (point + 1) / needed - (point + 1 < needed ? 1 : 0);
                graphics.fill(from, y + NODE - 4, to, y + NODE - 2, point < have ? TechStyle.AMBER : TechStyle.METAL_DARK);
            }
        }
        if (picked && TechStyle.blink()) {
            TechStyle.border(graphics, x - 1, y - 1, x + NODE + 1, y + NODE + 1, TechStyle.AMBER);
        }
        graphics.pose().popPose();
    }

    private Component status(Node node) {
        return switch (node.state()) {
            case OPEN -> Component.translatable("iceagesurvival.project.open");
            case STUDYING -> Component.translatable("iceagesurvival.project.study", DinoFileClient.progress(node.project()),
                    node.project().study());
            case UNKNOWN -> Component.translatable("iceagesurvival.project.unknown");
        };
    }

    private void drawDetail(GuiGraphics graphics, Node node, int x) {
        Project project = node.project();
        State state = node.state();
        int y = top;
        Component name = TechStyle.titleText(Component.translatable(Project.key(node.id())));
        graphics.drawString(font, name, x, y, TechStyle.TEXT);
        y += 11;
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable("iceagesurvival.project.level."
                + project.level()).getString(), right - x), x, y, TechStyle.AMBER, false);
        y += 11;

        int viewBottom = y + VIEW_HEIGHT;
        if (project.species().isPresent()) {
            AnalyzerScreen.hologram(graphics, project.species().get().toString(), node.known(), x, y, right, viewBottom);
            Component teacher = node.known() ? Component.translatable(project.species().get().toLanguageKey("entity"))
                    : Component.literal("???");
            graphics.drawString(font, teacher, x + 4, y + 4, node.known() ? TechStyle.BRIGHT : LOCKED, false);
        } else {
            drawRecords(graphics, x, y, viewBottom);
        }
        y = viewBottom + 4;

        Component status = status(node);
        if (state == State.OPEN) {
            int width = font.width(status) + 8;
            graphics.fill(x, y, x + width, y + 11, TechStyle.ACCENT);
            graphics.drawString(font, status, x + 4, y + 2, TechStyle.METAL_SHADOW, false);
        } else {
            int color = state == State.STUDYING ? TechStyle.AMBER : TechStyle.SUBTLE;
            graphics.drawString(font, status, x, y + 2, color, false);
            if (state == State.STUDYING) {
                int from = x + font.width(status) + 6;
                TechStyle.bar(graphics, from, y + 3, right - from - 1, 6, DinoFileClient.progress(project)
                        / (float) project.study(), TechStyle.AMBER);
            }
        }
        y += 14;
        graphics.fill(x, y - 1, right, y, HudShapes.fade(TechStyle.ACCENT, 0.35F));
        y += 3;
        drawText(graphics, node, x, y);
    }

    /** Quem ensina é o papel que ficou nos postos: um monitor com linhas de texto correndo. */
    private void drawRecords(GuiGraphics graphics, int x, int y, int viewBottom) {
        graphics.fill(x, y, right, viewBottom, 0xFF040D12);
        TechStyle.border(graphics, x, y, right, viewBottom, TechStyle.SLOT_EDGE);
        TechStyle.corners(graphics, x + 1, y + 1, right - 1, viewBottom - 1, 6);
        graphics.enableScissor(x + 2, y + 2, right - 2, viewBottom - 2);
        long tick = Util.getMillis() / 90;
        int width = right - x - 60;
        for (int row = 0; row < 11; row++) {
            long line = tick / 6 + row;
            int length = 14 + (int) (Math.abs(line * 7919L) % Math.max(1, width - 14));
            int rowY = y + 6 + row * 6 - (int) (tick % 6);
            graphics.fill(x + 48, rowY, x + 48 + length, rowY + 2, HudShapes.fade(TechStyle.ACCENT, row > 8 ? 0.9F : 0.4F));
        }
        graphics.disableScissor();
        graphics.pose().pushPose();
        graphics.pose().translate(x + 6, (y + viewBottom) / 2.0F - 18.0F, 0.0F);
        graphics.pose().scale(2.2F, 2.2F, 1.0F);
        graphics.renderItem(new ItemStack(selected().project().icon()), 0, 0);
        graphics.pose().popPose();
    }

    private void drawText(GuiGraphics graphics, Node node, int x, int textTop) {
        int width = right - x - 5;
        int max = Math.max(0, contentHeight - (bottom - textTop));
        scroll = Math.max(0, Math.min(max, scroll));
        graphics.enableScissor(x - 1, textTop, right + 1, bottom);
        int start = textTop - scroll;
        int y = start;
        Project project = node.project();
        if (node.state() != State.OPEN) {
            Component how = project.species().isEmpty() ? Component.translatable("iceagesurvival.project.how.posts")
                    : node.known() ? Component.translatable("iceagesurvival.project.how",
                            Component.translatable(project.species().get().toLanguageKey("entity")))
                    : Component.translatable("iceagesurvival.project.how.unknown");
            y = paragraph(graphics, how, x, y, width, TechStyle.AMBER) + 4;
        }
        for (BenchRecipe recipe : recipes(node.id())) {
            graphics.drawString(font, Component.translatable("iceagesurvival.project.at", recipe.bench().block().getName()), x, y,
                    TechStyle.ACCENT, false);
            y += LINE + 1;
            int itemX = x;
            TechStyle.slot(graphics, itemX + 1, y + 1);
            graphics.renderItem(recipe.result(), itemX + 1, y + 1);
            graphics.renderItemDecorations(font, recipe.result(), itemX + 1, y + 1);
            graphics.drawString(font, "◀", itemX + 21, y + 5, TechStyle.SUBTLE, false);
            itemX += 31;
            for (BenchRecipe.Cost cost : recipe.costs()) {
                ItemStack[] options = cost.ingredient().getItems();
                if (options.length > 0) {
                    ItemStack shown = options[(int) (Util.getMillis() / 1000 % options.length)].copyWithCount(cost.count());
                    graphics.renderItem(shown, itemX, y + 1);
                    graphics.renderItemDecorations(font, shown, itemX, y + 1);
                    itemX += 19;
                }
            }
            y += 22;
        }
        y = paragraph(graphics, Component.translatable(Project.key(node.id()) + ".text"), x, y, width, 0xFFD5E2E8) + 4;
        graphics.drawString(font, Component.translatable(project.known() ? "iceagesurvival.project.known"
                : "iceagesurvival.project.invented"), x, y, project.known() ? 0xFF7FD17F : TechStyle.SUBTLE, false);
        y += LINE;
        graphics.disableScissor();
        contentHeight = y - start + 2;
        if (max > 0) {
            int visible = bottom - textTop;
            int thumb = Math.max(8, visible * visible / contentHeight);
            int thumbTop = textTop + (visible - thumb) * scroll / max;
            graphics.fill(right - 1, textTop, right + 1, bottom, TechStyle.SLOT_EDGE);
            graphics.fill(right - 2, thumbTop, right + 2, thumbTop + thumb, TechStyle.AMBER);
        }
    }

    private int paragraph(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(text, width)) {
            graphics.drawString(font, line, x, y, color, false);
            y += LINE;
        }
        return y;
    }

    private static List<BenchRecipe> recipes(ResourceLocation project) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? List.of() : minecraft.level.getRecipeManager()
                .getAllRecipesFor(Benches.BENCH_RECIPE.get()).stream()
                .filter(recipe -> recipe.project().filter(project::equals).isPresent())
                .sorted(java.util.Comparator.comparing(BenchRecipe::getId)).toList();
    }
}
