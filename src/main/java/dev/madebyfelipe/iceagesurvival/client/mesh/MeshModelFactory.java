package dev.madebyfelipe.iceagesurvival.client.mesh;

import dev.madebyfelipe.iceagesurvival.IceAgeSurvival;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.loading.json.raw.Cube;
import software.bernie.geckolib.loading.json.raw.ModelProperties;
import software.bernie.geckolib.loading.json.raw.PolyMesh;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.BoneStructure;
import software.bernie.geckolib.loading.object.GeometryTree;

/**
 * Lê também o {@code poly_mesh} dos ossos, que o GeckoLib aceita no JSON e não desenha: é dele que saem os cantos
 * chanfrados e os canos redondos das armas ({@code tools/gunkit.py}). Cada malha vira um "cubo" do osso com quantas faces
 * precisar. O resto do modelo é o do GeckoLib.
 */
public final class MeshModelFactory implements BakedModelFactory {
    private static final double PIXELS = 16.0;
    /** Diferente de zero nos três eixos: o GeckoLib vira a normal dos cubos achatados. */
    private static final Vec3 SOLID = new Vec3(1.0, 1.0, 1.0);

    private MeshModelFactory() {
    }

    /** Antes do primeiro carregamento de recursos. */
    public static void register() {
        BakedModelFactory.register(IceAgeSurvival.MODID, new MeshModelFactory());
    }

    @Override
    public BakedGeoModel constructGeoModel(GeometryTree tree) {
        BakedGeoModel model = DEFAULT_FACTORY.constructGeoModel(tree);
        addMeshes(tree.topLevelBones(), model.topLevelBones());
        return model;
    }

    @Override
    public GeoBone constructBone(BoneStructure structure, ModelProperties properties, GeoBone parent) {
        GeoBone bone = DEFAULT_FACTORY.constructBone(structure, properties, parent);
        addMesh(structure, bone);
        return bone;
    }

    @Override
    public GeoCube constructCube(Cube cube, ModelProperties properties, GeoBone bone) {
        return DEFAULT_FACTORY.constructCube(cube, properties, bone);
    }

    private static void addMeshes(Map<String, BoneStructure> structures, Iterable<GeoBone> bones) {
        for (GeoBone bone : bones) {
            BoneStructure structure = structures.get(bone.getName());
            if (structure != null) {
                addMesh(structure, bone);
            }
        }
    }

    private static void addMesh(BoneStructure structure, GeoBone bone) {
        PolyMesh mesh = structure.self().polyMesh();
        if (mesh != null && mesh.polysUnion() != null) {
            bone.getCubes().add(new GeoCube(quads(mesh), Vec3.ZERO, Vec3.ZERO, SOLID, 0.0, false));
        }
        addMeshes(structure.children(), bone.getChildBones());
    }

    /** Cada polígono tem quatro cantos, e cada canto os índices da posição, da normal e da UV (já de 0 a 1). */
    private static GeoQuad[] quads(PolyMesh mesh) {
        double[][][] polygons = mesh.polysUnion().union();
        double[] positions = mesh.positions();
        double[] normals = mesh.normals();
        double[] uvs = mesh.uvs();
        GeoQuad[] quads = new GeoQuad[polygons.length];
        for (int i = 0; i < polygons.length; i++) {
            GeoVertex[] vertices = new GeoVertex[4];
            for (int k = 0; k < 4; k++) {
                // Um triângulo repete o último canto.
                double[] corner = polygons[i][Math.min(k, polygons[i].length - 1)];
                int at = (int) corner[0] * 3;
                int uv = (int) corner[2] * 2;
                vertices[k] = new GeoVertex(new Vector3f((float) (positions[at] / PIXELS),
                        (float) (positions[at + 1] / PIXELS), (float) (positions[at + 2] / PIXELS)), (float) uvs[uv],
                        (float) uvs[uv + 1]);
            }
            int normal = (int) polygons[i][0][1] * 3;
            Vector3f facing = new Vector3f((float) normals[normal], (float) normals[normal + 1], (float) normals[normal + 2]);
            quads[i] = new GeoQuad(vertices, facing, Direction.getNearest(facing.x(), facing.y(), facing.z()));
        }
        return quads;
    }
}
