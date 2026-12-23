package dev.madebyfelipe.iceagesurvival.species;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

/**
 * Como a espécie é capturada depois de cair. Bloco {@code taming.capture} do JSON.
 *
 * @param seconds       tempo para prender de vez no nível 1, com a vida cheia, uma rede e ninguém no cabo
 * @param windowSeconds quanto fica no chão sem rede antes de se levantar
 * @param net           a menor rede que a segura
 */
public record CaptureProfile(double seconds, double windowSeconds, Net net) {
    public enum Net implements StringRepresentable {
        /** Rede de fibra: animais até o porte de um homem. */
        LIGHT("light"),
        /** Rede de contenção, de cabo de aço: os grandes. */
        HEAVY("heavy");

        public static final Codec<Net> CODEC = StringRepresentable.fromEnum(Net::values);
        private final String id;

        Net(String id) {
            this.id = id;
        }

        /** Se uma rede deste tipo segura quem pede {@code required}. */
        public boolean holds(Net required) {
            return ordinal() >= required.ordinal();
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final CaptureProfile DEFAULT = new CaptureProfile(8.0, 12.0, Net.LIGHT);

    public static final Codec<CaptureProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(1, 600).fieldOf("seconds").forGetter(CaptureProfile::seconds),
            Codec.doubleRange(1, 600).fieldOf("window_seconds").forGetter(CaptureProfile::windowSeconds),
            Net.CODEC.optionalFieldOf("net", Net.LIGHT).forGetter(CaptureProfile::net)
    ).apply(instance, CaptureProfile::new));
}
