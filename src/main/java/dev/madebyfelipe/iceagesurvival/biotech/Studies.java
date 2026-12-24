package dev.madebyfelipe.iceagesurvival.biotech;

import dev.madebyfelipe.iceagesurvival.core.wiki.Manual;
import dev.madebyfelipe.iceagesurvival.network.ModPayloads;
import dev.madebyfelipe.iceagesurvival.network.StudyPayload;
import dev.madebyfelipe.iceagesurvival.world.DinoFileData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** O que cada jogador já estudou, no servidor, e quais projetos isso abre. */
public final class Studies {
    private Studies() {
    }

    /** Soma estudo da espécie: ela entra na DINO FILE, e o cliente fica sabendo do que rendeu e do que abriu. */
    public static void add(ServerPlayer player, ResourceLocation species, int points, int samples) {
        int before = DinoFileData.studied(player, species);
        DinoFileData.register(player, species);
        int now = DinoFileData.study(player, species, points);
        List<ResourceLocation> opened = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Project> entry : Project.all(player.server.registryAccess())) {
            Project project = entry.getValue();
            if (project.species().filter(species::equals).isPresent() && before < project.study() && now >= project.study()) {
                opened.add(entry.getKey());
            }
        }
        ModPayloads.sendToPlayer(player, new StudyPayload(species, now, samples, opened));
    }

    public static boolean open(ServerPlayer player, ResourceLocation id) {
        return Project.of(player.server.registryAccess(), id).map(project -> progress(player, project) >= project.study())
                .orElse(false);
    }

    /** Quanto o jogador já tem do que o projeto pede. */
    public static int progress(ServerPlayer player, Project project) {
        return project.species().map(species -> DinoFileData.studied(player, species))
                .orElseGet(() -> DinoFileData.records(player, Manual.POSTS));
    }
}
