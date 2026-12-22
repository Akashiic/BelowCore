package com.akashiic.bellow.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

import cpw.mods.fml.relauncher.FMLLaunchHandler;

/** Mixins into other mods, selected by the mods that are actually loaded. */
@LateMixin
public class BellowLateMixins implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.akashicbellow.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        List<String> mixins = new ArrayList<>();
        Compat.angelica = FMLLaunchHandler.side()
            .isClient() && loadedMods.contains("angelica");
        if (Compat.angelica) {
            mixins.add("angelica.MixinCeleritasWorldRenderer_Deep");
            mixins.add("angelica.MixinAngelicaRenderSectionManager_Deep");
            mixins.add("angelica.MixinClonedChunkSection_Deep");
            mixins.add("angelica.MixinWorldSlice_Deep");
            mixins.add("angelica.MixinCompatMathHelper_Deep");
        }
        // Gameplay limits hardcoded to Y >= 0 in mods of the pack (found by bytecode scan, see docs/DESIGN.md).
        if (loadedMods.contains("IC2")) {
            mixins.add("ic2.MixinTileEntityMiner_Deep");
            mixins.add("ic2.MixinTileEntityMagnetizer_Deep");
        }
        if (loadedMods.contains("GalacticraftCore")) mixins.add("galacticraft.MixinEntitySpaceshipBase_Deep");
        // BuildCraft's block property cache indexes a BitSet by Y: a block change below 0 threw (player kicked)
        if (loadedMods.contains("BuildCraft|Core")) {
            mixins.add("buildcraft.MixinChunkProperty_Deep");
            mixins.add("buildcraft.MixinDimensionProperty_Deep");
            // The plain limits of BuildCraft and of the other mods are in height_limits.txt; these need code.
            mixins.add("buildcraft.MixinPathFindingSearch_Deep");
        }
        if (loadedMods.contains("BuildCraft|Builders")) mixins.add("buildcraft.MixinTileQuarry_Deep");
        if (loadedMods.contains("BuildCraft|Factory")) mixins.add("buildcraft.MixinTileMiningWell_Deep");
        if (loadedMods.contains("BuildCraft|Robotics")) mixins.add("buildcraft.MixinZoneChunk_Deep");
        // DragonAPI turns two Chunk questions into events of its own; their default answers used the 0..256 height map
        Compat.dragonApi = loadedMods.contains("DragonAPI");
        if (Compat.dragonApi) {
            mixins.add("dragonapi.MixinCanSeeSkyEvent_Deep");
            mixins.add("dragonapi.MixinInertEntity_Deep");
            mixins.add("dragonapi.MixinParticleEntity_Deep");
        }
        if (loadedMods.contains("ChromatiCraft")) {
            mixins.add("chromaticraft.MixinEntityDataCrystal_Deep");
            mixins.add("chromaticraft.MixinItemT2EnderEye_Deep");
        }
        if (loadedMods.contains("ReactorCraft")) mixins.add("reactorcraft.MixinEntityNuclearWaste_Deep");
        if (loadedMods.contains("aether_legacy")) mixins.add("aether.MixinEntityParachute_Deep");
        if (loadedMods.contains("CoroAI")) mixins.add("coroutil.MixinMovingBlock_Deep");
        if (loadedMods.contains("Mekanism")) {
            mixins.add("mekanism.MixinEntityBalloon_Deep");
            if (FMLLaunchHandler.side()
                .isClient()) mixins.add("mekanism.MixinGuiDigitalMinerConfig_Deep");
        }
        if (loadedMods.contains("xreliquary")) mixins.add("reliquary.MixinEntityKrakenSlime_Deep");
        return mixins;
    }
}
