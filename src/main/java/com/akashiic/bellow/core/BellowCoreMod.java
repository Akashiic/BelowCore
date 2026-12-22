package com.akashiic.bellow.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/**
 * Loads the early mixins. Mixins are always applied for the environment they belong to; whether a world actually has
 * deep layers is decided at runtime from the world floor, so worlds without deep layers run vanilla logic.
 */
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.Name("AkashicBellowCore")
@IFMLLoadingPlugin.SortingIndex(1100)
@IFMLLoadingPlugin.TransformerExclusions("com.akashiic.bellow.core.limits.")
public class BellowCoreMod implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.akashicbellow.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        List<String> mixins = new ArrayList<>();
        // storage and bounds
        mixins.add("common.MixinWorld_Deep");
        mixins.add("common.MixinChunk_Deep");
        mixins.add("common.MixinChunk_DeepLoad");
        mixins.add("common.MixinChunk_LegacyPopulate");
        mixins.add("common.MixinChunk_DeepTileEntity");
        mixins.add("common.MixinAnvilChunkLoader_DeepTiles");
        mixins.add("common.MixinChunkCache_Deep");
        // lighting: exactly one of the two, matching ArchaicFix's own decision
        Compat.crucible = EnvironmentDetector.classExists(EnvironmentDetector.CRAFTBUKKIT_SERVER);
        Compat.phosphor = EnvironmentDetector.isPhosphorActive(loadedCoreMods);
        if (Compat.phosphor) {
            mixins.add("common.MixinChunk_DeepLightPhosphor");
        } else {
            mixins.add("common.MixinChunk_DeepLightVanilla");
        }
        // network
        mixins.add("common.MixinPlayerInstance_Deep");
        mixins.add("common.MixinWorldServer_DeepTiles");
        mixins.add("common.PlayerManagerAccessor");
        mixins
            .add(Compat.crucible ? "common.MixinPlayerManagerQueue_Crucible" : "common.MixinPlayerManagerQueue_Forge");
        if (Compat.crucible) {
            // CraftBukkit masks Y with 0xFF when it builds blocks for plugins and events.
            mixins.add("crucible.MixinCraftWorld_Deep");
            mixins.add("crucible.MixinCraftChunk_Deep");
            mixins.add("crucible.MixinCraftBlock_Deep");
            // Spigot/CraftBukkit rewrites of vanilla methods with their own Y >= 0 limits.
            mixins.add("crucible.MixinWorld_DeepCollision");
            mixins.add("crucible.MixinEntityFallingBlock_DeepCrucible");
        }
        mixins.add("common.MixinC07PacketPlayerDigging_SignedY");
        mixins.add("common.MixinC08PacketPlayerBlockPlacement_SignedY");
        mixins.add("common.MixinS28PacketEffect_SignedY");
        mixins.add("common.MixinS0APacketUseBed_SignedY");
        // gameplay
        mixins.add("common.MixinWorldServer_DeepTicks");
        mixins.add("common.MixinWorld_DeepEntityChunk");
        mixins.add("common.MixinEntity_DeepVoid");
        mixins.add("common.MixinEntityMinecart_DeepVoid");
        mixins.add("common.MixinEntityFallingBlock_Deep");
        mixins.add("common.MixinBlockFalling_Deep");
        mixins.add("common.MixinBlockPistonBase_Deep");
        mixins.add(
            Compat.crucible ? "common.MixinBlockPistonCanExtend_Crucible" : "common.MixinBlockPistonCanExtend_Forge");
        mixins.add("common.MixinBlockPistonBase_EfrDeep");
        mixins.add("common.MixinBlockPlants_Deep");
        mixins.add("common.MixinPathFinder_Deep");
        mixins.add("common.MixinPathNavigate_Deep");
        mixins.add("common.MixinEntityBat_Deep");
        mixins.add("common.MixinSpawnerAnimals_Deep");
        if (EnvironmentDetector.isHodgepodgeSpawnerActive()) mixins.add("common.MixinSpawnerAnimals_DeepHodgepodge");
        mixins.add("common.MixinBlockPortalSize_Deep");
        mixins.add(Compat.crucible ? "crucible.MixinTeleporter_DeepCrucible" : "common.MixinTeleporter_Deep");
        mixins.add("common.MixinEntityEnderman_Deep");
        mixins.add("common.MixinBlockPortal_DeepSpawn");
        mixins.add("common.MixinBlockDragonEgg_Deep");
        mixins.add("common.MixinBlockFluidFinite_Deep");
        mixins.add("common.MixinNetHandlerPlayServer_BuildLimit");
        mixins.add("common.MixinItemBlock_Ceiling");
        mixins.add("common.MixinBlockDoor_Ceiling");
        mixins.add("common.MixinTileEntityBeacon_Deep");
        mixins.add("common.MixinBlockVine_Deep");
        mixins.add("common.MixinBlockSkull_Deep");
        mixins.add("common.MixinItemMap_Deep");
        mixins.add("common.MixinCommandSetSpawnpoint_Deep");
        mixins.add("common.MixinCommandSetDefaultSpawnpoint_Deep");
        mixins.add("common.MixinSpreadPlayersPosition_Deep");
        mixins.add("common.MixinWorldGenTrees_Deep");
        mixins.add("common.MixinWorldGenHugeTrees_Deep");

        if (FMLLaunchHandler.side()
            .isClient()) {
            mixins.add("client.MixinWorld_DeepClient");
            mixins.add("client.MixinEntity_DeepClient");
            mixins.add("client.MixinEntityLivingBase_DeepClient");
            mixins.add("client.MixinChunk_DeepClient");
            mixins.add("client.MixinChunkCache_DeepClient");
            mixins.add("client.MixinEntityRenderer_DeepFog");
            mixins.add("client.MixinWorldClient_DeepParticles");
            mixins.add("client.MixinWorldClient_DeepUnload");
            mixins.add("client.MixinRenderGlobal_DeepSky");
            mixins.add("client.MixinWorldProvider_CloudHeight");
            // Angelica (Celeritas) replaces terrain rendering; it gets its own late compat mixins.
            if (!EnvironmentDetector.classExists("com.gtnewhorizons.angelica.AngelicaMod")) {
                mixins.add("client.MixinRenderGlobal_Deep");
                mixins.add("client.MixinEntityRenderer_CloudOrder");
            }
        }
        return mixins;
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[] { "com.akashiic.bellow.core.limits.HeightLimitTransformer" };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
